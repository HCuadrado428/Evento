package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.mapa.Mapa;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Los que viven en las cuevas, según el bioma de cada una. Pocos: tres o cuatro mansos y dos o tres hostiles por caverna,
 * que salen una sola vez, cuando alguien se acerca. De los grandes o los fuertes, dos. Los pide un admin y elige si son mansos, hostiles o de los dos.
 */
public final class Fauna {
    /** Partida o tanda a la que pertenece cada uno: los de otra se van al cargarse su chunk. */
    private static final String TANDA = "purgatorio_fauna", HOSTIL = "purgatorio_fauna_hostil";

    public enum Modo {
        NADA, PACIFICOS, HOSTILES, MEZCLA;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        boolean mansos() {
            return this == PACIFICOS || this == MEZCLA;
        }

        boolean hostiles() {
            return this == HOSTILES || this == MEZCLA;
        }
    }

    private record Bicho(EntityType<? extends Mob> tipo, int desde, int hasta, boolean agua, ItemStack mano) {}

    private static Bicho b(EntityType<? extends Mob> tipo, int desde, int hasta) {
        return new Bicho(tipo, desde, hasta, false, ItemStack.EMPTY);
    }

    private static Bicho agua(EntityType<? extends Mob> tipo, int desde, int hasta) {
        return new Bicho(tipo, desde, hasta, true, ItemStack.EMPTY);
    }

    private static Bicho con(EntityType<? extends Mob> tipo, int hasta, net.minecraft.world.item.Item mano) {
        return new Bicho(tipo, 2, hasta, false, new ItemStack(mano));
    }

    private static Bicho manso(String gruta) {
        return switch (gruta) {
            case "jardin" -> agua(EntityType.AXOLOTL, 3, 4);
            case "osario", "ruedo" -> b(EntityType.SKELETON_HORSE, 2, 2);
            case "mina" -> b(EntityType.PARROT, 3, 4);
            case "setas", "carmesi" -> b(EntityType.MOOSHROOM, 3, 4);
            case "raices" -> b(EntityType.SNIFFER, 2, 2);
            case "geoda" -> b(EntityType.ALLAY, 3, 4);
            case "glaciar" -> b(EntityType.FOX, 3, 4);
            case "templo" -> b(EntityType.CAMEL, 2, 2);
            case "magma", "distorsion" -> b(EntityType.STRIDER, 3, 4);
            case "mar" -> agua(EntityType.GLOW_SQUID, 3, 4);
            case "luciernagas" -> b(EntityType.FROG, 3, 4);
            case "arrecife" -> b(EntityType.TURTLE, 3, 4);
            case "panal" -> b(EntityType.BEE, 3, 4);
            default -> b(EntityType.BAT, 3, 4);
        };
    }

    private static Bicho hostil(String gruta) {
        return switch (gruta) {
            case "osario" -> con(EntityType.WITHER_SKELETON, 2, Items.STONE_SWORD);
            case "mina" -> con(EntityType.SKELETON, 3, Items.BOW);
            case "setas" -> b(EntityType.CREEPER, 2, 2);
            case "jardin" -> b(EntityType.SLIME, 2, 3);
            case "profunda" -> con(EntityType.VINDICATOR, 2, Items.IRON_AXE);
            case "glaciar" -> con(EntityType.STRAY, 3, Items.BOW);
            case "templo", "ruedo" -> b(EntityType.HUSK, 2, 3);
            case "magma" -> b(EntityType.MAGMA_CUBE, 2, 3);
            case "carmesi" -> b(EntityType.HOGLIN, 2, 2);
            case "distorsion" -> con(EntityType.PIGLIN, 3, Items.GOLDEN_SWORD);
            case "mar" -> new Bicho(EntityType.DROWNED, 2, 2, true, new ItemStack(Items.TRIDENT));
            case "geoda" -> b(EntityType.SILVERFISH, 3, 4);
            case "raices", "luciernagas", "arrecife", "panal" -> b(EntityType.SPIDER, 2, 3);
            default -> b(EntityType.ZOMBIE, 2, 3);
        };
    }

    private Fauna() {}

    // ---------------------------------------------------------------- órdenes

    /** Cambia lo que vive en las cuevas. Lo que hubiera se va. */
    static void poner(MinecraftServer server, Modo modo) {
        DatosEvento datos = DatosEvento.de(server);
        datos.fauna = modo;
        renovar(server);
    }

    /** Vacía las cuevas para que se vuelvan a poblar según se llega a ellas. */
    static int renovar(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        datos.faunaTanda++;
        datos.faunaMansos.clear();
        datos.faunaHostiles.clear();
        datos.setDirty();
        List<Entity> l = vivos(server);
        l.forEach(Entity::discard);
        return l.size();
    }

    static List<Entity> vivos(MinecraftServer server) {
        List<Entity> l = new ArrayList<>();
        for (Entity e : Arena.nivel(server).getAllEntities()) if (e.isAlive() && e.getPersistentData().contains(TANDA)) l.add(e);
        return l;
    }

    // ---------------------------------------------------------------- aparecer

