package com.hcuadrado428.purgatorio;

import com.mojang.logging.LogUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Guarda, vacía y devuelve todo lo que lleva un jugador, incluidas las ranuras de Curios, Accessories
 * y Cosmetic Armor. Esos mods son opcionales y se usan por reflexión, sin depender de ellos.
 */
final class Inventarios {
    private static final Logger LOG = LogUtils.getLogger();

    private Inventarios() {}

    static CompoundTag guardar(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        t.put("inventario", p.getInventory().save(new ListTag()));
        t.put("ender", p.getEnderChestInventory().createTag());
        ListTag extra = new ListTag();
        for (Ranura r : ranurasExtra(p)) {
            if (r.objeto().isEmpty()) continue;
            CompoundTag c = r.objeto().save(new CompoundTag());
            c.putString("purgatorio_ranura", r.clave());
            extra.add(c);
        }
        t.put("extra", extra);
        t.putInt("nivel", p.experienceLevel);
        t.putFloat("progreso", p.experienceProgress);
        t.putInt("total", p.totalExperience);
        t.putFloat("vida", p.getHealth());
        t.putInt("comida", p.getFoodData().getFoodLevel());
        t.putFloat("saturacion", p.getFoodData().getSaturationLevel());
        t.putInt("modo", p.gameMode.getGameModeForPlayer().getId());
        t.putInt("mano", p.getInventory().selected);
        ListTag efectos = new ListTag();
        for (MobEffectInstance e : p.getActiveEffects()) efectos.add(e.save(new CompoundTag()));
        t.put("efectos", efectos);
        return t;
    }

    /** Deja al jugador sin nada y con la vida llena. */
    static void vaciar(ServerPlayer p) {
        quitar(p);
        p.removeAllEffects();
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(20);
        p.getFoodData().setSaturation(5F);
        p.setGameMode(GameType.SURVIVAL);
        p.containerMenu.broadcastChanges();
    }

    private static void quitar(ServerPlayer p) {
        p.getInventory().clearContent();
        p.getEnderChestInventory().clearContent();
        for (Ranura r : ranurasExtra(p)) if (!r.objeto().isEmpty()) r.poner(ItemStack.EMPTY);
        experiencia(p, 0, 0F, 0);
    }

    /**
     * Le guarda lo que lleva a quien está muriendo, para dárselo al reaparecer. Se le quita de encima: así no cae nada, ni lo
     * recogen las tumbas de otros mods.
     */
    static CompoundTag recoger(ServerPlayer p) {
        // Lo que tuviera cogido con el ratón o en la mesa de trabajo solo vuelve al inventario de quien está vivo.
        float vida = p.getHealth();
        if (vida <= 0F) p.setHealth(1F);
        p.closeContainer();
        p.setHealth(vida);
        CompoundTag t = guardar(p);
        quitar(p);
        return t;
    }

    /** Vuelve con lo suyo, pero con la vida y el hambre llenas y sin efectos. */
    static void reponer(ServerPlayer p, CompoundTag t) {
        vaciar(p);
        objetos(p, t);
        p.containerMenu.broadcastChanges();
    }

    static void devolver(ServerPlayer p, CompoundTag t) {
        vaciar(p);
        objetos(p, t);
        for (Tag x : t.getList("efectos", Tag.TAG_COMPOUND)) {
            MobEffectInstance e = MobEffectInstance.load((CompoundTag) x);
            if (e != null) p.addEffect(e);
        }
        p.getFoodData().setFoodLevel(t.getInt("comida"));
        p.getFoodData().setSaturation(t.getFloat("saturacion"));
        p.setHealth(Math.max(1F, t.getFloat("vida")));
        p.setGameMode(GameType.byId(t.getInt("modo")));
        p.containerMenu.broadcastChanges();
    }

