package com.hcuadrado428.purgatorio.mapa;

import com.hcuadrado428.purgatorio.mapa.Cuevas.Caverna;
import com.hcuadrado428.purgatorio.mapa.Mapa.Zona;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

/**
 * Lo que hace que en cada zona se pelee de una manera: coberturas, alturas y pasos. Dos normas para todas:
 * siempre hay una cobertura a pocos pasos, y nada está cerrado, se entra y se sale por varios lados.
 */
final class Frentes {
    private static final Block[] MURO = {Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.COBBLESTONE};
    private static final Block[] NEGRO = {Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS};
    private static final Block[] CASA = {Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS};
    private static final Block[] HIELO = {Blocks.PACKED_ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE};
    private static final Block[] TABLA = {Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS};
    private static final BlockState FAROL = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
    /** Lado de una manzana de la ciudad, calle incluida, y hasta dónde llega el barrio. */
    private static final int MANZANA = 27, BARRIO = 150;

    private Frentes() {}

    static void construir(Lienzo l) {
        if (cerca(l, Zona.CENTRO, 130)) centro(l);
        if (cerca(l, Zona.ABISMO, 240)) abismo(l);
        if (cerca(l, Zona.HIELO, 100)) lago(l);
        if (cerca(l, Zona.CRISTAL, 230)) cristal(l);
        if (cerca(l, Zona.CIUDAD, BARRIO + 20)) ciudad(l);
        parcelas(l);
        rejilla(l, 72, 26, 2, Frentes::hongos);
        rejilla(l, 64, 34, 3, Frentes::pasarelas);
        rejilla(l, 60, 32, 4, Frentes::puente);
        rejilla(l, 70, 22, 5, Frentes::costillar);
        rejilla(l, 21, 16, 6, Frentes::raices);
        rejilla(l, 30, 12, 7, Frentes::parapeto);
    }

    private interface Pieza {
        void en(Lienzo l, Zona q, int x, int z, Random r);
    }

    /** Llama a la pieza en puntos repartidos de cualquier zona; cada una mira si la suya es esa. */
    private static void rejilla(Lienzo l, int paso, int radio, int sal, Pieza p) {
        for (int i = Math.floorDiv(l.x0 - radio, paso); i <= Math.floorDiv(l.x0 + 15 + radio, paso); i++) for (int j = Math.floorDiv(l.z0 - radio, paso); j <= Math.floorDiv(l.z0 + 15 + radio, paso); j++) {
            Random r = Lienzo.azar(i, j, 400 + sal);
            int x = i * paso + r.nextInt(paso * 2 / 3), z = j * paso + r.nextInt(paso * 2 / 3);
            if (Math.max(Math.abs(x), Math.abs(z)) < Mapa.LADO / 2 - 30) p.en(l, Mapa.zona(x, z), x, z, r);
        }
    }

    private static boolean cerca(Lienzo l, Zona q, int radio) {
        return l.toca(q.x, q.z, radio);
    }

    /** Sin camino, edificio, boca de cueva ni cofre en ese radio. */
    private static boolean libre(int x, int z, int radio) {
        return Mapa.camino(x, z) > radio + 3 && !Mapa.cercaDeObra(x, z, radio) && !Cuevas.cercaDeBoca(x, z, radio) && !Flora.cercaDeCofre(x, z);
    }

    /** Dónde no debe crecer nada porque ya lo ocupa una pieza de estas. */
    static boolean ocupado(Zona q, int x, int z) {
        return q == Zona.CIUDAD && Mapa.lejos(q, x, z) < BARRIO + 10 || q == Zona.HIELO && Mapa.lejos(q, x, z) < 96;
    }

    /** Muro que sigue el terreno. De cada tres trozos, uno es bajo para poder disparar por encima. */
    private static void muro(Lienzo l, double ax, double az, double bx, double bz, int alto, double grosor, Block... m) {
        int pasos = Math.max(1, (int) (Math.hypot(bx - ax, bz - az) * 1.5));
        for (int i = 0; i <= pasos; i++) {
            double t = (double) i / pasos;
            int x = (int) Math.floor(ax + (bx - ax) * t), z = (int) Math.floor(az + (bz - az) * t);
            if (Mapa.camino(x, z) < 4 || Mapa.altura(x, z) < Mapa.AGUA - 1 || Mapa.rio(x, z) < 4) continue;
            int n = Math.floorMod(x + z, 9) < 3 ? 1 : alto - (Mapa.azar(x, 31, z) < 0.25 ? 1 : 0), g = (int) Math.ceil(grosor) - 1;
            for (int dx = 0; dx <= g; dx++) for (int dz = 0; dz <= g; dz++) {
                int h = Mapa.altura(x + dx, z + dz);
                for (int k = 0; k <= n; k++) l.pon(x + dx, h + k, z + dz, Mapa.elige(x + dx, h + k, z + dz, m));
            }
        }
    }

    private static void farola(Lienzo l, int x, int z, Block poste, Block luz) {
        if (!l.dentro(x, z)) return;
        int h = Mapa.altura(x, z);
        l.caja(x, h + 1, z, x, h + 2, z, poste);
        l.pon(x, h + 3, z, luz);
    }

    // ---------------------------------------------------------------- superficie

