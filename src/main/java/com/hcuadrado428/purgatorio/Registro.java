package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.mapa.Mapa;
import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Quién mató a quién, con qué, dónde y cuándo, para resolver quejas. Cada muerte se añade al momento a un archivo de texto del mundo
 * que se abre con cualquier hoja de cálculo; al empezar otra partida el anterior se aparta con su fecha.
 */
public final class Registro {
    private static final org.slf4j.Logger LOG = LogUtils.getLogger();
    private static final String NOMBRE = "purgatorio_muertes";
    private static final String CABECERA = "fecha\tvictima\tasesino\tcon\tdistancia\tcausa\tlugar\tx\ty\tz\tvidas";
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"), CORTA = DateTimeFormatter.ofPattern("dd/MM HH:mm");
    static final int POR_PAGINA = 8;

    /**
     * {@code asesino} es el nombre de un jugador, la clave de traducción de un mob o vacío; {@code con}, la clave del objeto o el id del
     * arma de TaCZ, y {@code lugar}, la clave del bioma.
     */
    public record Muerte(LocalDateTime fecha, String victima, String asesino, String con, int distancia, String causa, String lugar, BlockPos pos, int vidas) {
        String linea() {
            return String.join("\t", FECHA.format(fecha), victima, asesino, con, String.valueOf(distancia), causa, lugar,
                    String.valueOf(pos.getX()), String.valueOf(pos.getY()), String.valueOf(pos.getZ()), String.valueOf(vidas));
        }

        static Muerte leer(String linea) {
            String[] c = linea.split("\t", -1);
            return new Muerte(LocalDateTime.parse(c[0], FECHA), c[1], c[2], c[3], Integer.parseInt(c[4]), c[5], c[6],
                    new BlockPos(Integer.parseInt(c[7]), Integer.parseInt(c[8]), Integer.parseInt(c[9])), Integer.parseInt(c[10]));
        }

        boolean porJugador() {
            return !asesino.isEmpty() && !asesino.startsWith("entity.");
        }
    }

    private static List<Muerte> lista;
    /** Lo que se sabe de cada muerte mientras se confirma que lo es. */
    private static final Map<UUID, Muerte> pendientes = new HashMap<>();

    /** Para enseñar la muerte en pantalla: el jugador que ha sido, el nombre de lo que ha sido y con qué. */
    record Autor(UUID jugador, Component nombre, ItemStack con) {}

    private static final Map<UUID, Autor> autores = new HashMap<>();

    private Registro() {}

    // ---------------------------------------------------------------- apuntar

    /** Se llama al morir, cuando todavía se sabe quién ha sido. */
    static void apuntar(ServerPlayer p, DamageSource golpe) {
        Entity autor = golpe == null ? null : golpe.getEntity();
        String causa = golpe == null ? "desconexion" : golpe.getMsgId();
        // Empujado al vacío o ahogado mientras le perseguían: la baja es de quien peleaba con él.
        LivingEntity ultimo = p.getKillCredit();
        if (!(autor instanceof ServerPlayer) && ultimo instanceof ServerPlayer) autor = ultimo;
        if (autor == p) autor = null;
        String quien = autor == null ? "" : autor instanceof ServerPlayer a ? a.getGameProfile().getName() : autor.getType().getDescriptionId();
        String con = autor instanceof LivingEntity a ? arma(a.getMainHandItem()) : "";
        autores.put(p.getUUID(), new Autor(autor instanceof ServerPlayer a ? a.getUUID() : Red.NADIE,
                autor instanceof ServerPlayer a ? Component.literal(a.getGameProfile().getName()) : autor == null ? Component.empty() : autor.getType().getDescription(),
                autor instanceof LivingEntity a ? a.getMainHandItem().copy() : ItemStack.EMPTY));
        pendientes.put(p.getUUID(), new Muerte(LocalDateTime.ofInstant(Instant.now(), ZoneId.systemDefault()).withNano(0), p.getGameProfile().getName(), limpio(quien), limpio(con),
                autor == null ? 0 : Math.round(autor.distanceTo(p)), limpio(causa), lugar(p), p.blockPosition(), 0));
    }

