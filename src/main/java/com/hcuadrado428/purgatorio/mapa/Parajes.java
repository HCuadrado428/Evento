package com.hcuadrado428.purgatorio.mapa;

import com.hcuadrado428.purgatorio.mapa.Mapa.Zona;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Los sitios distintos que hay dentro de cada bioma: cada uno con su relieve, su suelo y lo que crece en él.
 * Así no se ve un bioma entero con mirar un trozo.
 */
final class Parajes {
    enum Paraje {
        ARBOLEDA(Zona.BOSQUE), CLAROS(Zona.BOSQUE), RISCOS(Zona.BOSQUE), TALA(Zona.BOSQUE),
        TUMBAS(Zona.CEMENTERIO), FOSAS(Zona.CEMENTERIO), TUMULOS(Zona.CEMENTERIO), PARAMO(Zona.CEMENTERIO),
        BARRIO(Zona.CIUDAD), PARQUE(Zona.CIUDAD), DERRUMBE(Zona.CIUDAD), MERCADO(Zona.CIUDAD),
        SETAL(Zona.HONGOS), SOMBREROS(Zona.HONGOS), CORROS(Zona.HONGOS), BANCALES(Zona.HONGOS),
        CANALES(Zona.PANTANO), MANGLAR(Zona.PANTANO), TURBERA(Zona.PANTANO), LAGUNA(Zona.PANTANO),
        CRATER(Zona.ABISMO), TENTACULOS(Zona.ABISMO), ESCOMBRERA(Zona.ABISMO), GRIETAS(Zona.ABISMO),
        LAGO(Zona.HIELO), TAIGA(Zona.HIELO), GLACIAR(Zona.HIELO), VENTISQUERO(Zona.HIELO),
        CORONA(Zona.CRISTAL), TRAVERTINO(Zona.CRISTAL), BOSQUETE(Zona.CRISTAL), GEODAS(Zona.CRISTAL),
        DUNAS(Zona.HUESOS), SALAR(Zona.HUESOS), AGUJAS(Zona.HUESOS), OSAMENTA(Zona.HUESOS),
        MESAS(Zona.DESIERTO), ARENAL(Zona.DESIERTO), CANONES(Zona.DESIERTO), PEDREGAL(Zona.DESIERTO),
        CONO(Zona.CENIZA), COLUMNAS(Zona.CENIZA), QUEMADO(Zona.CENIZA), FUMAROLAS(Zona.CENIZA),
        SELVA(Zona.CARMESI), AZUL(Zona.CARMESI), RAIGAMBRE(Zona.CARMESI), BARRAL(Zona.CARMESI),
        RUINAS(Zona.CENTRO), ARBOLES_SECOS(Zona.CENTRO), TRINCHERAS(Zona.CENTRO), PEDRUSCOS(Zona.CENTRO);

        final Zona zona;

        Paraje(Zona zona) {
            this.zona = zona;
        }

        /** El primero de cada bioma ocupa el centro y los otros tres lo rodean. */
        private double dx() {
            return ordinal() % 4 == 0 ? 0 : Math.cos(angulo()) * lejos();
        }

        private double dz() {
            return ordinal() % 4 == 0 ? 0 : Math.sin(angulo()) * lejos();
        }

        private double angulo() {
            int k = ordinal() % 4;
            if (zona == Zona.CENTRO) return k * Math.PI * 2 / 3;
            return Math.atan2(zona.z, zona.x) + (k == 1 ? 1.4 : k == 2 ? -1.4 : 0);
        }

        private double lejos() {
            boolean dentro = Math.hypot(zona.x, zona.z) < 400;
            return zona == Zona.CENTRO ? 72 : ordinal() % 4 == 3 ? (dentro ? 105 : 135) : dentro ? 118 : 165;
        }
    }

    private static final Paraje[] TODOS = Paraje.values();
    private static final double[] X = new double[TODOS.length], Z = new double[TODOS.length];
    private static final int LIMITE = 960;
    private static final byte[] CUAL = new byte[4 * LIMITE * LIMITE];

    static {
        for (Paraje p : TODOS) {
            X[p.ordinal()] = p.zona.x + p.dx();
            Z[p.ordinal()] = p.zona.z + p.dz();
        }
    }