    /** Alrededor de la plaza, anillos rotos de muro con ocho aperturas. */
    private static void centro(Lienzo l) {
        for (int n = 0; n < 3; n++) {
            double r = 46 + n * 24;
            for (int i = 0; i < 16; i++) {
                if (Mapa.azar(n, 5, i) < 0.3) continue;
                double a = (i + n * 0.5) * Math.PI / 8 + 0.08, b = a + 9 / r;
                double ax = Math.cos(a) * r, az = Math.sin(a) * r, bx = Math.cos(b) * r, bz = Math.sin(b) * r;
                if (!libre((int) ax, (int) az, 4) || !libre((int) bx, (int) bz, 4) || Mapa.zona((int) ax, (int) az) != Zona.CENTRO) continue;
                muro(l, ax, az, bx, bz, 2 + (i + n) % 2, 1, NEGRO);
            }
        }
    }

    /** Coliseo: gradas con parapeto en el borde, rampas alumbradas y obeliscos para cubrirse a media grada. */
    private static void abismo(Lienzo l) {
        Zona q = Zona.ABISMO;
        for (int x = l.x0; x < l.x0 + 16; x++) for (int z = l.z0; z < l.z0 + 16; z++) {
            if (Mapa.zona(x, z) != q) continue;
            double d = Mapa.distGradas(x, z);
            for (int n = 0; n < 5; n++) {
                double r = Mapa.GRADA + n * Mapa.ENTRE_GRADAS;
                if (d < r + 1.2 || d > r + 2.3) continue;
                double a = Math.atan2(z - q.z, x - q.x) * r;
                if (Mapa.rampa(n, x, z) || Math.floorMod((int) a, 15) < 6 || !libre(x, z, 2)) continue;
                int h = Mapa.altura(x, z);
                l.caja(x, h + 1, z, x, h + (Math.floorMod((int) a, 15) > 11 ? 2 : 1), z, Blocks.POLISHED_DEEPSLATE);
            }
        }
        // El fondo del foso: dos círculos de muros, con el centro despejado para bajar a la cueva.
        for (int n = 0; n < 2; n++) for (int k = 0; k < 6 + n * 3; k++) {
            double r = 46 + n * 20, a = (k + n * 0.4) * Math.PI * 2 / (6 + n * 3), b = a + 7 / r;
            double ax = q.x + Math.cos(a) * r, az = q.z + Math.sin(a) * r;
            if (l.toca((int) ax, (int) az, 10) && libre((int) ax, (int) az, 3)) muro(l, ax, az, q.x + Math.cos(b) * r, q.z + Math.sin(b) * r, 3, 2, Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE, Blocks.SCULK);
        }
        for (int n = 0; n < 5; n++) {
            double r = Mapa.GRADA + n * Mapa.ENTRE_GRADAS;
            for (int k = 0; k < 6; k++) for (int lado = -1; lado <= 1; lado += 2) {
                double a = (k - (n % 2) * 0.5) * Math.PI / 3 + lado * 8 / r;
                int x = (int) Math.round(q.x + Math.cos(a) * (r + 4)), z = (int) Math.round(q.z + Math.sin(a) * (r + 4));
                if (Mapa.zona(x, z) == q && libre(x, z, 0)) farola(l, x, z, Blocks.POLISHED_DEEPSLATE_WALL, Blocks.SEA_LANTERN);
            }
            int cuantos = 14 + n * 6;
            for (int k = 0; k < cuantos; k++) {
                double a = (k + 0.3 + n * 0.37) * Math.PI * 2 / cuantos, m = r + 15 + (Mapa.azar(n, 9, k) - 0.5) * 9;
                int x = (int) Math.round(q.x + Math.cos(a) * m), z = (int) Math.round(q.z + Math.sin(a) * m);
                if (!l.toca(x, z, 8) || Mapa.zona(x, z) != q || !libre(x, z, 4)) continue;
                int h = Mapa.altura(x, z);
                if (k % 5 == 4) Flora.tentaculo(l, x, h, z, 7, Lienzo.azar(x, z, 3));
                else l.caja(x - 1, h - 1, z - 1, x + (k % 2), h + 2 + k % 3, z + 1, k % 3 == 0 ? Blocks.CHISELED_DEEPSLATE : Blocks.POLISHED_DEEPSLATE);
            }
        }
    }

    /** Lago helado despejado con témpanos en tres círculos; entre uno y otro nunca hay más de doce pasos. */
    private static void lago(Lienzo l) {
        Zona q = Zona.HIELO;
        for (int n = 0; n < 4; n++) {
            double r = 28 + n * 18;
            int cuantos = 6 + n * 4;
            for (int k = 0; k < cuantos; k++) {
                if (Mapa.azar(k, 12, n) < 0.12) continue;
                double a = (k + n * 0.43) * Math.PI * 2 / cuantos, giro = a + Math.PI / 2 + (Mapa.azar(n, 13, k) - 0.5) * 1.2;
                double x = q.x + Math.cos(a) * r, z = q.z + Math.sin(a) * r, largo = 2.5 + Mapa.azar(k, 14, n) * 2.5;
                if (!l.toca((int) x, (int) z, 9) || !libre((int) x, (int) z, 3)) continue;
                muro(l, x - Math.cos(giro) * largo, z - Math.sin(giro) * largo, x + Math.cos(giro) * largo, z + Math.sin(giro) * largo, 2 + k % 2, 2, HIELO);
            }
        }
    }

