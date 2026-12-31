package com.hcuadrado428.purgatorio.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import org.joml.Matrix4f;

import java.util.Random;

/** Los corazones hardcore y de wither de vanilla, enteros o partiéndose. Miden 9x9 antes de escalar. */
final class Corazones {
    static final int MARCO = 16, LLENO = 52, PERDIDO = 124;
    private static final ResourceLocation ICONOS = new ResourceLocation("textures/gui/icons.png");
    private static final int V = 45, TROZOS = 14;

    private Corazones() {}

    /** Centrado en ese punto. */
    static void pintar(GuiGraphics g, int u, float x, float y, float escala, float alfa) {
        trozo(g, u, 0, 9, x, y, escala, 0, alfa);
    }

    private static void trozo(GuiGraphics g, int u, int desde, int ancho, float x, float y, float escala, float giro, float alfa) {
        if (alfa <= 0.01F || escala <= 0) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0F);
        g.pose().mulPose(Axis.ZP.rotationDegrees(giro));
        g.pose().scale(escala, escala, 1F);
        g.pose().translate(desde - 4.5F, -4.5F, 0F);
        g.setColor(1F, 1F, 1F, Math.min(1F, alfa));
        icono(g, u + desde, ancho);
        g.setColor(1F, 1F, 1F, 1F);
        g.pose().popPose();
    }

    /** Como blit, pero metido una pizca hacia dentro: al ampliar tanto se colaba una raya de los dibujos de al lado. */
    private static void icono(GuiGraphics g, int u, int ancho) {
        Matrix4f m = g.pose().last().pose();
        float u0 = (u + 0.02F) / 256F, u1 = (u + ancho - 0.02F) / 256F, v0 = (V + 0.02F) / 256F, v1 = (V + 8.98F) / 256F;
        RenderSystem.setShaderTexture(0, ICONOS);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        b.vertex(m, 0F, 0F, 0F).uv(u0, v0).endVertex();
        b.vertex(m, 0F, 9F, 0F).uv(u0, v1).endVertex();
        b.vertex(m, ancho, 9F, 0F).uv(u1, v1).endVertex();
        b.vertex(m, ancho, 0F, 0F).uv(u1, v0).endVertex();
        BufferUploader.drawWithShader(b.end());
    }

    /** Las dos mitades caen girando y saltan astillas. {@code t} va de 0 a 1. */
    static void romper(GuiGraphics g, float x, float y, float escala, float t, long semilla, float alfa) {
        if (t < 0F || t >= 1F) return;
        float a = (1F - t * t) * alfa, cae = (-7F * t + 26F * t * t) * escala, aparta = (0.6F + 7F * t) * escala;
        trozo(g, LLENO, 0, 5, x - aparta, y + cae, escala, -50F * t, a);
        trozo(g, LLENO, 5, 4, x + aparta, y + cae * 1.1F, escala, 62F * t, a);
        // El golpe: el mismo corazón se abre y se apaga.
        if (t < 0.3F) pintar(g, LLENO, x, y, escala * (1F + t * 2.4F), (0.3F - t) * 2F * alfa);
        Random r = new Random(semilla);
        for (int i = 0; i < TROZOS; i++) {
            double giro = r.nextDouble() * Math.PI * 2, fuerza = 6 + r.nextDouble() * 13;
            float px = x + (float) (Math.cos(giro) * fuerza * t) * escala, py = y + (float) (Math.sin(giro) * fuerza * t - 5 * t + 24 * t * t) * escala;
            float lado = Math.max(1F, escala * (r.nextInt(3) == 0 ? 1.2F : 0.7F));
            int color = Mth.clamp((int) (a * 255), 0, 255) << 24 | (r.nextInt(3) == 0 ? 0xFF6A6A : 0xE01B1B);
            g.pose().pushPose();
            g.pose().translate(px, py, 0F);
            g.pose().scale(lado, lado, 1F);
            g.fill(0, 0, 1, 1, color);
            g.pose().popPose();
        }
    }
}