    private Parajes() {}

    static int centroX(Paraje p) {
        return (int) Math.round(X[p.ordinal()]);
    }

    static int centroZ(Paraje p) {
        return (int) Math.round(Z[p.ordinal()]);
    }

    private static double lejos(int i, double x, double z) {
        return Math.hypot(x + Mapa.ruido(x, z + 6100, 70) * 24 + Mapa.ruido(x + 40, z, 21) * 7 - X[i], z + Mapa.ruido(x + 6100, z, 70) * 24 + Mapa.ruido(x, z + 40, 21) * 7 - Z[i]);
    }

    static Paraje de(Zona q, int x, int z) {
        int base = q.ordinal() * 4, mejor = base;
        double d = 1e9;
        for (int k = 0; k < 4; k++) {
            double v = lejos(base + k, x, z) + Mapa.ruido(x + k * 613, z, 18) * 13 + Mapa.ruido(x, z + k * 613, 6) * 6;
            if (v < d) {
                d = v;
                mejor = base + k;
            }
        }
        return TODOS[mejor];
    }

    static Paraje de(int x, int z) {
        if (x < -LIMITE || x >= LIMITE || z < -LIMITE || z >= LIMITE) return de(Mapa.zona(x, z), x, z);
        int i = (x + LIMITE) * 2 * LIMITE + z + LIMITE;
        if (CUAL[i] == 0) CUAL[i] = (byte) (de(Mapa.zona(x, z), x, z).ordinal() + 1);
        return TODOS[CUAL[i] - 1];
    }

    /** Relieve de una zona en un punto, con sus parajes fundidos unos en otros. */
    static double relieve(Zona q, double x, double z) {
        int base = q.ordinal() * 4;
        double[] d = new double[4];
        double cerca = 1e9, h = 0, suma = 0;
        for (int k = 0; k < 4; k++) cerca = Math.min(cerca, d[k] = lejos(base + k, x, z));
        for (int k = 0; k < 4; k++) {
            double p = 1 - (d[k] - cerca) / 44;
            if (p <= 0) continue;
            p *= p;
            h += relieve(TODOS[base + k], x, z) * p;
            suma += p;
        }
        return h / suma;
    }

