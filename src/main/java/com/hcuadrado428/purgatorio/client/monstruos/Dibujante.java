package com.hcuadrado428.purgatorio.client.monstruos;

import com.hcuadrado428.purgatorio.Purgatorio;
import com.hcuadrado428.purgatorio.monstruos.Lampara;
import com.hcuadrado428.purgatorio.monstruos.Monstruo;
import com.hcuadrado428.purgatorio.monstruos.Monstruos;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Dibuja a los monstruos: el cuerpo, lo que está hecho del propio sitio y lo que brilla. */
final class Dibujante<T extends Monstruo> extends MobRenderer<T, Muneco<T>> {
    private final Muneco<T> normal, otro;

    private Dibujante(EntityRendererProvider.Context c, Muneco<T> normal, Muneco<T> otro, float sombra) {
        super(c, normal, sombra);
        this.normal = normal;
        this.otro = otro;
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack pila, MultiBufferSource b, int luz, T e, float paso, float prisa, float parcial, float edad, float giro, float cabeceo) {
                if (e.isInvisible()) return;
                getParentModel().pintar(pila, (t, brilla) -> b.getBuffer(brilla ? RenderType.eyes(t) : RenderType.entityCutoutNoCull(t)), luz, LivingEntityRenderer.getOverlayCoords(e, 0F));
            }
        });
    }

    @Override
    public void render(T e, float giro, float parcial, PoseStack pila, MultiBufferSource b, int luz) {
        model = e instanceof Lampara l && l.blanca() ? otro : normal;
        // Escondido no hace sombra.
        shadowStrength = e.fuera(parcial);
        super.render(e, giro, parcial, pila, b, luz);
    }

    @Override
    public ResourceLocation getTextureLocation(T e) {
        return model.piel();
    }

    @Override
    protected void scale(T e, PoseStack pila, float parcial) {
        float s = model instanceof ModeloTuberia ? ModeloTuberia.ESCALA : 1;
        pila.scale(s, s, s);
    }

    /** Se caen de lado, pero estos no tienen lado. */
    @Override
    protected float getFlipDegrees(T e) {
        return 0;
    }

    @Mod.EventBusSubscriber(modid = Purgatorio.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    static final class Registro {
        private Registro() {}

        @SubscribeEvent
        public static void alRegistrar(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(Monstruos.EMPAPELADO.get(), c -> uno(c, new ModeloEmpapelado(), 0.5F));
            e.registerEntityRenderer(Monstruos.LAMPARA.get(), c -> new Dibujante<>(c, new ModeloLampara(false), new ModeloLampara(true), 0.8F));
            e.registerEntityRenderer(Monstruos.BULTO.get(), c -> uno(c, new ModeloBulto(), 0F));
            e.registerEntityRenderer(Monstruos.TUBERIA.get(), c -> uno(c, new ModeloTuberia(), 0F));
        }

        private static <T extends Monstruo> Dibujante<T> uno(EntityRendererProvider.Context c, Muneco<T> m, float sombra) {
            return new Dibujante<>(c, m, m, sombra);
        }
    }
}
