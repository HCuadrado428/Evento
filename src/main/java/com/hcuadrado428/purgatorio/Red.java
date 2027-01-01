package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.client.Cliente;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

public final class Red {
    private static final String VERSION = "8";
    private static final SimpleChannel CANAL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Purgatorio.ID, "principal"), () -> VERSION, VERSION::equals, VERSION::equals);

    /** Vidas propias; {@code barra} es la barra de jefe que el cliente sustituye por los corazones. Sin {@code juega} es una muestra. */
    public record Hud(UUID barra, int vidas, int maximo, boolean juega) {
        void escribir(FriendlyByteBuf b) {
            b.writeUUID(barra).writeVarInt(vidas).writeVarInt(maximo).writeBoolean(juega);
        }

        static Hud leer(FriendlyByteBuf b) {
            return new Hud(b.readUUID(), b.readVarInt(), b.readVarInt(), b.readBoolean());
        }
    }

    /**
     * Alguien ha perdido una vida. {@code asesino} es el jugador que le ha matado, o {@link #NADIE}; {@code quien}, el nombre de lo que
     * le ha matado, vacío si no ha sido nadie, y {@code ticks}, lo que tarda en reaparecer.
     */
    public record Caida(UUID victima, String nombre, UUID asesino, Component quien, ItemStack con, int quedan, int maximo, int ticks) {
        void escribir(FriendlyByteBuf b) {
            b.writeUUID(victima).writeUtf(nombre).writeUUID(asesino).writeComponent(quien).writeItem(con);
            b.writeVarInt(quedan).writeVarInt(maximo).writeVarInt(ticks);
        }

        static Caida leer(FriendlyByteBuf b) {
            return new Caida(b.readUUID(), b.readUtf(), b.readUUID(), b.readComponent(), b.readItem(), b.readVarInt(), b.readVarInt(), b.readVarInt());
        }
    }

    public static final UUID NADIE = new UUID(0, 0);

    public record Fila(UUID id, String nombre, boolean conectado, Rol rol, int vidas, int maximo) {
        void escribir(FriendlyByteBuf b) {
            b.writeUUID(id).writeUtf(nombre).writeBoolean(conectado);
            b.writeEnum(rol).writeVarInt(vidas).writeVarInt(maximo);
        }

        static Fila leer(FriendlyByteBuf b) {
            return new Fila(b.readUUID(), b.readUtf(), b.readBoolean(), b.readEnum(Rol.class), b.readVarInt(), b.readVarInt());
        }
    }

    /** {@code cuentaAtras}: segundos que faltan, o -1 si no hay cuenta atrás. */
    public record Panel(boolean abrir, boolean enMarcha, int cuentaAtras, List<Fila> filas) {
        void escribir(FriendlyByteBuf b) {
            b.writeBoolean(abrir).writeBoolean(enMarcha);
            b.writeInt(cuentaAtras);
            b.writeCollection(filas, (x, f) -> f.escribir(x));
        }

        static Panel leer(FriendlyByteBuf b) {
            return new Panel(b.readBoolean(), b.readBoolean(), b.readInt(), b.readList(Fila::leer));
        }
    }

    /** Apagar o devolver los minimapas del cliente. */
    public record Minimapa(boolean apagar) {
        void escribir(FriendlyByteBuf b) {
            b.writeBoolean(apagar);
        }

        static Minimapa leer(FriendlyByteBuf b) {
            return new Minimapa(b.readBoolean());
        }
    }

    /** Partida en pausa: el cliente deja de andar y de saltar. */
    public record Quieto(boolean si) {
        void escribir(FriendlyByteBuf b) {
            b.writeBoolean(si);
        }

        static Quieto leer(FriendlyByteBuf b) {
            return new Quieto(b.readBoolean());
        }
    }

    /** La salida de las backrooms que le brilla, o null si ninguna. */
    public record Faro(BlockPos pos) {
        void escribir(FriendlyByteBuf b) {
            b.writeNullable(pos, FriendlyByteBuf::writeBlockPos);
        }

        static Faro leer(FriendlyByteBuf b) {
            return new Faro(b.readNullable(FriendlyByteBuf::readBlockPos));
        }
    }

    /** Rayo de luz que sale de ese bloque. */
    public record Haz(BlockPos pos, int color) {}

    public record Haces(List<Haz> lista) {
        void escribir(FriendlyByteBuf b) {
            b.writeCollection(lista, (x, h) -> x.writeBlockPos(h.pos).writeInt(h.color));
        }

        static Haces leer(FriendlyByteBuf b) {
            return new Haces(b.readList(x -> new Haz(x.readBlockPos(), x.readInt())));
        }
    }

    public enum Tipo { MIRAR, CERRAR, INICIAR, DETENER, ROL, VIDAS }

    public record Accion(Tipo tipo, UUID id, int valor) {
        public Accion(Tipo tipo) {
            this(tipo, NADIE, 0);
        }

        void escribir(FriendlyByteBuf b) {
            b.writeEnum(tipo).writeUUID(id).writeVarInt(valor);
        }

        static Accion leer(FriendlyByteBuf b) {
            return new Accion(b.readEnum(Tipo.class), b.readUUID(), b.readVarInt());
        }
    }

    private Red() {}

    static void registrar() {
        Optional<NetworkDirection> alCliente = Optional.of(NetworkDirection.PLAY_TO_CLIENT);
        CANAL.registerMessage(0, Hud.class, Hud::escribir, Hud::leer, (m, c) -> enCliente(c, () -> () -> Cliente.recibir(m)), alCliente);
        CANAL.registerMessage(1, Panel.class, Panel::escribir, Panel::leer, (m, c) -> enCliente(c, () -> () -> Cliente.recibir(m)), alCliente);
        CANAL.registerMessage(3, Minimapa.class, Minimapa::escribir, Minimapa::leer, (m, c) -> enCliente(c, () -> () -> Cliente.recibir(m)), alCliente);
        CANAL.registerMessage(4, Haces.class, Haces::escribir, Haces::leer, (m, c) -> enCliente(c, () -> () -> Cliente.recibir(m)), alCliente);
        CANAL.registerMessage(5, Quieto.class, Quieto::escribir, Quieto::leer, (m, c) -> enCliente(c, () -> () -> Cliente.recibir(m)), alCliente);
        CANAL.registerMessage(6, Caida.class, Caida::escribir, Caida::leer, (m, c) -> enCliente(c, () -> () -> Cliente.recibir(m)), alCliente);
        CANAL.registerMessage(7, Faro.class, Faro::escribir, Faro::leer, (m, c) -> enCliente(c, () -> () -> Cliente.recibir(m)), alCliente);
        CANAL.registerMessage(2, Accion.class, Accion::escribir, Accion::leer, (m, c) -> {
            ServerPlayer emisor = c.get().getSender();
            c.get().enqueueWork(() -> atender(emisor, m));
            c.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    private static void enCliente(Supplier<NetworkEvent.Context> c, Supplier<Runnable> tarea) {
        c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, tarea));
        c.get().setPacketHandled(true);
    }

    public static void enviar(ServerPlayer p, Object mensaje) {
        CANAL.send(PacketDistributor.PLAYER.with(() -> p), mensaje);
    }

    public static void alServidor(Accion a) {
        CANAL.sendToServer(a);
    }

    /** El permiso se comprueba aquí, en cada acción: no basta con que el panel no se abra. */
    static void atender(ServerPlayer p, Accion a) {
        if (p == null || !p.hasPermissions(2)) return;
        MinecraftServer server = p.server;
        switch (a.tipo()) {
            case MIRAR -> Evento.mirarPanel(p, true);
            case CERRAR -> Evento.mirarPanel(p, false);
            case INICIAR -> Evento.iniciar(server);
            case DETENER -> Evento.detener(server);
            case ROL -> {
                GameProfile perfil = perfil(server, a.id());
                if (perfil != null && a.valor() >= 0 && a.valor() < Rol.values().length) {
                    Evento.ponerRol(server, perfil, Rol.values()[a.valor()]);
                }
            }
            case VIDAS -> {
                GameProfile perfil = perfil(server, a.id());
                // Desde el panel no se elimina a nadie por un clic de más: el mínimo es 1.
                if (perfil != null && DatosEvento.de(server).enMarcha) Evento.ponerVidas(server, perfil, Math.max(1, a.valor()));
            }
        }
    }

    /** Solo jugadores conectados o que ya tengan ficha. */
    private static GameProfile perfil(MinecraftServer server, UUID id) {
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p != null) return p.getGameProfile();
        DatosEvento.Ficha f = DatosEvento.de(server).fichas.get(id);
        return f == null ? null : new GameProfile(id, f.nombre);
    }
}
