package com.hcuadrado428.purgatorio.client;

import com.hcuadrado428.purgatorio.Bloques;
import com.hcuadrado428.purgatorio.Purgatorio;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** La puerta de las backrooms es la de hierro de Minecraft teñida de verde, y su moqueta, lana blanca teñida: como se tiñe la hierba. */
@Mod.EventBusSubscriber(modid = Purgatorio.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class Colores {
    private Colores() {}

    @SubscribeEvent
    public static void alRegistrar(RegisterColorHandlersEvent.Block e) {
        e.register((s, nivel, pos, i) -> 0x38C452, Bloques.PUERTA_VERDE.get());
        e.register((s, nivel, pos, i) -> 0xBBA257, Bloques.MOQUETA.get());
        // Las lámparas fundidas: la misma ranaluz, sin luz.
        e.register((s, nivel, pos, i) -> i < 0 ? -1 : 0x857E6C, Bloques.FUNDIDA.get());
        e.register((s, nivel, pos, i) -> i < 0 ? -1 : 0x7E8188, Bloques.FUNDIDA_BLANCA.get());
    }
}
