package com.hcuadrado428.purgatorio.mapa;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.Random;

/**
 * Pinta sobre un solo chunk y descarta lo que cae fuera. Cada construcción se dibuja entera en todos
 * los chunks que toca, siempre con la misma semilla, y así encaja sin tener que cargar los vecinos.
 */
final class Lienzo {
    static final BlockState AIRE = Blocks.AIR.defaultBlockState();
    final ChunkAccess chunk;
    final int x0, z0;
    private final LevelChunkSection[] trozos;
    private final int abajo;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

    Lienzo(ChunkAccess chunk) {
        this.chunk = chunk;
        trozos = chunk.getSections();
        abajo = chunk.getMinBuildHeight();
        ChunkPos c = chunk.getPos();
        x0 = c.getMinBlockX();
        z0 = c.getMinBlockZ();
    }

    boolean dentro(int x, int z) {
        return x >= x0 && x < x0 + 16 && z >= z0 && z < z0 + 16;
    }

    boolean toca(int x, int z, int radio) {
        return x + radio >= x0 && x - radio < x0 + 16 && z + radio >= z0 && z - radio < z0 + 16;
    }

    void pon(int x, int y, int z, BlockState s) {
        if (!dentro(x, z)) return;
        int i = y - abajo >> 4;
        if (i < 0 || i >= trozos.length) return;
        // Directo a su sitio, como hace el propio juego al generar: pasando por el chunk recalcula las alturas con cada bloque.
        if (!s.isAir() || !trozos[i].hasOnlyAir()) trozos[i].setBlockState(x & 15, y & 15, z & 15, s, false);
        // Vallas, muros, rejas y escaleras se unen a sus vecinos cuando el chunk termina de cargarse.
        if (!s.isAir() && !s.isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) chunk.markPosForPostprocessing(pos.set(x, y, z));
    }

    /** Solo si no hay nada: para hojas y copas que no deben comerse el tronco ni el terreno. */
    void siAire(int x, int y, int z, BlockState s) {
        if (dentro(x, z) && chunk.getBlockState(pos.set(x, y, z)).isAir()) pon(x, y, z, s);
    }

    void pon(int x, int y, int z, Block b) {
        pon(x, y, z, b.defaultBlockState());
    }

    void caja(int ax, int ay, int az, int bx, int by, int bz, Block b) {
        for (int x = Math.max(ax, x0); x <= Math.min(bx, x0 + 15); x++)
            for (int z = Math.max(az, z0); z <= Math.min(bz, z0 + 15); z++)
                for (int y = ay; y <= by; y++) pon(x, y, z, b);
    }

    /** Disco horizontal macizo. */
    void disco(int cx, int y, int cz, double r, Block... mezcla) {
        int n = (int) Math.ceil(r);
        for (int x = Math.max(cx - n, x0); x <= Math.min(cx + n, x0 + 15); x++)
            for (int z = Math.max(cz - n, z0); z <= Math.min(cz + n, z0 + 15); z++)
                if ((x - cx) * (x - cx) + (z - cz) * (z - cz) <= r * r) pon(x, y, z, Mapa.elige(x, y, z, mezcla));
    }

    /** Línea gruesa entre dos puntos, para ramas, costillas y raíces. */
    void linea(double ax, double ay, double az, double bx, double by, double bz, double ra, double rb, Block tronco) {
        double largo = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
        double hx = Math.abs(bx - ax), hy = Math.abs(by - ay), hz = Math.abs(bz - az);
        Direction.Axis eje = hy >= hx && hy >= hz ? Direction.Axis.Y : hx >= hz ? Direction.Axis.X : Direction.Axis.Z;
        BlockState s = tronco.defaultBlockState();
        if (s.hasProperty(RotatedPillarBlock.AXIS)) s = s.setValue(RotatedPillarBlock.AXIS, eje);
        int pasos = Math.max(1, (int) (largo * 2));
        for (int i = 0; i <= pasos; i++) {
            double t = (double) i / pasos, r = ra + (rb - ra) * t;
            double x = ax + (bx - ax) * t, y = ay + (by - ay) * t, z = az + (bz - az) * t;
            int n = (int) Math.ceil(r);
            for (int dx = -n; dx <= n; dx++) for (int dy = -n; dy <= n; dy++) for (int dz = -n; dz <= n; dz++)
                if (dx * dx + dy * dy + dz * dz <= r * r) pon((int) Math.floor(x) + dx, (int) Math.floor(y) + dy, (int) Math.floor(z) + dz, s);
        }
    }

    /** Escalera de mano apoyada en el bloque contrario a {@code mira}. */
    void escala(int x, int y0, int y1, int z, Direction mira) {
        for (int y = y0; y <= y1; y++) pon(x, y, z, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, mira));
    }

    /** Suelo nivelado: cimiento hasta el terreno y aire por encima. */
    void solar(int ax, int az, int bx, int bz, int y, int alto, Block... mezcla) {
        for (int x = Math.max(ax, x0); x <= Math.min(bx, x0 + 15); x++)
            for (int z = Math.max(az, z0); z <= Math.min(bz, z0 + 15); z++) {
                for (int k = Math.min(y, Mapa.altura(x, z)); k <= y; k++) pon(x, k, z, Mapa.elige(x, k, z, mezcla));
                for (int k = y + 1; k <= y + alto; k++) pon(x, k, z, AIRE);
            }
    }

    static Random azar(int x, int z, int sal) {
        return new Random(x * 341873128712L ^ z * 132897987541L ^ sal * 7919L);
    }
}
