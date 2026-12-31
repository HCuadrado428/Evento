package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.DatosEvento.Ficha;
import com.hcuadrado428.purgatorio.mapa.Mapa;
import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundInitializeBorderPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Dimensión del evento: entrada y salida de jugadores, zona que se cierra y puerta final. */
public final class Arena {
    private static final org.slf4j.Logger LOG = LogUtils.getLogger();
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(Purgatorio.ID, "arena"));
    private static final UUID VELOCIDAD = UUID.fromString("5b0c1f0e-3f3c-4f1e-9d5a-6f2b7c1d8e90");

    private static final int ANCHO_PUERTA = 6, ALTO_PUERTA = 18;
    private static final String VUELTA = "purgatorio_vuelta", CAMA = "purgatorio_cama";
    private static final ResourceLocation FORMA_FANTASMAL = new ResourceLocation("tombstone", "ghostly_shape");

    private static final List<ResourceLocation> EFECTOS_XAERO = List.of(new ResourceLocation("xaerominimap", "no_minimap"),
            new ResourceLocation("xaerominimap", "no_radar"), new ResourceLocation("xaerominimap", "no_waypoints"), new ResourceLocation("xaeroworldmap", "no_world_map"));

    private static final Set<UUID> sinMapa = new HashSet<>();
    private static final Map<UUID, Integer> protegidos = new HashMap<>();
    private static final Map<UUID, Integer> combate = new HashMap<>();
    /** Quién acaba de conectarse, y quién lo ha hecho ya desde que se abrió el servidor. */
    private static final Set<UUID> llegan = new HashSet<>(), vistos = new HashSet<>();
    /** La zona estaba cerrándose y espera a que vuelva alguien. */
    private static boolean zonaParada;

    private Arena() {}

    public static ServerLevel nivel(MinecraftServer server) {
        return server.getLevel(DIMENSION);
    }

    // ---------------------------------------------------------------- morir y volver

    /** Un alma que se escapa. En la última vida, además, un rayo que no quema. */
    static void efectoMuerte(ServerPlayer p, boolean ultima) {
        if (!(p.level() instanceof ServerLevel nivel) || nivel.dimension() != DIMENSION) return;
        double x = p.getX(), y = p.getY(), z = p.getZ();
        for (ServerPlayer q : nivel.players()) {
            // A quien muere le saldrían en plena cara, tapándole la pantalla.
            if (q == p) continue;
            nivel.sendParticles(q, ParticleTypes.SCULK_SOUL, false, x, y + 0.8, z, ultima ? 40 : 14, 0.3, 0.5, 0.3, 0.05);
            nivel.sendParticles(q, ParticleTypes.DAMAGE_INDICATOR, false, x, y + 1.1, z, 10, 0.3, 0.4, 0.3, 0.15);
        }
        nivel.playSound(null, x, y, z, SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 3F, ultima ? 0.6F : 0.9F);
        if (!ultima || Mapa.bajoTecho(p.getBlockX(), p.getBlockY(), p.getBlockZ())) return;
        LightningBolt rayo = EntityType.LIGHTNING_BOLT.create(nivel);
        if (rayo == null) return;
        rayo.moveTo(x, y, z);
        rayo.setVisualOnly(true);
        nivel.addFreshEntity(rayo);
    }

    /** El sitio se elige ya, para que reaparezca directamente en él y no pase antes por el mundo normal. */
    static void prepararVuelta(ServerPlayer p) {
        CompoundTag t = persistente(p);
        if (!t.contains(CAMA)) {
            CompoundTag c = new CompoundTag();
            if (p.getRespawnPosition() != null) {
                c.putString("dimension", p.getRespawnDimension().location().toString());
                c.putLong("sitio", p.getRespawnPosition().asLong());
                c.putFloat("giro", p.getRespawnAngle());
                c.putBoolean("forzado", p.isRespawnForced());
            }
            t.put(CAMA, c);
        }
        p.setRespawnPosition(DIMENSION, sitioGenerado(nivel(p.server), 30), p.getRandom().nextFloat() * 360F, true, false);
    }

    /** Mientras estaba muerto, la zona ha podido dejar fuera el sitio elegido. */
    static void revisarVuelta(ServerPlayer p) {
        BlockPos b = p.getRespawnPosition();
        if (b == null || p.getRespawnDimension() != DIMENSION || !nivel(p.server).getWorldBorder().isWithinBounds(b)) prepararVuelta(p);
    }

    /** Le devuelve la cama que tuviera antes de morir en el evento. */
    private static void devolverCama(ServerPlayer p) {
        CompoundTag t = persistente(p);
        if (!t.contains(CAMA)) return;
        CompoundTag c = t.getCompound(CAMA);
        t.remove(CAMA);
        if (c.contains("sitio")) p.setRespawnPosition(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(c.getString("dimension"))), BlockPos.of(c.getLong("sitio")), c.getFloat("giro"), c.getBoolean("forzado"), false);
        else p.setRespawnPosition(Level.OVERWORLD, null, 0F, false, false);
    }

    /** Está jugando y ya se le ha guardado lo que llevaba. */
    static boolean participa(ServerPlayer p) {
        DatosEvento datos = DatosEvento.de(p.server);
        return datos.jugando(p.getUUID()) && datos.fichas.get(p.getUUID()).guardado != null;
    }

    /** En pausa, ni la protección ni la pelea se gastan. */
    static void pararRelojes() {
        protegidos.replaceAll((id, hasta) -> hasta + 1);
        combate.replaceAll((id, hasta) -> hasta + 1);
    }

    static void olvidar() {
        protegidos.clear();
        combate.clear();
    }

    // ---------------------------------------------------------------- entrar y salir

    static void alTick(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        List<ServerPlayer> jugadores = server.getPlayerList().getPlayers();
        int tick = server.getTickCount();
        if (!llegan.isEmpty()) {
            for (UUID id : llegan) {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p != null && p.isAlive() && participa(p)) volverAEntrar(p, datos.fichas.get(id), datos);
            }
            llegan.clear();
        }
        // Uno por tick: aparecer puede generar terreno y no conviene hacerlo con todos a la vez.
        if (!jugadores.isEmpty()) ajustar(jugadores.get(tick % jugadores.size()));
        if (datos.puerta != null && !Pausa.en(server)) {
            AABB hueco = huecoPuerta(datos);
            for (ServerPlayer p : List.copyOf(jugadores)) {
                if (p.level().dimension() == DIMENSION && participa(p) && p.isAlive() && p.getBoundingBox().intersects(hueco)) probarPuerta(p, datos);
            }
        }
        pregenerar(server);
        if (tick % 20 != 0) return;
        for (ServerPlayer p : jugadores) {
            if (!participa(p) || !p.isAlive()) continue;
            Ficha f = datos.fichas.get(p.getUUID());
            if (f.fuera == (fueraDeZona(p) || enDerrumbe(p, datos))) continue;
            f.fuera = !f.fuera;
            datos.setDirty();
        }
        tickZona(server, datos);
    }

    // ---------------------------------------------------------------- volver a conectarse

    /** En el próximo tick se mira si hay que moverlo, vaciarlo o protegerlo. */
    static void recibir(ServerPlayer p) {
        llegan.add(p.getUUID());
    }

    private static boolean fueraDeZona(ServerPlayer p) {
        return p.level().dimension() == DIMENSION && !p.level().getWorldBorder().isWithinBounds(p.blockPosition());
    }

    private static boolean enDerrumbe(ServerPlayer p, DatosEvento datos) {
        return datos.cuevas == 0 && p.level().dimension() == DIMENSION && Mapa.bajoTecho(p.getBlockX(), p.getBlockY(), p.getBlockZ());
    }

    /** Sigue donde lo dejó, salvo que mientras no estaba la zona o las cuevas se hayan cerrado sobre él. */
    private static void volverAEntrar(ServerPlayer p, Ficha f, DatosEvento datos) {
        if (vistos.add(p.getUUID())) {
            proteger(p, Config.PROTECCION_VUELTA.get());
            p.displayClientMessage(Component.translatable("purgatorio.vuelta", f.vidas, f.rol.vidasMaximas()).withStyle(ChatFormatting.GRAY), false);
        }
        // Está vivo pero su muerte ya contó: el servidor se cayó y él volvió a un guardado de antes. Lo que llevaba al morir es lo bueno.
        boolean murio = f.bolsa != null;
        if (f.deCero || f.recolocar || murio) {
            if (f.deCero) Inventarios.vaciar(p);
            else if (murio) Inventarios.reponer(p, f.bolsa);
            f.bolsa = null;
            f.deCero = f.recolocar = false;
            aparecer(p);
            p.server.getPlayerList().saveAll();
            guardarEnDisco(p.server, datos);
            return;
        }
        if (f.fuera) return;
        boolean zona = fueraDeZona(p);
        if (!zona && !enDerrumbe(p, datos)) return;
        ServerLevel nivel = nivel(p.server);
        BlockPos boca = Mapa.salidaCercana(p.getBlockX(), p.getBlockZ()), sitio = zona ? null : junto(nivel, boca.getX(), boca.getZ());
        if (sitio == null) sitio = enBorde(nivel, p.getX(), p.getZ());
        if (sitio == null) aparecer(p);
        else p.teleportTo(nivel, sitio.getX() + 0.5, sitio.getY(), sitio.getZ() + 0.5, p.getYRot(), 0F);
        p.fallDistance = 0;
        proteger(p, Config.PROTECCION_VUELTA.get());
        p.displayClientMessage(Component.translatable(zona ? "purgatorio.vuelta.zona" : "purgatorio.vuelta.cuevas").withStyle(ChatFormatting.YELLOW), false);
    }

    /** El sitio de la superficie más cercano a donde estaba que ya queda dentro de la zona. */
    private static BlockPos enBorde(ServerLevel nivel, double x, double z) {
        WorldBorder b = nivel.getWorldBorder();
        double m = Math.min(12, b.getSize() / 4);
        return junto(nivel, Mth.clamp(x, b.getMinX() + m, b.getMaxX() - m), Mth.clamp(z, b.getMinZ() + m, b.getMaxZ() - m));
    }

    private static BlockPos junto(ServerLevel nivel, double x, double z) {
        for (int r = 0; r <= 32; r += 2) {
            for (int i = 0; i < (r == 0 ? 1 : 12); i++) {
                BlockPos pos = superficie(nivel, x + Math.cos(Math.PI / 6 * i) * r, z + Math.sin(Math.PI / 6 * i) * r);
                if (pos != null && nivel.getWorldBorder().isWithinBounds(pos) && !Mapa.bajoTecho(pos.getX(), pos.getY(), pos.getZ())) return pos;
            }
        }
        return null;
    }

    /** Lleva al jugador a donde le toca según su estado. Se puede llamar las veces que haga falta. */
    static void ajustar(ServerPlayer p) {
        DatosEvento datos = DatosEvento.de(p.server);
        Ficha f = datos.fichas.get(p.getUUID());
        if (p.hasDisconnected()) return;
        minimapa(p);
        if (f == null) return;
        if (!p.isAlive()) return;
        if (datos.jugando(p.getUUID())) {
            if (f.guardado == null) entrar(p, f, datos);
            else if (p.level().dimension() != DIMENSION) aparecer(p);
        } else if (f.guardado != null && !datos.eliminado(p.getUUID())) {
            salir(p, f, datos);
        }
    }

    private static void entrar(ServerPlayer p, Ficha f, DatosEvento datos) {
        p.closeContainer();
        p.stopRiding();
        if (p.isSleeping()) p.stopSleeping();
        CompoundTag t = Inventarios.guardar(p);
        anotarSitio(p, t);
        f.guardado = t;
        guardarEnDisco(p.server, datos);
        Inventarios.vaciar(p);
        aparecer(p, sitioAleatorio(nivel(p.server), 30));
        minimapa(p);
        p.server.getPlayerList().saveAll();
    }

    private static void salir(ServerPlayer p, Ficha f, DatosEvento datos) {
        CompoundTag t = f.guardado;
        f.bolsa = null;
        p.closeContainer();
        irASitio(p, t);
        Inventarios.devolver(p, t);
        f.guardado = null;
        velocidad(p);
        minimapa(p);
        p.server.getPlayerList().saveAll();
        guardarEnDisco(p.server, datos);
    }

    private static void anotarSitio(ServerPlayer p, CompoundTag t) {
        t.putString("dimension", p.level().dimension().location().toString());
        t.putDouble("x", p.getX());
        t.putDouble("y", p.getY());
        t.putDouble("z", p.getZ());
        t.putFloat("giro", p.getYRot());
    }

    private static void irASitio(ServerPlayer p, CompoundTag t) {
        ResourceLocation id = ResourceLocation.tryParse(t.getString("dimension"));
        ServerLevel destino = id == null ? null : p.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        if (destino == null) {
            BlockPos s = p.server.overworld().getSharedSpawnPos();
            p.teleportTo(p.server.overworld(), s.getX() + 0.5, s.getY(), s.getZ() + 0.5, 0, 0);
        } else {
            p.teleportTo(destino, t.getDouble("x"), t.getDouble("y"), t.getDouble("z"), t.getFloat("giro"), 0);
        }
        p.fallDistance = 0;
    }

    /** Se escribe al momento: si el servidor se cae, nadie pierde lo que llevaba. */
    private static void guardarEnDisco(MinecraftServer server, DatosEvento datos) {
        DatosEvento.escribir(server);
    }

    static void aparecer(ServerPlayer p) {
        aparecer(p, sitioGenerado(nivel(p.server), 30));
    }

    private static void aparecer(ServerPlayer p, BlockPos sitio) {
        ServerLevel nivel = nivel(p.server);
        Vec3 v = Vec3.atBottomCenterOf(sitio);
        p.teleportTo(nivel, v.x, v.y, v.z, p.getRandom().nextFloat() * 360F, 0F);
        alAparecer(p);
    }

    private static void alAparecer(ServerPlayer p) {
        p.fallDistance = 0;
        protegidos.put(p.getUUID(), p.server.getTickCount() + Config.PROTECCION.get() * 20);
        velocidad(p);
    }

    static void proteger(ServerPlayer p, int segundos) {
        protegidos.put(p.getUUID(), p.server.getTickCount() + segundos * 20);
    }

    /** El portal del final: donde esté abierto, o donde se abrirá. */
    static BlockPos portal(MinecraftServer server) {
        BlockPos p = DatosEvento.de(server).puerta;
        return p == null ? Mapa.puerta() : p;
    }

    /** Un punto en la superficie, dentro de la zona, fuera del agua y, si se puede, lejos de otros. */
    static BlockPos sitioAleatorio(ServerLevel nivel, int separacion) {
        return sitio(nivel, separacion, 0);
    }

    /** Igual, pero en plena partida: si el mapa no está preparado entero, no para el servidor varios segundos para hacer un trozo. */
    static BlockPos sitioGenerado(ServerLevel nivel, int separacion) {
        return sitio(nivel, separacion, 30);
    }

    private static BlockPos sitio(ServerLevel nivel, int separacion, int soloGenerado) {
        WorldBorder b = nivel.getWorldBorder();
        RandomSource r = nivel.getRandom();
        double radio = Math.max(0, b.getSize() / 2 * 0.85 - 1);
        for (int i = 0; i < 40; i++) {
            double x = b.getCenterX() + (r.nextDouble() * 2 - 1) * radio, z = b.getCenterZ() + (r.nextDouble() * 2 - 1) * radio;
            if (i < soloGenerado && !generado(nivel, new ChunkPos(BlockPos.containing(x, 0, z)))) continue;
            BlockPos pos = superficie(nivel, x, z);
            if (pos == null) continue;
            if (i < 15 && nivel.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), separacion, false) != null) continue;
            return pos;
        }
        BlockPos centro = BlockPos.containing(b.getCenterX(), 0, b.getCenterZ());
        nivel.getChunk(centro);
        int y = nivel.getHeight(Heightmap.Types.MOTION_BLOCKING, centro.getX(), centro.getZ());
        if (y <= nivel.getMinBuildHeight()) {
            y = 65;
            nivel.setBlockAndUpdate(centro.atY(64), Blocks.OBSIDIAN.defaultBlockState());
        }
        return centro.atY(y);
    }

    private static boolean generado(ServerLevel nivel, ChunkPos c) {
        if (nivel.hasChunk(c.x, c.z)) return true;
        return nivel.getChunkSource().chunkMap.read(c).join().map(t -> ChunkSerializer.getChunkTypeFromTag(t) == ChunkStatus.ChunkType.LEVELCHUNK).orElse(false);
    }

    static BlockPos superficie(ServerLevel nivel, double x, double z) {
        BlockPos pos = BlockPos.containing(x, 0, z);
        nivel.getChunk(pos);
        pos = pos.atY(nivel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()));
        if (pos.getY() <= nivel.getMinBuildHeight()) return null;
        BlockState suelo = nivel.getBlockState(pos.below());
        boolean libre = nivel.getBlockState(pos).getCollisionShape(nivel, pos).isEmpty()
                && nivel.getBlockState(pos.above()).getCollisionShape(nivel, pos.above()).isEmpty();
        return libre && suelo.getFluidState().isEmpty() && suelo.isFaceSturdy(nivel, pos.below(), Direction.UP) ? pos : null;
    }

    static boolean seCabe(ServerLevel nivel, BlockPos pos) {
        BlockState suelo = nivel.getBlockState(pos.below());
        return suelo.isFaceSturdy(nivel, pos.below(), Direction.UP) && nivel.getBlockState(pos).getCollisionShape(nivel, pos).isEmpty() && nivel.getFluidState(pos).isEmpty()
                && nivel.getBlockState(pos.above()).getCollisionShape(nivel, pos.above()).isEmpty();
    }

    /** El sitio donde se puede estar de pie más cercano en vertical, o null. */
    static BlockPos hueco(ServerLevel nivel, BlockPos pos, int margen) {
        nivel.getChunk(pos);
        for (int k = 0; k <= margen; k++) {
            if (seCabe(nivel, pos.below(k))) return pos.below(k);
            if (seCabe(nivel, pos.above(k))) return pos.above(k);
        }
        return null;
    }

    /** Un sitio junto a alguien: en la superficie, o en la misma cueva si está bajo tierra. */
    static BlockPos cerca(ServerLevel nivel, Vec3 quien, double x, double z) {
        BlockPos p = BlockPos.containing(quien);
        if (p.getY() > nivel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) - 8) return superficie(nivel, x, z);
        return hueco(nivel, BlockPos.containing(x, quien.y, z), 10);
    }

    /** Xaero tiene un efecto oficial para apagarlo; el resto lo apaga nuestro mod en el cliente. */
    static void minimapa(ServerPlayer p) {
        boolean apagar = participa(p) || visita(p);
        if (sinMapa.contains(p.getUUID()) != apagar) {
            if (apagar) sinMapa.add(p.getUUID());
            else sinMapa.remove(p.getUUID());
            Red.enviar(p, new Red.Minimapa(apagar));
            if (!apagar) quitarEfectosXaero(p);
        }
        if (!apagar) {
            // Quien se desconectó de visita puede volver con la partida ya empezada.
            if (persistente(p).contains(VUELTA)) quitarEfectosXaero(p);
            return;
        }
        for (ResourceLocation id : EFECTOS_XAERO) {
            MobEffect efecto = ForgeRegistries.MOB_EFFECTS.getValue(id);
            if (efecto != null && ForgeRegistries.MOB_EFFECTS.containsKey(id) && !p.hasEffect(efecto)) {
                p.addEffect(new MobEffectInstance(efecto, MobEffectInstance.INFINITE_DURATION, 0, false, false, false));
            }
        }
    }

    private static void quitarEfectosXaero(ServerPlayer p) {
        for (ResourceLocation id : EFECTOS_XAERO) {
            MobEffect efecto = ForgeRegistries.MOB_EFFECTS.getValue(id);
            MobEffectInstance puesto = efecto == null ? null : p.getEffect(efecto);
            if (puesto != null && puesto.isInfiniteDuration()) p.removeEffect(efecto);
        }
    }

    static void velocidad(ServerPlayer p) {
        AttributeInstance a = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (a == null) return;
        a.removeModifier(VELOCIDAD);
        if (participa(p) && DatosEvento.de(p.server).fichas.get(p.getUUID()).rol == Rol.NINO) {
            a.addTransientModifier(new AttributeModifier(VELOCIDAD, "Purgatorio: Niño", Config.VELOCIDAD_NINO.get(), AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    static int revelar(MinecraftServer server, int segundos) {
        int n = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!participa(p)) continue;
            p.addEffect(new MobEffectInstance(MobEffects.GLOWING, segundos * 20, 0, false, false));
            n++;
        }
        if (n > 0) Evento.sonido(server, Sonidos.REVELAR, 1F, 1F);
        return n;
    }

    // ---------------------------------------------------------------- visitas de los admins

    /** Un admin recorriendo la arena sin partida: ve cofres, mobs y HUD como si la hubiera. */
    static boolean visita(ServerPlayer p) {
        return !DatosEvento.de(p.server).enMarcha && p.level().dimension() == DIMENSION && persistente(p).contains(VUELTA);
    }

    static boolean hayVisita(MinecraftServer server) {
        return nivel(server).players().stream().anyMatch(Arena::visita);
    }

    /** Esta parte de los datos del jugador sobrevive a morir y a reiniciar. */
    private static CompoundTag persistente(ServerPlayer p) {
        CompoundTag t = p.getPersistentData();
        if (!t.contains(Player.PERSISTED_NBT_TAG)) t.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return t.getCompound(Player.PERSISTED_NBT_TAG);
    }

    static void visitar(ServerPlayer p, Mapa.Zona zona, String donde) {
        boolean entrada = donde.equals("entrada");
        visitar(p, donde.equals("cueva") ? Mapa.cueva(zona) : entrada ? Mapa.entrada(zona, 9) : Mapa.mirador(zona), entrada ? Mapa.entrada(zona, -12) : Mapa.obra(zona), donde.equals("cueva"));
    }

    static void visitar(ServerPlayer p, BlockPos ideal, BlockPos mira, boolean cueva) {
        ServerLevel nivel = nivel(p.server);
        if (p.level().dimension() != DIMENSION) {
            CompoundTag t = new CompoundTag();
            anotarSitio(p, t);
            persistente(p).put(VUELTA, t);
        }
        BlockPos sitio = null;
        for (int r = 0; r <= 14 && sitio == null; r++) {
            for (int i = 0; i < 8 && sitio == null; i++) {
                double a = Math.PI / 4 * i;
                BlockPos pos = cueva ? hueco(nivel, BlockPos.containing(ideal.getX() + Math.cos(a) * r, ideal.getY(), ideal.getZ() + Math.sin(a) * r), 3)
                        : superficie(nivel, ideal.getX() + Math.cos(a) * r, ideal.getZ() + Math.sin(a) * r);
                // Ni en una copa ni en un tejado.
                if (pos != null && Math.abs(pos.getY() - ideal.getY()) <= 3) sitio = pos;
            }
        }
        if (sitio == null) sitio = cueva ? ideal : nivel.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, ideal);
        Vec3 v = Vec3.atBottomCenterOf(sitio), d = Vec3.atBottomCenterOf(mira).subtract(v);
        p.teleportTo(nivel, v.x, v.y, v.z, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), -10F);
        p.fallDistance = 0;
        Evento.sincronizar(p);
    }

    static boolean volver(ServerPlayer p) {
        if (participa(p) || p.level().dimension() != DIMENSION || !persistente(p).contains(VUELTA)) return false;
        irASitio(p, persistente(p).getCompound(VUELTA));
        persistente(p).remove(VUELTA);
        Evento.sincronizar(p);
        return true;
    }

    // ---------------------------------------------------------------- zona

    static void ponerZona(MinecraftServer server, double x, double z, double tam) {
        WorldBorder b = nivel(server).getWorldBorder();
        b.setCenter(x, z);
        b.setSize(tam);
        b.setWarningBlocks(8);
        zonaParada = false;
        recordarZona(server);
        enviarZona(server);
    }

    static void cerrarZona(MinecraftServer server, double tam, int segundos) {
        WorldBorder b = nivel(server).getWorldBorder();
        if (segundos <= 0) b.setSize(tam);
        else b.lerpSizeBetween(b.getSize(), tam, segundos * 1000L);
        if (segundos > 0 && tam < b.getSize()) Evento.sonido(server, Sonidos.ALARMA, 0.8F, 1F);
        zonaParada = false;
        recordarZona(server);
        enviarZona(server);
    }

    /** Mientras se cierra se va apuntando por dónde va. Sin nadie conectado se queda quieta. */
    static void tickZona(MinecraftServer server, DatosEvento datos) {
        if (datos.zonaTam == datos.zonaObjetivo) return;
        boolean nadie = Evento.parado(server);
        if (zonaParada && nadie) return;
        if (!zonaParada) recordarZona(server);
        if (zonaParada == nadie || datos.zonaTam == datos.zonaObjetivo) return;
        zonaParada = nadie;
        WorldBorder b = nivel(server).getWorldBorder();
        if (nadie) b.setSize(datos.zonaTam);
        else b.lerpSizeBetween(datos.zonaTam, datos.zonaObjetivo, Math.max(1, datos.zonaMs));
        enviarZona(server);
    }

    private static void recordarZona(MinecraftServer server) {
        WorldBorder b = nivel(server).getWorldBorder();
        DatosEvento datos = DatosEvento.de(server);
        datos.zonaX = b.getCenterX();
        datos.zonaZ = b.getCenterZ();
        datos.zonaTam = b.getSize();
        datos.zonaObjetivo = b.getLerpTarget();
        datos.zonaMs = b.getLerpRemainingTime();
        datos.setDirty();
    }

    private static void enviarZona(MinecraftServer server) {
        ServerLevel nivel = nivel(server);
        ClientboundInitializeBorderPacket m = new ClientboundInitializeBorderPacket(nivel.getWorldBorder());
        for (ServerPlayer p : nivel.players()) p.connection.send(m);
    }

    /** Vanilla manda siempre el borde del mundo principal; en la arena hay que corregirlo. */
    private static void enviarZona(ServerPlayer p) {
        if (p.level().dimension() == DIMENSION) p.connection.send(new ClientboundInitializeBorderPacket(p.serverLevel().getWorldBorder()));
    }

    /** Si la arena se generó con otro diseño, se aparta (no se borra) y se genera la nueva. */
    @SubscribeEvent
    public static void antesDeArrancar(ServerAboutToStartEvent e) {
        DatosEvento.revisar(e.getServer().getWorldPath(LevelResource.ROOT).resolve("data"));
        Path base = e.getServer().getWorldPath(LevelResource.ROOT).resolve("dimensions").resolve(Purgatorio.ID), arena = base.resolve("arena"), marca = base.resolve("mapa.txt");
        try {
            String actual = String.valueOf(Mapa.VERSION);
            if (Files.exists(marca) && Files.readString(marca).trim().equals(actual)) return;
            if (Files.isDirectory(arena.resolve("region"))) {
                int n = 1;
                while (Files.exists(base.resolve("arena_antigua_" + n))) n++;
                Files.move(arena, base.resolve("arena_antigua_" + n));
                LOG.info("Purgatorio: el mapa ha cambiado. La arena anterior queda en {}", base.resolve("arena_antigua_" + n));
            }
            Files.createDirectories(base);
            Files.writeString(marca, actual);
        } catch (IOException x) {
            LOG.error("Purgatorio: no se ha podido apartar la arena anterior. Borra {} con el servidor cerrado", arena, x);
        }
    }

    @SubscribeEvent
    public static void alArrancar(ServerStartedEvent e) {
        Modernos.apagarLocalizador(e.getServer());
        Mapa.adelantar();
        DatosEvento datos = DatosEvento.de(e.getServer());
        if (datos.mapa != Mapa.VERSION) {
            // Los cofres, la zona y la puerta eran de sitios que ya no existen.
            datos.mapa = Mapa.VERSION;
            datos.cofres.clear();
            datos.sobrantes.clear();
            datos.caliente = null;
            datos.cuevas = -1;
            datos.faunaMansos.clear();
            datos.faunaHostiles.clear();
            datos.faunaTanda++;
            datos.puerta = null;
            java.util.Arrays.fill(datos.salidas, null);
            datos.zonaX = datos.zonaZ = 0;
            datos.zonaTam = datos.zonaObjetivo = Mapa.LADO;
            datos.zonaMs = 0;
            datos.abajo.clear();
            datos.chunksPendientes = 0;
            datos.setDirty();
            // A media partida: el terreno en el que estaban ya no es el mismo.
            if (datos.enMarcha) {
                datos.fichas.values().forEach(f -> f.recolocar = f.guardado != null);
                preparar(e.getServer());
                Backrooms.moverPuertas(e.getServer());
            }
        }
        WorldBorder b = nivel(e.getServer()).getWorldBorder();
        b.setCenter(datos.zonaX, datos.zonaZ);
        b.setWarningBlocks(8);
        b.setSize(datos.zonaTam);
        // Sigue cerrándose cuando entre el primero.
        zonaParada = datos.zonaTam != datos.zonaObjetivo;
        // Por si se cayó antes de que se guardara ese trozo de mapa.
        if (datos.puerta != null) construirPuerta(nivel(e.getServer()), datos, true);
        if (datos.enMarcha) LOG.info("Purgatorio: el evento sigue en marcha. Jugando: {}. Tregua: {} s. Zona: {} bloques", datos.fichas.keySet().stream().filter(datos::jugando).count(), datos.gracia / 20, (int) datos.zonaTam);
    }

    // ---------------------------------------------------------------- preparar el mapa

    /** Centra la zona, registra los cofres del mapa y genera todo el terreno poco a poco. */
    static int preparar(MinecraftServer server) {
        ponerZona(server, 0.5, 0.5, Mapa.LADO);
        int cofres = Cofres.registrarMapa(server);
        int r = Mapa.LADO / 32 + 2;
        DatosEvento datos = DatosEvento.de(server);
        datos.chunksPendientes = (2 * r + 1) * (2 * r + 1);
        datos.setDirty();
        return cofres;
    }

    /** Como mucho 25 ms por tick, para no dejar tieso el servidor. */
    private static void pregenerar(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        if (datos.chunksPendientes <= 0) return;
        ServerLevel nivel = nivel(server);
        int lado = 2 * (Mapa.LADO / 32 + 2) + 1, total = lado * lado;
        long fin = System.nanoTime() + 25_000_000L;
        datos.setDirty();
        while (datos.chunksPendientes > 0 && System.nanoTime() < fin) {
            int i = total - datos.chunksPendientes--;
            nivel.getChunk(i % lado - lado / 2, i / lado - lado / 2);
            if (datos.chunksPendientes % (total / 4) == 0) {
                avisarAdmins(server, datos.chunksPendientes == 0 ? Component.translatable("purgatorio.mapa.listo")
                        : Component.translatable("purgatorio.mapa.progreso", 100 - 100 * datos.chunksPendientes / total));
            }
        }
    }

    private static void avisarAdmins(MinecraftServer server, Component texto) {
        server.sendSystemMessage(texto);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.hasPermissions(2)) p.sendSystemMessage(texto);
    }

    // ---------------------------------------------------------------- puerta

    /** La levanta delante de quien mira, cerrándole el paso de frente. */
    static void abrirPuerta(ServerPlayer admin) {
        cerrarPuerta(admin.server);
        Direction frente = admin.getDirection();
        levantarPuerta(admin.server, admin.blockPosition().relative(frente, 4), frente.getClockWise().getAxis());
    }

    /** En el arco de la plaza central. */
    static void abrirPuertaCentral(MinecraftServer server) {
        cerrarPuerta(server);
        levantarPuerta(server, Mapa.puerta(), Direction.Axis.X);
    }

    private static void levantarPuerta(MinecraftServer server, BlockPos base, Direction.Axis eje) {
        DatosEvento datos = DatosEvento.de(server);
        datos.puerta = base;
        datos.puertaEje = eje;
        datos.setDirty();
        construirPuerta(nivel(server), datos, true);
        Evento.titulo(server, Component.translatable("purgatorio.puerta.abierta").withStyle(ChatFormatting.LIGHT_PURPLE),
                Component.translatable("purgatorio.puerta.donde", datos.puerta.getX(), datos.puerta.getY(), datos.puerta.getZ()).withStyle(ChatFormatting.GRAY));
        Evento.sonido(server, Sonidos.PUERTA, 1F, 1F);
    }

    static boolean cerrarPuerta(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        if (datos.puerta == null) return false;
        construirPuerta(nivel(server), datos, false);
        datos.puerta = null;
        datos.setDirty();
        return true;
    }

    /** La puerta de la plaza no lleva marco propio: llena el hueco del arco. */
    private static boolean enArco(DatosEvento datos) {
        return datos.puerta.equals(Mapa.puerta());
    }

    /** Qué hay en ese punto del plano de la puerta: 0 nada, 1 marco, 2 portal. */
    private static int pieza(DatosEvento datos, int i, int y) {
        if (enArco(datos)) return Mapa.huecoArco(i, y) ? 2 : y >= 0 && (Mapa.huecoArco(i - 1, y) || Mapa.huecoArco(i + 1, y) || Mapa.huecoArco(i, y - 1) || Mapa.huecoArco(i, y + 1)) ? 1 : 0;
        if (Math.abs(i) > 2 || y < 0 || y > 5) return 0;
        return Math.abs(i) == 2 || y == 0 || y == 5 ? 1 : 2;
    }

    private static void construirPuerta(ServerLevel nivel, DatosEvento datos, boolean abrir) {
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        BlockState portal = Blocks.NETHER_PORTAL.defaultBlockState().setValue(NetherPortalBlock.AXIS, datos.puertaEje);
        for (int i = -ANCHO_PUERTA; i <= ANCHO_PUERTA; i++) {
            for (int y = 0; y <= ALTO_PUERTA; y++) {
                int que = pieza(datos, i, y);
                // El marco del arco es parte de la plaza y se queda donde está.
                if (que == 0 || que == 1 && enArco(datos)) continue;
                nivel.setBlock(datos.puerta.relative(datos.puertaEje, i).above(y), !abrir ? Blocks.AIR.defaultBlockState() : que == 1 ? Blocks.OBSIDIAN.defaultBlockState() : portal, flags);
            }
        }
    }

    private static AABB huecoPuerta(DatosEvento datos) {
        int ancho = enArco(datos) ? 3 : 1, alto = enArco(datos) ? 11 : 4;
        BlockPos a = datos.puerta.relative(datos.puertaEje, -ancho).above();
        BlockPos b = datos.puerta.relative(datos.puertaEje, ancho).above(alto);
        return new AABB(a, b.offset(1, 1, 1)).deflate(datos.puertaEje == Direction.Axis.X ? 0 : 0.3, 0, datos.puertaEje == Direction.Axis.X ? 0.3 : 0);
    }

    private static void probarPuerta(ServerPlayer p, DatosEvento datos) {
        Ficha f = datos.fichas.get(p.getUUID());
        int pide = Config.VIDAS_PUERTA.get();
        Component rechazo = f.rol == Rol.NINO && !Config.PUERTA_NINOS.get() ? Component.translatable("purgatorio.puerta.nino")
                : pide > 0 && f.vidas != pide ? Component.translatable("purgatorio.puerta.vidas", pide, f.vidas) : null;
        if (rechazo == null) {
            Evento.salvar(p);
            ajustar(p);
            return;
        }
        p.displayClientMessage(rechazo.copy().withStyle(ChatFormatting.RED), true);
        Vec3 fuera = p.position().subtract(Vec3.atCenterOf(datos.puerta));
        boolean ejeX = datos.puertaEje == Direction.Axis.X;
        double lado = Math.signum(ejeX ? fuera.z : fuera.x);
        if (lado == 0) lado = 1;
        p.setDeltaMovement(ejeX ? 0 : lado * 0.8, 0.3, ejeX ? lado * 0.8 : 0);
        p.hurtMarked = true;
    }

    private static boolean esPuerta(DatosEvento datos, BlockPos pos) {
        if (datos.puerta == null) return false;
        BlockPos d = pos.subtract(datos.puerta);
        int ancho = datos.puertaEje == Direction.Axis.X ? d.getX() : d.getZ();
        int fondo = datos.puertaEje == Direction.Axis.X ? d.getZ() : d.getX();
        return fondo == 0 && pieza(datos, ancho, d.getY()) > 0;
    }

    // ---------------------------------------------------------------- eventos de Forge

    @SubscribeEvent
    public static void alCerrar(ServerStoppedEvent e) {
        zonaParada = false;
        llegan.clear();
        vistos.clear();
        sinMapa.clear();
        olvidar();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void antesDeMorir(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && participa(p)) Inventarios.impedirAbatido(p);
    }

    /** Tombstone vuelve inmune durante minutos a quien reaparece; en el evento solo vale nuestra protección. */
    @SubscribeEvent
    public static void alRecibirEfecto(MobEffectEvent.Applicable e) {
        if (e.getEntity() instanceof ServerPlayer p && FORMA_FANTASMAL.equals(ForgeRegistries.MOB_EFFECTS.getKey(e.getEffectInstance().getEffect()))
                && participa(p)) e.setResult(Event.Result.DENY);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void alAtacar(LivingAttackEvent e) {
        // Durante la tregua ni golpes, ni flechas, ni balas entre jugadores. Los mobs, las caídas y la zona sí hacen daño.
        if (e.getEntity() instanceof ServerPlayer victima && e.getSource().getEntity() instanceof ServerPlayer otro && otro != victima
                && Evento.enGracia(victima.server) && participa(victima) && participa(otro)) {
            e.setCanceled(true);
            otro.displayClientMessage(Component.translatable("purgatorio.gracia.golpe").withStyle(ChatFormatting.GREEN), true);
            return;
        }
        if (e.getSource().getEntity() instanceof ServerPlayer atacante && atacante != e.getEntity()) protegidos.remove(atacante.getUUID());
        if (!(e.getEntity() instanceof ServerPlayer p) || p.level().dimension() != DIMENSION) return;
        if (e.getSource().is(DamageTypes.OUTSIDE_BORDER)) {
            // La zona solo hace daño a quien juega: los admins se mueven libres.
            if (!participa(p)) e.setCanceled(true);
            return;
        }
        Integer hasta = protegidos.get(p.getUUID());
        if (hasta == null || e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (p.server.getTickCount() < hasta) e.setCanceled(true);
        else protegidos.remove(p.getUUID());
    }

    /** Ahora mismo ningún otro jugador puede hacerle nada: hay tregua o acaba de aparecer. */
    static boolean intocable(ServerPlayer p) {
        Integer hasta = protegidos.get(p.getUUID());
        return Evento.enGracia(p.server) || hasta != null && p.server.getTickCount() < hasta;
    }

    /**
     * Tombstone rescata a quien va a morir fuera del borde y lo devuelve curado. Aquí la zona tiene que
     * poder matar: se deja la vida a 0 y vanilla sigue con la muerte (tótem incluido).
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void alDanarFueraDeZona(LivingDamageEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && participa(p) && !p.level().getWorldBorder().isWithinBounds(p.blockPosition())
                && e.getAmount() >= p.getHealth() + p.getAbsorptionAmount()) {
            e.setCanceled(true);
            p.setHealth(0F);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void alGolpear(LivingHurtEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getSource().getEntity() instanceof ServerPlayer atacante && p != atacante
                && participa(p) && participa(atacante)) {
            int hasta = p.server.getTickCount() + Config.COMBATE.get() * 20;
            combate.put(p.getUUID(), hasta);
            combate.put(atacante.getUUID(), hasta);
        }
    }

    /** Huir desconectándose en plena pelea cuenta como morir. */
    static void alSalirEnCombate(ServerPlayer p) {
        protegidos.remove(p.getUUID());
        sinMapa.remove(p.getUUID());
        Integer hasta = combate.remove(p.getUUID());
        if (hasta == null || p.server.getTickCount() >= hasta || Evento.cerrando(p.server) || Pausa.en(p.server) || !participa(p) || !p.isAlive()) return;
        Registro.apuntar(p, null);
        if (!Evento.conserva(DatosEvento.de(p.server).fichas.get(p.getUUID()))) Inventarios.soltar(p);
        Evento.contarMuerte(p);
        p.setHealth(p.getMaxHealth());
        BlockPos sitio = sitioGenerado(nivel(p.server), 30);
        p.setPos(Vec3.atBottomCenterOf(sitio));
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void alReaparecer(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        combate.remove(p.getUUID());
        devolverCama(p);
        if (participa(p)) {
            Ficha f = DatosEvento.de(p.server).fichas.get(p.getUUID());
            // Lo que haya puesto keepInventory o una tumba no cuenta.
            if (f.bolsa != null && !f.deCero) Inventarios.reponer(p, f.bolsa);
            else Inventarios.vaciar(p);
            f.bolsa = null;
            f.deCero = f.recolocar = f.fuera = false;
            if (p.level().dimension() != DIMENSION) aparecer(p);
            else alAparecer(p);
            // Vanilla aún no ha cambiado al jugador nuevo por el muerto y dentro de la misma dimensión no se le puede mover: en el próximo tick.
            if (fueraDeZona(p)) {
                f.recolocar = true;
                recibir(p);
            }
            minimapa(p);
            // Las dos cosas a la vez: si el servidor se cae, o tiene lo suyo encima o sigue en la bolsa, pero nunca ninguna.
            p.server.getPlayerList().saveAll();
            DatosEvento.escribir(p.server);
        }
        enviarZona(p);
        Evento.sincronizar(p);
    }

    @SubscribeEvent
    public static void alEntrar(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        enviarZona(p);
        recibir(p);
    }

    @SubscribeEvent
    public static void alCambiarDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        enviarZona(p);
        Evento.sincronizar(p);
    }

    @SubscribeEvent
    public static void alViajar(EntityTravelToDimensionEvent e) {
        if (e.getEntity().level().dimension() != DIMENSION || e.getDimension() == DIMENSION) return;
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        DatosEvento datos = DatosEvento.de(p.server);
        // Nadie sale jugando (Waystones, portales...) y la puerta no lleva a nadie al Nether.
        if (participa(p) || (e.getDimension() == Level.NETHER && datos.puerta != null && p.getBoundingBox().inflate(1).intersects(huecoPuerta(datos)))) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void alRomper(BlockEvent.BreakEvent e) {
        if (e.getPlayer() instanceof ServerPlayer p && p.level().dimension() == DIMENSION
                && participa(p) && esPuerta(DatosEvento.de(p.server), e.getPos())) e.setCanceled(true);
    }
}