    /** Diez filas de cristales que salen del centro: pasillos anchos con huecos para cruzar de uno a otro. */
    private static void cristal(Lienzo l) {
        Zona q = Zona.CRISTAL;
        for (int k = 0; k < 10; k++) for (int n = 0; n < 24; n++) {
            double r = 38 + n * 8, a = k * Math.PI / 5 + Math.sin(r / 55) * 0.16;
            // Las filas se abren al alejarse: a partir de cierto punto empieza otra en medio.
            for (int s = 0; s < (r > 115 ? 2 : 1); s++) {
                double b = a + s * Math.PI / 10;
                int x = (int) Math.round(q.x + Math.cos(b) * r), z = (int) Math.round(q.z + Math.sin(b) * r);
                if ((n + k + s) % 4 == 3 || !l.toca(x, z, 12) || Mapa.zona(x, z) != q || !libre(x, z, 4)) continue;
                int h = Mapa.altura(x, z);
                Random m = Lienzo.azar(x, z, 5);
                Flora.roca(l, x, h, z, 2.5, Blocks.SMOOTH_BASALT, Blocks.AMETHYST_BLOCK, Blocks.SMOOTH_BASALT);
                for (int c = 0; c < 3; c++) {
                    double g = m.nextDouble() * 6.28, alto = 5 + m.nextInt(6);
                    Flora.cristal(l, x + 0.5, h - 1, z + 0.5, x + 0.5 + Math.cos(g) * alto * 0.3, h + alto, z + 0.5 + Math.sin(g) * alto * 0.3, 1.2);
                }
            }
        }
    }

    static boolean calle(int x, int z) {
        double d = Mapa.lejos(Zona.CIUDAD, x, z);
        if (d > BARRIO || d < 20) return d < 24;
        int a = Math.floorMod(x - Zona.CIUDAD.x + 3, MANZANA), b = Math.floorMod(z - Zona.CIUDAD.z + 3, MANZANA);
        return a < 7 || b < 7;
    }

    private static void ciudad(Lienzo l) {
        Zona q = Zona.CIUDAD;
        int n = BARRIO / MANZANA + 1;
        for (int i = -n; i < n; i++) for (int j = -n; j < n; j++) {
            int x = q.x + i * MANZANA + 17 - MANZANA / 2 + 13, z = q.z + j * MANZANA + 17 - MANZANA / 2 + 13;
            double d = Mapa.lejos(q, x, z);
            if (!l.toca(x, z, 11) || d > BARRIO - 6 || Mapa.zona(x, z) != q || Mapa.cercaDeObra(x, z, 3) || Mapa.camino(x, z) < 12 || Cuevas.cercaDeBoca(x, z, 11)) continue;
            Random r = Lienzo.azar(x, z, 41);
            // Una de cada cuatro manzanas es un solar con escombros, para que haya claros.
            if (r.nextInt(4) == 0) {
                for (int k = 0; k < 4; k++) Flora.escombro(l, x + (k % 2) * 9 - 7, z + (k / 2) * 9 - 6, r);
            } else casa(l, x, Mapa.altura(x, z), z, r);
            farola(l, x - 10, z - 10, Blocks.POLISHED_DEEPSLATE_WALL, Blocks.LANTERN);
        }
    }

    /** Casa de dos pisos con una puerta en cada lado y escalera interior: nadie puede atrincherarse en ella. */
    private static void casa(Lienzo l, int cx, int y, int cz, Random r) {
        int a = 6 + r.nextInt(2), b = 5 + r.nextInt(3);
        double g = r.nextDouble() * 6;
        l.solar(cx - a, cz - b, cx + a, cz + b, y, 11, Blocks.DEEPSLATE_TILES);
        for (int x = cx - a; x <= cx + a; x++) for (int z = cz - b; z <= cz + b; z++) {
            boolean ex = Math.abs(x - cx) == a, ez = Math.abs(z - cz) == b;
            if (ex || ez) {
                int alto = ex && ez ? 9 : (int) Math.round(7.2 + Math.sin(Math.atan2(z - cz, x - cx) * 2 + g) * 1.9), p = ex ? z - cz : x - cx;
                boolean esquina = ex && ez;
                for (int k = 1; k <= alto; k++) {
                    boolean puerta = !esquina && Math.abs(p) <= 1 && k <= 3, ventana = !esquina && Math.floorMod(p, 4) == 0 && Math.abs(p) > 2 && (k == 2 || k == 7) || !esquina && p == 0 && k == 7;
                    if (!puerta && !ventana) l.pon(x, y + k, z, esquina ? Blocks.POLISHED_DEEPSLATE : Mapa.elige(x, k, z, CASA));
                }
            } else if (Math.sin((x - cx) * 0.55 + g) + Math.cos((z - cz) * 0.5 + g) > -0.9) l.pon(x, y + 5, z, Mapa.elige(x, 5, z, TABLA));
        }
        // Tabique para cubrirse dentro, y la escalera de peldaños al piso de arriba.
        l.caja(cx - 2, y + 1, cz + 1, cx - 2, y + 2, cz + 3, Blocks.POLISHED_DEEPSLATE);
        for (int k = 1; k <= 5; k++) {
            int x = cx + a - 1 - k + 0;
            l.caja(x, y + 1, cz - b + 1, x, y + 8, cz - b + 2, Blocks.AIR);
            l.caja(x, y + 1, cz - b + 1, x, y + k, cz - b + 2, Blocks.DEEPSLATE_TILES);
        }
        l.caja(cx + a - 7, y + 5, cz - b + 1, cx + a - 7, y + 5, cz - b + 3, Blocks.SPRUCE_PLANKS);
        l.pon(cx, y + 5, cz, Blocks.SPRUCE_PLANKS);
        l.pon(cx, y + 4, cz, FAROL);
    }