    /** Altura de cada paraje, contada desde {@link Mapa#SUELO}. */
    private static double relieve(Paraje p, double x, double z) {
        double e = Mapa.ruido(x, z + 7000, 170), g = Mapa.ruido(x, z, 95), m = Mapa.ruido(x + 500, z, 38);
        return switch (p) {
            case ARBOLEDA -> 6 + e * 5 + g * 4 + m * 1.2;
            case CLAROS -> 5 + e * 3 + g * 6;
            case RISCOS -> 6 + g * 4 + escalon(x, z, 58, 9, 1) + escalon(x + 77, z, 40, 6, 2);
            case TALA -> 6 + g * 6 + m * 2;

            case TUMBAS -> 4 + e * 3 + g * 4;
            case FOSAS -> 4 + g * 2.5 - zanjas(x, z, 34, 10, 3.6, 1);
            case TUMULOS -> 3 + g * 2 + bultos(x, z, 36, 13, 7, 2);
            case PARAMO -> 7 + e * 6 + g * 6;

            case BARRIO -> 1.5 + g * 1.2;
            case PARQUE -> 2 + g * 3 + m * 2;
            case DERRUMBE -> 2 + g * 2 + bultos(x, z, 25, 10, 6, 3);
            case MERCADO -> 1.5 + g;

            case SETAL -> 5 + e * 5 + g * 4;
            case SOMBREROS -> 4 + e * 3 + g * 2;
            case CORROS -> 7 + g * 3 - bultos(x, z, 52, 21, 6, 4);
            case BANCALES -> bancal(9 + e * 7 + g * 8, 3.6, x, z);

            // Islas y canales de dos bloques de fondo, con una loma seca para la entrada a las cuevas.
            case CANALES -> -6 + Mapa.suave(-0.2, 0.12, g * 0.45 + m * 0.55) * 5.6 + Math.max(0, e) * 1.5 + loma(x, z);
            case MANGLAR -> -5.4 + Mapa.suave(-0.35, 0.05, m) * 3.6 + loma(x, z);
            case TURBERA -> -1 + g * 1.6 + bultos(x, z, 30, 13, 5, 5) + loma(x, z);
            case LAGUNA -> -7 + Math.max(bultos(x, z, 58, 24, 7, 6), 4 * Mapa.suave(0.42, 0.7, g)) + loma(x, z);

            case CRATER -> 7 + g;
            case TENTACULOS -> 7 + e * 3 + g * 5 + m * 1.5;
            case ESCOMBRERA -> 7 + g * 3 + bultos(x, z, 40, 15, 5, 7);
            case GRIETAS -> 9 + g * 4 + escalon(x, z, 48, 7, 3);

            case LAGO -> 5 * Mapa.suave(66, 120, Mapa.lejos(Zona.HIELO, x, z) + g * 26) * (1 + g * 0.6);
            case TAIGA -> 8 + e * 6 + g * 6 + m * 1.6;
            case GLACIAR -> 8 + g * 3 + escalon(x, z, 66, 11, 4) + escalon(x, z + 99, 34, 4, 5);
            case VENTISQUERO -> 7 + e * 3 + g * 4 + 2.6 * Math.sin((x * 0.86 - z * 0.5) / 9 + g * 2.4);

            case CORONA -> 4 + e * 3 + g * 4;
            case TRAVERTINO -> bancal(9 + e * 8 + g * 6, 2.8, x, z);
            case BOSQUETE -> 6 + e * 5 + g * 6 + m;
            case GEODAS -> 8 + g * 3 - bultos(x, z, 56, 20, 7, 8) + 0.6 * m;

            case DUNAS -> 6 + e * 3 + 5.5 * Math.sin((x * 0.55 + z * 0.83) / 13 + g * 1.6);
            case SALAR -> 0.6 + m * 0.5;
            case AGUJAS -> 6 + g * 4 + escalon(x, z, 44, 8, 6) + escalon(x + 50, z, 27, 5, 7);
            case OSAMENTA -> 5 + e * 4 + g * 5;

            case MESAS -> 2 + m * 1.2 + Mapa.mesa(x, z);
            case ARENAL -> 5 + e * 3 + 5 * Math.sin((x * 0.9 + z * 0.3) / 14 + g * 1.8) + m;
            case CANONES -> 3 + m + Mapa.mesa(x, z) * 1.25;
            case PEDREGAL -> 4 + g * 4 + bultos(x, z, 38, 14, 7, 9);

            case CONO -> 6 + g * 4 + e * 3;
            case COLUMNAS -> 5 + g * 4 + Mapa.columnata(x, z);
            case QUEMADO -> 6 + g * 6 + e * 4 + m * 1.5;
            case FUMAROLAS -> 3 + g * 2 + bultos(x, z, 38, 11, 6, 10);

            case SELVA -> 7 + e * 5 + g * 4;
            case AZUL -> 6 + g * 4 + bultos(x, z, 44, 17, 6, 11);
            case RAIGAMBRE -> 6 + e * 5 + g * 3 - 4 * (1 - Mapa.suave(3, 12, Math.abs(Mapa.ruido(x, z + 5000, 75)) * 60));
            case BARRAL -> 5 + g * 3 + escalon(x, z, 50, 7, 8);

            case RUINAS -> 2 + g * 2 + m;
            case ARBOLES_SECOS -> 3 + g * 3 + m * 1.6;
            case TRINCHERAS -> 3 + g * 2 - zanjas(x, z, 30, 9, 3.2, 12);
            case PEDRUSCOS -> 2 + g * 2 + bultos(x, z, 34, 12, 6, 13);
        };
    }

    private static double loma(double x, double z) {
        return 14 * (1 - Mapa.suave(12, 42, Math.hypot(x - Mapa.LOMA_X, z - Mapa.LOMA_Z)));
    }

