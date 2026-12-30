package com.hcuadrado428.purgatorio.mapa;

import com.hcuadrado428.purgatorio.mapa.Grutas.Gruta;
import com.hcuadrado428.purgatorio.mapa.Mapa.Zona;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Cuevas de la arena, en dos pisos: cavernas grandes con biomas propios (ver {@link Grutas}), galerías anchas
 * que las unen, salas y grietas entre medias, pozos con agua al fondo para bajar de golpe y bocas a la calle.
 * Las pendientes se pueden subir andando.
 */
final class Cuevas {
    /** Por encima de esta altura no se excava nada. */
    static final int TECHO = 128;
    private static final int ALTO = TECHO - Mapa.FONDO;

    /** Trozo de túnel o sala. Si es boca, puede romper la superficie. */
    private record Bola(float x, float y, float z, float r, float ry, boolean boca) {}

    /** Suelo y techo se calculan por columna, y así caben dentro lagos, setas o cristales grandes. Los lóbulos dan la forma. */
    record Caverna(Gruta tipo, int x, int z, int y, int radio, int alto, double[][] lobulos) {
        double d(double px, double pz) {
            double mejor = 9;
            for (double[] q : lobulos) mejor = Math.min(mejor, Math.hypot(px - x - q[0], pz - z - q[1]) / q[2]);
            return mejor * (1 + Mapa.ruido(px + x, pz + z, 62) * 0.3) + Mapa.ruido(px + x, pz + z, 24) * 0.11;
        }

        int suelo(double px, double pz, double d) {
            return (int) Math.round(y + 9 * Math.pow(d, 6) + Mapa.ruido(px + 700, pz, 24) * 0.9 + Grutas.relieve(tipo, px - x, pz - z, d, radio));
        }

        int techo(double px, double pz, double d) {
            return (int) Math.round(y + 1 + alto * Math.pow(Math.max(0, 1 - d * d), 0.6) + Mapa.ruido(px, pz + 700, 13) * 3.5);
        }

        boolean honda() {
            return y < -40;
        }

        Block liquido() {
            return switch (tipo) {
                case JARDIN, MAR, RAICES -> Blocks.WATER;
                case MAGMA -> Blocks.LAVA;
                default -> null;
            };
        }
    }

    private record Nodo(double x, double y, double z, Caverna caverna) {}

    /** Pozo de un piso a otro que cae siempre en agua. */
    record Pozo(int x, int z, int arriba, int abajo) {}

    /** Entrada desde la superficie y hacia dónde baja. */
    record Boca(Zona zona, int x, int z, double dx, double dz) {}

    private static final class Red {
        final List<Caverna> cavernas = new ArrayList<>();
        final List<Nodo> salas = new ArrayList<>();
        final List<Pozo> pozos = new ArrayList<>();
        final List<Bola> bocas = new ArrayList<>(), todas = new ArrayList<>();
        /** Columnas de los túneles que llevan farol, y si es de los que indican la salida. */
        final Map<Long, Boolean> luces = new HashMap<>();
        final List<Boca> entradas = new ArrayList<>();
        final Map<Long, List<Bola>> porChunk = new HashMap<>();
    }

    private static final class Unica {
        static final Red RED = trazar();
    }

    private Cuevas() {}

    // ---------------------------------------------------------------- trazado

    private static Red trazar() {
        Red red = new Red();
        Random r = new Random(90210);
        cavernas(red, r);
        List<Nodo> nodos = new ArrayList<>();
        for (Caverna c : red.cavernas) nodos.add(new Nodo(c.x, c.y + 6, c.z, c));
        int paso = 106, n = Mapa.LADO / 2 - 50;
        for (int piso = 0; piso < 2; piso++) for (int i = -7; i <= 7; i++) for (int j = -7; j <= 7; j++) {
            int x = i * paso + r.nextInt(64) - 32 + piso * 40, z = j * paso + r.nextInt(64) - 32 + piso * 40, forma = r.nextInt(4);
            double y = piso == 0 ? 2 + r.nextDouble() * 38 : -74 + r.nextDouble() * 48, ancho = forma == 1 ? 11 : 14 + r.nextInt(13), bajo = forma == 1 ? 17 : 8 + r.nextDouble() * 6;
            if (Math.max(Math.abs(x), Math.abs(z)) > n || Mapa.altura(x, z) < 50 || r.nextInt(10) == 0) continue;
            y = Math.max(Mapa.FONDO + 5 + bajo, Math.min(y, Mapa.altura(x, z) - 14 - bajo));
            boolean libre = true;
            for (Caverna c : red.cavernas) if (Math.hypot(c.x - x, c.z - z) < c.radio * 1.2 + 16 && y + bajo > c.y - 8 && y - bajo < c.y + c.alto + 6) libre = false;
            if (!libre) continue;
            // Los túneles desembocan a ras del suelo de la sala, no a media pared.
            Nodo s = new Nodo(x, y - bajo + 6.5, z, null);
            nodos.add(s);
            red.salas.add(s);
            bola(red, x, y + 1.5, z, ancho, bajo, false);
            double b = r.nextDouble() * Math.PI * 2;
            // Cámaras con lóbulos, chimeneas altas o galerías alargadas.
            for (int k = 0; k < (forma == 1 ? 0 : 2); k++) {
                double g = forma == 2 ? b + k * Math.PI : r.nextDouble() * Math.PI * 2, lejos = forma == 2 ? 1.1 : 0.7;
                bola(red, x + Math.cos(g) * ancho * lejos, y + 1 - bajo * 0.18, z + Math.sin(g) * ancho * lejos, ancho * (forma == 2 ? 0.8 : 0.7), bajo * 0.8, false);
            }
        }
        unirTodo(red, nodos, r);
        pozos(red, r);
        entradas(red, nodos, r);
        return red;
    }

