package com.hcuadrado428.purgatorio;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.WorldData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.util.ArrayList;
import java.util.List;

/** Mobs vanilla retocados, que solo salen cuando lo pide un admin. Los que aparecen solos están en {@link Fauna}. */
public final class Mobs {
    private static final String MARCA = "purgatorio_mob";
    private Mobs() {}

    public enum Tipo {
        ZOMBI("zombi", EntityType.ZOMBIE),
        ESQUELETO("esqueleto", EntityType.SKELETON),
        ARANA("arana", EntityType.SPIDER),
        CREEPER("creeper", EntityType.CREEPER),
        ELITE("elite", EntityType.HUSK);

        public final String id;
        final EntityType<? extends Mob> entidad;

        Tipo(String id, EntityType<? extends Mob> entidad) {
            this.id = id;
            this.entidad = entidad;
        }
    }

    static boolean pacifico(MinecraftServer server) {
        return Arena.nivel(server).getDifficulty() == Difficulty.PEACEFUL;
    }

    private static List<ServerPlayer> objetivos(MinecraftServer server) {
        return Arena.nivel(server).players().stream().filter(p -> (Arena.participa(p) || Arena.visita(p)) && p.isAlive()).toList();
    }

    /** Aparecen repartidos alrededor de quienes juegan, a entre 18 y 34 bloques. Con tipo null, mezclados. */
    static int oleada(MinecraftServer server, Tipo tipo, int cantidad) {
        List<ServerPlayer> jugadores = objetivos(server);
        if (jugadores.isEmpty() || pacifico(server)) return 0;
        ServerLevel nivel = Arena.nivel(server);
        int n = 0;
        for (int i = 0; i < cantidad * 12 && n < cantidad; i++) {
            Vec3 c = jugadores.get(i % jugadores.size()).position();
            double a = nivel.getRandom().nextDouble() * Math.PI * 2, d = 18 + nivel.getRandom().nextDouble() * 16;
            BlockPos pos = Arena.cerca(nivel, c, c.x + Math.cos(a) * d, c.z + Math.sin(a) * d);
            if (pos == null || !nivel.getWorldBorder().isWithinBounds(pos)) continue;
            float r = nivel.getRandom().nextFloat();
            Tipo t = tipo != null ? tipo : r < 0.4F ? Tipo.ZOMBI : r < 0.65F ? Tipo.ESQUELETO : r < 0.82F ? Tipo.ARANA : r < 0.97F ? Tipo.CREEPER : Tipo.ELITE;
            if (crear(nivel, t, pos) != null) n++;
        }
        return n;
    }

