package com.hcuadrado428.purgatorio.client;

import com.hcuadrado428.purgatorio.Purgatorio;
import com.hcuadrado428.purgatorio.Red;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** Rayos de luz, como el de un faro, que señalan suministros y puntos calientes desde cualquier parte del mapa. */
@Mod.EventBusSubscriber(modid = Purgatorio.ID, value = Dist.CLIENT)
public final class Haces {
    private static final int ALTO = 300;
    private static List<Red.Haz> haces = List.of();

    private Haces() {}

    static void actualizar(Red.Haces m) {
        haces = m.lista();
    }

    @SubscribeEvent
    public static void alDesconectar(ClientPlayerNetworkEvent.LoggingOut e) {
        haces = List.of();
    }

    @SubscribeEvent
    public static void alDibujar(RenderLevelStageEvent e) {
        if (haces.isEmpty() || e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 ojo = e.getCamera().getPosition();
        // Más allá de lo que se dibuja, el rayo se acerca en la misma dirección para que se siga viendo.
        double limite = mc.options.getEffectiveRenderDistance() * 16 * 0.7;
        MultiBufferSource.BufferSource buffer = mc.renderBuffers().bufferSource();
        PoseStack pose = e.getPoseStack();
        for (Red.Haz h : haces) {
            double x = h.pos().getX() + 0.5 - ojo.x, z = h.pos().getZ() + 0.5 - ojo.z, lejos = Math.hypot(x, z), k = lejos > limite ? limite / lejos : 1;
            float[] color = {(h.color() >> 16 & 255) / 255F, (h.color() >> 8 & 255) / 255F, (h.color() & 255) / 255F};
            pose.pushPose();
            pose.translate(x * k - 0.5, (h.pos().getY() + 1 - ojo.y) * k, z * k - 0.5);
            BeaconRenderer.renderBeaconBeam(pose, buffer, BeaconRenderer.BEAM_LOCATION, e.getPartialTick(), 1F, mc.level.getGameTime(), 0, ALTO, color, 0.45F, 0.7F);
            pose.popPose();
        }
        buffer.endBatch();
    }
}
