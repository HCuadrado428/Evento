package com.hcuadrado428.purgatorio.client;

import com.hcuadrado428.purgatorio.Purgatorio;
import com.hcuadrado428.purgatorio.Red;
import com.hcuadrado428.purgatorio.Sonidos;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** Las muertes de los demás, a la derecha: quién, con qué, a quién y el corazón que se le parte. */
@Mod.EventBusSubscriber(modid = Purgatorio.ID, value = Dist.CLIENT)
public final class Caidas {
    private static final int DURA = 6000, ENTRA = 250, SALE = 500, PARTE = 700, CAE = 900, MAXIMO = 5, ALTO = 18;
    /** Centro de los corazones: a medio píxel, porque miden nueve y si no se cuela la fila de debajo de la textura. */
    private static final float CORAZON = 9.5F;
    /** Un arma no tiene por qué haberla: en una caída o en la lava se pone esto. */
    private static final ItemStack CALAVERA = new ItemStack(Items.SKELETON_SKULL);

    private static final class Fila {
        final Red.Caida m;
        final long desde = Util.getMillis();

        Fila(Red.Caida m) {
            this.m = m;
        }
    }

    private static final List<Fila> filas = new ArrayList<>();
    private static long canon;

    private Caidas() {}

    static void anadir(Red.Caida m) {
        filas.add(new Fila(m));
        while (filas.size() > MAXIMO) filas.remove(0);
        // Quien pierde la última tiene su propio sonido, que manda el servidor. Varias a la vez suenan como una.
        if (m.quedan() == 0 || Util.getMillis() - canon < 600) return;
        canon = Util.getMillis();
        Muerte.suena(Sonidos.CANON, 1F, 1F);
    }

    @SubscribeEvent
    public static void alDibujar(RenderGuiEvent.Pre e) {
        if (filas.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        long ahora = Util.getMillis();
        filas.removeIf(f -> ahora - f.desde > DURA);
        // Debajo de los iconos de los efectos.
        float y = mc.player != null && !mc.player.getActiveEffects().isEmpty() ? 54 : 28;
        for (Fila f : filas) {
            long t = ahora - f.desde;
            float dentro = Mth.clamp(t / (float) ENTRA, 0F, 1F), fuera = Mth.clamp((DURA - t) / (float) SALE, 0F, 1F);
            fila(e.getGuiGraphics(), mc.font, f, t, e.getWindow().getGuiScaledWidth(), y, 1F - (1F - dentro) * (1F - dentro), fuera);
            y += (ALTO + 3) * fuera;
        }
    }

    private static void fila(GuiGraphics g, Font font, Fila f, long t, int w, float y, float dentro, float alfa) {
        Red.Caida m = f.m;
        boolean mia = Minecraft.getInstance().player != null && m.asesino().equals(Minecraft.getInstance().player.getUUID()), fin = m.quedan() == 0;
        boolean cara = !m.asesino().equals(Red.NADIE), alguien = !m.quien().getString().isEmpty();
        int quien = alguien ? font.width(m.quien()) + 4 + (cara ? 14 : 0) : 0, victima = font.width(m.nombre()) + 4 + 14, corazones = m.maximo() * 8 + 1;
        int ancho = 5 + quien + 18 + victima + corazones + 5;
        g.pose().pushPose();
        g.pose().translate(w - (ancho + 4) * dentro, y, 0F);
        RenderSystem.enableBlend();
        g.fill(0, 0, ancho, ALTO, Muerte.color(fin ? 0x300000 : 0x000000, 0.6F * alfa));
        g.fill(0, 0, 2, ALTO, Muerte.color(mia ? 0xFFC83C : fin ? 0xD01818 : 0x707070, alfa));
        int x = 5;
        if (alguien) {
            if (cara) {
                cara(g, m.asesino(), x, alfa);
                x += 14;
            }
            nombre(g, font, m.quien().getString(), x, mia ? 0xFFDC78 : 0xFFFFFF, alfa);
            x += font.width(m.quien()) + 4;
        }
        if (alfa > 0.5F) g.renderItem(m.con().isEmpty() ? CALAVERA : m.con(), x - 1, 1);
        x += 18;
        cara(g, m.victima(), x, alfa);
        nombre(g, font, m.nombre(), x + 14, fin ? 0xFF5050 : 0xFFFFFF, alfa);
        x += victima;
        RenderSystem.enableBlend();
        for (int i = 0; i < m.maximo(); i++) {
            float cx = x + 4.5F + i * 8, cy = CORAZON;
            boolean pierde = i == m.quedan();
            Corazones.pintar(g, Corazones.MARCO, cx, cy, 1F, alfa);
            if (i < m.quedan()) Corazones.pintar(g, Corazones.LLENO, cx, cy, 1F, alfa);
            else if (pierde && t < PARTE) Corazones.pintar(g, Corazones.LLENO, cx + Mth.sin(t * 0.09F) * 0.6F, cy, 1.1F, alfa);
            else Corazones.pintar(g, Corazones.PERDIDO, cx, cy, 1F, alfa);
        }
        // Encima de todos, para que las mitades no queden tapadas.
        Corazones.romper(g, x + 4.5F + m.quedan() * 8, CORAZON, 1.2F, (t - PARTE) / (float) CAE, f.desde, alfa);
        g.pose().popPose();
        RenderSystem.disableBlend();
    }

    private static void cara(GuiGraphics g, java.util.UUID id, int x, float alfa) {
        RenderSystem.enableBlend();
        g.setColor(1F, 1F, 1F, alfa);
        PlayerFaceRenderer.draw(g, Muerte.piel(id), x, 4, 10);
        g.setColor(1F, 1F, 1F, 1F);
    }

    private static void nombre(GuiGraphics g, Font font, String s, int x, int rgb, float alfa) {
        if (alfa > 0.03F) g.drawString(font, s, x, 5, Muerte.color(rgb, alfa));
    }

    @SubscribeEvent
    public static void alDesconectar(ClientPlayerNetworkEvent.LoggingOut e) {
        filas.clear();
    }
}