    /** Parcelas en cuadrícula con muros bajos y un paso en cada lado. */
    private static void parcelas(Lienzo l) {
        int px = 27, pz = 21;
        for (int i = Math.floorDiv(l.x0 - 12, px); i <= Math.floorDiv(l.x0 + 28, px); i++) for (int j = Math.floorDiv(l.z0 - 10, pz); j <= Math.floorDiv(l.z0 + 26, pz); j++) {
            int x = i * px + 13, z = j * pz + 10;
            if (Mapa.zona(x - 12, z - 9) != Zona.CEMENTERIO || Mapa.zona(x + 12, z + 9) != Zona.CEMENTERIO || Mapa.zona(x + 12, z - 9) != Zona.CEMENTERIO || Mapa.zona(x - 12, z + 9) != Zona.CEMENTERIO
                    || Mapa.cercaDeObra(x, z, 10) || Mapa.camino(x, z) < 6 || Cuevas.cercaDeBoca(x, z, 13)) continue;
            Random r = Lienzo.azar(i, j, 51);
            int que = r.nextInt(10);
            if (que == 0) continue;
            for (int lado = -1; lado <= 1; lado += 2) {
                for (int s = -1; s <= 1; s += 2) {
                    muro(l, x + s * 3, z + lado * 7, x + s * 10, z + lado * 7, 2, 1, MURO);
                    muro(l, x + lado * 10, z + s * 3, x + lado * 10, z + s * 7, 2, 1, MURO);
                }
            }
            if (que < 7) for (int a = -7; a <= 7; a += 5) for (int b = -4; b <= 4; b += 4) Flora.lapida(l, x + a, z + b, r);
            else if (que == 7) {
                l.caja(x - 2, Mapa.altura(x, z), z - 1, x + 2, Mapa.altura(x, z) + 1, z + 1, Blocks.POLISHED_DEEPSLATE);
                l.caja(x, Mapa.altura(x, z) + 2, z, x, Mapa.altura(x, z) + 5, z, Blocks.STONE_BRICKS);
                l.caja(x - 1, Mapa.altura(x, z) + 4, z, x + 1, Mapa.altura(x, z) + 4, z, Blocks.STONE_BRICKS);
            } else if (!Flora.cercaDeCofre(x, z)) Flora.arbol(l, x, Mapa.altura(x, z), z, r, Blocks.DARK_OAK_LOG, null);
            if ((i + j) % 2 == 0) farola(l, x + 10, z + 7, Blocks.STONE_BRICK_WALL, Blocks.SOUL_LANTERN);
        }
    }

    /** Plataformas de setas a la misma altura que se tocan entre sí, con dos subidas en espiral. */
    private static void hongos(Lienzo l, Zona q, int x, int z, Random r) {
        if (q != Zona.HONGOS || !libre(x, z, 14)) return;
        int h = Mapa.altura(x, z), alto = 7 + r.nextInt(3), y = h + alto;
        double giro = r.nextDouble() * 6;
        plataforma(l, x, z, y, 7, r);
        for (int i = 0; i < 3; i++) {
            double a = giro + i * 2.094;
            plataforma(l, x + (int) Math.round(Math.cos(a) * 11.5), z + (int) Math.round(Math.sin(a) * 11.5), y + (i == 0 ? 1 : 0), 5, r);
        }
        for (int s = 0; s < 2; s++) espiral(l, x, z, y, 3.6, giro + 1.05 + s * Math.PI);
    }

    /** Sombrero plano con el pie en el suelo y algún tocón arriba para cubrirse. */
    private static void plataforma(Lienzo l, int x, int z, int y, int radio, Random r) {
        for (int k = Mapa.altura(x, z) - 1; k < y; k++) l.disco(x, k, z, radio > 6 ? 2 : 1.2, Blocks.MUSHROOM_STEM);
        l.disco(x, y, z, radio + 0.4, Blocks.BROWN_MUSHROOM_BLOCK);
        l.disco(x, y - 1, z, radio - 2, Blocks.BROWN_MUSHROOM_BLOCK);
        for (int k = 0; k < 3; k++) l.pon(x + (int) Math.round(Math.cos(k * 2.1) * (radio - 3)), y - 2, z + (int) Math.round(Math.sin(k * 2.1) * (radio - 3)), Blocks.SHROOMLIGHT);
        for (int k = 0; k < radio / 2; k++) {
            double a = r.nextDouble() * 6.28;
            int px = x + (int) Math.round(Math.cos(a) * (radio - 2)), pz = z + (int) Math.round(Math.sin(a) * (radio - 2));
            l.caja(px, y + 1, pz, px + 1, y + 1 + k % 2, pz, Blocks.RED_MUSHROOM_BLOCK);
        }
    }

