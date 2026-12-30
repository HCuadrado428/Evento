package com.hcuadrado428.purgatorio.mapa;

import com.hcuadrado428.purgatorio.mapa.Parajes.Paraje;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

/** Sitios que se reconocen de lejos, uno por bioma además del edificio grande: sirven para citarse sin mapa. */
enum Hito {
    MENHIRES(Paraje.CLAROS, 18, 2), PUENTE_ROTO(-60, rioEn(-60, 380, 470), 17, Double.NaN), RELOJ(Paraje.MERCADO, 24, 1), CORRO(Paraje.CORROS, 19, 1),
    BARCO(Paraje.LAGUNA, 22, Double.NaN), PORTICO(Paraje.TENTACULOS, 16, 4), GALEON(Paraje.VENTISQUERO, 24, 3), GEODA(Paraje.GEODAS, 24, 4),
    MANO(Paraje.SALAR, 17, 1), OASIS(Paraje.ARENAL, 24, 1), ORGANO(Paraje.COLUMNAS, 22, 2), HONGO_AZUL(Paraje.AZUL, 16, 3);

    private static final BlockState FAROL = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
    private static final Block[] CASCO = {Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS};

    final int x, z, radio;
    /** Altura a la que se allana el terreno, desde el suelo del mapa, o NaN si se deja como está. */
    private final double plano;

    Hito(Paraje p, int radio, double plano) {
        this(Parajes.centroX(p), Parajes.centroZ(p), radio, plano);
    }

    Hito(int x, int z, int radio, double plano) {
        this.x = x;
        this.z = z;
        this.radio = radio;
        this.plano = plano;
    }

    /** Por dónde pasa el río en esa línea. */
    private static int rioEn(int x, int desde, int hasta) {
        int mejor = desde;
        double d = 1e9;
        for (int z = desde; z <= hasta; z++) {
            Cauces.Punto p = Cauces.cerca(x, z);
            if (p.rio() && p.d() < d) {
                d = p.d();
                mejor = z;
            }
        }
        return mejor;
    }

    String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    static double asentar(double h, int x, int z) {
        for (Hito q : values()) {
            double d = Math.hypot(x - q.x, z - q.z);
            if (d > q.radio + 24 || Double.isNaN(q.plano)) continue;
            h = q.plano + (h - q.plano) * Mapa.suave(q.radio * 0.8, q.radio + 24, d);
            if (q == GEODA) h -= 8 * (1 - Mapa.suave(6, 17, d));
            if (q == OASIS) h -= 9 * (1 - Mapa.suave(4, 15, d + Mapa.ruido(x, z, 14) * 3));
        }
        return h;
    }

