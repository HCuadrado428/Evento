package com.hcuadrado428.purgatorio.client;

import com.hcuadrado428.purgatorio.Purgatorio;
import com.mojang.blaze3d.shaders.FogShape;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Niebla cerrada del bosque. Entra y sale poco a poco para que no sea un corte. */
@Mod.EventBusSubscriber(modid = Purgatorio.ID, value = Dist.CLIENT)
public final class Niebla {
    private static final float VISTA = 24F;
    private static boolean activa;
    private static float fuerza;
    private static long antes;

    private Niebla() {}

    static void poner(boolean si) {
        activa = si;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void alPintar(ViewportEvent.RenderFog e) {
        long ahora = System.nanoTime();
        float paso = Math.min(0.1F, (ahora - antes) / 1e9F) / 2F;
        antes = ahora;
        fuerza = activa ? Math.min(1, fuerza + paso) : Math.max(0, fuerza - paso);
        // Bajo el agua, en lava o con ceguera manda la de vanilla, que ya es más corta.
        if (fuerza <= 0 || e.getType() != FogType.NONE || e.getFarPlaneDistance() <= VISTA) return;
        float lejos = e.getFarPlaneDistance();
        e.setFarPlaneDistance(VISTA + (Math.min(lejos, 160) - VISTA) * (1 - fuerza));
        e.setNearPlaneDistance(Math.min(e.getNearPlaneDistance(), 4 + 40 * (1 - fuerza)));
        e.setFogShape(FogShape.SPHERE);
        e.setCanceled(true);
    }

    @SubscribeEvent
    public static void alDesconectar(ClientPlayerNetworkEvent.LoggingOut e) {
        activa = false;
        fuerza = 0;
    }
}