    /** Biomas de cada piso. Algunos salen dos veces, siempre lejos uno de otro. */
    private static final Gruta[] ALTAS = {Gruta.JARDIN, Gruta.MINA, Gruta.SETAS, Gruta.OSARIO, Gruta.MAR, Gruta.LUCIERNAGAS, Gruta.PANAL, Gruta.COBRE, Gruta.TEMPLO, Gruta.GOTERAS, Gruta.CARMESI},
            BAJAS = {Gruta.GEODA, Gruta.GLACIAR, Gruta.DISTORSION, Gruta.ARRECIFE, Gruta.MAGMA, Gruta.PROFUNDA, Gruta.GOTERAS, Gruta.CARMESI, Gruta.LUCIERNAGAS, Gruta.COBRE, Gruta.OSARIO};

    private static void cavernas(Red red, Random r) {
        // Cuatro tienen sentido donde están: bajo la plaza, bajo el gran árbol, bajo el volcán y al fondo del cráter.
        red.cavernas.add(nueva(Gruta.RUEDO, 0, 0, -12, 94, 46, r));
        red.cavernas.add(nueva(Gruta.RAICES, Zona.BOSQUE.x + 14, Zona.BOSQUE.z + 12, -13, 100, 48, r));
        red.cavernas.add(nueva(Gruta.MAGMA, Zona.CENIZA.x + 10, Zona.CENIZA.z + 34, -12, 98, 46, r));
        double a = Math.atan2(-Zona.ABISMO.z, -Zona.ABISMO.x);
        red.cavernas.add(nueva(Gruta.PROFUNDA, Zona.ABISMO.x + (int) (Math.cos(a) * 140), Zona.ABISMO.z + (int) (Math.sin(a) * 140), -14, 104, 48, r));
        for (int piso = 0; piso < 2; piso++) {
            Gruta[] tipos = piso == 0 ? ALTAS : BAJAS;
            int hechas = 0, quiero = piso == 0 ? 18 : 17;
            for (int k = 0; k < 30000 && hechas < quiero; k++) {
                int radio = 76 + r.nextInt(33), n = Mapa.LADO / 2 - 20 - radio * 115 / 100, x = r.nextInt(2 * n) - n, z = r.nextInt(2 * n) - n;
                Gruta g = tipos[hechas % tipos.length];
                if (Mapa.altura(x, z) < 60 || Mapa.lejos(Zona.ABISMO, x, z) < 95) continue;
                boolean vale = true;
                for (Caverna c : red.cavernas) {
                    double d = Math.hypot(c.x - x, c.z - z);
                    if (c.honda() == (piso == 1) && d < c.radio + radio + 32 || c.tipo == g && d < 480) vale = false;
                    // El mar es hondo: debajo no cabe otra.
                    if (piso == 1 && c.tipo == Gruta.MAR && d < c.radio + radio + 20) vale = false;
                }
                if (!vale) continue;
                red.cavernas.add(piso == 0 ? nueva(g, x, z, -13 + r.nextInt(8), radio, 38 + r.nextInt(13), r) : nueva(g, x, z, -81 + r.nextInt(4), radio, 36 + r.nextInt(8), r));
                hechas++;
            }
        }
    }

    /** Redonda, alargada o con tres lóbulos, según lo que pida lo que lleva dentro. */
    private static Caverna nueva(Gruta g, int x, int z, int y, int radio, int alto, Random r) {
        double b = r.nextDouble() * Math.PI * 2, c = Math.cos(b), s = Math.sin(b);
        int forma = switch (g) {
            case RUEDO, PROFUNDA, JARDIN, MINA, MAGMA -> 0;
            default -> 1 + r.nextInt(3);
        };
        double[][] l = forma == 0 ? new double[][]{{0, 0, radio}}
                : forma == 1 ? new double[][]{{0, 0, radio * 0.72}, {c * radio * 0.55, s * radio * 0.55, radio * 0.62}, {-c * radio * 0.55, -s * radio * 0.55, radio * 0.66}}
                : forma == 2 ? new double[][]{{0, 0, radio * 0.6}, {c * radio * 0.5, s * radio * 0.5, radio * 0.6}, {Math.cos(b + 2.2) * radio * 0.55, Math.sin(b + 2.2) * radio * 0.55, radio * 0.55}, {Math.cos(b + 4.1) * radio * 0.5, Math.sin(b + 4.1) * radio * 0.5, radio * 0.6}}
                : new double[][]{{0, 0, radio * 0.95}};
        return new Caverna(g, x, z, y, radio, alto, l);
    }

