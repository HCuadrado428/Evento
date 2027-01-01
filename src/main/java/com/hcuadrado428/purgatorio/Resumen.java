package com.hcuadrado428.purgatorio;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Lo que está pasando, para quien entra a mitad: en un evento de varios días casi nadie está delante cuando se avisa. */
final class Resumen {
    private Resumen() {}

    static void decir(ServerPlayer p) {
        DatosEvento datos = DatosEvento.de(p.server);
        if (!datos.enMarcha) return;
        DatosEvento.Ficha f = datos.fichas.get(p.getUUID());
        long quedan = datos.fichas.keySet().stream().filter(datos::jugando).count();
        if (datos.jugando(p.getUUID())) linea(p, ChatFormatting.GRAY, "purgatorio.resumen", f.vidas, f.rol.vidasMaximas(), quedan);
        else linea(p, ChatFormatting.GRAY, "purgatorio.resumen.fuera", quedan);
        if (datos.zonaTam != datos.zonaObjetivo) linea(p, ChatFormatting.YELLOW, "purgatorio.resumen.zona", (int) datos.zonaTam, (int) datos.zonaObjetivo, Minieventos.tiempo(datos.zonaMs / 1000));
        if (datos.cuevas == 0) linea(p, ChatFormatting.RED, "purgatorio.resumen.cuevas");
        if (datos.puerta != null) puerta(p, datos.puerta);
        if (datos.jefe != null) linea(p, ChatFormatting.GOLD, "purgatorio.resumen.jefe");
        datos.cofres.forEach((pos, c) -> {
            // El rayo de luz se apaga cuando alguien lo abre.
            if (c.clase == Cofres.Clase.SUMINISTRO && c.haz) linea(p, ChatFormatting.GOLD, c.trofeo ? "purgatorio.resumen.botin" : "purgatorio.resumen.suministro", pos.getX(), pos.getY(), pos.getZ());
        });
    }

    static void puerta(ServerPlayer p, BlockPos pos) {
        linea(p, ChatFormatting.LIGHT_PURPLE, "purgatorio.resumen.puerta", pos.getX(), pos.getY(), pos.getZ());
    }

    private static void linea(ServerPlayer p, ChatFormatting color, String clave, Object... datos) {
        p.sendSystemMessage(Component.translatable(clave, datos).withStyle(color));
    }
}
