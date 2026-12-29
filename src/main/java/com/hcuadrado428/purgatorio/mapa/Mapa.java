package com.hcuadrado428.purgatorio.mapa;

import com.hcuadrado428.purgatorio.Cofres;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Diseño de la arena. Es siempre el mismo, sin depender de la semilla del mundo: una plaza central,
 * seis zonas alrededor con un gran edificio cada una, caminos que las unen y montañas en el borde.
 */
public final class Mapa {
    /** Lado de la zona segura inicial; más allá solo hay montaña. */
    public static final int LADO = 940;
    static final int SUELO = 70, AGUA = 66, FONDO = 30;
    static final int DIST_ZONAS = 280;

    /** En orden, cada 60 grados desde el este. */
    public enum Zona { BOSQUE, CEMENTERIO, CENIZA, CIUDAD, HUESOS, PANTANO, CENTRO }

    enum Obra { RUINA, TORRE, MAUSOLEO, TUMBAS, SANTUARIO, COSTILLAS, PICOS, CHOZA, CAMPAMENTO, GRAN_ARBOL, CATEDRAL, VOLCAN, CIUDADELA, ESQUELETO, ALDEA, PLAZA }

    record Sitio(Obra obra, int x, int z, int radio, int y) {}

    private static final SimplexNoise RUIDO = new SimplexNoise(RandomSource.create(66613L));
    private static final SimplexNoise RUIDO2 = new SimplexNoise(RandomSource.create(1321L));
    private static List<Sitio> sitios;
    private static Map<BlockPos, Cofres.Tipo> cofres;

    private Mapa() {}

    // ---------------------------------------------------------------- forma del terreno

    static double ruido(double x, double z, double escala) {
        return RUIDO.getValue(x / escala, z / escala);
    }

