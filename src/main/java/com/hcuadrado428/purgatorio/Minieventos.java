package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.mapa.Mapa;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Lo que un admin lanza a mitad de partida: el derrumbe de las cuevas, el suministro que se disputa y el punto
 * caliente. Nada de esto empieza solo, y los tres siguen por donde iban si se reinicia el servidor.
 */
public final class Minieventos {
    static final int HAZ_SUMINISTRO = 0xFF7A1E, HAZ_CALIENTE = 0xFFD84A;
    private static final ResourceKey<DamageType> DERRUMBE = ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(Purgatorio.ID, "derrumbe"));
    private static final String RELOJ = "purgatorio_reloj";
    /** Cofres que tiene un punto caliente, contando los que ya hubiera. */
    private static final int COFRES_CALIENTES = 5;

    private static ServerBossEvent barraCuevas, barraCaliente;
    /** Segundos que lleva cada uno dentro desde que se cerraron. */
    private static final Map<UUID, Integer> atrapados = new HashMap<>();
    private static final Map<UUID, List<Red.Haz>> hacesEnviados = new HashMap<>();
    private static final Map<BlockPos, ArmorStand> relojes = new HashMap<>();

    private Minieventos() {}

    // ---------------------------------------------------------------- cuevas

    /** Empieza la cuenta para que se cierren. Con 0 minutos se cierran ya. */
    static void cerrarCuevas(MinecraftServer server, int minutos) {
        DatosEvento datos = DatosEvento.de(server);
        datos.cuevas = minutos * 1200;
        datos.setDirty();
        if (minutos == 0) {
            hundir(server, datos);
            return;
        }
        Evento.titulo(server, Component.translatable("purgatorio.cuevas.aviso").withStyle(ChatFormatting.RED),
                Component.translatable("purgatorio.cuevas.aviso.sub", minutos).withStyle(ChatFormatting.GRAY));
        Evento.sonido(server, Sonidos.CUEVAS_AVISO, 1F, 1F);
    }

    static boolean abrirCuevas(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        if (datos.cuevas < 0) return false;
        olvidarCuevas(datos);
        server.getPlayerList().broadcastSystemMessage(Component.translatable("purgatorio.cuevas.abiertas").withStyle(ChatFormatting.GREEN), false);
        return true;
    }

    private static void olvidarCuevas(DatosEvento datos) {
        datos.cuevas = -1;
        datos.setDirty();
        atrapados.clear();
        barraCuevas = quitar(barraCuevas);
    }

    private static void hundir(MinecraftServer server, DatosEvento datos) {
        datos.cuevas = 0;
        datos.setDirty();
        atrapados.clear();
        barraCuevas = quitar(barraCuevas);
        Evento.titulo(server, Component.translatable("purgatorio.cuevas.cerradas").withStyle(ChatFormatting.DARK_RED),
                Component.translatable("purgatorio.cuevas.cerradas.sub").withStyle(ChatFormatting.GRAY));
        Evento.sonido(server, Sonidos.CUEVAS_HUNDIDAS, 1F, 1F);
    }

    private static void tickCuevas(MinecraftServer server, DatosEvento datos) {
        if (datos.cuevas < 0) return;
        if (datos.cuevas > 0) {
            if (Evento.parado(server)) return;
            datos.cuevas--;
            if (datos.cuevas == 0) {
                hundir(server, datos);
                return;
            }
        }
        if (server.getTickCount() % 20 != 0) return;
        int quedan = (datos.cuevas + 19) / 20;
        if (datos.cuevas > 0) {
            datos.setDirty();
            if (quedan == 60) server.getPlayerList().broadcastSystemMessage(Component.translatable("purgatorio.cuevas.minuto").withStyle(ChatFormatting.RED), false);
            if (quedan <= 5) Evento.sonido(server, Sonidos.CUENTA, 1F, 1F);
            barraCuevas = barra(server, barraCuevas, Component.translatable("purgatorio.cuevas.barra", reloj(quedan)), BossEvent.BossBarColor.RED, Math.min(1F, quedan / 300F));
        }
        ServerLevel nivel = Arena.nivel(server);
        for (ServerPlayer p : List.copyOf(nivel.players())) {
            boolean juega = Arena.participa(p);
            if (!p.isAlive() || !juega && !Arena.visita(p)) continue;
            if (!Mapa.bajoTecho(p.getBlockX(), p.getBlockY(), p.getBlockZ())) {
                // Asomarse un momento no pone el contador a cero.
                if (datos.cuevas == 0) atrapados.computeIfPresent(p.getUUID(), (id, n) -> n <= 3 ? null : n - 3);
                continue;
            }
            BlockPos salida = Mapa.salidaCercana(p.getBlockX(), p.getBlockZ());
            int lejos = (int) Math.hypot(salida.getX() - p.getX(), salida.getZ() - p.getZ());
            MutableComponent aviso = Backrooms.dentro(p) ? Component.translatable(datos.cuevas > 0 ? "purgatorio.backrooms.cierran" : "purgatorio.backrooms.cerradas", reloj(quedan)).withStyle(datos.cuevas > 0 ? ChatFormatting.YELLOW : ChatFormatting.RED)
                    : datos.cuevas > 0 ? Component.translatable("purgatorio.cuevas.sal", reloj(quedan), salida.getX(), salida.getZ(), lejos).withStyle(ChatFormatting.YELLOW)
                    : Component.translatable("purgatorio.cuevas.fuera", salida.getX(), salida.getZ(), lejos).withStyle(ChatFormatting.RED);
            p.displayClientMessage(aviso, true);
            if (datos.cuevas > 0) continue;
            nivel.sendParticles(p, new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.DEEPSLATE.defaultBlockState()), false, p.getX(), p.getY() + 3, p.getZ(), 24, 3, 0.6, 3, 0);
            if (server.getTickCount() % 60 == 0) p.playNotifySound(SoundEvents.DEEPSLATE_BREAK, SoundSource.AMBIENT, 1F, 0.5F);
            if (!juega) continue;
            // Empieza suave y aprieta: medio corazón por segundo, y medio más cada diez segundos.
            int n = atrapados.merge(p.getUUID(), 1, Integer::sum);
            p.hurt(new DamageSource(nivel.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DERRUMBE)), 1 + n / 10);
        }
    }

    // ---------------------------------------------------------------- punto caliente

    /** Con {@code id} null elige un sitio al azar. Devuelve el elegido, o null si no hay ninguno dentro de la zona. */
    static String calentar(MinecraftServer server, String id, int minutos) {
        ServerLevel nivel = Arena.nivel(server);
        List<String> valen = new ArrayList<>(id == null ? Mapa.lugares() : List.of(id));
        valen.removeIf(q -> !nivel.getWorldBorder().isWithinBounds(Mapa.centro(q)));
        if (valen.isEmpty()) return null;
        enfriar(server, false);
        String elegido = valen.get(nivel.getRandom().nextInt(valen.size()));
        DatosEvento datos = DatosEvento.de(server);
        datos.caliente = elegido;
        datos.calienteTicks = datos.calienteTotal = minutos * 1200;
        Cofres.calentar(server, elegido, COFRES_CALIENTES);
        datos.setDirty();
        BlockPos c = Mapa.centro(elegido);
        Evento.titulo(server, Component.translatable("purgatorio.caliente").withStyle(ChatFormatting.GOLD),
                Component.translatable("purgatorio.caliente.sub", nombre(elegido), c.getX(), c.getZ(), minutos).withStyle(ChatFormatting.GRAY));
        Evento.sonido(server, Sonidos.CALIENTE, 1F, 1F);
        return elegido;
    }

    static boolean enfriar(MinecraftServer server, boolean avisar) {
        DatosEvento datos = DatosEvento.de(server);
        if (datos.caliente == null) return false;
        if (avisar) server.getPlayerList().broadcastSystemMessage(Component.translatable("purgatorio.caliente.fin", nombre(datos.caliente)).withStyle(ChatFormatting.GRAY), false);
        datos.caliente = null;
        datos.calienteTicks = 0;
        datos.setDirty();
        Cofres.quitarCalientes(server);
        barraCaliente = quitar(barraCaliente);
        return true;
    }

    static Component nombre(String lugar) {
        return Component.translatable("purgatorio.lugar." + lugar);
    }

    private static void tickCaliente(MinecraftServer server, DatosEvento datos) {
        if (datos.caliente == null || Evento.parado(server)) return;
        if (--datos.calienteTicks <= 0) {
            enfriar(server, true);
            return;
        }
        if (datos.calienteTicks % 20 != 0) return;
        datos.setDirty();
        BlockPos c = Mapa.centro(datos.caliente);
        barraCaliente = barra(server, barraCaliente, Component.translatable("purgatorio.caliente.barra", nombre(datos.caliente), c.getX(), c.getZ(), reloj(datos.calienteTicks / 20)),
                BossEvent.BossBarColor.YELLOW, datos.calienteTicks / (float) Math.max(1, datos.calienteTotal));
    }

    // ---------------------------------------------------------------- suministro

    /** Cartel con la cuenta atrás flotando sobre el cofre. */
    private static void tickRelojes(MinecraftServer server) {
        if (server.getTickCount() % 20 != 10) return;
        ServerLevel nivel = Arena.nivel(server);
        long ahora = server.overworld().getGameTime();
        Map<BlockPos, Long> cerrados = Cofres.precintados(server, ahora);
        DatosEvento.de(server).cofres.forEach((pos, c) -> {
            if (c.clase != Cofres.Clase.SUMINISTRO || c.abre > ahora || c.abre <= ahora - 20 || Config.PRECINTO.get() == 0) return;
            server.getPlayerList().broadcastSystemMessage(Component.translatable(c.trofeo ? "purgatorio.jefe.abierto" : "purgatorio.suministro.abierto",
                    pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.GOLD), false);
            Evento.sonido(server, Sonidos.SUMINISTRO_ABIERTO, 1F, 1F);
        });
        relojes.entrySet().removeIf(x -> {
            if (cerrados.containsKey(x.getKey()) && x.getValue().isAlive()) return false;
            x.getValue().discard();
            return true;
        });
        cerrados.forEach((pos, abre) -> {
            if (!nivel.isLoaded(pos)) return;
            ArmorStand a = relojes.get(pos);
            if (a == null) {
                a = new ArmorStand(EntityType.ARMOR_STAND, nivel);
                CompoundTag t = new CompoundTag();
                a.addAdditionalSaveData(t);
                t.putBoolean("Marker", true);
                a.readAdditionalSaveData(t);
                a.setInvisible(true);
                a.setNoGravity(true);
                a.setInvulnerable(true);
                a.setCustomNameVisible(true);
                a.getPersistentData().putBoolean(RELOJ, true);
                a.setPos(pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5);
                nivel.addFreshEntity(a);
                relojes.put(pos, a);
            }
            a.setCustomName(Component.literal(reloj((int) ((abre - ahora + 19) / 20))).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        });
    }

    // ---------------------------------------------------------------- común

    static void alTick(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        tickCuevas(server, datos);
        tickCaliente(server, datos);
        tickRelojes(server);
        if (server.getTickCount() % 20 == 3) for (ServerPlayer p : server.getPlayerList().getPlayers()) enviarHaces(p, datos);
    }

    /** Al empezar y al acabar una partida no queda nada de la anterior. */
    static void olvidar(MinecraftServer server) {
        olvidarCuevas(DatosEvento.de(server));
        enfriar(server, false);
        Cofres.quitarSuministros(server);
    }

    private static void enviarHaces(ServerPlayer p, DatosEvento datos) {
        List<Red.Haz> l = new ArrayList<>();
        if (p.level().dimension() == Arena.DIMENSION) {
            if (datos.caliente != null) l.add(new Red.Haz(Mapa.centro(datos.caliente), HAZ_CALIENTE));
            datos.cofres.forEach((pos, c) -> {
                if (c.clase == Cofres.Clase.SUMINISTRO && c.haz) l.add(new Red.Haz(pos, HAZ_SUMINISTRO));
            });
        }
        if (l.equals(hacesEnviados.getOrDefault(p.getUUID(), List.of()))) return;
        hacesEnviados.put(p.getUUID(), l);
        Red.enviar(p, new Red.Haces(l));
    }

    /** Para leer en una frase, desde unos segundos hasta varios días. */
    static String tiempo(long s) {
        if (s < 60) return s == 1 ? "1 segundo" : s + " segundos";
        long m = s / 60;
        if (m < 60) return s % 60 > 0 ? m + " min " + s % 60 + " s" : m == 1 ? "1 minuto" : m + " minutos";
        long h = m / 60;
        if (h < 24) return h + " h" + (m % 60 > 0 ? " " + m % 60 + " min" : "");
        return h / 24 + (h / 24 == 1 ? " día" : " días") + (h % 24 > 0 ? " y " + h % 24 + " h" : "");
    }

    static String reloj(int segundos) {
        return String.format("%d:%02d", segundos / 60, segundos % 60);
    }

    private static ServerBossEvent barra(MinecraftServer server, ServerBossEvent b, Component texto, BossEvent.BossBarColor color, float lleno) {
        if (b == null) b = new ServerBossEvent(texto, color, BossEvent.BossBarOverlay.PROGRESS);
        b.setName(texto);
        b.setProgress(Math.max(0F, Math.min(1F, lleno)));
        // Quien acaba de entrar o de reaparecer se suma aquí.
        for (ServerPlayer p : server.getPlayerList().getPlayers()) b.addPlayer(p);
        return b;
    }

    private static ServerBossEvent quitar(ServerBossEvent b) {
        if (b != null) b.removeAllPlayers();
        return null;
    }

    /** Un cartel guardado con el mundo ya no lo lleva nadie: se pone otro si hace falta. */
    @SubscribeEvent
    public static void alCargarEntidad(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() && e.getEntity() instanceof ArmorStand a && a.getPersistentData().getBoolean(RELOJ)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void alSalir(PlayerEvent.PlayerLoggedOutEvent e) {
        hacesEnviados.remove(e.getEntity().getUUID());
        atrapados.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void alCerrar(ServerStoppedEvent e) {
        barraCuevas = barraCaliente = null;
        atrapados.clear();
        hacesEnviados.clear();
        relojes.clear();
    }
}
