package com.hcuadrado428.purgatorio.mapa;

import com.hcuadrado428.purgatorio.mapa.Cuevas.Caverna;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;

import java.util.Random;

/**
 * Biomas de bajo tierra, que no tienen por qué parecerse a lo que hay encima: roca, suelo, techo, desnivel y
 * piezas de cada uno. La luz sale de cosas con sentido, repartidas sin orden: hogueras, setas, cristales, lava.
 */
final class Grutas {
    enum Gruta {
        JARDIN, OSARIO, MINA, SETAS, RAICES, PROFUNDA, GLACIAR, GEODA, GOTERAS, TEMPLO, MAGMA, CARMESI, DISTORSION, MAR, LUCIERNAGAS, ARRECIFE, PANAL, COBRE, RUEDO;

        String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    static final BlockState FAROL_SALIDA = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
    static final BlockState FAROL = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
    private static final BlockState HOJA = Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), FLOR = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    private static final BlockState LAMPARA = Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true);
    private static final Block[] TABLA = {Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS};
    private static final Block[] TUBO = {Blocks.OXIDIZED_COPPER, Blocks.WEATHERED_COPPER, Blocks.OXIDIZED_CUT_COPPER};

    private Grutas() {}

    // ---------------------------------------------------------------- roca

    static Block roca(Gruta g, int x, int y, int z) {
        double a = Mapa.azar(x, y, z);
        if (a < 0.0035) return Blocks.DEEPSLATE_IRON_ORE;
        if (a < 0.0095) return Blocks.DEEPSLATE_COAL_ORE;
        double v = Mapa.ruido3(x, y * 1.6, z, 17);
        return switch (g) {
            case JARDIN -> v > 0.32 ? Blocks.MOSS_BLOCK : v < -0.45 ? Blocks.CLAY : Blocks.STONE;
            case OSARIO -> v > 0.4 ? Blocks.SOUL_SOIL : v < -0.55 ? Blocks.BONE_BLOCK : Blocks.DEEPSLATE;
            case MINA -> v > 0.35 ? Blocks.COBBLED_DEEPSLATE : v < -0.5 ? Blocks.TUFF : Blocks.DEEPSLATE;
            case SETAS -> v > 0.35 ? Blocks.ROOTED_DIRT : v < -0.45 ? Blocks.TUFF : Blocks.STONE;
            case RAICES -> v > 0.3 ? Blocks.ROOTED_DIRT : v < -0.4 ? Blocks.PACKED_MUD : Blocks.DIRT;
            case PROFUNDA -> v > 0.3 ? Blocks.SCULK : Blocks.DEEPSLATE;
            case GLACIAR -> v > 0.05 ? Blocks.PACKED_ICE : v < -0.6 ? Blocks.BLUE_ICE : Blocks.DEEPSLATE;
            case GEODA -> v > 0.42 ? Blocks.AMETHYST_BLOCK : v > 0.15 ? Blocks.CALCITE : Blocks.SMOOTH_BASALT;
            case GOTERAS -> v > 0.25 ? Blocks.DRIPSTONE_BLOCK : v < -0.5 ? Blocks.GRANITE : Blocks.STONE;
            case TEMPLO -> Mapa.banda(x, y, z);
            case MAGMA -> v > 0.35 ? Blocks.SMOOTH_BASALT : v < -0.6 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE;
            case CARMESI -> v > 0.45 ? Blocks.NETHER_WART_BLOCK : v < -0.45 ? Blocks.BLACKSTONE : Blocks.NETHERRACK;
            case DISTORSION -> v > 0.4 ? Blocks.WARPED_WART_BLOCK : v < -0.3 ? Blocks.BLACKSTONE : Blocks.NETHERRACK;
            case MAR -> v > 0.3 ? Blocks.PRISMARINE : v < -0.4 ? Blocks.DARK_PRISMARINE : Blocks.STONE;
            case LUCIERNAGAS -> v > 0.35 ? Blocks.MOSSY_COBBLESTONE : v < -0.4 ? Blocks.TUFF : Blocks.DEEPSLATE;
            case ARRECIFE -> v > 0.3 ? Blocks.DEAD_BRAIN_CORAL_BLOCK : v < -0.4 ? Blocks.SANDSTONE : Blocks.SMOOTH_SANDSTONE;
            case PANAL -> v > 0.3 ? Blocks.HONEYCOMB_BLOCK : v < -0.4 ? Blocks.YELLOW_TERRACOTTA : Blocks.SMOOTH_SANDSTONE;
            case COBRE -> v > 0.45 ? Blocks.RAW_COPPER_BLOCK : v < -0.4 ? Blocks.GRANITE : Blocks.TUFF;
            case RUEDO -> v > 0.4 ? Blocks.BLACKSTONE : Blocks.DEEPSLATE;
        };
    }

    // ---------------------------------------------------------------- desnivel

    /** Desnivel de cada caverna, que se suma a un suelo casi plano. {@code d} va de 0 en el centro a 1 en la pared. */
    static double relieve(Gruta g, double dx, double dz, double d, double radio) {
        double eje = Math.min(Math.abs(dx), Math.abs(dz)), n = Mapa.ruido(dx + 40, dz + radio * 90, 21), amplio = Mapa.ruido(dx + radio * 70, dz, 46);
        return switch (g) {
            // Galería alta alrededor de un ruedo, con cuatro rampas.
            case RUEDO -> 5 * (eje < 4 ? Mapa.suave(0.40, 0.66, d) : Mapa.suave(0.57, 0.59, d));
            // Tarima de tres escalones en el centro: quien la tiene, manda, pero se sube por los cuatro lados.
            case PROFUNDA -> eje < 4 ? 9 * (1 - Mapa.suave(0.10, 0.50, d)) : 3 * (3 - Mapa.suave(0.16, 0.175, d) - Mapa.suave(0.29, 0.305, d) - Mapa.suave(0.42, 0.435, d));
            // Garganta con un borde alto a cada lado.
            case TEMPLO -> 8 * (Math.abs(Math.abs(dx) - radio * 0.42) < 6 ? Mapa.suave(5, 25, Math.abs(dz)) : Mapa.suave(14, 15, Math.abs(dz)));
            // Dos ríos de lava que cruzan la cueva, con pasos firmes cada poco.
            case MAGMA -> {
                double rio = Math.abs(Math.abs(dz) - 28 + 13 * Math.sin(dx / 16)), paso = Math.abs(Math.IEEEremainder(dx + 5, 24));
                yield (paso < 3 ? 0 : -4 * (1 - Mapa.suave(5, 6.5, rio))) + 3 * Mapa.suave(0.1, 0.4, amplio) * Mapa.suave(9, 18, rio);
            }
            // Lago en anillo con una isla y cuatro pasos.
            case JARDIN -> eje < 4 ? 0 : -4 * Mapa.suave(0.20, 0.25, d) * (1 - Mapa.suave(0.42, 0.47, d));
            // Mar hondo con islotes y dos lenguas de tierra que lo cruzan.
            case MAR -> {
                double lengua = Math.min(Math.abs(dx + 9 * Math.sin(dz / 13)), Math.abs(dz + 9 * Math.cos(dx / 15)));
                double fondo = -9 * (1 - Mapa.suave(0.60, 0.80, d));
                yield Math.max(fondo * Mapa.suave(3.2, 7.5, lengua), fondo + 10 * Mapa.suave(0.42, 0.62, n));
            }
            // Cantera: dos bancadas hacia abajo con rampas en cruz.
            case MINA -> eje < 4 ? -6 * (1 - Mapa.suave(0.16, 0.58, d)) : -3 * (2 - Mapa.suave(0.28, 0.295, d) - Mapa.suave(0.47, 0.485, d));
            case RAICES -> n * 3.4 - 0.4 - 1.6 * Mapa.suave(0.1, 0.5, amplio);
            case GEODA -> 6 * d * d + n * 1.2;
            case GOTERAS -> amplio * 4.5 + n * 1.5;
            case GLACIAR -> 3 * Mapa.suave(0.15, 0.4, amplio) + n;
            case CARMESI, DISTORSION -> amplio * 4 + n * 1.2;
            case LUCIERNAGAS, SETAS -> amplio * 3 + n;
            case ARRECIFE -> amplio * 3 + n * 1.6;
            case OSARIO -> amplio * 2;
            case PANAL -> Math.round(amplio * 2.4);
            case COBRE -> 0;
        };
    }

    // ---------------------------------------------------------------- suelo y techo

    /** Suelo {@code s} y techo {@code t} macizos, con aire entre medias. */
    static void columna(Lienzo l, Gruta g, int x, int z, int s, int t) {
        double a = Mapa.azar(x, s, z), b = Mapa.azar(z, t, x), mancha = Mapa.ruido(x + 200, z + s * 3, 12);
        int alto = t - s - 1;
        boolean cabe = alto > 5;
        switch (g) {
            case JARDIN -> {
                l.pon(x, s, z, mancha > -0.45 ? Blocks.MOSS_BLOCK : Blocks.ROOTED_DIRT);
                planta(l, x, s, z, a < 0.10 ? Blocks.MOSS_CARPET : a < 0.17 ? Blocks.GRASS : a < 0.185 ? Blocks.AZALEA : a < 0.195 ? Blocks.FLOWERING_AZALEA : null);
                if (mancha < 0.3) l.pon(x, t, z, Blocks.MOSS_BLOCK);
                if (cabe && b < 0.055) bayas(l, x, t, z, Math.min(8, alto - 4), 0.55);
                else if (b < 0.063 && mancha < 0.3) l.pon(x, t - 1, z, Blocks.SPORE_BLOSSOM);
            }
            case OSARIO -> {
                l.pon(x, s, z, mancha > 0.35 ? Blocks.SOUL_SAND : mancha < -0.4 ? Blocks.DEEPSLATE_TILES : Blocks.SOUL_SOIL);
                if (a < 0.008) l.pon(x, s + 1, z, Blocks.SKELETON_SKULL);
                else if (a < 0.013) l.pon(x, s + 1, z, velas(1 + (int) (a * 1000) % 3));
                if (b < 0.02) l.pon(x, t - 1, z, Blocks.COBWEB);
                luzColgada(l, x, t, z, b, cabe);
            }
            case MINA -> {
                l.pon(x, s, z, mancha > 0.2 ? Blocks.GRAVEL : Blocks.COBBLED_DEEPSLATE);
                estalactita(l, x, s, t, z, a, b, 0.012);
                if (a > 0.98) l.pon(x, s, z, a > 0.993 ? Blocks.DEEPSLATE_GOLD_ORE : a > 0.987 ? Blocks.DEEPSLATE_LAPIS_ORE : Blocks.DEEPSLATE_IRON_ORE);
            }
            case SETAS -> {
                l.pon(x, s, z, mancha > -0.5 ? Blocks.MYCELIUM : Blocks.PODZOL);
                planta(l, x, s, z, a < 0.03 ? Blocks.RED_MUSHROOM : a < 0.07 ? Blocks.BROWN_MUSHROOM : null);
                if (b < 0.09) l.pon(x, t, z, b < 0.012 ? Blocks.SHROOMLIGHT : Blocks.ROOTED_DIRT);
                if (b < 0.09 && b >= 0.02) l.pon(x, t - 1, z, Blocks.HANGING_ROOTS);
            }
            case RAICES -> {
                l.pon(x, s, z, mancha > 0.2 ? Blocks.PODZOL : mancha < -0.4 ? Blocks.MUD : Blocks.ROOTED_DIRT);
                planta(l, x, s, z, a < 0.05 ? Blocks.FERN : a < 0.06 ? Blocks.BROWN_MUSHROOM : null);
                if (b < 0.18) {
                    l.pon(x, t, z, Blocks.ROOTED_DIRT);
                    l.pon(x, t - 1, z, Blocks.HANGING_ROOTS);
                } else if (cabe && b < 0.24) colgar(l, x, t, z, 1 + (int) (Mapa.azar(x, 4, z) * Math.min(7, alto - 4)), Blocks.MANGROVE_ROOTS);
                else if (cabe && b > 0.985) bayas(l, x, t, z, Math.min(6, alto - 4), 0.7);
            }
            case PROFUNDA -> {
                l.pon(x, s, z, mancha > 0.35 ? Blocks.SCULK : mancha < -0.3 ? Blocks.DEEPSLATE_TILES : Blocks.TUFF);
                if (a < 0.006) l.pon(x, s, z, Blocks.SCULK_CATALYST);
                if (mancha > 0) l.pon(x, t, z, Blocks.SCULK);
                luzColgada(l, x, t, z, b, cabe);
            }
            case GLACIAR -> {
                l.pon(x, s, z, mancha > -0.2 ? Blocks.SNOW_BLOCK : Blocks.PACKED_ICE);
                if (b < 0.008) l.pon(x, t, z, Blocks.SEA_LANTERN);
                else if (cabe && b < 0.09) colgar(l, x, t, z, 1 + (int) (Mapa.azar(x, 4, z) * Math.min(6, alto - 4)), Blocks.PACKED_ICE);
            }
            case GEODA -> {
                l.pon(x, s, z, mancha > 0.25 ? Blocks.AMETHYST_BLOCK : mancha > -0.2 ? Blocks.CALCITE : Blocks.SMOOTH_BASALT);
                if (mancha > 0.25 && a < 0.22) l.pon(x, s + 1, z, brote(a, Direction.UP));
                if (b < 0.2) {
                    l.pon(x, t, z, Blocks.AMETHYST_BLOCK);
                    if (b < 0.08) l.pon(x, t - 1, z, brote(b * 3, Direction.DOWN));
                }
                if (b > 0.995) l.pon(x, t, z, Blocks.PEARLESCENT_FROGLIGHT);
            }
            case GOTERAS -> {
                l.pon(x, s, z, mancha > 0.3 ? Blocks.CALCITE : mancha < -0.35 ? Blocks.GRAVEL : Blocks.DRIPSTONE_BLOCK);
                estalactita(l, x, s, t, z, a, b, 0.09);
                luzColgada(l, x, t, z, b, cabe);
            }
            case TEMPLO -> {
                l.pon(x, s, z, mancha > 0.35 ? Blocks.RED_SAND : mancha > -0.2 ? Blocks.RED_SANDSTONE : Blocks.CUT_RED_SANDSTONE);
                l.pon(x, s - 1, z, Blocks.RED_SANDSTONE);
                if (b > 0.993) l.pon(x, t, z, Blocks.OCHRE_FROGLIGHT);
                else if (mancha < 0) estalactita(l, x, s, t, z, 1, b, 0.03);
            }
            case MAGMA -> {
                l.pon(x, s, z, mancha > 0.62 ? Blocks.MAGMA_BLOCK : mancha < -0.2 ? Blocks.BASALT : Blocks.BLACKSTONE);
                if (cabe && b < 0.08) colgar(l, x, t, z, 1 + (int) (Mapa.azar(x, 4, z) * Math.min(7, alto - 4)), Blocks.BASALT);
                if (b > 0.993) l.pon(x, t, z, Blocks.SHROOMLIGHT);
            }
            case CARMESI, DISTORSION -> {
                boolean azul = g == Gruta.DISTORSION;
                l.pon(x, s, z, mancha <= -0.4 ? Blocks.NETHERRACK : azul ? Blocks.WARPED_NYLIUM : Blocks.CRIMSON_NYLIUM);
                planta(l, x, s, z, mancha <= -0.4 ? null : a < 0.12 ? (azul ? Blocks.WARPED_ROOTS : Blocks.CRIMSON_ROOTS) : a < 0.14 ? (azul ? Blocks.WARPED_FUNGUS : Blocks.CRIMSON_FUNGUS) : azul && a < 0.2 ? Blocks.NETHER_SPROUTS : null);
                if (b < 0.011) l.pon(x, t, z, Blocks.SHROOMLIGHT);
                else if (cabe && b < 0.08 && !azul) {
                    int n = 1 + (int) (Mapa.azar(x, 9, z) * Math.min(7, alto - 4));
                    for (int k = 1; k <= n; k++) l.pon(x, t - k, z, k == n ? Blocks.WEEPING_VINES : Blocks.WEEPING_VINES_PLANT);
                } else if (cabe && azul && b < 0.05) colgar(l, x, t, z, 1 + (int) (Mapa.azar(x, 4, z) * Math.min(6, alto - 4)), Blocks.WARPED_WART_BLOCK);
            }
            case MAR -> {
                l.pon(x, s, z, mancha > 0.25 ? Blocks.SAND : mancha < -0.3 ? Blocks.PRISMARINE : Blocks.GRAVEL);
                l.pon(x, s - 1, z, Blocks.PRISMARINE);
                if (b < 0.007) l.pon(x, t, z, Blocks.SEA_LANTERN);
                else if (b > 0.97) l.pon(x, t, z, Blocks.PRISMARINE_BRICKS);
            }
            case LUCIERNAGAS -> {
                l.pon(x, s, z, mancha > -0.1 ? Blocks.MOSS_BLOCK : mancha < -0.45 ? Blocks.MUD : Blocks.MOSSY_COBBLESTONE);
                planta(l, x, s, z, mancha <= -0.1 ? null : a < 0.1 ? Blocks.FERN : a < 0.2 ? Blocks.MOSS_CARPET : null);
                if (cabe && b < 0.10) bayas(l, x, t, z, Math.min(alto > 28 ? 20 : 11, alto - 3), 0.85);
                else if (b < 0.24) l.pon(x, t - 1, z, Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.UP), true));
            }
            case ARRECIFE -> {
                l.pon(x, s, z, mancha > -0.35 ? Blocks.SAND : Blocks.GRAVEL);
                l.pon(x, s - 1, z, Blocks.SANDSTONE);
                if (a < 0.012) l.pon(x, s, z, Blocks.DEAD_TUBE_CORAL_BLOCK);
                if (b < 0.008) l.pon(x, t, z, Blocks.SEA_LANTERN);
                else if (cabe && b < 0.05) colgar(l, x, t, z, 1 + (int) (Mapa.azar(x, 4, z) * 3), Blocks.DEAD_FIRE_CORAL_BLOCK);
            }
            case PANAL -> {
                l.pon(x, s, z, mancha > 0.2 ? Blocks.HONEYCOMB_BLOCK : mancha < -0.4 ? Blocks.YELLOW_TERRACOTTA : Blocks.SMOOTH_SANDSTONE);
                if (b < 0.013) l.pon(x, t, z, Blocks.OCHRE_FROGLIGHT);
                else if (cabe && b < 0.07) colgar(l, x, t, z, 1 + (int) (Mapa.azar(x, 4, z) * 4), Blocks.HONEYCOMB_BLOCK);
            }
            case COBRE -> {
                l.pon(x, s, z, mancha > 0.3 ? Blocks.WEATHERED_CUT_COPPER : mancha < -0.4 ? Blocks.OXIDIZED_CUT_COPPER : Blocks.TUFF);
                if (a > 0.988) l.pon(x, s, z, Blocks.DEEPSLATE_COPPER_ORE);
                if (b < 0.006) l.pon(x, t, z, LAMPARA);
                else if (cabe && b < 0.03) colgar(l, x, t, z, 2 + (int) (Mapa.azar(x, 4, z) * Math.min(5, alto - 5)), Blocks.CHAIN);
            }
            case RUEDO -> {
                l.pon(x, s, z, mancha > 0.3 ? Blocks.CRYING_OBSIDIAN : mancha < -0.3 ? Blocks.BLACKSTONE : Blocks.SOUL_SOIL);
                luzColgada(l, x, t, z, b, cabe);
            }
        }
    }

    private static void planta(Lienzo l, int x, int s, int z, Block b) {
        if (b != null) l.pon(x, s + 1, z, b);
    }

    private static void colgar(Lienzo l, int x, int t, int z, int n, Block b) {
        for (int k = 1; k <= n; k++) l.pon(x, t - k, z, b);
    }

    private static void bayas(Lienzo l, int x, int t, int z, int hasta, double luz) {
        int n = 1 + (int) (Mapa.azar(x, 9, z) * hasta);
        for (int k = 1; k <= n; k++) l.pon(x, t - k, z, (k == n ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState().setValue(CaveVines.BERRIES, Mapa.azar(x, t - k, z) < luz));
    }

    private static BlockState velas(int n) {
        return Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, n).setValue(CandleBlock.LIT, true);
    }

    private static BlockState brote(double a, Direction d) {
        return (a < 0.09 ? Blocks.AMETHYST_CLUSTER : a < 0.15 ? Blocks.LARGE_AMETHYST_BUD : Blocks.MEDIUM_AMETHYST_BUD).defaultBlockState().setValue(AmethystClusterBlock.FACING, d);
    }

    private static void luzColgada(Lienzo l, int x, int t, int z, double b, boolean cabe) {
        if (!cabe || b < 0.9945) return;
        int n = b > 0.998 ? 2 : 0;
        for (int k = 1; k <= n; k++) l.pon(x, t - k, z, Blocks.CHAIN);
        l.pon(x, t - n - 1, z, FAROL);
    }

    private static void estalactita(Lienzo l, int x, int s, int t, int z, double a, double b, double prob) {
        int alto = t - s - 1;
        if (alto < 5) return;
        if (b < prob) punta(l, x, t, z, Direction.DOWN, 1 + (int) (Mapa.azar(x, 4, z) * Math.min(alto > 28 ? 13 : 6, alto - 4)));
        else if (a < prob * 0.25) punta(l, x, s, z, Direction.UP, 1 + (int) (Mapa.azar(x, 5, z) * 3));
    }

    private static void punta(Lienzo l, int x, int y, int z, Direction d, int n) {
        l.pon(x, y, z, Blocks.DRIPSTONE_BLOCK);
        for (int k = 1; k <= n; k++) {
            DripstoneThickness g = k == n ? DripstoneThickness.TIP : k == n - 1 ? DripstoneThickness.FRUSTUM : k == 1 ? DripstoneThickness.BASE : DripstoneThickness.MIDDLE;
            l.pon(x, y + k * d.getStepY(), z, Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION, d).setValue(PointedDripstoneBlock.THICKNESS, g));
        }
    }

    // ---------------------------------------------------------------- piezas grandes

    private interface Pieza {
        void en(int x, int suelo, int z, int techo, Random r);
    }

    /** En un punto de la caverna, si queda sitio y no tapa el claro, el agua ni un pozo. */
    private static void en(Lienzo l, Caverna c, BlockPos claro, int x, int z, double hasta, Pieza p) {
        if (!l.toca(x, z, 13) || Math.hypot(x - claro.getX(), z - claro.getZ()) < 8 || Cuevas.cercaDePozo(x, z, 10)) return;
        double d = c.d(x, z);
        if (d > hasta) return;
        int s = c.suelo(x, z, d), t = Math.min(c.techo(x, z, d), Mapa.altura(x, z) - 8);
        if (t - s > 7 && (c.liquido() == null || s >= c.y() - 1)) p.en(x, s, z, t, Lienzo.azar(x, z, 61));
    }

    /** La pieza en puntos repartidos sin orden, uno por celda, menos los que salten según {@code parte}. */
    private static void repartir(Lienzo l, Caverna c, BlockPos claro, int celda, double parte, double hasta, int sal, Pieza p) {
        int n = (int) (c.radio() * 1.6 / celda) + 1;
        for (int i = -n; i <= n; i++) for (int j = -n; j <= n; j++) {
            Random r = Lienzo.azar(c.x() + i, c.z() + j, 60 + sal);
            int x = c.x() + i * celda + r.nextInt(celda * 3 / 4), z = c.z() + j * celda + r.nextInt(celda * 3 / 4);
            if (r.nextDouble() < parte) en(l, c, claro, x, z, hasta, p);
        }
    }

    static void construir(Lienzo l, Caverna c) {
        BlockPos claro = Cuevas.orilla(c);
        switch (c.tipo()) {
            case JARDIN -> {
                // Azaleas viejas, de copa ancha.
                repartir(l, c, claro, 36, 0.85, 0.7, 2, (x, s, z, t, r) -> {
                    int alto = Math.min(t - s - 9, 13 + r.nextInt(9));
                    if (alto < 11) return;
                    l.linea(x, s - 1, z, x, s + alto, z, 1.9, 1.1, Blocks.OAK_LOG);
                    for (int k = 0; k < 5; k++) {
                        double a = k * 1.257 + r.nextDouble(), n = 4 + r.nextDouble() * 3, y = s + alto - r.nextInt(alto / 3);
                        l.linea(x, y - 3, z, x + Math.cos(a) * n, y, z + Math.sin(a) * n, 0.8, 0.4, Blocks.OAK_LOG);
                        Flora.copa(l, x + Math.cos(a) * n, y + 1, z + Math.sin(a) * n, 3.6, (k & 1) == 0 ? HOJA : FLOR);
                    }
                    Flora.copa(l, x, s + alto + 1, z, 4.5, HOJA);
                });
                repartir(l, c, claro, 14, 0.7, 0.8, 1, (x, s, z, t, r) -> {
                    if (t - s > 12 && r.nextInt(3) > 0) Flora.arbol(l, x, s, z, r, Blocks.OAK_LOG, r.nextBoolean() ? HOJA : FLOR);
                    else Flora.columna(l, x, s, z, t, 1.7 + r.nextDouble(), Blocks.MOSS_BLOCK, Blocks.MOSSY_COBBLESTONE);
                });
            }
            case OSARIO -> {
                repartir(l, c, claro, 13, 0.85, 0.84, 1, (x, s, z, t, r) -> Flora.columna(l, x, s, z, t, 1.6 + r.nextDouble() * 0.9, r.nextInt(3) == 0 ? new Block[]{Blocks.BONE_BLOCK} : new Block[]{Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS}));
                // Sepulcros de piedra, a media altura.
                repartir(l, c, claro, 16, 0.7, 0.78, 2, (x, s, z, t, r) -> {
                    boolean ejeX = r.nextBoolean();
                    int a = ejeX ? 2 : 1, b = ejeX ? 1 : 2;
                    l.caja(x - a, s, z - b, x + a, s + 1, z + b, Blocks.POLISHED_DEEPSLATE);
                    l.caja(x - a, s + 2, z - b, x + a, s + 2, z + b, Blocks.DEEPSLATE_TILE_SLAB);
                    l.pon(x, s + 2, z, Blocks.CHISELED_DEEPSLATE);
                    l.pon(x, s + 3, z, velas(3));
                });
            }
            case MINA -> mina(l, c, claro);
            case SETAS -> {
                repartir(l, c, claro, 24, 0.75, 0.68, 1, (x, s, z, t, r) -> {
                    if (t - s < 13) return;
                    for (int k = s - 2; k < s + 6; k++) l.disco(x, k, z, 2, Blocks.MUSHROOM_STEM);
                    l.disco(x, s + 6, z, 6.4 + r.nextDouble() * 1.5, Blocks.BROWN_MUSHROOM_BLOCK);
                    l.disco(x, s + 5, z, 5, Blocks.SHROOMLIGHT, Blocks.MUSHROOM_STEM, Blocks.MUSHROOM_STEM, Blocks.MUSHROOM_STEM);
                    espiral(l, x, z, s, s + 6, r.nextDouble() * 6);
                });
                repartir(l, c, claro, 13, 0.55, 0.8, 2, (x, s, z, t, r) -> {
                    int alto = Math.max(2, Math.min(t - s - 9, 3 + r.nextInt(r.nextInt(3) == 0 ? 24 : 9)));
                    Flora.seta(l, x, s, z, alto, Math.min(9, 2 + alto / 3), r.nextInt(3) > 0);
                });
            }
            case RAICES -> repartir(l, c, claro, 17, 0.85, 0.82, 1, (x, s, z, t, r) -> {
                // Raíces del gran árbol que atraviesan el techo y se clavan en el suelo, algunas en arco.
                double a = r.nextDouble() * 6.28, n = 4 + r.nextDouble() * 7, bx = x + Math.cos(a) * n, bz = z + Math.sin(a) * n, medio = s + (t - s) * 0.5;
                l.linea(x, t + 2, z, x + Math.cos(a) * n * 0.35, medio, z + Math.sin(a) * n * 0.35, 1.2 + r.nextDouble() * 1.3, 1.4, Blocks.DARK_OAK_WOOD);
                l.linea(x + Math.cos(a) * n * 0.35, medio, z + Math.sin(a) * n * 0.35, bx, s - 2, bz, 1.4, 1, Blocks.DARK_OAK_WOOD);
                if (r.nextBoolean()) l.linea(x + Math.cos(a) * n * 0.35, medio, z + Math.sin(a) * n * 0.35, x - Math.cos(a + 0.8) * 5, s - 1, z - Math.sin(a + 0.8) * 5, 1.1, 0.8, Blocks.DARK_OAK_WOOD);
            });
            case PROFUNDA -> {
                for (int k = 0; k < 12; k++) {
                    double a = (k + 0.5) * Math.PI / 6, n = c.radio() * 0.6;
                    en(l, c, claro, (int) (c.x() + Math.cos(a) * n), (int) (c.z() + Math.sin(a) * n), 0.85, (x, s, z, t, r) -> l.caja(x - 1, s, z - 1, x + 1, s + 3 + (x & 1), z + 1, Blocks.POLISHED_DEEPSLATE));
                }
                // Marco vacío en lo alto de la tarima, y los restos de la ciudad alrededor.
                en(l, c, claro, c.x(), c.z(), 1, (x, s, z, t, r) -> {
                    for (int dz = -9; dz <= 9; dz++) for (int k = 0; k <= 15; k++) if (Math.abs(dz) > 7 || k > 13) l.caja(x, s + k, z + dz, x + 1, s + k, z + dz, Math.abs(dz) == 8 && k < 14 ? Blocks.CHISELED_DEEPSLATE : Blocks.POLISHED_DEEPSLATE);
                });
                repartir(l, c, claro, 19, 0.8, 0.9, 2, (x, s, z, t, r) -> {
                    if (c.d(x, z) < 0.5) return;
                    boolean ejeX = r.nextBoolean();
                    int alto = 3 + r.nextInt(6), n = 3 + r.nextInt(5);
                    for (int k = -n; k <= n; k++) {
                        if (Math.abs(k) < 1) continue;
                        int px = x + (ejeX ? k : 0), pz = z + (ejeX ? 0 : k);
                        l.caja(px, s - 1, pz, px, s + alto - (Mapa.azar(px, 3, pz) < 0.35 ? 2 : 0), pz, k % 3 == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES);
                    }
                    l.pon(x + (ejeX ? n + 1 : 0), s + 1, z + (ejeX ? 0 : n + 1), Blocks.SOUL_LANTERN);
                });
            }
            case GLACIAR -> {
                repartir(l, c, claro, 15, 0.75, 0.8, 1, (x, s, z, t, r) -> {
                    if (r.nextInt(3) == 0) Flora.columna(l, x, s, z, t, 1.8 + r.nextDouble() * 1.2, Blocks.PACKED_ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE);
                    else {
                        double a = r.nextDouble() * Math.PI;
                        for (int w = -4; w <= 4; w++) {
                            int px = (int) Math.round(x + Math.cos(a) * w), pz = (int) Math.round(z + Math.sin(a) * w);
                            l.caja(px, s - 1, pz, px + 1, s + (Math.abs(w) < 2 ? 1 : 3), pz, (w & 1) == 0 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE);
                        }
                    }
                });
            }
            case GEODA -> repartir(l, c, claro, 13, 0.7, 0.86, 1, (x, s, z, t, r) -> {
                Flora.roca(l, x, s, z, 2.3, Blocks.SMOOTH_BASALT, Blocks.AMETHYST_BLOCK);
                Flora.cristales(l, x, s, z, Math.min(t - s - 3, 6 + r.nextInt(r.nextInt(3) == 0 ? 22 : 8)), r);
                if (r.nextInt(3) == 0) Flora.cristal(l, x + 4, t + 1, z, x + 4 + r.nextInt(6), t - Math.min(16, (t - s) / 2), z + r.nextInt(7) - 3, 1.5);
            });
            case GOTERAS -> {
                repartir(l, c, claro, 15, 0.75, 0.82, 1, (x, s, z, t, r) -> Flora.columna(l, x, s, z, t, 1.6 + r.nextDouble() * 1.4, Blocks.DRIPSTONE_BLOCK));
                repartir(l, c, claro, 22, 0.6, 0.7, 2, (x, s, z, t, r) -> {
                    // Charcas de un bloque con el borde levantado.
                    l.disco(x, s, z, 4.2, Blocks.DRIPSTONE_BLOCK);
                    l.disco(x, s - 1, z, 4.2, Blocks.DRIPSTONE_BLOCK);
                    l.disco(x, s, z, 3.2, Blocks.WATER);
                    l.disco(x, s + 1, z, 4.2, Blocks.AIR);
                });
            }
            case TEMPLO -> {
                for (int lado = -1; lado <= 1; lado += 2) {
                    int px = c.x() + (int) (lado * c.radio() * 0.16);
                    for (int dz = -16; dz <= 16; dz++) for (int w = -1; w <= 1; w++) {
                        l.pon(px + w, c.y() + 9, c.z() + dz, Blocks.CUT_RED_SANDSTONE);
                        if (w != 0 && Math.floorMod(dz, 6) < 3) l.pon(px + w, c.y() + 10, c.z() + dz, Blocks.RED_SANDSTONE_WALL);
                    }
                }
                // Columnas talladas en lo alto de cada borde, unas enteras y otras partidas.
                for (int lado = -1; lado <= 1; lado += 2) for (int k = -7; k <= 7; k++) {
                    final int n = k;
                    en(l, c, claro, c.x() + k * 10, c.z() + lado * 20, 0.86, (x, s, z, t, r) -> {
                        int alto = r.nextInt(3) == 0 ? 2 + r.nextInt(3) : t - s;
                        for (int v = -1; v <= alto; v++) l.disco(x, s + v, z, v < 2 ? 1.5 : 1, v == 1 ? Blocks.CHISELED_RED_SANDSTONE : Blocks.CUT_RED_SANDSTONE);
                        if (alto < 6) l.pon(x, s + alto + 1, z, (n & 1) == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.CHISELED_RED_SANDSTONE);
                    });
                }
                repartir(l, c, claro, 18, 0.5, 0.8, 1, (x, s, z, t, r) -> Flora.roca(l, x, s, z, 1.8 + r.nextDouble(), Blocks.RED_SANDSTONE, Blocks.CUT_RED_SANDSTONE));
            }
            case MAGMA -> repartir(l, c, claro, 12, 0.6, 0.85, 1, (x, s, z, t, r) -> {
                for (int k = 0; k < 7; k++) {
                    int px = x + r.nextInt(6) - 3, pz = z + r.nextInt(6) - 3, n = 2 + r.nextInt(Math.max(1, Math.min(r.nextInt(3) == 0 ? 17 : 8, t - s - 5)));
                    l.caja(px, s - 2, pz, px, s + n, pz, k % 3 == 0 ? Blocks.POLISHED_BASALT : Blocks.BASALT);
                }
            });
            case CARMESI, DISTORSION -> {
                boolean azul = c.tipo() == Gruta.DISTORSION;
                repartir(l, c, claro, 19, 0.75, 0.78, 1, (x, s, z, t, r) -> {
                    double a = r.nextDouble() * Math.PI, ax = Math.cos(a) * 9, az = Math.sin(a) * 9;
                    l.linea(x - ax, s - 1, z - az, x, s + 8, z, 1.4, 1, azul ? Blocks.WARPED_HYPHAE : Blocks.CRIMSON_HYPHAE);
                    l.linea(x, s + 8, z, x + ax, s - 1, z + az, 1, 1.4, azul ? Blocks.WARPED_HYPHAE : Blocks.CRIMSON_HYPHAE);
                });
                repartir(l, c, claro, 14, 0.6, 0.8, 2, (x, s, z, t, r) -> {
                    int alto = Math.max(4, Math.min(t - s - 4, 6 + r.nextInt(r.nextInt(3) == 0 ? 22 : 9)));
                    Flora.hongo(l, x, s, z, alto, Math.min(7, 1.8 + alto * 0.18 + r.nextDouble()), r, azul);
                });
            }
            case MAR -> {
                // Columnas de un puerto hundido y su muelle a medio caer.
                int n = (int) (c.radio() * 1.2 / 13);
                for (int i = -n; i <= n; i++) for (int j = -n; j <= n; j++) {
                    int x = c.x() + i * 13 + (int) (Mapa.azar(i, 51, j) * 7), z = c.z() + j * 13 + (int) (Mapa.azar(i, 52, j) * 7);
                    if (!l.toca(x, z, 5) || Mapa.azar(j, 53, i) < 0.45) continue;
                    double d = c.d(x, z);
                    if (d > 0.62 || Math.hypot(x - claro.getX(), z - claro.getZ()) < 8) continue;
                    int s = c.suelo(x, z, d), alto = c.y() - s + (int) (Mapa.azar(i, 54, j) * 16) - 3;
                    for (int k = 0; k <= alto; k++) l.disco(x, s + k, z, k < 2 ? 1.5 : 1, Blocks.PRISMARINE_BRICKS, Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE);
                    if (alto > c.y() - s) l.pon(x, s + alto + 1, z, Blocks.SEA_LANTERN);
                }
                for (int x = Math.max(l.x0, c.x() - c.radio()); x <= Math.min(l.x0 + 15, c.x() + c.radio()); x++) for (int z = l.z0; z < l.z0 + 16; z++) {
                    double d = c.d(x, z), a = Mapa.azar(x, 55, z);
                    if (a > 0.015 || d > 0.8 || c.suelo(x, z, d) > c.y() - 3) continue;
                    l.pon(x, c.suelo(x, z, d) + 1, z, Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 1 + (int) (a * 200)).setValue(SeaPickleBlock.WATERLOGGED, true));
                }
            }
            case LUCIERNAGAS -> repartir(l, c, claro, 15, 0.7, 0.82, 1, (x, s, z, t, r) -> {
                if (r.nextInt(3) == 0) Flora.columna(l, x, s, z, t, 1.7 + r.nextDouble() * 1.2, Blocks.MOSSY_COBBLESTONE, Blocks.MOSS_BLOCK, Blocks.MOSSY_COBBLESTONE);
                else {
                    Flora.roca(l, x, s, z, 2 + r.nextDouble() * 1.2, Blocks.MOSSY_COBBLESTONE, Blocks.MOSS_BLOCK);
                    l.pon(x, s + 3, z, Blocks.MOSS_BLOCK);
                    Flora.copa(l, x, s + 4, z, 1.8, HOJA);
                }
            });
            case ARRECIFE -> repartir(l, c, claro, 13, 0.75, 0.84, 1, (x, s, z, t, r) -> {
                Block[] m = switch (r.nextInt(4)) {
                    case 0 -> new Block[]{Blocks.DEAD_TUBE_CORAL_BLOCK, Blocks.DEAD_BUBBLE_CORAL_BLOCK};
                    case 1 -> new Block[]{Blocks.PINK_TERRACOTTA, Blocks.MAGENTA_TERRACOTTA};
                    case 2 -> new Block[]{Blocks.DEAD_HORN_CORAL_BLOCK, Blocks.YELLOW_TERRACOTTA};
                    default -> new Block[]{Blocks.DEAD_FIRE_CORAL_BLOCK, Blocks.RED_TERRACOTTA};
                };
                // Coral ramificado, coral redondo o abanico.
                int que = r.nextInt(3);
                if (que == 0) for (int k = 0; k < 5; k++) {
                    double a = k * 1.257 + r.nextDouble(), n = 2 + r.nextDouble() * 5;
                    l.linea(x, s, z, x + Math.cos(a) * n, s + 4 + r.nextInt(10), z + Math.sin(a) * n, 1, 0, m[k & 1]);
                }
                else if (que == 1) Flora.roca(l, x, s + 1, z, 2.6 + r.nextDouble() * 1.3, m);
                else for (int w = -4; w <= 4; w++) l.caja(x + w, s - 1, z + (w & 1), x + w, s + (int) Math.round(Math.sqrt(17 - w * w) * 1.1), z + (w & 1), m[(w & 3) == 0 ? 1 : 0]);
            });
            case PANAL -> panal(l, c, claro);
            case COBRE -> {
                // Calderas y tuberías: por las bajas se cubre uno, por debajo de las altas se pasa.
                repartir(l, c, claro, 21, 0.7, 0.76, 1, (x, s, z, t, r) -> {
                    int alto = Math.min(t - s - 3, 4 + r.nextInt(11));
                    double n = 2.2 + r.nextDouble() * 2.2;
                    for (int k = -1; k <= alto; k++) l.disco(x, s + k, z, k == alto ? n - 1 : n, k % 3 == 0 ? new Block[]{Blocks.WEATHERED_COPPER} : TUBO);
                    l.pon(x, s + alto + 1, z, LAMPARA);
                });
                repartir(l, c, claro, 16, 0.75, 0.84, 2, (x, s, z, t, r) -> {
                    boolean ejeX = r.nextBoolean(), alta = r.nextInt(3) == 0;
                    int n = 4 + r.nextInt(5), h = s + (alta ? 8 : 1);
                    l.linea(x - (ejeX ? n : 0), h, z - (ejeX ? 0 : n), x + (ejeX ? n : 0), h, z + (ejeX ? 0 : n), 1, 1, r.nextBoolean() ? Blocks.OXIDIZED_COPPER : Blocks.WEATHERED_COPPER);
                    if (alta) for (int k = -1; k <= 1; k += 2) l.linea(x + (ejeX ? k * n : 0), t + 1, z + (ejeX ? 0 : k * n), x + (ejeX ? k * n : 0), h, z + (ejeX ? 0 : k * n), 1, 1, Blocks.OXIDIZED_COPPER);
                });
            }
            case RUEDO -> {
                for (int k = 0; k < 16; k++) {
                    double a = (k + 0.5) * Math.PI / 8, n = c.radio() * 0.36;
                    en(l, c, claro, (int) (c.x() + Math.cos(a) * n), (int) (c.z() + Math.sin(a) * n), 0.85, (x, s, z, t, r) -> l.caja(x - 1, s, z - 1, x + 1, s + 3 + (x & 1), z + 1, Blocks.POLISHED_BLACKSTONE_BRICKS));
                }
            }
        }
        fuegos(l, c, claro);
    }

    /** Celdas de panal: tabiques en hexágono, de media altura y con la mitad abiertos. */
    private static void panal(Lienzo l, Caverna c, BlockPos claro) {
        double lado = 14;
        for (int x = Math.max(l.x0, c.x() - c.radio() * 3 / 2); x <= Math.min(l.x0 + 15, c.x() + c.radio() * 3 / 2); x++) for (int z = Math.max(l.z0, c.z() - c.radio() * 3 / 2); z <= Math.min(l.z0 + 15, c.z() + c.radio() * 3 / 2); z++) {
            double d = c.d(x, z);
            if (d > 0.93 || Math.hypot(x - claro.getX(), z - claro.getZ()) < 6 || Cuevas.cercaDePozo(x, z, 8)) continue;
            // Los dos centros de celda más cercanos: el tabique va a medio camino.
            double m1 = 1e9, m2 = 1e9;
            int c1 = 0, c2 = 0, fila = (int) Math.floor((z - c.z()) / (lado * 0.866)), col = (int) Math.floor((x - c.x()) / lado);
            for (int j = fila - 1; j <= fila + 2; j++) for (int i = col - 1; i <= col + 2; i++) {
                double q = Math.hypot(x - c.x() - (i + (j & 1) * 0.5) * lado, z - c.z() - j * lado * 0.866);
                int id = i * 71 + j * 1009;
                if (q < m1) {
                    m2 = m1;
                    c2 = c1;
                    m1 = q;
                    c1 = id;
                } else if (q < m2) {
                    m2 = q;
                    c2 = id;
                }
            }
            double a = Mapa.azar(Math.min(c1, c2), 81, Math.max(c1, c2));
            if (m2 - m1 > 1.5 || a < 0.5) continue;
            int s = c.suelo(x, z, d), t = c.techo(x, z, d), alto = a > 0.92 ? t - s : a > 0.72 ? 4 : 2;
            l.caja(x, s, z, x, s + Math.min(alto, t - s), z, Mapa.azar(x, s, z) < 0.05 ? Blocks.OCHRE_FROGLIGHT : Mapa.elige(x, s, z, Blocks.HONEYCOMB_BLOCK, Blocks.HONEYCOMB_BLOCK, Blocks.SMOOTH_SANDSTONE));
        }
    }

    /** Peldaños alrededor del pie de una seta. */
    private static void espiral(Lienzo l, int x, int z, int abajo, int y, double giro) {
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
    private static void mina(Lienzo l, Caverna c, BlockPos claro) {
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
        repartir(l, c, claro, 17, 0.6, 0.82, 1, (x, s, z, t, r) -> {
            if (r.nextInt(2) == 0) {
                // Apeos de mina.
                for (int k = -2; k <= 2; k += 4) l.caja(x + k, s - 1, z, x + k, s + 5, z, Blocks.DARK_OAK_LOG);
                l.caja(x - 3, s + 6, z, x + 3, s + 6, z, Blocks.DARK_OAK_PLANKS);
                l.pon(x, s + 5, z, FAROL_SALIDA);
            } else {
                // Montón de mineral con cajas al lado.
                Flora.roca(l, x, s, z, 2 + r.nextDouble(), Blocks.COBBLED_DEEPSLATE, Blocks.RAW_IRON_BLOCK, Blocks.COBBLED_DEEPSLATE, Blocks.DEEPSLATE_COAL_ORE);
                l.caja(x + 3, s + 1, z, x + 4, s + 1 + r.nextInt(2), z, Blocks.BARREL);
            }
        });
    }

    /** Focos de luz de cada bioma, sueltos y sin cuadrícula. */
    private static void fuegos(Lienzo l, Caverna c, BlockPos claro) {
        repartir(l, c, claro, switch (c.tipo()) {
            case PROFUNDA, CARMESI, COBRE, MINA, OSARIO, GOTERAS -> 14;
            default -> 18;
        }, 0.8, 0.86, 9, (x, s, z, t, r) -> {
            switch (c.tipo()) {
                case JARDIN, RAICES -> {
                    Flora.roca(l, x, s, z, 1.7, Blocks.MOSS_BLOCK);
                    l.pon(x, s + 1, z, Blocks.VERDANT_FROGLIGHT);
                    l.pon(x + 1, s + 2, z, Blocks.AZALEA);
                }
                case OSARIO, RUEDO -> {
                    l.caja(x, s + 1, z, x, s + 1 + r.nextInt(2), z, Blocks.BONE_BLOCK);
                    l.pon(x, s + 3, z, Lienzo.AIRE);
                    l.pon(x + 1, s, z, Blocks.SOUL_SOIL);
                    l.pon(x + 1, s + 1, z, Blocks.SOUL_LANTERN);
                    l.pon(x - 1, s + 1, z, Blocks.SKELETON_SKULL);
                }
                case MINA, GOTERAS -> {
                    // Campamento abandonado con la hoguera encendida entre piedras.
                    l.pon(x, s + 1, z, Blocks.CAMPFIRE);
                    for (int k = 0; k < 4; k++) l.pon(x + (k == 0 ? 1 : k == 1 ? -1 : 0), s + 1, z + (k == 2 ? 1 : k == 3 ? -1 : 0), Blocks.COBBLED_DEEPSLATE_SLAB);
                    l.caja(x + 3, s + 1, z - 1, x + 3, s + 1, z + 1, Blocks.SPRUCE_LOG);
                    l.pon(x - 3, s + 1, z, Blocks.BARREL);
                }
                case SETAS -> {
                    Flora.seta(l, x, s, z, 2, 2, r.nextBoolean());
                    l.pon(x + 1, s + 1, z, Blocks.SHROOMLIGHT);
                }
                case PROFUNDA, MAR, ARRECIFE -> {
                    l.caja(x, s + 1, z, x, s + 1 + r.nextInt(2), z, c.tipo() == Gruta.PROFUNDA ? Blocks.POLISHED_DEEPSLATE : Blocks.PRISMARINE_BRICKS);
                    l.pon(x, s + 3, z, Blocks.AIR);
                    l.pon(x + 1, s + 1, z, Blocks.SEA_LANTERN);
                }
                case GLACIAR -> {
                    Flora.aguja(l, x, s, z, 4, 1.6, 0.1, r, Blocks.PACKED_ICE);
                    l.pon(x + 1, s + 1, z, Blocks.SEA_LANTERN);
                    l.pon(x - 1, s + 2, z, Blocks.SEA_LANTERN);
                }
                case GEODA -> {
                    l.disco(x, s, z, 1.5, Blocks.PEARLESCENT_FROGLIGHT, Blocks.AMETHYST_BLOCK);
                    for (int k = -1; k <= 1; k++) l.pon(x + k, s + 1, z + k, brote(0.01, Direction.UP));
                }
                case TEMPLO -> {
                    l.caja(x, s, z, x, s + 1, z, Blocks.CHISELED_RED_SANDSTONE);
                    l.pon(x, s + 2, z, Blocks.CAMPFIRE);
                }
                case MAGMA -> {
                    l.disco(x, s, z, 2.4, Blocks.MAGMA_BLOCK, Blocks.BLACKSTONE);
                    l.pon(x, s, z, Blocks.SHROOMLIGHT);
                }
                case CARMESI, DISTORSION -> {
                    Flora.roca(l, x, s, z, 1.6, c.tipo() == Gruta.CARMESI ? Blocks.NETHER_WART_BLOCK : Blocks.WARPED_WART_BLOCK);
                    l.pon(x, s + 2, z, Blocks.SHROOMLIGHT);
                }
                case LUCIERNAGAS -> {
                    l.pon(x, s, z, Blocks.VERDANT_FROGLIGHT);
                    l.pon(x + 1, s, z + 1, Blocks.VERDANT_FROGLIGHT);
                }
                case PANAL -> {
                    l.pon(x, s + 1, z, Blocks.OCHRE_FROGLIGHT);
                    l.pon(x + 1, s + 1, z, Blocks.HONEYCOMB_BLOCK);
                }
                case COBRE -> {
                    l.pon(x, s + 1, z, Blocks.WEATHERED_CUT_COPPER);
                    l.pon(x, s + 2, z, LAMPARA);
                }
            }
        });
    }
}