    /** Cortado de roca: pared en unos trechos y cuesta en otros, para que siempre haya por dónde subir. */
    private static double escalon(double x, double z, double escala, double alto, int sal) {
        double v = Mapa.ruido(x + sal * 1700, z, escala) * 0.78 + Mapa.ruido(x, z + sal * 1700, escala / 3) * 0.22;
        return alto * Mapa.suave(0.08, 0.08 + 0.05 + 0.42 * Mapa.suave(0.02, 0.32, Mapa.ruido(x + sal * 900, z + 3000, 62)), v);
    }

    /** Laderas en bancales, que se suben andando por donde la contrahuella se tumba. */
    private static double bancal(double h, double paso, double x, double z) {
        double n = Math.floor(h / paso), f = h / paso - n, cuesta = 0.1 + 0.7 * Mapa.suave(-0.05, 0.3, Mapa.ruido(x + 8100, z, 44));
        return paso * (n + Mapa.suave(1 - cuesta, 1, f));
    }

    /** Montículos repartidos sin orden, de tamaños distintos. */
    static double bultos(double x, double z, int celda, double radio, double alto, int sal) {
        double mejor = 0;
        int ci = (int) Math.floor(x / celda), cj = (int) Math.floor(z / celda);
        for (int i = ci - 1; i <= ci + 1; i++) for (int j = cj - 1; j <= cj + 1; j++) {
            double tam = 0.55 + 0.45 * Mapa.azar(i, sal, j);
            if (Mapa.azar(j, sal + 40, i) < 0.22) continue;
            double d = Math.hypot(x - bultoX(i, j, celda, sal), z - bultoZ(i, j, celda, sal)) + Mapa.ruido(x + sal * 60, z, 13) * 2.2;
            mejor = Math.max(mejor, alto * tam * (1 - Mapa.suave(0.18, 1, d / (radio * tam))));
        }
        return mejor;
    }

    static double bultoX(int i, int j, int celda, int sal) {
        return (i + 0.15 + 0.7 * Mapa.azar(i, sal + 80, j)) * celda;
    }

    static double bultoZ(int i, int j, int celda, int sal) {
        return (j + 0.15 + 0.7 * Mapa.azar(i, sal + 120, j)) * celda;
    }

    /** Zanjas de tres bloques de hondo con una rampa en cada punta. */
    private static double zanjas(double x, double z, int celda, double largo, double hondo, int sal) {
        double mejor = 0;
        int ci = (int) Math.floor(x / celda), cj = (int) Math.floor(z / celda);
        for (int i = ci - 1; i <= ci + 1; i++) for (int j = cj - 1; j <= cj + 1; j++) {
            if (Mapa.azar(j, sal + 40, i) < 0.15) continue;
            double a = Mapa.azar(i, sal + 7, j) * Math.PI, ox = x - bultoX(i, j, celda, sal), oz = z - bultoZ(i, j, celda, sal);
            double u = Math.abs(ox * Math.cos(a) + oz * Math.sin(a)), v = Math.abs(oz * Math.cos(a) - ox * Math.sin(a) + Math.sin(u * 0.4) * 0.8);
            mejor = Math.max(mejor, hondo * (1 - Mapa.suave(largo - 5, largo, u)) * (1 - Mapa.suave(1.9, 3, v)));
        }
        return mejor;
    }

