package com.hcuadrado428.purgatorio;

import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * La partida congelada sin apagar el servidor: nadie que juegue se mueve, pega ni recibe daño, los mobs se quedan como estatuas
 * y no corre ningún reloj. Se guarda con el evento, así que un reinicio no la quita. Los admins siguen a lo suyo.
 */
public final class Pausa {
    /** Lo que alguien puede apartarse de su sitio antes de devolverlo: el agua y los empujones mueven un poco. */
    private static final double SUELTO = 0.8;
    private static final int AVISO = 5;

    private static final Map<UUID, Vec3> sitios = new HashMap<>();
    private static ServerBossEvent barra;
    /** Ticks que faltan para seguir, o -1 si no se ha pedido. */
    private static int seguir = -1;

    private Pausa() {}

    static boolean en(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        return datos.enMarcha && datos.pausa >= 0;
    }

    /** Este jugador no puede hacer nada ahora mismo. */
    private static boolean quieto(Player p) {
        return p instanceof ServerPlayer s && en(s.server) && Arena.participa(s);
    }

    static boolean poner(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        if (!datos.enMarcha || en(server)) return false;
        datos.pausa = server.overworld().getGameTime();
        seguir = -1;
        Arena.tickZona(server, datos);
        DatosEvento.escribir(server);
        Evento.titulo(server, Component.translatable("purgatorio.pausa").withStyle(ChatFormatting.AQUA), Component.translatable("purgatorio.pausa.sub").withStyle(ChatFormatting.GRAY));
        Evento.sonido(server, SoundEvents.BEACON_DEACTIVATE, 0.8F, 1F);
        return true;
    }

    /** Sigue tras una cuenta atrás corta, para que nadie empiece de espaldas. */
    static boolean seguir(MinecraftServer server) {
        if (!en(server) || seguir >= 0) return false;
        seguir = AVISO * 20;
        return true;
    }

    /** Se acaba la partida: no queda nada que congelar. */
    static void olvidar(MinecraftServer server) {
        DatosEvento.de(server).pausa = -1;
        soltar(server);
    }

    private static void soltar(MinecraftServer server) {
        seguir = -1;
        sitios.clear();
        if (barra != null) barra.removeAllPlayers();
        barra = null;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) Red.enviar(p, new Red.Quieto(false));
    }

    static void alTick(MinecraftServer server) {
        if (!en(server)) return;
        Arena.pararRelojes();
        if (seguir >= 0) {
            if (seguir == 0) {
                reanudar(server);
                return;
            }
            if (seguir % 20 == 0) {
                Evento.titulo(server, Component.literal(String.valueOf(seguir / 20)).withStyle(ChatFormatting.AQUA), Component.translatable("purgatorio.pausa.cuenta").withStyle(ChatFormatting.GRAY));
                Evento.sonido(server, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 1F, 0.8F);
            }
            seguir--;
        }
        if (barra == null) barra = new ServerBossEvent(Component.translatable("purgatorio.pausa"), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            barra.addPlayer(p);
            if (Arena.participa(p) && p.isAlive() && p.level().dimension() == Arena.DIMENSION) sujetar(p);
            else sitios.remove(p.getUUID());
        }
    }

    private static void sujetar(ServerPlayer p) {
        Vec3 sitio = sitios.get(p.getUUID());
        p.resetFallDistance();
        if (sitio == null) {
            p.stopRiding();
            p.stopFallFlying();
            p.closeContainer();
            p.stopUsingItem();
            sitios.put(p.getUUID(), p.position());
            Red.enviar(p, new Red.Quieto(true));
            return;
        }
        double x = p.getX() - sitio.x, z = p.getZ() - sitio.z;
        // Quien estaba en el aire cae en su sitio, sin hacerse daño.
        if (x * x + z * z < SUELTO * SUELTO) {
            if (p.getY() < sitio.y) sitios.put(p.getUUID(), new Vec3(sitio.x, p.getY(), sitio.z));
            if (p.getY() <= sitio.y + 1.5) return;
        }
        p.connection.teleport(sitio.x, sitio.y, sitio.z, p.getYRot(), p.getXRot());
    }

    private static void reanudar(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        long parado = server.overworld().getGameTime() - datos.pausa;
        // Los cofres y los suministros van por la hora del mundo, que no se ha parado.
        for (Cofres.Cofre c : datos.cofres.values()) {
            if (c.proxima > datos.pausa) c.proxima += parado;
            if (c.abre > datos.pausa) c.abre += parado;
        }
        datos.pausa = -1;
        soltar(server);
        Arena.tickZona(server, datos);
        DatosEvento.escribir(server);
        Evento.titulo(server, Component.translatable("purgatorio.pausa.fin").withStyle(ChatFormatting.DARK_RED), Component.empty());
        Evento.sonido(server, SoundEvents.BEACON_ACTIVATE, 0.8F, 1F);
    }

    // ---------------------------------------------------------------- lo que no se puede hacer

    /** Un mob que no hace su tick ni anda, ni apunta, ni explota. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void alVivir(LivingEvent.LivingTickEvent e) {
        LivingEntity v = e.getEntity();
        if (!(v instanceof Player) && v.level().dimension() == Arena.DIMENSION && v.getServer() != null && en(v.getServer())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void alAtacar(LivingAttackEvent e) {
        if (e.getEntity().getServer() == null || e.getEntity().level().dimension() != Arena.DIMENSION || !en(e.getEntity().getServer())) return;
        // Un admin sí puede limpiar mobs mientras tanto.
        if (e.getSource().getEntity() instanceof ServerPlayer p && !Arena.participa(p) && !(e.getEntity() instanceof Player)) return;
        if (!e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void alPegar(AttackEntityEvent e) {
        if (quieto(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void alUsar(PlayerInteractEvent.RightClickBlock e) {
        if (quieto(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void alUsar(PlayerInteractEvent.RightClickItem e) {
        if (quieto(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void alUsar(PlayerInteractEvent.LeftClickBlock e) {
        if (quieto(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void alUsar(PlayerInteractEvent.EntityInteract e) {
        if (quieto(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void alUsar(PlayerInteractEvent.EntityInteractSpecific e) {
        if (quieto(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void alRomper(BlockEvent.BreakEvent e) {
        if (quieto(e.getPlayer())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void alSalir(PlayerEvent.PlayerLoggedOutEvent e) {
        sitios.remove(e.getEntity().getUUID());
        if (barra != null && e.getEntity() instanceof ServerPlayer p) barra.removePlayer(p);
    }

    @SubscribeEvent
    public static void alCerrar(ServerStoppedEvent e) {
        sitios.clear();
        barra = null;
        seguir = -1;
    }

    /** Sin esto, disparar en pausa gastaría balas. Por reflexión, para no depender de TaCZ. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void enganchar() {
        if (!ModList.get().isLoaded("tacz")) return;
        try {
            Class<?> disparo = Class.forName("com.tacz.guns.api.event.common.GunFireEvent");
            Method tirador = disparo.getMethod("getShooter");
            MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, (Class) disparo, e -> {
                try {
                    if (((Event) e).isCancelable() && tirador.invoke(e) instanceof ServerPlayer p && quieto(p)) ((Event) e).setCanceled(true);
                } catch (ReflectiveOperationException x) {
                    LogUtils.getLogger().error("Purgatorio: no se ha podido parar un disparo", x);
                }
            });
        } catch (ReflectiveOperationException | LinkageError e) {
            LogUtils.getLogger().warn("Purgatorio: con esta versión de TaCZ se puede disparar en pausa, aunque no hace daño");
        }
    }
}
