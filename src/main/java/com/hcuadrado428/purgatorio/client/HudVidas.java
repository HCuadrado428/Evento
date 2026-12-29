package com.hcuadrado428.purgatorio.client;

import com.hcuadrado428.purgatorio.Purgatorio;
import com.hcuadrado428.purgatorio.Red;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Vidas arriba en el centro: corazones hardcore para las que quedan y de wither para las perdidas. */
@Mod.EventBusSubscriber(modid = Purgatorio.ID, value = Dist.CLIENT)
public final class HudVidas {
    private static final ResourceLocation ICONOS = new ResourceLocation("textures/gui/icons.png");
    private static final int V_HARDCORE = 45;
    private static final int U_MARCO = 16;
    private static final int U_HARDCORE = 52;
    private static final int U_WITHER = 124;
    private static final int PASO = 20;
    private static final long ANIMACION_MS = 900;

    private static Red.Hud estado;
    private static int vidasAntes;
    private static long perdidaEn = -ANIMACION_MS;

    private HudVidas() {}

    static void actualizar(Red.Hud nuevo) {
        if (estado != null && estado.barra().equals(nuevo.barra()) && nuevo.vidas() < estado.vidas()) {
            vidasAntes = estado.vidas();
            perdidaEn = Util.getMillis();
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
            if (i < estado.vidas()) {
                // La última vida late, para que se note de reojo.
                float late = estado.vidas() == 1 ? 1F + 0.12F * Math.max(0F, Mth.sin(ahora / 160F)) : 1F;
                corazon(g, U_MARCO, x, y, late, 1F);
                corazon(g, U_HARDCORE, x, y, late, 1F);
                continue;
            }
            corazon(g, U_MARCO, x, y, 1F, 1F);
            corazon(g, U_WITHER, x, y, 1F, 1F);
            if (t < 1F && i < vidasAntes) corazon(g, U_HARDCORE, x, y, 1F + t * 0.8F, 1F - t);
        }
        g.setColor(1F, 1F, 1F, 1F);
        RenderSystem.disableBlend();
    }

    /** Corazón vanilla de 9x9 al doble de tamaño, escalado desde su centro. */
    private static void corazon(GuiGraphics g, int u, int x, int y, float escala, float opacidad) {
        g.pose().pushPose();
        g.pose().translate(x + 9F, y + 9F, 0F);
        g.pose().scale(2F * escala, 2F * escala, 1F);
        g.pose().translate(-4.5F, -4.5F, 0F);
        g.setColor(1F, 1F, 1F, opacidad);
        g.blit(ICONOS, 0, 0, u, V_HARDCORE, 9, 9);
        g.pose().popPose();
    }
}
