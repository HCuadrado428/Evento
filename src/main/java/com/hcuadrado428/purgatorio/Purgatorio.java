package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.mapa.Generador;
import com.hcuadrado428.purgatorio.monstruos.Monstruos;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(Purgatorio.ID)
public class Purgatorio {
    public static final String ID = "purgatorio";

    public Purgatorio() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        Red.registrar();
        MinecraftForge.EVENT_BUS.register(Evento.class);
        MinecraftForge.EVENT_BUS.register(Arena.class);
        MinecraftForge.EVENT_BUS.register(Preparacion.class);
        MinecraftForge.EVENT_BUS.register(Cofres.class);
        MinecraftForge.EVENT_BUS.register(Mobs.class);
        MinecraftForge.EVENT_BUS.register(Fauna.class);
        MinecraftForge.EVENT_BUS.register(Jefe.class);
        MinecraftForge.EVENT_BUS.register(Minieventos.class);
        MinecraftForge.EVENT_BUS.register(Armas.class);
        MinecraftForge.EVENT_BUS.register(Modernos.class);
        MinecraftForge.EVENT_BUS.register(Backrooms.class);
        MinecraftForge.EVENT_BUS.register(Pausa.class);
        MinecraftForge.EVENT_BUS.register(Registro.class);
        MinecraftForge.EVENT_BUS.register(Acceso.class);
        Bloques.registrar(FMLJavaModLoadingContext.get().getModEventBus());
        Monstruos.registrar(FMLJavaModLoadingContext.get().getModEventBus());
        FMLJavaModLoadingContext.get().getModEventBus().addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            Armas.enganchar();
            Pausa.enganchar();
        }));
        FMLJavaModLoadingContext.get().getModEventBus().addListener((ModConfigEvent.Reloading e) -> Armas.olvidarFactores());
        Generador.registrar(FMLJavaModLoadingContext.get().getModEventBus());
        MinecraftForge.EVENT_BUS.addListener(Comandos::registrar);
    }
}
