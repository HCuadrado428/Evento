package com.hcuadrado428.purgatorio.mapa;

import com.hcuadrado428.purgatorio.mapa.Mapa.Zona;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Cuevas de la arena: una gran caverna bajo cada bioma, salas pequeñas entre medias y túneles que las
 * unen todas, con bocas en la superficie. Las pendientes se pueden subir andando.
 */
final class Cuevas {
    /** Por encima de esta altura no se excava nada. */
    static final int TECHO = 128;
    private static final int ALTO = TECHO - Mapa.FONDO;

    /** Trozo de túnel o sala. Si es boca, puede romper la superficie. */
    private record Bola(float x, float y, float z, float r, float ry, boolean boca) {}

    /** Suelo y techo se calculan por columna, y así caben dentro lagos, setas o cristales grandes. */
    record Caverna(Zona zona, int x, int z, int y, int radio, int alto) {
        double d(double px, double pz) {
            return Math.hypot(px - x, pz - z) / radio * (1 + Mapa.ruido(px + x, pz + z, 62) * 0.34) + Mapa.ruido(px + x, pz + z, 24) * 0.11;
        }

        int suelo(double px, double pz, double d) {
            // Casi plano: el desnivel lo pone la forma propia de cada caverna, no el azar.
            return (int) Math.round(y + 7 * Math.pow(d, 6) + Mapa.ruido(px + 700, pz, 24) * 0.9 + Frentes.relieveCueva(zona, px - x, pz - z, d, radio));
        }

        int techo(double px, double pz, double d) {
            return (int) Math.round(y + 1 + alto * Math.pow(Math.max(0, 1 - d * d), 0.6) + Mapa.ruido(px, pz + 700, 13) * 3.5);
        }

        Block liquido() {
            return switch (zona) {
                case BOSQUE, PANTANO -> Blocks.WATER;
                case CENIZA -> Blocks.LAVA;
                default -> null;
            };
        }
    }

    private record Nodo(double x, double y, double z, Caverna caverna) {}

    /** Entrada desde la superficie y hacia dónde baja. */
    record Boca(Zona zona, int x, int z, double dx, double dz) {}

    private static final class Red {
        final List<Caverna> cavernas = new ArrayList<>();
        final List<Nodo> salas = new ArrayList<>();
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
        List<Nodo> nodos = new ArrayList<>();
        for (Zona q : Zona.values()) {
            // La del Abismo queda a un lado de la sima, para bajar por un túnel con poca pendiente.
            double a = r.nextDouble() * Math.PI * 2, lejos = q == Zona.ABISMO ? 95 : q == Zona.CENTRO ? 0 : 20 + r.nextInt(40);
            if (q == Zona.ABISMO) a = Math.atan2(-q.z, -q.x);
            Caverna c = new Caverna(q, q.x + (int) (Math.cos(a) * lejos), q.z + (int) (Math.sin(a) * lejos), -8 + r.nextInt(10), 58 + r.nextInt(16), 26 + r.nextInt(9));
            red.cavernas.add(c);
            nodos.add(new Nodo(c.x, c.y + 6, c.z, c));
        }
        int paso = 98, n = Mapa.LADO / 2 - 50;
        for (int i = -8; i <= 8; i++) for (int j = -8; j <= 8; j++) {
            int x = i * paso + r.nextInt(60) - 30, z = j * paso + r.nextInt(60) - 30;
            double alto = 2 + r.nextDouble() * 42, ancho = 10 + r.nextInt(10), bajo = 5.5 + r.nextDouble() * 4.5;
            if (Math.max(Math.abs(x), Math.abs(z)) > n || Mapa.altura(x, z) < 50) continue;
            boolean libre = true;
            for (Caverna c : red.cavernas) if (Math.hypot(c.x - x, c.z - z) < c.radio * 1.3 + 16) libre = false;
            if (!libre) continue;
            Nodo s = new Nodo(x, Math.min(alto, Mapa.altura(x, z) - 20), z, null);
            nodos.add(s);
            red.salas.add(s);
            bola(red, s.x, s.y + 1.5, s.z, ancho, bajo, false);
            // Dos lóbulos para que no sean huevos.
            for (int k = 0; k < 2; k++) {
                double b = r.nextDouble() * Math.PI * 2;
                bola(red, s.x + Math.cos(b) * ancho * 0.7, s.y + 1, s.z + Math.sin(b) * ancho * 0.7, ancho * 0.7, bajo * 0.8, false);
            }
        }
        // Primero lo justo para que todo quede unido, y luego los dos vecinos más cercanos de cada sala para que haya rodeos.
        Set<Long> hechas = new HashSet<>();
        List<Integer> dentro = new ArrayList<>(List.of(0));
        Set<Integer> fuera = new HashSet<>();
        for (int i = 1; i < nodos.size(); i++) fuera.add(i);
        while (!fuera.isEmpty()) {
            int a = -1, b = -1;
            double mejor = 1e9;
            for (int i : dentro) for (int j : fuera) {
                double d = coste(nodos.get(i), nodos.get(j));
                if (d < mejor) {
                    mejor = d;
                    a = i;
                    b = j;
                }
            }
            unir(red, nodos, a, b, hechas, r);
            dentro.add(b);
            fuera.remove(b);
        }
        for (int i = 0; i < nodos.size(); i++) {
            final Nodo o = nodos.get(i);
            List<Integer> l = new ArrayList<>();
            for (int j = 0; j < nodos.size(); j++) if (j != i) l.add(j);
            l.sort((p, q) -> Double.compare(coste(o, nodos.get(p)), coste(o, nodos.get(q))));
            for (int k = 0; k < (o.caverna != null ? 5 : 3); k++) unir(red, nodos, i, l.get(k), hechas, r);
        }
        entradas(red, nodos, r);
        return red;
    }

