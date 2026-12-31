package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.mapa.Mapa;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.VanillaGameEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * El jefe de la plaza: el Sculksaur de Archie's Dinosaurs. Solo sale cuando lo llama un admin, no se aleja de ella y al caer
 * deja un cofre que se disputa. Sigue ahí, con la vida que le quedara, si se reinicia el servidor.
 */
public final class Jefe {
    private static final ResourceLocation TIPO = new ResourceLocation("ec_ad", "sculksaur");
    /** Marca del que hemos llamado nosotros, y dentro, el daño que le ha hecho cada uno. */
    private static final String MARCA = "purgatorio_jefe";
    /** Lo que puede apartarse del centro, y hasta dónde no se le mete nadie por medio. */
    private static final int TERRENO = 60, DESPEJADO = 90;
    /** Segundos sin rastro de él, con su sitio cargado, hasta darlo por perdido. */
    private static final int PERDIDO = 10;
    private static int sinRastro;

    private Jefe() {}

    // ---------------------------------------------------------------- órdenes

    /** Lo hace salir del suelo. Con vida 0, la que toque por los que juegan. Devuelve por qué no se puede, o null si ha salido. */
    @SuppressWarnings("unchecked")
    static String llamar(MinecraftServer server, int vida) {
        DatosEvento datos = DatosEvento.de(server);
        ServerLevel nivel = Arena.nivel(server);
        if (!ForgeRegistries.ENTITY_TYPES.containsKey(TIPO)) return "jefe.mod";
        if (Mobs.pacifico(server)) return "mobs.pacifico";
        if (datos.jefe != null) return "jefe";
        if (nivel.getWorldBorder().getDistanceToBorder(0, 0) < 24) return "jefe.zona";
        Mob m = ((EntityType<? extends Mob>) ForgeRegistries.ENTITY_TYPES.getValue(TIPO)).create(nivel);
        BlockPos pos = m == null ? null : sitio(nivel, m);
        if (pos == null) return "jefe.sitio";
        despejar(server);
        m.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, nivel.getRandom().nextFloat() * 360F, 0F);
        // Con este motivo hace su animación de salir del suelo.
        ForgeEventFactory.onFinalizeSpawn(m, nivel, nivel.getCurrentDifficultyAt(pos), MobSpawnType.TRIGGERED, null, null);
        m.setPersistenceRequired();
        AttributeInstance a = m.getAttribute(Attributes.MAX_HEALTH);
        long juegan = nivel.players().stream().filter(Arena::participa).count();
        if (a != null) a.setBaseValue(Math.min(1024, vida > 0 ? vida : Config.VIDA_JEFE.get() + Config.VIDA_JEFE_JUGADOR.get() * juegan));
        m.setHealth(m.getMaxHealth());
        m.getPersistentData().put(MARCA, new CompoundTag());
        datos.jefe = m.getUUID();
        datos.jefeEn = pos;
        sinRastro = 0;
        if (!nivel.addFreshEntity(m)) {
            datos.jefe = null;
            return "jefe.sitio";
        }
        DatosEvento.escribir(server);
        Evento.titulo(server, Component.translatable("purgatorio.jefe").withStyle(ChatFormatting.DARK_AQUA), Component.translatable("purgatorio.jefe.sub").withStyle(ChatFormatting.GRAY));
        // El cartel dura poco: por el chat queda dicho dónde está, qué se gana y cómo se le hace daño.
        server.getPlayerList().broadcastSystemMessage(Component.translatable("purgatorio.jefe.aviso").withStyle(ChatFormatting.AQUA), false);
        Evento.sonido(server, Sonidos.ALARMA, 1F, 0.8F);
        return null;
    }

    static boolean quitar(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        if (datos.jefe == null) return false;
        Entity e = Arena.nivel(server).getEntity(datos.jefe);
        // Si ahora mismo no está cargado, ya no vuelve a entrar: lo mira alCargar.
        olvidar(server);
        if (e != null) e.discard();
        return true;
    }

    private static void olvidar(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        datos.jefe = null;
        datos.jefeEn = null;
        DatosEvento.escribir(server);
    }

    /** Suelo llano de la plaza donde quepa entero, lejos del arco si se puede. */
    private static BlockPos sitio(ServerLevel nivel, Mob m) {
        double ancho = Math.max(3.5, m.getBbWidth() / 2 + 1.5);
        for (int k = 0; k < 120; k++) {
            double g = nivel.getRandom().nextDouble() * Math.PI * 2, d = k < 90 ? 12 + nivel.getRandom().nextDouble() * 14 : nivel.getRandom().nextDouble() * 40;
            BlockPos b = Arena.superficie(nivel, Math.cos(g) * d, Math.sin(g) * d);
            if (b == null || Math.abs(b.getY() - Mapa.pie(b.getX(), b.getZ())) > 1) continue;
            Vec3 v = Vec3.atBottomCenterOf(b);
            AABB caja = new AABB(v.x - ancho, v.y + 0.01, v.z - ancho, v.x + ancho, v.y + Math.max(5, m.getBbHeight()), v.z + ancho);
            // Todo hueco por encima y todo firme por debajo.
            if (nivel.noCollision(caja) && BlockPos.betweenClosedStream(caja.deflate(0.4, 0, 0.4)).filter(q -> q.getY() == b.getY()).allMatch(q -> nivel.getBlockState(q.below()).isSolid())) return b;
        }
        return null;
    }

    /** Oye a cualquiera y se entretendría con las gallinas: fuera lo que haya alrededor. */
    private static void despejar(MinecraftServer server) {
        for (Mob m : Fauna.vivos(server)) if (Math.hypot(m.getX(), m.getZ()) < DESPEJADO && enSuperficie(m)) m.discard();
    }

    private static boolean enSuperficie(Entity e) {
        return e.getY() > Mapa.pie(e.getBlockX(), e.getBlockZ()) - 6;
    }

    /** Si ahí manda él y no debe aparecer nadie más. */
    static boolean suyo(MinecraftServer server, double x, double z) {
        return DatosEvento.de(server).jefe != null && Math.hypot(x, z) < DESPEJADO;
    }

    // ---------------------------------------------------------------- en la plaza

    static void alTick(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        if (datos.jefe == null || server.getTickCount() % 20 != 3) return;
        ServerLevel nivel = Arena.nivel(server);
        if (!(nivel.getEntity(datos.jefe) instanceof Mob m) || !m.isAlive()) {
            if (datos.jefeEn != null && nivel.isPositionEntityTicking(datos.jefeEn) && ++sinRastro > PERDIDO) olvidar(server);
            return;
        }
        sinRastro = 0;
        if (Math.hypot(m.getX(), m.getZ()) > TERRENO || !enSuperficie(m)) volver(nivel, m);
        if (!m.blockPosition().equals(datos.jefeEn)) {
            datos.jefeEn = m.blockPosition();
            datos.setDirty();
        }
    }

    /** Lo han sacado de la plaza: vuelve a ella y se le pasa el enfado. */
    private static void volver(ServerLevel nivel, Mob m) {
        BlockPos b = sitio(nivel, m);
        if (b == null) return;
        m.setTarget(null);
        m.getNavigation().stop();
        m.teleportTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5);
        m.playAmbientSound();
    }

    private static boolean es(Entity e) {
        return e instanceof Mob && e.getPersistentData().contains(MARCA);
    }

    /** El que se quitó mientras su trozo de mapa estaba sin cargar. */
    @SubscribeEvent
    public static void alCargar(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() && e.getLevel() instanceof ServerLevel nivel && es(e.getEntity()) && !e.getEntity().getUUID().equals(DatosEvento.de(nivel.getServer()).jefe)) e.setCanceled(true);
    }

    /** Caza de oído. Mientras está en la plaza solo le llega el ruido que hacen los jugadores. */
    @SubscribeEvent
    public static void alSonar(VanillaGameEvent e) {
        if (!(e.getLevel() instanceof ServerLevel nivel) || nivel.dimension() != Arena.DIMENSION) return;
        Entity quien = e.getCause();
        if (quien != null && !es(quien) && !(quien instanceof Player) && !(quien instanceof net.minecraft.world.entity.projectile.Projectile p && p.getOwner() instanceof Player)
                && suyo(nivel.getServer(), e.getEventPosition().x, e.getEventPosition().z)) e.setCanceled(true);
    }

    // ---------------------------------------------------------------- pelea

    /**
     * Está pensado para gente con armadura de diamante. Con sus seis verrugas enteras solo le entra una décima parte del daño, y cada
     * una que se revienta, pegándole en ella o con una flecha, quita algo de esa coraza. Aquí empieza dejando pasar cuatro.
     */
    @SubscribeEvent
    public static void alHerir(LivingHurtEvent e) {
        if (e.getEntity() instanceof ServerPlayer && es(e.getSource().getEntity())) e.setAmount((float) (e.getAmount() * Config.FUERZA_JEFE.get()));
        else if (es(e.getEntity())) {
            int v = verrugas(e.getEntity());
            e.setAmount(e.getAmount() * (1 - 0.1F * v) / (1 - 0.15F * v));
        }
    }

    /** Las que le quedan enteras. */
    static int verrugas(Entity e) {
        int n = 0;
        try {
            var m = e.getClass().getMethod("hasWartGroup", int.class);
            for (int i = 0; i < 6; i++) if ((boolean) m.invoke(e, i)) n++;
        } catch (ReflectiveOperationException x) {
            return 0;
        }
        return n;
    }

    /** Se apunta en él, así que un reinicio no lo borra. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void alDanar(LivingDamageEvent e) {
        if (!es(e.getEntity()) || !(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        CompoundTag t = e.getEntity().getPersistentData().getCompound(MARCA);
        t.putFloat(p.getGameProfile().getName(), t.getFloat(p.getGameProfile().getName()) + Math.min(e.getAmount(), e.getEntity().getHealth()));
    }

    /** Con sus piezas se fabrica una armadura que dejaría atrás a las de los cofres. */
    @SubscribeEvent
    public static void alSoltar(LivingDropsEvent e) {
        if (es(e.getEntity())) e.getDrops().clear();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void alMorir(LivingDeathEvent e) {
        if (!es(e.getEntity()) || !(e.getEntity().level() instanceof ServerLevel nivel)) return;
        MinecraftServer server = nivel.getServer();
        olvidar(server);
        BlockPos pos = Arena.superficie(nivel, e.getEntity().getX(), e.getEntity().getZ());
        if (pos == null) pos = e.getEntity().blockPosition();
        Component donde = Cofres.trofeo(server, pos);
        Evento.titulo(server, Component.translatable("purgatorio.jefe.caido").withStyle(ChatFormatting.GOLD), donde.copy().withStyle(ChatFormatting.GRAY));
        CompoundTag t = e.getEntity().getPersistentData().getCompound(MARCA);
        List<String> l = t.getAllKeys().stream().sorted(Comparator.comparingDouble((String n) -> -t.getFloat(n))).limit(3).toList();
        MutableComponent texto = e.getSource().getEntity() instanceof ServerPlayer p ? Component.translatable("purgatorio.jefe.remata", p.getGameProfile().getName()) : Component.translatable("purgatorio.jefe.cae");
        if (!l.isEmpty()) texto.append(" ").append(Component.translatable("purgatorio.jefe.dano", String.join(", ", l.stream().map(n -> n + " " + Math.round(t.getFloat(n))).toList())));
        server.getPlayerList().broadcastSystemMessage(texto.withStyle(ChatFormatting.GOLD), false);
        server.getPlayerList().broadcastSystemMessage(Component.translatable("purgatorio.jefe.loot", donde).withStyle(ChatFormatting.LIGHT_PURPLE), false);
    }
}
