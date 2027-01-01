package com.hcuadrado428.purgatorio.monstruos;

import com.hcuadrado428.purgatorio.Purgatorio;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Los monstruos propios de las backrooms. */
public final class Monstruos {
    private static final DeferredRegister<EntityType<?>> REGISTRO = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Purgatorio.ID);
    public static final RegistryObject<EntityType<Empapelado>> EMPAPELADO = de("empapelado", Empapelado::new, Empapelado.ANCHO, Empapelado.ALTO);
    public static final RegistryObject<EntityType<Lampara>> LAMPARA = de("lampara", Lampara::new, Lampara.ANCHO, Lampara.ALTO);
    public static final RegistryObject<EntityType<Bulto>> BULTO = de("bulto", Bulto::new, Bulto.ANCHO, Bulto.ALTO);

    public static final RegistryObject<EntityType<Tuberia>> TUBERIA = REGISTRO.register("tuberia", () -> EntityType.Builder.<Tuberia>of(Tuberia::new, MobCategory.MONSTER).sized(Tuberia.ANCHO, Tuberia.ALTO)
            // Va tan deprisa que hay que decir dónde está en cada tick.
            .clientTrackingRange(8).updateInterval(1).fireImmune().build(Purgatorio.ID + ":tuberia"));

    private Monstruos() {}

    private static <T extends Monstruo> RegistryObject<EntityType<T>> de(String id, EntityType.EntityFactory<T> f, float ancho, float alto) {
        return REGISTRO.register(id, () -> EntityType.Builder.of(f, MobCategory.MONSTER).sized(ancho, alto).clientTrackingRange(8).build(Purgatorio.ID + ":" + id));
    }

    public static void registrar(IEventBus bus) {
        REGISTRO.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(EMPAPELADO.get(), Empapelado.atributos().build());
            e.put(LAMPARA.get(), Lampara.atributos().build());
            e.put(BULTO.get(), Bulto.atributos().build());
            e.put(TUBERIA.get(), Tuberia.atributos().build());
        });
    }
}