    private static double coste(Nodo a, Nodo b) {
        double h = Math.hypot(a.x - b.x, a.z - b.z), v = Math.abs(a.y - b.y);
        return h + v + Math.max(0, v - h * 0.45) * 20;
    }

    private static void unir(Red red, List<Nodo> nodos, int a, int b, Set<Long> hechas, Random r) {
        if (hechas.add((long) Math.min(a, b) << 32 | Math.max(a, b))) tunel(red, borde(nodos.get(a), nodos.get(b)), borde(nodos.get(b), nodos.get(a)), 3.9, false, r);
    }

    /** En las cavernas el túnel llega hasta la orilla, por encima del lago. */
    private static double[] borde(Nodo a, Nodo hacia) {
        if (a.caverna == null) return new double[]{a.x, a.y, a.z};
        double h = Math.hypot(hacia.x - a.x, hacia.z - a.z), k = a.caverna.radio * 0.74 / h, x = a.x + (hacia.x - a.x) * k, z = a.z + (hacia.z - a.z) * k;
        return new double[]{x, a.caverna.suelo(x, z, a.caverna.d(x, z)) + 3, z};
    }

    private static void tunel(Red red, double[] a, double[] b, double radio, boolean boca, Random r) {
        double largo = Math.hypot(b[0] - a[0], b[2] - a[2]), nx = -(b[2] - a[2]) / largo, nz = (b[0] - a[0]) / largo, sal = r.nextDouble() * 1000;
        int pasos = Math.max(2, (int) (Math.hypot(largo, b[1] - a[1]) / 1.4));
        double curva = Math.min(16, largo * 0.16);
        for (int i = 0; i <= pasos; i++) {
            double t = (double) i / pasos, libre = Mapa.suave(0, 0.25, t) * (1 - Mapa.suave(0.75, 1, t));
            double lado = Mapa.ruido(sal, i * 1.4, 38) * curva * libre, ancho = radio + Mapa.ruido(sal + 50, i * 1.4, 17) * 0.9 + (boca ? 2.6 * (1 - Mapa.suave(0.1, 0.4, t)) : 0);
            double x = a[0] + (b[0] - a[0]) * t + nx * lado, z = a[2] + (b[2] - a[2]) * t + nz * lado;
            double y = a[1] + (b[1] - a[1]) * t + (boca ? 0 : Mapa.ruido(sal + 90, i * 1.4, 45) * 3 * libre);
            // Solo rompe la superficie donde el túnel pasa cerca de ella: al empezar, y en las hondonadas que lo cortarían.
            boolean abierta = false;
            if (boca) {
                int px = (int) Math.floor(x), pz = (int) Math.floor(z), h = Mapa.altura(px, pz);
                abierta = y + ancho > h - 7 && (h > Mapa.AGUA + 1 || Mapa.zona(px, pz) != Zona.PANTANO) && Mapa.camino(px, pz) > 7;
            }
            bola(red, x, y, z, ancho, Math.max(2.7, ancho * 0.95), abierta);
            // Luz cada pocos pasos. Las naranjas solo están en los túneles que suben a la calle.
            if (i % 11 == 5) red.luces.put(clave((int) Math.floor(x), (int) Math.floor(z)), boca);
        }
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
        for (int k = 0; k < 6000 && red.entradas.size() < 46; k++) {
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
        double cerca = 240;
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
            if (Mapa.altura((int) Math.floor(x + (fin[0] - x) * t), (int) Math.floor(z + (fin[2] - z) * t)) < y + (fin[1] - y) * t - 6) return true;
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
        return Unica.RED.cavernas.get(q.ordinal());
    }

    /** Un punto seco y despejado de la caverna. */
    static BlockPos orilla(Caverna c) {
        for (int k = 0; k < 260; k++) {
            double a = k * 2.4, n = 8 + k * 0.17;
            int x = c.x + (int) Math.round(Math.cos(a) * n), z = c.z + (int) Math.round(Math.sin(a) * n);
            int y = c.suelo(x, z, c.d(x, z));
            boolean llano = y >= c.y && (c.zona != Zona.HUESOS || Math.abs(x - c.x) > 14) && (c.zona != Zona.CIUDAD || Math.min(Math.abs(x - c.x), Math.abs(z - c.z)) > 5);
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
        if (Math.max(Math.abs(x), Math.abs(z)) > Mapa.LADO / 2 - 40) return null;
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
            Zona q = Mapa.zona(x, z);
            for (int y = Mapa.FONDO + 2; y <= h; y++) {
                if (!m[indice(x, y, z)] || m[indice(x, y - 1, z)]) continue;
                int t = y;
                while (t <= h && m[indice(x, t, z)]) t++;
                // A cielo abierto se queda como la superficie.
                if (t <= h && y < h - 5) {
                    columna(l, q, x, z, y - 1, t);
                    Boolean salida = Unica.RED.luces.get(clave(x, z));
                    if (salida != null && t - y < 12 && t - y > 3) {
                        l.pon(x, t, z, Blocks.POLISHED_DEEPSLATE);
                        l.pon(x, t - 1, z, salida ? FAROL_SALIDA : FAROL);
                    }
                }
                y = t;
            }
        }
        for (Caverna c : Unica.RED.cavernas) {
            if (!l.toca(c.x, c.z, (int) (c.radio * 1.7) + 9)) continue;
            if (c.liquido() != null) lago(l, c, m);
            Frentes.cueva(l, c);
        }
    }

    private static final BlockState FAROL_SALIDA = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
    private static final BlockState FAROL = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);

