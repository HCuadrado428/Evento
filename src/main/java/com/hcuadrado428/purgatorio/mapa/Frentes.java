package com.hcuadrado428.purgatorio.mapa;

import com.hcuadrado428.purgatorio.mapa.Mapa.Zona;
import com.hcuadrado428.purgatorio.mapa.Parajes.Paraje;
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
    /** Hasta dónde llega la parte construida de la ciudad. */
    private static final int BARRIO = 150;

    private Frentes() {}

    static void construir(Lienzo l) {
        if (cerca(l, Zona.ABISMO, 210)) {
            crater(l);
            colmillos(l);
        }
        if (cerca(l, Zona.CIUDAD, BARRIO + 30)) {
            rejilla(l, 12, 9, 10, Frentes::trastos);
            ciudad(l);
        }
        if (cerca(l, Zona.CEMENTERIO, 260)) tumulos(l);
        rejilla(l, 19, 14, 1, Frentes::tumbas);
        rejilla(l, 58, 26, 2, Frentes::hongos);
        rejilla(l, 64, 34, 3, Frentes::pasarelas);
        rejilla(l, 60, 32, 4, Frentes::puente);
        rejilla(l, 62, 22, 5, Frentes::costillar);
        rejilla(l, 21, 16, 6, Frentes::raices);
        rejilla(l, 27, 14, 7, Frentes::parapeto);
        rejilla(l, 24, 14, 8, Frentes::propio);
        if (cerca(l, Zona.ABISMO, 280)) rejilla(l, 29, 14, 9, (m, q, x, z, r) -> {
            if (q == Zona.ABISMO) propio(m, q, x, z, r);
        });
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
    static boolean ocupado(Zona q, Paraje p, int x, int z) {
        return q == Zona.CIUDAD && p != Paraje.PARQUE && Mapa.lejos(q, x, z) < BARRIO + 10;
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

    /** Cráter: antepechos a trozos en el borde de cada escalón y bloques de piedra sueltos para cubrirse abajo. */
    private static void crater(Lienzo l) {
        for (int x = l.x0; x < l.x0 + 16; x++) for (int z = l.z0; z < l.z0 + 16; z++) {
            if (Mapa.zona(x, z) != Zona.ABISMO || Mapa.ruido(x + 400, z, 12) < 0.12) continue;
            double d = Mapa.distCrater(x, z);
            for (int n = 0; n < 4; n++) {
                double r = Mapa.GRADA + n * Mapa.ENTRE_GRADAS;
                if (d < r + 1 || d > r + 2.4 || Mapa.pendiente(x, z) < 4 || !libre(x, z, 2)) continue;
                int h = Mapa.altura(x, z);
                l.caja(x, h + 1, z, x, h + (Mapa.ruido(x, z + 90, 7) > 0.2 ? 2 : 1), z, Mapa.elige(x, h, z, Blocks.COBBLED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE));
            }
        }
    }

    /** Colmillos de piedra que se inclinan sobre la sima: se ven desde todo el cráter. */
    private static void colmillos(Lienzo l) {
        Zona q = Zona.ABISMO;
        for (int k = 0; k < 9; k++) {
            Random r = Lienzo.azar(k, 3, 98);
            double a = k * Math.PI * 2 / 9 + (r.nextDouble() - 0.5) * 0.35, n = 50 + r.nextDouble() * 16, alto = 15 + r.nextInt(14);
            int x = (int) Math.round(q.x + Math.cos(a) * n), z = (int) Math.round(q.z + Math.sin(a) * n);
            if (!l.toca(x, z, 22) || !libre(x, z, 4)) continue;
            double dentro = 5 + r.nextDouble() * 7;
            l.linea(x, Mapa.altura(x, z) - 3, z, x - Math.cos(a) * dentro * 0.4, Mapa.altura(x, z) + alto * 0.6, z - Math.sin(a) * dentro * 0.4, 3.4, 2.4, k % 3 == 0 ? Blocks.SCULK : Blocks.DEEPSLATE);
            l.linea(x - Math.cos(a) * dentro * 0.4, Mapa.altura(x, z) + alto * 0.6, z - Math.sin(a) * dentro * 0.4, x - Math.cos(a) * dentro, Mapa.altura(x, z) + alto, z - Math.sin(a) * dentro, 2.4, 0.4, Blocks.POLISHED_DEEPSLATE);
            l.pon((int) (x - Math.cos(a) * dentro), Mapa.altura(x, z) + (int) alto + 1, (int) (z - Math.sin(a) * dentro), Blocks.SEA_LANTERN);
        }
    }

    /** Lo que solo hay en un paraje. */
    private static void propio(Lienzo l, Zona q, int x, int z, Random r) {
        if (!l.toca(x, z, 13) || !libre(x, z, 5) || Mapa.altura(x, z) < Mapa.AGUA) return;
        int h = Mapa.altura(x, z), t = r.nextInt(100);
        double a = r.nextDouble() * Math.PI, dx = Math.cos(a), dz = Math.sin(a);
        switch (Parajes.de(x, z)) {
            case TALA -> {
                // Tocones y pilas de troncos.
                for (int k = 0; k < 4; k++) {
                    int px = x + r.nextInt(17) - 8, pz = z + r.nextInt(17) - 8;
                    for (int n = -1; n <= 1 + k % 2; n++) l.disco(px, Mapa.altura(px, pz) + n, pz, 1, Blocks.DARK_OAK_LOG);
                }
                if (t < 45) for (int k = 0; k < 3; k++) for (int n = 0; n < 3 - k; n++) {
                    double w = (n - (2 - k) / 2.0) * 2.1;
                    l.linea(x - dz * w - dx * 4, h + 1.2 + k * 1.8, z + dx * w - dz * 4, x - dz * w + dx * 4, h + 1.2 + k * 1.8, z + dx * w + dz * 4, 1, 1, Blocks.SPRUCE_LOG);
                }
            }
            case RISCOS -> {
                if (t < 60) for (int k = 0; k < 3; k++) Flora.roca(l, x + r.nextInt(9) - 4, h + k, z + r.nextInt(9) - 4, 2 + r.nextDouble() * 1.8, Blocks.STONE, Blocks.STONE, Blocks.MOSSY_COBBLESTONE);
            }
            case FOSAS -> {
                for (int k = 0; k < 5; k++) {
                    int px = x + r.nextInt(19) - 9, pz = z + r.nextInt(19) - 9, y = Mapa.altura(px, pz);
                    if (k < 3) l.pon(px, y + 1, pz, k == 0 ? Blocks.SKELETON_SKULL : Blocks.BONE_BLOCK);
                    else Flora.lapida(l, px, pz, r);
                }
                if (t < 50) farola(l, x, z, Blocks.DARK_OAK_FENCE, Blocks.SOUL_LANTERN);
            }
            case PARAMO -> {
                if (t < 40) for (int k = 0; k < 3; k++) Flora.aguja(l, x + (int) (dx * k * 5), Mapa.altura(x + (int) (dx * k * 5), z + (int) (dz * k * 5)), z + (int) (dz * k * 5), 3 + r.nextInt(4), 1.3, 0.12, r, Blocks.STONE, Blocks.MOSSY_COBBLESTONE);
            }
            case PARQUE -> {
                // Bancos y setos a media altura.
                if (t < 60) for (int d = -4; d <= 4; d++) {
                    int px = (int) Math.round(x + dx * d), pz = (int) Math.round(z + dz * d);
                    if (Math.abs(d) > 1) l.caja(px, Mapa.altura(px, pz) + 1, pz, px, Mapa.altura(px, pz) + 1 + (d & 1), pz, Blocks.FLOWERING_AZALEA_LEAVES);
                } else farola(l, x, z, Blocks.POLISHED_DEEPSLATE_WALL, Blocks.LANTERN);
            }
            case CORROS, BANCALES -> {
                if (t < 60) for (int k = 0; k < 7; k++) {
                    double b = k * 0.898 + a;
                    int px = (int) Math.round(x + Math.cos(b) * 5), pz = (int) Math.round(z + Math.sin(b) * 5);
                    Flora.seta(l, px, Mapa.altura(px, pz), pz, 2 + k % 2, 1 + k % 2, k % 3 > 0);
                }
            }
            case TURBERA -> {
                // Turba cortada y puesta a secar en montones.
                if (t < 55) for (int k = 0; k < 3; k++) l.caja(x + k * 3 - 3, h - 1, z - 1 + k % 2, x + k * 3 - 2, h + 1 + k % 2, z + 1, Blocks.PACKED_MUD);
            }
            case TENTACULOS -> {
                if (t < 70) Flora.tentaculo(l, x, h, z, 7 + r.nextInt(7), r);
                else farola(l, x, z, Blocks.POLISHED_DEEPSLATE_WALL, Blocks.SEA_LANTERN);
            }
            case ESCOMBRERA -> {
                // Restos de una ciudad enterrada: muros en ángulo con ventanas.
                muro(l, x - dx * 6, z - dz * 6, x + dx * 5, z + dz * 5, 4, 1, Blocks.DEEPSLATE_TILES, Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_TILES);
                muro(l, x + dx * 5, z + dz * 5, x + dx * 5 - dz * 6, z + dz * 5 + dx * 6, 3, 1, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES);
                if (t < 45) farola(l, x + 3, z + 3, Blocks.POLISHED_DEEPSLATE_WALL, Blocks.SOUL_LANTERN);
            }
            case CRATER, GRIETAS -> {
                if (Mapa.lejos(q, x, z) < 24) return;
                if (t < 30) farola(l, x, z, Blocks.POLISHED_DEEPSLATE_WALL, Blocks.SEA_LANTERN);
                else if (t < 75) Flora.aguja(l, x, h, z, 7 + r.nextInt(14), 2 + r.nextDouble() * 1.4, 0.2, r, Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.SCULK);
                else Flora.tentaculo(l, x, h, z, 8 + r.nextInt(8), r);
                if (t > 60) muro(l, x - dx * 4, z - dz * 4, x + dx * 4, z + dz * 4, 3, 2, Blocks.COBBLED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE);
            }
            case LAGO -> {
                // Témpanos clavados en el hielo, cada uno mirando a un lado.
                if (Mapa.lejos(q, x, z) > 28) for (int k = 0; k < 2 + r.nextInt(2); k++) {
                    int px = x + r.nextInt(13) - 6, pz = z + r.nextInt(13) - 6;
                    Flora.cristal(l, px, Mapa.altura(px, pz) - 1, pz, px + dx * 3, Mapa.altura(px, pz) + 3 + r.nextInt(4), pz + dz * 3, 1.7, Blocks.PACKED_ICE, Blocks.BLUE_ICE);
                }
            }
            case GLACIAR -> {
                for (int k = 0; k < 3; k++) {
                    int px = x + (int) (dx * (k * 6 - 6)), pz = z + (int) (dz * (k * 6 - 6));
                    Flora.aguja(l, px, Mapa.altura(px, pz), pz, 5 + r.nextInt(9), 2.2 + r.nextDouble(), 0.2, r, Blocks.PACKED_ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE);
                }
            }
            case VENTISQUERO -> muro(l, x - dx * 4, z - dz * 4, x + dx * 4, z + dz * 4, 2 + r.nextInt(2), 2, Blocks.SNOW_BLOCK, Blocks.SNOW_BLOCK, Blocks.PACKED_ICE);
            case CORONA, BOSQUETE -> {
                Flora.roca(l, x, h, z, 2 + r.nextDouble() * 1.4, Blocks.SMOOTH_BASALT, Blocks.AMETHYST_BLOCK, Blocks.SMOOTH_BASALT);
                for (int k = 0; k < 2 + r.nextInt(4); k++) {
                    double b = r.nextDouble() * 6.28, alto = 4 + r.nextInt(t < 20 ? 14 : 7), abre = 0.15 + r.nextDouble() * 0.4;
                    Flora.cristal(l, x + 0.5, h - 1, z + 0.5, x + 0.5 + Math.cos(b) * alto * abre, h + alto, z + 0.5 + Math.sin(b) * alto * abre, t < 20 ? 1.9 : 1.2);
                }
            }
            case TRAVERTINO -> {
                // Pozas claras en los rellanos.
                if (Mapa.pendiente(x, z) > 1) return;
                l.disco(x, h, z, 3.4, Blocks.SMOOTH_QUARTZ);
                for (int px = x - 3; px <= x + 3; px++) for (int pz = z - 3; pz <= z + 3; pz++) if (Math.hypot(px - x, pz - z) < 2.7 && Mapa.altura(px, pz) == h) l.pon(px, h, pz, Blocks.WATER);
                l.pon(x, h - 1, z, Blocks.SEA_LANTERN);
            }
            case SALAR -> {
                // Costras de sal levantadas.
                muro(l, x - dx * 5, z - dz * 5, x + dx * 5, z + dz * 5, 2, 1, Blocks.CALCITE, Blocks.DIORITE);
                if (t < 40) muro(l, x + dx * 5, z + dz * 5, x + dx * 5 + dz * 6, z + dz * 5 - dx * 6, 2, 1, Blocks.CALCITE);
            }
            case AGUJAS -> {
                for (int k = 0; k < 3; k++) {
                    int px = x + r.nextInt(11) - 5, pz = z + r.nextInt(11) - 5;
                    Flora.aguja(l, px, Mapa.altura(px, pz), pz, 6 + r.nextInt(12), 1.8 + r.nextDouble(), 0.06, r, Blocks.CALCITE, Blocks.DRIPSTONE_BLOCK);
                }
            }
            case QUEMADO -> {
                if (t < 60) Flora.tumbado(l, x, z, r, Blocks.POLISHED_BASALT);
            }
            case FUMAROLAS -> {
                // Chimeneas bajas con el fondo encendido.
                l.disco(x, h, z, 2, Blocks.MAGMA_BLOCK);
                for (int px = x - 3; px <= x + 3; px++) for (int pz = z - 3; pz <= z + 3; pz++) {
                    double d = Math.hypot(px - x, pz - z);
                    if (d > 1.9 && d < 3.3 && !(px == x && pz > z)) l.caja(px, Mapa.altura(px, pz), pz, px, Mapa.altura(px, pz) + 1 + (int) (Mapa.azar(px, 4, pz) * 3), pz, Blocks.BLACKSTONE);
                }
            }
            case BARRAL -> {
                if (t < 60) for (int k = 0; k < 3; k++) Flora.roca(l, x + r.nextInt(9) - 4, h, z + r.nextInt(9) - 4, 1.8 + r.nextDouble() * 1.4, Blocks.BLACKSTONE, Blocks.NETHERRACK, Blocks.GILDED_BLACKSTONE);
            }
            case RUINAS, TRINCHERAS, PEDRUSCOS, ARBOLES_SECOS -> {
                if (Math.hypot(x, z) < 38) return;
                if (t < 45) {
                    // Columnata rota: unas en pie, otras en el suelo.
                    for (int k = -2; k <= 2; k++) {
                        int px = (int) Math.round(x + dx * k * 4), pz = (int) Math.round(z + dz * k * 4), n = r.nextInt(8);
                        for (int v = -1; v <= n; v++) l.disco(px, Mapa.altura(px, pz) + v, pz, v < 1 ? 1.5 : 1, v < 1 ? Blocks.POLISHED_BLACKSTONE : Blocks.POLISHED_BASALT);
                    }
                } else if (t < 80) {
                    muro(l, x - dx * 6, z - dz * 6, x + dx * 6, z + dz * 6, 3, 1, NEGRO);
                    muro(l, x + dx * 6, z + dz * 6, x + dx * 6 - dz * 4, z + dz * 6 + dx * 4, 2, 1, NEGRO);
                } else farola(l, x, z, Blocks.POLISHED_BLACKSTONE_WALL, Blocks.SOUL_LANTERN);
            }
            default -> {}
        }
    }

    // Las calles no van a la misma distancia ni del todo rectas: cada manzana sale de un tamaño.
    private static final int[] CALLES_X = {-164, -131, -104, -70, -42, -12, 25, 54, 88, 113, 146}, CALLES_Z = {-160, -134, -99, -72, -36, -7, 21, 57, 83, 118, 147};

    static boolean calle(int x, int z) {
        double d = Mapa.lejos(Zona.CIUDAD, x, z);
        Paraje p = Parajes.de(x, z);
        if (d < 26 || p == Paraje.PARQUE || p == Paraje.DERRUMBE && Mapa.ruido(x, z + 60, 15) > 0.1 || d + Mapa.ruido(x, z, 30) * 22 > BARRIO) return d < 26;
        double px = x - Zona.CIUDAD.x + Mapa.ruido(x, z + 200, 55) * 3, pz = z - Zona.CIUDAD.z + Mapa.ruido(x + 200, z, 55) * 3;
        for (int c : CALLES_X) if (Math.abs(px - c) < 2.6 + (c == -12 ? 1.5 : 0)) return true;
        for (int c : CALLES_Z) if (Math.abs(pz - c) < 2.6 + (c == 21 ? 1.5 : 0)) return true;
        return false;
    }

    private static void ciudad(Lienzo l) {
        Zona q = Zona.CIUDAD;
        for (int i = 0; i < CALLES_X.length - 1; i++) for (int j = 0; j < CALLES_Z.length - 1; j++) {
            int x = q.x + (CALLES_X[i] + CALLES_X[i + 1]) / 2, z = q.z + (CALLES_Z[j] + CALLES_Z[j + 1]) / 2, a = (CALLES_X[i + 1] - CALLES_X[i]) / 2 - 6, b = (CALLES_Z[j + 1] - CALLES_Z[j]) / 2 - 6;
            if (!l.toca(x, z, 22) || Mapa.lejos(q, x, z) > BARRIO || Mapa.zona(x, z) != q || Cuevas.cercaDeBoca(x, z, 13)) continue;
            // Si pasa un camino por la manzana, la casa se encoge y se aparta de él.
            int[] hueco = null;
            for (int m = 0; m < 9 && hueco == null; m++) {
                int na = Math.max(5, a - m), nb = Math.max(5, b - m);
                for (int dx = 0; dx <= 12 && hueco == null; dx += 3) for (int dz = 0; dz <= 12 && hueco == null; dz += 3) for (int s = 0; s < 4 && hueco == null; s++) {
                    int px = x + (s % 2 == 0 ? dx : -dx), pz = z + (s < 2 ? dz : -dz);
                    if (Math.abs(px - x) <= a + 1 - na && Math.abs(pz - z) <= b + 1 - nb && cabe(px, pz, na, nb)) hueco = new int[]{px, pz, na, nb};
                }
            }
            if (hueco == null) continue;
            x = hueco[0];
            z = hueco[1];
            a = hueco[2];
            b = hueco[3];
            Random r = Lienzo.azar(x, z, 41);
            Paraje p = Parajes.de(x, z);
            int t = r.nextInt(100);
            if (p == Paraje.PARQUE) continue;
            if (Mapa.altura(x, z) < Mapa.AGUA + 1 || Cauces.cerca(x, z).d() < 26) continue;
            if (p == Paraje.MERCADO && t < 65) puestos(l, x, z, a, b, r);
            else if (p == Paraje.DERRUMBE ? t < 70 : t < 18) {
                // Solar con escombros, o la casa hundida sobre sí misma.
                for (int k = 0; k < 6; k++) Flora.escombro(l, x + r.nextInt(2 * a) - a, z + r.nextInt(2 * b) - b, r);
                for (int k = 0; k < 3; k++) {
                    int px = x + r.nextInt(a) - a / 2, pz = z + r.nextInt(b) - b / 2;
                    Flora.roca(l, px, Mapa.altura(px, pz), pz, 2 + r.nextDouble() * 1.6, Blocks.COBBLED_DEEPSLATE, Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS);
                }
            } else {
                int ca = Math.max(5, Math.min(11, a - r.nextInt(3))), cb = Math.max(5, Math.min(10, b - r.nextInt(3)));
                casa(l, x + (a > ca ? r.nextInt(a - ca + 1) : 0) * (r.nextBoolean() ? 1 : -1), Mapa.altura(x, z), z, ca, cb, 1 + (t > 45 ? 1 : 0) + (t > 85 ? 1 : 0), r);
            }
            if (t % 3 > 0) farola(l, x - a - 2, z - b - 2, Blocks.POLISHED_DEEPSLATE_WALL, Blocks.LANTERN);
        }
    }

    private static boolean cabe(int x, int z, int a, int b) {
        for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) if (Mapa.camino(x + i * a, z + j * b) < 4 || Mapa.cercaDeObra(x + i * a, z + j * b, 1)) return false;
        return true;
    }

    /** Lo que se quedó tirado en los solares: va antes que las casas, que lo quitan donde se levantan. */
    private static void trastos(Lienzo l, Zona q, int x, int z, Random r) {
        double d = Mapa.lejos(q, x, z);
        if (q != Zona.CIUDAD || d < 37 || d > BARRIO || Parajes.de(x, z) == Paraje.PARQUE || Mapa.camino(x, z) < 6 || calle(x, z) || Math.hypot(x - Hito.RELOJ.x, z - Hito.RELOJ.z) < 24 || Cuevas.cercaDeBoca(x, z, 6) || Flora.cercaDeCofre(x, z)) return;
        for (Mapa.Sitio s : Mapa.sitios()) if (s.radio() == 14 && Math.hypot(s.x() - x, s.z() - z) < 18) return;
        int h = Mapa.altura(x, z), t = r.nextInt(100);
        if (h < Mapa.AGUA) return;
        if (t < 34) Flora.escombro(l, x, z, r);
        else if (t < 50) for (int k = 0; k < 4; k++) l.caja(x + k % 2, h, z + k / 2, x + k % 2, h + 1 + r.nextInt(3), z + k / 2, r.nextInt(3) == 0 ? Blocks.BARREL : Blocks.SPRUCE_PLANKS);
        else if (t < 64) {
            // Carro volcado.
            l.caja(x - 2, h + 1, z - 1, x + 2, h + 1, z + 1, Blocks.DARK_OAK_PLANKS);
            l.caja(x - 2, h + 2, z - 1, x + 2, h + 2, z - 1, Blocks.SPRUCE_PLANKS);
            l.caja(x - 2, h + 2, z - 1, x - 2, h + 2, z + 1, Blocks.SPRUCE_PLANKS);
            l.pon(x + 1, h + 2, z, Blocks.HAY_BLOCK);
        } else if (t < 80) muro(l, x - 4, z, x + 3, z + r.nextInt(5) - 2, 3, 1, CASA);
        else if (t < 90) Flora.arbol(l, x, h, z, r, Blocks.DARK_OAK_LOG, null);
        else farola(l, x, z, Blocks.POLISHED_DEEPSLATE_WALL, Blocks.LANTERN);
    }

    /** Puestos de mercado: mostradores bajos con un toldo a medias. */
    private static void puestos(Lienzo l, int x, int z, int a, int b, Random r) {
        for (int i = -a + 3; i <= a - 3; i += 7) for (int j = -b + 3; j <= b - 3; j += 7) {
            if (r.nextInt(5) == 0) continue;
            int px = x + i, pz = z + j, h = Mapa.altura(px, pz);
            Block tela = r.nextBoolean() ? Blocks.BROWN_WOOL : Blocks.GRAY_WOOL;
            l.caja(px - 2, h + 1, pz - 1, px + 1, h + 1, pz - 1, Blocks.SPRUCE_PLANKS);
            for (int s = -2; s <= 1; s += 3) for (int t = -1; t <= 1; t += 2) l.caja(px + s, h + 1, pz + t, px + s, h + 3, pz + t, Blocks.DARK_OAK_FENCE);
            for (int dx = -2; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (Mapa.azar(px + dx, 7, pz + dz) < 0.8) l.pon(px + dx, h + 4, pz + dz, tela);
            if (r.nextInt(3) == 0) l.pon(px, h + 2, pz - 1, Blocks.LANTERN);
        }
    }

    /** Casa de uno a tres pisos, con una puerta en cada lado y escalera interior: nadie puede atrincherarse en ella. */
    private static void casa(Lienzo l, int cx, int y, int cz, int a, int b, int pisos, Random r) {
        double g = r.nextDouble() * 6;
        int cima = pisos * 5;
        l.solar(cx - a, cz - b, cx + a, cz + b, y, cima + 4, Blocks.DEEPSLATE_TILES);
        for (int x = Math.max(cx - a, l.x0); x <= Math.min(cx + a, l.x0 + 15); x++) for (int z = Math.max(cz - b, l.z0); z <= Math.min(cz + b, l.z0 + 15); z++) {
            boolean ex = Math.abs(x - cx) == a, ez = Math.abs(z - cz) == b, esquina = ex && ez;
            if (ex || ez) {
                int alto = esquina ? cima + 1 : (int) Math.round(cima - 0.5 + Math.sin(Math.atan2(z - cz, x - cx) * 2 + g) * 2), p = ex ? z - cz : x - cx;
                for (int k = 1; k <= alto; k++) {
                    int n = Math.floorMod(k, 5);
                    boolean puerta = !esquina && Math.abs(p) <= 1 && k <= 3, ventana = !esquina && Math.floorMod(p, 4) == 0 && (Math.abs(p) > 2 || k > 5) && n == 2;
                    if (!puerta && !ventana) l.pon(x, y + k, z, esquina ? Blocks.POLISHED_DEEPSLATE : Mapa.elige(x, k, z, CASA));
                }
            } else for (int k = 5; k <= cima; k += 5) if (k < cima ? Math.sin((x - cx) * 0.55 + g) + Math.cos((z - cz) * 0.5 + g) > -1.2 : Mapa.ruido(x + g * 50, z, 9) > -0.1) l.pon(x, y + k, z, Mapa.elige(x, k, z, TABLA));
        }
        l.caja(cx - 2, y + 1, cz + 1, cx - 2, y + 2, cz + Math.min(3, b - 1), Blocks.POLISHED_DEEPSLATE);
        // La escalera cambia de lado en cada piso.
        for (int n = 0; n < pisos - 1; n++) {
            int s = n % 2 == 0 ? 1 : -1, z0 = cz + (s > 0 ? -b + 1 : b - 2), base = y + n * 5;
            for (int k = 1; k <= 5; k++) {
                int x = cx + s * (a - 1 - k);
                l.caja(x, base + 1, z0, x, base + 8, z0 + 1, Blocks.AIR);
                l.caja(x, base + 1, z0, x, base + k, z0 + 1, Blocks.DEEPSLATE_TILES);
            }
            int fin = cx + s * (a - 7);
            l.caja(Math.min(fin, cx), base + 5, z0, Math.max(fin, cx), base + 5, z0 + 1, Blocks.SPRUCE_PLANKS);
            l.pon(cx, base + 5, cz, Blocks.SPRUCE_PLANKS);
            l.pon(cx, base + 4, cz, FAROL);
        }
    }

    /** Grupos de tumbas, cada uno girado a su manera y con restos de tapia por un lado o dos. */
    private static void tumbas(Lienzo l, Zona q, int x, int z, Random r) {
        if (q != Zona.CEMENTERIO || Parajes.de(x, z) != Paraje.TUMBAS || !libre(x, z, 8) || r.nextInt(6) == 0) return;
        double a = Mapa.ruido(x + 900, z, 120) * 2.2 + r.nextDouble() * 0.5, dx = Math.cos(a), dz = Math.sin(a);
        int filas = 2 + r.nextInt(2), largo = 3 + r.nextInt(3);
        for (int i = 0; i < largo; i++) for (int j = 0; j < filas; j++) {
            double u = (i - (largo - 1) / 2.0) * 3.4 + r.nextDouble() * 0.8, v = (j - (filas - 1) / 2.0) * 4.6 + r.nextDouble() * 0.8;
            Flora.lapida(l, (int) Math.round(x + dx * u - dz * v), (int) Math.round(z + dz * u + dx * v), r);
        }
        double n = largo * 1.7 + 1.5, m = filas * 2.3 + 1.5;
        if (r.nextInt(3) > 0) muro(l, x - dx * n - dz * m, z - dz * n + dx * m, x + dx * n * 0.4 - dz * m, z + dz * n * 0.4 + dx * m, 2, 1, MURO);
        if (r.nextInt(3) == 0) muro(l, x + dx * n + dz * m, z + dz * n - dx * m, x + dx * n - dz * m * 0.3, z + dz * n + dx * m * 0.3, 2, 1, MURO);
        if (r.nextInt(3) == 0) farola(l, (int) Math.round(x + dx * n), (int) Math.round(z + dz * n), Blocks.STONE_BRICK_WALL, Blocks.SOUL_LANTERN);
    }

    /** Puerta de piedra en la falda de cada túmulo, con una cámara pequeña detrás que lo cruza de lado a lado. */
    private static void tumulos(Lienzo l) {
        for (int i = -10; i <= 9; i++) for (int j = -1; j <= 14; j++) {
            if (Mapa.azar(j, 42, i) < 0.22) continue;
            int x = (int) Math.round(Parajes.bultoX(i, j, 36, 2)), z = (int) Math.round(Parajes.bultoZ(i, j, 36, 2)), h = Mapa.altura(x, z);
            if (!l.toca(x, z, 13) || Mapa.zona(x, z) != Zona.CEMENTERIO || Parajes.de(x, z) != Paraje.TUMULOS || !libre(x, z, 9) || h - Mapa.altura(x, z + 12) < 4 || h - Mapa.altura(x, z - 12) < 4) continue;
            int y = Math.max(Mapa.altura(x, z + 11), Mapa.altura(x, z - 11));
            for (int d = -11; d <= 11; d++) for (int w = -2; w <= 2; w++) for (int k = 0; k <= 4; k++) {
                int px = x + w, pz = z + d;
                if (Mapa.altura(px, pz) < y + k && k > 0 && Math.abs(d) > 9) continue;
                boolean hueco = Math.abs(w) < 2 && k > 0 && k < 4;
                if (hueco || Mapa.altura(px, pz) >= y + k - 1) l.pon(px, y + k, pz, hueco ? Blocks.AIR : Mapa.elige(px, k, pz, MURO));
            }
            l.pon(x + 1, y + 1, z, Blocks.BONE_BLOCK);
            l.pon(x + 1, y + 2, z, Blocks.SOUL_LANTERN);
        }
    }

    /** Plataformas de setas a la misma altura que se tocan entre sí, con dos subidas en espiral. */
    private static void hongos(Lienzo l, Zona q, int x, int z, Random r) {
        if (q != Zona.HONGOS || Parajes.de(x, z) != Paraje.SOMBREROS || !libre(x, z, 13)) return;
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
        if (q != Zona.PANTANO || Parajes.de(x, z) == Paraje.TURBERA) return;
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
        if (q != Zona.HUESOS || Parajes.de(x, z) == Paraje.SALAR || Parajes.de(x, z) == Paraje.AGUJAS || !libre(x, z, 13)) return;
        Obras.costillas(l, x, Mapa.altura(x, z) - 1, z, 3 + r.nextInt(3), 8, 7, 1);
    }

    /** Raíces en arco: por debajo se pasa, por encima se sube, y las bases tapan a quien se pegue a ellas. */
    private static void raices(Lienzo l, Zona q, int x, int z, Random r) {
        if (q != Zona.CARMESI || r.nextInt(3) == 0 || Parajes.de(x, z) != Paraje.RAIGAMBRE && r.nextInt(3) > 0 || Parajes.de(x, z) == Paraje.AZUL || !libre(x, z, 7)) return;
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
            case HIELO -> Parajes.de(x, z) == Paraje.TAIGA ? new Block[]{Blocks.STONE, Blocks.COBBLESTONE} : null;
            case CENIZA -> Mapa.lejos(q, x, z) < 72 ? null : new Block[]{Blocks.BASALT, Blocks.SMOOTH_BASALT, Blocks.POLISHED_BASALT};
            case HUESOS -> new Block[]{Blocks.BONE_BLOCK};
            case CIUDAD -> Mapa.lejos(q, x, z) < BARRIO && Parajes.de(x, z) != Paraje.PARQUE ? null : CASA;
            case DESIERTO -> new Block[]{Blocks.RED_SANDSTONE, Blocks.CUT_RED_SANDSTONE};
            case BOSQUE -> new Block[]{Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE};
            case CEMENTERIO -> Parajes.de(x, z) == Paraje.TUMBAS ? null : MURO;
            case HONGOS -> new Block[]{Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE};
            case CARMESI -> new Block[]{Blocks.BLACKSTONE, Blocks.POLISHED_BLACKSTONE};
            case CRISTAL -> new Block[]{Blocks.SMOOTH_BASALT, Blocks.CALCITE};
            default -> null;
        };
        if (m == null || !libre(x, z, 6) || Mapa.mojado(x, z)) return;
        double a = r.nextDouble() * Math.PI, n = 2 + r.nextDouble() * 2, dx = Math.cos(a) * n, dz = Math.sin(a) * n;
        muro(l, x - dx, z - dz, x + dx, z + dz, 2 + r.nextInt(2), 1, m);
        // En ángulo, para que no baste con rodearlo por un lado.
        if (r.nextBoolean()) muro(l, x + dx, z + dz, x + dx - dz * 0.8, z + dz + dx * 0.8, 2, 1, m);
    }
}