    static Mob crear(ServerLevel nivel, Tipo tipo, BlockPos pos) {
        Mob m = tipo.entidad.create(nivel);
        if (m == null) return null;
        m.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, nivel.getRandom().nextFloat() * 360F, 0F);
        net.minecraftforge.event.ForgeEventFactory.onFinalizeSpawn(m, nivel, nivel.getCurrentDifficultyAt(pos), MobSpawnType.COMMAND, null, null);
        if (m.isPassenger()) m.stopRiding();
        for (EquipmentSlot s : EquipmentSlot.values()) {
            m.setItemSlot(s, ItemStack.EMPTY);
            m.setDropChance(s, 0F);
        }
        if (m instanceof Zombie z) z.setBaby(false);
        switch (tipo) {
            case ZOMBI -> {
                poner(m, Attributes.MOVEMENT_SPEED, 0.36);
                poner(m, Attributes.MAX_HEALTH, 12);
                poner(m, Attributes.FOLLOW_RANGE, 40);
            }
            case ESQUELETO -> {
                poner(m, Attributes.FOLLOW_RANGE, 48);
                ItemStack arco = new ItemStack(Items.BOW);
                arco.enchant(Enchantments.POWER_ARROWS, 1);
                m.setItemSlot(EquipmentSlot.MAINHAND, arco);
            }
            case ARANA -> poner(m, Attributes.MOVEMENT_SPEED, 0.34);
            case CREEPER -> {
                poner(m, Attributes.MOVEMENT_SPEED, 0.29);
                CompoundTag t = new CompoundTag();
                m.addAdditionalSaveData(t);
                t.putShort("Fuse", (short) 16);
                m.readAdditionalSaveData(t);
            }
            case ELITE -> {
                poner(m, Attributes.MAX_HEALTH, 70);
                poner(m, Attributes.ATTACK_DAMAGE, 7);
                poner(m, Attributes.KNOCKBACK_RESISTANCE, 0.7);
                poner(m, Attributes.FOLLOW_RANGE, 40);
                Item[] ropa = {Items.IRON_BOOTS, Items.IRON_LEGGINGS, Items.IRON_CHESTPLATE, Items.GOLDEN_HELMET};
                EquipmentSlot[] huecos = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
                for (int i = 0; i < 4; i++) m.setItemSlot(huecos[i], new ItemStack(ropa[i]));
                m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
                m.setCustomName(Component.translatable("purgatorio.mob.elite"));
            }
        }
        for (EquipmentSlot s : EquipmentSlot.values()) m.setDropChance(s, 0F);
        m.setHealth(m.getMaxHealth());
        m.getPersistentData().putString(MARCA, tipo.id);
        return nivel.addFreshEntity(m) ? m : null;
    }

    private static void poner(Mob m, Attribute a, double valor) {
        if (m.getAttribute(a) != null) m.getAttribute(a).setBaseValue(valor);
    }

    private static boolean es(Entity e, Tipo t) {
        return e != null && e.getPersistentData().getString(MARCA).equals(t.id);
    }

    private static List<Entity> vivos(MinecraftServer server) {
        List<Entity> l = new ArrayList<>();
        for (Entity e : Arena.nivel(server).getAllEntities()) if (e.isAlive() && e.getPersistentData().contains(MARCA)) l.add(e);
        return l;
    }

    static int limpiar(MinecraftServer server) {
        mantener(server, 0);
        List<Entity> l = vivos(server);
        l.forEach(Entity::discard);
        return l.size() + Fauna.parar(server) + (Jefe.quitar(server) ? 1 : 0);
    }

    /** Cuántos mantener cerca de los jugadores; 0 = ninguno. */
    static void mantener(MinecraftServer server, int cantidad) {
        DatosEvento datos = DatosEvento.de(server);
        datos.mantener = cantidad;
        datos.setDirty();
    }

    static void alTick(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        if (datos.mantener <= 0 || server.getTickCount() % 100 != 0 || !datos.enMarcha) return;
        int faltan = datos.mantener - vivos(server).size();
        if (faltan > 0) oleada(server, null, Math.min(faltan, 6));
    }

    // ---------------------------------------------------------------- comportamiento

    @SubscribeEvent
    public static void alHerir(LivingHurtEvent e) {
        Entity causante = e.getSource().getEntity();
        if (es(causante, Tipo.ESQUELETO) && e.getSource().getDirectEntity() instanceof AbstractArrow) {
            e.getEntity().addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), causante);
        } else if (es(causante, Tipo.ARANA) && e.getEntity() instanceof ServerPlayer p && p.getRandom().nextFloat() < 0.35F) {
            BlockPos pos = p.blockPosition();
            if (p.level().getBlockState(pos).isAir()) p.level().setBlockAndUpdate(pos, Blocks.COBWEB.defaultBlockState());
        }
    }

    /**
     * En la arena ningún mob cambia bloques, diga lo que diga mobGriefing en el resto del servidor: ni creepers, ni endermen,
     * ni los dinosaurios que embisten. Y el juego no busca dónde hacer salir mobs por su cuenta: los biomas de la arena no tienen ninguno,
     * de eso se ocupa {@link Fauna}, y con mucha gente repartida se iba en ello un tercio de cada tick.
     * Las reglas son de todo el servidor, así que a la arena se le da una copia que solo cambia esas dos.
     */
    @SubscribeEvent
    public static void alCargarNivel(LevelEvent.Load e) {
        if (!(e.getLevel() instanceof ServerLevel nivel) || nivel.dimension() != Arena.DIMENSION) return;
        WorldData mundo = nivel.getServer().getWorldData();
        GameRules quietos = new GameRules();
        quietos.getRule(GameRules.RULE_MOBGRIEFING).set(false, null);
        quietos.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        GameRules reglas = new GameRules() {
            @Override
            public <T extends GameRules.Value<T>> T getRule(GameRules.Key<T> k) {
                return (RULE_MOBGRIEFING.equals(k) || RULE_DOMOBSPAWNING.equals(k) ? quietos : mundo.getGameRules()).getRule(k);
            }
        };
        ObfuscationReflectionHelper.setPrivateValue(Level.class, nivel, new DerivedLevelData(mundo, mundo.overworldData()) {
            @Override
            public GameRules getGameRules() {
                return reglas;
            }
        }, "f_46442_");
    }

    @SubscribeEvent
    public static void alSoltar(LivingDropsEvent e) {
        if (!es(e.getEntity(), Tipo.ELITE) || !(e.getEntity().level() instanceof ServerLevel nivel)) return;
        List<ItemStack> botin = Cofres.botin(DatosEvento.de(nivel.getServer())).stream().filter(s -> !Armas.esArma(s)).toList();
        for (int i = 0; i < 3 && !botin.isEmpty(); i++) {
            e.getDrops().add(new ItemEntity(nivel, e.getEntity().getX(), e.getEntity().getY(), e.getEntity().getZ(), Cofres.sacar(botin, nivel.getRandom())));
        }
    }
}