    /** Peldaños alrededor de un pie, de uno en uno, hasta salir por encima de la plataforma. */
    private static void espiral(Lienzo l, int x, int z, int y, double radio, double giro) {
        int abajo = Mapa.altura(x, z);
        for (int k = 0; y - k >= abajo - 2; k++) {
            double a = giro - k * 0.52;
            for (double n = radio - 0.8; n <= radio + 1.3; n += 0.5) for (double b = -0.28; b <= 0.28; b += 0.14) {
                int px = (int) Math.round(x + Math.cos(a + b) * n), pz = (int) Math.round(z + Math.sin(a + b) * n);
                if (!l.dentro(px, pz) || y - k <= Mapa.altura(px, pz) - 1) continue;
                l.caja(px, y - k + 1, pz, px, Math.max(y - k + 3, k < 5 ? y : 0), pz, Blocks.AIR);
                l.pon(px, y - k, pz, k == 0 ? Blocks.BROWN_MUSHROOM_BLOCK : Blocks.MUSHROOM_STEM);
            }
        }
    }

    /** Pasarelas de tres de ancho sobre el agua, con antepechos a trozos y faroles. */
    private static void pasarelas(Lienzo l, Zona q, int x, int z, Random r) {
        if (q != Zona.PANTANO) return;
        for (int s = 0; s < 2; s++) {
            double a = s * Math.PI / 2 + (r.nextDouble() - 0.5) * 0.6;
            for (int d = -32; d <= 32; d++) for (int w = -1; w <= 1; w++) {
                int px = (int) Math.round(x + Math.cos(a) * d - Math.sin(a) * w), pz = (int) Math.round(z + Math.sin(a) * d + Math.cos(a) * w);
                if (!l.dentro(px, pz) || Mapa.zona(px, pz) != Zona.PANTANO || Mapa.altura(px, pz) > Mapa.AGUA || Mapa.cercaDeObra(px, pz, 0)) continue;
                l.pon(px, Mapa.AGUA + 1, pz, Mapa.elige(px, 1, pz, TABLA));
                if (w == 0) continue;
                if (Math.floorMod(d, 8) == 0) l.caja(px, Mapa.altura(px, pz), pz, px, Mapa.AGUA + 2, pz, Blocks.MANGROVE_LOG);
                if (Math.floorMod(d, 24) == 8 && w == 1) l.pon(px, Mapa.AGUA + 3, pz, Blocks.LANTERN);
                // Fardos para cubrirse en mitad de la pasarela, a un lado y a otro.
                if (Math.floorMod(d, 16) == 4 * w + 4) l.caja(px, Mapa.AGUA + 2, pz, px, Mapa.AGUA + 3, pz, Blocks.HAY_BLOCK);
            }
        }
    }

    /** Puente de roca entre dos mesetas con el cañón por debajo. */
    private static void puente(Lienzo l, Zona q, int x, int z, Random r) {
        if (q != Zona.DESIERTO || !libre(x, z, 6)) return;
        for (int i = 0; i < 16; i++) {
            double a = r.nextDouble() * Math.PI, n = 9 + r.nextInt(9);
            double ax = x - Math.cos(a) * n, az = z - Math.sin(a) * n, bx = x + Math.cos(a) * n, bz = z + Math.sin(a) * n;
            int ha = Mapa.altura((int) ax, (int) az), hb = Mapa.altura((int) bx, (int) bz), medio = Mapa.altura(x, z);
            if (Math.abs(ha - hb) > 2 || ha - medio < 8 || Mapa.zona((int) ax, (int) az) != q || Mapa.zona((int) bx, (int) bz) != q) continue;
            for (double d = -n - 1; d <= n + 1; d += 0.5) for (double w = -2; w <= 2; w += 0.5) {
                int px = (int) Math.floor(x + Math.cos(a) * d - Math.sin(a) * w), pz = (int) Math.floor(z + Math.sin(a) * d + Math.cos(a) * w), y = (int) Math.round(ha + (hb - ha) * (d + n) / (2 * n));
                if (!l.dentro(px, pz)) continue;
                int grosor = 1 + (int) Math.round(3 * Math.pow(Math.abs(d) / n, 2));
                for (int k = 0; k <= grosor; k++) if (Mapa.altura(px, pz) < y - k) l.pon(px, y - k, pz, Mapa.banda(px, y - k, pz));
                if (Math.abs(w) == 2 && Math.floorMod((int) Math.floor(d), 7) < 3) l.pon(px, y + 1, pz, Blocks.RED_SANDSTONE);
            }
            return;
        }
    }

    /** Costillares tumbados: cobertura larga entre dunas, y se atraviesan por dentro. */
    private static void costillar(Lienzo l, Zona q, int x, int z, Random r) {
        if (q != Zona.HUESOS || !libre(x, z, 13)) return;
        Obras.costillas(l, x, Mapa.altura(x, z) - 1, z, 3 + r.nextInt(3), 8, 7, 1);
    }

