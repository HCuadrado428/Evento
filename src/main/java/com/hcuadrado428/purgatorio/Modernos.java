package com.hcuadrado428.purgatorio;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * Lo que Vanilla Backport (opcional) trae de versiones nuevas: lanzas, cobre y bolsas para los cofres.
 * Registra sus objetos con el espacio de nombres de Minecraft, así que se buscan por nombre.
 */
public final class Modernos {
    private record Def(int peso, String id) {}

    /** El cobre queda entre la piedra y la malla. La lanza de netherita, los arneses y lo que vuela se quedan fuera. */
    private static final List<Def> OBJETOS = List.of(
            new Def(6, "stone_spear"), new Def(4, "copper_spear"), new Def(3, "iron_spear"), new Def(1, "diamond_spear"),
            new Def(3, "copper_sword"), new Def(3, "copper_axe"), new Def(2, "copper_pickaxe"),
            new Def(3, "copper_helmet"), new Def(3, "copper_chestplate"), new Def(3, "copper_leggings"), new Def(3, "copper_boots"),
            new Def(2, "brown_bundle"));

    private Modernos() {}

    static boolean hay() {
        return ModList.get().isLoaded("vanillabackport");
    }

    private static String nombre(ItemStack s) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
        return id != null && id.getNamespace().equals("minecraft") ? id.getPath() : "";
    }

    /** Si es de vanilla (o de Vanilla Backport) y su nombre empieza así: "iron_", "diamond_"... */
    static boolean de(ItemStack s, String material) {
        return nombre(s).startsWith(material);
    }

    static boolean esLanza(ItemStack s) {
        return nombre(s).endsWith("_spear");
    }

    /** Piedra, cuero y cobre: lo que no merece estar en un punto caliente, salga más o menos. */
    static boolean corriente(ItemStack s) {
        String n = nombre(s);
        return n.startsWith("stone_") || n.startsWith("copper_") || n.startsWith("leather_");
    }

    /** Añade lo nuevo y baja un poco el cuero y la piedra, para que la comida salga casi igual que antes. */
    static void sumar(List<ItemStack> botin) {
        if (!hay()) return;
        for (ItemStack s : botin) if (corriente(s) && Cofres.peso(s) == 8) Cofres.conPeso(s, 6);
        for (Def d : OBJETOS) {
            ResourceLocation id = new ResourceLocation(d.id);
            if (ForgeRegistries.ITEMS.containsKey(id)) botin.add(Cofres.conPeso(new ItemStack(ForgeRegistries.ITEMS.getValue(id)), d.peso));
        }
    }

    /**
     * La barra localizadora señala a todos los jugadores: es un minimapa con otra forma. Con la regla apagada
     * el servidor no manda la posición de nadie.
     */
    static void apagarLocalizador(MinecraftServer server) {
        if (!hay()) return;
        GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
            @Override
            public void visitBoolean(GameRules.Key<GameRules.BooleanValue> k, GameRules.Type<GameRules.BooleanValue> t) {
                if (k.getId().equals("locatorBar")) server.getGameRules().getRule(k).set(false, server);
            }
        });
    }

    /** Una carga pega según la velocidad: a caballo o cayendo mataría de un golpe a cualquiera. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void alHerir(LivingHurtEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getSource().getDirectEntity() instanceof ServerPlayer otro) || !Arena.participa(p)) return;
        if (!esLanza(otro.isUsingItem() ? otro.getUseItem() : otro.getMainHandItem())) return;
        e.setAmount(Math.min(e.getAmount(), Config.LANZA_MAXIMO.get().floatValue()));
    }

    /** Las lanzas empujan aunque el golpe no valga. Ni en tregua ni recién aparecido puede tirarte nadie a la lava. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void alEmpujar(LivingKnockBackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !Arena.participa(p)) return;
        boolean herido = p.hurtTime > 0 && p.hurtTime == p.hurtDuration;
        if (!herido && Arena.intocable(p)) e.setCanceled(true);
    }
}
