package com.hcuadrado428.purgatorio.mapa;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Random;

/**
 * Diseño de la arena. Es siempre el mismo, sin depender de la semilla del mundo: una plaza central,
 * cuatro biomas alrededor, ocho más por fuera, cuevas por debajo (ver {@link Cuevas}) y montañas en el borde.
 */
public final class Mapa {
    /** Se sube con cada cambio del diseño: los mundos con otro número regeneran la arena. */
    public static final int VERSION = 5;
    /** Lado de la zona segura inicial; más allá solo hay montaña. */
    public static final int LADO = 1600;
    static final int SUELO = 70, AGUA = 66, FONDO = -24;
    /** Separación mínima entre dos cofres del mapa. */
    static final int ENTRE_COFRES = 95;

    public enum Zona {
        BOSQUE(300, 8), CEMENTERIO(290, 98), CIUDAD(305, 186), HONGOS(290, 275),
        PANTANO(610, 20), ABISMO(600, 66), HIELO(620, 112), CRISTAL(600, 158), HUESOS(610, 203), DESIERTO(620, 248), CENIZA(600, 294), CARMESI(610, 337),
        CENTRO(0, 0);

        final int x, z;

        /** Como se escribe en los comandos y en las traducciones. */
        public String id() {
            return this == CENTRO ? "plaza" : this == CENIZA ? "volcan" : name().toLowerCase(java.util.Locale.ROOT);
        }

        Zona(int distancia, int grados) {
            x = (int) Math.round(Math.cos(Math.toRadians(grados)) * distancia);
            z = (int) Math.round(Math.sin(Math.toRadians(grados)) * distancia);
        }
    }

    enum Obra { RUINA, TORRE, MAUSOLEO, TUMBAS, SANTUARIO, COSTILLAS, CHOZA, CAMPAMENTO, GRAN_ARBOL, CATEDRAL, VOLCAN, CIUDADELA, ESQUELETO, ALDEA, PLAZA, MONUMENTO }

    record Sitio(Obra obra, int x, int z, int radio, int y) {}

    /** Zonas unidas por un camino. */
    private static final Zona[][] CAMINOS = {{Zona.CENTRO, Zona.BOSQUE}, {Zona.CENTRO, Zona.CEMENTERIO}, {Zona.CENTRO, Zona.CIUDAD}, {Zona.CENTRO, Zona.HONGOS},
            {Zona.BOSQUE, Zona.PANTANO}, {Zona.BOSQUE, Zona.CARMESI}, {Zona.CEMENTERIO, Zona.ABISMO}, {Zona.CEMENTERIO, Zona.HIELO},
            {Zona.CIUDAD, Zona.CRISTAL}, {Zona.CIUDAD, Zona.HUESOS}, {Zona.HONGOS, Zona.DESIERTO}, {Zona.HONGOS, Zona.CENIZA}};

    static final int LOMA_X = 526, LOMA_Z = 132;

    private static final SimplexNoise RUIDO = new SimplexNoise(RandomSource.create(66613L));
    private static final SimplexNoise RUIDO2 = new SimplexNoise(RandomSource.create(1321L));

    // La altura y la zona de cada columna se piden muchas veces: se calculan una y se recuerdan.
    private static final int LIMITE = 960;
    private static final short[] ALTURAS = new short[4 * LIMITE * LIMITE];
    private static final byte[] ZONAS = new byte[4 * LIMITE * LIMITE];
    private static List<Sitio> sitios;

    private Mapa() {}

    // ---------------------------------------------------------------- ruido

    static double ruido(double x, double z, double escala) {
        return RUIDO.getValue(x / escala, z / escala);
    }

    static double ruido3(double x, double y, double z, double escala) {
        return RUIDO2.getValue(x / escala, y / escala, z / escala);
    }