    /** Raíces en arco: por debajo se pasa, por encima se sube, y las bases tapan a quien se pegue a ellas. */
    private static void raices(Lienzo l, Zona q, int x, int z, Random r) {
        if (q != Zona.CARMESI || r.nextInt(3) == 0 || !libre(x, z, 7)) return;
        double a = r.nextDouble() * Math.PI, n = 5 + r.nextDouble() * 5, alto = 3.5 + r.nextDouble() * 3;
        double px = 0, py = 0, pz = 0;
        for (int k = 0; k <= 12; k++) {
            double t = k / 12.0 * 2 - 1, fx = x + Math.cos(a) * n * t, fz = z + Math.sin(a) * n * t;
            double base = Mapa.altura((int) Math.floor(x + Math.cos(a) * n * Math.signum(t)), (int) Math.floor(z + Math.sin(a) * n * Math.signum(t)));
            double fy = base - 1 + alto * (1 - Math.pow(Math.abs(t), 2.4));
            if (k > 0) l.linea(px, py, pz, fx, fy, fz, 1 + Math.abs(t) * 0.8, 1 + Math.abs(t) * 0.8, Blocks.CRIMSON_HYPHAE);
            px = fx;
            py = fy;
            pz = fz;
        }
    }

    /** Cobertura suelta en las zonas abiertas que no tienen otra cosa. */
    private static void parapeto(Lienzo l, Zona q, int x, int z, Random r) {
        Block[] m = switch (q) {
            case HIELO -> Mapa.lejos(q, x, z) < 100 ? null : HIELO;
            case CENIZA -> Mapa.lejos(q, x, z) < 72 ? null : new Block[]{Blocks.BASALT, Blocks.SMOOTH_BASALT, Blocks.POLISHED_BASALT};
            case HUESOS -> new Block[]{Blocks.BONE_BLOCK};
            case CIUDAD -> Mapa.lejos(q, x, z) < BARRIO + 12 ? null : CASA;
            case DESIERTO -> new Block[]{Blocks.RED_SANDSTONE, Blocks.CUT_RED_SANDSTONE};
            case BOSQUE -> new Block[]{Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE};
            default -> null;
        };
        if (m == null || !libre(x, z, 6)) return;
        double a = r.nextDouble() * Math.PI, n = 2 + r.nextDouble() * 2, dx = Math.cos(a) * n, dz = Math.sin(a) * n;
        muro(l, x - dx, z - dz, x + dx, z + dz, 2 + r.nextInt(2), 1, m);
        // En ángulo, para que no baste con rodearlo por un lado.
        if (r.nextBoolean()) muro(l, x + dx, z + dz, x + dx - dz * 0.8, z + dz + dx * 0.8, 2, 1, m);
    }

    // ---------------------------------------------------------------- cuevas

    /** Desnivel propio de cada caverna, que se suma a un suelo casi plano. {@code d} va de 0 en el centro a 1 en la pared. */
    static double relieveCueva(Zona q, double dx, double dz, double d, double radio) {
        double eje = Math.min(Math.abs(dx), Math.abs(dz));
        return switch (q) {
            // Galería alta alrededor de un ruedo, con cuatro rampas.
            case CENTRO -> 5 * (eje < 4 ? Mapa.suave(0.40, 0.66, d) : Mapa.suave(0.57, 0.59, d));
            // Tarima de tres escalones en el centro: quien la tiene, manda, pero se sube por los cuatro lados.
            case ABISMO -> eje < 4 ? 9 * (1 - Mapa.suave(0.10, 0.50, d)) : 3 * (3 - Mapa.suave(0.16, 0.175, d) - Mapa.suave(0.29, 0.305, d) - Mapa.suave(0.42, 0.435, d));
            // Garganta con un borde alto a cada lado.
            case DESIERTO -> 6 * (Math.abs(Math.abs(dx) - radio * 0.42) < 6 ? Mapa.suave(4, 18, Math.abs(dz)) : Mapa.suave(10, 11, Math.abs(dz)));
            // Foso en cruz con cinco pasos.
            case CENIZA -> eje > 3.5 || d < 0.16 || d > 0.74 || Math.abs(d - 0.45) < 0.075 ? 0 : -4;
            // Lago en anillo con una isla y cuatro pasos.
            case BOSQUE -> eje < 4 ? 0 : -4 * Mapa.suave(0.20, 0.25, d) * (1 - Mapa.suave(0.42, 0.47, d));
            case PANTANO -> Mapa.ruido(dx + 40, dz, 21) * 3.4 - 0.6;
            default -> 0;
        };
    }

