package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.mapa.Mapa;
import com.hcuadrado428.purgatorio.DatosEvento.Ficha;
import com.mojang.authlib.GameProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerNegotiationEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Reglas del evento. Todo corre en el hilo del servidor. */
public final class Evento {
    /** Ticks que faltan para empezar; -1 si no hay cuenta atrás. */
    private static int cuentaAtras = -1;
    /** Lo que ha de sonar dentro de un rato, y en qué tick. */
    private static final Map<SoundEvent, Integer> luego = new HashMap<>();
    private static final Set<ServerPlayer> muertesPendientes = new HashSet<>();
    private static final Map<UUID, Integer> expulsiones = new HashMap<>();
    /** Cuándo reaparece solo cada muerto. */
    private static final Map<UUID, Integer> vuelven = new HashMap<>();
    private static final Map<UUID, ServerBossEvent> barras = new HashMap<>();
    private static ServerBossEvent barraGracia;
    private static final Set<UUID> mirandoPanel = new HashSet<>();

    private Evento() {}

    // ---------------------------------------------------------------- abrir y cerrar el servidor

    /** El servidor se está cerrando, por la orden o por un fallo: que los jugadores salgan no es cosa suya. */
    static boolean cerrando(MinecraftServer server) {
        return !server.isRunning() || server.isStopped();
    }

    /** Sin nadie conectado se paran la tregua, la zona, las cuevas y el punto caliente. */
    static boolean vacio(MinecraftServer server) {
        return server.getPlayerList().getPlayerCount() == 0;
    }

    /** No corre ningún reloj de la partida. */
    static boolean parado(MinecraftServer server) {
        return vacio(server) || Pausa.en(server);
    }

    // ---------------------------------------------------------------- inicio y fin

    public static boolean enCuentaAtras() {
        return cuentaAtras >= 0;
    }

    public static boolean iniciar(MinecraftServer server) {
        if (DatosEvento.de(server).enMarcha || enCuentaAtras()) return false;
        if (DatosEvento.de(server).cofres.isEmpty()) Preparacion.avisar(server, Component.translatable("purgatorio.inicio.sin_preparar").withStyle(ChatFormatting.RED));
        else if (Preparacion.trabajando(server)) Preparacion.avisar(server, Component.translatable("purgatorio.inicio.a_medias", Preparacion.porcentaje(server)).withStyle(ChatFormatting.YELLOW));
        cuentaAtras = Config.CUENTA_ATRAS.get() * 20;
        if (cuentaAtras == 0) comenzar(server);
        refrescarPaneles(server);
        return true;
    }

