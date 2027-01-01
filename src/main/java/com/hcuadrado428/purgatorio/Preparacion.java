package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.mapa.Mapa;
import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Genera el terreno de toda la arena antes de que haga falta. Se piden muchos chunks a la vez y los hacen los hilos del juego
 * mientras el servidor sigue a lo suyo: con varios núcleos va varias veces más rápido que de uno en uno, y sin dar tirones.
 */
public final class Preparacion {
    private static final org.slf4j.Logger LOG = LogUtils.getLogger();
    private static final TicketType<ChunkPos> GENERAR = TicketType.create("purgatorio_generar", Comparator.comparingLong(ChunkPos::toLong));
    private static final int RADIO = Mapa.LADO / 32 + 2, TOTAL = (2 * RADIO + 1) * (2 * RADIO + 1);
    private static final int A_LA_VEZ = Math.max(24, Math.min(64, Runtime.getRuntime().availableProcessors() * 8));
    /** Si un chunk no llega en este tiempo, se sigue sin él: ya se hará cuando alguien se acerque. */
    private static final int ESPERA = 1200;

    /** Los que se están haciendo, del más antiguo al más nuevo, y en qué tick se pidieron. */
    private static final Map<Integer, Integer> enCurso = new LinkedHashMap<>();
    private static int siguiente, desde, avisado;
    private static long empezo;
    private static ServerBossEvent barra;

    private Preparacion() {}

    /** Empieza de cero. Si ya está en ello, sigue por donde iba. */
    static boolean empezar(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        if (datos.chunksPendientes > 0) return false;
        datos.chunksPendientes = TOTAL;
        datos.setDirty();
        empezo = 0;
        return true;
    }

    static boolean trabajando(MinecraftServer server) {
        return DatosEvento.de(server).chunksPendientes > 0;
    }

    static int porcentaje(MinecraftServer server) {
        return (int) (100L * (TOTAL - DatosEvento.de(server).chunksPendientes) / TOTAL);
    }

    static void alTick(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        if (datos.chunksPendientes <= 0) {
            if (barra != null || !enCurso.isEmpty()) olvidar();
            return;
        }
        ServerChunkCache chunks = Arena.nivel(server).getChunkSource();
        if (empezo == 0) {
            empezo = System.nanoTime();
            siguiente = desde = TOTAL - datos.chunksPendientes;
            avisado = porcentaje(server) / 25;
        }
        int tick = server.getTickCount();
        for (Iterator<Map.Entry<Integer, Integer>> i = enCurso.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<Integer, Integer> x = i.next();
            ChunkPos c = chunk(x.getKey());
            if (chunks.getChunkNow(c.x, c.z) == null) {
                if (tick - x.getValue() < ESPERA) continue;
                LOG.warn("Purgatorio: el terreno de {} tarda demasiado y se deja para luego", c);
            }
            chunks.removeRegionTicket(GENERAR, c, 0, c);
            i.remove();
        }
        // Con gente jugando y el servidor justo de fuerzas, menos a la vez.
        int tope = server.getAverageTickTime() > 45F && server.getPlayerList().getPlayerCount() > 0 ? A_LA_VEZ / 4 : A_LA_VEZ;
        while (siguiente < TOTAL && enCurso.size() < tope) {
            ChunkPos c = chunk(siguiente);
            chunks.addRegionTicket(GENERAR, c, 0, c);
            enCurso.put(siguiente++, tick);
        }
        // Lo que se guarda es hasta dónde está todo hecho, para seguir desde ahí si se cierra a medias.
        datos.chunksPendientes = TOTAL - (enCurso.isEmpty() ? siguiente : enCurso.keySet().iterator().next());
        datos.setDirty();
        if (datos.chunksPendientes == 0) {
            long s = (System.nanoTime() - empezo) / 1_000_000_000L;
            avisar(server, Component.translatable("purgatorio.mapa.listo", Minieventos.reloj((int) s)));
            olvidar();
            return;
        }
        if (tick % 20 == 0) contar(server);
    }

    /** La barra solo la ven los admins; a la consola llega uno de cada cuatro. */
    private static void contar(MinecraftServer server) {
        int hechos = siguiente - enCurso.size(), p = (int) (100L * hechos / TOTAL);
        double s = (System.nanoTime() - empezo) / 1e9;
        Component texto = hechos - desde < 100 ? Component.translatable("purgatorio.mapa.progreso", p)
                : Component.translatable("purgatorio.mapa.progreso.quedan", p, Minieventos.reloj((int) Math.ceil(s / (hechos - desde) * (TOTAL - hechos))));
        if (barra == null) barra = new ServerBossEvent(texto, BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);
        barra.setName(texto);
        barra.setProgress(Math.min(1F, hechos / (float) TOTAL));
        for (ServerPlayer q : server.getPlayerList().getPlayers()) {
            if (q.hasPermissions(2)) barra.addPlayer(q);
            else barra.removePlayer(q);
        }
        if (p / 25 > avisado) {
            avisado = p / 25;
            server.sendSystemMessage(texto);
        }
    }

    static void avisar(MinecraftServer server, Component texto) {
        server.sendSystemMessage(texto);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.hasPermissions(2)) p.sendSystemMessage(texto);
    }

    /** En espiral desde la plaza: lo primero que está listo es lo primero que se pisa. */
    static ChunkPos chunk(int i) {
        if (i == 0) return new ChunkPos(0, 0);
        int r = (int) Math.ceil((Math.sqrt(i + 1) - 1) / 2), lado = 2 * r, k = i - (lado - 1) * (lado - 1), d = k % lado;
        return switch (k / lado) {
            case 0 -> new ChunkPos(-r + d, -r);
            case 1 -> new ChunkPos(r, -r + d);
            case 2 -> new ChunkPos(r - d, r);
            default -> new ChunkPos(-r, r - d);
        };
    }

    private static void olvidar() {
        if (barra != null) barra.removeAllPlayers();
        barra = null;
        enCurso.clear();
        empezo = 0;
    }

    @SubscribeEvent
    public static void alCerrar(ServerStoppedEvent e) {
        olvidar();
    }
}