    private static void unirTodo(Red red, List<Nodo> nodos, Random r) {
        int n = nodos.size();
        double[][] c = new double[n][n];
        for (int i = 0; i < n; i++) for (int j = 0; j < i; j++) c[i][j] = c[j][i] = coste(red, nodos.get(i), nodos.get(j));
        Set<Long> hechas = new HashSet<>();
        // Las galerías anchas: lo justo para ir de caverna en caverna, por el piso que sea.
        int k = red.cavernas.size();
        int[] padre = arbol(c, k);
        for (int i = 1; i < k; i++) if (c[i][padre[i]] < 430) unir(red, nodos, i, padre[i], hechas, 6.8, r);
        // Lo que falte para que todo quede unido, y luego los vecinos de cada sala para que haya rodeos.
        padre = arbol(c, n);
        for (int i = 1; i < n; i++) unir(red, nodos, i, padre[i], hechas, 4.9, r);
        for (int i = 0; i < n; i++) {
            final int o = i;
            List<Integer> l = new ArrayList<>();
            for (int j = 0; j < n; j++) if (j != i && c[i][j] < 310) l.add(j);
            l.sort((p, q) -> Double.compare(c[o][p], c[o][q]));
            for (int j = 0; j < Math.min(l.size(), nodos.get(i).caverna != null ? 6 : 3); j++) unir(red, nodos, i, l.get(j), hechas, r.nextInt(4) == 0 ? 2.9 : 4.6, r);
        }
    }

    /** Árbol de coste mínimo sobre los primeros {@code n} nodos: a quién se une cada uno. */
    private static int[] arbol(double[][] c, int n) {
        int[] padre = new int[n];
        double[] mejor = new double[n];
        boolean[] dentro = new boolean[n];
        java.util.Arrays.fill(mejor, 1e18);
        mejor[0] = 0;
        for (int k = 0; k < n; k++) {
            int i = -1;
            for (int j = 0; j < n; j++) if (!dentro[j] && (i < 0 || mejor[j] < mejor[i])) i = j;
            dentro[i] = true;
            for (int j = 0; j < n; j++) if (!dentro[j] && c[i][j] < mejor[j]) {
                mejor[j] = c[i][j];
                padre[j] = i;
            }
        }
        return padre;
    }

    private static double coste(Red red, Nodo a, Nodo b) {
        double h = Math.hypot(a.x - b.x, a.z - b.z), v = Math.abs(a.y - b.y), libre = h - (a.caverna == null ? 0 : a.caverna.radio * 0.8) - (b.caverna == null ? 0 : b.caverna.radio * 0.8), extra = Math.max(0, v - libre * 0.42) * 20;
        if (h > 480) return h + v + extra + 900;
        // Un túnel no puede salir a media pared de otra caverna.
        for (Caverna c : red.cavernas) {
            if (c == a.caverna || c == b.caverna) continue;
            for (int k = 1; k < 10; k++) {
                double t = k / 10.0, y = a.y + (b.y - a.y) * t;
                if (y > c.y - 6 && y < c.y + c.alto + 3 && Math.hypot(a.x + (b.x - a.x) * t - c.x, a.z + (b.z - a.z) * t - c.z) < c.radio * 1.08 + 6) return h + v + extra + 700;
            }
        }
        return h + v + extra;
    }

    private static void unir(Red red, List<Nodo> nodos, int a, int b, Set<Long> hechas, double radio, Random r) {
        if (hechas.add((long) Math.min(a, b) << 32 | Math.max(a, b))) tunel(red, borde(nodos.get(a), nodos.get(b)), borde(nodos.get(b), nodos.get(a)), radio, false, r);
    }

    /** Donde una caverna alta queda justo encima de una honda, un pozo para dejarse caer a la charca de abajo. */
    private static void pozos(Red red, Random r) {
        for (Caverna c : red.cavernas) for (Caverna b : red.cavernas) {
            if (c.honda() || !b.honda() || c.tipo == Gruta.RUEDO || Math.hypot(c.x - b.x, c.z - b.z) > c.radio + b.radio) continue;
            for (int k = 0; k < 400; k++) {
                int x = c.x + r.nextInt(2 * c.radio) - c.radio, z = c.z + r.nextInt(2 * c.radio) - c.radio;
                double dc = c.d(x, z), db = b.d(x, z);
                if (dc > 0.72 || dc < 0.2 || db > 0.7 || c.suelo(x, z, dc) < c.y - 1 || b.liquido() != null) continue;
                int arriba = c.suelo(x, z, dc), abajo = b.suelo(x, z, db);
                red.pozos.add(new Pozo(x, z, arriba, abajo));
                for (int y = b.techo(x, z, db) - 2; y <= arriba + 1; y += 2) bola(red, x, y, z, 3.4, 3.4, false);
                break;
            }
        }
        // Del mar se ve el cielo: un agujero por el que se cae al agua.
        for (Caverna c : red.cavernas) {
            if (c.tipo != Gruta.MAR) continue;
            for (int k = 0; k < 500; k++) {
                int x = c.x + r.nextInt(50) - 25, z = c.z + r.nextInt(50) - 25;
                if (c.suelo(x, z, c.d(x, z)) > c.y - 5 || Mapa.cercaDeObra(x, z, 16) || Mapa.camino(x, z) < 16 || Mapa.altura(x, z) < Mapa.AGUA + 2 || Cauces.cerca(x, z).d() < 28) continue;
                CENOTES.add(new int[]{x, z});
                for (int y = c.techo(x, z, c.d(x, z)) - 2; y <= Mapa.altura(x, z) + 3; y += 2) bola(red, x, y, z, 6.5 + Math.max(0, y - Mapa.altura(x, z) + 6) * 0.5, 4, true);
                break;
            }
        }
    }

