package com.hcuadrado428.purgatorio.mapa;

import com.hcuadrado428.purgatorio.Cofres.Tipo;
import com.hcuadrado428.purgatorio.mapa.Mapa.Sitio;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.Random;

/** Construcciones del mapa. Todas usan solo bloques vanilla. */
final class Obras {
    interface PonCofre {
        void en(int x, int y, int z, Tipo tipo);
    }

    private static final Block[] PIEDRA = {Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS};
    private static final Block[] NEGRA = {Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS};
    private static final Block[] LOSA = {Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES};
    private static final Block[] VIEJA = {Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.COBBLESTONE};

    private Obras() {}

    static void construir(Lienzo l, Sitio s) {
        Random r = Lienzo.azar(s.x(), s.z(), 21);
        int x = s.x(), y = s.y(), z = s.z();
        switch (s.obra()) {
            case RUINA -> ruina(l, x, y, z, 4 + (x & 1), 3 + (z & 1), r);
            case TORRE -> torre(l, x, y, z);
            case MAUSOLEO -> mausoleo(l, x, y, z);
            case TUMBAS -> tumbas(l, x, z, r);
            case SANTUARIO -> santuario(l, x, y, z, r);
            case COSTILLAS -> {
                costillas(l, x, y, z + 2, 4, 8, 6, 0.9);
                l.linea(x + 0.5, y + 8.5, z - 6, x + 0.5, y + 6, z - 9, 0.9, 0.9, Blocks.BONE_BLOCK);
                craneo(l, x, y + 1, z - 12, 0.42);
            }
            case PICOS -> picos(l, x, z, r);
            case CHOZA -> choza(l, x, Mapa.AGUA + 3, z);
            case CAMPAMENTO -> campamento(l, x, y, z);
            case GRAN_ARBOL -> granArbol(l, x, y, z);
            case CATEDRAL -> catedral(l, x, y, z);
            case VOLCAN -> forja(l, x, z);
            case CIUDADELA -> ciudadela(l, x, y, z);
            case ESQUELETO -> esqueleto(l, x, y, z);
            case ALDEA -> aldea(l, x, z);
            case PLAZA -> plaza(l, y);
        }
    }

    /** Mismas posiciones que dejan libres las construcciones de abajo. */
    static void cofres(Sitio s, PonCofre c) {
        int x = s.x(), y = s.y(), z = s.z();
        Random r = Lienzo.azar(x, z, 33);
        switch (s.obra()) {
            case RUINA -> c.en(x - 2, y + 1, z - 1, r.nextInt(4) == 0 ? Tipo.RARO : Tipo.COMUN);
            case TORRE -> {
                c.en(x - 2, y + 1, z + 1, Tipo.COMUN);
                c.en(x + 1, y + 15, z + 1, Tipo.RARO);
            }
            case MAUSOLEO -> c.en(x, y + 2, z + 2, r.nextInt(3) == 0 ? Tipo.RARO : Tipo.COMUN);
            case TUMBAS -> c.en(x, Math.max(Mapa.altura(x, z), Mapa.AGUA) + 1, z, Tipo.COMUN);
            case SANTUARIO -> c.en(x + 2, y + 2, z, Tipo.COMUN);
            case COSTILLAS -> c.en(x, y + 1, z, Tipo.COMUN);
            case PICOS -> c.en(x, Math.max(Mapa.altura(x, z), Mapa.AGUA) + 1, z, Tipo.COMUN);
            case CHOZA -> c.en(x - 1, Mapa.AGUA + 4, z - 1, r.nextInt(4) == 0 ? Tipo.RARO : Tipo.COMUN);
            case CAMPAMENTO -> c.en(x + 4, y + 1, z, Tipo.COMUN);
            case GRAN_ARBOL -> {
                c.en(x - 2, y + 1, z, Tipo.RARO);
                c.en(x + 4, y + 25, z + 4, Tipo.LEGENDARIO);
            }
            case CATEDRAL -> {
                c.en(x, y + 4, z - 19, Tipo.LEGENDARIO);
                c.en(x - 8, y + 2, z + 4, Tipo.RARO);
                c.en(x + 8, y + 2, z - 6, Tipo.COMUN);
                c.en(x + 8, y + 2, z + 14, Tipo.COMUN);
            }
            case VOLCAN -> c.en(x, Mapa.nivelLava() + 2, z, Tipo.LEGENDARIO);
            case CIUDADELA -> {
                c.en(x + 3, y + 1, z + 3, Tipo.COMUN);
                c.en(x - 3, y + 8, z + 3, Tipo.RARO);
                c.en(x + 3, y + 22, z - 3, Tipo.LEGENDARIO);
                for (int[] q : CASAS) c.en(x + q[0] - 2, y + 1, z + q[1] - 1, Tipo.COMUN);
            }
            case ESQUELETO -> {
                c.en(x, y + 9, z - 37, Tipo.LEGENDARIO);
                c.en(x, y + 1, z - 6, Tipo.RARO);
                c.en(x, y + 1, z + 14, Tipo.COMUN);
            }
            case ALDEA -> {
                c.en(x - 1, Mapa.AGUA + 4, z - 1, Tipo.LEGENDARIO);
                for (int i = 0; i < 5; i++) c.en(aldeaX(x, i) - 1, Mapa.AGUA + 4, aldeaZ(z, i) - 1, i % 2 == 0 ? Tipo.COMUN : Tipo.RARO);
            }
            case PLAZA -> {
                c.en(-14, y + 1, 14, Tipo.RARO);
                c.en(14, y + 1, -14, Tipo.RARO);
                c.en(0, y + 1, 17, Tipo.LEGENDARIO);
            }
        }
    }

    private static BlockState losa(Block b, boolean arriba) {
        return b.defaultBlockState().setValue(SlabBlock.TYPE, arriba ? SlabType.TOP : SlabType.BOTTOM);
    }

    private static BlockState peldano(Block b, Direction sube) {
        return b.defaultBlockState().setValue(StairBlock.FACING, sube);
    }

