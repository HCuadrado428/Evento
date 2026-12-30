package com.hcuadrado428.purgatorio.mapa;

import com.hcuadrado428.purgatorio.mapa.Mapa.Zona;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

/** Todo lo que crece o aflora sin que nadie lo haya construido: árboles, setas, cristales, hielo, rocas. */
final class Flora {
    private static final BlockState HOJA_OSCURA = hoja(Blocks.DARK_OAK_LEAVES), HOJA_ABETO = hoja(Blocks.SPRUCE_LEAVES), HOJA_MANGLE = hoja(Blocks.MANGROVE_LEAVES);

    private static final BlockState FAROL = Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true);

    private Flora() {}

    private static BlockState hoja(Block b) {
        return b.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    // ---------------------------------------------------------------- superficie

    static void hierba(Lienzo l, Zona q, int x, int h, int z) {
        double a = Mapa.azar(x, 7, z), corro = Mapa.ruido(x + 50, z + 50, 15);
        Block suelo = l.chunk.getBlockState(new BlockPos(x, h, z)).getBlock();
        boolean tierra = suelo == Blocks.GRASS_BLOCK || suelo == Blocks.PODZOL || suelo == Blocks.COARSE_DIRT || suelo == Blocks.MOSS_BLOCK || suelo == Blocks.MUD;
        Block b = switch (q) {
            case BOSQUE -> !tierra ? null : suelo == Blocks.MOSS_BLOCK && a < 0.10 ? Blocks.MOSS_CARPET : a < (corro > 0.2 ? 0.16 : 0.03) ? Blocks.FERN : a > 0.994 ? Blocks.BROWN_MUSHROOM : null;
            case CEMENTERIO -> tierra && a < (corro > 0.1 ? 0.13 : 0.02) ? Blocks.GRASS : null;
            case CIUDAD -> tierra && a < 0.03 ? Blocks.GRASS : null;
            case PANTANO -> !tierra ? null : a < 0.05 ? Blocks.GRASS : a < 0.056 ? Blocks.BLUE_ORCHID : null;
            case HONGOS -> suelo != Blocks.MYCELIUM ? null : a < (corro > 0.25 ? 0.07 : 0.012) ? Blocks.RED_MUSHROOM : a > (corro < -0.25 ? 0.93 : 0.985) ? Blocks.BROWN_MUSHROOM : null;
            case CARMESI -> suelo != Blocks.CRIMSON_NYLIUM ? null : a < (corro > 0 ? 0.16 : 0.05) ? Blocks.CRIMSON_ROOTS : a > 0.99 ? Blocks.CRIMSON_FUNGUS : null;
            case DESIERTO -> suelo == Blocks.RED_SAND && a < 0.012 ? Blocks.DEAD_BUSH : null;
            case CRISTAL -> suelo == Blocks.CALCITE && a < (corro > 0.35 ? 0.05 : 0) ? Blocks.AMETHYST_CLUSTER : null;
            case HIELO -> suelo == Blocks.SNOW_BLOCK && a < (corro > 0 ? 0.25 : 0.04) ? Blocks.SNOW : null;
            default -> null;
        };
        if (b != null) l.pon(x, h + 1, z, b);
    }

    static void sembrar(Lienzo l) {
        int celda = 10, m = 13;
        for (int i = Math.floorDiv(l.x0 - m, celda); i <= Math.floorDiv(l.x0 + 15 + m, celda); i++) {
            for (int j = Math.floorDiv(l.z0 - m, celda); j <= Math.floorDiv(l.z0 + 15 + m, celda); j++) {
                Random r = Lienzo.azar(i, j, 11);
                int x = i * celda + r.nextInt(celda), z = j * celda + r.nextInt(celda);
                Zona q = Mapa.zona(x, z);
                // Unas partes espesas y otras despejadas, en vez de todo igual.
                double espeso = Mapa.suave(-0.5, 0.5, Mapa.ruido(x + 6000, z, 60)), dado = r.nextDouble();
                double prob = switch (q) {
                    case BOSQUE -> 0.45 + espeso * 0.5;
                    case HONGOS -> 0.18 + espeso * 0.42;
                    case CARMESI -> 0.15 + espeso * 0.5;
                    case PANTANO -> 0.12 + espeso * 0.32;
                    case HIELO -> 0.05 + espeso * 0.2;
                    case CRISTAL -> 0.05 + espeso * 0.2;
                    case ABISMO -> 0.14 + espeso * 0.2;
                    case CEMENTERIO -> 0.08 + espeso * 0.34;
                    case CIUDAD -> 0.08 + espeso * 0.24;
                    case CENIZA -> 0.05 + espeso * 0.14;
                    case DESIERTO -> 0.05 + espeso * 0.12;
                    case HUESOS -> 0.10 + espeso * 0.26;
                    default -> 0.03;
                };
                if (dado > prob || Mapa.camino(x, z) < 7 || Mapa.cercaDeObra(x, z, 5) || Cuevas.cercaDeBoca(x, z, 5) || cercaDeCofre(x, z)) continue;
                int h = Mapa.altura(x, z);
                if (h > Mapa.SUELO + 40 || h < Mapa.AGUA - 2 || Mapa.pendiente(x, z) > 5 || (q == Zona.CENIZA && Mapa.lejos(q, x, z) < 64)) continue;
                uno(l, q, x, h, z, r);
            }
        }
    }

    private static boolean cercaDeCofre(int x, int z) {
        for (BlockPos p : Mapa.cofres()) if (Math.abs(p.getX() - x) < 4 && Math.abs(p.getZ() - z) < 4 && p.getY() > 50) return true;
        return false;
    }

    private static void uno(Lienzo l, Zona q, int x, int h, int z, Random r) {
        int t = r.nextInt(100);
        switch (q) {
            case BOSQUE -> {
                if (t < 42) abeto(l, x, h, z, 10 + r.nextInt(10), HOJA_ABETO, r);
                else if (t < 72) arbol(l, x, h, z, r, Blocks.DARK_OAK_LOG, HOJA_OSCURA);
                else if (t < 88) arbol(l, x, h, z, r, r.nextBoolean() ? Blocks.STRIPPED_DARK_OAK_LOG : Blocks.DARK_OAK_LOG, null);
                else if (t < 95) roca(l, x, h, z, 1.6 + r.nextDouble() * 1.4, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE, Blocks.MOSS_BLOCK);
                else caido(l, x, z, r, Blocks.DARK_OAK_LOG);
            }
            case HONGOS -> {
                if (t < 45) seta(l, x, h, z, 6 + r.nextInt(9), 3 + r.nextInt(3), true);
                else if (t < 88) seta(l, x, h, z, 5 + r.nextInt(8), 4 + r.nextInt(3), false);
                else roca(l, x, h, z, 1.5 + r.nextDouble(), Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE);
            }
            case CARMESI -> {
                if (t < 86) hongo(l, x, h, z, 7 + r.nextInt(11), 2.6 + r.nextDouble() * 1.6, r);
                else roca(l, x, h, z, 1.6 + r.nextDouble() * 1.4, Blocks.BLACKSTONE, Blocks.NETHERRACK);
            }
            case PANTANO -> {
                if (t < 60) arbol(l, x, h, z, r, Blocks.MANGROVE_LOG, HOJA_MANGLE);
                else if (t < 90) arbol(l, x, h, z, r, Blocks.MANGROVE_LOG, null);
                else caido(l, x, z, r, Blocks.MANGROVE_LOG);
            }
            case HIELO -> {
                if (t < 50) aguja(l, x, h, z, 6 + r.nextInt(16), 1.6 + r.nextDouble() * 1.8, 0.12, r, Blocks.PACKED_ICE, Blocks.PACKED_ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE);
                else if (t < 85) abeto(l, x, h, z, 8 + r.nextInt(6), HOJA_ABETO, r);
                else roca(l, x, h, z, 2 + r.nextDouble() * 1.5, Blocks.SNOW_BLOCK, Blocks.PACKED_ICE);
            }
            case CRISTAL -> {
                if (t < 75) cristales(l, x, h, z, 5 + r.nextInt(8), r);
                else roca(l, x, h, z, 1.6 + r.nextDouble() * 1.6, Blocks.SMOOTH_BASALT, Blocks.CALCITE);
            }
            case HUESOS -> {
                if (t < 22) espinazo(l, x, z, r);
                else if (t < 50) for (int k = 0; k <= r.nextInt(3); k++) costilla(l, x + k * 3, Mapa.altura(x + k * 3, z), z, r);
                else if (t < 72) aguja(l, x, h, z, 4 + r.nextInt(6), 1.4, 0.1, r, Blocks.CALCITE, Blocks.DIORITE);
                else roca(l, x, h, z, 1.6 + r.nextDouble() * 1.6, Blocks.CALCITE, Blocks.DIORITE);
            }
            case DESIERTO -> {
                if (t < 40) pilar(l, x, h, z, 7 + r.nextInt(12), r);
                else if (t < 75) {
                    if (l.dentro(x, z) && l.chunk.getBlockState(new BlockPos(x, h, z)).is(Blocks.RED_SAND)) for (int k = 1; k <= 2 + r.nextInt(2); k++) l.pon(x, h + k, z, Blocks.CACTUS);
                } else roca(l, x, h, z, 1.6 + r.nextDouble() * 1.6, Blocks.RED_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE);
            }
            case CENIZA -> {
                if (t < 55) for (int k = 0; k < 4; k++) {
                    int px = x + r.nextInt(7) - 3, pz = z + r.nextInt(7) - 3;
                    aguja(l, px, Mapa.altura(px, pz), pz, 4 + r.nextInt(10), 1.1 + r.nextDouble(), 0.12, r, Blocks.BASALT);
                } else if (t < 75) arbol(l, x, h, z, r, Blocks.POLISHED_BASALT, null);
                else roca(l, x, h, z, 1.6 + r.nextDouble() * 1.6, Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.MAGMA_BLOCK);
            }
            case ABISMO -> {
                if (t < 45) tentaculo(l, x, h, z, 6 + r.nextInt(8), r);
                else if (t < 80) {
                    // Fuegos fatuos: lo único que alumbra el Abismo.
                    l.disco(x, h, z, 1.5, Blocks.SOUL_SOIL);
                    l.pon(x, h + 1, z, Blocks.SOUL_FIRE);
                    if (t < 65) for (int k = 0; k < 3; k++) aguja(l, x + (int) Math.round(Math.cos(k * 2.1) * 3), h, z + (int) Math.round(Math.sin(k * 2.1) * 3), 3 + r.nextInt(3), 1, 0.15, r, Blocks.DEEPSLATE, Blocks.SCULK);
                } else roca(l, x, h, z, 1.6 + r.nextDouble() * 1.6, Blocks.COBBLED_DEEPSLATE, Blocks.SCULK);
            }
            case CEMENTERIO -> {
                if (t < 52) for (int k = 0; k < 4; k++) lapida(l, x + (k % 2) * 4, z + (k / 2) * 5, r);
                else if (t < 88) arbol(l, x, h, z, r, r.nextInt(3) == 0 ? Blocks.STRIPPED_DARK_OAK_LOG : Blocks.DARK_OAK_LOG, null);
                else roca(l, x, h, z, 1.4 + r.nextDouble() * 1.3, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE);
            }
            case CIUDAD -> {
                if (t < 30) arbol(l, x, h, z, r, Blocks.DARK_OAK_LOG, r.nextBoolean() ? HOJA_OSCURA : null);
                else if (t < 62) escombro(l, x, z, r);
                else if (t < 70) caido(l, x, z, r, Blocks.DARK_OAK_LOG);
                else roca(l, x, h, z, 1.6 + r.nextDouble() * 1.8, Blocks.COBBLED_DEEPSLATE, Blocks.TUFF, Blocks.COBBLED_DEEPSLATE);
            }
            default -> {
                if (t < 70) arbol(l, x, h, z, r, r.nextInt(3) == 0 ? Blocks.STRIPPED_DARK_OAK_LOG : Blocks.DARK_OAK_LOG, null);
                else roca(l, x, h, z, 1.4 + r.nextDouble() * 1.3, Blocks.COBBLED_DEEPSLATE, Blocks.TUFF);
            }
        }
    }

    // ---------------------------------------------------------------- cuevas

    static void deCueva(Lienzo l, Zona q, int x, int s, int z, int t, Random r) {
        int alto = t - s - 1;
        switch (q) {
            case BOSQUE -> {
                if (alto > 11 && r.nextInt(3) > 0) arbol(l, x, s, z, r, Blocks.OAK_LOG, hoja(Blocks.AZALEA_LEAVES));
                else columna(l, x, s, z, t, 1.6, Blocks.MOSS_BLOCK, Blocks.MOSSY_COBBLESTONE);
            }
            case HONGOS -> seta(l, x, s, z, Math.min(alto - 3, 4 + r.nextInt(9)), 3 + r.nextInt(3), r.nextBoolean());
            case CARMESI -> hongo(l, x, s, z, Math.min(alto - 4, 6 + r.nextInt(8)), 2.6 + r.nextDouble(), r);
            case HIELO -> {
                if (r.nextInt(3) == 0) columna(l, x, s, z, t, 1.8, Blocks.PACKED_ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE);
                else aguja(l, x, s, z, Math.min(alto - 3, 5 + r.nextInt(10)), 1.8, 0.1, r, Blocks.PACKED_ICE, Blocks.BLUE_ICE);
            }
            case CRISTAL -> cristales(l, x, s, z, Math.min(alto - 3, 6 + r.nextInt(8)), r);
            case HUESOS -> {
                if (r.nextInt(3) == 0) costilla(l, x, s, z, r);
                else columna(l, x, s, z, t, 1.7, Blocks.DRIPSTONE_BLOCK, Blocks.CALCITE);
            }
            case DESIERTO -> columna(l, x, s, z, t, 2, Blocks.DRIPSTONE_BLOCK, Blocks.DRIPSTONE_BLOCK, Blocks.TERRACOTTA);
            case CENIZA -> {
                for (int k = 0; k < 6; k++) {
                    int px = x + r.nextInt(6) - 3, pz = z + r.nextInt(6) - 3, n = 2 + r.nextInt(Math.min(9, alto - 4));
                    l.caja(px, s - 2, pz, px, s + n, pz, Blocks.BASALT);
                }
            }
            case ABISMO -> tentaculo(l, x, s, z, Math.min(alto - 4, 6 + r.nextInt(6)), r);
            case PANTANO -> columna(l, x, s, z, t, 1.4, Blocks.MANGROVE_ROOTS, Blocks.MUDDY_MANGROVE_ROOTS, Blocks.PACKED_MUD);
            case CENTRO -> columna(l, x, s, z, t, 1.8, Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.CRYING_OBSIDIAN);
            case CEMENTERIO -> {
                columna(l, x, s, z, t, 1.5, Blocks.BONE_BLOCK, Blocks.BONE_BLOCK, Blocks.SOUL_SOIL);
                l.pon(x + 4, s, z, Blocks.SOUL_SOIL);
                l.pon(x + 4, s + 1, z, Blocks.SOUL_LANTERN);
            }
            default -> {
                // Apeos de mina.
                for (int k = -2; k <= 2; k += 4) l.caja(x + k, s - 1, z, x + k, s + 5, z, Blocks.DARK_OAK_LOG);
                l.caja(x - 3, s + 6, z, x + 3, s + 6, z, Blocks.DARK_OAK_PLANKS);
                l.pon(x, s + 5, z, FAROL);
            }
        }
    }

    /** Columna del suelo al techo, más ancha en los extremos. */
    private static void columna(Lienzo l, int x, int s, int z, int t, double grosor, Block... mezcla) {
        for (int y = s - 2; y <= t + 2; y++) {
            double c = Math.abs((y - (s + t) / 2.0) / ((t - s) / 2.0));
            l.disco(x, y, z, grosor + c * c * c * 2.2, mezcla);
        }
    }

    // ---------------------------------------------------------------- monumentos naturales

    /** Lo más grande de los biomas que no tienen edificio. */
    static void monumento(Lienzo l, int x, int y, int z) {
        Random r = Lienzo.azar(x, z, 88);
        switch (Mapa.zona(x, z)) {
            case HONGOS -> {
                seta(l, x, y, z, 30, 13, true);
                seta(l, x + 11, y, z + 7, 15, 7, false);
                seta(l, x - 10, y, z + 9, 11, 6, true);
                seta(l, x - 7, y, z - 12, 18, 6, false);
            }
            case CARMESI -> {
                hongo(l, x, y, z, 34, 8, r);
                hongo(l, x + 12, y, z - 6, 18, 4.5, r);
                hongo(l, x - 11, y, z + 8, 21, 5, r);
            }
            case HIELO -> {
                aguja(l, x, y - 1, z, 46, 6.5, 0.04, r, Blocks.PACKED_ICE, Blocks.PACKED_ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE);
                for (int i = 0; i < 6; i++) aguja(l, x + (int) (Math.cos(i * 1.05) * 12), y - 1, z + (int) (Math.sin(i * 1.05) * 12), 12 + r.nextInt(16), 2.6 + r.nextDouble() * 1.4, 0.16, r, Blocks.PACKED_ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE);
            }
            case CRISTAL -> {
                l.disco(x, y, z, 12, Blocks.CALCITE);
                for (int i = 0; i < 11; i++) {
                    double a = i * 2.4, n = 2 + i * 0.55, largo = 32 - i * 2.1;
                    double px = x + Math.cos(a) * n, pz = z + Math.sin(a) * n, abre = 0.12 + i * 0.05;
                    cristal(l, px, y - 2, pz, px + Math.cos(a) * largo * abre, y + largo, pz + Math.sin(a) * largo * abre, 2.9 - i * 0.14);
                }
            }
            default -> {
                // Arco de roca con las mismas bandas que las mesetas.
                for (int dx = -18; dx <= 18; dx++) for (int k = -2; k <= 25; k++) for (int dz = -5; dz <= 5; dz++) {
                    double ancho = 1 + Mapa.ruido3(dx, k, dz, 9) * 0.22, fuera = Math.pow(Math.abs(dx) / 17.0, 2.4) + Math.pow(Math.max(0, k) / 24.0, 2.4), dentro = Math.pow(Math.abs(dx + 1) / 10.0, 2) + Math.pow(Math.max(0, k) / 16.0, 2);
                    if (fuera < ancho && dentro > ancho && Math.abs(dz) < 3 + Math.max(0, 6 - k) * 0.25 + ancho) l.pon(x + dx, y + k, z + dz, Mapa.banda(x + dx, y + k, z + dz));
                }
            }
        }
    }

    // ---------------------------------------------------------------- piezas

    /** Con {@code hoja} null queda muerto. */
    static void arbol(Lienzo l, int x, int h, int z, Random r, Block tronco, BlockState hoja) {
        int alto = 6 + r.nextInt(6);
        double ix = (r.nextDouble() - 0.5) * 3, iz = (r.nextDouble() - 0.5) * 3;
        l.linea(x + 0.5, h, z + 0.5, x + 0.5 + ix, h + alto, z + 0.5 + iz, alto > 9 ? 1 : 0, 0, tronco);
        int ramas = 3 + r.nextInt(3);
        for (int i = 0; i < ramas; i++) {
            double t = 0.45 + 0.5 * i / ramas, a = r.nextDouble() * Math.PI * 2, n = 2.5 + r.nextDouble() * 3;
            double bx = x + 0.5 + ix * t, by = h + alto * t, bz = z + 0.5 + iz * t, fx = bx + Math.cos(a) * n, fy = by + 1 + r.nextDouble() * 3, fz = bz + Math.sin(a) * n;
            l.linea(bx, by, bz, fx, fy, fz, 0, 0, tronco);
            if (hoja != null) copa(l, fx, fy, fz, 2 + r.nextDouble() * 0.9, hoja);
        }
        if (hoja != null) copa(l, x + 0.5 + ix, h + alto, z + 0.5 + iz, 3, hoja);
        if (tronco == Blocks.MANGROVE_LOG) for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2 + 0.6;
            l.linea(x + 0.5, h + 3, z + 0.5, x + 0.5 + Math.cos(a) * 3, h, z + 0.5 + Math.sin(a) * 3, 0, 0, Blocks.MANGROVE_ROOTS);
        }
    }

    private static void copa(Lienzo l, double cx, double cy, double cz, double r, BlockState hoja) {
        int n = (int) Math.ceil(r);
        for (int dx = -n; dx <= n; dx++) for (int dy = -n; dy <= n; dy++) for (int dz = -n; dz <= n; dz++) {
            int x = (int) Math.floor(cx) + dx, y = (int) Math.floor(cy) + dy, z = (int) Math.floor(cz) + dz;
            if (dx * dx + dy * dy * 1.9 + dz * dz <= r * r - Mapa.azar(x, y, z) * 1.6) l.siAire(x, y, z, hoja);
        }
    }

    private static void abeto(Lienzo l, int x, int h, int z, int alto, BlockState hoja, Random r) {
        for (int k = 0; k <= alto; k++) l.pon(x, h + k, z, Blocks.SPRUCE_LOG);
        int desde = 2 + r.nextInt(3);
        for (int k = desde; k <= alto + 1; k++) {
            double n = Math.min(3.6, (alto + 1 - k) * 0.42) - ((k - desde) % 2 == 0 ? 0 : 1.1);
            int m = (int) Math.ceil(n);
            for (int dx = -m; dx <= m; dx++) for (int dz = -m; dz <= m; dz++) if (dx * dx + dz * dz <= n * n + 0.3) l.siAire(x + dx, h + k, z + dz, hoja);
        }
        l.siAire(x, h + alto + 2, z, hoja);
    }

    private static void seta(Lienzo l, int x, int h, int z, int alto, int radio, boolean roja) {
        Block copa = roja ? Blocks.RED_MUSHROOM_BLOCK : Blocks.BROWN_MUSHROOM_BLOCK;
        double pie = radio > 9 ? 2.6 : radio > 5 ? 1.2 : 0.5;
        for (int k = 0; k <= alto; k++) l.disco(x, h + k, z, pie + (radio > 5 && k < 3 ? (3 - k) * 0.5 : 0), Blocks.MUSHROOM_STEM);
        for (int dx = -radio; dx <= radio; dx++) for (int dz = -radio; dz <= radio; dz++) {
            double d = Math.hypot(dx, dz) / (radio + 0.4);
            if (d > 1) continue;
            int cima = roja ? (int) Math.round(Math.sqrt(1 - d * d) * radio * 0.75) : (int) Math.round((1 - d * d * d) * radio * 0.3);
            int hasta = roja ? (d > 0.72 ? -1 - radio / 6 : cima - 1) : cima;
            for (int k = Math.min(hasta, cima); k <= cima; k++) l.pon(x + dx, h + alto + k, z + dz, copa);
            // Un poco de luz bajo las grandes.
            if (radio > 4 && d < 0.6 && d > 0.25 && Mapa.azar(x + dx, 6, z + dz) < 0.06) l.pon(x + dx, h + alto + Math.min(hasta, cima) - 1, z + dz, Blocks.SHROOMLIGHT);
        }
    }

    private static void hongo(Lienzo l, int x, int h, int z, int alto, double radio, Random r) {
        for (int k = 0; k <= alto; k++) l.disco(x, h + k, z, radio > 6 ? 2.3 : radio > 4 ? 1.2 : 0.4, Blocks.CRIMSON_STEM);
        int capas = (int) Math.round(radio * 1.4);
        for (int k = -capas; k <= 1; k++) {
            double n = k > 0 ? radio * 0.55 : radio * (0.75 + 0.25 * Math.sin((k + capas) * 1.1)), hueco = k > -1 ? 0 : n - 1.5;
            int m = (int) Math.ceil(n);
            for (int dx = -m; dx <= m; dx++) for (int dz = -m; dz <= m; dz++) {
                double d = Math.hypot(dx, dz), a = Mapa.azar(x + dx, h + k, z + dz);
                if (d > n + 0.2 || d < hueco || (k < -capas / 2 && a < 0.45)) continue;
                l.siAire(x + dx, h + alto + k, z + dz, (a > 0.93 ? Blocks.SHROOMLIGHT : Blocks.NETHER_WART_BLOCK).defaultBlockState());
            }
        }
    }

    /** Pico que se afila, algo inclinado. */
    private static void aguja(Lienzo l, int x, int h, int z, int alto, double radio, double inclina, Random r, Block... mezcla) {
        double ax = (r.nextDouble() - 0.5) * 2 * inclina, az = (r.nextDouble() - 0.5) * 2 * inclina;
        for (int k = -2; k <= alto; k++) l.disco((int) Math.round(x + ax * k), h + k, (int) Math.round(z + az * k), radio * Math.pow(1 - Math.max(0, k) / (alto + 1.0), 0.8), mezcla);
    }

    private static void cristal(Lienzo l, double ax, double ay, double az, double bx, double by, double bz, double radio) {
        int pasos = (int) (Math.hypot(Math.hypot(bx - ax, bz - az), by - ay) * 1.6);
        for (int i = 0; i <= pasos; i++) {
            double t = (double) i / pasos, n = radio * (t < 0.72 ? 1 : (1 - t) / 0.28);
            int m = (int) Math.ceil(n), cx = (int) Math.floor(ax + (bx - ax) * t), cy = (int) Math.floor(ay + (by - ay) * t), cz = (int) Math.floor(az + (bz - az) * t);
            for (int dx = -m; dx <= m; dx++) for (int dz = -m; dz <= m; dz++) {
                // Sección en rombo, con las aristas de cristal que deja pasar la luz.
                double d = Math.abs(dx) + Math.abs(dz);
                if (d <= n * 1.25) l.pon(cx + dx, cy, cz + dz, d > n * 1.25 - 1 && radio > 1.5 && Mapa.azar(cx + dx, cy / 3, cz + dz) < 0.3 ? Blocks.PURPLE_STAINED_GLASS : Blocks.AMETHYST_BLOCK);
            }
        }
    }

    private static void cristales(Lienzo l, int x, int h, int z, int alto, Random r) {
        l.disco(x, h, z, 2.6, Blocks.CALCITE, Blocks.AMETHYST_BLOCK);
        for (int i = 0; i < 4; i++) {
            double a = r.nextDouble() * Math.PI * 2, n = alto * (1 - i * 0.2), abre = i == 0 ? 0.1 : 0.45;
            cristal(l, x + 0.5, h - 1, z + 0.5, x + 0.5 + Math.cos(a) * n * abre, h + n, z + 0.5 + Math.sin(a) * n * abre, i == 0 ? 1.3 : 0.9);
        }
    }

    private static void roca(Lienzo l, int x, int h, int z, double radio, Block... mezcla) {
        int n = (int) Math.ceil(radio) + 1;
        for (int dx = -n; dx <= n; dx++) for (int dy = -n; dy <= n; dy++) for (int dz = -n; dz <= n; dz++)
            if (dx * dx + dy * dy * 1.5 + dz * dz < radio * radio * (1 + Mapa.ruido3(x + dx, h + dy, z + dz, 3.5) * 0.45)) l.pon(x + dx, h + dy, z + dz, Mapa.elige(x + dx, dy, z + dz, mezcla));
    }

    private static void lapida(Lienzo l, int x, int z, Random r) {
        int h = Mapa.altura(x, z), t = r.nextInt(4);
        if (t == 0 || Mapa.pendiente(x, z) > 2 || Mapa.camino(x, z) < 5) return;
        l.pon(x, h + 1, z, t == 1 ? Blocks.CHISELED_STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS);
        l.pon(x, h + 2, z, t == 3 ? Blocks.STONE_BRICK_WALL : Blocks.STONE_BRICK_SLAB);
        for (int k = 1; k <= 2; k++) l.pon(x, Mapa.altura(x, z + k), z + k, Blocks.PODZOL);
    }

    /** Lo que queda de un muro: un tramo corto que se va deshaciendo. */
    private static void escombro(Lienzo l, int x, int z, Random r) {
        boolean ejeX = r.nextBoolean();
        int largo = 3 + r.nextInt(5), alto = 2 + r.nextInt(3);
        for (int i = 0; i < largo; i++) {
            int px = x + (ejeX ? i : 0), pz = z + (ejeX ? 0 : i), h = Mapa.altura(px, pz), n = alto - i * alto / largo - (Mapa.azar(px, 2, pz) < 0.3 ? 1 : 0);
            for (int k = 0; k <= n; k++) l.pon(px, h + k, pz, Mapa.elige(px, h + k, pz, Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.COBBLED_DEEPSLATE));
        }
    }

    private static void caido(Lienzo l, int x, int z, Random r, Block tronco) {
        double a = r.nextDouble() * Math.PI, n = 4 + r.nextInt(4);
        int bx = x + (int) (Math.cos(a) * n), bz = z + (int) (Math.sin(a) * n);
        l.linea(x + 0.5, Mapa.altura(x, z) + 1.5, z + 0.5, bx + 0.5, Mapa.altura(bx, bz) + 1.5, bz + 0.5, 0, 0, tronco);
    }

    private static void costilla(Lienzo l, int x, int h, int z, Random r) {
        double a = r.nextDouble() * Math.PI * 2, n = 4 + r.nextInt(5), px = x, py = h - 1, pz = z;
        for (int k = 1; k <= 7; k++) {
            double t = k / 7.0 * 2.1, q = (1 - Math.cos(t)) * n * 0.6;
            double fx = x + Math.cos(a) * q, fy = h - 1 + Math.sin(t) * n * 1.25, fz = z + Math.sin(a) * q;
            l.linea(px, py, pz, fx, fy, fz, k < 4 && n > 5 ? 1 : 0, 0, Blocks.BONE_BLOCK);
            px = fx;
            py = fy;
            pz = fz;
        }
    }

    /** Restos de otros animales grandes: el lomo medio enterrado y las costillas a pares. */
    private static void espinazo(Lienzo l, int x, int z, Random r) {
        double a = r.nextDouble() * Math.PI, n = 2.4 + r.nextDouble() * 1.8;
        int tramos = 4 + r.nextInt(3);
        for (int i = 0; i < tramos; i++) {
            double px = x + Math.cos(a) * (i - tramos / 2.0) * 2.2, pz = z + Math.sin(a) * (i - tramos / 2.0) * 2.2, tam = n * (1 - Math.abs(i - tramos / 2.0) / tramos);
            int h = Mapa.altura((int) Math.floor(px), (int) Math.floor(pz));
            l.linea(px, h + tam * 1.5, pz, px + Math.cos(a) * 2.2, h + tam * 1.5, pz + Math.sin(a) * 2.2, 0, 0, Blocks.BONE_BLOCK);
            for (int lado = -1; lado <= 1; lado += 2) {
                double fx = px - Math.sin(a) * tam * lado, fz = pz + Math.cos(a) * tam * lado;
                l.linea(px, h + tam * 1.5, pz, fx, h + tam, fz, 0, 0, Blocks.BONE_BLOCK);
                l.linea(fx, h + tam, fz, px - Math.sin(a) * tam * 0.8 * lado, h, pz + Math.cos(a) * tam * 0.8 * lado, 0, 0, Blocks.BONE_BLOCK);
            }
        }
    }

    /** Rocas a los lados y encima de la entrada a una cueva, y dos faroles naranjas que la señalan. */
    static void boca(Lienzo l, Cuevas.Boca b) {
        if (b.zona() == Zona.ABISMO && Mapa.altura(b.x(), b.z()) < 50) return;
        Random r = Lienzo.azar(b.x(), b.z(), 71);
        for (int lado = -1; lado <= 1; lado += 2) {
            for (int d = 7; d <= 21; d += 7) penasco(l, b, d, lado * (9.5 + r.nextDouble()), 2.6 + d * 0.1 + r.nextDouble() * 0.8);
            int x = 0, z = 0, h = 0;
            // Lo más cerca posible, pero en suelo firme.
            for (int k = 7; k <= 14; k++) {
                x = (int) Math.round(b.x() - b.dz() * k * lado);
                z = (int) Math.round(b.z() + b.dx() * k * lado);
                h = Mapa.altura(x, z);
                if (!Cuevas.hueco(x, h, z)) break;
            }
            // Un bloque entero de luz: se distingue de lejos y no se confunde con los farolillos azules del camino.
            l.caja(x, h - 1, z, x, h + 4, z, Blocks.DARK_OAK_LOG);
            l.pon(x, h + 5, z, Blocks.SHROOMLIGHT);
            l.pon(x, h + 6, z, Blocks.DARK_OAK_SLAB);
        }
        // El dintel va donde el túnel ya tiene techo.
        for (int d = 14; d <= 60; d++) {
            int x = (int) Math.round(b.x() + b.dx() * d), z = (int) Math.round(b.z() + b.dz() * d);
            if (Cuevas.cercaDeBoca(x, z, 0)) continue;
            for (int k = -1; k <= 1; k++) penasco(l, b, d + (k == 0 ? 5 : 3), k * 7, k == 0 ? 7.5 : 5.5);
            break;
        }
    }

    private static void penasco(Lienzo l, Cuevas.Boca b, double d, double lado, double radio) {
        int cx = (int) Math.round(b.x() + b.dx() * d - b.dz() * lado), cz = (int) Math.round(b.z() + b.dz() * d + b.dx() * lado), n = (int) Math.ceil(radio) + 1, ch = Mapa.altura(cx, cz);
        for (int dx = -n; dx <= n; dx++) for (int dz = -n; dz <= n; dz++) {
            int x = cx + dx, z = cz + dz;
            // Solo sobre suelo firme: nunca dentro de la rampa.
            if (!l.dentro(x, z) || Cuevas.cercaDeBoca(x, z, 0.5) && Cuevas.hueco(x, Mapa.altura(x, z), z)) continue;
            int h = Mapa.altura(x, z);
            for (int y = h; y <= ch + n; y++) {
                int dy = y - ch;
                if (dx * dx + dy * dy * 1.3 + dz * dz < radio * radio * (1 + Mapa.ruido3(x, y, z, 3.5) * 0.45)) l.pon(x, y, z, Mapa.roca(b.zona(), x, y, z));
            }
        }
    }

    private static void pilar(Lienzo l, int x, int h, int z, int alto, Random r) {
        double fase = r.nextDouble() * 6, radio = 1.4 + r.nextDouble() * 1.1;
        for (int k = -1; k <= alto; k++) {
            double n = radio + Math.sin(k * 0.8 + fase) * 0.45 + (k > alto - 3 ? 0.9 : 0) + (k < 2 ? (2 - k) * 0.4 : 0);
            int m = (int) Math.ceil(n);
            for (int dx = -m; dx <= m; dx++) for (int dz = -m; dz <= m; dz++) if (dx * dx + dz * dz <= n * n) l.pon(x + dx, h + k, z + dz, Mapa.banda(x, h + k, z));
        }
    }

    private static void tentaculo(Lienzo l, int x, int h, int z, int alto, Random r) {
        double a = r.nextDouble() * Math.PI * 2, giro = (r.nextDouble() - 0.5) * 0.7, px = x + 0.5, py = h - 1, pz = z + 0.5, sube = 1;
        int n = (int) (alto * 1.4);
        for (int k = 0; k < n; k++) {
            double t = (double) k / n, fx = px + Math.cos(a) * t * 0.95, fy = py + sube, fz = pz + Math.sin(a) * t * 0.95;
            l.linea(px, py, pz, fx, fy, fz, 1.6 * (1 - t), 1.6 * (1 - t), Blocks.SCULK);
            px = fx;
            py = fy;
            pz = fz;
            a += giro;
            sube = 1 - t * 1.35;
        }
        l.pon((int) Math.floor(px), (int) Math.floor(py), (int) Math.floor(pz), Blocks.SCULK_CATALYST);
    }
}
