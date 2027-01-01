package com.hcuadrado428.purgatorio.client;

import com.hcuadrado428.purgatorio.Purgatorio;
import com.hcuadrado428.purgatorio.Red;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** El brillo verde de la salida más cercana de las backrooms, que se ve a través de las paredes y desde cualquier distancia. */
@Mod.EventBusSubscriber(modid = Purgatorio.ID, value = Dist.CLIENT)
public final class Faro {
    /** A partir de aquí no se ve más pequeña, y lo más lejos que se dibuja. */
    private static final double ENCOGE = 13, LIMITE = 48;
    private static BlockPos pos;
    private static long desde;

    private Faro() {}

    static void actualizar(Red.Faro m) {
        if (pos == null) desde = System.currentTimeMillis();
        pos = m.pos();
    }

    @SubscribeEvent
    public static void alDesconectar(ClientPlayerNetworkEvent.LoggingOut e) {
        pos = null;
    }

    @SubscribeEvent
    public static void alDibujar(RenderLevelStageEvent e) {
        if (pos == null || e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 v = new Vec3(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5).subtract(e.getCamera().getPosition());
        double d = Math.max(0.1, v.length()), k = Math.min(1, LIMITE / d), grande = Math.max(1, d / ENCOGE) * k;
        long ahora = System.currentTimeMillis();
        // Late despacio; de cerca se apaga, que ya se ve la puerta.
        float brillo = (0.75F + 0.25F * Mth.sin(ahora % 62832 / 1000F * 3)) * Math.min(1, (ahora - desde) / 1500F) * (float) Mth.clamp((d - 2) / 5, 0.25, 1);
        PoseStack pila = e.getPoseStack();
        pila.pushPose();
        pila.translate(v.x * k, v.y * k, v.z * k);
        pila.scale((float) grande, (float) grande, (float) grande);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        Matrix4f m = pila.last().pose();
        // La puerta, que tapa lo que tenga delante, y a su alrededor un halo de luz que se va perdiendo.
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        caja(b, m, 0.4F, 1, 0.42F * brillo);
        Tesselator.getInstance().end();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < 8; i++) caja(b, m, 0.4F + i * i * 0.03F, 1 + i * i * 0.03F, 0.2F / (1 + i) * brillo);
        Tesselator.getInstance().end();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        pila.popPose();
    }

    private static void caja(BufferBuilder b, Matrix4f m, float r, float h, float a) {
        float[][] c = {{-r, -h, -r, r, -h, -r, r, h, -r, -r, h, -r}, {-r, -h, r, r, -h, r, r, h, r, -r, h, r}, {-r, -h, -r, -r, -h, r, -r, h, r, -r, h, -r},
                {r, -h, -r, r, -h, r, r, h, r, r, h, -r}, {-r, -h, -r, r, -h, -r, r, -h, r, -r, -h, r}, {-r, h, -r, r, h, -r, r, h, r, -r, h, r}};
        for (float[] q : c) for (int i = 0; i < 12; i += 3) b.vertex(m, q[i], q[i + 1], q[i + 2]).color(0.12F, 1F, 0.3F, a).endVertex();
    }
}
