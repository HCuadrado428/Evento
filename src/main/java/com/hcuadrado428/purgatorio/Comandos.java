package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.mapa.Mapa;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;

import java.util.Collection;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public final class Comandos {
    private Comandos() {}

    static void registrar(RegisterCommandsEvent e) {
        LiteralArgumentBuilder<CommandSourceStack> rol = literal("rol");
        var quien = argument("jugador", GameProfileArgument.gameProfile())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(c.getSource().getOnlinePlayerNames(), b));
        for (Rol r : Rol.values()) quien.then(literal(r.id).executes(c -> rol(c, r)));

        var herramienta = literal("herramienta").executes(c -> {
            c.getSource().getPlayerOrException().getInventory().add(Cofres.herramienta());
            return 1;
        });
        var botin = literal("botin").executes(c -> {
            Cofres.editarBotin(c.getSource().getPlayerOrException());
            return 1;
        });

        var oleada = literal("oleada");
        oleada.then(oleada("mezcla", null));
        for (Mobs.Tipo t : Mobs.Tipo.values()) oleada.then(oleada(t.id, t));

        botin.then(literal("restaurar").executes(c -> {
            Cofres.restaurarBotin(c.getSource().getServer());
            return decir(c, "purgatorio.comando.botin.restaurar");
        }));

        var arena = literal("arena").executes(c -> visitar(c, Mapa.Zona.CENTRO, ""));
        for (Mapa.Zona z : Mapa.Zona.values()) {
            arena.then(literal(z.id()).executes(c -> visitar(c, z, "")).then(literal("cueva").executes(c -> visitar(c, z, "cueva"))).then(literal("entrada").executes(c -> visitar(c, z, "entrada"))));
        }

        var desafios = literal("desafios").executes(c -> {
            for (Mapa.Zona z : Mapa.Zona.values()) {
                if (z == Mapa.Zona.CENTRO) continue;
                boolean si = Desafios.activo(c.getSource().getServer(), z);
                c.getSource().sendSuccess(() -> Component.literal(z.id() + ": ").withStyle(si ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY).append(Desafios.regla(z).withStyle(si ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY)), false);
            }
            return 1;
        });
        desafios.then(desafio("todos", null));
        for (Mapa.Zona z : Mapa.Zona.values()) if (z != Mapa.Zona.CENTRO) desafios.then(desafio(z.id(), z));
        arena.then(literal("volver").executes(c -> responder(c, Arena.volver(c.getSource().getPlayerOrException()), "arena.volver")));

        e.getDispatcher().register(literal("purgatorio").requires(s -> s.hasPermission(2))
                .then(arena)
                .then(desafios)
                .then(literal("cofres")
                        .then(herramienta)
                        .then(botin)
                        .then(literal("repartir").then(argument("cantidad", IntegerArgumentType.integer(1, 1000)).executes(c -> {
                            int n = IntegerArgumentType.getInteger(c, "cantidad");
                            Cofres.repartir(c.getSource().getServer(), n);
                            return decir(c, "purgatorio.comando.repartir", n);
                        })))
                        .then(literal("reponer").executes(c -> decir(c, "purgatorio.comando.reponer", Cofres.reponerTodos(c.getSource().getServer()))))
                        .then(literal("quitar").executes(c -> decir(c, "purgatorio.comando.quitar", Cofres.quitarTodos(c.getSource().getServer())))))
                .then(literal("preparar").executes(c -> decir(c, "purgatorio.comando.preparar", Arena.preparar(c.getSource().getServer()))))
                .then(literal("mobs")
                        .then(oleada)
                        .then(literal("mantener").then(argument("cantidad", IntegerArgumentType.integer(0, 200)).executes(c -> {
                            int n = IntegerArgumentType.getInteger(c, "cantidad");
                            if (n > 0 && Mobs.pacifico(c.getSource().getServer())) return responder(c, false, "mobs.pacifico");
                            Mobs.mantener(n);
                            return decir(c, "purgatorio.comando.mobs.mantener", n);
                        })))
                        .then(literal("limpiar").executes(c -> decir(c, "purgatorio.comando.mobs.limpiar", Mobs.limpiar(c.getSource().getServer())))))
                .then(literal("suministro").executes(c -> {
                    BlockPos pos = Cofres.suministro(c.getSource().getServer());
                    return decir(c, "purgatorio.puerta.donde", pos.getX(), pos.getY(), pos.getZ());
                }))
                .then(literal("zona")
                        .then(literal("centro").then(argument("tamano", IntegerArgumentType.integer(10, 20000)).executes(c -> {
                            Vec3 v = c.getSource().getPosition();
                            int tam = IntegerArgumentType.getInteger(c, "tamano");
                            Arena.ponerZona(c.getSource().getServer(), Math.floor(v.x) + 0.5, Math.floor(v.z) + 0.5, tam);
                            return decir(c, "purgatorio.comando.zona", (int) Math.floor(v.x), (int) Math.floor(v.z), tam);
                        })))
                        .then(literal("cerrar").then(argument("tamano", IntegerArgumentType.integer(1, 20000))
                                .then(argument("segundos", IntegerArgumentType.integer(0, 604800)).executes(c -> {
                                    int tam = IntegerArgumentType.getInteger(c, "tamano");
                                    int seg = IntegerArgumentType.getInteger(c, "segundos");
                                    Arena.cerrarZona(c.getSource().getServer(), tam, seg);
                                    c.getSource().getServer().getPlayerList().broadcastSystemMessage(Component.translatable("purgatorio.zona.cierra", tam, seg)
                                            .withStyle(ChatFormatting.YELLOW), false);
                                    return 1;
                                })))))
                .then(literal("revelar").then(argument("segundos", IntegerArgumentType.integer(1, 600)).executes(c ->
                        decir(c, "purgatorio.comando.revelar", Arena.revelar(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "segundos"))))))
                .then(literal("puerta")
                        .then(literal("abrir").executes(c -> {
                            Arena.abrirPuertaCentral(c.getSource().getServer());
                            return 1;
                        }).then(literal("aqui").executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            if (p.level().dimension() != Arena.DIMENSION) return responder(c, false, "puerta");
                            Arena.abrirPuerta(p);
                            return 1;
                        })))
                        .then(literal("cerrar").executes(c -> responder(c, Arena.cerrarPuerta(c.getSource().getServer()), "puerta.cerrar"))))
                .then(literal("panel").executes(c -> {
                    Red.enviar(c.getSource().getPlayerOrException(), Evento.datosPanel(c.getSource().getServer(), true));
                    return 1;
                }))
                .then(literal("iniciar").executes(c -> responder(c, Evento.iniciar(c.getSource().getServer()), "iniciar")))
                .then(literal("detener").executes(c -> responder(c, Evento.detener(c.getSource().getServer()), "detener")))
                .then(literal("gracia").then(argument("minutos", IntegerArgumentType.integer(0, 600)).executes(c ->
                        responder(c, Evento.ponerGracia(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "minutos")), "gracia"))))
                .then(literal("estado").executes(Comandos::estado))
                .then(rol.then(quien))
                .then(literal("vidas").then(argument("jugador", GameProfileArgument.gameProfile())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(c.getSource().getOnlinePlayerNames(), b))
                        .then(argument("cantidad", IntegerArgumentType.integer(0, 10))
                                .executes(c -> vidas(c, IntegerArgumentType.getInteger(c, "cantidad"))))))
                .then(literal("revivir").then(argument("jugador", GameProfileArgument.gameProfile())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(eliminados(c.getSource().getServer()), b))
                        .executes(Comandos::revivir))));
    }

    private static java.util.stream.Stream<String> eliminados(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        return datos.fichas.entrySet().stream().filter(x -> datos.eliminado(x.getKey())).map(x -> x.getValue().nombre);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> desafio(String nombre, Mapa.Zona z) {
        return literal(nombre).then(literal("si").executes(c -> desafio(c, nombre, z, true))).then(literal("no").executes(c -> desafio(c, nombre, z, false)));
    }

    private static int desafio(CommandContext<CommandSourceStack> c, String nombre, Mapa.Zona z, boolean si) {
        Desafios.poner(c.getSource().getServer(), z, si);
        return decir(c, si ? "purgatorio.comando.desafio.si" : "purgatorio.comando.desafio.no", nombre);
    }

    private static int visitar(CommandContext<CommandSourceStack> c, Mapa.Zona zona, String donde) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (Arena.participa(p)) return responder(c, false, "arena");
        Arena.visitar(p, zona, donde);
        c.getSource().sendSuccess(() -> Component.translatable("purgatorio.comando.arena"), false);
        if (DatosEvento.de(p.server).cofres.isEmpty()) {
            c.getSource().sendSuccess(() -> Component.translatable("purgatorio.comando.arena.preparar").withStyle(ChatFormatting.YELLOW), false);
        }
        return 1;
    }

    private static int responder(CommandContext<CommandSourceStack> c, boolean bien, String clave) {
        Component texto = Component.translatable("purgatorio.comando." + clave + (bien ? "" : ".error"));
        if (bien) c.getSource().sendSuccess(() -> texto, true);
        else c.getSource().sendFailure(texto);
        return bien ? 1 : 0;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> oleada(String nombre, Mobs.Tipo tipo) {
        return literal(nombre).then(argument("cantidad", IntegerArgumentType.integer(1, 200)).executes(c -> {
            MinecraftServer server = c.getSource().getServer();
            if (Mobs.pacifico(server)) return responder(c, false, "mobs.pacifico");
            int n = Mobs.oleada(server, tipo, IntegerArgumentType.getInteger(c, "cantidad"));
            return n == 0 ? responder(c, false, "mobs") : decir(c, "purgatorio.comando.mobs", n);
        }));
    }

    private static int decir(CommandContext<CommandSourceStack> c, String clave, Object... datos) {
        c.getSource().sendSuccess(() -> Component.translatable(clave, datos), true);
        return 1;
    }

    private static int rol(CommandContext<CommandSourceStack> c, Rol rol) throws CommandSyntaxException {
        Collection<GameProfile> perfiles = GameProfileArgument.getGameProfiles(c, "jugador");
        for (GameProfile p : perfiles) {
            Evento.ponerRol(c.getSource().getServer(), p, rol);
            c.getSource().sendSuccess(() -> Component.translatable("purgatorio.comando.rol", p.getName(), rol.nombre()), true);
        }
        return perfiles.size();
    }

    private static int vidas(CommandContext<CommandSourceStack> c, int cantidad) throws CommandSyntaxException {
        MinecraftServer server = c.getSource().getServer();
        if (!DatosEvento.de(server).enMarcha) return responder(c, false, "vidas");
        int cambiados = 0;
        for (GameProfile p : GameProfileArgument.getGameProfiles(c, "jugador")) {
            if (!Evento.ficha(server, p).rol.afectado()) {
                c.getSource().sendFailure(Component.translatable("purgatorio.comando.no_afectado", p.getName()));
                continue;
            }
            int quedan = Evento.ponerVidas(server, p, cantidad);
            c.getSource().sendSuccess(() -> Component.translatable("purgatorio.comando.vidas", p.getName(), quedan), true);
            cambiados++;
        }
        return cambiados;
    }

    private static int revivir(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        MinecraftServer server = c.getSource().getServer();
        int revividos = 0;
        for (GameProfile p : GameProfileArgument.getGameProfiles(c, "jugador")) {
            if (!DatosEvento.de(server).eliminado(p.getId())) {
                c.getSource().sendFailure(Component.translatable("purgatorio.comando.revivir.error", p.getName()));
                continue;
            }
            Evento.ponerVidas(server, p, 1);
            c.getSource().sendSuccess(() -> Component.translatable("purgatorio.comando.revivir", p.getName()), true);
            revividos++;
        }
        return revividos;
    }

    private static int estado(CommandContext<CommandSourceStack> c) {
        Red.Panel datos = Evento.datosPanel(c.getSource().getServer(), false);
        c.getSource().sendSuccess(() -> Component.translatable(datos.enMarcha() ? "purgatorio.estado.en_marcha"
                : datos.cuentaAtras() >= 0 ? "purgatorio.estado.cuenta" : "purgatorio.estado.parado", datos.cuentaAtras()), false);
        for (Red.Fila f : datos.filas()) {
            c.getSource().sendSuccess(() -> f.rol().afectado()
                    ? Component.translatable("purgatorio.estado.fila", f.nombre(), f.rol().nombre(), f.vidas(), f.maximo())
                    : Component.translatable("purgatorio.estado.fila_libre", f.nombre(), f.rol().nombre()), false);
        }
        return 1;
    }
}