    static void cueva(Lienzo l, Caverna c) {
        Zona q = c.zona();
        lamparas(l, c);
        BlockPos claro = Cuevas.orilla(c);
        int m = (int) (c.radio() * 1.5);
        switch (q) {
            case CEMENTERIO -> {
                // Sala de columnas en cuadrícula.
                for (int x = -m; x <= m; x += 12) for (int z = -m; z <= m; z += 12) enCueva(l, c, claro, c.x() + x + 5, c.z() + z + 5, 0.86, (px, s, pz, t) -> Flora.columna(l, px, s, pz, t, 1.6, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS));
            }
            case CIUDAD -> mina(l, c);
            case HUESOS -> {
                int s = c.suelo(c.x(), c.z(), c.d(c.x(), c.z()));
                Obras.costillas(l, c.x(), s - 1, c.z(), Math.min(9, c.radio() / 7), 11, 9, 1.2);
                sueltos(l, c, claro, 16);
            }
            case HONGOS -> {
                for (int i = 0; i < 3; i++) {
                    double a = i * 2.094 + 0.5;
                    int px = c.x() + (int) (Math.cos(a) * c.radio() * 0.42), pz = c.z() + (int) (Math.sin(a) * c.radio() * 0.42);
                    enCueva(l, c, claro, px, pz, 0.7, (x, s, z, t) -> {
                        if (t - s < 13) return;
                        Random r = Lienzo.azar(x, z, 8);
                        for (int k = s - 2; k < s + 6; k++) l.disco(x, k, z, 2, Blocks.MUSHROOM_STEM);
                        l.disco(x, s + 6, z, 7.4, Blocks.BROWN_MUSHROOM_BLOCK);
                        l.disco(x, s + 5, z, 5, Blocks.SHROOMLIGHT, Blocks.MUSHROOM_STEM, Blocks.MUSHROOM_STEM);
                        espiralEn(l, x, z, s, s + 6, r.nextDouble() * 6);
                    });
                }
                sueltos(l, c, claro, 15);
            }
            case CRISTAL -> {
                for (int k = 0; k < 6; k++) for (int n = 0; n < 9; n++) {
                    if ((n + k) % 3 == 2) continue;
                    double a = k * Math.PI / 3 + 0.3, r = 14 + n * 6;
                    enCueva(l, c, claro, (int) (c.x() + Math.cos(a) * r), (int) (c.z() + Math.sin(a) * r), 0.82, (x, s, z, t) -> {
                        Flora.roca(l, x, s, z, 2.3, Blocks.SMOOTH_BASALT, Blocks.AMETHYST_BLOCK);
                        Flora.cristales(l, x, s, z, Math.min(t - s - 4, 8), Lienzo.azar(x, z, 4));
                    });
                }
            }
            case HIELO -> {
                for (int n = 0; n < 3; n++) for (int k = 0; k < 5 + n * 3; k++) {
                    double r = 13 + n * 13, a = (k + n * 0.4) * Math.PI * 2 / (5 + n * 3);
                    enCueva(l, c, claro, (int) (c.x() + Math.cos(a) * r), (int) (c.z() + Math.sin(a) * r), 0.8, (x, s, z, t) -> {
                        for (int w = -3; w <= 3; w++) l.caja((int) Math.round(x - Math.sin(a) * w), s, (int) Math.round(z + Math.cos(a) * w), (int) Math.round(x - Math.sin(a) * w), s + (Math.abs(w) < 2 ? 1 : 3), (int) Math.round(z + Math.cos(a) * w), w % 2 == 0 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE);
                    });
                }
            }
            case DESIERTO -> {
                for (int lado = -1; lado <= 1; lado += 2) for (int dz = -12; dz <= 12; dz++) for (int w = -1; w <= 1; w++) {
                    int x = c.x() + (int) (lado * c.radio() * 0.16) + w, z = c.z() + dz;
                    l.pon(x, c.y() + 7, z, Blocks.CUT_RED_SANDSTONE);
                    if (w != 0 && Math.floorMod(dz, 6) < 3) l.pon(x, c.y() + 8, z, Blocks.RED_SANDSTONE_WALL);
                }
                sueltos(l, c, claro, 15);
            }
            case CENTRO, ABISMO -> {
                for (int k = 0; k < 12; k++) {
                    double a = (k + 0.5) * Math.PI / 6, r = c.radio() * (q == Zona.CENTRO ? 0.36 : 0.6);
                    enCueva(l, c, claro, (int) (c.x() + Math.cos(a) * r), (int) (c.z() + Math.sin(a) * r), 0.85, (x, s, z, t) -> {
                        if (t - s > 8) l.caja(x - 1, s, z - 1, x + 1, s + 3 + (x & 1), z + 1, q == Zona.CENTRO ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_DEEPSLATE);
                    });
                }
            }
            case CARMESI -> {
                for (int x = -m; x <= m; x += 17) for (int z = -m; z <= m; z += 17) enCueva(l, c, claro, c.x() + x + Math.floorMod(z, 7), c.z() + z + Math.floorMod(x, 5), 0.78, (px, s, pz, t) -> {
                    double a = Mapa.azar(px, 3, pz) * Math.PI, ax = Math.cos(a) * 6, az = Math.sin(a) * 6;
                    l.linea(px - ax, s - 1, pz - az, px, s + 5, pz, 1.4, 1, Blocks.CRIMSON_HYPHAE);
                    l.linea(px, s + 5, pz, px + ax, s - 1, pz + az, 1, 1.4, Blocks.CRIMSON_HYPHAE);
                });
                sueltos(l, c, claro, 21);
            }
            default -> sueltos(l, c, claro, 13);
        }
    }

