package com.hcuadrado428.purgatorio.client;

import com.hcuadrado428.purgatorio.Config;
import com.hcuadrado428.purgatorio.Purgatorio;
import com.mojang.logging.LogUtils;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.util.List;

/**
 * Apaga los minimapas en el propio cliente mientras se juega: lo que pintan en pantalla, sus marcas en
 * el mundo y sus pantallas de mapa completo. Al terminar se deja todo como estaba.
 */
@Mod.EventBusSubscriber(modid = Purgatorio.ID, value = Dist.CLIENT)
public final class SinMinimapa {
    private static final Logger LOG = LogUtils.getLogger();
    private static final Silenciador SILENCIADOR = new Silenciador();
    private static boolean activo;

    private SinMinimapa() {}

    static void poner(boolean apagar) {
        if (apagar == activo) return;
        activo = apagar;
        if (!apagar) {
            SILENCIADOR.devolver();
            return;
        }
        SILENCIADOR.buscarMods(Config.MINIMAPAS.get());
        SILENCIADOR.callarForge(List.of(RenderGuiEvent.Pre.class, RenderGuiEvent.Post.class, RenderGuiOverlayEvent.Pre.class,
                RenderGuiOverlayEvent.Post.class, RenderLevelStageEvent.class));
        SILENCIADOR.callarArchitectury(List.of("dev.architectury.event.events.client.ClientGuiEvent"));
        SILENCIADOR.callarFabric(List.of("net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback", "net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents"));
        LOG.info("Purgatorio: minimapas apagados: {}", SILENCIADOR.mods());
    }

    /** Capas registradas a nombre de un mod de mapas. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void alDibujarCapa(RenderGuiOverlayEvent.Pre e) {
        if (activo && SILENCIADOR.esMod(e.getOverlay().id().getNamespace())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void alAbrirPantalla(ScreenEvent.Opening e) {
        if (activo && e.getNewScreen() != null && SILENCIADOR.esDe(e.getNewScreen().getClass())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void alDesconectar(ClientPlayerNetworkEvent.LoggingOut e) {
        poner(false);
    }
}