    /** Suelo y manchas de cada paraje, y qué parte cubren las manchas. {@code null} para el de su bioma. */
    static Block[] suelo(Paraje p) {
        return switch (p) {
            case CLAROS -> b(Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK);
            case RISCOS -> b(Blocks.PODZOL, Blocks.COARSE_DIRT);
            case TALA -> b(Blocks.COARSE_DIRT, Blocks.PODZOL);
            case FOSAS -> b(Blocks.COARSE_DIRT, Blocks.SOUL_SOIL);
            case TUMULOS -> b(Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK);
            case PARAMO -> b(Blocks.PODZOL, Blocks.GRASS_BLOCK);
            case PARQUE -> b(Blocks.GRASS_BLOCK, Blocks.PODZOL);
            case DERRUMBE -> b(Blocks.GRAVEL, Blocks.COBBLED_DEEPSLATE);
            case MERCADO -> b(Blocks.STONE_BRICKS, Blocks.GRAVEL);
            case SOMBREROS -> b(Blocks.PODZOL, Blocks.MYCELIUM);
            case CORROS -> b(Blocks.MYCELIUM, Blocks.MOSS_BLOCK);
            case BANCALES -> b(Blocks.MYCELIUM, Blocks.ROOTED_DIRT);
            case TURBERA -> b(Blocks.PACKED_MUD, Blocks.PODZOL);
            case TENTACULOS -> b(Blocks.TUFF, Blocks.SCULK);
            case ESCOMBRERA -> b(Blocks.COBBLED_DEEPSLATE, Blocks.GRAVEL);
            case GRIETAS -> b(Blocks.DEEPSLATE, Blocks.TUFF);
            case TAIGA -> b(Blocks.SNOW_BLOCK, Blocks.PODZOL);
            case GLACIAR -> b(Blocks.SNOW_BLOCK, Blocks.PACKED_ICE);
            case VENTISQUERO -> b(Blocks.SNOW_BLOCK, Blocks.GRAVEL);
            case TRAVERTINO -> b(Blocks.SMOOTH_QUARTZ, Blocks.CALCITE);
            case GEODAS -> b(Blocks.SMOOTH_BASALT, Blocks.CALCITE);
            case BOSQUETE -> b(Blocks.TUFF, Blocks.CALCITE);
            case SALAR -> b(Blocks.WHITE_CONCRETE_POWDER, Blocks.CALCITE);
            case AGUJAS -> b(Blocks.DRIPSTONE_BLOCK, Blocks.CALCITE);
            case OSAMENTA -> b(Blocks.SOUL_SAND, Blocks.CALCITE);
            case ARENAL -> b(Blocks.RED_SAND, Blocks.RED_SAND);
            case PEDREGAL -> b(Blocks.TERRACOTTA, Blocks.RED_SAND);
            case QUEMADO -> b(Blocks.COARSE_DIRT, Blocks.BLACKSTONE);
            case FUMAROLAS -> b(Blocks.TUFF, Blocks.BLACKSTONE);
            case AZUL -> b(Blocks.WARPED_NYLIUM, Blocks.WARPED_WART_BLOCK);
            case BARRAL -> b(Blocks.NETHERRACK, Blocks.CRIMSON_NYLIUM);
            case RUINAS -> b(Blocks.SOUL_SOIL, Blocks.GRAVEL);
            case ARBOLES_SECOS -> b(Blocks.PODZOL, Blocks.SOUL_SOIL);
            case PEDRUSCOS -> b(Blocks.COARSE_DIRT, Blocks.SOUL_SOIL);
            default -> null;
        };
    }

    /** Parte del suelo que cubren las manchas. */
    static double manchas(Paraje p) {
        return switch (p) {
            case TAIGA, VENTISQUERO -> 0.12;
            case SALAR, TRAVERTINO, AZUL -> 0.15;
            case TENTACULOS -> 0.2;
            default -> 0.28;
        };
    }

    private static Block[] b(Block a, Block c) {
        return new Block[]{a, c};
    }

    /** Lo tupido que está cada paraje: de 0, vacío, a 0.7. */
    static double espesura(Paraje p) {
        return switch (p) {
            case ARBOLEDA -> 0.52;
            case MANGLAR, SELVA -> 0.46;
            case TAIGA -> 0.44;
            case BOSQUETE, SETAL -> 0.34;
            case RISCOS, RAIGAMBRE, QUEMADO, AZUL -> 0.28;
            case ARBOLES_SECOS, PARQUE, TENTACULOS, AGUJAS -> 0.24;
            case CANALES, CORONA, OSAMENTA, TALA, PEDREGAL -> 0.18;
            case CLAROS, PARAMO, BANCALES, GEODAS, GRIETAS, CONO, BARRAL, FUMAROLAS, TURBERA, GLACIAR, PEDRUSCOS, MESAS -> 0.14;
            case CORROS, SOMBREROS, DUNAS, CANONES, ARENAL, VENTISQUERO, TUMULOS -> 0.10;
            case LAGUNA, TRAVERTINO, DERRUMBE, ESCOMBRERA, COLUMNAS, RUINAS -> 0.07;
            default -> 0.05;
        };
    }
}
