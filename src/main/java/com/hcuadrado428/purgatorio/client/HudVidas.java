package com.hcuadrado428.purgatorio.client;

import com.hcuadrado428.purgatorio.Purgatorio;
import com.hcuadrado428.purgatorio.Red;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Vidas arriba en el centro: corazones hardcore para las que quedan y de wither para las perdidas. */
@Mod.EventBusSubscriber(modid = Purgatorio.ID, value = Dist.CLIENT)
public final class HudVidas {
    private static final int PASO = 20;
    private static final long ANIMACION_MS = 900;

    private static Red.Hud estado;
    private static int vidasAntes;
    private static long perdidaEn = -ANIMACION_MS;

    private HudVidas() {}

    static boolean jugando() {
        return estado != null && estado.juega();
    }

    static int vidas() {
        return estado == null ? 0 : estado.vidas();
    }

    static int maximo() {
        return estado == null ? 0 : estado.maximo();
    }

    static void actualizar(Red.Hud nuevo) {
        if (estado != null && estado.barra().equals(nuevo.barra()) && nuevo.vidas() < estado.vidas()) {
            vidasAntes = estado.vidas();
            perdidaEn = Math.max(Util.getMillis(), Muerte.parteEn());
        }
        estado = nuevo;
    }

    @SubscribeEvent
    public static void alDesconectar(ClientPlayerNetworkEvent.LoggingOut e) {
        estado = null;
    }

    @SubscribeEvent
    public static void alDibujarBarra(CustomizeGuiOverlayEvent.BossEventProgress e) {
        if (estado == null || !e.getBossEvent().getId().equals(estado.barra())) return;
        e.setCanceled(true);
        e.setIncrement(23);
        dibujar(e.getGuiGraphics(), e.getX() + 91, e.getY() - 9);
    }

    private static void dibujar(GuiGraphics g, int centro, int y) {
        long ahora = Util.getMillis();
        float t = (ahora - perdidaEn) / (float) ANIMACION_MS;
        int x0 = centro - (estado.maximo() * PASO - (PASO - 18)) / 2;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        for (int i = 0; i < estado.maximo(); i++) {
            int x = x0 + i * PASO;
            if (i < estado.vidas() || t < 0F && i < vidasAntes) {
                // La última vida late, para que se note de reojo.
                float late = estado.vidas() == 1 ? 1F + 0.12F * Math.max(0F, Mth.sin(ahora / 160F)) : 1F;
                Corazones.pintar(g, Corazones.MARCO, x + 9F, y + 9F, 2F * late, 1F);
                Corazones.pintar(g, Corazones.LLENO, x + 9F, y + 9F, 2F * late, 1F);
                continue;
            }
            Corazones.pintar(g, Corazones.MARCO, x + 9F, y + 9F, 2F, 1F);
            Corazones.pintar(g, Corazones.PERDIDO, x + 9F, y + 9F, 2F, 1F);
            if (i >= estado.vidas() && i < vidasAntes) Corazones.romper(g, x + 9F, y + 9F, 2F, t, perdidaEn, 1F);
        }
        g.setColor(1F, 1F, 1F, 1F);
        RenderSystem.disableBlend();
    }
}