    static void alTick(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        if (datos.fauna == Modo.NADA || server.getTickCount() % 40 != 11) return;
        ServerLevel nivel = Arena.nivel(server);
        boolean paz = Mobs.pacifico(server);
        for (ServerPlayer p : nivel.players()) {
            if (!p.isAlive() || !Arena.participa(p) && !Arena.visita(p)) continue;
            for (int i = 0; i < Mapa.cuantasCavernas(); i++) {
                boolean falta = datos.fauna.mansos() && !datos.faunaMansos.get(i) || datos.fauna.hostiles() && !paz && !datos.faunaHostiles.get(i);
                if (!falta || !Mapa.cercaDeCaverna(i, p.getX(), p.getY(), p.getZ(), 40)) continue;
                String g = Mapa.tipoCaverna(i);
                if (datos.fauna.mansos() && !datos.faunaMansos.get(i) && poblar(nivel, i, manso(g), false)) datos.faunaMansos.set(i);
                if (datos.fauna.hostiles() && !paz && !datos.faunaHostiles.get(i) && poblar(nivel, i, hostil(g), true)) datos.faunaHostiles.set(i);
                datos.setDirty();
            }
        }
    }

    /** Si no encuentra sitio ahora, por ejemplo porque aún no se ha cargado, lo vuelve a intentar luego. */
    private static boolean poblar(ServerLevel nivel, int caverna, Bicho q, boolean hostil) {
        Random r = new Random(nivel.getRandom().nextLong());
        int puestos = 0, quiero = q.desde + r.nextInt(q.hasta - q.desde + 1);
        for (int k = 0; k < 160 && puestos < quiero; k++) {
            BlockPos pos = Mapa.sitioEnCaverna(caverna, r, q.agua);
            if (pos == null || !nivel.isPositionEntityTicking(pos) || !nivel.getWorldBorder().isWithinBounds(pos)) continue;
            // Ni encima de alguien ni a la vista de quien acaba de entrar.
            if (nivel.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), 16, false) != null) continue;
            if (!q.agua) pos = Arena.hueco(nivel, pos, 3);
            else if (!nivel.getFluidState(pos).is(FluidTags.WATER)) continue;
            if (pos != null && crear(nivel, q, pos, hostil) != null) puestos++;
        }
        return puestos > 0;
    }

    private static Mob crear(ServerLevel nivel, Bicho q, BlockPos pos, boolean hostil) {
        Mob m = q.tipo.create(nivel);
        if (m == null) return null;
        m.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, nivel.getRandom().nextFloat() * 360F, 0F);
        if (m instanceof Slime s) s.setSize(2, true);
        if (!nivel.noCollision(m)) return null;
        if (m instanceof Zombie z) z.setBaby(false);
        if (m instanceof Fox f) f.setVariant(Fox.Type.SNOW);
        if (m instanceof MushroomCow v && nivel.getRandom().nextInt(3) == 0) v.setVariant(MushroomCow.MushroomType.BROWN);
        m.setItemSlot(EquipmentSlot.MAINHAND, q.mano.copy());
        for (EquipmentSlot s : EquipmentSlot.values()) m.setDropChance(s, 0F);
        // Nadie recoge del suelo lo que suelta un jugador al morir.
        m.setCanPickUpLoot(false);
        m.setPersistenceRequired();
        CompoundTag t = m.getPersistentData();
        t.putInt(TANDA, DatosEvento.de(nivel.getServer()).faunaTanda);
        t.putBoolean(HOSTIL, hostil);
        return nivel.addFreshEntity(m) ? m : null;
    }

    private static boolean es(Entity e, boolean hostil) {
        return e != null && e.getPersistentData().contains(TANDA) && e.getPersistentData().getBoolean(HOSTIL) == hostil;
    }

    // ---------------------------------------------------------------- comportamiento

    @SubscribeEvent
    public static void alCargar(EntityJoinLevelEvent e) {
        if (!e.loadedFromDisk() || !(e.getLevel() instanceof ServerLevel nivel) || !e.getEntity().getPersistentData().contains(TANDA)) return;
        if (e.getEntity().getPersistentData().getInt(TANDA) != DatosEvento.de(nivel.getServer()).faunaTanda) e.setCanceled(true);
    }

    /** Los mansos lo son de verdad: ni las abejas pican si se las molesta. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void alAtacar(LivingAttackEvent e) {
        if (e.getEntity() instanceof ServerPlayer && es(e.getSource().getEntity(), false)) e.setCanceled(true);
    }

    /** Los hostiles guardan algo de munición; los mansos dan solo lo suyo. */
    @SubscribeEvent
    public static void alSoltar(LivingDropsEvent e) {
        if (!es(e.getEntity(), true) || !(e.getEntity().level() instanceof ServerLevel nivel) || nivel.getRandom().nextFloat() > 0.6F) return;
        // Un cubo se parte en trozos que ya no son de la fauna: solo cuenta el primero.
        ItemStack balas = Cofres.balasSueltas(nivel.getServer(), nivel.getRandom());
        if (!balas.isEmpty()) e.getDrops().add(new ItemEntity(nivel, e.getEntity().getX(), e.getEntity().getY(), e.getEntity().getZ(), balas));
    }
}
