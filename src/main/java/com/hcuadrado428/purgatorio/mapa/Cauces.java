package com.hcuadrado428.purgatorio.mapa;

import java.util.ArrayList;
import java.util.List;

/**
 * Ríos y barrancos, trazados a mano para que pasen por donde interesa: cortan el terreno, obligan a buscar
 * un puente o un vado y dan pasos estrechos. Los barrancos se acaban en rampa por las dos puntas.
 */
final class Cauces {
    static final double LEJOS = 999;

    /** Lo que hay en un punto: distancia al eje, bloques recorridos y bloques que faltan. */
    record Punto(double d, double hecho, double falta, boolean rio) {}

    private record Linea(boolean rio, double[][] p, double total, double x0, double z0, double x1, double z1) {}

    private static final List<Linea> LINEAS = new ArrayList<>();
    private static final Punto NADA = new Punto(LEJOS, 0, 0, false);

    static {
        // El río nace en la montaña del Hielo, rodea el Cementerio y el Bosque y muere en el Pantano.
        linea(true, -430, 700, -350, 480, -190, 405, -30, 425, 110, 335, 165, 215, 270, 178, 400, 190, 505, 255);
        // Su afluente baja del Cristal y separa la Ciudad del Cementerio.
        linea(true, -735, 40, -570, 82, -430, 92, -330, 165, -215, 205, -178, 300, -195, 400);
        linea(false, -650, -425, -545, -478, -440, -462, -345, -500);
        linea(false, -105, -405, -15, -422, 80, -392, 150, -335);
        linea(false, 660, -385, 565, -365, 475, -312, 432, -228);
        linea(false, -700, -160, -645, -95, -560, -72, -465, -105);
        linea(false, 190, -112, 285, -122, 375, -92, 445, -15);
        linea(false, 425, 455, 482, 555, 462, 655, 390, 725);
        linea(false, 18, 500, -5, 590, 52, 690, 150, 748);
        linea(false, -405, 555, -445, 625, -425, 715);
        linea(false, -95, 595, -62, 670, -112, 745);
        linea(false, -712, 295, -645, 352, -560, 362, -470, 332);
        linea(false, 345, -665, 425, -640, 482, -560, 440, -465);
        linea(false, -470, -330, -400, -300, -330, -345, -250, -330);
    }

    private Cauces() {}

    private static void linea(boolean rio, double... c) {
        List<double[]> l = new ArrayList<>();
        int n = c.length / 2;
        double hecho = 0, px = c[0], pz = c[1], x0 = 1e9, z0 = 1e9, x1 = -1e9, z1 = -1e9;
        for (int i = 0; i < n - 1; i++) for (int k = 0; k < 10; k++) {
            double x = curva(c, n, i, k / 10.0, 0), z = curva(c, n, i, k / 10.0, 1);
            hecho += Math.hypot(x - px, z - pz);
            l.add(new double[]{x, z, hecho});
            px = x;
            pz = z;
        }
        hecho += Math.hypot(c[2 * n - 2] - px, c[2 * n - 1] - pz);
        l.add(new double[]{c[2 * n - 2], c[2 * n - 1], hecho});
        for (double[] p : l) {
            x0 = Math.min(x0, p[0]);
            z0 = Math.min(z0, p[1]);
            x1 = Math.max(x1, p[0]);
            z1 = Math.max(z1, p[1]);
        }
        LINEAS.add(new Linea(rio, l.toArray(new double[0][]), hecho, x0, z0, x1, z1));
    }

    /** Curva suave que pasa por todos los puntos. */
    private static double curva(double[] c, int n, int i, double t, int eje) {
        double a = c[2 * Math.max(0, i - 1) + eje], b = c[2 * i + eje], d = c[2 * (i + 1) + eje], e = c[2 * Math.min(n - 1, i + 2) + eje];
        return 0.5 * (2 * b + (d - a) * t + (2 * a - 5 * b + 4 * d - e) * t * t + (3 * b - a - 3 * d + e) * t * t * t);
    }

    /** El cauce más cercano, si está a menos de cincuenta bloques. */
    static Punto cerca(double x, double z) {
        double ox = x + Mapa.ruido(x + 300, z, 52) * 13 + Mapa.ruido(x, z + 800, 17) * 2.5, oz = z + Mapa.ruido(x, z + 300, 52) * 13 + Mapa.ruido(x + 800, z, 17) * 2.5;
        Punto mejor = NADA;
        for (Linea l : LINEAS) {
            if (ox < l.x0 - 50 || ox > l.x1 + 50 || oz < l.z0 - 50 || oz > l.z1 + 50) continue;
            for (int i = 0; i < l.p.length - 1; i++) {
                double[] a = l.p[i], b = l.p[i + 1];
                double tx = b[0] - a[0], tz = b[1] - a[1], q = tx * tx + tz * tz, t = q == 0 ? 0 : Math.max(0, Math.min(1, ((ox - a[0]) * tx + (oz - a[1]) * tz) / q));
                double d = Math.hypot(ox - a[0] - tx * t, oz - a[1] - tz * t);
                if (d < mejor.d && d < 50) {
                    double hecho = a[2] + Math.sqrt(q) * t;
                    mejor = new Punto(d, hecho, l.total - hecho, l.rio);
                }
            }
        }
        return mejor;
    }

    /** Altura del terreno, contada desde {@link Mapa#SUELO}, una vez abierto el cauce. */
    static double abrir(double h, int x, int z) {
        Punto p = cerca(x, z);
        if (p.d == LEJOS) return h;
        if (p.rio) {
            double ancho = 6 + Mapa.ruido(x + 70, z, 60) * 2.5, vado = Mapa.suave(0.30, 0.55, Mapa.ruido(p.hecho, 40, 46));
            // Junto al agua no queda ningún hoyo por debajo de su nivel.
            if (p.d > ancho + 2) h = Math.max(h, -3 + Mapa.suave(ancho + 2, ancho + 12, p.d) * 2);
            double fondo = -7.6 + 2.6 * vado, k = Mapa.suave(ancho - 2.5, ancho + 9 + Math.abs(h) * 0.5, p.d), llega = Mapa.suave(0, 40, p.hecho);
            return h + (Math.min(h, fondo + (h - fondo) * k) - h) * llega;
        }
        double hondo = 10 * Mapa.suave(4, 52, p.hecho) * Mapa.suave(4, 52, p.falta);
        // Paredes de roca, tumbadas a trechos para poder salir.
        double ancho = 4.6 + Mapa.ruido(x, z + 70, 33) * 1.8, pared = 2.6 + 15 * Mapa.suave(0.08, 0.42, Mapa.ruido(x + 5200, z, 48));
        return h - hondo * (1 - Mapa.suave(ancho, ancho + pared, p.d));
    }

    /** Dentro de un barranco: ahí no entra el agua. */
    static boolean seco(int x, int z) {
        Punto p = cerca(x, z);
        return p.d < 26 && !p.rio;
    }
}
