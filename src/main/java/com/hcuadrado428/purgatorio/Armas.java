package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.monstruos.Monstruo;
import com.mojang.logging.LogUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Armas de TaCZ (opcional) para los cofres y ajuste de su daño en la arena.
 * <p>
 * Con los valores de fábrica un fusil mata en 0,15 s a quien no lleva armadura. Los factores de
 * {@link Config#FACTORES_ARMAS} lo llevan a 0,7-1 s sin armadura y 1,3-2,4 s con hierro completo.
 */
public final class Armas {
    private static final Logger LOG = LogUtils.getLogger();
    private static final ResourceLocation ARMA = new ResourceLocation("tacz", "modern_kinetic_gun");
    private static final ResourceLocation MUNICION = new ResourceLocation("tacz", "ammo");

    private record Def(int peso, String id, String calibre, int cargador, String modo) {}

    /** Solo siete calibres, para que la munición encontrada sirva a menudo. Fuera quedan ametralladoras, .50 y explosivos. */
    private static final List<Def> ARMAS = List.of(
            new Def(6, "glock_17", "9mm", 17, "SEMI"),
            new Def(6, "m9a4", "9mm", 17, "SEMI"),
            new Def(6, "m1911", "45acp", 7, "SEMI"),
            new Def(6, "db_short", "12g", 2, "SEMI"),
            new Def(3, "uzi", "9mm", 20, "AUTO"),
            new Def(3, "hk_mp5a5", "9mm", 30, "AUTO"),
            new Def(3, "ump45", "45acp", 25, "AUTO"),
            new Def(3, "m870", "12g", 5, "SEMI"),
            new Def(3, "sks_tactical", "762x39", 10, "SEMI"),
            new Def(3, "kar98", "792x57", 4, "SEMI"),
            new Def(1, "ak47", "762x39", 30, "AUTO"),
            new Def(1, "m4a1", "556x45", 30, "AUTO"),
            new Def(1, "scar_l", "556x45", 30, "AUTO"),
            new Def(1, "m700", "30_06", 5, "SEMI"));

    private Armas() {}

    static boolean hay() {
        return ModList.get().isLoaded("tacz") && ForgeRegistries.ITEMS.containsKey(ARMA) && ForgeRegistries.ITEMS.containsKey(MUNICION);
    }

    static boolean esArma(ItemStack s) {
        return ARMA.equals(ForgeRegistries.ITEMS.getKey(s.getItem()));
    }

    static boolean esMunicion(ItemStack s) {
        return MUNICION.equals(ForgeRegistries.ITEMS.getKey(s.getItem()));
    }

    /** Deja el cargador entre un tercio y dos tercios, con una bala como mínimo. */
    static void vaciarAMedias(ItemStack arma, RandomSource r) {
        CompoundTag t = arma.getTag();
        if (t == null || !t.contains("GunCurrentAmmoCount")) return;
        t.putInt("GunCurrentAmmoCount", Math.max(1, (int) Math.round(t.getInt("GunCurrentAmmoCount") * (0.33 + r.nextDouble() * 0.33))));
    }

    /** Armas cargadas y munición suelta que puede salir en los cofres. */
    static List<ItemStack> botin() {
        List<ItemStack> l = new ArrayList<>();
        if (!hay()) return l;
        for (Def d : ARMAS) l.add(Cofres.conPeso(arma(d), d.peso));
        l.add(Cofres.conPeso(municion("9mm", 30), 6));
        l.add(Cofres.conPeso(municion("45acp", 24), 5));
        l.add(Cofres.conPeso(municion("12g", 8), 5));
        l.add(Cofres.conPeso(municion("762x39", 24), 4));
        l.add(Cofres.conPeso(municion("792x57", 6), 3));
        l.add(Cofres.conPeso(municion("556x45", 30), 3));
        l.add(Cofres.conPeso(municion("30_06", 6), 2));
        return l;
    }

    private static ItemStack arma(Def d) {
        ItemStack s = new ItemStack(ForgeRegistries.ITEMS.getValue(ARMA));
        CompoundTag t = s.getOrCreateTag();
        t.putString("GunId", "tacz:" + d.id);
        t.putString("GunFireMode", d.modo);
        t.putInt("GunCurrentAmmoCount", d.cargador);
        return s;
    }

    private static ItemStack municion(String calibre, int cantidad) {
        Item i = ForgeRegistries.ITEMS.getValue(MUNICION);
        ItemStack s = new ItemStack(i, cantidad);
        s.getOrCreateTag().putString("AmmoId", "tacz:" + calibre);
        return s;
    }

    /** Un cargador de repuesto para un arma recién sacada del cofre, o vacío si no la conocemos. */
    static ItemStack repuesto(ItemStack arma) {
        if (arma.getTag() == null) return ItemStack.EMPTY;
        String id = arma.getTag().getString("GunId");
        for (Def d : ARMAS) if (id.equals("tacz:" + d.id)) return municion(d.calibre, d.cargador <= 7 ? d.cargador * 2 : d.cargador);
        return ItemStack.EMPTY;
    }

    // ---------------------------------------------------------------- daño

    private static Map<String, Float> factores;

    private static float factor(String arma) {
        if (factores == null) {
            Map<String, Float> m = new HashMap<>();
            for (String linea : Config.FACTORES_ARMAS.get()) {
                String[] p = linea.split("=");
                try {
                    if (p.length == 2) m.put(p[0].trim(), Float.parseFloat(p[1].trim()));
                } catch (NumberFormatException e) {
                    LOG.warn("Purgatorio: factor de arma no válido: {}", linea);
                }
            }
            factores = m;
        }
        return factores.getOrDefault(arma, factores.getOrDefault("*", 0.3F)) * Config.DANO_ARMAS.get().floatValue();
    }

    /** Al cambiar el archivo de configuración se vuelven a leer. */
    static void olvidarFactores() {
        factores = null;
    }

    /** El evento de TaCZ se usa por reflexión para no depender de él. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void enganchar() {
        if (!ModList.get().isLoaded("tacz")) return;
        try {
            Class<?> evento = Class.forName("com.tacz.guns.api.event.common.EntityHurtByGunEvent$Pre");
            Method herido = evento.getMethod("getHurtEntity"), arma = evento.getMethod("getGunId"), dano = evento.getMethod("getBaseAmount"),
                    ponerDano = evento.getMethod("setBaseAmount", float.class), cabeza = evento.getMethod("getHeadshotMultiplier"),
                    ponerCabeza = evento.getMethod("setHeadshotMultiplier", float.class);
            MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, false, (Class) evento, e -> {
                try {
                    Object blanco = herido.invoke(e);
                    if (blanco instanceof PartEntity<?> trozo) blanco = trozo.getParent();
                    // Con su daño de fábrica, un cargador de la pistola más floja se llevaba por delante a cualquiera de los de las backrooms.
                    if (blanco instanceof Monstruo) ponerDano.invoke(e, (float) dano.invoke(e) * Config.DANO_ARMAS_MONSTRUOS.get().floatValue());
                    if (!(blanco instanceof ServerPlayer p) || !Arena.participa(p)) return;
                    String id = ((ResourceLocation) arma.invoke(e)).toString();
                    ponerDano.invoke(e, (float) dano.invoke(e) * factor(id));
                    ponerCabeza.invoke(e, Math.min((float) cabeza.invoke(e), Config.CABEZA_MAXIMO.get().floatValue()));
                } catch (ReflectiveOperationException x) {
                    LOG.error("Purgatorio: no se ha podido ajustar el daño de un arma", x);
                }
            });
        } catch (ReflectiveOperationException | LinkageError e) {
            LOG.error("Purgatorio: esta versión de TaCZ no permite ajustar el daño: las armas harán el suyo de fábrica", e);
        }
    }

    /** Las armas salen de los cofres: en el evento no se fabrican. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void alUsarBloque(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !Arena.participa(p)) return;
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(e.getLevel().getBlockState(e.getPos()).getBlock());
        if (id != null && id.getNamespace().equals("tacz") && (id.getPath().equals("gun_smith_table") || id.getPath().startsWith("workbench"))) {
            e.setUseBlock(Event.Result.DENY);
        }
    }
}
