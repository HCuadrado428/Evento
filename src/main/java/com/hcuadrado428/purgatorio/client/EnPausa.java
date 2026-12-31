package com.hcuadrado428.purgatorio.client;

import com.hcuadrado428.purgatorio.Purgatorio;
import net.minecraft.client.player.Input;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Con la partida en pausa no se anda ni se salta. El servidor también lo impide, pero devolviendo al jugador a su sitio, y eso
 * se ve a tirones; se puede mirar alrededor.
 */
@Mod.EventBusSubscriber(modid = Purgatorio.ID, value = Dist.CLIENT)
public final class EnPausa {
    private static boolean quieto;

    private EnPausa() {}

    static void poner(boolean si) {
        quieto = si;
    }

    @SubscribeEvent
    public static void alAndar(MovementInputUpdateEvent e) {
        if (!quieto) return;
        Input i = e.getInput();
        i.forwardImpulse = i.leftImpulse = 0;
        i.up = i.down = i.left = i.right = i.jumping = i.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void alDesconectar(ClientPlayerNetworkEvent.LoggingOut e) {
        quieto = false;
    }
}