    /** Suelo {@code s} y techo {@code t} macizos, con aire entre medias. */
    private static void columna(Lienzo l, Zona q, int x, int z, int s, int t) {
        double a = Mapa.azar(x, s, z), b = Mapa.azar(z, t, x), mancha = Mapa.ruido(x + 200, z + s * 3, 12);
        int alto = t - s - 1;
        boolean cabe = alto > 5;
        switch (q) {
            case BOSQUE -> {
                l.pon(x, s, z, mancha > -0.45 ? Blocks.MOSS_BLOCK : Blocks.ROOTED_DIRT);
                planta(l, x, s, z, a < 0.10 ? Blocks.MOSS_CARPET : a < 0.17 ? Blocks.GRASS : a < 0.185 ? Blocks.AZALEA : a < 0.195 ? Blocks.FLOWERING_AZALEA : null);
                if (mancha < 0.3) l.pon(x, t, z, Blocks.MOSS_BLOCK);
                if (cabe && b < 0.05) {
                    int n = 1 + (int) (Mapa.azar(x, 9, z) * Math.min(7, alto - 4));
                    for (int k = 1; k <= n; k++) l.pon(x, t - k, z, (k == n ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState().setValue(CaveVines.BERRIES, Mapa.azar(x, t - k, z) < 0.4));
                } else if (b < 0.058 && mancha < 0.3) l.pon(x, t - 1, z, Blocks.SPORE_BLOSSOM);
            }
            case CEMENTERIO -> {
                l.pon(x, s, z, mancha > 0.35 ? Blocks.SOUL_SAND : mancha < -0.4 ? Blocks.DEEPSLATE : Blocks.SOUL_SOIL);
                if (a < 0.006) l.pon(x, s + 1, z, Blocks.SKELETON_SKULL);
                if (b < 0.02) l.pon(x, t - 1, z, Blocks.COBWEB);
                luzColgada(l, x, t, z, b, cabe);
            }
            case CIUDAD -> {
                l.pon(x, s, z, mancha > 0.2 ? Blocks.GRAVEL : Blocks.COBBLED_DEEPSLATE);
                estalactita(l, x, s, t, z, a, b, 0.02);
                if (a > 0.985) l.pon(x, s, z, a > 0.995 ? Blocks.DEEPSLATE_GOLD_ORE : Blocks.DEEPSLATE_IRON_ORE);
                luzColgada(l, x, t, z, b, cabe);
            }
            case HONGOS -> {
                l.pon(x, s, z, mancha > -0.5 ? Blocks.MYCELIUM : Blocks.PODZOL);
                planta(l, x, s, z, a < 0.03 ? Blocks.RED_MUSHROOM : a < 0.07 ? Blocks.BROWN_MUSHROOM : null);
                if (b < 0.02) l.pon(x, t, z, Blocks.SHROOMLIGHT);
                else if (b < 0.09) l.pon(x, t - 1, z, Blocks.HANGING_ROOTS);
                if (b < 0.09 && b >= 0.02) l.pon(x, t, z, Blocks.ROOTED_DIRT);
            }
            case PANTANO -> {
                l.pon(x, s, z, mancha > 0.1 ? Blocks.MOSS_BLOCK : mancha < -0.45 ? Blocks.CLAY : Blocks.MUD);
                planta(l, x, s, z, a < 0.06 && mancha > 0.1 ? Blocks.MOSS_CARPET : null);
                if (b < 0.013) l.pon(x, t, z, Blocks.VERDANT_FROGLIGHT);
                else if (b < 0.06) {
                    l.pon(x, t, z, Blocks.MANGROVE_ROOTS);
                    for (int k = 1; k <= Math.min(alto - 4, (int) (Mapa.azar(x, 4, z) * 5)); k++) l.pon(x, t - k, z, Blocks.MANGROVE_ROOTS);
                }
            }
            case ABISMO -> {
                l.pon(x, s, z, mancha > 0.35 ? Blocks.SCULK : Blocks.TUFF);
                if (a < 0.008) l.pon(x, s, z, Blocks.SCULK_CATALYST);
                if (mancha > 0) l.pon(x, t, z, Blocks.SCULK);
                luzColgada(l, x, t, z, b, cabe);
            }
            case HIELO -> {
                l.pon(x, s, z, mancha > -0.2 ? Blocks.SNOW_BLOCK : Blocks.PACKED_ICE);
                if (b < 0.009) l.pon(x, t, z, Blocks.SEA_LANTERN);
                else if (cabe && b < 0.09) for (int k = 1; k <= Math.min(alto - 4, 1 + (int) (Mapa.azar(x, 4, z) * 5)); k++) l.pon(x, t - k, z, Blocks.PACKED_ICE);
            }
            case CRISTAL -> {
                l.pon(x, s, z, mancha > 0.25 ? Blocks.AMETHYST_BLOCK : mancha > -0.2 ? Blocks.CALCITE : Blocks.SMOOTH_BASALT);
                if (mancha > 0.25 && a < 0.22) l.pon(x, s + 1, z, brote(a, Direction.UP));
                if (b < 0.16) {
                    l.pon(x, t, z, Blocks.AMETHYST_BLOCK);
                    if (b < 0.07) l.pon(x, t - 1, z, brote(b * 3, Direction.DOWN));
                }
                if (b > 0.994) l.pon(x, t, z, Blocks.PEARLESCENT_FROGLIGHT);
            }
            case HUESOS -> {
                l.pon(x, s, z, mancha > 0.3 ? Blocks.SOUL_SAND : mancha < -0.35 ? Blocks.DRIPSTONE_BLOCK : Blocks.CALCITE);
                estalactita(l, x, s, t, z, a, b, 0.07);
                luzColgada(l, x, t, z, b, cabe);
            }
            case DESIERTO -> {
                l.pon(x, s, z, mancha > 0 ? Blocks.RED_SANDSTONE : Blocks.TERRACOTTA);
                if (mancha > 0.35) l.pon(x, s, z, Blocks.RED_SAND);
                else estalactita(l, x, s, t, z, a, b, 0.05);
                if (b > 0.991) l.pon(x, t, z, Blocks.OCHRE_FROGLIGHT);
            }
            case CENIZA -> {
                l.pon(x, s, z, mancha > 0.62 ? Blocks.MAGMA_BLOCK : mancha < -0.2 ? Blocks.BASALT : Blocks.BLACKSTONE);
                if (cabe && b < 0.08) for (int k = 1; k <= Math.min(alto - 4, 1 + (int) (Mapa.azar(x, 4, z) * 6)); k++) l.pon(x, t - k, z, Blocks.BASALT);
                if (b > 0.992) l.pon(x, t, z, Blocks.SHROOMLIGHT);
            }
            case CARMESI -> {
                l.pon(x, s, z, mancha > -0.4 ? Blocks.CRIMSON_NYLIUM : Blocks.NETHERRACK);
                planta(l, x, s, z, mancha <= -0.4 ? null : a < 0.12 ? Blocks.CRIMSON_ROOTS : a < 0.14 ? Blocks.CRIMSON_FUNGUS : null);
                if (b < 0.012) l.pon(x, t, z, Blocks.SHROOMLIGHT);
                else if (cabe && b < 0.09) {
                    int n = 1 + (int) (Mapa.azar(x, 9, z) * Math.min(7, alto - 4));
                    for (int k = 1; k <= n; k++) l.pon(x, t - k, z, k == n ? Blocks.WEEPING_VINES : Blocks.WEEPING_VINES_PLANT);
                }
            }
            default -> {
                l.pon(x, s, z, mancha > 0.3 ? Blocks.CRYING_OBSIDIAN : mancha < -0.3 ? Blocks.BLACKSTONE : Blocks.SOUL_SOIL);
                luzColgada(l, x, t, z, b, cabe);
            }
        }
    }

    private static void planta(Lienzo l, int x, int s, int z, Block b) {
        if (b != null) l.pon(x, s + 1, z, b);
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
        if (b < prob) punta(l, x, t, z, Direction.DOWN, 1 + (int) (Mapa.azar(x, 4, z) * Math.min(6, alto - 4)));
        else if (a < prob * 0.25) punta(l, x, s, z, Direction.UP, 1 + (int) (Mapa.azar(x, 5, z) * 3));
    }

    private static void punta(Lienzo l, int x, int y, int z, Direction d, int n) {
        l.pon(x, y, z, Blocks.DRIPSTONE_BLOCK);
        for (int k = 1; k <= n; k++) {
            DripstoneThickness g = k == n ? DripstoneThickness.TIP : k == n - 1 ? DripstoneThickness.FRUSTUM : k == 1 ? DripstoneThickness.BASE : DripstoneThickness.MIDDLE;
            l.pon(x, y + k * d.getStepY(), z, Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION, d).setValue(PointedDripstoneBlock.THICKNESS, g));
        }
    }

    private static void lago(Lienzo l, Caverna c, boolean[] m) {
        Block fondo = switch (c.zona) {
            case BOSQUE -> Blocks.CLAY;
            case PANTANO -> Blocks.MUD;
            case HONGOS -> Blocks.DIRT;
            default -> Blocks.MAGMA_BLOCK;
        };
        for (int x = l.x0; x < l.x0 + 16; x++) for (int z = l.z0; z < l.z0 + 16; z++) {
            double d = c.d(x, z);
            if (d > 0.8) continue;
            int s = c.suelo(x, z, d);
            if (s >= c.y - 1 || !m[indice(x, s + 1, z)] || m[indice(x, s, z)]) continue;
            l.pon(x, s, z, fondo);
            for (int y = s + 1; y < c.y; y++) l.pon(x, y, z, c.liquido());
            // Lo que se plantó en la orilla no puede quedar flotando sobre el agua.
            l.pon(x, c.y, z, Lienzo.AIRE);
        }
    }
}