    static boolean cercaDePozo(int x, int z, double margen) {
        for (Pozo p : Unica.RED.pozos) if (Math.hypot(p.x - x, p.z - z) < margen) return true;
        return false;
    }

    /** El bioma subterráneo de un punto: el de la caverna más cercana de su piso. */
    static Gruta gruta(int x, int y, int z) {
        int piso = y < -29 ? 1 : 0;
        boolean cabe = x >= -LIMITE && x < LIMITE && z >= -LIMITE && z < LIMITE;
        int i = cabe ? (x + LIMITE) * 2 * LIMITE + z + LIMITE : 0;
        if (cabe && TIPOS[piso][i] != 0) return Gruta.values()[TIPOS[piso][i] - 1];
        double menor = 1e9, dx = Mapa.ruido(x, z + 5500, 48) * 20 + Mapa.ruido(x, z + 100, 13) * 5, dz = Mapa.ruido(x + 5500, z, 48) * 20 + Mapa.ruido(x + 100, z, 13) * 5;
        Gruta g = Gruta.GOTERAS;
        for (Caverna c : Unica.RED.cavernas) {
            if (c.honda() != (piso == 1)) continue;
            double d = Math.hypot(c.x - x - dx, c.z - z - dz) - c.radio;
            if (d < menor) {
                menor = d;
                g = c.tipo;
            }
        }
        if (cabe) TIPOS[piso][i] = (byte) (g.ordinal() + 1);
        return g;
    }

    private static final List<int[]> CENOTES = new ArrayList<>();
    private static final int LIMITE = 960;
    private static final byte[][] TIPOS = new byte[2][4 * LIMITE * LIMITE];

    /** La caverna en la que está ese punto, o {@code null}. */
    static Caverna dentro(int x, int y, int z) {
        for (Caverna c : Unica.RED.cavernas) {
            if (Math.hypot(c.x - x, c.z - z) > c.radio * 1.7) continue;
            double d = c.d(x, z);
            if (d < 0.95 && y >= c.suelo(x, z, d) - 4 && y <= c.techo(x, z, d)) return c;
        }
        return null;
    }

    /** En las cavernas el túnel llega hasta la orilla, por encima del lago. */
    private static double[] borde(Nodo a, Nodo hacia) {
        if (a.caverna == null) return new double[]{a.x, a.y, a.z};
        Caverna c = a.caverna;
        double h = Math.max(1, Math.hypot(hacia.x - a.x, hacia.z - a.z)), nx = (hacia.x - a.x) / h, nz = (hacia.z - a.z) / h, k = Math.min(c.radio * 1.4, h * 0.6);
        while (k > 4 && c.d(a.x + nx * k, a.z + nz * k) > (c.tipo == Gruta.MAR ? 0.9 : 0.78)) k -= 2;
        double x = a.x + nx * k, z = a.z + nz * k;
        return new double[]{x, c.suelo(x, z, c.d(x, z)) + 3, z};
    }

