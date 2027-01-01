package com.hcuadrado428.purgatorio.client;

import com.hcuadrado428.purgatorio.Red;
import net.minecraft.client.Minecraft;

/** Mensajes que llegan del servidor. Solo se carga en el cliente. */
public final class Cliente {
    private Cliente() {}

    public static void recibir(Red.Hud m) {
        HudVidas.actualizar(m);
    }

    public static void recibir(Red.Faro m) {
        Faro.actualizar(m);
    }

    public static void recibir(Red.Haces m) {
        Haces.actualizar(m);
    }

    public static void recibir(Red.Minimapa m) {
        SinMinimapa.poner(m.apagar());
    }

    public static void recibir(Red.Caida m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getUUID().equals(m.victima())) Muerte.actualizar(m);
        else Caidas.anadir(m);
    }

    public static void recibir(Red.Quieto m) {
        EnPausa.poner(m.si());
    }

    public static void recibir(Red.Panel m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof PantallaPanel panel) panel.actualizar(m);
        else if (m.abrir()) mc.setScreen(new PantallaPanel(m));
    }
}