    private static void comenzar(MinecraftServer server) {
        cuentaAtras = -1;
        luego.clear();
        muertesPendientes.clear();
        expulsiones.clear();
        vuelven.clear();
        DatosEvento datos = DatosEvento.de(server);
        datos.enMarcha = true;
        datos.pausa = -1;
        Registro.nuevaPartida(server);
        datos.gracia = Config.GRACIA.get() * 1200;
        datos.fichas.values().forEach(f -> {
            f.vidas = f.rol.vidasMaximas();
            f.salvado = false;
            f.fuera = f.recolocar = false;
            f.bolsa = null;
            // Seguía dentro cuando acabó la anterior y no ha vuelto a entrar: que no se traiga lo que llevaba.
            f.deCero = f.guardado != null;
        });
        // Todos empiezan con cofres recién llenos, aunque alguien los haya abierto antes de visita.
        Minieventos.olvidar(server);
        Fauna.renovar(server);
        Jefe.quitar(server);
        Modernos.apagarLocalizador(server);
        if (Config.COFRES_AZAR.get()) Cofres.barajar(server);
        Backrooms.olvidar(server);
        datos.gordos = 0;
        callarProgresos(server, datos);
        Backrooms.moverPuertas(server);
        Cofres.reponerTodos(server);
        datos.setDirty();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (ficha(server, p.getGameProfile()).deCero) Arena.recibir(p);
            // Quien estaba muerto en el mundo normal reaparece solo y entra con los demás.
            if (p.isDeadOrDying() && datos.jugando(p.getUUID())) vuelven.put(p.getUUID(), server.getTickCount() + 10);
            sincronizar(p);
        }
        DatosEvento.escribir(server);
        titulo(server, Component.translatable("purgatorio.titulo.inicio").withStyle(ChatFormatting.DARK_RED),
                (datos.gracia > 0 ? Component.translatable("purgatorio.gracia.inicio", datos.gracia / 1200) : Component.translatable("purgatorio.titulo.inicio.sub")).withStyle(ChatFormatting.GRAY));
        // Cuando ya estén todos en la arena, por lo mismo.
        sonidoLuego(server, Sonidos.CUERNO, 40);
        refrescarPaneles(server);
    }

    public static boolean detener(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        if (!datos.enMarcha && !enCuentaAtras()) return false;
        boolean estabaEnMarcha = datos.enMarcha;
        cuentaAtras = -1;
        luego.clear();
        Pausa.olvidar(server);
        datos.enMarcha = false;
        datos.gracia = 0;
        devolverProgresos(server, datos);
        quitarBarraGracia();
        DatosEvento.escribir(server);
        muertesPendientes.clear();
        expulsiones.clear();
        Arena.olvidar();
        Jefe.quitar(server);
        Minieventos.olvidar(server);
        server.getPlayerList().getPlayers().forEach(Evento::sincronizar);
        server.getPlayerList().broadcastSystemMessage(Component.translatable(
                estabaEnMarcha ? "purgatorio.fin" : "purgatorio.cancelado").withStyle(ChatFormatting.GRAY), false);
        // Al cambiar de mundo el cliente corta lo que esté sonando: tiene que empezar ya de vuelta.
        if (estabaEnMarcha) sonidoLuego(server, Sonidos.FIN, 40);
        refrescarPaneles(server);
        return true;
    }

    /** «Fulano ha conseguido Cúbreme de diamantes» le dice a todo el mundo lo que lleva encima. Su dueño lo sigue viendo. */
    private static void callarProgresos(MinecraftServer server, DatosEvento datos) {
        GameRules.BooleanValue regla = server.getGameRules().getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS);
        if (Config.PROGRESOS.get() || datos.progresos >= 0) return;
        datos.progresos = regla.get() ? 1 : 0;
        regla.set(false, server);
    }

    private static void devolverProgresos(MinecraftServer server, DatosEvento datos) {
        if (datos.progresos >= 0) server.getGameRules().getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(datos.progresos == 1, server);
        datos.progresos = -1;
    }

    // ---------------------------------------------------------------- tregua

    static boolean enGracia(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        return datos.enMarcha && datos.gracia > 0;
    }

    /** Alarga, acorta o termina (0) la tregua de la partida en marcha. */
    static boolean ponerGracia(MinecraftServer server, int minutos) {
        DatosEvento datos = DatosEvento.de(server);
        if (!datos.enMarcha || minutos == 0 && datos.gracia == 0) return false;
        datos.gracia = minutos * 1200;
        datos.setDirty();
        if (minutos == 0) acabarGracia(server);
        else server.getPlayerList().broadcastSystemMessage(Component.translatable("purgatorio.gracia.quedan", minutos).withStyle(ChatFormatting.GREEN), false);
        return true;
    }

    private static void acabarGracia(MinecraftServer server) {
        quitarBarraGracia();
        titulo(server, Component.translatable("purgatorio.gracia.fin").withStyle(ChatFormatting.DARK_RED),
                Component.translatable("purgatorio.gracia.fin.sub").withStyle(ChatFormatting.GRAY));
        sonido(server, Sonidos.CUERNO, 1F, 0.9F);
    }

    private static void quitarBarraGracia() {
        if (barraGracia != null) barraGracia.removeAllPlayers();
        barraGracia = null;
    }

    private static void tickGracia(MinecraftServer server) {
        if (!enGracia(server) || parado(server)) return;
        DatosEvento datos = DatosEvento.de(server);
        datos.gracia--;
        if (datos.gracia == 0) {
            datos.setDirty();
            acabarGracia(server);
            return;
        }
        if (datos.gracia % 20 != 0) return;
        datos.setDirty();
        int s = datos.gracia / 20;
        if (s == 600 || s == 300 || s == 60) {
            server.getPlayerList().broadcastSystemMessage(Component.translatable("purgatorio.gracia.quedan", s / 60).withStyle(ChatFormatting.YELLOW), false);
            sonido(server, Sonidos.AVISO, 1F, 1F);
        } else if (s <= 5) {
            sonido(server, Sonidos.CUENTA, 1F, 1F);
        }
        Component nombre = Component.translatable("purgatorio.gracia.barra", String.format("%d:%02d", s / 60, s % 60));
        if (barraGracia == null) barraGracia = new ServerBossEvent(nombre, BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
        barraGracia.setName(nombre);
        barraGracia.setProgress(Math.min(1F, datos.gracia / (float) Math.max(1200, Config.GRACIA.get() * 1200)));
        // Quien acaba de entrar o de reaparecer se suma aquí.
        for (ServerPlayer p : server.getPlayerList().getPlayers()) barraGracia.addPlayer(p);
    }

    // ---------------------------------------------------------------- rangos y vidas

    /** Rango de quien aún no tiene uno puesto: los operadores quedan fuera del evento. */
    public static Rol rolPorDefecto(MinecraftServer server, GameProfile perfil) {
        return server.getProfilePermissions(perfil) >= 2 ? Rol.NO_AFECTADO : Rol.JUGADOR;
    }

    /** Devuelve la ficha del jugador y la crea si no existe. */
    public static Ficha ficha(MinecraftServer server, GameProfile perfil) {
        DatosEvento datos = DatosEvento.de(server);
        Ficha f = datos.fichas.get(perfil.getId());
        if (f == null) {
            Rol rol = rolPorDefecto(server, perfil);
            f = new Ficha(perfil.getName(), rol, rol.vidasMaximas());
            datos.fichas.put(perfil.getId(), f);
            datos.setDirty();
        } else if (perfil.getName() != null && !perfil.getName().equals(f.nombre)) {
            f.nombre = perfil.getName();
            datos.setDirty();
        }
        return f;
    }

    public static void ponerRol(MinecraftServer server, GameProfile perfil, Rol rol) {
        Ficha f = ficha(server, perfil);
        if (f.rol == rol) return;
        // Cambiar entre Jugador y Niño a mitad del evento no regala vidas ni revive.
        boolean conserva = DatosEvento.de(server).enMarcha && f.rol.afectado() && rol.afectado();
        f.vidas = conserva ? Math.min(f.vidas, rol.vidasMaximas()) : rol.vidasMaximas();
        f.rol = rol;
        f.salvado = false;
        cambiado(server, perfil.getId());
    }

    /** Pone las vidas exactas, entre 0 y el máximo del rango. Con 0 queda eliminado. */
    public static int ponerVidas(MinecraftServer server, GameProfile perfil, int vidas) {
        Ficha f = ficha(server, perfil);
        boolean estabaEliminado = DatosEvento.de(server).eliminado(perfil.getId());
        f.vidas = Math.max(0, Math.min(vidas, f.rol.vidasMaximas()));
        if (!estabaEliminado && DatosEvento.de(server).eliminado(perfil.getId())) eliminar(server, perfil.getId(), f);
        cambiado(server, perfil.getId());
        return f.vidas;
    }

    private static void cambiado(MinecraftServer server, UUID id) {
        DatosEvento datos = DatosEvento.de(server);
        if (datos.enMarcha) DatosEvento.escribir(server);
        else datos.setDirty();
        if (!datos.eliminado(id)) expulsiones.remove(id);
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p != null) sincronizar(p);
        refrescarPaneles(server);
    }

    // ---------------------------------------------------------------- muertes

    /*
     * Otros mods pueden salvar al jugador (Incapacitated lo deja abatido, un tótem...). Por eso aquí
     * solo se apunta la muerte, y la vida se resta al final del tick si de verdad ha muerto.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void alMorir(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer) && DatosEvento.de(p.server).enMarcha) {
            muertesPendientes.add(p);
            Registro.apuntar(p, e.getSource());
            if (Arena.participa(p)) guardarOSoltar(p);
        }
    }

    /** Hasta la última muerte se conserva todo. En la última cae al suelo, para quien lo recoja. */
    private static void guardarOSoltar(ServerPlayer p) {
        Ficha f = ficha(p.server, p.getGameProfile());
        if (conserva(f)) f.bolsa = Inventarios.recoger(p);
        else Inventarios.soltar(p);
    }

    static boolean conserva(Ficha f) {
        return Config.CONSERVAR.get() && f.vidas > 1;
    }

    static void contarMuerte(ServerPlayer p) {
        MinecraftServer server = p.server;
        DatosEvento datos = DatosEvento.de(server);
        Ficha f = ficha(server, p.getGameProfile());
        if (!datos.jugando(p.getUUID())) return;
        f.vidas--;
        Registro.Autor autor = Registro.confirmar(p, f.vidas);
        int espera = (f.vidas > 0 ? Config.REAPARECER : Config.ESPERA_EXPULSION).get() * 20;
        Red.Caida caida = new Red.Caida(p.getUUID(), f.nombre, autor.jugador(), autor.nombre(), autor.con(), f.vidas, f.rol.vidasMaximas(), espera);
        for (ServerPlayer q : server.getPlayerList().getPlayers()) Red.enviar(q, caida);
        Arena.efectoMuerte(p, f.vidas == 0);
        if (f.vidas == 0) {
            eliminar(server, p.getUUID(), f);
        } else {
            // Las demás ya se ven en pantalla. Que a alguien le quede una sola interesa a todos.
            if (f.vidas == 1) server.getPlayerList().broadcastSystemMessage(Component.translatable("purgatorio.muerte.ultima", f.nombre, f.vidas).withStyle(ChatFormatting.RED), false);
            if (p.isDeadOrDying() && Arena.participa(p)) {
                Arena.prepararVuelta(p);
                vuelven.put(p.getUUID(), server.getTickCount() + espera);
            }
        }
        cambiado(server, p.getUUID());
    }

    private static void eliminar(MinecraftServer server, UUID id, Ficha f) {
        titulo(server, Component.literal(f.nombre).withStyle(ChatFormatting.DARK_RED),
                Component.translatable("purgatorio.eliminado.sub").withStyle(ChatFormatting.GRAY));
        // Quien muere lo oye con su animación, un poco después.
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (!p.getUUID().equals(id)) sonido(p, Sonidos.ELIMINADO, 1F, 1F);
        expulsiones.put(id, server.getTickCount() + Config.ESPERA_EXPULSION.get() * 20);
        avisarUltimo(server);
    }

    /** Solo informa: el evento lo cierra siempre un admin. */
    private static void avisarUltimo(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        List<UUID> quedan = datos.fichas.keySet().stream().filter(datos::jugando).toList();
        if (quedan.size() == 1 && datos.fichas.values().stream().filter(f -> f.rol.afectado()).count() > 1) {
            server.getPlayerList().broadcastSystemMessage(Component.translatable("purgatorio.ultimo",
                    datos.fichas.get(quedan.get(0)).nombre).withStyle(ChatFormatting.GOLD), false);
            // Después del de quien acaba de caer o de salvarse.
            sonidoLuego(server, Sonidos.ULTIMO, 90);
        }
    }

    /** Cruza la puerta: queda a salvo y sale de la arena. */
    static void salvar(ServerPlayer p) {
        DatosEvento datos = DatosEvento.de(p.server);
        Ficha f = datos.fichas.get(p.getUUID());
        f.salvado = true;
        titulo(p.server, Component.literal(f.nombre).withStyle(ChatFormatting.LIGHT_PURPLE),
                Component.translatable("purgatorio.puerta.cruza").withStyle(ChatFormatting.GRAY));
        sonido(p.server, Sonidos.SALVADO, 1F, 1F);
        cambiado(p.server, p.getUUID());
        avisarUltimo(p.server);
    }

    private static Component motivoExpulsion() {
        return Component.translatable("purgatorio.expulsado");
    }

    // ---------------------------------------------------------------- eventos de Forge

    @SubscribeEvent
    public static void alTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer server = e.getServer();

        if (!muertesPendientes.isEmpty()) {
            List<ServerPlayer> muertes = new ArrayList<>(muertesPendientes);
            muertesPendientes.clear();
            for (ServerPlayer p : muertes) {
                if (p.isDeadOrDying()) {
                    contarMuerte(p);
                    continue;
                }
                // Otro mod lo ha salvado en el último momento.
                Ficha f = DatosEvento.de(server).fichas.get(p.getUUID());
                if (f != null && f.bolsa != null) {
                    float vida = p.getHealth();
                    Inventarios.reponer(p, f.bolsa);
                    p.setHealth(vida);
                    f.bolsa = null;
                }
            }
        }
        if (!vuelven.isEmpty()) reaparecer(server);
        luego.entrySet().removeIf(x -> {
            if (server.getTickCount() < x.getValue()) return false;
            sonido(server, x.getKey(), 1F, 1F);
            return true;
        });

        if (cuentaAtras > 0) {
            if (cuentaAtras % 20 == 0) {
                int s = cuentaAtras / 20;
                if (s <= 10 || s % 10 == 0) {
                    titulo(server, Component.literal(String.valueOf(s)).withStyle(ChatFormatting.RED),
                            Component.translatable("purgatorio.titulo.cuenta").withStyle(ChatFormatting.GRAY));
                    sonido(server, Sonidos.CUENTA, 1F, 1F);
                }
                refrescarPaneles(server);
            }
            if (--cuentaAtras == 0) comenzar(server);
        }

        Pausa.alTick(server);
        tickGracia(server);
        Arena.alTick(server);
        if (!Pausa.en(server)) {
            Cofres.alTick(server);
            Mobs.alTick(server);
            Fauna.alTick(server);
            Jefe.alTick(server);
            Backrooms.alTick(server);
            Minieventos.alTick(server);
        }
        if (server.getTickCount() % 20 == 7 && Config.NOMBRES_LUGARES.get()) decirLugares(server);

        if (!expulsiones.isEmpty()) {
            for (Map.Entry<UUID, Integer> x : new ArrayList<>(expulsiones.entrySet())) {
                if (server.getTickCount() < x.getValue()) continue;
                expulsiones.remove(x.getKey());
                ServerPlayer p = server.getPlayerList().getPlayer(x.getKey());
                if (p != null && DatosEvento.de(server).eliminado(x.getKey())) p.connection.disconnect(motivoExpulsion());
            }
        }
    }

    /** Lo mismo que si pulsara el botón de reaparecer. */
    private static void reaparecer(MinecraftServer server) {
        for (Map.Entry<UUID, Integer> x : new ArrayList<>(vuelven.entrySet())) {
            if (server.getTickCount() < x.getValue()) continue;
            vuelven.remove(x.getKey());
            ServerPlayer p = server.getPlayerList().getPlayer(x.getKey());
            if (p == null || !p.isDeadOrDying() || DatosEvento.de(server).eliminado(x.getKey())) continue;
            if (Arena.participa(p)) Arena.revisarVuelta(p);
            p.connection.handleClientCommand(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
        }
    }

    private static final Map<UUID, String> lugares = new HashMap<>();

    /** Al llegar a un sitio con nombre se lee sobre la barra de objetos. No se repite hasta pasar por otro. */
    private static void decirLugares(MinecraftServer server) {
        for (ServerPlayer p : Arena.nivel(server).players()) {
            if (!Arena.participa(p) && !Arena.visita(p)) continue;
            String clave = Mapa.lugar(p.getBlockX(), p.getBlockY(), p.getBlockZ());
            // Con las cuevas cerrándose, ahí abajo solo importa el aviso.
            if (DatosEvento.de(server).cuevas >= 0 && Mapa.bajoTecho(p.getBlockX(), p.getBlockY(), p.getBlockZ())) continue;
            if (clave != null && !clave.equals(lugares.put(p.getUUID(), clave))) p.displayClientMessage(Component.translatable(clave).withStyle(ChatFormatting.GOLD), true);
        }
    }

    /** Rechaza a los eliminados antes de que lleguen a entrar en el mundo. */
    @SubscribeEvent
    public static void alConectar(PlayerNegotiationEvent e) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && DatosEvento.de(server).eliminado(e.getProfile().getId())
                && e.getConnection().getPacketListener() instanceof ServerLoginPacketListenerImpl login) {
            login.disconnect(motivoExpulsion());
        }
    }

    @SubscribeEvent
    public static void alEntrar(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        DatosEvento datos = DatosEvento.de(p.server);
        if (datos.enMarcha) ficha(p.server, p.getGameProfile());
        if (datos.eliminado(p.getUUID())) expulsiones.put(p.getUUID(), 0);
        // Se cerró el servidor, o se fue, antes de reaparecer.
        else if (p.isDeadOrDying() && datos.jugando(p.getUUID())) vuelven.put(p.getUUID(), p.server.getTickCount() + 40);
        if (!datos.eliminado(p.getUUID())) Resumen.decir(p);
        sincronizar(p);
        refrescarPaneles(p.server);
    }

    @SubscribeEvent
    public static void alSalir(PlayerEvent.PlayerLoggedOutEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (muertesPendientes.remove(p) && p.isDeadOrDying()) contarMuerte(p);
        else Arena.alSalirEnCombate(p);
        if (barraGracia != null) barraGracia.removePlayer(p);
        ServerBossEvent barra = barras.remove(p.getUUID());
        if (barra != null) barra.removeAllPlayers();
        mirandoPanel.remove(p.getUUID());
        expulsiones.remove(p.getUUID());
        vuelven.remove(p.getUUID());
        // En este momento todavía figura como conectado: el panel se refresca en el siguiente tick.
        p.server.tell(new net.minecraft.server.TickTask(p.server.getTickCount(), () -> refrescarPaneles(p.server)));
    }

    /** Si reaparece antes de que acabe el tick en que murió, la muerte también cuenta. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void alClonar(PlayerEvent.Clone e) {
        if (e.isWasDeath() && e.getOriginal() instanceof ServerPlayer p && muertesPendientes.remove(p)) contarMuerte(p);
    }

    @SubscribeEvent
    public static void alReaparecer(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && DatosEvento.de(p.server).eliminado(p.getUUID())) {
            expulsiones.put(p.getUUID(), 0);
        }
    }

    @SubscribeEvent
    public static void alCerrar(ServerStoppedEvent e) {
        cuentaAtras = -1;
        luego.clear();
        muertesPendientes.clear();
        expulsiones.clear();
        vuelven.clear();
        barras.clear();
        barraGracia = null;
        mirandoPanel.clear();
    }

    // ---------------------------------------------------------------- HUD y panel

    /**
     * Las vidas ocupan una barra de jefe que el cliente dibuja a su manera. Así se colocan solas
     * respecto a las barras de otros mods y a Jade, en vez de pintarse encima.
     */
    static void sincronizar(ServerPlayer p) {
        DatosEvento datos = DatosEvento.de(p.server);
        Ficha f = datos.fichas.get(p.getUUID());
        ServerBossEvent barra = barras.get(p.getUUID());
        Arena.velocidad(p);
        // De visita se ve una muestra: 3 vidas de 5, para comprobar los dos tipos de corazón.
        boolean muestra = Arena.visita(p);
        Arena.minimapa(p);
        if (!muestra && (!datos.enMarcha || f == null || !f.rol.afectado() || f.salvado)) {
            if (barra != null) barra.removeAllPlayers();
            barras.remove(p.getUUID());
            return;
        }
        int vidas = muestra ? 3 : f.vidas, maximo = muestra ? 5 : f.rol.vidasMaximas();
        Component nombre = Component.translatable("purgatorio.hud", vidas, maximo);
        if (barra == null) {
            barra = new ServerBossEvent(nombre, BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
            barras.put(p.getUUID(), barra);
        }
        Red.enviar(p, new Red.Hud(barra.getId(), vidas, maximo, !muestra));
        barra.setName(nombre);
        barra.setProgress(Math.min(1F, (float) vidas / maximo));
        barra.addPlayer(p);
    }

    public static Red.Panel datosPanel(MinecraftServer server, boolean abrir) {
        DatosEvento datos = DatosEvento.de(server);
        List<Red.Fila> filas = new ArrayList<>();
        Set<UUID> vistos = new HashSet<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            vistos.add(p.getUUID());
            Ficha f = datos.fichas.get(p.getUUID());
            Rol rol = f != null ? f.rol : rolPorDefecto(server, p.getGameProfile());
            filas.add(new Red.Fila(p.getUUID(), p.getGameProfile().getName(), true, rol,
                    f != null && datos.enMarcha ? f.vidas : rol.vidasMaximas(), rol.vidasMaximas()));
        }
        datos.fichas.forEach((id, f) -> {
            if (vistos.add(id)) filas.add(new Red.Fila(id, f.nombre, false, f.rol,
                    datos.enMarcha ? f.vidas : f.rol.vidasMaximas(), f.rol.vidasMaximas()));
        });
        filas.sort((a, b) -> a.conectado() != b.conectado() ? (a.conectado() ? -1 : 1) : a.nombre().compareToIgnoreCase(b.nombre()));
        return new Red.Panel(abrir, datos.enMarcha, enCuentaAtras() ? (cuentaAtras + 19) / 20 : -1, filas);
    }

    public static void mirarPanel(ServerPlayer p, boolean mira) {
        if (mira) {
            mirandoPanel.add(p.getUUID());
            Red.enviar(p, datosPanel(p.server, false));
        } else {
            mirandoPanel.remove(p.getUUID());
        }
    }

    private static void refrescarPaneles(MinecraftServer server) {
        if (mirandoPanel.isEmpty()) return;
        Red.Panel datos = datosPanel(server, false);
        for (UUID id : mirandoPanel) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) Red.enviar(p, datos);
        }
    }

    static void titulo(MinecraftServer server, Component titulo, Component sub) {
        server.getPlayerList().broadcastAll(new ClientboundSetTitlesAnimationPacket(5, 50, 15));
        server.getPlayerList().broadcastAll(new ClientboundSetSubtitleTextPacket(sub));
        server.getPlayerList().broadcastAll(new ClientboundSetTitleTextPacket(titulo));
    }

    static void sonido(MinecraftServer server, SoundEvent sonido, float volumen, float tono) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sonido(p, sonido, volumen, tono);
    }

    private static void sonidoLuego(MinecraftServer server, SoundEvent sonido, int ticks) {
        luego.put(sonido, server.getTickCount() + ticks);
    }

    private static void sonido(ServerPlayer p, SoundEvent sonido, float volumen, float tono) {
        p.connection.send(new ClientboundSoundPacket(Holder.direct(sonido), SoundSource.MASTER,
                p.getX(), p.getY(), p.getZ(), volumen, tono, p.getRandom().nextLong()));
    }
}
