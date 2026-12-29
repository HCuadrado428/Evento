package com.hcuadrado428.purgatorio;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

public final class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue VIDAS_JUGADOR;
    public static final ForgeConfigSpec.IntValue VIDAS_NINO;
    public static final ForgeConfigSpec.IntValue CUENTA_ATRAS;
    public static final ForgeConfigSpec.IntValue ESPERA_EXPULSION;

    public static final ForgeConfigSpec.DoubleValue VELOCIDAD_NINO;
    public static final ForgeConfigSpec.IntValue PROTECCION;
    public static final ForgeConfigSpec.IntValue COMBATE;
    public static final ForgeConfigSpec.IntValue REPOSICION;
    public static final ForgeConfigSpec.IntValue DISTANCIA_REPOSICION;
    public static final ForgeConfigSpec.IntValue VIDAS_PUERTA;
    public static final ForgeConfigSpec.BooleanValue PUERTA_NINOS;

    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> MINIMAPAS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        VIDAS_JUGADOR = b.comment("Vidas del rango Jugador").defineInRange("vidasJugador", 5, 1, 10);
        VIDAS_NINO = b.comment("Vidas del rango Niño").defineInRange("vidasNino", 3, 1, 10);
        CUENTA_ATRAS = b.comment("Segundos de cuenta atrás al iniciar (0 = empieza al momento)").defineInRange("cuentaAtras", 10, 0, 300);
        ESPERA_EXPULSION = b.comment("Segundos entre la última muerte y la expulsión").defineInRange("esperaExpulsion", 5, 0, 60);
        VELOCIDAD_NINO = b.comment("Velocidad extra del Niño (0.2 = 20 % más rápido)").defineInRange("velocidadNino", 0.2, 0, 2);
        PROTECCION = b.comment("Segundos sin recibir daño al aparecer. Se pierde al atacar").defineInRange("proteccion", 5, 0, 60);
        COMBATE = b.comment("Desconectarse antes de estos segundos tras pelear con otro jugador cuesta una vida (0 = nunca)").defineInRange("combate", 15, 0, 120);
        REPOSICION = b.comment("Segundos entre reposiciones de cada cofre").defineInRange("reposicion", 300, 5, 86400);
        DISTANCIA_REPOSICION = b.comment("Un cofre no se repone con un jugador a menos de estos bloques").defineInRange("distanciaReposicion", 12, 0, 64);
        VIDAS_PUERTA = b.comment("Vidas exactas que hay que tener para cruzar la puerta (0 = da igual)").defineInRange("vidasPuerta", 1, 0, 10);
        PUERTA_NINOS = b.comment("Si los Niños pueden cruzar la puerta").define("puertaNinos", false);
        MINIMAPAS = b.comment("Mods de mapas que se apagan en el cliente mientras se juega: basta con que su id contenga una de estas palabras")
                .defineList("minimapas", List.of("minimap", "worldmap", "world_map", "journeymap", "voxelmap", "ftbchunks", "mapatlases", "map_atlases",
                        "antiqueatlas", "antique_atlas", "mapfrontiers", "justmap", "atlasmap"), x -> x instanceof String s && !s.isBlank());
        SPEC = b.build();
    }

    private Config() {}
}
