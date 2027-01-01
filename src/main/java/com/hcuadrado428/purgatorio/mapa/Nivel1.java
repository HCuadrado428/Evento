package com.hcuadrado428.purgatorio.mapa;

import com.hcuadrado428.purgatorio.Bloques;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.core.Direction;

import java.util.BitSet;
import java.util.Random;

/** El piso de abajo de las backrooms: un almacén casi a oscuras, con columnas y cajas amontonadas. Se baja y se sube por las {@link Escalera}. */
final class Nivel1 {
    static final int PIE = -109, SUELO = PIE - 1, TECHO = PIE + 6;
    private static final int RADIO = Nivel0.RADIO, LADO = Nivel0.LADO;

    static final class Plano {
        /** Paredes y columnas, y aparte lo que hay por medio: filas y montones de cajas. */
        static final BitSet MURO = new BitSet(LADO * LADO), TRASTO = new BitSet(LADO * LADO);

        static {
            trazar(new Random(1991));
        }
    }

    private Nivel1() {}

    static boolean libre(int x, int z) {
        int i = Nivel0.i(x, z);
        return !Plano.MURO.get(i) && !Plano.TRASTO.get(i);
    }

    private static void trazar(Random r) {
        BitSet muro = Plano.MURO, trasto = Plano.TRASTO;
        int[] xs = Nivel0.lineas(r, 13, 9), zs = Nivel0.lineas(r, 13, 9);
        for (int a = 1; a < xs.length - 1; a++) for (int b = 0; b < zs.length - 1; b++) tabique(muro, r, xs[a], zs[b], zs[b + 1], true);
        for (int b = 1; b < zs.length - 1; b++) for (int a = 0; a < xs.length - 1; a++) tabique(muro, r, zs[b], xs[a], xs[a + 1], false);
        for (int a = 0; a < xs.length - 1; a++) for (int b = 0; b < zs.length - 1; b++) nave(muro, trasto, r, xs[a], zs[b], xs[a + 1], zs[b + 1]);
        Nivel0.cercar(muro);
        for (int x = -RADIO + 1; x < RADIO; x++) for (int z = -RADIO + 1; z < RADIO; z++) for (Escalera e : Nivel0.escaleras()) if (e.sala(true, x, z)) {
            muro.clear(Nivel0.i(x, z));
            trasto.clear(Nivel0.i(x, z));
        }
        BitSet todo = (BitSet) muro.clone();
        todo.or(trasto);
        Nivel0.abrir(todo, r, true);
        muro.and(todo);
        trasto.and(todo);
    }

    /** Menos paredes que arriba, y con pasos anchos. */
    private static void tabique(BitSet m, Random r, int fijo, int desde, int hasta, boolean enX) {
        if (r.nextInt(100) >= 42) return;
        int ha = desde + 2 + r.nextInt(Math.max(1, hasta - desde - 6)), hb = r.nextInt(4) == 0 ? ha - 1 : ha + 3;
        for (int k = desde; k <= hasta; k++) if (k < ha || k > hb) m.set(enX ? Nivel0.i(fijo, k) : Nivel0.i(k, fijo));
    }

    /** Lo que hay en cada recinto: filas de cajas, columnas o montones sueltos. */
    private static void nave(BitSet muro, BitSet trasto, Random r, int ax, int az, int bx, int bz) {
        int tipo = r.nextInt(5);
        if (tipo <= 1) {
            boolean enX = r.nextBoolean();
            int a0 = enX ? az : ax, a1 = enX ? bz : bx, b0 = enX ? ax : az, b1 = enX ? bx : bz;
            for (int a = a0 + 4; a <= a1 - 3; a += 4) {
                int corte = b0 + 4 + r.nextInt(Math.max(1, b1 - b0 - 8));
                for (int b = b0 + 3; b <= b1 - 3; b++) if (b != corte && b != corte + 1) trasto.set(enX ? Nivel0.i(b, a) : Nivel0.i(a, b));
            }
        } else if (tipo <= 3) {
            for (int x = ax + 5; x <= bx - 5; x += 7) for (int z = az + 5; z <= bz - 5; z += 7) for (int i = 0; i < 4; i++) muro.set(Nivel0.i(x + i % 2, z + i / 2));
        }
        for (int k = r.nextInt(3); k > 0; k--) {
            int x = ax + 2 + r.nextInt(Math.max(1, bx - ax - 5)), z = az + 2 + r.nextInt(Math.max(1, bz - az - 5)), n = 1 + r.nextInt(2), m = 1 + r.nextInt(2);
            for (int i = 0; i <= n; i++) for (int j = 0; j <= m; j++) trasto.set(Nivel0.i(x + i, z + j));
        }
    }

    /** Una columna, entre el suelo y el techo del piso. */
    static void columna(Lienzo l, int x, int z) {
        boolean muro = Plano.MURO.get(Nivel0.i(x, z)), trasto = !muro && Plano.TRASTO.get(Nivel0.i(x, z));
        double mancha = Mapa.ruido(x + 300, z - 700, 11);
        l.pon(x, SUELO, z, Math.floorMod(x, 48) == 7 || Math.floorMod(z, 48) == 7 ? Mapa.azar(x, 3, z) < 0.8 ? Blocks.YELLOW_TERRACOTTA : Blocks.GRAY_CONCRETE
                : mancha > 0.45 ? Blocks.CYAN_TERRACOTTA : mancha < -0.4 ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.GRAY_CONCRETE);
        for (int y = PIE; y < TECHO; y++) l.pon(x, y, z, muro ? y == PIE ? Blocks.GRAY_CONCRETE : y == PIE + 1 ? Blocks.YELLOW_TERRACOTTA : Blocks.LIGHT_GRAY_CONCRETE : trasto ? trasto(x, y - PIE, z) : Blocks.AIR);
        // Fluorescentes de dos en dos. De cada diez, tres van; el resto, a oscuras.
        boolean tubo = !muro && Math.floorMod(x, 11) < 2 && Math.floorMod(z, 11) == 5, va = Mapa.azar(Math.floorDiv(x, 11), 29, Math.floorDiv(z, 11)) < 0.3;
        l.pon(x, TECHO, z, tubo ? va ? Blocks.PEARLESCENT_FROGLIGHT : Bloques.FUNDIDA_BLANCA.get() : Blocks.SMOOTH_STONE);
        // Tuberías por el techo.
        if (!muro && !trasto && !tubo && Math.floorMod(x, 17) == 4) l.pon(x, TECHO - 1, z, Blocks.LIGHTNING_ROD.defaultBlockState().setValue(LightningRodBlock.FACING, Direction.SOUTH));
    }

    /** Cajas apiladas, de una a cuatro. */
    private static Block trasto(int x, int alto, int z) {
        int gx = Math.floorDiv(x, 2), gz = Math.floorDiv(z, 2);
        if (alto >= 1 + (int) (Mapa.azar(gx, 40, gz) * 4)) return Blocks.AIR;
        double q = Mapa.azar(gx, alto + 41, gz);
        return q < 0.55 ? Blocks.SPRUCE_PLANKS : q < 0.75 ? Blocks.STRIPPED_SPRUCE_LOG : q < 0.9 ? Blocks.BROWN_WOOL : Blocks.OAK_PLANKS;
    }
}
