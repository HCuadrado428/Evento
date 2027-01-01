package com.hcuadrado428.purgatorio.client;

import com.hcuadrado428.purgatorio.Arena;
import com.hcuadrado428.purgatorio.Purgatorio;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Dónde se está, en pequeño y en una esquina: los avisos del evento dan coordenadas y hay que poder seguirlas. Solo en la arena. */
@Mod.EventBusSubscriber(modid = Purgatorio.ID, value = Dist.CLIENT)
public final class Coordenadas {
    private Coordenadas() {}

    @SubscribeEvent
    public static void alDibujar(RenderGuiEvent.Pre e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.options.renderDebug || mc.level.dimension() != Arena.DIMENSION) return;
        BlockPos b = mc.player.blockPosition();
        String s = b.getX() + ", " + b.getZ() + "  " + switch (mc.player.getDirection()) {
            case NORTH -> "N";
            case SOUTH -> "S";
            case EAST -> "E";
            default -> "O";
        };
        // Un punto menos que el resto de la interfaz. Con escalas enteras la letra no se emborrona.
        double escala = mc.getWindow().getGuiScale();
        float k = (float) (Math.max(1, Math.ceil(escala / 2)) / escala);
        PoseStack pila = e.getGuiGraphics().pose();
        pila.pushPose();
        pila.scale(k, k, 1);
        e.getGuiGraphics().drawString(mc.font, s, 4, 4, 0xB0FFFFFF, true);
        pila.popPose();
    }
}