    private static void tunel(Red red, double[] a, double[] b, double radio, boolean boca, Random r) {
        double largo = Math.hypot(b[0] - a[0], b[2] - a[2]), nx = -(b[2] - a[2]) / largo, nz = (b[0] - a[0]) / largo, sal = r.nextDouble() * 1000;
        // Si en línea recta sale demasiado empinado, da un rodeo hasta que se pueda subir andando.
        double falta = Math.abs(b[1] - a[1]) / 0.38, rodeo = boca || falta <= largo ? 0 : Math.min(95, Math.sqrt((falta * falta - largo * largo) * 3 / 16)) * (r.nextBoolean() ? 1 : -1);
        if (rodeo != 0 && atraviesa(red, a, b, nx, nz, rodeo) > atraviesa(red, a, b, nx, nz, -rodeo)) rodeo = -rodeo;
        int pasos = Math.max(2, (int) (Math.hypot(Math.max(largo, rodeo == 0 ? 0 : falta), b[1] - a[1]) / (rodeo == 0 ? 1.4 : 1)));
        double curva = Math.min(boca ? 8 : 16, largo * 0.16);
        for (int i = 0; i <= pasos; i++) {
            double t = (double) i / pasos, libre = Mapa.suave(0, 0.25, t) * (1 - Mapa.suave(0.75, 1, t));
            double lado = Mapa.ruido(sal, i * 1.4, 38) * curva * libre, ancho = radio + Mapa.ruido(sal + 50, i * 1.4, 17) * 0.9 + (boca ? 2.6 * (1 - Mapa.suave(0.1, 0.4, t)) : 0);
            lado += rodeo * 4 * t * (1 - t);
            double x = a[0] + (b[0] - a[0]) * t + nx * lado, z = a[2] + (b[2] - a[2]) * t + nz * lado;
            double y = a[1] + (b[1] - a[1]) * t + (boca ? 0 : Mapa.ruido(sal + 90, i * 1.4, 45) * (rodeo == 0 ? 3 : 1) * libre);
            // Solo rompe la superficie donde el túnel pasa cerca de ella: al empezar, y en las hondonadas que lo cortarían.
            boolean abierta = false;
            if (boca) {
                int px = (int) Math.floor(x), pz = (int) Math.floor(z), h = Mapa.altura(px, pz);
                abierta = y + ancho > h - 7 && (h > Mapa.AGUA + 1 || Mapa.zona(px, pz) == Zona.ABISMO) && Mapa.camino(px, pz) > 7;
            }
            bola(red, x, y, z, ancho, radio < 3 ? 5 : Math.max(2.7, ancho * 0.95), abierta);
            // Las luces naranjas solo están en los túneles que suben a la calle. En los demás, de tarde en tarde.
            if (i % (boca ? 13 : 27) == (boca ? 5 : 12)) red.luces.put(clave((int) Math.floor(x), (int) Math.floor(z)), boca);
        }
    }

    /** Cuánto de un rodeo cae dentro de alguna caverna: por ahí se saldría a media pared y no se podría seguir. */
    private static int atraviesa(Red red, double[] a, double[] b, double nx, double nz, double rodeo) {
        int n = 0;
        for (int k = 3; k <= 17; k++) {
            double t = k / 20.0, lado = rodeo * 4 * t * (1 - t), x = a[0] + (b[0] - a[0]) * t + nx * lado, y = a[1] + (b[1] - a[1]) * t, z = a[2] + (b[2] - a[2]) * t + nz * lado;
            for (Caverna c : red.cavernas) if (y > c.y - 6 && y < c.y + c.alto + 3 && Math.hypot(x - c.x, z - c.z) < c.radio * 1.4 && c.d(x, z) < 1.05) n++;
        }
        return n;
    }

    private static void bola(Red red, double x, double y, double z, double r, double ry, boolean boca) {
        Bola b = new Bola((float) x, (float) y, (float) z, (float) r, (float) ry, boca);
        red.todas.add(b);
        if (boca) red.bocas.add(b);
        int m = (int) Math.ceil(r * 1.2) + 1;
        for (int i = Math.floorDiv((int) Math.floor(x) - m, 16); i <= Math.floorDiv((int) Math.ceil(x) + m, 16); i++)
            for (int j = Math.floorDiv((int) Math.floor(z) - m, 16); j <= Math.floorDiv((int) Math.ceil(z) + m, 16); j++)
                red.porChunk.computeIfAbsent(clave(i, j), k -> new ArrayList<>()).add(b);
    }

    private static long clave(int i, int j) {
        return (long) i << 32 | j & 0xFFFFFFFFL;
    }

    private static void entradas(Red red, List<Nodo> nodos, Random r) {
        abrir(red, nodos, Zona.ABISMO, Zona.ABISMO.x, Zona.ABISMO.z, r);
        // Primero una junto al camino en cada zona, a la vista de quien pase.
        for (Zona q : Zona.values()) {
            if (q == Zona.ABISMO) continue;
            boolean hecha = q == Zona.PANTANO && abrir(red, nodos, q, Mapa.LOMA_X, Mapa.LOMA_Z, r);
            for (int k = 0; k < 6000 && !hecha; k++) {
                double a = r.nextDouble() * Math.PI * 2, d = q == Zona.CENTRO ? 52 + r.nextInt(30) : 40 + r.nextInt(170);
                int x = q.x + (int) (Math.cos(a) * d), z = q.z + (int) (Math.sin(a) * d);
                double c = Mapa.camino(x, z);
                hecha = Mapa.zona(x, z) == q && c > 13 && c < (k < 4000 ? 24 : 60) && valeBoca(red, x, z, 60) && abrir(red, nodos, q, x, z, r);
            }
        }
        for (int k = 0; k < 6000 && red.entradas.size() < 52; k++) {
            int n = Mapa.LADO / 2 - 70, x = r.nextInt(2 * n) - n, z = r.nextInt(2 * n) - n;
            if (Math.hypot(x, z) > 95 && Mapa.camino(x, z) > 13 && valeBoca(red, x, z, 165)) abrir(red, nodos, Mapa.zona(x, z), x, z, r);
        }
    }