    private static void objetos(ServerPlayer p, CompoundTag t) {
        p.getInventory().load(t.getList("inventario", Tag.TAG_COMPOUND));
        p.getEnderChestInventory().fromTag(t.getList("ender", Tag.TAG_COMPOUND));
        List<Ranura> ranuras = ranurasExtra(p);
        for (Tag x : t.getList("extra", Tag.TAG_COMPOUND)) {
            CompoundTag c = ((CompoundTag) x).copy();
            String clave = c.getString("purgatorio_ranura");
            c.remove("purgatorio_ranura");
            ItemStack objeto = ItemStack.of(c);
            Ranura destino = ranuras.stream().filter(r -> r.clave().equals(clave) && r.objeto().isEmpty()).findFirst().orElse(null);
            // Si la ranura ya no existe, el objeto va al inventario o al suelo: nunca se pierde.
            if (destino != null) destino.poner(objeto);
            else if (!p.getInventory().add(objeto)) p.drop(objeto, false);
        }
        experiencia(p, t.getInt("nivel"), t.getFloat("progreso"), t.getInt("total"));
        if (net.minecraft.world.entity.player.Inventory.isHotbarSlot(t.getInt("mano"))) {
            p.getInventory().selected = t.getInt("mano");
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(p.getInventory().selected));
        }
    }

    /** Suelta todo al suelo antes de que actúen las tumbas o keepInventory. */
    static void soltar(ServerPlayer p) {
        p.closeContainer();
        p.getInventory().dropAll();
        for (Ranura r : ranurasExtra(p)) {
            ItemStack objeto = r.objeto().copy();
            if (objeto.isEmpty()) continue;
            r.poner(ItemStack.EMPTY);
            p.drop(objeto, true, false);
        }
    }

    private static void experiencia(ServerPlayer p, int nivel, float progreso, int total) {
        p.setExperienceLevels(nivel);
        p.experienceProgress = progreso;
        p.totalExperience = total;
    }

    // ---------------------------------------------------------------- ranuras de otros mods

    private interface Ranura {
        String clave();

        ItemStack objeto();

        void poner(ItemStack s);
    }

    private static List<Ranura> ranurasExtra(ServerPlayer p) {
        List<Ranura> lista = new ArrayList<>();
        if (ModList.get().isLoaded("curios")) intentar("Curios", () -> {
            Object opcional = Class.forName("top.theillusivec4.curios.api.CuriosApi")
                    .getMethod("getCuriosInventory", LivingEntity.class).invoke(null, p);
            Object curios = ((LazyOptional<?>) opcional).orElse(null);
            if (curios == null) return;
            Map<?, ?> porTipo = (Map<?, ?>) metodo("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler", "getCurios").invoke(curios);
            String tipo = "top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler";
            for (Map.Entry<?, ?> e : porTipo.entrySet()) {
                anadir(lista, "curios:" + e.getKey(), (IItemHandlerModifiable) metodo(tipo, "getStacks").invoke(e.getValue()));
                anadir(lista, "curios_cosmetico:" + e.getKey(), (IItemHandlerModifiable) metodo(tipo, "getCosmeticStacks").invoke(e.getValue()));
            }
        });
        if (ModList.get().isLoaded("accessories")) intentar("Accessories", () -> {
            String base = "io.wispforest.accessories.api.";
            Object cap = Class.forName(base + "AccessoriesCapability").getMethod("get", LivingEntity.class).invoke(null, p);
            if (cap == null) return;
            Map<?, ?> porTipo = (Map<?, ?>) metodo(base + "AccessoriesCapability", "getContainers").invoke(cap);
            for (Map.Entry<?, ?> e : porTipo.entrySet()) {
                anadir(lista, "accessories:" + e.getKey(), (Container) metodo(base + "AccessoriesContainer", "getAccessories").invoke(e.getValue()));
                anadir(lista, "accessories_cosmetico:" + e.getKey(), (Container) metodo(base + "AccessoriesContainer", "getCosmeticAccessories").invoke(e.getValue()));
            }
        });
        if (ModList.get().isLoaded("cosmeticarmorreworked")) intentar("Cosmetic Armor", () ->
                anadir(lista, "cosmetica", (IItemHandlerModifiable) Class.forName("lain.mods.cos.api.CosArmorAPI")
                        .getMethod("getCAStacks", UUID.class).invoke(null, p.getUUID())));
        return lista;
    }

    private static void anadir(List<Ranura> lista, String nombre, IItemHandlerModifiable h) {
        for (int i = 0; i < h.getSlots(); i++) {
            int n = i;
            lista.add(new Ranura() {
                public String clave() { return nombre + "#" + n; }
                public ItemStack objeto() { return h.getStackInSlot(n); }
                public void poner(ItemStack s) { h.setStackInSlot(n, s); }
            });
        }
    }

    private static void anadir(List<Ranura> lista, String nombre, Container c) {
        for (int i = 0; i < c.getContainerSize(); i++) {
            int n = i;
            lista.add(new Ranura() {
                public String clave() { return nombre + "#" + n; }
                public ItemStack objeto() { return c.getItem(n); }
                public void poner(ItemStack s) { c.setItem(n, s); }
            });
        }
    }

    /** Incapacitated: sin caídas disponibles, la próxima muerte es muerte de verdad. */
    static void impedirAbatido(ServerPlayer p) {
        if (!ModList.get().isLoaded("incapacitated")) return;
        intentar("Incapacitated", () -> {
            String base = "com.cartoonishvillain.incapacitated.capability.";
            Capability<?> cap = (Capability<?>) Class.forName(base + "PlayerCapability").getField("INSTANCE").get(null);
            Object datos = p.getCapability(cap).orElse(null);
            if (datos != null) Class.forName(base + "IPlayerCapability").getMethod("setDownsUntilDeath", int.class).invoke(datos, 0);
        });
    }

    private static java.lang.reflect.Method metodo(String clase, String nombre) throws ReflectiveOperationException {
        return Class.forName(clase).getMethod(nombre);
    }

    private interface Tarea {
        void hacer() throws ReflectiveOperationException;
    }

    private static void intentar(String mod, Tarea tarea) {
        try {
            tarea.hacer();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.error("Purgatorio: no se ha podido usar {}", mod, e);
        }
    }
}
