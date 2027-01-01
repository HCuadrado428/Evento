package com.hcuadrado428.purgatorio.monstruos;

import com.hcuadrado428.purgatorio.mapa.Nivel0;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.PriorityQueue;

/** Por dónde ir en el almacén, sobre el plano: por el techo solo estorban las paredes; por el suelo, también las cajas. */
final class Rastreo {
    private static final int RADIO = 52, LADO = 2 * RADIO + 1;

    private Rastreo() {}

    static boolean libre(boolean techo, int x, int z) {
        return techo ? Nivel0.techoLibre(x, z) : Nivel0.libre(true, x, z);
    }

    /** Si cabe ahí el cuerpo, que es algo más ancho que un bloque. */
    static boolean cabe(boolean techo, double x, double z) {
        for (int i = -1; i <= 1; i += 2) for (int j = -1; j <= 1; j += 2) if (!libre(techo, Mth.floor(x + 0.42 * i), Mth.floor(z + 0.42 * j))) return false;
        return true;
    }

    static boolean recto(boolean techo, double ax, double az, double bx, double bz) {
        double d = Math.hypot(bx - ax, bz - az);
        for (double k = 0.25; k < d; k += 0.25) if (!cabe(techo, ax + (bx - ax) * k / d, az + (bz - az) * k / d)) return false;
        return cabe(techo, bx, bz);
    }

    /** Las casillas por las que pasar, la primera delante. Vacío si no se puede llegar. */
    static Vec3[] camino(boolean techo, double x, double z, double hx, double hz) {
        int ox = Mth.floor(x) - RADIO, oz = Mth.floor(z) - RADIO, ini = RADIO * LADO + RADIO, fx = Mth.floor(hx) - ox, fz = Mth.floor(hz) - oz;
        if (fx < 0 || fz < 0 || fx >= LADO || fz >= LADO) return new Vec3[0];
        int fin = fx * LADO + fz;
        float[] coste = new float[LADO * LADO];
        int[] de = new int[LADO * LADO];
        Arrays.fill(coste, Float.MAX_VALUE);
        PriorityQueue<long[]> cola = new PriorityQueue<>((a, b) -> Long.compare(a[0], b[0]));
        coste[ini] = 0;
        de[ini] = -1;
        cola.add(new long[]{0, ini});
        while (!cola.isEmpty()) {
            long[] q = cola.poll();
            int i = (int) q[1], a = i / LADO, b = i % LADO;
            if (i == fin) break;
            if (q[0] > (long) ((coste[i] + Math.hypot(a - fx, b - fz)) * 1000) + 1) continue;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                int c = a + dx, d = b + dz, j = c * LADO + d;
                if (dx == 0 && dz == 0 || c < 0 || d < 0 || c >= LADO || d >= LADO || !libre(techo, ox + c, oz + d)) continue;
                if (dx != 0 && dz != 0 && (!libre(techo, ox + a, oz + d) || !libre(techo, ox + c, oz + b))) continue;
                // Mejor sin rozar las esquinas.
                float n = coste[i] + (dx != 0 && dz != 0 ? 1.414F : 1) + (cabe(techo, ox + c, oz + d) && cabe(techo, ox + c + 1, oz + d + 1) ? 0 : 1.5F);
                if (n >= coste[j]) continue;
                coste[j] = n;
                de[j] = i;
                cola.add(new long[]{(long) ((n + Math.hypot(c - fx, d - fz)) * 1000), j});
            }
        }
        if (coste[fin] == Float.MAX_VALUE) return new Vec3[0];
        int n = 0;
        for (int i = fin; i != ini; i = de[i]) n++;
        Vec3[] r = new Vec3[n];
        for (int i = fin; i != ini; i = de[i]) r[--n] = new Vec3(ox + i / LADO + 0.5, 0, oz + i % LADO + 0.5);
        return r;
    }
}