    private static final BlockState FAROL_COLGADO = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);

    // ---------------------------------------------------------------- vegetación

    static void arbol(Lienzo l, int x, int h, int z, Random r, boolean pantano) {
        Block tronco = pantano ? Blocks.MANGROVE_LOG : r.nextInt(3) == 0 ? Blocks.STRIPPED_DARK_OAK_LOG : Blocks.DARK_OAK_LOG;
        int alto = 6 + r.nextInt(7);
        double ix = (r.nextDouble() - 0.5) * 3, iz = (r.nextDouble() - 0.5) * 3;
        l.linea(x + 0.5, h, z + 0.5, x + 0.5 + ix, h + alto, z + 0.5 + iz, alto > 9 ? 1 : 0, 0, tronco);
        int ramas = 3 + r.nextInt(3);
        for (int i = 0; i < ramas; i++) {
            double t = 0.45 + 0.5 * i / ramas, a = r.nextDouble() * Math.PI * 2, n = 2.5 + r.nextDouble() * 3.5;
            double bx = x + 0.5 + ix * t, by = h + alto * t, bz = z + 0.5 + iz * t;
            l.linea(bx, by, bz, bx + Math.cos(a) * n, by + 1 + r.nextDouble() * 3, bz + Math.sin(a) * n, 0, 0, tronco);
        }
        if (pantano) for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2 + 0.6;
            l.linea(x + 0.5, h + 3, z + 0.5, x + 0.5 + Math.cos(a) * 3, h, z + 0.5 + Math.sin(a) * 3, 0, 0, Blocks.MANGROVE_ROOTS);
        }
    }

    private static void granArbol(Lienzo l, int cx, int y, int cz) {
        Random r = Lienzo.azar(cx, cz, 77);
        for (int i = 0; i < 9; i++) {
            double a = i * Math.PI * 2 / 9 + r.nextDouble() * 0.3, n = 13 + r.nextDouble() * 11;
            l.linea(cx, y + 7, cz, cx + Math.cos(a) * n * 0.5, y + 3, cz + Math.sin(a) * n * 0.5, 2.6, 2, Blocks.DARK_OAK_WOOD);
            l.linea(cx + Math.cos(a) * n * 0.5, y + 3, cz + Math.sin(a) * n * 0.5, cx + Math.cos(a) * n, y - 1, cz + Math.sin(a) * n, 2, 1, Blocks.DARK_OAK_WOOD);
        }
        for (int k = 0; k <= 44; k++) l.disco(cx, y + k, cz, 7.4 - k * 0.11 + (k < 8 ? (8 - k) * 0.35 : 0), Blocks.DARK_OAK_LOG);
        for (int i = 0; i < 16; i++) {
            double a = i * 2.4, k = 20 + i * 1.6, n = 19 - i * 0.55;
            double mx = cx + Math.cos(a) * n * 0.55, mz = cz + Math.sin(a) * n * 0.55, my = y + k + 4;
            l.linea(cx, y + k, cz, mx, my, mz, 2, 1.4, Blocks.DARK_OAK_WOOD);
            l.linea(mx, my, mz, cx + Math.cos(a + 0.25) * n, my + 5, cz + Math.sin(a + 0.25) * n, 1.4, 0, Blocks.DARK_OAK_WOOD);
            l.linea(mx, my, mz, mx + Math.cos(a - 0.9) * n * 0.45, my + 4, mz + Math.sin(a - 0.9) * n * 0.45, 1, 0, Blocks.DARK_OAK_WOOD);
        }
        // Hueco interior con escala hasta un mirador.
        l.disco(cx, y, cz, 4, Blocks.ROOTED_DIRT, Blocks.COARSE_DIRT);
        for (int k = 1; k <= 24; k++) l.disco(cx, y + k, cz, k < 7 ? 4 : 2.3, Blocks.AIR);
        for (int d = 0; d <= 13; d++) l.caja(cx - 1, y + 1, cz + d, cx + 1, y + 4, cz + d, Blocks.AIR);
        l.caja(cx, y + 1, cz - 5, cx, y + 24, cz - 3, Blocks.DARK_OAK_LOG);
        l.escala(cx, y + 1, y + 24, cz - 2, Direction.SOUTH);
        l.disco(cx, y + 24, cz, 8.5, Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS);
        for (int k = 25; k <= 28; k++) l.disco(cx, y + k, cz, 8.5, Blocks.AIR);
        for (int k = 25; k <= 28; k++) l.disco(cx, y + k, cz + 1, 1.5, Blocks.DARK_OAK_LOG);
        l.pon(cx, y + 24, cz - 2, Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.SOUTH));
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12;
            if (i % 6 != 0) l.pon((int) Math.round(cx + Math.cos(a) * 8), y + 25, (int) Math.round(cz + Math.sin(a) * 8), Blocks.DARK_OAK_FENCE);
        }
        l.pon(cx - 5, y + 25, cz, Blocks.SOUL_LANTERN);
        l.pon(cx + 3, y + 1, cz, Blocks.SOUL_LANTERN);
    }

    // ---------------------------------------------------------------- pequeñas

    /** Casa derruida de (2a+1) x (2b+1). */
    private static void ruina(Lienzo l, int cx, int y, int cz, int a, int b, Random r) {
        l.solar(cx - a, cz - b, cx + a, cz + b, y, 7, Blocks.DEEPSLATE_TILES);
        double g = r.nextDouble() * 6;
        for (int x = cx - a; x <= cx + a; x++) {
            for (int z = cz - b; z <= cz + b; z++) {
                boolean ex = Math.abs(x - cx) == a, ez = Math.abs(z - cz) == b;
                if (!ex && !ez) continue;
                double onda = Math.sin(Math.atan2(z - cz, x - cx) * 2 + g);
                int alto = (int) Math.round(3.2 + onda * 2.4 + Mapa.azar(x, 1, z) * 1.6);
                if (ex && ez) alto = Math.max(alto + 1, 3);
                for (int k = 1; k <= Math.min(alto, 6); k++) {
                    boolean ventana = k == 2 && !(ex && ez) && Math.floorMod(ex ? z - cz : x - cx, 3) == 0;
                    l.pon(x, y + k, z, ventana ? Blocks.IRON_BARS : ex && ez ? Blocks.POLISHED_DEEPSLATE : Mapa.elige(x, k, z, PIEDRA));
                }
                if (alto >= 5 && !(ex && ez)) l.pon(x, y + Math.min(alto, 6) + 1, z, losa(Blocks.DEEPSLATE_BRICK_SLAB, false));
            }
        }
        l.caja(cx, y + 1, cz + b, cx + 1, y + 3, cz + b, Blocks.AIR);
        for (int x = cx - a + 1; x < cx + a; x++) if (Math.sin((x - cx) * 0.9 + g) > 0.2) for (int z = cz - b + 1; z <= cz; z++) if (Mapa.azar(x, 5, z) < 0.75) l.pon(x, y + 5, z, losa(Blocks.SPRUCE_SLAB, false));
        l.pon(cx + a - 1, y + 1, cz - b + 1, Blocks.BARREL);
        l.pon(cx + a - 1, y + 2, cz - b + 1, Blocks.SOUL_LANTERN);
        l.pon(cx - a + 1, y + 4, cz - b + 1, Blocks.COBWEB);
    }

    private static void torre(Lienzo l, int cx, int y, int cz) {
        l.solar(cx - 3, cz - 3, cx + 3, cz + 3, y, 19, NEGRA);
        for (int k = 1; k <= 14; k++) {
            for (int x = cx - 3; x <= cx + 3; x++) for (int z = cz - 3; z <= cz + 3; z++) {
                boolean ex = Math.abs(x - cx) == 3, ez = Math.abs(z - cz) == 3;
                if (!ex && !ez) continue;
                boolean saetera = (k % 5 == 3) && (x == cx || z == cz);
                l.pon(x, y + k, z, saetera ? Blocks.AIR : ex && ez ? Blocks.POLISHED_BASALT : Mapa.elige(x, k, z, NEGRA));
            }
            if (k % 5 == 4 && k < 14) l.caja(cx - 2, y + k, cz - 2, cx + 2, y + k, cz + 2, Blocks.DARK_OAK_PLANKS);
        }
        l.caja(cx - 4, y + 14, cz - 4, cx + 4, y + 14, cz + 4, Blocks.POLISHED_BLACKSTONE);
        for (int i = -4; i <= 4; i++) for (int[] q : new int[][]{{i, -4}, {i, 4}, {-4, i}, {4, i}}) {
            l.pon(cx + q[0], y + 15, cz + q[1], Mapa.elige(cx + q[0], 15, cz + q[1], NEGRA));
            if (Math.floorMod(i, 2) == 0) l.pon(cx + q[0], y + 16, cz + q[1], Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
        }
        l.caja(cx - 1, y + 1, cz + 3, cx + 1, y + 3, cz + 3, Blocks.AIR);
        l.escala(cx, y + 1, y + 14, cz - 2, Direction.SOUTH);
        l.pon(cx + 2, y + 1, cz - 2, Blocks.SOUL_LANTERN);
        for (int[] q : new int[][]{{-4, -4}, {4, 4}}) l.pon(cx + q[0], y + 17, cz + q[1], Blocks.SOUL_LANTERN);
    }

    private static void mausoleo(Lienzo l, int cx, int y, int cz) {
        l.solar(cx - 5, cz - 5, cx + 5, cz + 5, y, 10, VIEJA);
        l.caja(cx - 4, y + 1, cz - 4, cx + 4, y + 1, cz + 4, Blocks.POLISHED_DEEPSLATE);
        for (int k = 2; k <= 5; k++) for (int x = cx - 4; x <= cx + 4; x++) for (int z = cz - 4; z <= cz + 4; z++) {
            boolean ex = Math.abs(x - cx) == 4, ez = Math.abs(z - cz) == 4;
            if (ex || ez) l.pon(x, y + k, z, ex && ez ? Blocks.CHISELED_DEEPSLATE : Mapa.elige(x, k, z, LOSA));
        }
        for (int k = 0; k <= 4; k++) for (int x = cx - 5 + k; x <= cx + 5 - k; x++) {
            if (k == 4 && Math.abs(x - cx) > 1) continue;
            for (int z = cz - 5; z <= cz + 5; z++) {
                boolean borde = x == cx - 5 + k || x == cx + 5 - k;
                if (borde && k < 4) l.pon(x, y + 6 + k, z, peldano(Blocks.DEEPSLATE_TILE_STAIRS, x < cx ? Direction.EAST : Direction.WEST));
                else if (Math.abs(z - cz) == 4 || k == 4) l.pon(x, y + 6 + k, z, Mapa.elige(x, k, z, LOSA));
            }
        }
        // La entrada mira al norte; el cofre queda al fondo, tras el sarcófago.
        l.caja(cx - 1, y + 2, cz - 4, cx + 1, y + 4, cz - 4, Blocks.AIR);
        for (int x = cx - 1; x <= cx + 1; x++) l.pon(x, y + 1, cz - 5, peldano(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.SOUTH));
        l.caja(cx - 1, y + 2, cz, cx + 1, y + 2, cz, Blocks.POLISHED_BLACKSTONE);
        l.pon(cx, y + 5, cz, FAROL_COLGADO);
        l.pon(cx, y + 6, cz, Blocks.DEEPSLATE_TILES);
        l.pon(cx - 3, y + 2, cz + 3, Blocks.COBWEB);
    }

    private static void tumbas(Lienzo l, int cx, int cz, Random r) {
        for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) {
            int x = cx + i * 5 + r.nextInt(2), z = cz + j * 5, tipo = r.nextInt(6);
            if ((i == 0 && j == 0) || tipo == 0 || Mapa.camino(x, z) < 5) continue;
            int y = Mapa.altura(x, z);
            if (y < Mapa.AGUA) continue;
            Block lapida = r.nextBoolean() ? Blocks.STONE_BRICK_WALL : Blocks.COBBLED_DEEPSLATE_WALL;
            l.pon(x, y + 1, z, lapida == Blocks.STONE_BRICK_WALL ? Blocks.CHISELED_STONE_BRICKS : Blocks.CHISELED_DEEPSLATE);
            if (tipo > 3) {
                l.pon(x, y + 2, z, lapida);
                l.pon(x, y + 3, z, lapida);
                l.pon(x - 1, y + 3, z, lapida);
                l.pon(x + 1, y + 3, z, lapida);
                l.pon(x, y + 4, z, lapida);
            } else l.pon(x, y + 2, z, losa(Blocks.STONE_BRICK_SLAB, false));
            for (int k = 1; k <= 2; k++) l.pon(x, Mapa.altura(x, z + k), z + k, tipo == 1 ? Blocks.SOUL_SOIL : Blocks.PODZOL);
        }
        for (int i = -13; i <= 13; i++) for (int[] q : new int[][]{{i, -13}, {i, 13}, {-13, i}, {13, i}}) {
            int x = cx + q[0], z = cz + q[1], y = Mapa.altura(x, z);
            if (Math.abs(i) < 2 || Mapa.azar(x, 2, z) < 0.22 || y < Mapa.AGUA) continue;
            l.pon(x, y + 1, z, i % 13 == 0 ? Blocks.STONE_BRICKS : Blocks.IRON_BARS);
            if (i % 13 == 0) l.pon(x, y + 2, z, Blocks.SOUL_LANTERN);
        }
    }

    private static void santuario(Lienzo l, int cx, int y, int cz, Random r) {
        l.solar(cx - 6, cz - 6, cx + 6, cz + 6, y, 6, Blocks.COARSE_DIRT);
        l.disco(cx, y, cz, 6.4, NEGRA);
        l.disco(cx, y + 1, cz, 3.3, Blocks.POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE, Blocks.GILDED_BLACKSTONE);
        for (int i = 0; i < 8; i++) {
            int x = (int) Math.round(cx + Math.cos(i * Math.PI / 4) * 5.4), z = (int) Math.round(cz + Math.sin(i * Math.PI / 4) * 5.4), alto = 2 + r.nextInt(4);
            for (int k = 1; k <= alto; k++) l.pon(x, y + k, z, Blocks.POLISHED_BASALT);
            if (alto == 5) l.pon(x, y + 6, z, Blocks.SOUL_LANTERN);
            else l.pon(x, y + alto + 1, z, losa(Blocks.POLISHED_BLACKSTONE_SLAB, false));
        }
        l.pon(cx, y + 2, cz, Blocks.SOUL_CAMPFIRE);
        l.pon(cx - 2, y + 2, cz, Blocks.SKELETON_SKULL);
    }

    /** Costillar tumbado a lo largo de Z: cada costilla sale de la columna, baja en arco y se cierra al llegar al suelo. */
    private static void costillas(Lienzo l, int cx, int y, int cz, int pares, double alto, double ancho, double grosor) {
        double largo = pares * 2;
        l.linea(cx + 0.5, y + alto + 0.5, cz - largo, cx + 0.5, y + alto + 0.5, cz + largo, grosor, grosor, Blocks.BONE_BLOCK);
        for (int i = 0; i < pares; i++) {
            double z = cz - largo + 2 + i * 4 + 0.5, e = 0.7 + 0.3 * Math.sin(Math.PI * (i + 0.5) / pares);
            // Apófisis de cada vértebra.
            l.linea(cx + 0.5, y + alto + 0.5, z, cx + 0.5, y + alto + 1.5 + grosor, z, 0, 0, Blocks.BONE_BLOCK);
            for (int lado = -1; lado <= 1; lado += 2) {
                double px = cx + 0.5, py = y + alto + 0.5;
                for (int k = 1; k <= 14; k++) {
                    double t = k / 14.0 * 2.55, qx = cx + 0.5 + lado * Math.sin(t) * ancho * e;
                    double qy = y + 0.5 + alto * (Math.cos(t) - Math.cos(2.55)) / (1 - Math.cos(2.55));
                    l.linea(px, py, z, qx, qy, z, k < 11 ? grosor * 0.6 : 0, k < 11 ? grosor * 0.6 : 0, Blocks.BONE_BLOCK);
                    px = qx;
                    py = qy;
                }
            }
        }
    }

    private static double elipse(double x, double y, double z, double cx, double cy, double cz, double rx, double ry, double rz) {
        double a = (x - cx) / rx, b = (y - cy) / ry, c = (z - cz) / rz;
        return a * a + b * b + c * c;
    }

    /**
     * Cráneo de bestia mirando al norte. {@code z0} es la articulación de la mandíbula y {@code f} lo que
     * avanza hacia el hocico; {@code y} es la primera capa sobre el suelo y {@code e} la escala.
     */
    private static void craneo(Lienzo l, int cx, int y, int z0, double e) {
        boolean grande = e == 1;
        Block hueso = Blocks.BONE_BLOCK;
        int n = (int) Math.ceil(11 * e);
        for (int dx = -n; dx <= n; dx++) for (int dz = (int) Math.floor(-9 * e); dz <= Math.ceil(27 * e); dz++) {
            if (!l.dentro(cx + dx, z0 - dz)) continue;
            for (int dy = 0; dy <= 18 * e; dy++) {
                double a = Math.abs(dx) / e, k = dy / e, f = dz / e, t = Math.max(0, Math.min(1, (f - 4) / 20));
                double ancho = 6.6 - 3.3 * t, techo = 14.2 - 5.2 * Math.pow(t, 0.8), suelo = 7.2 - 0.6 * t;
                boolean morro = f >= 4 && f <= 24 && k >= suelo && k <= techo
                        && Math.pow(a / ancho, 2.6) + Math.pow(Math.max(0, k - suelo - 1.5) / (techo - suelo - 1.2), 2.6) <= 1;
                boolean boveda = elipse(a, k, f, 0, 12, -1, 7.4, 6, 8.2) < 1;
                boolean resto = elipse(a, k, f, 0, 7.8, 24, 3.3, 2.1, 2.6) < 1 || elipse(a, k, f, 6, 9.6, 5, 2.5, 1.8, 6.5) < 1
                        || elipse(a, k + (f - 6) * 0.18, f, 4.9, 14.9, 6, 2.6, 1.2, 5) < 1;
                boolean cresta = a <= 1 && f <= 16 && f >= -6 && k > 12 - Math.max(0, f) * 0.2
                        && k <= 15.6 + (dz % 4 == 0 ? 2.2 : 1) * (1 - Math.max(0, f) / 18) - Math.max(0, f - 2) * 0.27;
                if (!morro && !boveda && !resto && !cresta) continue;
                boolean cuenca = elipse(a, k, f, 6.4, 11.8, 7, 3.6, 2.5, 3.4) < 1, vacio = cuenca || elipse(a, k, f, 2.1, 10, 24, 1.2, 1.1, 2.6) < 1;
                if (grande) vacio |= boveda && elipse(a, k, f, 0, 11.6, -1, 5.8, 4.6, 6.6) < 1 || morro && a < ancho - 1.6 && k < techo - 1.8 && f < 22;
                boolean fondo = grande ? elipse(a, k, f, 3.6, 11.8, 7, 1.2, 2.7, 3.4) < 1 : cuenca && a < 5.2;
                l.pon(cx + dx, y + dy, z0 - dz, fondo && vacio ? Blocks.BLACK_CONCRETE : vacio ? Blocks.AIR : hueso);
            }
        }
        for (int lado = -1; lado <= 1; lado += 2) {
            // Colmillos de arriba; el penúltimo es el largo.
            for (int f = 7; f <= 23; f += 2) {
                double w = 6.2 - 3.3 * (f - 4) / 20.0;
                int largo = f == 21 ? 5 : 2 + (f % 4 == 1 ? 1 : 0);
                if (grande || f % 4 == 1) for (int k = 0; k < largo; k++) punto(l, cx, y, z0, lado * w, 6 - k, f, e);
            }
            for (int k = 0; k < 3; k++) punto(l, cx, y, z0, lado * 2, 6 - k, 26, e);
            // Mandíbula abierta, apoyada en el suelo.
            for (int f = -3; f <= 24; f++) {
                double w = 6.4 - 3.4 * Math.max(0, (f - 2) / 22.0), k = 4.6 - 4.2 * Math.min(1, (f + 3) / 14.0);
                punto(l, cx, y, z0, lado * w, k, f, e);
                punto(l, cx, y, z0, lado * (w - 1), k, f, e);
                if (f < 2 || (f > 8 && f % 3 == 0)) punto(l, cx, y, z0, lado * w, k + 1, f, e);
                if (f < 2 || (f > 20 && f % 3 == 0)) punto(l, cx, y, z0, lado * w, k + 2, f, e);
            }
            for (int x = 0; x < 4; x++) {
                punto(l, cx, y, z0, lado * x, 0, 24, e);
                punto(l, cx, y, z0, lado * Math.min(x, 2), 0, 25, e);
            }
            double[][] c = {{4.5, 15.5, -3}, {7.5, 19.5, -8}, {10, 21.5, -14}, {11.5, 21, -20}, {12, 19, -25}};
            for (int i = 0; i < 4; i++) {
                l.linea(cx + 0.5 + lado * c[i][0] * e, y + 0.5 + c[i][1] * e, z0 + 0.5 - c[i][2] * e, cx + 0.5 + lado * c[i + 1][0] * e, y + 0.5 + c[i + 1][1] * e,
                        z0 + 0.5 - c[i + 1][2] * e, (2.1 - i * 0.5) * (grande ? 1 : 0.35), (1.6 - i * 0.5) * (grande ? 1 : 0.35), Blocks.POLISHED_BASALT);
            }
            if (grande) l.pon(cx + lado * 4, y + 10, z0 - 7, Blocks.SOUL_LANTERN);
        }
        // La lengua hace de rampa: por la boca se sube hasta el interior del cráneo.
        if (grande) for (int f = 4; f <= 18; f++) for (int dx = -1; dx <= 1; dx++) for (int k = 0; k <= (18 - f) / 2; k++) l.pon(cx + dx, y + k, z0 - f, hueso);
    }

    private static void punto(Lienzo l, int cx, int y, int z0, double x, double k, double f, double e) {
        l.pon(cx + (int) Math.round(x * e), y + (int) Math.round(k * e), z0 - (int) Math.round(f * e), Blocks.BONE_BLOCK);
    }

    private static void picos(Lienzo l, int cx, int cz, Random r) {
        for (int i = 0; i < 11; i++) {
            double a = i * 2.4, d = 4 + i * 0.85;
            int x = (int) Math.round(cx + Math.cos(a) * d), z = (int) Math.round(cz + Math.sin(a) * d), h = Mapa.altura(x, z), alto = 5 + r.nextInt(13);
            double grosor = 1.1 + r.nextDouble() * 1.3;
            l.linea(x, h - 2, z, x + (r.nextDouble() - 0.5) * 5, h + alto, z + (r.nextDouble() - 0.5) * 5, grosor, 0, r.nextInt(3) == 0 ? Blocks.BLACKSTONE : Blocks.BASALT);
        }
    }

    private static void choza(Lienzo l, int cx, int y, int cz) {
        for (int[] q : new int[][]{{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) for (int k = Mapa.altura(cx + q[0], cz + q[1]) - 1; k <= y + 4; k++) l.pon(cx + q[0], k, cz + q[1], Blocks.MANGROVE_LOG);
        for (int x = cx - 4; x <= cx + 4; x++) for (int z = cz - 4; z <= cz + 4; z++) {
            for (int k = y + 1; k <= y + 4; k++) if (!(Math.abs(x - cx) == 3 && Math.abs(z - cz) == 3)) l.pon(x, k, z, Lienzo.AIRE);
            l.pon(x, y, z, Mapa.elige(x, y, z, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_PLANKS));
            boolean ex = Math.abs(x - cx) == 3 && Math.abs(z - cz) < 3, ez = Math.abs(z - cz) == 3 && Math.abs(x - cx) < 3;
            if (ex || ez) for (int k = 1; k <= 3; k++) l.pon(x, y + k, z, k == 2 && (x == cx || z == cz) ? Blocks.AIR : Blocks.SPRUCE_PLANKS);
        }
        for (int k = 0; k <= 4; k++) for (int x = cx - 4 + k; x <= cx + 4 - k; x++) for (int z = cz - 4 + k; z <= cz + 4 - k; z++)
            if (k == 4 || Math.abs(x - cx) == 4 - k || Math.abs(z - cz) == 4 - k) l.pon(x, y + 4 + k, z, Blocks.DARK_OAK_PLANKS);
        l.caja(cx, y + 1, cz + 3, cx, y + 2, cz + 3, Blocks.AIR);
        l.pon(cx, y + 5, cz, FAROL_COLGADO);
        l.pon(cx, y + 6, cz, Blocks.DARK_OAK_PLANKS);
        l.pon(cx + 2, y + 1, cz - 2, Blocks.CAULDRON);
        for (int k = Mapa.altura(cx, cz + 5); k <= y; k++) l.pon(cx, k, cz + 4, Blocks.SPRUCE_PLANKS);
        l.escala(cx, Math.min(y, Mapa.altura(cx, cz + 5) + 1), y, cz + 5, Direction.SOUTH);
    }

    private static void campamento(Lienzo l, int cx, int y, int cz) {
        l.solar(cx - 6, cz - 5, cx + 6, cz + 5, y, 5, Blocks.COARSE_DIRT);
        l.pon(cx, y + 1, cz, Blocks.CAMPFIRE);
        for (int lado = -1; lado <= 1; lado += 2) l.caja(cx - 1, y + 1, cz + lado * 3, cx + 1, y + 1, cz + lado * 3, Blocks.STRIPPED_DARK_OAK_WOOD);
        for (int x = cx - 6; x <= cx - 3; x++) for (int k = 0; k <= 3; k++) {
            l.pon(x, y + 1 + k, cz - 3 + k, Blocks.GRAY_WOOL);
            l.pon(x, y + 1 + k, cz + 3 - k, Blocks.GRAY_WOOL);
        }
        l.pon(cx + 4, y + 1, cz + 2, Blocks.BARREL);
        l.pon(cx + 5, y + 1, cz - 2, Blocks.CRAFTING_TABLE);
    }

    // ---------------------------------------------------------------- grandes

    private static void catedral(Lienzo l, int cx, int y, int cz) {
        l.solar(cx - 13, cz - 25, cx + 13, cz + 27, y, 46, VIEJA);
        l.caja(cx - 10, y + 1, cz - 22, cx + 10, y + 1, cz + 22, Blocks.POLISHED_DEEPSLATE);
        for (int z = cz - 22; z <= cz + 22; z++) for (int x = cx - 1; x <= cx + 1; x++) l.pon(x, y + 1, z, Mapa.elige(x, 1, z, LOSA));
        for (int x = cx - 11; x <= cx + 11; x++) for (int z = cz - 23; z <= cz + 23; z++) {
            boolean ex = Math.abs(x - cx) == 11, ez = Math.abs(z - cz) == 23;
            if (!ex && !ez) continue;
            // El muro este está medio caído.
            int alto = 15;
            if (x == cx + 11) alto = 15 - (int) (9 * Math.max(0, Math.sin((z - cz + 6) / 9.0))) - (int) (Mapa.azar(x, 0, z) * 2);
            int m = Math.floorMod(z - cz, 6);
            for (int k = 1; k <= alto; k++) {
                boolean ventana = ex && m >= 2 && m <= 4 && k >= 4 && k <= (m == 3 ? 12 : 11);
                boolean roseton = ez && z < cz && Math.hypot(x - cx, k - 11) < 4;
                l.pon(x, y + k, z, ventana || roseton ? (Mapa.azar(x, k, z) < 0.5 ? Blocks.PURPLE_STAINED_GLASS : Mapa.azar(z, k, x) < 0.4 ? Blocks.BLACK_STAINED_GLASS : Blocks.AIR) : Mapa.elige(x, k, z, PIEDRA));
            }
            if (ex && m == 0) {
                int fuera = x < cx ? -1 : 1;
                for (int k = 1; k <= Math.min(alto, 12); k++) l.pon(x + fuera, y + k, z, Blocks.POLISHED_DEEPSLATE);
            }
        }
        for (int j = -3; j <= 3; j++) for (int lado = -1; lado <= 1; lado += 2) {
            int x = cx + lado * 6, z = cz + j * 6;
            for (int k = 2; k <= 15; k++) l.pon(x, y + k, z, k == 2 || k == 15 ? Blocks.CHISELED_DEEPSLATE : Blocks.POLISHED_BASALT);
            l.pon(x - lado, y + 5, z, Blocks.CHISELED_DEEPSLATE);
            l.pon(x - lado, y + 6, z, Blocks.SOUL_LANTERN);
        }
        // Tejado a dos aguas con un gran agujero.
        for (int k = 0; k <= 12; k++) for (int z = cz - 24; z <= cz + 24; z++) for (int lado = -1; lado <= 1; lado += 2) {
            int x = cx + lado * (12 - k);
            if (Math.hypot((x - cx - 5) * 1.2, z - cz - 6) < 10 + Mapa.azar(x, k, z) * 2) continue;
            l.pon(x, y + 15 + k, z, k == 12 ? Blocks.DEEPSLATE_TILES.defaultBlockState() : peldano(Blocks.DEEPSLATE_TILE_STAIRS, lado < 0 ? Direction.EAST : Direction.WEST));
            if (k > 0 && k < 12) l.pon(x, y + 14 + k, z, Mapa.elige(x, k, z, LOSA));
            if (Math.abs(z - cz) == 23) for (int q = 16; q < 15 + k; q++) l.pon(x, y + q, z, Mapa.elige(x, q, z, PIEDRA));
        }
        for (int lado = -1; lado <= 1; lado += 2) {
            int tx = cx + lado * 10, tz = cz + 23, alto = lado < 0 ? 34 : 23;
            for (int x = tx - 3; x <= tx + 3; x++) for (int z = tz - 3; z <= tz + 3; z++) {
                boolean ex = Math.abs(x - tx) == 3, ez = Math.abs(z - tz) == 3;
                if (!ex && !ez) {
                    l.caja(x, y + 2, z, x, y + alto - 1, z, Blocks.AIR);
                    continue;
                }
                int h = lado < 0 ? alto : alto - (int) (Mapa.azar(x, 4, z) * 5) - Math.abs(x - tx);
                for (int k = 1; k <= h; k++) {
                    boolean hueco = k > alto - 9 && k < alto - 3 && (Math.abs(x - tx) < 2 || Math.abs(z - tz) < 2) && lado < 0;
                    l.pon(x, y + k, z, hueco ? Blocks.AIR : ex && ez ? Blocks.POLISHED_DEEPSLATE : Mapa.elige(x, k, z, PIEDRA));
                }
            }
            if (lado < 0) {
                l.caja(tx - 2, y + alto - 10, tz - 2, tx + 2, y + alto - 10, tz + 2, Blocks.DARK_OAK_PLANKS);
                for (int k = 0; k <= 10; k++) {
                    double q = 4 - k * 0.4;
                    for (int x = (int) Math.ceil(tx - q); x <= tx + q; x++) for (int z = (int) Math.ceil(tz - q); z <= tz + q; z++) l.pon(x, y + alto + 1 + k, z, Blocks.DEEPSLATE_TILES);
                }
                l.escala(tx, y + 2, y + alto - 10, tz - 2, Direction.SOUTH);
                l.caja(tx - 1, y + 2, tz - 3, tx + 1, y + 4, tz - 3, Blocks.AIR);
                l.caja(tx, y + 2, tz - 3, tx, y + alto - 10, tz - 3, Blocks.DEEPSLATE_BRICKS);
                l.pon(tx, y + alto - 4, tz, Blocks.BELL.defaultBlockState().setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT, net.minecraft.world.level.block.state.properties.BellAttachType.CEILING));
                l.pon(tx, y + alto - 3, tz, Blocks.DARK_OAK_PLANKS);
            }
        }
        // Portada.
        for (int x = cx - 3; x <= cx + 3; x++) for (int k = 2; k <= 9 - Math.abs(x - cx); k++) l.pon(x, y + k, cz + 23, Blocks.AIR);
        for (int x = cx - 4; x <= cx + 4; x++) l.pon(x, y + 1, cz + 24, peldano(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.NORTH));
        // Boquete lateral para que no haya una sola entrada.
        l.caja(cx - 11, y + 2, cz - 1, cx - 11, y + 5, cz + 1, Blocks.AIR);
        l.caja(cx - 13, y + 1, cz - 1, cx - 12, y + 1, cz + 1, Blocks.POLISHED_DEEPSLATE);
        // Altar.
        l.caja(cx - 6, y + 2, cz - 22, cx + 6, y + 2, cz - 16, Blocks.POLISHED_BLACKSTONE_BRICKS);
        l.caja(cx - 3, y + 3, cz - 21, cx + 3, y + 3, cz - 18, Blocks.GILDED_BLACKSTONE);
        for (int x = cx - 6; x <= cx + 6; x++) l.pon(x, y + 2, cz - 15, peldano(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Direction.NORTH));
        for (int x = cx - 3; x <= cx + 3; x++) l.pon(x, y + 3, cz - 17, peldano(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Direction.NORTH));
        for (int lado = -1; lado <= 1; lado += 2) l.pon(cx + lado * 3, y + 4, cz - 20, Blocks.SOUL_CAMPFIRE);
        for (int j = -1; j <= 3; j++) for (int lado = -1; lado <= 1; lado += 2) if (Mapa.azar(j, 8, lado) < 0.8)
            for (int q = 2; q <= 4; q++) l.pon(cx + lado * q, y + 2, cz + j * 4 - 6, peldano(Blocks.DARK_OAK_STAIRS, Direction.SOUTH));
    }

    /** Isla de forja en el cráter, unida por dos puentes. */
    private static void forja(Lienzo l, int cx, int cz) {
        int y = Mapa.nivelLava() + 1;
        for (int k = y - 8; k < y; k++) l.disco(cx, k, cz, 4.5 - (y - 1 - k) * 0.3, Blocks.BLACKSTONE);
        l.disco(cx, y, cz, 5.4, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.GILDED_BLACKSTONE);
        for (int k = 1; k <= 6; k++) l.disco(cx, y + k, cz, 5.4, Blocks.AIR);
        for (int lado = -1; lado <= 1; lado += 2) {
            for (int d = 5; d <= 34; d++) {
                int x = cx + lado * d;
                for (int z = cz - 1; z <= cz + 1; z++) {
                    int h = Mapa.altura(x, z);
                    l.pon(x, y, z, Mapa.elige(x, y, z, NEGRA));
                    for (int k = y + 1; k <= Math.min(y + 4, Math.max(h, y + 1)); k++) l.pon(x, k, z, Lienzo.AIRE);
                    // Boca del túnel en la ladera: el cráter también se alcanza andando.
                    if (h > y + 4) l.pon(x, y + 5, z, Blocks.POLISHED_BLACKSTONE);
                }
                if (d % 6 == 0) l.pon(x, y + 4, cz, Mapa.altura(x, cz) > y + 4 ? FAROL_COLGADO : Lienzo.AIRE);
                if (d < 15) for (int z = cz - 2; z <= cz + 2; z += 4) {
                    l.pon(x, y, z, Blocks.POLISHED_BLACKSTONE);
                    if (d % 3 == 0) l.pon(x, y + 1, z, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
                }
            }
        }
        for (int i = 0; i < 4; i++) {
            int x = cx + (i % 2 == 0 ? 3 : -3), z = cz + (i < 2 ? 3 : -3);
            for (int k = 1; k <= 4; k++) l.pon(x, y + k, z, Blocks.POLISHED_BASALT);
            l.pon(x, y + 5, z, Blocks.SOUL_LANTERN);
        }
        l.pon(cx, y + 1, cz + 2, Blocks.BLAST_FURNACE);
        l.pon(cx + 2, y + 1, cz, Blocks.ANVIL);
    }

    private static final int[][] CASAS = {{-26, -22}, {-12, -27}, {12, -27}, {27, -20}, {-28, 0}, {28, 2}, {-25, 21}, {-11, 27}, {13, 26}, {27, 22}};

    private static void ciudadela(Lienzo l, int cx, int y, int cz) {
        l.disco(cx, y, cz, 17, LOSA);
        for (int[] q : CASAS) ruina(l, cx + q[0], y, cz + q[1], 5, 4, Lienzo.azar(q[0], q[1], 9));
        l.solar(cx - 7, cz - 7, cx + 7, cz + 7, y, 34, NEGRA);
        for (int x = cx - 6; x <= cx + 6; x++) for (int z = cz - 6; z <= cz + 6; z++) {
            boolean ex = Math.abs(x - cx) == 6, ez = Math.abs(z - cz) == 6;
            if (ex || ez) {
                int alto = 27 - (int) (Math.max(0, (x - cx) + (z - cz) - 3) * 0.8 + Mapa.azar(x, 6, z) * 1.5);
                for (int k = 1; k <= alto; k++) {
                    boolean ventana = k % 7 >= 3 && k % 7 <= 5 && (Math.abs(x - cx) == 3 || Math.abs(z - cz) == 3);
                    l.pon(x, y + k, z, ventana ? Blocks.IRON_BARS : ex && ez ? Blocks.POLISHED_BLACKSTONE : k % 7 == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Mapa.elige(x, k, z, NEGRA));
                }
            } else for (int k = 7; k <= 21; k += 7) l.pon(x, y + k, z, Mapa.elige(x, k, z, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_PLANKS));
        }
        for (int[] e : new int[][]{{-6, -6}, {6, -6}, {-6, 6}, {6, 6}}) for (int k = 1; k <= (e[0] + e[1] > 0 ? 16 : 30); k++) l.disco(cx + e[0], y + k, cz + e[1], 1.5, NEGRA);
        l.caja(cx - 1, y + 1, cz + 6, cx + 1, y + 4, cz + 6, Blocks.AIR);
        l.caja(cx - 1, y + 1, cz - 6, cx + 1, y + 4, cz - 6, Blocks.AIR);
        l.caja(cx - 6, y + 1, cz, cx - 6, y + 21, cz, Blocks.POLISHED_BLACKSTONE_BRICKS);
        l.escala(cx - 5, y + 1, y + 21, cz, Direction.EAST);
        for (int k = 6; k <= 20; k += 7) l.pon(cx, y + k, cz, FAROL_COLGADO);
        l.pon(cx + 4, y + 1, cz - 4, Blocks.SMITHING_TABLE);
        for (int i = 0; i < 4; i++) {
            int x = cx + (i % 2 == 0 ? 12 : -12), z = cz + (i < 2 ? 12 : -12);
            l.caja(x, y + 1, z, x, y + 3, z, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
            l.pon(x, y + 4, z, Blocks.SOUL_LANTERN);
        }
    }

    private static void esqueleto(Lienzo l, int cx, int y, int cz) {
        costillas(l, cx, y, cz + 2, 9, 15, 12, 1.5);
        l.linea(cx + 0.5, y + 15.5, cz - 16, cx + 0.5, y + 11, cz - 26, 1.5, 1.8, Blocks.BONE_BLOCK);
        // Pelvis y cola.
        for (int lado = -1; lado <= 1; lado += 2) l.linea(cx + 0.5, y + 15, cz + 21, cx + 0.5 + lado * 9, y + 5, cz + 25, 1.8, 1.3, Blocks.BONE_BLOCK);
        l.linea(cx + 0.5, y + 15.5, cz + 20, cx + 4, y + 5, cz + 33, 1.4, 1, Blocks.BONE_BLOCK);
        l.linea(cx + 4, y + 5, cz + 33, cx + 13, y + 1, cz + 41, 1, 0, Blocks.BONE_BLOCK);
        // Brazos caídos hacia delante, con mano.
        for (int lado = -1; lado <= 1; lado += 2) {
            double hx = cx + 0.5 + lado * 11, codo = cx + 0.5 + lado * 19;
            l.linea(cx + 0.5, y + 15, cz - 15, hx, y + 12, cz - 15, 1.2, 1.3, Blocks.BONE_BLOCK);
            l.linea(hx, y + 12, cz - 15, codo, y + 2, cz - 19, 1.3, 1.1, Blocks.BONE_BLOCK);
            l.linea(codo, y + 2, cz - 19, codo - lado * 2, y + 1, cz - 33, 1.1, 0.8, Blocks.BONE_BLOCK);
            for (int d = -2; d <= 2; d++) l.linea(codo - lado * 2, y + 1, cz - 33, codo - lado * 2 + d * 1.6, y + 1, cz - 39 + Math.abs(d), 0, 0, Blocks.BONE_BLOCK);
        }
        craneo(l, cx, y + 1, cz - 38, 1);
    }

    private static int aldeaX(int cx, int i) {
        return cx + (int) Math.round(Math.cos(i * Math.PI * 0.4 + 0.3) * 24);
    }

    private static int aldeaZ(int cz, int i) {
        return cz + (int) Math.round(Math.sin(i * Math.PI * 0.4 + 0.3) * 24);
    }

    private static void aldea(Lienzo l, int cx, int cz) {
        int y = Mapa.AGUA + 3;
        for (int i = 0; i < 5; i++) {
            int x = aldeaX(cx, i), z = aldeaZ(cz, i);
            double a = Math.atan2(z - cz, x - cx);
            for (int d = 3; d <= 22; d++) for (int w = -1; w <= 1; w++) {
                int px = (int) Math.round(cx + Math.cos(a) * d - Math.sin(a) * w), pz = (int) Math.round(cz + Math.sin(a) * d + Math.cos(a) * w);
                l.pon(px, y, pz, Mapa.elige(px, y, pz, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS));
                if (w != 0 && d % 5 == 0) {
                    for (int k = Mapa.altura(px, pz); k < y; k++) l.pon(px, k, pz, Blocks.MANGROVE_LOG);
                    l.pon(px, y + 1, pz, Blocks.SPRUCE_FENCE);
                    if (d % 10 == 0) l.pon(px, y + 2, pz, Blocks.SOUL_LANTERN);
                }
            }
        }
        for (int i = 0; i < 5; i++) choza(l, aldeaX(cx, i), y, aldeaZ(cz, i));
        choza(l, cx, y, cz);
        for (int i = 0; i < 6; i++) {
            int x = i == 5 ? cx : aldeaX(cx, i), z = i == 5 ? cz : aldeaZ(cz, i);
            // Cada choza queda abierta por los dos lados que dan a las pasarelas.
            l.caja(x - 3, y + 1, z, x - 3, y + 2, z, Blocks.AIR);
            l.caja(x + 3, y + 1, z, x + 3, y + 2, z, Blocks.AIR);
            l.caja(x, y + 1, z - 3, x, y + 2, z - 3, Blocks.AIR);
        }
    }

    /** Plaza escalonada con el arco donde se abre la puerta. */
    private static void plaza(Lienzo l, int y) {
        l.disco(0, y, 0, 27, NEGRA);
        for (int x = l.x0; x < l.x0 + 16; x++) for (int z = l.z0; z < l.z0 + 16; z++) {
            double d = Math.hypot(x, z);
            if (d < 27) for (int k = 1; k <= 24; k++) l.pon(x, y + k, z, Lienzo.AIRE);
            if ((d > 18 && d < 19) || (d > 25.6 && d < 27)) l.pon(x, y, z, Blocks.GILDED_BLACKSTONE);
            if (d < 26 && d > 11 && (Math.abs(x) < 1 || Math.abs(z) < 1 || Math.abs(Math.abs(x) - Math.abs(z)) < 1)) l.pon(x, y, z, Blocks.CRYING_OBSIDIAN);
        }
        for (int k = 1; k <= 3; k++) l.disco(0, y + k, 0, 12.4 - k * 2, NEGRA);
        for (int lado = -1; lado <= 1; lado += 2) for (int x = -2; x <= 2; x++) for (int k = 1; k <= 3; k++) {
            int z = lado * (13 - k * 2);
            l.pon(x, y + k, z, peldano(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, lado > 0 ? Direction.NORTH : Direction.SOUTH));
            l.pon(x, y + k, z - lado, Blocks.POLISHED_BLACKSTONE_BRICKS);
        }
        // Arco apuntado; dentro caben los 5x6 bloques de la puerta.
        for (int x = -7; x <= 7; x++) for (int k = 1; k <= 17; k++) {
            double ax = Math.abs(x), fuera = Math.pow(ax / 6.6, 2.2) + Math.pow(Math.max(0, k - 7) / 9.2, 1.6), dentro = Math.pow(ax / 3.9, 2.2) + Math.pow(Math.max(0, k - 6) / 5.0, 1.6);
            if (fuera > 1 || dentro <= 1) continue;
            for (int z = -1; z <= 1; z++) l.pon(x, y + 3 + k, z, z != 0 && (dentro < 1.35) ? Blocks.CHISELED_POLISHED_BLACKSTONE : z != 0 && Mapa.azar(x, k, z) < 0.12 ? Blocks.GILDED_BLACKSTONE : Mapa.elige(x, k, z, NEGRA));
        }
        for (int lado = -1; lado <= 1; lado += 2) {
            l.linea(lado * 5, y + 16, 0, lado * 7, y + 23, 0, 0.8, 0, Blocks.POLISHED_BASALT);
            l.pon(lado * 4, y + 5, 3, Blocks.SOUL_CAMPFIRE);
            l.pon(lado * 4, y + 5, -3, Blocks.SOUL_CAMPFIRE);
            for (int z = -3; z <= 3; z += 6) l.pon(lado * 4, y + 4, z, Blocks.CHISELED_POLISHED_BLACKSTONE);
        }
        for (int i = 0; i < 12; i++) {
            double a = (i + 0.5) * Math.PI / 6;
            int x = (int) Math.round(Math.cos(a) * 22), z = (int) Math.round(Math.sin(a) * 22), alto = i % 4 == 1 ? 5 : i % 3 == 0 ? 9 : 12;
            for (int k = 1; k <= alto; k++) l.disco(x, y + k, z, k == 1 || k == 12 ? 1.5 : 1, k == 1 || k == 12 ? Blocks.POLISHED_BLACKSTONE : Blocks.POLISHED_BASALT);
            if (alto == 12) l.pon(x, y + 13, z, Blocks.SOUL_LANTERN);
        }
    }
}
