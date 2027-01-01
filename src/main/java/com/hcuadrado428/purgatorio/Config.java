package com.hcuadrado428.purgatorio;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;
import java.util.List;

public final class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue VIDAS_JUGADOR;
    public static final ForgeConfigSpec.IntValue VIDAS_NINO;
    public static final ForgeConfigSpec.IntValue CUENTA_ATRAS, GRACIA;
    public static final ForgeConfigSpec.IntValue ESPERA_EXPULSION;

    public static final ForgeConfigSpec.DoubleValue VELOCIDAD_NINO;
    public static final ForgeConfigSpec.IntValue PROTECCION, PROTECCION_VUELTA, REAPARECER;
    public static final ForgeConfigSpec.BooleanValue CONSERVAR;
    public static final ForgeConfigSpec.IntValue COMBATE;
    public static final ForgeConfigSpec.IntValue REPOSICION;
    public static final ForgeConfigSpec.IntValue DISTANCIA_REPOSICION;
    public static final ForgeConfigSpec.BooleanValue COFRES_AZAR, NOMBRES_LUGARES;
    public static final ForgeConfigSpec.IntValue ENTRE_COFRES;
    public static final ForgeConfigSpec.IntValue VIDAS_PUERTA;
    public static final ForgeConfigSpec.BooleanValue PUERTA_NINOS;

    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> MINIMAPAS;

    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> FACTORES_ARMAS;
    public static final ForgeConfigSpec.DoubleValue DANO_ARMAS;
    public static final ForgeConfigSpec.DoubleValue DANO_ARMAS_MONSTRUOS;
    public static final ForgeConfigSpec.DoubleValue CABEZA_MAXIMO;
    public static final ForgeConfigSpec.DoubleValue LANZA_MAXIMO;
    public static final ForgeConfigSpec.IntValue BACKROOMS_MAXIMO, BACKROOMS_GORDOS, BACKROOMS_PUERTA;
    public static final ForgeConfigSpec.DoubleValue BACKROOMS_DANO, BACKROOMS_TOPE;
    public static final ForgeConfigSpec.DoubleValue ARMA_COFRE, MUNICION_COFRE, MUNICION_CANTIDAD;
    public static final ForgeConfigSpec.IntValue PRECINTO;
    public static final ForgeConfigSpec.IntValue ANIMALES_ALREDEDOR, HOSTILES_ALREDEDOR, VUELVEN_CUEVAS;
    public static final ForgeConfigSpec.DoubleValue FUERZA_DINOS, FUERZA_JEFE;
    public static final ForgeConfigSpec.IntValue VIDA_JEFE, VIDA_JEFE_JUGADOR;
    public static final ForgeConfigSpec.EnumValue<Acceso.Modo> CONTROL_MODS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> MODS_PERMITIDOS;
    public static final ForgeConfigSpec.BooleanValue PROGRESOS;
    public static final ForgeConfigSpec.IntValue AL_DIA;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        VIDAS_JUGADOR = b.comment("Vidas del rango Jugador").defineInRange("vidasJugador", 5, 1, 10);
        VIDAS_NINO = b.comment("Vidas del rango Niño").defineInRange("vidasNino", 3, 1, 10);
        CUENTA_ATRAS = b.comment("Segundos de cuenta atrás al iniciar (0 = empieza al momento)").defineInRange("cuentaAtras", 10, 0, 300);
        GRACIA = b.comment("Minutos de tregua al empezar: los jugadores no pueden hacerse daño entre ellos (0 = sin tregua)").defineInRange("gracia", 30, 0, 600);
        ESPERA_EXPULSION = b.comment("Segundos entre la última muerte y la expulsión").defineInRange("esperaExpulsion", 5, 0, 60);
        VELOCIDAD_NINO = b.comment("Velocidad extra del Niño (0.2 = 20 % más rápido)").defineInRange("velocidadNino", 0.2, 0, 2);
        PROTECCION = b.comment("Segundos sin recibir daño al aparecer. Se pierde al atacar").defineInRange("proteccion", 5, 0, 60);
        PROTECCION_VUELTA = b.comment("Lo mismo la primera vez que entra cada uno después de abrir el servidor, para que nadie muera mientras le carga").defineInRange("proteccionAlVolver", 20, 0, 120);
        REAPARECER = b.comment("Segundos entre morir y reaparecer solo. Es lo que dura la animación").defineInRange("segundosReaparecer", 3, 1, 30);
        CONSERVAR = b.comment("Conservar lo que se lleva encima al morir, menos en la última vida, que se suelta todo").define("conservarObjetos", true);
        COMBATE = b.comment("Desconectarse antes de estos segundos tras pelear con otro jugador cuesta una vida (0 = nunca)").defineInRange("combate", 15, 0, 120);
        REPOSICION = b.comment("Segundos entre reposiciones de cada cofre").defineInRange("reposicion", 300, 5, 86400);
        DISTANCIA_REPOSICION = b.comment("Un cofre no se repone con un jugador a menos de estos bloques").defineInRange("distanciaReposicion", 12, 0, 64);
        NOMBRES_LUGARES = b.comment("Decir el nombre del sitio al llegar a uno conocido, para poder citarse sin mapa").define("nombresLugares", true);
        COFRES_AZAR = b.comment("Cambiar de sitio los cofres del mapa cada vez que empieza una partida").define("cofresAlAzar", true);
        ENTRE_COFRES = b.comment("Bloques entre los cofres que se reparten con el comando (si la zona es pequeña se juntan lo justo)").defineInRange("entreCofres", 60, 4, 500);
        VIDAS_PUERTA = b.comment("Vidas exactas que hay que tener para cruzar la puerta (0 = da igual)").defineInRange("vidasPuerta", 1, 0, 10);
        PUERTA_NINOS = b.comment("Si los Niños pueden cruzar la puerta").define("puertaNinos", false);
        MINIMAPAS = b.comment("Mods de mapas que se apagan en el cliente mientras se juega: basta con que su id contenga una de estas palabras")
                .defineList("minimapas", List.of("minimap", "worldmap", "world_map", "journeymap", "voxelmap", "ftbchunks", "mapatlases", "map_atlases",
                        "antiqueatlas", "antique_atlas", "mapfrontiers", "justmap", "atlasmap"), x -> x instanceof String s && !s.isBlank());
        DANO_ARMAS = b.comment("Daño general de las armas de fuego contra jugadores (1 = equilibrado, 1.2 = un 20 % más letal)").defineInRange("danoArmas", 1.0, 0, 10);
        DANO_ARMAS_MONSTRUOS = b.comment("Parte del daño de fábrica de las armas de fuego que les entra a los monstruos de las backrooms").defineInRange("danoArmasMonstruos", 0.5, 0, 10);
        CABEZA_MAXIMO = b.comment("Multiplicador máximo de un disparo a la cabeza").defineInRange("cabezaMaximo", 1.6, 1, 10);
        LANZA_MAXIMO = b.comment("Daño máximo de un golpe de lanza a un jugador, antes de restar la armadura (20 = toda la vida)").defineInRange("lanzaMaximo", 12.0, 1, 1000);
        FACTORES_ARMAS = b.comment("Parte del daño original que conserva cada arma. * es para las que no están en la lista")
                .defineList("factoresArmas", List.of("tacz:glock_17=0.50", "tacz:m9a4=0.45", "tacz:m1911=0.38", "tacz:db_short=0.49", "tacz:uzi=0.27", "tacz:hk_mp5a5=0.27", "tacz:ump45=0.24", "tacz:m870=0.40", "tacz:sks_tactical=0.35", "tacz:kar98=0.46", "tacz:ak47=0.29", "tacz:m4a1=0.30", "tacz:scar_l=0.33", "tacz:m700=0.54", "*=0.30"), x -> x instanceof String s && s.contains("="));
        PRECINTO = b.comment("Segundos que tarda en poder abrirse un suministro desde que cae").defineInRange("precintoSuministro", 60, 0, 600);
        // Se llamaba armaCofre: con otro nombre, los servidores que ya tenían el archivo estrenan el valor nuevo.
        ARMA_COFRE = b.comment("Probabilidad de que un cofre traiga un arma de fuego. Sale con el cargador a medias y sin repuesto").defineInRange("probabilidadArma", 0.12, 0, 1);
        MUNICION_COFRE = b.comment("Probabilidad de que un cofre traiga munición suelta").defineInRange("probabilidadMunicion", 0.25, 0, 1);
        MUNICION_CANTIDAD = b.comment("Cuánta munición trae cada montón respecto a la que se ve en /purgatorio cofres botin (1 = toda)").defineInRange("cantidadMunicion", 0.35, 0.05, 1);
        ANIMALES_ALREDEDOR = b.comment("Animales que puede haber a la vez alrededor de cada grupo de jugadores en la superficie (0 = ninguno)").defineInRange("animalesAlrededor", 8, 0, 30);
        HOSTILES_ALREDEDOR = b.comment("Lo mismo para los hostiles").defineInRange("hostilesAlrededor", 5, 0, 30);
        BACKROOMS_MAXIMO = b.comment("En las backrooms, monstruos que puede haber alrededor de cada jugador. No aumenta con el tiempo").defineInRange("monstruosBackrooms", 3, 0, 30);
        BACKROOMS_DANO = b.comment("Cuánto más pegan por cada minuto que lleve dentro quien recibe el golpe, a partir del primero: 0.25 es un 25 % más").defineInRange("danoBackrooms", 0.25, 0, 10);
        BACKROOMS_TOPE = b.comment("Lo más que se multiplica ese daño").defineInRange("topeDanoBackrooms", 3.0, 1, 20);
        BACKROOMS_PUERTA = b.comment("Segundos dentro desde los que brilla la salida más cercana. 0 para que no brille").defineInRange("segundosPuertaBackrooms", 180, 0, 36000);
        BACKROOMS_GORDOS = b.comment("Premios gordos (arma llena con munición) que pueden salir por partida en los cofres de las backrooms").defineInRange("premiosBackrooms", 8, 0, 1000);
        VUELVEN_CUEVAS = b.comment("Segundos entre los mobs que van volviendo a una caverna a la que le faltan (0 = salen una sola vez)").defineInRange("segundosMobsCuevas", 60, 0, 36000);
        FUERZA_DINOS = b.comment("Parte de la vida y del daño originales que conservan los dinosaurios de Archie's Dinosaurs").defineInRange("fuerzaDinosaurios", 0.5, 0.1, 2);
        VIDA_JEFE = b.comment("Vida del jefe de la plaza. Se le puede poner otra al llamarlo").defineInRange("vidaJefe", 300, 20, 1024);
        VIDA_JEFE_JUGADOR = b.comment("Vida que se le suma por cada jugador que esté en la arena al llamarlo").defineInRange("vidaJefePorJugador", 50, 0, 500);
        FUERZA_JEFE = b.comment("Parte del daño original que conserva el jefe de la plaza").defineInRange("fuerzaJefe", 0.75, 0.1, 3);
        PROGRESOS = b.comment("Anunciar en el chat los progresos que consigue cada uno. Delata quién lleva diamante o un arma").define("progresosEnChat", false);
        CONTROL_MODS = b.comment("Qué hacer con quien entra con mods que no están ni en el servidor ni en modsPermitidos: EXPULSAR, AVISAR a los admins o NADA. A los admins no se les expulsa")
                .defineEnum("controlMods", Acceso.Modo.EXPULSAR);
        MODS_PERMITIDOS = b.comment("Mods que puede traer un jugador aunque el servidor no los tenga. Se cambia más cómodo con /purgatorio mods")
                .defineList("modsPermitidos", List.of("embeddium", "rubidium", "entityculling", "transition", "trender", "modernfix", "ferritecore", "mixinextras", "badoptimizations",
                        "effecttimerplus", "appleskin", "sound_physics_remastered", "cloth_config", "voicechat"), x -> x instanceof String s && !s.isBlank());
        AL_DIA = b.comment("No hace falta tocarlo: dice hasta qué versión del mod está al día este archivo").defineInRange("alDia", 0, 0, 1000);
        SPEC = b.build();
    }

    /** Los valores de una configuración vieja no cambian solos cuando cambian los de fábrica. Se hace una vez, y solo con lo que nadie ha tocado. */
    static void ponerAlDia() {
        if (AL_DIA.get() >= 1) return;
        // Los del modpack que solo van en el ordenador de cada uno: sin ellos en la lista se expulsaría a todo el mundo.
        List<String> mods = new ArrayList<>(MODS_PERMITIDOS.get());
        for (String m : List.of("badoptimizations", "effecttimerplus", "appleskin")) if (!mods.contains(m)) mods.add(m);
        MODS_PERMITIDOS.set(mods);
        // Las escopetas, que no servían ni a quemarropa.
        FACTORES_ARMAS.set(FACTORES_ARMAS.get().stream().map(f -> f.equals("tacz:db_short=0.34") ? "tacz:db_short=0.49" : f.equals("tacz:m870=0.25") ? "tacz:m870=0.40" : f).toList());
        AL_DIA.set(1);
        SPEC.save();
        Armas.olvidarFactores();
    }

    private Config() {}
}
