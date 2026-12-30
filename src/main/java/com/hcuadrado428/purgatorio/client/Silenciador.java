package com.hcuadrado428.purgatorio.client;

import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.ListenerList;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventListenerHelper;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventListener;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModInfo;
import org.slf4j.Logger;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Retira temporalmente los receptores de eventos de ciertos mods y los devuelve después. Reconoce de
 * quién es cada receptor por el módulo (el jar) del que sale su clase, así que no depende de la versión.
 */
public final class Silenciador {
    private static final Logger LOG = LogUtils.getLogger();

    private final Set<String> mods = new TreeSet<>();
    private final Set<String> modulos = new TreeSet<>();
    private final List<Runnable> deshacer = new ArrayList<>();

    /** Un mod entra si su id contiene alguna de las palabras. */
    public void buscarMods(Collection<? extends String> palabras) {
        mods.clear();
        modulos.clear();
        for (IModInfo mod : ModList.get().getMods()) {
            String id = mod.getModId().toLowerCase(Locale.ROOT);
            if (palabras.stream().noneMatch(p -> id.contains(p.toLowerCase(Locale.ROOT)))) continue;
            mods.add(mod.getModId());
            modulos.add(mod.getOwningFile().getFile().getSecureJar().name());
        }
    }

    public Set<String> mods() {
        return mods;
    }

    public boolean esMod(String id) {
        return mods.contains(id);
    }

    public boolean esDe(Class<?> c) {
        return c.getModule().isNamed() && modulos.contains(c.getModule().getName());
    }

    private boolean esDe(Object receptor) {
        return receptor != null && esDe(receptor instanceof Class<?> c ? c : receptor.getClass());
    }

    public void devolver() {
        for (int i = deshacer.size() - 1; i >= 0; i--) deshacer.get(i).run();
        deshacer.clear();
    }

    public void callarForge(List<Class<? extends Event>> eventos) {
        if (mods.isEmpty()) return;
        intentar("Forge", () -> {
            Object bus = MinecraftForge.EVENT_BUS;
            int id = (int) campo(bus.getClass(), "busID").get(bus);
            Map<IEventListener, Boolean> suyos = new IdentityHashMap<>();
            for (Map.Entry<?, ?> e : ((Map<?, ?>) campo(bus.getClass(), "listeners").get(bus)).entrySet()) {
                if (esDe(e.getKey())) for (Object l : (List<?>) e.getValue()) suyos.put((IEventListener) l, true);
            }
            for (Class<? extends Event> evento : eventos) {
                ListenerList lista = EventListenerHelper.getListenerList(evento);
                Object propia = Array.get(campo(ListenerList.class, "lists").get(lista), id);
                // Era una lista de listas, y desde Forge 47.4.16 es una matriz con huecos sin rellenar.
                Object prioridades = campo(propia.getClass(), "priorities").get(propia);
                List<?> porPrioridad = prioridades instanceof List<?> l ? l : Arrays.asList((Object[]) prioridades);
                for (int p = 0; p < porPrioridad.size(); p++) {
                    if (porPrioridad.get(p) == null) continue;
                    EventPriority prioridad = EventPriority.values()[p];
                    for (Object l : new ArrayList<>((List<?>) porPrioridad.get(p))) {
                        if (!suyos.containsKey(l)) continue;
                        lista.unregister(id, (IEventListener) l);
                        deshacer.add(() -> lista.register(id, prioridad, (IEventListener) l));
                    }
                }
            }
        });
    }

    public void callarArchitectury(List<String> clases) {
        if (mods.isEmpty() || !ModList.get().isLoaded("architectury")) return;
        for (Object evento : estaticos(clases)) intentar("Architectury", () -> {
            Class<?> tipo = Class.forName("dev.architectury.event.Event");
            if (!tipo.isInstance(evento)) return;
            Method quitar = tipo.getMethod("unregister", Object.class), poner = tipo.getMethod("register", Object.class);
            for (Object l : new ArrayList<>((List<?>) campo(evento.getClass(), "listeners").get(evento))) {
                if (!esDe(l)) continue;
                quitar.invoke(evento, l);
                deshacer.add(() -> intentar("Architectury", () -> poner.invoke(evento, l)));
            }
        });
    }

    /** Mods de Fabric que entran con Sinytra Connector. */
    public void callarFabric(List<String> clases) {
        if (mods.isEmpty() || !(ModList.get().isLoaded("fabric_api_base") || ModList.get().isLoaded("fabric_api"))) return;
        for (Object evento : estaticos(clases)) intentar("Fabric", () -> {
            if (!evento.getClass().getName().endsWith("ArrayBackedEvent")) return;
            Method rehacer = evento.getClass().getDeclaredMethod("rebuildInvoker", int.class);
            rehacer.setAccessible(true);
            List<?> fases = (List<?>) campo(evento.getClass(), "sortedPhases").get(evento);
            List<Runnable> vuelta = new ArrayList<>();
            int total = 0;
            for (Object fase : fases) {
                Field f = campo(fase.getClass(), "listeners");
                Object[] antes = (Object[]) f.get(fase);
                Object[] quedan = Arrays.stream(antes).filter(l -> !esDe(l)).toArray(n -> (Object[]) Array.newInstance(antes.getClass().getComponentType(), n));
                total += quedan.length;
                if (quedan.length == antes.length) continue;
                f.set(fase, quedan);
                vuelta.add(() -> intentar("Fabric", () -> f.set(fase, antes)));
            }
            if (vuelta.isEmpty()) return;
            rehacer.invoke(evento, total);
            deshacer.add(() -> {
                vuelta.forEach(Runnable::run);
                intentar("Fabric", () -> {
                    int n = 0;
                    for (Object fase : fases) n += Array.getLength(campo(fase.getClass(), "listeners").get(fase));
                    rehacer.invoke(evento, n);
                });
            });
        });
    }

    private static List<Object> estaticos(List<String> clases) {
        List<Object> l = new ArrayList<>();
        for (String nombre : clases) {
            try {
                for (Field f : Class.forName(nombre).getFields()) if (Modifier.isStatic(f.getModifiers())) l.add(f.get(null));
            } catch (ClassNotFoundException e) {
                // Esa parte de la API no está instalada.
            } catch (ReflectiveOperationException | LinkageError e) {
                LOG.warn("Purgatorio: no se ha podido leer {}", nombre, e);
            }
        }
        l.removeIf(java.util.Objects::isNull);
        return l;
    }

    private static Field campo(Class<?> c, String nombre) throws NoSuchFieldException {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            try {
                Field f = k.getDeclaredField(nombre);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException e) {
                // Se sigue buscando en la clase padre.
            }
        }
        throw new NoSuchFieldException(c.getName() + "." + nombre);
    }

    private interface Tarea {
        void hacer() throws ReflectiveOperationException;
    }

    private static void intentar(String donde, Tarea t) {
        try {
            t.hacer();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.error("Purgatorio: no se han podido apagar minimapas ({})", donde, e);
        }
    }
}
