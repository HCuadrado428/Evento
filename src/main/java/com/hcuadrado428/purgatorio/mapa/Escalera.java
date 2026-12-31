package com.hcuadrado428.purgatorio.mapa;

import com.hcuadrado428.purgatorio.Bloques;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Random;

/**
 * Un par de escaleras mecánicas entre los dos pisos de las backrooms. Empieza arriba en ese punto y baja hacia {@code baja}:
 * un peldaño por bloque, con un carril que sube y otro que baja.
 */
record Escalera(int x, int z, Direction baja) {
    /** Peldaños, y medio ancho contando las barandillas. */
    static final int LARGO = Nivel0.PIE - Nivel1.PIE, ANCHO = 3;
    /** Hasta dónde está abierto el suelo de arriba. */
    private static final int HUECO = 8;

    /** Una en cada cuarto del laberinto y otra por el centro. */
    static List<Escalera> repartir(Random r) {
        int n = Nivel0.RADIO / 2;
        return java.util.stream.IntStream.range(0, 5).mapToObj(i -> new Escalera(
                (i == 4 ? 0 : i % 2 == 0 ? -n : n) + r.nextInt(61) - 30, (i == 4 ? 0 : i / 2 == 0 ? -n : n) + r.nextInt(61) - 30,
                Direction.Plane.HORIZONTAL.getRandomDirection(net.minecraft.util.RandomSource.create(r.nextLong())))).toList();
    }

    /** Lo que se ha avanzado bajando en ese punto. */
    int s(int px, int pz) {
        return (px - x) * baja.getStepX() + (pz - z) * baja.getStepZ();
    }

    /** Lo que ese punto se aparta del centro, positivo hacia el lado que sube. */
    int t(int px, int pz) {
        Direction l = baja.getClockWise();
        return (px - x) * l.getStepX() + (pz - z) * l.getStepZ();
    }

    /** El descansillo, sin paredes, en cada piso. */
    boolean sala(boolean abajo, int px, int pz) {
        int s = s(px, pz), t = Math.abs(t(px, pz));
        return abajo ? s >= -2 && s <= LARGO + 9 && t <= ANCHO + 5 : s >= -7 && s <= HUECO + 6 && t <= ANCHO + 4;
    }

    /** Donde no se puede estar de pie porque está la escalera o su hueco. */
    boolean ocupa(boolean abajo, int px, int pz) {
        int s = s(px, pz), t = Math.abs(t(px, pz));
        return abajo ? s >= -1 && s <= LARGO && t <= ANCHO : s >= 0 && s <= HUECO + 1 && t <= ANCHO + 1;
    }

    void construir(Lienzo l) {
        if (!l.toca(x, z, LARGO + 12)) return;
        for (int px = l.x0; px < l.x0 + 16; px++) for (int pz = l.z0; pz < l.z0 + 16; pz++) {
            int s = s(px, pz), t = t(px, pz), a = Math.abs(t);
            if (s < -1 || s > LARGO + 1 || a > ANCHO + 1) continue;
            hueco(l, px, pz, s, a);
            if (a <= ANCHO && s >= 0 && s < LARGO) peldano(l, px, pz, s, t);
        }
    }

    /** El agujero en el suelo de arriba, con sus paredes, y la barandilla que lo rodea. */
    private void hueco(Lienzo l, int px, int pz, int s, int a) {
        boolean dentro = s >= 1 && s <= HUECO && a <= ANCHO, borde = !dentro && s >= 0 && s <= HUECO + 1;
        for (int y = Nivel1.TECHO; y < Nivel0.PIE; y++) {
            if (dentro) l.pon(px, y, pz, Blocks.AIR);
            else if (borde && y < Nivel0.SUELO) l.pon(px, y, pz, Blocks.LIGHT_GRAY_CONCRETE);
        }
        if (borde && s > 0 && (a == ANCHO + 1 || s == HUECO + 1)) l.pon(px, Nivel0.PIE, pz, cristal(s == HUECO + 1, a == ANCHO + 1));
        // Que se vea desde lejos dónde está.
        if (a <= 1 && s >= 2 && s <= 5) l.pon(px, Nivel0.TECHO, pz, Blocks.PEARLESCENT_FROGLIGHT);
    }

    private void peldano(Lienzo l, int px, int pz, int s, int t) {
        int y = Nivel0.SUELO - s;
        for (int k = Nivel1.PIE; k < y; k++) l.pon(px, k, pz, Blocks.GRAY_CONCRETE);
        if (t == 0 || Math.abs(t) == ANCHO) {
            l.pon(px, y, pz, Blocks.GRAY_CONCRETE);
            for (int k = 1; k <= 2; k++) l.pon(px, y + k, pz, cristal(false, true));
            return;
        }
        l.pon(px, y, pz, Bloques.ESCALERA.get().defaultBlockState().setValue(StairBlock.FACING, baja.getOpposite()).setValue(Bloques.EscaleraMecanica.SUBE, t > 0));
    }

    /** El generador no une los cristales entre sí: hay que decirle hacia dónde siguen. */
    private BlockState cristal(boolean aLoAncho, boolean aLoLargo) {
        BlockState s = Blocks.GRAY_STAINED_GLASS_PANE.defaultBlockState();
        boolean enX = baja.getAxis() == Direction.Axis.X;
        boolean ew = enX ? aLoLargo : aLoAncho, ns = enX ? aLoAncho : aLoLargo;
        return s.setValue(CrossCollisionBlock.EAST, ew).setValue(CrossCollisionBlock.WEST, ew).setValue(CrossCollisionBlock.NORTH, ns).setValue(CrossCollisionBlock.SOUTH, ns);
    }
}