    private static boolean valeBoca(Red red, int x, int z, int separacion) {
        if (Mapa.cercaDeObra(x, z, 24) || Mapa.lejos(Zona.CENIZA, x, z) < 95 || Mapa.lejos(Zona.ABISMO, x, z) < 110) return false;
        for (Boca b : red.entradas) if (Math.hypot(b.x - x, b.z - z) < separacion) return false;
        for (int i = 0; i < 8; i++) {
            int h = Mapa.altura(x + (int) (Math.cos(i * 0.785) * 12), z + (int) (Math.sin(i * 0.785) * 12));
            if (h < Mapa.AGUA + 2 || Math.abs(h - Mapa.altura(x, z)) > 7) return false;
        }
        return true;
    }

    /** Rampa desde la superficie hasta la sala más cercana a la que se pueda bajar sin mucha pendiente. */
    private static boolean abrir(Red red, List<Nodo> nodos, Zona q, int x, int z, Random r) {
        int h = Mapa.altura(x, z);
        boolean sima = q == Zona.ABISMO && red.entradas.isEmpty();
        double cerca = 270;
        double[] hasta = null;
        for (Nodo o : nodos) {
            double[] fin = borde(o, new Nodo(x, h, z, null));
            double d = Math.hypot(fin[0] - x, fin[2] - z);
            if (d < cerca && d > (h - fin[1] + 4) * 1.75 && (sima || !cruzaObra(x, z, fin[0], fin[2])) && !cruzaBarranco(x, h + (sima ? 2 : 5.2), z, fin)) {
                cerca = d;
                hasta = fin;
            }
        }
        if (hasta == null) return false;
        // Empieza a ras de suelo, no como un pozo.
        tunel(red, new double[]{x, h + (sima ? 2 : 5.2), z}, hasta, 3.7, true, r);
        red.entradas.add(new Boca(q, x, z, (hasta[0] - x) / cerca, (hasta[2] - z) / cerca));
        return true;
    }

    /** Si el terreno baja por debajo del suelo del túnel, quien vaya por él se caería en vez de seguir. */
    private static boolean cruzaBarranco(double x, double y, double z, double[] fin) {
        double d = Math.hypot(fin[0] - x, fin[2] - z);
        for (double k = 0; k < d; k += 4) {
            double t = k / d;
            for (int s = -10; s <= 10; s += 10) {
                double px = x + (fin[0] - x) * t - (fin[2] - z) / d * s, pz = z + (fin[2] - z) * t + (fin[0] - x) / d * s;
                if (s != 0 && k <= 20) continue;
                double h = Mapa.altura((int) Math.floor(px), (int) Math.floor(pz)), v = y + (fin[1] - y) * t;
                // Bajo un río el túnel tiene que ir ya hondo: ahí no se puede abrir a la superficie.
                if (h < v - 6 || h <= Mapa.AGUA + 1 && Mapa.zona((int) px, (int) pz) != Zona.ABISMO && v > h - 13) return true;
                for (int[] q : CENOTES) if (Math.hypot(q[0] - px, q[1] - pz) < 16) return true;
            }
        }
        return false;
    }