    static double suave(double a, double b, double t) {
        t = Math.max(0, Math.min(1, (t - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    static double azar(int x, int y, int z) {
        long h = x * 3129871L ^ z * 116129781L ^ y * 42317861L;
        h = h * h * 42317861L + h * 11L;
        h ^= h >>> 29;
        return ((h * 0x9E3779B97F4A7C15L) >>> 40) / (double) (1 << 24);
    }

    static Block elige(int x, int y, int z, Block... mezcla) {
        return mezcla.length == 1 ? mezcla[0] : mezcla[(int) (azar(x, y, z) * mezcla.length)];
    }

    /** Suelo de dos bloques: el principal y manchas grandes y limpias del otro, que cubren la parte indicada. */
    private static Block suelo(int x, int z, Block principal, Block mancha, double parte) {
        double v = ruido(x + 1300, z, 38) * 0.8 + RUIDO2.getValue(x / 11.0, z / 11.0) * 0.2;
        return v > 1 - parte * 2 ? mancha : principal;
    }

    // ---------------------------------------------------------------- biomas

    /** Distancia a cada zona, deformada para que las fronteras sean irregulares. */
    private static double[] distancias(double x, double z) {
        double dx = x + ruido(x + 900, z, 130) * 48 + ruido(x, z + 4000, 40) * 13, dz = z + ruido(x, z + 900, 130) * 48 + ruido(x + 4000, z, 40) * 13;
        double[] d = new double[13];
        for (int i = 0; i < 12; i++) {
            Zona q = Zona.values()[i];
            d[i] = Math.hypot(dx - q.x, dz - q.z);
        }
        // La plaza y sus alrededores ocupan un círculo pequeño, no una celda como las demás.
        d[12] = Math.hypot(x, z) + ruido(x, z, 40) * 10 + 55;
        return d;
    }

    public static Zona zona(int x, int z) {
        boolean dentro = x >= -LIMITE && x < LIMITE && z >= -LIMITE && z < LIMITE;
        int i = dentro ? (x + LIMITE) * 2 * LIMITE + z + LIMITE : 0;
        if (dentro && ZONAS[i] != 0) return Zona.values()[ZONAS[i] - 1];
        double[] d = distancias(x, z);
        int mejor = 0;
        for (int k = 1; k < 13; k++) if (d[k] < d[mejor]) mejor = k;
        if (dentro) ZONAS[i] = (byte) (mejor + 1);
        return Zona.values()[mejor];
    }

    static double lejos(Zona q, double x, double z) {
        return Math.hypot(x - q.x, z - q.z);
    }

    /** Distancia al gran edificio de una zona. El esqueleto es alargado: cuenta desde el lomo hasta la cabeza. */
    private static double distObra(Zona q, double x, double z) {
        return Math.hypot(x - q.x, z - (q == Zona.HUESOS ? Math.max(q.z - 46, Math.min(q.z, z)) : q.z));
    }

    /** Cuánto terreno llano pide el centro de cada zona. */
    private static int llano(Zona q) {
        return switch (q) {
            case CENTRO, CENIZA, ABISMO -> 0;
            case HONGOS, HIELO, CRISTAL, DESIERTO, CARMESI -> 9;
            default -> 26;
        };
    }

    /**
     * Forma del terreno de cada zona. Todas son suaves salvo donde el desnivel es parte de cómo se pelea allí:
     * sin crestas que serpenteen, que son las que hacen perderse.
     */
    private static double relieve(Zona q, double x, double z) {
        double enorme = ruido(x, z + 7000, 170), grande = ruido(x, z, 95), medio = ruido(x + 500, z, 38);
        return switch (q) {
            case BOSQUE -> 6 + enorme * 6 + grande * 4 + medio * 1.2;
            case CEMENTERIO -> 3 + enorme * 3 + grande * 2;
            case CIUDAD -> 1 + enorme * 1.5 * suave(110, 190, lejos(q, x, z)) + grande * 1.5 * suave(110, 190, lejos(q, x, z));
            case HONGOS -> 5 + enorme * 5 + grande * 3;
            // Islas y canales de dos bloques de fondo, con una loma seca para la entrada a las cuevas.
            case PANTANO -> -6 + suave(-0.2, 0.12, grande * 0.45 + medio * 0.55) * 5.6 + Math.max(0, enorme) * 1.5 + 14 * (1 - suave(12, 42, Math.hypot(x - LOMA_X, z - LOMA_Z)));
            case ABISMO -> 7 + enorme * 2 * suave(200, 260, lejos(q, x, z)) - 20 + gradas(x, z) - sima(x, z);
            case HIELO -> (6 + enorme * 5 + grande * 4) * suave(92, 160, lejos(q, x, z));
            case CRISTAL -> 3 + enorme * 4 + grande * 2;
            case HUESOS -> 6 + enorme * 3 + 5.5 * Math.sin((x * 0.55 + z * 0.83) / 13 + grande * 1.6);
            case DESIERTO -> 2 + medio * 1.2 + mesa(x, z);
            case CENIZA -> 3 + (3 + grande * 4 + enorme * 3) * suave(50, 120, lejos(q, x, z)) + volcan(x, z) + columnata(x, z) - 2 * (1 - suave(1.4, 3.4, rio(x, z)));
            case CARMESI -> 6 + enorme * 5 + grande * 4 - 3.4 * (1 - suave(3, 12, Math.abs(ruido(x, z + 5000, 75)) * 60));
            default -> 1.5 + grande * 2 + medio;
        };
    }

    // Gradas del Abismo: cinco escalones de cuatro bloques, el primero a este radio.
    static final int GRADA = 84, ENTRE_GRADAS = 30;

    static double distGradas(double x, double z) {
        return lejos(Zona.ABISMO, x, z) + ruido(x, z, 60) * 5;
    }

    /** Si en ese punto la grada n baja en rampa en vez de en muro. Hay seis por grada, al tresbolillo. */
    static boolean rampa(int n, double x, double z) {
        double a = Math.atan2(z - Zona.ABISMO.z, x - Zona.ABISMO.x) / (Math.PI / 3) + (n % 2) * 0.5, r = GRADA + n * ENTRE_GRADAS;
        return Math.abs(a - Math.rint(a)) * Math.PI / 3 * r < 6;
    }

    /** Una grada sí y otra no llevan otra piedra, para saber en cuál se está. */
    private static boolean gradaPar(int x, int z) {
        double n = (distGradas(x, z) - GRADA) / ENTRE_GRADAS;
        return n > 0 && n < 5 && (int) n % 2 == 0;
    }

    private static double gradas(double x, double z) {
        double d = distGradas(x, z), h = 0;
        for (int n = 0; n < 5; n++) {
            double r = GRADA + n * ENTRE_GRADAS;
            h += 4 * (rampa(n, x, z) ? suave(r - 8, r + 8, d) : suave(r - 0.6, r + 0.6, d));
        }
        return h;
    }

    /** Distancia al río de lava más cercano: tres que bajan del volcán, cortados cada poco por un paso firme. */
    static double rio(double x, double z) {
        double d = lejos(Zona.CENIZA, x, z);
        if (d < 68 || d > 214 || (d - 68) % 36 < 9) return 99;
        double a = Math.atan2(z - Zona.CENIZA.z, x - Zona.CENIZA.x) - Math.sin(d / 33) * 0.12, mejor = 99;
        for (int k = 0; k < 3; k++) {
            double b = a - 0.35 - k * Math.PI * 2 / 3;
            mejor = Math.min(mejor, Math.abs(Math.IEEEremainder(b, Math.PI * 2)) * d);
        }
        return mejor;
    }

    /** Corros de columnas de basalto de distinta altura, que hacen de parapeto. */
    private static double columnata(double x, double z) {
        if (lejos(Zona.CENIZA, x, z) < 88 || camino(x, z) < 9 || rio(x, z) < 6) return 0;
        double v = suave(0.42, 0.5, ruido(x + 2000, z, 30));
        int cx = (int) Math.floor(x / 3), cz = (int) Math.floor((z + (cx & 1) * 1.5) / 3);
        return v < 0.5 ? 0 : (int) (azar(cx, 21, cz) * 5);
    }

    /** Mesetas en dos alturas con paredes empinadas. */
    private static double mesa(double x, double z) {
        double v = ruido(x, z + 2500, 78) * 0.75 + ruido(x + 90, z, 27) * 0.25;
        // A trechos la pared se tumba en cuesta: por ahí se sube andando.
        double cuesta = 0.09 + 0.5 * suave(0.05, 0.3, ruido(x + 3000, z, 70));
        return suave(0.10, 0.10 + cuesta * 0.6, v) * 13 + suave(0.40, 0.40 + cuesta * 0.6, v) * 13;
    }

    /** Hondonada en el centro del Abismo por la que se baja a las cuevas. */
    private static double sima(double x, double z) {
        double d = lejos(Zona.ABISMO, x, z) + ruido(x, z, 24) * 5;
        return 20 * (1 - suave(8, 66, d));
    }

    private static double volcan(double x, double z) {
        double d = lejos(Zona.CENIZA, x, z) + ruido(x, z, 22) * 3;
        if (d > 62) return 0;
        return d > 17 ? (62 - d) * 0.86 : (62 - 17) * 0.86 - (17 - d) * 2.4;
    }

    /** Distancia al camino más cercano. */
    static double camino(double x, double z) {
        if (Math.hypot(x, z) < 24) return 999;
        double mejor = 999;
        for (int i = 0; i < CAMINOS.length; i++) {
            Zona a = CAMINOS[i][0], b = CAMINOS[i][1];
            double tx = b.x - a.x, tz = b.z - a.z, total = Math.hypot(tx, tz);
            tx /= total;
            tz /= total;
            double largo = (x - a.x) * tx + (z - a.z) * tz, lado = -(x - a.x) * tz + (z - a.z) * tx;
            double desde = a == Zona.CENTRO ? 20 : 46, hasta = total - (b == Zona.ABISMO ? 70 : llano(b) == 9 ? 24 : 14);
            if (largo < desde || largo > hasta || Math.abs(lado) > 60) continue;
            double curva = (13 * Math.sin(largo / 34 + i * 1.7) + 9 * Math.sin(largo / 71 + i)) * suave(desde, desde + 50, largo) * (1 - suave(hasta - 55, hasta - 8, largo));
            mejor = Math.min(mejor, Math.abs(lado - curva));
        }
        return mejor;
    }

    /** Altura del bloque superior del terreno, sin contar construcciones. */
    static int altura(int x, int z) {
        boolean dentro = x >= -LIMITE && x < LIMITE && z >= -LIMITE && z < LIMITE;
        int i = dentro ? (x + LIMITE) * 2 * LIMITE + z + LIMITE : 0;
        if (dentro && ALTURAS[i] != 0) return ALTURAS[i];
        int h = calcularAltura(x, z);
        if (dentro) ALTURAS[i] = (short) h;
        return h;
    }

    private static int calcularAltura(int x, int z) {
        double[] d = distancias(x, z);
        double cerca = 1e9, suma = 0, h = 0;
        for (double q : d) cerca = Math.min(cerca, q);
        for (int i = 0; i < 13; i++) {
            double p = 1 - (d[i] - cerca) / 46;
            if (p <= 0) continue;
            p *= p;
            h += relieve(Zona.values()[i], x, z) * p;
            suma += p;
        }
        h /= suma;
        h *= suave(28, 60, Math.hypot(x, z));
        for (Zona q : Zona.values()) {
            int r = llano(q);
            if (r == 0) continue;
            double plano = q == Zona.PANTANO ? -3 : 1;
            h = plano + (h - plano) * suave(r, r + (r == 9 ? 48 : 28), distObra(q, x, z));
        }
        double c = camino(x, z);
        // Sobre el volcán y en la sima el camino sigue la ladera en vez de cortarla.
        if (c < 14 && volcan(x, z) == 0 && lejos(Zona.ABISMO, x, z) > 225) {
            double liso = ruido(x, z, 95) * 2.5 + 1;
            h = liso + (h - liso) * suave(2.5, 14, c);
        }
        double borde = Math.pow(Math.pow(Math.abs(x), 6) + Math.pow(Math.abs(z), 6), 1 / 6.0) + ruido(x, z, 45) * 14, limite = LADO / 2.0 - 18;
        if (borde > limite) h += Math.min(95, (borde - limite) * 1.15 + Math.abs(ruido(x, z, 18)) * 9);
        return SUELO + (int) Math.round(h);
    }

    static int pendiente(int x, int z) {
        return Math.max(Math.abs(altura(x + 1, z) - altura(x - 1, z)), Math.abs(altura(x, z + 1) - altura(x, z - 1)));
    }

    // ---------------------------------------------------------------- dónde va cada cosa

    static synchronized List<Sitio> sitios() {
        if (sitios != null) return sitios;
        List<Sitio> l = new ArrayList<>();
        l.add(new Sitio(Obra.PLAZA, 0, 0, 32, SUELO));
        for (Zona q : Zona.values()) {
            Obra o = switch (q) {
                case BOSQUE -> Obra.GRAN_ARBOL;
                case CEMENTERIO -> Obra.CATEDRAL;
                case CIUDAD -> Obra.CIUDADELA;
                case PANTANO -> Obra.ALDEA;
                case HUESOS -> Obra.ESQUELETO;
                case CENIZA -> Obra.VOLCAN;
                case CENTRO, ABISMO -> null;
                default -> Obra.MONUMENTO;
            };
            if (o != null) l.add(new Sitio(o, q.x, q.z, o == Obra.MONUMENTO ? 20 : o == Obra.GRAN_ARBOL ? 34 : o == Obra.ESQUELETO ? 66 : o == Obra.VOLCAN ? 72 : 44, altura(q.x, q.z)));
        }
        // Construcciones pequeñas: pocas y muy separadas.
        int paso = 175;
        for (int i = -5; i <= 5; i++) {
            for (int j = -5; j <= 5; j++) {
                Random r = Lienzo.azar(i, j, 5);
                int x = i * paso + r.nextInt(90) - 45, z = j * paso + r.nextInt(90) - 45;
                Zona q = zona(x, z);
                if (r.nextInt(5) == 0 || Math.max(Math.abs(x), Math.abs(z)) > LADO / 2 - 60 || Math.hypot(x, z) < 110 || camino(x, z) < 14) continue;
                boolean libre = true;
                for (Zona k : Zona.values()) if (k != Zona.CENTRO && distObra(k, x, z) < (k == Zona.ABISMO || k == Zona.CENIZA ? 90 : 66)) libre = false;
                for (int a = -6; a <= 6; a += 6) for (int b = -6; b <= 6; b += 6) if (Math.abs(altura(x + a, z + b) - altura(x, z)) > 4) libre = false;
                if (!libre) continue;
                Obra[] o = switch (q) {
                    case BOSQUE, HONGOS -> new Obra[]{Obra.SANTUARIO, Obra.CAMPAMENTO, Obra.TORRE};
                    case CEMENTERIO -> new Obra[]{Obra.TUMBAS, Obra.TUMBAS, Obra.MAUSOLEO};
                    case CIUDAD -> new Obra[]{Obra.TORRE};
                    case HUESOS -> new Obra[]{Obra.COSTILLAS, Obra.COSTILLAS, Obra.CAMPAMENTO};
                    case PANTANO -> new Obra[]{Obra.CHOZA};
                    case ABISMO, CRISTAL, CARMESI -> new Obra[]{Obra.SANTUARIO};
                    default -> new Obra[]{Obra.CAMPAMENTO, Obra.TORRE};
                };
                Obra obra = o[r.nextInt(o.length)];
                l.add(new Sitio(altura(x, z) < AGUA ? Obra.CHOZA : obra, x, z, 14, Math.max(altura(x, z), AGUA + 1)));
            }
        }
        return sitios = List.copyOf(l);
    }

    static boolean cercaDeObra(int x, int z, int margen) {
        for (Sitio s : sitios()) if (Math.abs(s.x - x) < s.radio + margen && Math.abs(s.z - z) < s.radio + margen && Math.hypot(s.x - x, s.z - z) < s.radio + margen) return true;
        return false;
    }

    /** Se calcula una sola vez, al pedirla por primera vez desde cualquier hilo. */
    private static final class Repartidos {
        private static final int N = LADO / 2 - 40;
        private static final BitSet PISABLE = pisable(N);
        static final List<BlockPos> COFRES = repartir(new Random(4242), false);

        /** De todos los sitios posibles se quedan los que guardan la distancia con los ya elegidos. */
        static List<BlockPos> repartir(Random r, boolean azar) {
            List<BlockPos> l = new ArrayList<>();
            int n = N;
            BitSet pisable = PISABLE;
            List<Sitio> edificios = new ArrayList<>(sitios());
            if (azar) java.util.Collections.shuffle(edificios, r);
            for (Sitio s : edificios) {
                // Al azar, unos edificios tienen cofre en esta partida y otros no.
                if (azar && r.nextInt(5) < 2) continue;
                // Un edificio pequeño puede haber caído donde no se llega andando.
                if (s.radio == 14 && !pisable.get((s.x + 16 + n) * 2 * n + s.z + n) && !pisable.get((s.x - 16 + n) * 2 * n + s.z + n)) continue;
                Obras.cofres(s, (x, y, z) -> probar(l, new BlockPos(x, y, z)));
            }
            if (azar) for (int k = 0; k < 900; k++) {
                BlockPos p = Cuevas.sitioAlAzar(r);
                if (p != null) probar(l, p);
            } else for (BlockPos p : Cuevas.rincones()) probar(l, p);
            // En pleno campo, para que también compense explorar lejos de los edificios.
            for (int k = 0; k < 6000; k++) {
                int x = r.nextInt(2 * n) - n, z = r.nextInt(2 * n) - n, h = altura(x, z);
                if (!pisable.get((x + n) * 2 * n + z + n) || h < AGUA || pendiente(x, z) > 1 || camino(x, z) < 5 || cercaDeObra(x, z, 8) || Cuevas.cercaDeBoca(x, z, 5) || rio(x, z) < 6) continue;
                // Ni en la muralla del borde ni en lo alto de las mesas: sobre plano parecen accesibles y no lo son.
                if (azar && (h > 94 || Math.max(Math.abs(x), Math.abs(z)) > 735)) continue;
                probar(l, new BlockPos(x, h + 1, z));
            }
            return List.copyOf(l);
        }

        /** Columnas a las que se llega andando desde la plaza sin subir más de un bloque de golpe. */
        private static BitSet pisable(int n) {
            BitSet v = new BitSet(4 * n * n);
            ArrayDeque<int[]> cola = new ArrayDeque<>(List.of(new int[]{0, 40}));
            while (!cola.isEmpty()) {
                int[] p = cola.poll();
                int h = altura(p[0], p[1]);
                for (int k = 0; k < 4; k++) {
                    int x = p[0] + (k == 0 ? 1 : k == 1 ? -1 : 0), z = p[1] + (k == 2 ? 1 : k == 3 ? -1 : 0);
                    if (x < -n || x >= n || z < -n || z >= n || v.get((x + n) * 2 * n + z + n) || Math.abs(altura(x, z) - h) > 1) continue;
                    v.set((x + n) * 2 * n + z + n);
                    cola.add(new int[]{x, z});
                }
            }
            return v;
        }

        private static void probar(List<BlockPos> l, BlockPos p) {
            for (BlockPos q : l) {
                double dx = p.getX() - q.getX(), dy = (p.getY() - q.getY()) * 2, dz = p.getZ() - q.getZ();
                if (dx * dx + dy * dy + dz * dz < ENTRE_COFRES * ENTRE_COFRES) return;
            }
            l.add(p);
        }
    }

    /** Otro reparto con las mismas normas: ni juntos, ni donde no se llega. */
    public static List<BlockPos> cofresAlAzar(Random r) {
        return Repartidos.repartir(r, true);
    }

    /** Cofres pensados para el mapa. */
    public static List<BlockPos> cofres() {
        return Repartidos.COFRES;
    }

    /** Desde dónde se ve bien cada zona: a pie de calle, entre la plaza y su centro. */
    public static BlockPos mirador(Zona q) {
        double r = Math.hypot(q.x, q.z), k = q == Zona.CENTRO ? 0 : 1 - (llano(q) == 9 ? 46 : 78) / r;
        int x = (int) Math.round(q.x * k), z = q == Zona.CENTRO ? 16 : (int) Math.round(q.z * k);
        return new BlockPos(x, altura(x, z) + 1, z);
    }

    /** Lo que se mira desde el mirador. */
    public static BlockPos obra(Zona q) {
        return new BlockPos(q.x, 0, q.z);
    }

    /** Orilla despejada de la caverna que hay bajo una zona. */
    public static BlockPos cueva(Zona q) {
        return Cuevas.orilla(Cuevas.caverna(q));
    }

    /** A la entrada más cercana al camino de esa zona; {@code atras} son los bloques que faltan para pisar la rampa. */
    public static BlockPos entrada(Zona q, int atras) {
        Cuevas.Boca b = Cuevas.boca(q);
        int x = (int) Math.round(b.x() - b.dx() * atras), z = (int) Math.round(b.z() - b.dz() * atras);
        return new BlockPos(x, altura(x, z) + 1, z);
    }

    /** Bloque del suelo bajo el centro del arco de la plaza, donde se abre la puerta final. */
    public static BlockPos puerta() {
        return new BlockPos(0, SUELO + 3, 0);
    }

    /** Si ese punto del plano del arco, contado desde {@link #puerta()}, es hueco. */
    public static boolean huecoArco(int x, int y) {
        return y >= 1 && y <= 17 && Obras.arcoDentro(x, y) <= 1;
    }

    // ---------------------------------------------------------------- generar

    static void generar(Lienzo l) {
        boolean[] cueva = Cuevas.excavar(l.x0, l.z0);
        for (int x = l.x0; x < l.x0 + 16; x++) for (int z = l.z0; z < l.z0 + 16; z++) columna(l, x, z, cueva);
        Cuevas.decorar(l, cueva);
        for (Sitio s : sitios()) if (l.toca(s.x, s.z, s.radio + 10)) Obras.construir(l, s);
        Frentes.construir(l);
        Flora.sembrar(l);
        faroles(l);
        for (Cuevas.Boca b : Cuevas.bocas()) if (l.toca(b.x(), b.z(), 76)) Flora.boca(l, b);
        // Lo que haya crecido donde va un cofre.
        for (BlockPos p : cofres()) if (l.dentro(p.getX(), p.getZ())) l.caja(p.getX(), p.getY(), p.getZ(), p.getX(), p.getY() + 1, p.getZ(), Blocks.AIR);
    }

    private static final Block[] BANDAS = {Blocks.TERRACOTTA, Blocks.TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.TERRACOTTA, Blocks.RED_TERRACOTTA, Blocks.RED_TERRACOTTA,
            Blocks.TERRACOTTA, Blocks.BROWN_TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.TERRACOTTA, Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.TERRACOTTA, Blocks.RED_TERRACOTTA};

    static Block banda(int x, int y, int z) {
        return BANDAS[Math.floorMod(y + (int) Math.round(ruido(x, z, 90) * 2), BANDAS.length)];
    }

    /** Roca de cada bioma, con vetas anchas de otra. Es también la pared de sus cuevas. */
    static Block roca(Zona q, int x, int y, int z) {
        double a = azar(x, y, z);
        if (a < 0.0035) return Blocks.DEEPSLATE_IRON_ORE;
        if (a < 0.0095) return Blocks.DEEPSLATE_COAL_ORE;
        if (q == Zona.DESIERTO && y > 34) return banda(x, y, z);
        double v = ruido3(x, y * 1.6, z, 17);
        return switch (q) {
            case CENIZA -> v > 0.35 ? Blocks.SMOOTH_BASALT : v < -0.62 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE;
            case HUESOS -> v > 0.3 ? Blocks.DRIPSTONE_BLOCK : v < -0.5 ? Blocks.DIORITE : Blocks.CALCITE;
            case HIELO -> v > 0.1 ? Blocks.PACKED_ICE : v < -0.62 ? Blocks.BLUE_ICE : Blocks.DEEPSLATE;
            case CRISTAL -> v > 0.5 ? Blocks.AMETHYST_BLOCK : v > 0.22 ? Blocks.CALCITE : Blocks.SMOOTH_BASALT;
            case CARMESI -> v > 0.45 ? Blocks.NETHER_WART_BLOCK : v < -0.4 ? Blocks.BLACKSTONE : Blocks.NETHERRACK;
            case DESIERTO -> v > 0.2 ? Blocks.SMOOTH_RED_SANDSTONE : v < -0.4 ? Blocks.DRIPSTONE_BLOCK : Blocks.TERRACOTTA;
            case ABISMO -> v > 0.28 ? Blocks.SCULK : Blocks.DEEPSLATE;
            case PANTANO -> v > 0.35 ? Blocks.PACKED_MUD : v < -0.45 ? Blocks.CLAY : Blocks.DEEPSLATE;
            case BOSQUE -> v > 0.32 ? Blocks.MOSS_BLOCK : v < -0.45 ? Blocks.TUFF : Blocks.DEEPSLATE;
            case HONGOS -> v > 0.4 ? Blocks.ROOTED_DIRT : v < -0.4 ? Blocks.TUFF : Blocks.DEEPSLATE;
            case CIUDAD -> v > 0.35 ? Blocks.COBBLED_DEEPSLATE : v < -0.5 ? Blocks.TUFF : Blocks.DEEPSLATE;
            case CENTRO -> v > 0.4 ? Blocks.BLACKSTONE : Blocks.DEEPSLATE;
            default -> v > 0.4 ? Blocks.TUFF : Blocks.DEEPSLATE;
        };
    }

    private static void columna(Lienzo l, int x, int z, boolean[] cueva) {
        Zona zona = zona(x, z);
        int h = altura(x, z);
        l.pon(x, FONDO, z, Blocks.BEDROCK);
        for (int y = FONDO + 1; y <= h - 4; y++) if (y >= Cuevas.TECHO || !cueva[Cuevas.indice(x, y, z)]) l.pon(x, y, z, roca(zona, x, y, z));
        boolean montana = h > SUELO + 42 && volcan(x, z) == 0;
        double c = camino(x, z);
        int pendiente = pendiente(x, z);
        for (int y = h - 3; y <= h; y++) {
            if (y < Cuevas.TECHO && cueva[Cuevas.indice(x, y, z)]) continue;
            l.pon(x, y, z, piel(zona, x, y, z, y == h, montana, pendiente, c));
        }
        if (zona == Zona.PANTANO && !montana) for (int y = h + 1; y <= AGUA; y++) l.pon(x, y, z, Blocks.WATER);
        double v = lejos(Zona.CENIZA, x, z);
        if (v < 15) for (int y = h + 1; y <= nivelLava(); y++) l.pon(x, y, z, Blocks.LAVA);
        // La lava va hundida dos bloques: se ve venir y no se sale del cauce.
        if (zona == Zona.CENIZA && rio(x, z) < 1.4) {
            l.pon(x, h - 1, z, Blocks.MAGMA_BLOCK);
            l.pon(x, h, z, Blocks.LAVA);
            return;
        }
        if (montana || c < 4 || h < AGUA || (zona == Zona.CENIZA && v < 62) || (h < Cuevas.TECHO && cueva[Cuevas.indice(x, h, z)])) return;
        Flora.hierba(l, zona, x, h, z);
    }

    /** Los cuatro bloques de arriba. */
    private static Block piel(Zona zona, int x, int y, int z, boolean arriba, boolean montana, int pendiente, double c) {
        if (arriba && c < 2.3 && !montana) return switch (zona) {
            case HUESOS, CRISTAL -> Blocks.POLISHED_DIORITE;
            case PANTANO -> Blocks.PACKED_MUD;
            case CENIZA, CARMESI -> Blocks.POLISHED_BLACKSTONE_BRICKS;
            case DESIERTO -> Blocks.SMOOTH_RED_SANDSTONE;
            case HIELO -> Blocks.GRAVEL;
            case CIUDAD, CENTRO, ABISMO -> azar(x, y, z) < 0.15 ? Blocks.CRACKED_DEEPSLATE_TILES : Blocks.DEEPSLATE_TILES;
            default -> Blocks.DIRT_PATH;
        };
        switch (zona) {
            case DESIERTO:
                return pendiente >= 3 ? banda(x, y, z) : arriba ? suelo(x, z, Blocks.RED_SAND, Blocks.TERRACOTTA, 0.22) : Blocks.RED_SANDSTONE;
            case HIELO:
                // Nieve lisa: todo lo que sobresale es hielo azul o piedra, y así se distingue de lejos.
                return pendiente >= 5 || montana ? suelo(x, z, Blocks.STONE, Blocks.PACKED_ICE, 0.3) : Blocks.SNOW_BLOCK;
            case CENIZA:
                return pendiente >= 3 ? Blocks.SMOOTH_BASALT : suelo(x, z, Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, 0.3);
            case HUESOS:
                return montana || pendiente >= 4 ? Blocks.CALCITE : suelo(x, z, Blocks.CALCITE, Blocks.DIORITE, 0.2);
            case CRISTAL:
                return pendiente >= 4 || montana ? Blocks.SMOOTH_BASALT : suelo(x, z, Blocks.CALCITE, Blocks.TUFF, 0.12);
            case CARMESI:
                return pendiente >= 5 || montana ? suelo(x, z, Blocks.NETHERRACK, Blocks.BLACKSTONE, 0.25) : !arriba ? Blocks.NETHERRACK : suelo(x, z, Blocks.CRIMSON_NYLIUM, Blocks.NETHERRACK, 0.2);
            case ABISMO:
                // Piedra clara para que se vea a la gente; el sculk solo mancha los muros y las orillas.
                return pendiente >= 3 && !montana ? (azar(x, y, z) < 0.4 ? Blocks.SCULK : Blocks.POLISHED_DEEPSLATE) : montana ? Blocks.DEEPSLATE : suelo(x, z, gradaPar(x, z) ? Blocks.COBBLED_DEEPSLATE : Blocks.TUFF, Blocks.SCULK, 0.13);
            default:
        }
        if (montana || pendiente >= 5) return suelo(x, z, Blocks.DEEPSLATE, zona == Zona.BOSQUE ? Blocks.MOSS_BLOCK : Blocks.TUFF, 0.25);
        return switch (zona) {
            case BOSQUE -> !arriba ? Blocks.DIRT : suelo(x, z, Blocks.PODZOL, Blocks.MOSS_BLOCK, 0.3);
            case CEMENTERIO -> !arriba ? Blocks.DIRT : suelo(x, z, Blocks.GRASS_BLOCK, Blocks.PODZOL, 0.18);
            case CIUDAD -> !arriba ? Blocks.DIRT : Frentes.calle(x, z) ? elige(x, y, z, Blocks.COBBLED_DEEPSLATE, Blocks.DEEPSLATE_TILES, Blocks.GRAVEL) : suelo(x, z, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, 0.35);
            case HONGOS -> !arriba ? Blocks.DIRT : suelo(x, z, Blocks.MYCELIUM, Blocks.PODZOL, 0.15);
            case PANTANO -> arriba && y > AGUA ? suelo(x, z, Blocks.MUD, Blocks.MOSS_BLOCK, 0.45) : Blocks.MUD;
            default -> Blocks.SOUL_SOIL;
        };
    }

    static int nivelLava() {
        return altura(Zona.CENIZA.x, Zona.CENIZA.z) + 5;
    }

    /** Farolillos de alma junto a los caminos, para orientarse de noche. */
    private static void faroles(Lienzo l) {
        for (int x = l.x0; x < l.x0 + 16; x++) {
            for (int z = l.z0; z < l.z0 + 16; z++) {
                if (azar(x, 3, z) > 0.008) continue;
                double c = camino(x, z);
                if (c < 3.6 || c > 4.8 || cercaDeObra(x, z, 0) || Cuevas.cercaDeBoca(x, z, 2)) continue;
                int h = altura(x, z);
                if (h < AGUA) continue;
                l.pon(x, h + 1, z, Blocks.POLISHED_BLACKSTONE_WALL);
                l.pon(x, h + 2, z, Blocks.DARK_OAK_FENCE);
                l.pon(x, h + 3, z, Blocks.SOUL_LANTERN);
            }
        }
    }
}
