package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.mapa.Generador;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(Purgatorio.ID)
public class Purgatorio {
    public static final String ID = "purgatorio";

    public Purgatorio() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        Red.registrar();
        MinecraftForge.EVENT_BUS.register(Evento.class);
        MinecraftForge.EVENT_BUS.register(Arena.class);
        MinecraftForge.EVENT_BUS.register(Cofres.class);
        MinecraftForge.EVENT_BUS.register(Mobs.class);
        Generador.registrar(FMLJavaModLoadingContext.get().getModEventBus());
        MinecraftForge.EVENT_BUS.addListener(Comandos::registrar);
    }
}