    void construir(Lienzo l) {
        Random r = Lienzo.azar(x, z, 97);
        int y = Mapa.altura(x, z);
        switch (this) {
            case MENHIRES -> {
                for (int i = 0; i < 9; i++) {
                    double a = i * Math.PI * 2 / 9 + r.nextDouble() * 0.2, n = 14 + r.nextDouble() * 1.5;
                    int px = (int) Math.round(x + Math.cos(a) * n), pz = (int) Math.round(z + Math.sin(a) * n), h = Mapa.altura(px, pz), alto = 4 + r.nextInt(4);
                    if (i == 4) l.linea(px, h + 1.2, pz, px + 5, h + 1.2, pz + 2, 1.1, 1, Blocks.MOSSY_COBBLESTONE);
                    else for (int k = -1; k <= alto; k++) l.disco(px, h + k, pz, k > alto - 2 ? 1 : 1.5, Blocks.STONE, Blocks.STONE, Blocks.MOSSY_COBBLESTONE, Blocks.ANDESITE);
                }
                // Dólmen en el centro.
                for (int s = -1; s <= 1; s += 2) l.caja(x + s * 3 - 1, y, z - 2, x + s * 3, y + 3, z + 2, Blocks.STONE);
                l.caja(x - 5, y + 4, z - 3, x + 4, y + 4, z + 3, Blocks.MOSSY_COBBLESTONE);
                l.caja(x - 4, y + 5, z - 2, x + 3, y + 5, z + 2, Blocks.MOSS_BLOCK);
            }
            case PUENTE_ROTO -> {
                // Dos arcos de piedra desde cada orilla que no llegan a tocarse.
                int alto = Mapa.AGUA + 15;
                for (int d = -34; d <= 34; d++) for (int w = -3; w <= 3; w++) {
                    int px = x + w, pz = z + d;
                    if (!l.dentro(px, pz) || Math.abs(d + Mapa.azar(px, 3, 0) * 3 - 1) < 5) continue;
                    int h = Mapa.altura(px, pz), sube = alto - Math.max(0, Math.abs(d) - 15) * 12 / 19;
                    if (sube <= h) continue;
                    double arco = Math.abs(Math.floorMod(d + 5, 20) - 10) / 10.0;
                    int bajo = sube - 1 - (int) Math.round(6 * Math.pow(arco, 3));
                    for (int k = arco > 0.8 ? h : bajo; k <= sube; k++) l.pon(px, k, pz, Mapa.elige(px, k, pz, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS));
                    if (Math.abs(w) == 3 && Math.floorMod(d, 6) != 0) l.caja(px, sube + 1, pz, px, sube + 1, pz, Blocks.STONE_BRICK_WALL);
                    if (Math.abs(w) == 3 && Math.abs(d) == 14) {
                        l.caja(px, sube + 1, pz, px, sube + 4, pz, Blocks.STONE_BRICKS);
                        l.pon(px, sube + 5, pz, Blocks.LANTERN);
                    }
                }
                // Los trozos caídos hacen de vado.
                for (int k = 0; k < 7; k++) Flora.roca(l, x - 4 + r.nextInt(9), Mapa.AGUA - 1, z - 8 + k * 3, 2.1, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS);
            }
            case RELOJ -> {
                // Torre del reloj partida: el pie en un lado de la plaza y lo de arriba tumbado sobre ella.
                for (int k = 0; k <= 13; k++) for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                    boolean muro = Math.max(Math.abs(dx), Math.abs(dz)) == 4, puerta = k > 0 && k < 5 && Math.min(Math.abs(dx), Math.abs(dz)) < 2;
                    if (!muro) l.pon(x - 13 + dx, y + k, z + dz, k == 0 ? Blocks.DEEPSLATE_TILES : Blocks.AIR);
                    else if (!puerta && k <= 10 + Math.sin(dx * 0.9 + dz * 1.7) * 3) l.pon(x - 13 + dx, y + k, z + dz, Mapa.elige(dx, k, dz, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS));
                }
                for (int d = -6; d <= 15; d++) for (int a = -4; a <= 4; a++) for (int b = 0; b <= 8; b++) {
                    boolean casco = Math.abs(a) == 4 || b == 0 || b == 8, hueco = Mapa.ruido3(d, b * 2, a, 5) > 0.35 && b > 0;
                    if (casco && !hueco && !(d % 7 == 1 && b > 0 && b < 4)) l.pon(x + d, y + b, z + a, Mapa.elige(d, b, a, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.POLISHED_DEEPSLATE));
                    else if (!casco) l.pon(x + d, y + b, z + a, Blocks.AIR);
                }
                for (int a = -3; a <= 3; a++) for (int b = 1; b <= 7; b++) if (Math.hypot(a, b - 4) < 3.6 && Math.hypot(a, b - 4) > 2.4) l.pon(x + 15, y + b, z + a, Blocks.GOLD_BLOCK);
                l.linea(x + 17, y + 4, z, x + 22, y + 1, z, 3, 0, Blocks.DEEPSLATE_TILES);
                l.pon(x + 4, y + 7, z, FAROL);
            }
            case CORRO -> {
                for (int i = 0; i < 14; i++) {
                    double a = i * Math.PI / 7 + r.nextDouble() * 0.15, n = 15 + r.nextDouble() * 2;
                    int px = (int) Math.round(x + Math.cos(a) * n), pz = (int) Math.round(z + Math.sin(a) * n);
                    if (i % 7 != 3) Flora.seta(l, px, Mapa.altura(px, pz), pz, 3 + r.nextInt(5), 2 + i % 3, i % 2 == 0);
                }
                l.disco(x, y, z, 5.5, Blocks.MOSS_BLOCK);
                l.disco(x, y, z, 1.5, Blocks.SHROOMLIGHT);
            }
            case BARCO -> barco(l, Mapa.AGUA - 3, CASCO, Blocks.SPRUCE_LOG, Blocks.MOSS_BLOCK);
            case GALEON -> barco(l, y - 1, new Block[]{Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.PACKED_ICE}, Blocks.DARK_OAK_LOG, Blocks.SNOW_BLOCK);
            case PORTICO -> {
                for (int dx = -11; dx <= 11; dx++) for (int k = -1; k <= 21; k++) for (int dz = -2; dz <= 2; dz++) {
                    boolean marco = Math.abs(dx) > 7 || k > 16 || k < 1, falta = Mapa.ruido3(dx, k, dz * 3, 6) > 0.42 && k > 9;
                    if (!marco || falta || k < 1 && Math.abs(dx) <= 7 && Math.abs(dz) == 2) continue;
                    l.pon(x + dx, y + k, z + dz, Math.abs(dx) == 8 || k == 17 ? Blocks.CHISELED_DEEPSLATE : Mapa.elige(dx, k, dz, Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_TILES, Blocks.SCULK));
                }
                for (int s = -1; s <= 1; s += 2) {
                    Flora.tentaculo(l, x + s * 14, Mapa.altura(x + s * 14, z + 4), z + 4, 13, r);
                    l.caja(x + s * 6, y + 1, z + 6, x + s * 6, y + 2, z + 6, Blocks.POLISHED_DEEPSLATE);
                    l.pon(x + s * 6, y + 3, z + 6, Blocks.SEA_LANTERN);
                }
            }
            case GEODA -> {
                // Media geoda abierta: cáscara de basalto, capa blanca y cristales hacia dentro, con dos entradas.
                for (int dx = -19; dx <= 19; dx++) for (int dz = -19; dz <= 19; dz++) {
                    if (!l.dentro(x + dx, z + dz)) continue;
                    double a = Math.atan2(dz, dx), d = Math.hypot(dx, dz);
                    int base = Mapa.altura(x + dx, z + dz);
                    for (int k = -2; k <= 17; k++) {
                        double e = Math.sqrt(d * d + (y + k - (y + 6)) * (y + k - (y + 6)) * 1.5) + Mapa.ruido3(dx, k, dz, 8) * 1.4;
                        if (e < 14 || e > 18.4 || Math.abs(Math.sin(a)) < 0.33 && k < 13 || k > 11 + 4 * Math.sin(a * 2 + 1) || y + k < base - 2) continue;
                        l.pon(x + dx, y + k, z + dz, e > 16.6 ? Blocks.SMOOTH_BASALT : e > 15.4 ? Blocks.CALCITE : Blocks.AMETHYST_BLOCK);
                    }
                }
                for (int i = 0; i < 6; i++) {
                    double a = i * 1.047 + 0.52;
                    Flora.cristal(l, x + Math.cos(a) * 11, y, z + Math.sin(a) * 11, x + Math.cos(a) * 6, y + 8 + r.nextInt(5), z + Math.sin(a) * 6, 1.4);
                }
                l.disco(x, y, z, 2.4, Blocks.PEARLESCENT_FROGLIGHT, Blocks.AMETHYST_BLOCK, Blocks.CALCITE);
            }
            case MANO -> {
                // Una mano enorme que sale del salar.
                l.linea(x, y - 3, z + 3, x, y + 7, z, 3, 3.4, Blocks.BONE_BLOCK);
                for (int i = 0; i < 5; i++) {
                    double a = (i - 2) * 0.42, largo = i == 0 ? 8 : 11 + (i == 2 ? 3 : i == 4 ? -2 : 1), bx = x + (i - 2) * 1.7, cx = bx + Math.sin(a) * largo * 0.6, cy = y + 9 + largo * 0.75;
                    l.linea(bx, y + 8, z, cx, cy, z - 2, 1.4, 1.2, Blocks.BONE_BLOCK);
                    l.linea(cx, cy, z - 2, cx + Math.sin(a) * largo * 0.3, cy + largo * 0.15, z - 8, 1.2, 0.8, Blocks.BONE_BLOCK);
                }
            }
            case OASIS -> {
                BlockState hoja = Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
                for (int dx = -23; dx <= 23; dx++) for (int dz = -23; dz <= 23; dz++) {
                    int px = x + dx, pz = z + dz;
                    if (!l.dentro(px, pz) || Math.hypot(dx, dz) + Mapa.ruido(px, pz, 11) * 4 > 21 || Mapa.mojado(px, pz)) continue;
                    int h = Mapa.altura(px, pz);
                    l.pon(px, h, pz, Blocks.GRASS_BLOCK);
                    double a = Mapa.azar(px, 8, pz);
                    if (a < 0.22) l.pon(px, h + 1, pz, a < 0.04 ? Blocks.FERN : Blocks.GRASS);
                }
                for (int i = 0; i < 9; i++) {
                    double a = i * 0.698 + r.nextDouble() * 0.3, n = 16 + r.nextDouble() * 3, tx = (r.nextDouble() - 0.5) * 5, tz = (r.nextDouble() - 0.5) * 5;
                    int px = (int) Math.round(x + Math.cos(a) * n), pz = (int) Math.round(z + Math.sin(a) * n), h = Mapa.altura(px, pz), alto = 7 + r.nextInt(5);
                    l.linea(px + 0.5, h, pz + 0.5, px + tx, h + alto, pz + tz, 0, 0, Blocks.JUNGLE_LOG);
                    // Palmera: hojas largas que caen.
                    for (int k = 0; k < 7; k++) for (int d = 0; d <= 4; d++) {
                        double b = k * 0.898;
                        l.siAire((int) Math.floor(px + tx + Math.cos(b) * d), h + alto + 1 - (d > 2 ? d - 2 : 0), (int) Math.floor(pz + tz + Math.sin(b) * d), hoja);
                    }
                }
            }
            case ORGANO -> {
                // Pared de columnas de basalto que sube y baja como los tubos de un órgano.
                for (int dx = -20; dx <= 20; dx++) for (int dz = -9; dz <= 9; dz++) {
                    int px = x + dx, pz = z + dz + (int) Math.round(5 * Math.cos(dx / 9.0));
                    if (!l.dentro(px, pz)) continue;
                    int cx = Math.floorDiv(dx, 3), cz = Math.floorDiv(dz + (cx & 1), 3);
                    double lomo = 1 - Math.pow(cz / 3.2, 2);
                    boolean paso = Math.abs(Math.abs(dx) - 7) < 2;
                    int alto = (int) Math.round(lomo * (9 + 9 * Math.abs(Math.cos(cx * 0.55)) + Mapa.azar(cx, 3, cz) * 5));
                    if (alto < 1 || paso) continue;
                    int h = Mapa.altura(px, pz);
                    l.caja(px, h, pz, px, h + alto, pz, (cx + cz & 3) == 0 ? Blocks.POLISHED_BASALT : Blocks.BASALT);
                }
            }
            case HONGO_AZUL -> {
                Flora.hongo(l, x, y, z, 27, 9, r, true);
                Flora.hongo(l, x + 10, Mapa.altura(x + 10, z + 6), z + 6, 14, 4.5, r, true);
                Flora.hongo(l, x - 11, Mapa.altura(x - 11, z + 4), z + 4, 18, 5, r, true);
            }
        }
    }

    /** Barco de madera varado y escorado, con la bodega abierta por los dos lados. */
    private void barco(Lienzo l, int y, Block[] casco, Block palo, Block encima) {
        for (int d = -21; d <= 21; d++) {
            double t = d / 21.0, ancho = 6.2 * Math.pow(Math.max(0, 1 - Math.pow(Math.abs(t), t > 0 ? 2.2 : 3.4)), 0.7);
            int quilla = (int) Math.round(3 * Math.pow(Math.abs(t), 3)), borda = 7 + (int) Math.round(3 * t * t) + (d < -12 ? 3 : 0);
            for (int a = -7; a <= 7; a++) {
                if (!l.dentro(x + d, z + a) || Math.abs(a) > ancho) continue;
                boolean costado = Math.abs(a) > ancho - 1.15, brecha = Math.abs(d - 4) < 3 || d == -9 || d == -8;
                for (int k = quilla; k <= borda; k++) {
                    int v = y + k + (int) Math.round(a * 0.22);
                    boolean cubierta = k == (d < -12 ? 9 : 6), fondo = k == quilla || k < 2.2 * Math.pow(Math.abs(a) / Math.max(1, ancho), 2) * 1.6;
                    if (fondo || costado && !(brecha && k > 1 && k < 5) || cubierta && !(Math.abs(a) < 2 && Math.abs(d + 3) < 3) && Mapa.ruido3(d, 3, a, 5) < 0.45) l.pon(x + d, v, z + a, Mapa.elige(d, k, a, casco));
                    else l.pon(x + d, v, z + a, Blocks.AIR);
                }
                if (costado && Mapa.azar(d, 5, a) < 0.35) l.pon(x + d, y + borda + 1 + (int) Math.round(a * 0.22), z + a, encima);
            }
        }
        l.linea(x + 7, y + 2, z, x + 9, y + 23, z + 6, 0.8, 0, palo);
        l.linea(x + 8, y + 15, z - 4, x + 9, y + 15, z + 12, 0, 0, palo);
        l.linea(x - 8, y + 2, z, x - 10, y + 13, z + 3, 0.8, 0.6, palo);
        // Escalera de peldaños de la bodega a la cubierta.
        for (int k = 1; k <= 6; k++) l.caja(x - 6 + k, y + 2, z - 1, x - 6 + k, y + k, z + 1, Mapa.elige(k, 1, 0, casco));
        l.caja(x + 8, y + 1, z - 1, x + 12, y + 1, z + 1, casco[0]);
        l.pon(x + 12, y + 5, z, FAROL);
        l.pon(x - 14, y + 7, z - 1, FAROL);
    }

    /** Dónde va su cofre. */
    void cofre(Obras.PonCofre c) {
        int y = Mapa.altura(x, z);
        switch (this) {
            case MENHIRES -> c.en(x, y + 1, z);
            case PUENTE_ROTO -> c.en(x + 1, Mapa.AGUA + 16, z + 9);
            case RELOJ -> c.en(x + 6, y + 1, z);
            case BARCO -> c.en(x + 10, Mapa.AGUA - 1, z);
            case GALEON -> c.en(x + 10, y + 1, z);
            case PORTICO -> c.en(x, y + 1, z);
            case MANO -> c.en(x + 6, Mapa.altura(x + 6, z + 4) + 1, z + 4);
            case OASIS -> c.en(x + 18, Mapa.altura(x + 18, z) + 1, z);
            case ORGANO -> c.en(x, Mapa.altura(x, z - 8) + 1, z - 8);
            case HONGO_AZUL -> c.en(x, Mapa.altura(x, z - 7) + 1, z - 7);
            default -> c.en(x + 5, Mapa.altura(x + 5, z + 2) + 1, z + 2);
        }
    }
}