    static double suave(double a, double b, double t) {
        t = Math.max(0, Math.min(1, (t - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    static double azar(int x, int y, int z) {
        long h = x * 3129871L ^ z * 116129781L ^ y * 42317861L;
        h = h * h * 42317861L + h * 11L;
        h ^= h >>> 29;
        return ((h * 0x9E3779B97F4A7C15L) >>> 40) / (double) (1 << 24);
    }

    static Block elige(int x, int y, int z, Block... mezcla) {
        return mezcla.length == 1 ? mezcla[0] : mezcla[(int) (azar(x, y, z) * mezcla.length)];
    }

    /** Suelo de dos bloques: el principal y manchas grandes y limpias del otro, que cubren la parte indicada. */
    private static Block suelo(int x, int z, Block principal, Block mancha, double parte) {
        double v = ruido(x + 1300, z, 38) * 0.8 + RUIDO2.getValue(x / 11.0, z / 11.0) * 0.2;
        return v > 1 - parte * 2 ? mancha : principal;
    }

    static int centroX(int zona) {
        return (int) Math.round(Math.cos(Math.toRadians(zona * 60)) * DIST_ZONAS);
    }

    static int centroZ(int zona) {
        return (int) Math.round(Math.sin(Math.toRadians(zona * 60)) * DIST_ZONAS);
    }

    /** Distancia al gran edificio de una zona. El esqueleto es alargado: cuenta desde el lomo hasta la cabeza. */
    private static double distObra(int zona, double x, double z) {
        double cz = centroZ(zona), pz = zona == 4 ? Math.max(cz - 46, Math.min(cz, z)) : cz;
        return Math.hypot(x - centroX(zona), z - pz);
    }

    /** Posición angular de 0 a 6, con un poco de ruido para que las fronteras no sean rectas. */
    private static double sector(double x, double z) {
        double a = Math.toDegrees(Math.atan2(z, x)) / 60 + ruido(x + 900, z, 70) * 0.09;
        return ((a % 6) + 6) % 6;
    }

    public static Zona zona(int x, int z) {
        if (Math.hypot(x, z) < 92 + ruido(x, z, 40) * 10) return Zona.CENTRO;
        return Zona.values()[(int) Math.round(sector(x, z)) % 6];
    }

    private static double relieve(int zona, double x, double z) {
        double grande = ruido(x, z, 95), medio = ruido(x + 500, z, 34), fino = RUIDO2.getValue(x / 14, z / 14);
        return switch (zona) {
            case 0 -> 4 + grande * 6 + medio * 3 + fino;
            case 1 -> 2 + grande * 4 + medio * 1.5;
            case 2 -> 5 + grande * 8 + Math.pow(1 - Math.abs(ruido(x, z + 300, 48)), 3) * 11 + fino * 1.2 + volcan(x, z);
            case 3 -> 1 + grande * 1.5 + medio;
            case 4 -> 3 + grande * 5 + Math.sin((x * 0.7 + z * 0.45) / 11 + grande * 3) * 2.6;
            default -> -4.2 + grande * 2.2 + medio * 2.4 + fino;
        };
    }

    private static double volcan(double x, double z) {
        double d = Math.hypot(x - centroX(2), z - centroZ(2)) + ruido(x, z, 22) * 3;
        if (d > 62) return 0;
        return d > 17 ? (62 - d) * 0.86 : (62 - 17) * 0.86 - (17 - d) * 2.4;
    }

    /** Distancia al camino más cercano. */
    static double camino(double x, double z) {
        double r = Math.hypot(x, z), mejor = 999;
        if (r < 24) return 999;
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(i * 60), largo = x * Math.cos(a) + z * Math.sin(a), lado = -x * Math.sin(a) + z * Math.cos(a);
            if (largo < 20 || largo > DIST_ZONAS - 14) continue;
            double curva = 11 * Math.sin(largo / 34 + i * 1.7) * suave(20, 70, largo) * (1 - suave(215, 262, largo));
            mejor = Math.min(mejor, Math.abs(lado - curva));
        }
        double a = Math.atan2(z, x);
        double anillo = Math.abs(r - DIST_ZONAS - 9 * Math.sin(a * 9));
        for (int i = 0; i < 6; i++) if (distObra(i, x, z) < (i == 2 ? 66 : 30)) anillo = 999;
        return Math.min(mejor, anillo);
    }

    /** Altura del bloque superior del terreno, sin contar construcciones. */
    static int altura(int x, int z) {
        double r = Math.hypot(x, z), s = sector(x, z);
        int base = (int) Math.floor(s);
        double t = suave(0.38, 0.62, s - base);
        double h = relieve(base, x, z) * (1 - t) + relieve((base + 1) % 6, x, z) * t;
        double centro = ruido(x, z, 60) * 1.5;
        h = centro + (h - centro) * suave(60, 125, r);
        h *= suave(28, 44, r);
        for (int i = 0; i < 6; i++) {
            if (i == 2) continue;
            double d = distObra(i, x, z);
            double llano = i == 5 ? -3 : 1;
            h = llano + (h - llano) * suave(26, 52, d);
        }
        double c = camino(x, z);
        if (c < 12) {
            double liso = ruido(x, z, 95) * 2.5 + 1;
            // Sobre el volcán el camino sube con la ladera en vez de cortarla.
            if (volcan(x, z) == 0) h = liso + (h - liso) * suave(2.5, 12, c);
        }
        double borde = Math.pow(Math.pow(Math.abs(x), 6) + Math.pow(Math.abs(z), 6), 1 / 6.0) + ruido(x, z, 45) * 14;
        if (borde > 452) h += Math.min(95, (borde - 452) * 1.15 + Math.abs(ruido(x, z, 18)) * 9);
        return SUELO + (int) Math.round(h);
    }

    // ---------------------------------------------------------------- dónde va cada cosa

    static synchronized List<Sitio> sitios() {
        if (sitios != null) return sitios;
        List<Sitio> l = new ArrayList<>();
        l.add(new Sitio(Obra.PLAZA, 0, 0, 32, SUELO));
        Obra[] grandes = {Obra.GRAN_ARBOL, Obra.CATEDRAL, Obra.VOLCAN, Obra.CIUDADELA, Obra.ESQUELETO, Obra.ALDEA};
        for (int i = 0; i < 6; i++) l.add(new Sitio(grandes[i], centroX(i), centroZ(i), i == 0 ? 34 : i == 4 ? 66 : 44, altura(centroX(i), centroZ(i))));
        int paso = 52;
        for (int i = -8; i <= 8; i++) {
            for (int j = -8; j <= 8; j++) {
                Random r = Lienzo.azar(i, j, 5);
                int x = i * paso + r.nextInt(29) - 14, z = j * paso + r.nextInt(29) - 14;
                if (Math.max(Math.abs(x), Math.abs(z)) > 400 || Math.hypot(x, z) < 62 || camino(x, z) < 13) continue;
                boolean libre = true;
                for (int k = 0; k < 6; k++) if (distObra(k, x, z) < (k == 2 ? 76 : 62)) libre = false;
                if (!libre) continue;
                Obra[] o = switch (zona(x, z)) {
                    case BOSQUE -> new Obra[]{Obra.SANTUARIO, Obra.CAMPAMENTO, Obra.RUINA, Obra.TORRE};
                    case CEMENTERIO -> new Obra[]{Obra.TUMBAS, Obra.TUMBAS, Obra.MAUSOLEO, Obra.SANTUARIO, Obra.RUINA};
                    case CENIZA -> new Obra[]{Obra.PICOS, Obra.PICOS, Obra.TORRE, Obra.CAMPAMENTO};
                    case CIUDAD -> new Obra[]{Obra.RUINA, Obra.RUINA, Obra.RUINA, Obra.TORRE, Obra.MAUSOLEO};
                    case HUESOS -> new Obra[]{Obra.COSTILLAS, Obra.COSTILLAS, Obra.SANTUARIO, Obra.CAMPAMENTO};
                    case PANTANO -> new Obra[]{Obra.CHOZA, Obra.CHOZA, Obra.TUMBAS, Obra.SANTUARIO};
                    default -> new Obra[]{Obra.RUINA, Obra.CAMPAMENTO};
                };
                Obra obra = o[r.nextInt(o.length)];
                boolean anegado = altura(x, z) < AGUA;
                if (anegado && obra == Obra.TUMBAS) obra = Obra.CHOZA;
                l.add(new Sitio(obra, x, z, 14, Math.max(altura(x, z), AGUA + 1)));
            }
        }
        return sitios = List.copyOf(l);
    }

    static boolean cercaDeObra(int x, int z, int margen) {
        for (Sitio s : sitios()) if (Math.abs(s.x - x) < s.radio + margen && Math.abs(s.z - z) < s.radio + margen && Math.hypot(s.x - x, s.z - z) < s.radio + margen) return true;
        return false;
    }

    /** Cofres pensados para el mapa: posición y tipo. */
    public static synchronized Map<BlockPos, Cofres.Tipo> cofres() {
        if (cofres == null) {
            Map<BlockPos, Cofres.Tipo> m = new LinkedHashMap<>();
            for (Sitio s : sitios()) Obras.cofres(s, (x, y, z, tipo) -> m.put(new BlockPos(x, y, z), tipo));
            cofres = Map.copyOf(m);
        }
        return cofres;
    }

    /** Arco de la plaza: aquí se abre la puerta final. */
    /** Desde dónde se ve bien cada zona: a pie de calle, entre la plaza y su gran edificio. */
    public static BlockPos mirador(Zona zona) {
        double a = Math.toRadians(zona.ordinal() * 60), d = DIST_ZONAS - 78;
        int x = zona == Zona.CENTRO ? 0 : (int) Math.round(Math.cos(a) * d), z = zona == Zona.CENTRO ? 16 : (int) Math.round(Math.sin(a) * d);
        return new BlockPos(x, altura(x, z) + 1, z);
    }

    /** Lo que se mira desde el mirador. */
    public static BlockPos obra(Zona zona) {
        return zona == Zona.CENTRO ? puerta() : new BlockPos(centroX(zona.ordinal()), 0, centroZ(zona.ordinal()));
    }

    public static BlockPos puerta() {
        return new BlockPos(0, SUELO + 4, 0);
    }

    // ---------------------------------------------------------------- generar

    static void generar(Lienzo l) {
        for (int x = l.x0; x < l.x0 + 16; x++) for (int z = l.z0; z < l.z0 + 16; z++) columna(l, x, z);
        for (Sitio s : sitios()) if (l.toca(s.x, s.z, s.radio + 10)) Obras.construir(l, s);
        vegetacion(l);
        faroles(l);
    }

    private static void columna(Lienzo l, int x, int z) {
        Zona zona = zona(x, z);
        int h = altura(x, z);
        l.pon(x, FONDO, z, Blocks.BEDROCK);
        Block roca = switch (zona) {
            case CENIZA -> Blocks.BLACKSTONE;
            case HUESOS -> Blocks.CALCITE;
            default -> Blocks.DEEPSLATE;
        };
        for (int y = FONDO + 1; y <= h - 4; y++) {
            double a = azar(x, y, z);
            l.pon(x, y, z, a < 0.004 ? Blocks.DEEPSLATE_IRON_ORE : a < 0.011 ? Blocks.DEEPSLATE_COAL_ORE : roca);
        }
        boolean montana = h > SUELO + 30 && volcan(x, z) == 0;
        double c = camino(x, z);
        double pendiente = Math.max(Math.abs(altura(x + 1, z) - altura(x - 1, z)), Math.abs(altura(x, z + 1) - altura(x, z - 1)));
        for (int y = h - 3; y <= h; y++) {
            boolean arriba = y == h;
            Block b;
            if (montana || (pendiente >= 4 && zona != Zona.CENIZA)) b = zona == Zona.HUESOS ? Blocks.CALCITE : suelo(x, z, Blocks.DEEPSLATE, Blocks.TUFF, 0.25);
            else if (arriba && c < 2.3) b = switch (zona) {
                case HUESOS -> Blocks.POLISHED_DIORITE;
                case PANTANO -> Blocks.PACKED_MUD;
                case CENIZA -> Blocks.POLISHED_BLACKSTONE_BRICKS;
                case CIUDAD, CENTRO -> azar(x, y, z) < 0.15 ? Blocks.CRACKED_DEEPSLATE_TILES : Blocks.DEEPSLATE_TILES;
                default -> Blocks.DIRT_PATH;
            };
            else b = switch (zona) {
                case BOSQUE -> !arriba ? Blocks.DIRT : suelo(x, z, Blocks.PODZOL, Blocks.GRASS_BLOCK, 0.3);
                case CEMENTERIO -> !arriba ? Blocks.DIRT : suelo(x, z, Blocks.GRASS_BLOCK, Blocks.PODZOL, 0.18);
                case CENIZA -> arriba && Math.abs(ruido(x + 77, z, 40)) < 0.022 ? Blocks.MAGMA_BLOCK : suelo(x, z, Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, 0.35);
                case CIUDAD -> !arriba ? Blocks.DIRT : suelo(x, z, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, 0.35);
                case HUESOS -> suelo(x, z, Blocks.CALCITE, Blocks.DIORITE, 0.22);
                case PANTANO -> arriba && h > AGUA ? suelo(x, z, Blocks.MUD, Blocks.MOSS_BLOCK, 0.45) : Blocks.MUD;
                default -> Blocks.SOUL_SOIL;
            };
            l.pon(x, y, z, b);
        }
        if (zona == Zona.PANTANO && !montana) for (int y = h + 1; y <= AGUA; y++) l.pon(x, y, z, Blocks.WATER);
        double v = Math.hypot(x - centroX(2), z - centroZ(2));
        if (v < 15) for (int y = h + 1; y <= nivelLava(); y++) l.pon(x, y, z, Blocks.LAVA);
        if (montana || c < 4 || h < AGUA || (zona == Zona.CENIZA && v < 62)) return;
        double a = azar(x, 7, z);
        Block planta = switch (zona) {
            case BOSQUE -> a < 0.03 ? Blocks.FERN : a < 0.036 ? Blocks.BROWN_MUSHROOM : null;
            case CEMENTERIO -> a < 0.045 ? Blocks.GRASS : null;
            case CIUDAD -> a < 0.03 ? Blocks.GRASS : null;
            case PANTANO -> a < 0.035 ? Blocks.GRASS : null;
            default -> null;
        };
        if (planta != null) {
            Block suelo = l.chunk.getBlockState(new BlockPos(x, h, z)).getBlock();
            boolean tierra = suelo == Blocks.GRASS_BLOCK || suelo == Blocks.PODZOL || suelo == Blocks.COARSE_DIRT || suelo == Blocks.ROOTED_DIRT || suelo == Blocks.MOSS_BLOCK || suelo == Blocks.MUD;
            if (!tierra) planta = null;
        }
        if (planta != null) l.pon(x, h + 1, z, planta);
    }

    static int nivelLava() {
        return altura(centroX(2), centroZ(2)) + 5;
    }

    /** Árboles muertos, sueltos o en masa según la zona. */
    private static void vegetacion(Lienzo l) {
        int celda = 9, m = 10;
        for (int i = Math.floorDiv(l.x0 - m, celda); i <= Math.floorDiv(l.x0 + 15 + m, celda); i++) {
            for (int j = Math.floorDiv(l.z0 - m, celda); j <= Math.floorDiv(l.z0 + 15 + m, celda); j++) {
                Random r = Lienzo.azar(i, j, 11);
                int x = i * celda + r.nextInt(celda), z = j * celda + r.nextInt(celda);
                double prob = switch (zona(x, z)) {
                    case BOSQUE -> 0.62;
                    case CEMENTERIO -> 0.09;
                    case PANTANO -> 0.22;
                    case CIUDAD, CENTRO -> 0.05;
                    default -> 0;
                };
                if (r.nextDouble() > prob || camino(x, z) < 6 || cercaDeObra(x, z, 3)) continue;
                int h = altura(x, z);
                if (h > SUELO + 28 || h < AGUA - 2) continue;
                Obras.arbol(l, x, h, z, r, zona(x, z) == Zona.PANTANO);
            }
        }
    }

    /** Farolillos de alma junto a los caminos, para orientarse de noche. */
    private static void faroles(Lienzo l) {
        for (int x = l.x0; x < l.x0 + 16; x++) {
            for (int z = l.z0; z < l.z0 + 16; z++) {
                if (azar(x, 3, z) > 0.012) continue;
                double c = camino(x, z);
                if (c < 3.6 || c > 4.8 || cercaDeObra(x, z, 0)) continue;
                int h = altura(x, z);
                if (h < AGUA) continue;
                l.pon(x, h + 1, z, Blocks.POLISHED_BLACKSTONE_WALL);
                l.pon(x, h + 2, z, Blocks.DARK_OAK_FENCE);
                l.pon(x, h + 3, z, Blocks.SOUL_LANTERN);
            }
        }
    }
}