    /** La muerte es de verdad y ya se le ha restado la vida. Devuelve quién ha sido. */
    static Autor confirmar(ServerPlayer p, int vidas) {
        if (!pendientes.containsKey(p.getUUID())) apuntar(p, null);
        Muerte m = pendientes.remove(p.getUUID());
        m = new Muerte(m.fecha, m.victima, m.asesino, m.con, m.distancia, m.causa, m.lugar, m.pos, vidas);
        lista(p.server).add(m);
        Path f = archivo(p.server);
        try {
            Files.createDirectories(f.getParent());
            if (!Files.exists(f)) Files.writeString(f, CABECERA + "\n", StandardCharsets.UTF_8);
            Files.writeString(f, m.linea() + "\n", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
        } catch (IOException x) {
            LOG.error("Purgatorio: no se ha podido apuntar una muerte en {}", f, x);
        }
        LOG.info("Purgatorio: {}", texto(m).getString());
        return autores.remove(p.getUUID());
    }

    private static String limpio(String s) {
        return s.replaceAll("[\t\r\n]", " ");
    }

    private static String arma(ItemStack s) {
        if (s.isEmpty()) return "";
        // Todas las armas de TaCZ son el mismo objeto: lo que las distingue va en la etiqueta.
        return s.hasTag() && s.getTag().contains("GunId") ? s.getTag().getString("GunId") : s.getDescriptionId();
    }

    private static String lugar(ServerPlayer p) {
        return p.level().getBiome(p.blockPosition()).unwrapKey().map(k -> k.location().toLanguageKey("biome")).orElse("");
    }

    // ---------------------------------------------------------------- el archivo

    private static Path archivo(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(NOMBRE + ".tsv");
    }

    static List<Muerte> lista(MinecraftServer server) {
        if (lista != null) return lista;
        lista = new ArrayList<>();
        Path f = archivo(server);
        if (!Files.exists(f)) return lista;
        try {
            for (String l : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                if (l.isBlank() || l.equals(CABECERA)) continue;
                try {
                    lista.add(Muerte.leer(l));
                } catch (RuntimeException x) {
                    // Una línea a medias, de un apagón: las demás valen igual.
                    LOG.warn("Purgatorio: línea ilegible en {}: {}", f, l);
                }
            }
        } catch (IOException x) {
            LOG.error("Purgatorio: no se ha podido leer {}", f, x);
        }
        return lista;
    }

    /** Empieza otra partida: las muertes de la anterior se guardan aparte. */
    static void nuevaPartida(MinecraftServer server) {
        pendientes.clear();
        autores.clear();
        Path f = archivo(server);
        lista = new ArrayList<>();
        if (!Files.exists(f)) return;
        try {
            Files.move(f, f.resolveSibling(NOMBRE + "_" + DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss").format(LocalDateTime.now()) + ".tsv"));
        } catch (IOException x) {
            LOG.error("Purgatorio: no se ha podido apartar {}", f, x);
        }
    }

    @SubscribeEvent
    public static void alCerrar(ServerStoppedEvent e) {
        lista = null;
        pendientes.clear();
        autores.clear();
    }

    // ---------------------------------------------------------------- enseñarlo

    private static Component objeto(String clave) {
        int i = clave.indexOf(':');
        return i < 0 ? Component.translatable(clave) : Component.literal(clave.substring(i + 1).replace('_', ' ').toUpperCase(java.util.Locale.ROOT));
    }

    static MutableComponent texto(Muerte m) {
        Component con = m.con.isEmpty() ? Component.translatable("purgatorio.registro.manos") : objeto(m.con);
        MutableComponent t = m.asesino.isEmpty() ? Component.translatable("purgatorio.registro.solo", m.victima, Component.translatable("purgatorio.registro.causa." + causa(m)))
                : m.porJugador() ? Component.translatable("purgatorio.registro.jugador", m.asesino, m.victima, con, m.distancia)
                : Component.translatable("purgatorio.registro.mob", Component.translatable(m.asesino), m.victima);
        return t.append(" ").append(Component.translatable("purgatorio.registro.vidas", m.vidas));
    }

    private static String causa(Muerte m) {
        return switch (m.causa) {
            case "desconexion", "fall", "lava", "drown", "outsideBorder", "starve", "genericKill" -> m.causa;
            case "inFire", "onFire", "hotFloor" -> "fuego";
            case "outOfWorld" -> "vacio";
            default -> "otra";
        };
    }

    /** Con fecha delante, y al pulsar te lleva al sitio. */
    static Component fila(Muerte m) {
        BlockPos b = m.pos;
        Component detalle = Component.translatable("purgatorio.registro.detalle", FECHA.format(m.fecha), Component.translatable(m.lugar), b.getX(), b.getY(), b.getZ(), m.causa);
        return Component.literal(CORTA.format(m.fecha) + " ").withStyle(ChatFormatting.GRAY).append(texto(m).withStyle(m.porJugador() ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY)).withStyle(s -> s
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, detalle))
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/execute in purgatorio:arena run tp @s " + b.getX() + " " + b.getY() + " " + b.getZ())));
    }

    /** Las más recientes primero; con nombre, solo en las que sale. */
    static List<Muerte> buscar(MinecraftServer server, String nombre) {
        List<Muerte> l = new ArrayList<>(lista(server).stream().filter(m -> nombre == null || m.victima.equalsIgnoreCase(nombre) || m.asesino.equalsIgnoreCase(nombre)).toList());
        java.util.Collections.reverse(l);
        return l;
    }

    record Marca(String nombre, int bajas, int muertes) {}

    static List<Marca> clasificacion(MinecraftServer server) {
        Map<String, int[]> m = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Muerte x : lista(server)) {
            m.computeIfAbsent(x.victima, k -> new int[2])[1]++;
            if (x.porJugador()) m.computeIfAbsent(x.asesino, k -> new int[2])[0]++;
        }
        return m.entrySet().stream().map(x -> new Marca(x.getKey(), x.getValue()[0], x.getValue()[1]))
                .sorted(Comparator.comparingInt((Marca x) -> -x.bajas).thenComparingInt(x -> x.muertes)).toList();
    }
}
