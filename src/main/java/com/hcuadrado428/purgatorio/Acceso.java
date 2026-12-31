package com.hcuadrado428.purgatorio;

import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.network.ConnectionData;
import net.minecraftforge.network.NetworkHooks;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;

/**
 * Qué mods puede traer cada jugador. Forge los declara al conectarse: valen los que tenga el propio servidor y los de la lista de
 * la configuración, y con cualquier otro no se entra. Quien sepa esconder un mod se lo salta: es un filtro, no una garantía.
 */
public final class Acceso {
    public enum Modo { EXPULSAR, AVISAR, NADA }

    private static final org.slf4j.Logger LOG = LogUtils.getLogger();

    private Acceso() {}

    /** Los que declara su cliente, o null si no se sabe: es quien abre el mundo en su propio ordenador. */
    static List<String> mods(ServerPlayer p) {
        ConnectionData d = NetworkHooks.getConnectionData(p.connection.connection);
        return d == null ? null : d.getModList();
    }

    static List<String> permitidos() {
        return new ArrayList<>(Config.MODS_PERMITIDOS.get());
    }

    static List<String> sobran(Collection<String> mods) {
        List<String> lista = permitidos();
        return new ArrayList<>(new TreeSet<>(mods.stream().filter(m -> !ModList.get().isLoaded(m) && !lista.contains(m)).toList()));
    }

    /** Añade a la lista y dice cuántos no estaban. */
    static int permitir(Collection<String> mods) {
        List<String> nuevos = sobran(mods), lista = permitidos();
        lista.addAll(nuevos);
        guardar(lista);
        return nuevos.size();
    }

    static boolean prohibir(String mod) {
        List<String> lista = permitidos();
        if (!lista.remove(mod)) return false;
        guardar(lista);
        return true;
    }

    private static void guardar(List<String> lista) {
        Config.MODS_PERMITIDOS.set(lista);
        Config.SPEC.save();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void alEntrar(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || Config.CONTROL_MODS.get() == Modo.NADA) return;
        List<String> mods = mods(p);
        if (mods != null) revisar(p, mods);
    }

    static boolean revisar(ServerPlayer p, List<String> mods) {
        List<String> sobran = sobran(mods);
        if (sobran.isEmpty()) return true;
        String lista = String.join(", ", sobran), nombre = p.getGameProfile().getName();
        // A un admin no se le cierra la puerta: podría quedarse fuera de su propio servidor.
        boolean fuera = Config.CONTROL_MODS.get() == Modo.EXPULSAR && !p.hasPermissions(2);
        LOG.warn("Purgatorio: {} {} con mods que no están en la lista: {}", nombre, fuera ? "no ha podido entrar" : "ha entrado", lista);
        Component boton = Component.translatable("purgatorio.mods.permitir").withStyle(s -> s.withColor(ChatFormatting.GREEN)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/purgatorio mods permitir " + String.join(" ", sobran)))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("purgatorio.mods.permitir.ayuda"))));
        for (ServerPlayer q : p.server.getPlayerList().getPlayers()) {
            if (q.hasPermissions(2)) q.sendSystemMessage(Component.translatable(fuera ? "purgatorio.mods.fuera" : "purgatorio.mods.dentro", nombre, lista).withStyle(ChatFormatting.YELLOW).append(" ").append(boton));
        }
        if (fuera) p.connection.disconnect(Component.translatable("purgatorio.mods.expulsado", lista));
        return !fuera;
    }
}