    private interface EnCueva {
        void en(int x, int suelo, int z, int techo);
    }

    private static void enCueva(Lienzo l, Caverna c, BlockPos claro, int x, int z, double hasta, EnCueva e) {
        if (!l.toca(x, z, 11) || Math.hypot(x - claro.getX(), z - claro.getZ()) < 8) return;
        double d = c.d(x, z);
        if (d > hasta) return;
        int s = c.suelo(x, z, d), t = Math.min(c.techo(x, z, d), Mapa.altura(x, z) - 8);
        if (t - s > 7 && (c.liquido() == null || s >= c.y() - 1)) e.en(x, s, z, t);
    }

    /** Lo que ya crecía en esa cueva, más separado. */
    private static void sueltos(Lienzo l, Caverna c, BlockPos claro, int celda) {
        int n = (int) (c.radio() * 1.5 / celda) + 1;
        for (int i = -n; i <= n; i++) for (int j = -n; j <= n; j++) {
            Random r = Lienzo.azar(c.x() + i, c.z() + j, 61);
            int x = c.x() + i * celda + r.nextInt(6) - 3, z = c.z() + j * celda + r.nextInt(6) - 3;
            if (r.nextInt(3) > 0) enCueva(l, c, claro, x, z, 0.78, (px, s, pz, t) -> Flora.deCueva(l, c.zona(), px, s, pz, t, r));
        }
    }

    private static void espiralEn(Lienzo l, int x, int z, int abajo, int y, double giro) {
        for (int k = 0; y - k > abajo; k++) {
            double a = giro - k * 0.52;
            for (double n = 2.9; n <= 4.9; n += 0.5) for (double b = -0.28; b <= 0.28; b += 0.14) {
                int px = (int) Math.round(x + Math.cos(a + b) * n), pz = (int) Math.round(z + Math.sin(a + b) * n);
                l.caja(px, y - k + 1, pz, px, Math.max(y - k + 3, k < 5 ? y : 0), pz, Blocks.AIR);
                l.pon(px, y - k, pz, k == 0 ? Blocks.BROWN_MUSHROOM_BLOCK : Blocks.MUSHROOM_STEM);
            }
        }
    }

    /** Pasarelas en cruz a siete bloques de altura, con una escalera de peldaños en cada extremo. */
    private static void mina(Lienzo l, Caverna c) {
        int n = (int) (c.radio() * 0.62), y = c.y() + 7;
        for (int eje = 0; eje < 2; eje++) for (int d = -n; d <= n; d++) for (int w = -1; w <= 1; w++) {
            int x = c.x() + (eje == 0 ? d : w), z = c.z() + (eje == 0 ? w : d);
            if (!l.dentro(x, z)) continue;
            double q = c.d(x, z);
            int s = c.suelo(x, z, q), baja = Math.max(0, Math.abs(d) - (n - 9));
            if (q > 0.95 || y - baja <= s) continue;
            l.caja(x, y - baja + 1, z, x, y - baja + 3, z, Blocks.AIR);
            l.pon(x, y - baja, z, Mapa.elige(x, 2, z, TABLA));
            if (w == 0) continue;
            if (Math.floorMod(d, 9) == 0) l.caja(x, s + 1, z, x, y - baja - 1, z, Blocks.DARK_OAK_LOG);
            // Barandilla a trozos: cubre, pero deja saltar abajo.
            if (baja == 0 && Math.abs(d) > 2 && Math.floorMod(d, 7) < 3) l.pon(x, y + 1, z, Blocks.DARK_OAK_PLANKS);
        }
        sueltos(l, c, Cuevas.orilla(c), 17);
    }

    /** Ninguna caverna depende de la suerte para verse: una luz cada catorce bloques. */
    private static void lamparas(Lienzo l, Caverna c) {
        Block luz = switch (c.zona()) {
            case HIELO, ABISMO -> Blocks.SEA_LANTERN;
            case HONGOS, CARMESI, CENIZA -> Blocks.SHROOMLIGHT;
            case PANTANO, BOSQUE -> Blocks.VERDANT_FROGLIGHT;
            case DESIERTO, HUESOS -> Blocks.OCHRE_FROGLIGHT;
            case CRISTAL -> Blocks.PEARLESCENT_FROGLIGHT;
            default -> Blocks.SOUL_LANTERN;
        };
        BlockPos claro = Cuevas.orilla(c);
        int m = (int) (c.radio() * 1.5 / 14) + 1;
        for (int i = -m; i <= m; i++) for (int j = -m; j <= m; j++) {
            int x = c.x() + i * 14 + 7 * (j & 1), z = c.z() + j * 14 + 3;
            if (!l.dentro(x, z)) continue;
            double d = c.d(x, z);
            if (d > 0.9 || Math.hypot(x - claro.getX(), z - claro.getZ()) < 5) continue;
            int s = Math.max(c.suelo(x, z, d), c.liquido() == null ? -99 : c.y() - 1);
            l.pon(x, s + 1, z, Blocks.POLISHED_DEEPSLATE_WALL);
            l.pon(x, s + 2, z, Blocks.POLISHED_DEEPSLATE_WALL);
            l.pon(x, s + 3, z, luz);
        }
    }
}
