package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.mapa.Mapa;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.event.RegisterCommandsEvent;

import java.util.Collection;
import java.util.List;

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
            Cofres.editarBotin(c.getSource().getPlayerOrException(), false);
            return 1;
        }).then(literal("armas").executes(c -> {
            Cofres.editarBotin(c.getSource().getPlayerOrException(), true);
            return 1;
        }));

        var oleada = literal("oleada");
        oleada.then(oleada("mezcla", null));
        for (Mobs.Tipo t : Mobs.Tipo.values()) oleada.then(oleada(t.id, t));

        // Los que aparecen solos, en la superficie y en las cuevas.
        var naturales = literal("naturales").executes(c -> fauna(c, Fauna.Modo.TODOS));
        for (Fauna.Modo m : Fauna.Modo.values()) naturales.then(literal(m.id()).executes(c -> fauna(c, m)));

        var caliente = literal("caliente").then(caliente("azar", null)).then(literal("terminar").executes(c ->
                responder(c, Minieventos.enfriar(c.getSource().getServer(), true), "caliente.terminar")));
        for (String l : Mapa.lugares()) caliente.then(caliente(l, l));

        botin.then(literal("restaurar").executes(c -> {
            Cofres.restaurarBotin(c.getSource().getServer());
            return decir(c, "purgatorio.comando.botin.restaurar");
        }));

        var arena = literal("arena").executes(c -> visitar(c, Mapa.Zona.CENTRO, ""));
        for (Mapa.Zona z : Mapa.Zona.values()) {
            arena.then(literal(z.id()).executes(c -> visitar(c, z, "")).then(literal("cueva").executes(c -> visitar(c, z, "cueva"))).then(literal("entrada").executes(c -> visitar(c, z, "entrada"))));
        }
        // Las cuevas tienen biomas propios, y los hitos nombre: se puede ir a cualquiera.
        var cueva = literal("cueva");
        for (String g : Mapa.grutas()) cueva.then(literal(g).executes(c -> visitar(c, p -> Arena.visitar(p, Mapa.gruta(g), Mapa.gruta(g).offset(20, 0, 0), true))));
        var hito = literal("hito");
        for (String h : Mapa.hitos()) hito.then(literal(h).executes(c -> visitar(c, p -> Arena.visitar(p, Mapa.junto(h), Mapa.hito(h), false))));
        arena.then(cueva).then(hito);
        arena.then(literal("backrooms").executes(c -> visitar(c, p -> visitarBackrooms(p, Backrooms.sitio(Arena.nivel(p.server))))));
        arena.then(literal("puerta_verde").executes(c -> visitar(c, p -> visitarBackrooms(p, Backrooms.puertaCercana(p)))));
        for (String piso : List.of("bajar", "subir")) arena.then(literal("escalera").then(literal(piso).executes(c -> visitar(c, p -> {
            var punta = Backrooms.escaleraCercana(p, piso.equals("subir"));
            Arena.visitar(p, punta.pos(), punta.pos().relative(punta.mira(), 20), true);
        }))));
        arena.then(literal("volver").executes(c -> responder(c, Arena.volver(c.getSource().getPlayerOrException()), "arena.volver")));

        e.getDispatcher().register(literal("purgatorio").requires(s -> s.hasPermission(2))
                .then(arena)
                .then(literal("cofres")
                        .then(herramienta)
                        .then(botin)
                        .then(literal("repartir").then(argument("cantidad", IntegerArgumentType.integer(1, 1000)).executes(c -> {
                            int n = IntegerArgumentType.getInteger(c, "cantidad");
                            Cofres.repartir(c.getSource().getServer(), n);
                            return decir(c, "purgatorio.comando.repartir", n);
                        })))
                        .then(literal("barajar").executes(c -> decir(c, "purgatorio.comando.barajar", Cofres.barajar(c.getSource().getServer()))))
                        .then(literal("reponer").executes(c -> decir(c, "purgatorio.comando.reponer", Cofres.reponerTodos(c.getSource().getServer()))))
                        .then(literal("quitar").executes(c -> decir(c, "purgatorio.comando.quitar", Cofres.quitarTodos(c.getSource().getServer())))))
                .then(literal("preparar").executes(c -> {
                    MinecraftServer server = c.getSource().getServer();
                    int n = Arena.preparar(server);
                    return n < 0 ? decir(c, "purgatorio.comando.preparar.ya", Preparacion.porcentaje(server)) : decir(c, "purgatorio.comando.preparar", n);
                }))
                .then(literal("mobs")
                        .then(oleada)
                        .then(literal("mantener").then(argument("cantidad", IntegerArgumentType.integer(0, 200)).executes(c -> {
                            int n = IntegerArgumentType.getInteger(c, "cantidad");
                            if (n > 0 && Mobs.pacifico(c.getSource().getServer())) return responder(c, false, "mobs.pacifico");
                            Mobs.mantener(c.getSource().getServer(), n);
                            return decir(c, "purgatorio.comando.mobs.mantener", n);
                        })))
                        .then(naturales)
                        .then(literal("limpiar").executes(c -> decir(c, "purgatorio.comando.mobs.limpiar", Mobs.limpiar(c.getSource().getServer())))))
                .then(literal("cuevas")
                        .then(literal("cerrar").executes(c -> cerrarCuevas(c, 5)).then(argument("minutos", IntegerArgumentType.integer(0, 60)).executes(c -> cerrarCuevas(c, IntegerArgumentType.getInteger(c, "minutos")))))
                        .then(literal("abrir").executes(c -> responder(c, Minieventos.abrirCuevas(c.getSource().getServer()), "cuevas.abrir"))))
                .then(caliente)
                .then(literal("suministro").executes(c -> {
                    Cofres.suministro(c.getSource().getServer());
                    return decir(c, "purgatorio.comando.suministro");
                }))
                .then(literal("jefe").executes(c -> jefe(c, 0))
                        .then(literal("vida").then(argument("cantidad", IntegerArgumentType.integer(20, 1024)).executes(c -> jefe(c, IntegerArgumentType.getInteger(c, "cantidad")))))
                        .then(literal("quitar").executes(c -> responder(c, Jefe.quitar(c.getSource().getServer()), "jefe.quitar"))))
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
                                    c.getSource().getServer().getPlayerList().broadcastSystemMessage(Component.translatable("purgatorio.zona.cierra", tam, Minieventos.tiempo(seg))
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
                .then(literal("pausa").executes(c -> responder(c, Pausa.poner(c.getSource().getServer()), "pausa")))
                .then(literal("seguir").executes(c -> responder(c, Pausa.seguir(c.getSource().getServer()), "seguir")))
                .then(literal("muertes").executes(c -> muertes(c, null, 1))
                        .then(argument("pagina", IntegerArgumentType.integer(1, 10000)).executes(c -> muertes(c, null, IntegerArgumentType.getInteger(c, "pagina"))))
                        .then(literal("de").then(argument("nombre", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(DatosEvento.de(c.getSource().getServer()).fichas.values().stream().map(f -> f.nombre), b))
                                .executes(c -> muertes(c, StringArgumentType.getString(c, "nombre"), 1))
                                .then(argument("pagina", IntegerArgumentType.integer(1, 10000)).executes(c -> muertes(c, StringArgumentType.getString(c, "nombre"), IntegerArgumentType.getInteger(c, "pagina")))))))
                .then(literal("bajas").executes(Comandos::bajas))
                .then(literal("mods").executes(c -> {
                            c.getSource().sendSuccess(() -> Component.translatable("purgatorio.mods.lista", String.join(", ", Acceso.permitidos())), false);
                            return 1;
                        })
                        .then(literal("de").then(argument("jugador", EntityArgument.player()).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "jugador");
                            List<String> mods = Acceso.mods(p);
                            if (mods == null) return responder(c, false, "mods.de");
                            List<String> sobran = Acceso.sobran(mods), suyos = mods.stream().filter(m -> !ModList.get().isLoaded(m)).sorted().toList();
                            c.getSource().sendSuccess(() -> Component.translatable("purgatorio.mods.de", p.getGameProfile().getName(), mods.size(), String.join(", ", suyos), sobran.isEmpty() ? "-" : String.join(", ", sobran)), false);
                            return 1;
                        })))
                        .then(literal("permitir").then(argument("mods", StringArgumentType.greedyString()).executes(c ->
                                decir(c, "purgatorio.mods.permitidos", Acceso.permitir(List.of(StringArgumentType.getString(c, "mods").trim().split("[ ,]+")))))))
                        .then(literal("prohibir").then(argument("mod", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(Acceso.permitidos(), b))
                                .executes(c -> responder(c, Acceso.prohibir(StringArgumentType.getString(c, "mod")), "mods.prohibir"))))
                        // Con el modpack bueno puesto, el admin apunta de una vez todo lo que trae.
                        .then(literal("copiar").executes(c -> {
                            List<String> mods = Acceso.mods(c.getSource().getPlayerOrException());
                            if (mods == null) return responder(c, false, "mods.de");
                            return decir(c, "purgatorio.mods.permitidos", Acceso.permitir(mods));
                        })))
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

    private static int visitar(CommandContext<CommandSourceStack> c, Mapa.Zona zona, String donde) throws CommandSyntaxException {
        return visitar(c, p -> Arena.visitar(p, zona, donde));
    }

    private static int visitar(CommandContext<CommandSourceStack> c, java.util.function.Consumer<ServerPlayer> ir) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (Arena.participa(p)) return responder(c, false, "arena");
        ir.accept(p);
        c.getSource().sendSuccess(() -> Component.translatable("purgatorio.comando.arena"), false);
        if (DatosEvento.de(p.server).cofres.isEmpty()) {
            c.getSource().sendSuccess(() -> Component.translatable("purgatorio.comando.arena.preparar").withStyle(ChatFormatting.YELLOW), false);
        }
        return 1;
    }

    /** Sin sitio, porque la zona ya no llega, no se mueve a nadie. */
    private static void visitarBackrooms(ServerPlayer p, net.minecraft.core.BlockPos b) {
        if (b != null) Arena.visitar(p, b, b.offset(20, 0, 0), true);
    }

    private static int responder(CommandContext<CommandSourceStack> c, boolean bien, String clave) {
        Component texto = Component.translatable("purgatorio.comando." + clave + (bien ? "" : ".error"));
        if (bien) c.getSource().sendSuccess(() -> texto, true);
        else c.getSource().sendFailure(texto);
        return bien ? 1 : 0;
    }

    private static int jefe(CommandContext<CommandSourceStack> c, int vida) {
        String mal = Jefe.llamar(c.getSource().getServer(), vida);
        return responder(c, mal == null, mal == null ? "jefe" : mal);
    }

    private static int cerrarCuevas(CommandContext<CommandSourceStack> c, int minutos) {
        Minieventos.cerrarCuevas(c.getSource().getServer(), minutos);
        return minutos == 0 ? decir(c, "purgatorio.comando.cuevas.ya") : decir(c, "purgatorio.comando.cuevas.cerrar", minutos);
    }

    private static int fauna(CommandContext<CommandSourceStack> c, Fauna.Modo m) {
        MinecraftServer server = c.getSource().getServer();
        if (m == Fauna.Modo.HOSTILES && Mobs.pacifico(server)) return responder(c, false, "mobs.pacifico");
        Fauna.poner(server, m);
        return decir(c, "purgatorio.comando.mobs.naturales." + m.id());
    }

    private static LiteralArgumentBuilder<CommandSourceStack> caliente(String nombre, String lugar) {
        return literal(nombre).executes(c -> calentar(c, lugar, 10)).then(argument("minutos", IntegerArgumentType.integer(1, 120))
                .executes(c -> calentar(c, lugar, IntegerArgumentType.getInteger(c, "minutos"))));
    }

    private static int calentar(CommandContext<CommandSourceStack> c, String lugar, int minutos) {
        String elegido = Minieventos.calentar(c.getSource().getServer(), lugar, minutos);
        return elegido == null ? responder(c, false, "caliente") : decir(c, "purgatorio.comando.caliente", Minieventos.nombre(elegido), minutos);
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
            c.getSource().sendSuccess(() -> Component.translatable(quedan == 1 ? "purgatorio.comando.vidas.una" : "purgatorio.comando.vidas", p.getName(), quedan), true);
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

    private static int muertes(CommandContext<CommandSourceStack> c, String nombre, int pagina) {
        List<Registro.Muerte> l = Registro.buscar(c.getSource().getServer(), nombre);
        if (l.isEmpty()) return responder(c, false, "muertes");
        int paginas = (l.size() + Registro.POR_PAGINA - 1) / Registro.POR_PAGINA, p = Math.min(pagina, paginas);
        c.getSource().sendSuccess(() -> Component.translatable("purgatorio.registro.titulo", l.size(), p, paginas).withStyle(ChatFormatting.GOLD), false);
        for (Registro.Muerte m : l.subList((p - 1) * Registro.POR_PAGINA, Math.min(l.size(), p * Registro.POR_PAGINA))) c.getSource().sendSuccess(() -> Registro.fila(m), false);
        return l.size();
    }

    private static int bajas(CommandContext<CommandSourceStack> c) {
        List<Registro.Marca> l = Registro.clasificacion(c.getSource().getServer());
        if (l.isEmpty()) return responder(c, false, "muertes");
        for (int i = 0; i < Math.min(15, l.size()); i++) {
            int puesto = i + 1;
            Registro.Marca m = l.get(i);
            c.getSource().sendSuccess(() -> Component.translatable("purgatorio.registro.marca", puesto, m.nombre(), m.bajas(), m.muertes()), false);
        }
        return l.size();
    }

    private static int estado(CommandContext<CommandSourceStack> c) {
        Red.Panel datos = Evento.datosPanel(c.getSource().getServer(), false);
        c.getSource().sendSuccess(() -> Component.translatable(datos.enMarcha() ? "purgatorio.estado.en_marcha"
                : datos.cuentaAtras() >= 0 ? "purgatorio.estado.cuenta" : "purgatorio.estado.parado", datos.cuentaAtras()), false);
        DatosEvento d = DatosEvento.de(c.getSource().getServer());
        if (d.enMarcha) {
            if (d.pausa >= 0) c.getSource().sendSuccess(() -> Component.translatable("purgatorio.pausa").withStyle(ChatFormatting.AQUA), false);
            if (d.gracia > 0) c.getSource().sendSuccess(() -> Component.translatable("purgatorio.gracia.barra", Minieventos.reloj(d.gracia / 20)), false);
            c.getSource().sendSuccess(() -> d.zonaTam == d.zonaObjetivo ? Component.translatable("purgatorio.estado.zona", (int) d.zonaTam)
                    : Component.translatable("purgatorio.estado.zona.cierra", (int) d.zonaTam, (int) d.zonaObjetivo, Minieventos.tiempo(d.zonaMs / 1000)), false);
        }
        for (Red.Fila f : datos.filas()) {
            c.getSource().sendSuccess(() -> f.rol().afectado()
                    ? Component.translatable("purgatorio.estado.fila", f.nombre(), f.rol().nombre(), f.vidas(), f.maximo())
                    : Component.translatable("purgatorio.estado.fila_libre", f.nombre(), f.rol().nombre()), false);
        }
        return 1;
    }
}