    /** El primer tramo va a cielo abierto y no puede pasar por debajo de un edificio ni por un camino. */
    private static boolean cruzaObra(double x, double z, double fx, double fz) {
        double d = Math.hypot(fx - x, fz - z);
        for (int k = 0; k <= 42; k += 6) {
            int px = (int) (x + (fx - x) * k / d), pz = (int) (z + (fz - z) * k / d);
            if (Mapa.cercaDeObra(px, pz, 12) || Mapa.camino(px, pz) < 9 || Mapa.altura(px, pz) < 50 != Mapa.altura((int) x, (int) z) < 50 && k < 12) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- consultas

    static boolean cercaDeBoca(int x, int z, double margen) {
        for (Bola b : Unica.RED.bocas) if (Math.abs(b.x - x) < b.r + margen && Math.abs(b.z - z) < b.r + margen && b.y + b.ry > Mapa.altura(x, z) - 3) return true;
        return false;
    }

    static List<BlockPos> entradas() {
        return bocas().stream().map(b -> new BlockPos(b.x, Mapa.altura(b.x, b.z), b.z)).toList();
    }

    static List<Boca> bocas() {
        return Collections.unmodifiableList(Unica.RED.entradas);
    }

    /** La primera de cada zona es la que está junto al camino. */
    static Boca boca(Zona q) {
        for (Boca b : bocas()) if (b.zona == q) return b;
        return bocas().get(0);
    }

    static Caverna caverna(Zona q) {
        Caverna mejor = null;
        for (Caverna c : Unica.RED.cavernas) if (!c.honda() && (mejor == null || Mapa.lejos(q, c.x, c.z) < Mapa.lejos(q, mejor.x, mejor.z))) mejor = c;
        return mejor;
    }

    static Caverna caverna(Gruta g) {
        for (Caverna c : Unica.RED.cavernas) if (c.tipo == g) return c;
        throw new IllegalStateException("Sin caverna de " + g);
    }

    static List<Caverna> cavernas() {
        return Collections.unmodifiableList(Unica.RED.cavernas);
    }

    /** Un punto seco y despejado de la caverna. */
    static BlockPos orilla(Caverna c) {
        for (int k = 0; k < 420; k++) {
            double a = k * 2.4, n = 8 + k * 0.14;
            int x = c.x + (int) Math.round(Math.cos(a) * n), z = c.z + (int) Math.round(Math.sin(a) * n);
            int y = c.suelo(x, z, c.d(x, z));
            boolean llano = y >= c.y - (c.liquido() == null ? 9 : 0) && c.d(x, z) < 0.8 && !cercaDePozo(x, z, 9) && (c.tipo != Gruta.MINA || Math.min(Math.abs(x - c.x), Math.abs(z - c.z)) > 5);
            for (int i = -3; i <= 3 && llano; i++) for (int j = -3; j <= 3 && llano; j++) if (Math.abs(c.suelo(x + i, z + j, c.d(x + i, z + j)) - y) > 1) llano = false;
            if (llano) return new BlockPos(x, y + 1, z);
        }
        return new BlockPos(c.x, c.suelo(c.x, c.z, c.d(c.x, c.z)) + 1, c.z);
    }

    /** Sitios para cofres: uno en cada caverna y otro en cada sala. */
    static List<BlockPos> rincones() {
        List<BlockPos> l = new ArrayList<>();
        for (Caverna c : Unica.RED.cavernas) l.add(orilla(c).offset(2, 0, 0).atY(c.suelo(orilla(c).getX() + 2, orilla(c).getZ(), c.d(orilla(c).getX() + 2, orilla(c).getZ())) + 1));
        for (Nodo s : Unica.RED.salas) {
            int x = (int) Math.floor(s.x), z = (int) Math.floor(s.z), y = (int) Math.floor(s.y);
            boolean[] m = excavar(Math.floorDiv(x, 16) * 16, Math.floorDiv(z, 16) * 16);
            while (y > Mapa.FONDO + 3 && m[indice(x, y - 1, z)]) y--;
            if (m[indice(x, y, z)]) l.add(new BlockPos(x, y, z));
        }
        return l;
    }

    /** Un punto cualquiera del suelo de una caverna, una sala o un túnel, o null si no ha caído en buen sitio. */
    static BlockPos sitioAlAzar(Random r) {
        Red red = Unica.RED;
        int x, y, z;
        if (r.nextInt(3) == 0) {
            Caverna c = red.cavernas.get(r.nextInt(red.cavernas.size()));
            double a = r.nextDouble() * Math.PI * 2, n = Math.sqrt(r.nextDouble()) * c.radio * 0.85;
            x = (int) (c.x + Math.cos(a) * n);
            z = (int) (c.z + Math.sin(a) * n);
            double d = c.d(x, z);
            y = c.suelo(x, z, d) + 1;
            if (d > 0.85 || c.liquido() != null && y <= c.y) return null;
        } else {
            Bola b = red.todas.get(r.nextInt(red.todas.size()));
            if (b.boca) return null;
            x = (int) Math.floor(b.x);
            y = (int) Math.floor(b.y);
            z = (int) Math.floor(b.z);
        }
        if (Math.max(Math.abs(x), Math.abs(z)) > Mapa.LADO / 2 - 40 || cercaDePozo(x, z, 6)) return null;
        boolean[] m = excavar(Math.floorDiv(x, 16) * 16, Math.floorDiv(z, 16) * 16);
        while (y > Mapa.FONDO + 3 && m[indice(x, y - 1, z)]) y--;
        if (!m[indice(x, y, z)] || !m[indice(x, y + 1, z)]) return null;
        // Un túnel puede desembocar en el lago de una caverna.
        for (Caverna c : red.cavernas) if (c.liquido() != null && y <= c.y && c.d(x, z) < 1) return null;
        return new BlockPos(x, y, z);
    }

    static boolean hueco(int x, int y, int z) {
        return y < TECHO && excavar(Math.floorDiv(x, 16) * 16, Math.floorDiv(z, 16) * 16)[indice(x, y, z)];
    }

    static int indice(int x, int y, int z) {
        return (y - Mapa.FONDO) * 256 + (x & 15) * 16 + (z & 15);
    }

    /** Qué bloques del chunk son cueva. */
    static boolean[] excavar(int x0, int z0) {
        boolean[] m = new boolean[ALTO * 256];
        for (Bola b : Unica.RED.porChunk.getOrDefault(clave(Math.floorDiv(x0, 16), Math.floorDiv(z0, 16)), List.of())) {
            double g = 1.17;
            for (int x = Math.max(x0, (int) Math.floor(b.x - b.r * g)); x <= Math.min(x0 + 15, (int) Math.ceil(b.x + b.r * g)); x++)
                for (int z = Math.max(z0, (int) Math.floor(b.z - b.r * g)); z <= Math.min(z0 + 15, (int) Math.ceil(b.z + b.r * g)); z++) {
                    double plano = ((x - b.x) * (x - b.x) + (z - b.z) * (z - b.z)) / (b.r * b.r);
                    if (plano > g * g) continue;
                    int h = Mapa.altura(x, z), tope = Math.min(TECHO - 1, b.boca || h < 50 ? h + 1 : h - 6);
                    for (int y = Math.max(Mapa.FONDO + 2, (int) Math.floor(b.y - b.ry * g)); y <= Math.min(tope, (int) Math.ceil(b.y + b.ry * g)); y++) {
                        int i = indice(x, y, z);
                        if (m[i]) continue;
                        double e = plano + (y - b.y) * (y - b.y) / (b.ry * b.ry);
                        if (e < 0.7 || e < 1.36 && e < 1 + Mapa.ruido3(x, y, z, 7) * 0.33) m[i] = true;
                    }
                }
        }
        for (Caverna c : Unica.RED.cavernas) {
            if (Math.abs(c.x - x0 - 8) > c.radio * 1.7 + 8 || Math.abs(c.z - z0 - 8) > c.radio * 1.7 + 8) continue;
            for (int x = x0; x < x0 + 16; x++) for (int z = z0; z < z0 + 16; z++) {
                double d = c.d(x, z);
                if (d >= 1) continue;
                int s = c.suelo(x, z, d), t = Math.min(c.techo(x, z, d), Mapa.altura(x, z) - 8);
                if (t - s < 4) continue;
                for (int y = s + 1; y < t; y++) m[indice(x, y, z)] = true;
            }
        }
        return m;
    }

    // ---------------------------------------------------------------- decorado

    static void decorar(Lienzo l, boolean[] m) {
        for (int x = l.x0; x < l.x0 + 16; x++) for (int z = l.z0; z < l.z0 + 16; z++) {
            int h = Math.min(Mapa.altura(x, z), TECHO - 1);
            for (int y = Mapa.FONDO + 2; y <= h; y++) {
                if (!m[indice(x, y, z)] || m[indice(x, y - 1, z)]) continue;
                int t = y;
                while (t <= h && m[indice(x, t, z)]) t++;
                // A cielo abierto se queda como la superficie.
                if (t <= h && y < h - 5) {
                    Grutas.columna(l, gruta(x, y, z), x, z, y - 1, t);
                    Boolean salida = Unica.RED.luces.get(clave(x, z));
                    if (salida != null && t - y < 14 && t - y > 3) {
                        l.pon(x, t, z, Blocks.POLISHED_DEEPSLATE);
                        l.pon(x, t - 1, z, salida ? Grutas.FAROL_SALIDA : Grutas.FAROL);
                    }
                }
                y = t;
            }
        }
        for (Caverna c : Unica.RED.cavernas) {
            if (!l.toca(c.x, c.z, (int) (c.radio * 1.7) + 9)) continue;
            if (c.liquido() != null) lago(l, c, m);
            Grutas.construir(l, c);
        }
        for (Pozo p : Unica.RED.pozos) if (l.toca(p.x, p.z, 8)) pozo(l, p);
    }

    /** Brocal de piedras arriba, para no caerse sin querer, y charca honda abajo. */
    private static void pozo(Lienzo l, Pozo p) {
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) {
            int x = p.x + dx, z = p.z + dz;
            double d = Math.hypot(dx, dz);
            if (!l.dentro(x, z)) continue;
            if (d < 4.6) {
                l.caja(x, p.abajo - 3, z, x, p.abajo - 3, z, Blocks.CLAY);
                l.caja(x, p.abajo - 2, z, x, p.abajo, z, d < 4 ? Blocks.WATER : Blocks.MOSSY_COBBLESTONE);
                l.caja(x, p.abajo + 1, z, x, p.arriba + 4, z, Blocks.AIR);
            } else if (d < 5.7) {
                l.caja(x, p.arriba - 1, z, x, p.arriba, z, Blocks.COBBLED_DEEPSLATE);
                if (Mapa.azar(x, 71, z) < 0.6) l.pon(x, p.arriba + 1, z, Blocks.COBBLED_DEEPSLATE_WALL);
            }
        }
        l.pon(p.x + 5, p.arriba + 1, p.z + 2, Blocks.POLISHED_DEEPSLATE);
        l.pon(p.x + 5, p.arriba + 2, p.z + 2, Blocks.SEA_LANTERN);
    }

    private static void lago(Lienzo l, Caverna c, boolean[] m) {
        Block fondo = c.tipo == Gruta.MAGMA ? Blocks.MAGMA_BLOCK : c.tipo == Gruta.MAR ? Blocks.PRISMARINE : c.tipo == Gruta.RAICES ? Blocks.MUD : Blocks.CLAY;
        for (int x = l.x0; x < l.x0 + 16; x++) for (int z = l.z0; z < l.z0 + 16; z++) {
            double d = c.d(x, z);
            if (d > 0.85) continue;
            int s = c.suelo(x, z, d);
            if (s >= c.y - 1 || !m[indice(x, s + 1, z)] || m[indice(x, s, z)]) continue;
            l.pon(x, s, z, fondo);
            for (int y = s + 1; y < c.y; y++) l.pon(x, y, z, c.liquido());
            // Lo que se plantó en la orilla no puede quedar flotando sobre el agua.
            l.pon(x, c.y, z, Lienzo.AIRE);
        }
    }
}
