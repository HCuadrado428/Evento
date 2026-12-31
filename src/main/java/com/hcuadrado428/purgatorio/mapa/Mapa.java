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
 * cuatro biomas alrededor, ocho más por fuera, dos pisos de cuevas (ver {@link Cuevas}) y montañas en el borde.
 * Dentro de cada bioma hay cuatro {@link Parajes}, y entre ellos corren los {@link Cauces}.
 */
public final class Mapa {
    /** Se sube con cada cambio del diseño: los mundos con otro número regeneran la arena. */
    public static final int VERSION = 10;
    /** Lado de la zona segura inicial; más allá solo hay montaña. */
    public static final int LADO = 1600;
    static final int SUELO = 70, AGUA = 66, FONDO = -92;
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

    enum Obra { RUINA, TORRE, MAUSOLEO, TUMBAS, SANTUARIO, COSTILLAS, CHOZA, CAMPAMENTO, GRAN_ARBOL, CATEDRAL, VOLCAN, CIUDADELA, ESQUELETO, ALDEA, PLAZA, MONUMENTO, HITO }

    record Sitio(Obra obra, int x, int z, int radio, int y) {}

    /** Zonas unidas por un camino: cuatro radios, un anillo por dentro, ocho más hacia fuera y otro anillo por el borde. */
    private static final Zona[][] CAMINOS = {{Zona.CENTRO, Zona.BOSQUE}, {Zona.CENTRO, Zona.CEMENTERIO}, {Zona.CENTRO, Zona.CIUDAD}, {Zona.CENTRO, Zona.HONGOS},
            {Zona.BOSQUE, Zona.CEMENTERIO}, {Zona.CEMENTERIO, Zona.CIUDAD}, {Zona.CIUDAD, Zona.HONGOS}, {Zona.HONGOS, Zona.BOSQUE},
            {Zona.BOSQUE, Zona.PANTANO}, {Zona.BOSQUE, Zona.CARMESI}, {Zona.CEMENTERIO, Zona.ABISMO}, {Zona.CEMENTERIO, Zona.HIELO},
            {Zona.CIUDAD, Zona.CRISTAL}, {Zona.CIUDAD, Zona.HUESOS}, {Zona.HONGOS, Zona.DESIERTO}, {Zona.HONGOS, Zona.CENIZA},
            {Zona.PANTANO, Zona.ABISMO}, {Zona.ABISMO, Zona.HIELO}, {Zona.HIELO, Zona.CRISTAL}, {Zona.CRISTAL, Zona.HUESOS},
            {Zona.HUESOS, Zona.DESIERTO}, {Zona.DESIERTO, Zona.CENIZA}, {Zona.CENIZA, Zona.CARMESI}, {Zona.CARMESI, Zona.PANTANO}};

    /** Radio de la glorieta que rodea el centro de cada zona, donde se juntan sus caminos. */
    private static int glorieta(Zona q) {
        return switch (q) {
            case CENTRO -> 31;
            case BOSQUE -> 40;
            case CEMENTERIO, PANTANO -> 52;
            case CIUDAD -> 50;
            case HUESOS -> 74;
            case CENIZA -> 73;
            case ABISMO -> 212;
            default -> 32;
        };
    }

    static final int LOMA_X = 526, LOMA_Z = 132;

    private static final SimplexNoise RUIDO = new SimplexNoise(RandomSource.create(66613L));
    private static final SimplexNoise RUIDO2 = new SimplexNoise(RandomSource.create(1321L));

    // La altura y la zona de cada columna se piden muchas veces: se calculan una y se recuerdan.
    private static final int LIMITE = 960;
    private static final short[] ALTURAS = new short[4 * LIMITE * LIMITE];
    private static final byte[] ZONAS = new byte[4 * LIMITE * LIMITE], MEZCLAS = new byte[4 * LIMITE * LIMITE];
    private static final short[] SENDAS = new short[4 * LIMITE * LIMITE];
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

    /** La zona de la que toma el suelo y las plantas: cerca de una frontera se cuelan manchas de la vecina. */
    static Zona mezcla(int x, int z) {
        boolean dentro = x >= -LIMITE && x < LIMITE && z >= -LIMITE && z < LIMITE;
        int i = dentro ? (x + LIMITE) * 2 * LIMITE + z + LIMITE : 0;
        if (dentro && MEZCLAS[i] != 0) return Zona.values()[MEZCLAS[i] - 1];
        double[] d = distancias(x, z);
        double cerca = 1e9;
        for (double v : d) cerca = Math.min(cerca, v);
        int mejor = 0;
        double menor = 1e9;
        for (int k = 0; k < 13; k++) {
            if (d[k] > cerca + 46) continue;
            double v = d[k] + ruido(x + k * 977, z, 19) * 15 + ruido(x, z + k * 977, 6) * 7;
            if (v < menor) {
                menor = v;
                mejor = k;
            }
        }
        if (dentro) MEZCLAS[i] = (byte) (mejor + 1);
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

    // Cráter del Abismo: cuatro escalones de contorno irregular, el primero a este radio.
    static final int GRADA = 66, ENTRE_GRADAS = 31;

    static double distCrater(double x, double z) {
        return lejos(Zona.ABISMO, x, z) + ruido(x, z, 74) * 21 + ruido(x, z, 27) * 7;
    }

    /** A trechos el escalón se tumba en cuesta: por ahí se baja y se sube andando. */
    private static double cuestaCrater(int n, double x, double z) {
        double a = Math.atan2(z - Zona.ABISMO.z, x - Zona.ABISMO.x);
        return suave(0.1, 0.5, Math.sin(a * 3 + n * 2.1 + ruido(x, z + n * 500, 80) * 0.8));
    }

    private static double crater(double x, double z) {
        double d = distCrater(x, z), h = -24;
        if (d > 230) return 0;
        for (int n = 0; n < 4; n++) {
            double r = GRADA + n * ENTRE_GRADAS, w = 0.8 + 10 * cuestaCrater(n, x, z);
            h += 6 * suave(r - w, r + w, d);
        }
        return h;
    }

    /** Distancia al río de lava más cercano: tres que bajan del volcán, cortados cada poco por un paso firme. */
    static double rio(double x, double z) {
        double d = lejos(Zona.CENIZA, x, z);
        if (d < 68 || d > 214 || (d - 68) % 36 < 9 || camino(x, z) < 5 || Cauces.cerca(x, z).d() < 26) return 99;
        double a = Math.atan2(z - Zona.CENIZA.z, x - Zona.CENIZA.x) - Math.sin(d / 33) * 0.12, mejor = 99;
        for (int k = 0; k < 3; k++) {
            double b = a - 0.35 - k * Math.PI * 2 / 3;
            mejor = Math.min(mejor, Math.abs(Math.IEEEremainder(b, Math.PI * 2)) * d);
        }
        return mejor;
    }

    /** Corros de columnas de basalto de distinta altura, que hacen de parapeto. */
    static double columnata(double x, double z) {
        if (lejos(Zona.CENIZA, x, z) < 88 || camino(x, z) < 9 || rio(x, z) < 6) return 0;
        double v = suave(0.24, 0.32, ruido(x + 2000, z, 30));
        int cx = (int) Math.floor(x / 3), cz = (int) Math.floor((z + (cx & 1) * 1.5) / 3);
        return v < 0.5 ? 0 : (int) (azar(cx, 21, cz) * 5);
    }

    /** Mesetas en dos alturas con paredes empinadas. */
    static double mesa(double x, double z) {
        double v = ruido(x, z + 2500, 78) * 0.75 + ruido(x + 90, z, 27) * 0.25;
        // A trechos la pared se tumba en cuesta: por ahí se sube andando.
        double cuesta = 0.09 + 0.5 * suave(0.05, 0.3, ruido(x + 3000, z, 70));
        return suave(0.10, 0.10 + cuesta * 0.6, v) * 13 + suave(0.40, 0.40 + cuesta * 0.6, v) * 13;
    }

    /** Hondonada en el centro del Abismo por la que se baja a las cuevas. */
    private static double sima(double x, double z) {
        double d = lejos(Zona.ABISMO, x, z) + ruido(x, z, 24) * 5;
        return 17 * (1 - suave(8, 60, d));
    }

    private static double volcan(double x, double z) {
        double d = lejos(Zona.CENIZA, x, z) + ruido(x, z, 22) * 3;
        if (d > 62) return 0;
        return d > 17 ? (62 - d) * 0.86 : (62 - 17) * 0.86 - (17 - d) * 2.4;
    }

    /** Distancia al camino más cercano. */
    static double camino(double x, double z) {
        int px = (int) Math.floor(x), pz = (int) Math.floor(z);
        if (px < -LIMITE || px >= LIMITE || pz < -LIMITE || pz >= LIMITE) return 999;
        int i = (px + LIMITE) * 2 * LIMITE + pz + LIMITE;
        if (SENDAS[i] == 0) SENDAS[i] = (short) (Math.round(Math.min(120, calcularCamino(px, pz)) * 100) + 1);
        double d = (SENDAS[i] - 1) / 100.0;
        return d >= 120 ? 999 : d;
    }

    private static double calcularCamino(double x, double z) {
        if (Math.hypot(x, z) < 24) return 999;
        double mejor = 999;
        for (Zona q : Zona.values()) {
            double d = distObra(q, x, z);
            if (d < 280) mejor = Math.min(mejor, Math.abs(d - glorieta(q) - (q == Zona.CENTRO ? 0 : ruido(x + 60, z, 40) * (q == Zona.CENIZA ? 1.5 : q == Zona.CENTRO ? 0 : 5) - ruido(x, z + 60, 90) * (q == Zona.ABISMO ? 26 : q == Zona.CENIZA ? 0 : 9))));
        }
        for (int i = 0; i < CAMINOS.length; i++) {
            Zona a = CAMINOS[i][0], b = CAMINOS[i][1];
            double tx = b.x - a.x, tz = b.z - a.z, total = Math.hypot(tx, tz);
            tx /= total;
            tz /= total;
            double largo = (x - a.x) * tx + (z - a.z) * tz, lado = -(x - a.x) * tz + (z - a.z) * tx;
            double desde = glorieta(a), hasta = total - glorieta(b);
            if (largo < desde || largo > hasta || Math.abs(lado) > 90) continue;
            double curva = (13 * Math.sin(largo / 34 + i * 1.7) + 11 * Math.sin(largo / 71 + i) + ruido(largo, i * 90, 60) * 12) * suave(desde, desde + 50, largo) * (1 - suave(hasta - 50, hasta, largo));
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
        double h = Hito.asentar(Cauces.abrir(previa(x, z), x, z), x, z);
        double borde = Math.pow(Math.pow(Math.abs(x), 6) + Math.pow(Math.abs(z), 6), 1 / 6.0) + ruido(x, z, 45) * 14, limite = LADO / 2.0 - 18;
        if (borde > limite) h += Math.min(95, (borde - limite) * 1.15 + Math.abs(ruido(x, z, 18)) * 9);
        return SUELO + (int) Math.round(h);
    }

    /** El terreno antes de que lo corten ríos y barrancos: es también la altura de los puentes. */
    static double previa(int x, int z) {
        double[] d = distancias(x, z);
        double cerca = 1e9, suma = 0, h = 0;
        for (double q : d) cerca = Math.min(cerca, q);
        for (int i = 0; i < 13; i++) {
            double p = 1 - (d[i] - cerca) / 46;
            if (p <= 0) continue;
            p *= p;
            Zona q = Zona.values()[i];
            double v = Parajes.relieve(q, x, z);
            if (q == Zona.CENIZA) v = v * suave(50, 110, lejos(q, x, z)) + volcan(x, z) - 2 * (1 - suave(1.4, 3.4, rio(x, z)));
            if (q == Zona.ABISMO) v = 7 + (v - 7) * suave(170, 225, lejos(q, x, z)) + crater(x, z) - sima(x, z);
            h += v * p;
            suma += p;
        }
        h /= suma;
        h *= suave(28, 60, Math.hypot(x, z));
        for (Zona q : Zona.values()) {
            int r = llano(q);
            if (r == 0) continue;
            double plano = q == Zona.PANTANO ? -3 : 1;
            h = plano + (h - plano) * suave(r, r + (r == 9 ? 36 : 28), distObra(q, x, z));
        }
        double c = camino(x, z);
        // Sobre el volcán y en el cráter el camino sigue la ladera en vez de cortarla.
        if (c < 20 && volcan(x, z) == 0 && lejos(Zona.ABISMO, x, z) > 200) {
            double liso = 1.5 + ruido(x, z + 7000, 170) * 3 + ruido(x, z, 95) * 2.5;
            h = liso + (h - liso) * suave(3, 20, c);
        }
        return h;
    }

    /** Donde el terreno queda por debajo del nivel del agua hay agua, salvo en los sitios secos por naturaleza. */
    static boolean mojado(int x, int z) {
        return altura(x, z) < AGUA && lejos(Zona.ABISMO, x, z) > 235 && volcan(x, z) == 0 && !Cauces.seco(x, z);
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
        for (Hito q : Hito.values()) l.add(new Sitio(Obra.HITO, q.x, q.z, q.radio, altura(q.x, q.z)));
        int paso = 205;
        for (int i = -4; i <= 4; i++) {
            for (int j = -4; j <= 4; j++) {
                Random r = Lienzo.azar(i, j, 5);
                int x = i * paso + r.nextInt(90) - 45, z = j * paso + r.nextInt(90) - 45;
                Zona q = zona(x, z);
                if (r.nextInt(5) == 0 || Math.max(Math.abs(x), Math.abs(z)) > LADO / 2 - 60 || Math.hypot(x, z) < 110 || camino(x, z) < 18) continue;
                boolean libre = true;
                for (Zona k : Zona.values()) if (k != Zona.CENTRO && distObra(k, x, z) < (k == Zona.ABISMO || k == Zona.CENIZA ? 90 : 66)) libre = false;
                for (int a = -6; a <= 6; a += 6) for (int b = -6; b <= 6; b += 6) if (Math.abs(altura(x + a, z + b) - altura(x, z)) > 4) libre = false;
                for (Hito k : Hito.values()) if (Math.hypot(k.x - x, k.z - z) < k.radio + 45) libre = false;
                if (Cauces.cerca(x, z).d() < 32 || altura(x, z) < AGUA && q != Zona.PANTANO) libre = false;
                if (!libre) continue;
                Obra[] o = switch (q) {
                    case BOSQUE, HONGOS -> new Obra[]{Obra.SANTUARIO, Obra.CAMPAMENTO, Obra.TORRE};
                    case CEMENTERIO -> new Obra[]{Obra.TUMBAS, Obra.TUMBAS, Obra.MAUSOLEO};
                    case CIUDAD -> new Obra[]{Obra.TORRE, Obra.CAMPAMENTO};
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
        static final List<BlockPos> COFRES = todos();

        private static List<BlockPos> todos() {
            List<BlockPos> l = new ArrayList<>(repartir(new Random(4242), false));
            l.addAll(Nivel0.cofres(new Random(4242)));
            return List.copyOf(l);
        }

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
                if (!pisable.get((x + n) * 2 * n + z + n) || h < AGUA || pendiente(x, z) > 1 || camino(x, z) < 5 || mojado(x, z) || cercaDeObra(x, z, 8) || Cuevas.cercaDeBoca(x, z, 5) || rio(x, z) < 6) continue;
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

    /** Los sitios de los cofres tardan segundos en calcularse. Mejor antes, en su hilo, que parando el servidor a mitad de partida. */
    public static void adelantar() {
        Thread t = new Thread(() -> com.mojang.logging.LogUtils.getLogger().info("Purgatorio: {} sitios de cofres calculados", Repartidos.COFRES.size()), "Purgatorio-mapa");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    /** Otro reparto con las mismas normas: ni juntos, ni donde no se llega. */
    public static List<BlockPos> cofresAlAzar(Random r) {
        List<BlockPos> l = new ArrayList<>(Repartidos.repartir(r, true));
        l.addAll(Nivel0.cofres(r));
        return l;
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

    /** Orilla despejada de la caverna más cercana al centro de una zona. */
    public static BlockPos cueva(Zona q) {
        return Cuevas.orilla(Cuevas.caverna(q));
    }

    /** Biomas subterráneos, como se escriben en los comandos. */
    public static List<String> grutas() {
        return java.util.Arrays.stream(Grutas.Gruta.values()).map(Grutas.Gruta::id).toList();
    }

    /** Orilla de la primera caverna de ese bioma. */
    public static BlockPos gruta(String id) {
        return Cuevas.orilla(Cuevas.caverna(Grutas.Gruta.valueOf(id.toUpperCase(java.util.Locale.ROOT))));
    }

    /** Bioma subterráneo de un punto, o -1 si está cerca de la superficie. Los de las backrooms, uno por piso, van detrás de todos. */
    static int bajoTierra(int x, int y, int z) {
        if (Nivel0.dentro(y)) return Grutas.Gruta.values().length + (Nivel0.abajo(y) ? 1 : 0);
        return y > 44 || y > altura(x, z) - 10 ? -1 : Cuevas.gruta(x, y, z).ordinal();
    }

    // Cavernas, por número, para quien las puebla.

    public static int cuantasCavernas() {
        return Cuevas.cavernas().size();
    }

    public static String tipoCaverna(int i) {
        return Cuevas.cavernas().get(i).tipo().id();
    }

    public static boolean cercaDeCaverna(int i, double x, double y, double z, double margen) {
        Cuevas.Caverna c = Cuevas.cavernas().get(i);
        return Math.hypot(c.x() - x, c.z() - z) < c.radio() + margen && y > c.y() - 24 && y < c.y() + c.alto() + 24;
    }

    /** Un punto cualquiera del suelo, o del agua o la lava si se pide, o null si no ha caído en buen sitio. */
    public static BlockPos sitioEnCaverna(int i, Random r, Block liquido) {
        Cuevas.Caverna c = Cuevas.cavernas().get(i);
        double a = r.nextDouble() * Math.PI * 2, n = Math.sqrt(r.nextDouble()) * c.radio();
        int x = (int) (c.x() + Math.cos(a) * n), z = (int) (c.z() + Math.sin(a) * n);
        double d = c.d(x, z);
        int s = c.suelo(x, z, d);
        if (d > 0.84 || Cuevas.cercaDePozo(x, z, 7)) return null;
        if (liquido != null) return c.liquido() == liquido && s < c.y() - 3 ? new BlockPos(x, c.y() - (liquido == Blocks.LAVA ? 1 : 2), z) : null;
        return c.liquido() != null && s < c.y() - 1 ? null : new BlockPos(x, s + 1, z);
    }

    /** Bajo tierra de verdad: con techo de roca encima. Dentro del cono del volcán no cuenta. */
    public static boolean bajoTecho(int x, int y, int z) {
        return y < altura(x, z) - 6 && (y < 58 || lejos(Zona.CENIZA, x, z) > 66);
    }

    /** La boca de cueva más cercana en línea recta. */
    public static BlockPos salidaCercana(int x, int z) {
        BlockPos mejor = BlockPos.ZERO;
        double d = 1e9;
        for (BlockPos p : Cuevas.entradas()) if (Math.hypot(p.getX() - x, p.getZ() - z) < d) {
            d = Math.hypot(p.getX() - x, p.getZ() - z);
            mejor = p;
        }
        return mejor;
    }

    // Todos los lugares con nombre de la superficie: el centro de cada bioma y los hitos.

    public static List<String> lugares() {
        List<String> l = new ArrayList<>();
        for (Zona q : Zona.values()) l.add(q.id());
        l.addAll(hitos());
        return l;
    }

    public static BlockPos centro(String lugar) {
        for (Zona q : Zona.values()) if (q.id().equals(lugar)) return new BlockPos(q.x, altura(q.x, q.z), q.z);
        return hito(lugar);
    }

    /** A qué distancia del centro empieza el suelo libre de un lugar: el volcán tiene lava en medio. */
    public static int hueco(String lugar) {
        return lugar.equals("volcan") ? 66 : lugar.equals("plaza") ? 14 : 7;
    }

    /** Altura a la que se está de pie en el terreno, sin contar construcciones. */
    public static int pie(int x, int z) {
        return altura(x, z) + 1;
    }

    /** Lugares con nombre de la superficie, para los comandos: los hitos. */
    public static List<String> hitos() {
        return java.util.Arrays.stream(Hito.values()).map(Hito::id).toList();
    }

    public static BlockPos hito(String id) {
        Hito q = Hito.valueOf(id.toUpperCase(java.util.Locale.ROOT));
        return new BlockPos(q.x, altura(q.x, q.z), q.z);
    }

    /** Un punto a pie de un hito, por el lado que mira a la plaza. */
    public static BlockPos junto(String id) {
        BlockPos p = hito(id);
        double r = Math.hypot(p.getX(), p.getZ()), k = 1 - (Hito.valueOf(id.toUpperCase(java.util.Locale.ROOT)).radio + 9) / r;
        int x = (int) Math.round(p.getX() * k), z = (int) Math.round(p.getZ() * k);
        return new BlockPos(x, Math.max(AGUA, altura(x, z)) + 1, z);
    }

    /** Clave del lugar con nombre en el que está ese punto, o {@code null}. */
    public static String lugar(int x, int y, int z) {
        if (Math.max(Math.abs(x), Math.abs(z)) > LADO / 2) return null;
        if (y < altura(x, z) - 8) {
            Cuevas.Caverna c = Cuevas.dentro(x, y, z);
            return c == null ? null : "purgatorio.cueva." + c.tipo().id();
        }
        for (Hito q : Hito.values()) if (Math.hypot(q.x - x, q.z - z) < q.radio + 8) return "purgatorio.lugar." + q.id();
        for (Zona q : Zona.values()) if (distObra(q, x, z) < (q == Zona.CENIZA ? 66 : q == Zona.ABISMO ? 70 : q == Zona.HUESOS ? 34 : llano(q) == 9 ? 24 : 34)) return "purgatorio.lugar." + q.id();
        return null;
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
        puentes(l);
        faroles(l);
        for (Cuevas.Boca b : Cuevas.bocas()) if (l.toca(b.x(), b.z(), 76)) Flora.boca(l, b);
        // Lo que haya crecido donde va un cofre.
        for (BlockPos p : cofres()) if (l.dentro(p.getX(), p.getZ())) l.caja(p.getX(), p.getY(), p.getZ(), p.getX(), p.getY() + 1, p.getZ(), Blocks.AIR);
        Nivel0.trampa(l);
        Nivel0.generar(l);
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
        Zona zona = zona(x, z), mancha = mezcla(x, z);
        Parajes.Paraje paraje = mancha == zona ? Parajes.de(x, z) : Parajes.de(mancha, x, z);
        int h = altura(x, z), hondo = 40 + (int) Math.round(ruido(x + 3300, z, 28) * 5);
        l.pon(x, FONDO, z, Blocks.BEDROCK);
        for (int y = FONDO + 1; y <= h - 4; y++) if (y >= Cuevas.TECHO || !cueva[Cuevas.indice(x, y, z)]) l.pon(x, y, z, y > hondo ? roca(zona, x, y, z) : Grutas.roca(Cuevas.gruta(x, y, z), x, y, z));
        boolean montana = h > SUELO + 42 && volcan(x, z) == 0;
        double c = camino(x, z);
        int pendiente = pendiente(x, z);
        boolean agua = mojado(x, z), cauce = agua && Cauces.cerca(x, z).rio() && zona != Zona.PANTANO;
        for (int y = h - 3; y <= h; y++) {
            if (y < Cuevas.TECHO && cueva[Cuevas.indice(x, y, z)]) continue;
            l.pon(x, y, z, cauce ? suelo(x, z, Blocks.GRAVEL, Blocks.CLAY, 0.25) : piel(mancha, paraje, x, y, z, y == h, montana, pendiente, h < AGUA ? 99 : c));
        }
        if (agua) for (int y = h + 1; y <= AGUA; y++) l.pon(x, y, z, y == AGUA && mancha == Zona.HIELO ? Blocks.ICE : Blocks.WATER);
        double v = lejos(Zona.CENIZA, x, z);
        if (v < 15) for (int y = h + 1; y <= nivelLava(); y++) l.pon(x, y, z, Blocks.LAVA);
        // La lava va hundida dos bloques: se ve venir y no se sale del cauce.
        if (zona == Zona.CENIZA && rio(x, z) < 1.4) {
            l.pon(x, h - 1, z, Blocks.MAGMA_BLOCK);
            // Si al lado el suelo es más bajo se derramaría: ahí la corteza ya se ha enfriado.
            boolean cerrada = Math.min(Math.min(altura(x - 1, z), altura(x + 1, z)), Math.min(altura(x, z - 1), altura(x, z + 1))) >= h;
            l.pon(x, h, z, cerrada ? Blocks.LAVA : Blocks.MAGMA_BLOCK);
            return;
        }
        if (montana || c < 4 || h < AGUA || (zona == Zona.CENIZA && v < 62) || (h < Cuevas.TECHO && cueva[Cuevas.indice(x, h, z)])) return;
        Flora.hierba(l, mancha, paraje, x, h, z);
    }

    /** Los cuatro bloques de arriba. */
    private static Block piel(Zona zona, Parajes.Paraje paraje, int x, int y, int z, boolean arriba, boolean montana, int pendiente, double c) {
        // El camino se deshilacha por los bordes en vez de acabar en línea.
        if (arriba && c < 1.7 + azar(x, 61, z) * 1.3 && !montana) return switch (zona) {
            case HUESOS, CRISTAL -> Blocks.POLISHED_DIORITE;
            case PANTANO -> Blocks.PACKED_MUD;
            case CENIZA, CARMESI -> Blocks.POLISHED_BLACKSTONE_BRICKS;
            case DESIERTO -> Blocks.SMOOTH_RED_SANDSTONE;
            case HIELO -> Blocks.GRAVEL;
            case CIUDAD, CENTRO, ABISMO -> azar(x, y, z) < 0.15 ? Blocks.CRACKED_DEEPSLATE_TILES : Blocks.DEEPSLATE_TILES;
            default -> Blocks.DIRT_PATH;
        };
        if (zona == Zona.ABISMO && arriba && !montana && pendiente < 3 && veta(x, z)) return azar(x, 5, z) < 0.04 ? Blocks.SCULK_CATALYST : Blocks.SCULK;
        Block[] propio = Parajes.suelo(paraje);
        if (montana || pendiente >= 4) return pared(zona, x, y, z);
        if (zona == Zona.CIUDAD && arriba && Frentes.calle(x, z)) return elige(x, y, z, Blocks.COBBLED_DEEPSLATE, Blocks.DEEPSLATE_TILES, Blocks.GRAVEL);
        if (propio != null && zona != Zona.CENIZA && zona != Zona.ABISMO || propio != null && pendiente < 3) {
            Block b = suelo(x, z, propio[0], propio[1], Parajes.manchas(paraje));
            return arriba ? b : debajo(zona, b);
        }
        return switch (zona) {
            case DESIERTO -> pendiente >= 3 ? banda(x, y, z) : arriba ? suelo(x, z, Blocks.RED_SAND, Blocks.TERRACOTTA, 0.22) : Blocks.RED_SANDSTONE;
            case HIELO -> Blocks.SNOW_BLOCK;
            case CENIZA -> pendiente >= 3 ? Blocks.SMOOTH_BASALT : suelo(x, z, Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, 0.3);
            case HUESOS -> suelo(x, z, Blocks.CALCITE, Blocks.DIORITE, 0.2);
            case CRISTAL -> suelo(x, z, Blocks.CALCITE, Blocks.TUFF, 0.12);
            case CARMESI -> !arriba ? Blocks.NETHERRACK : suelo(x, z, Blocks.CRIMSON_NYLIUM, Blocks.NETHERRACK, 0.2);
            // Piedra clara para que se vea a la gente; el sculk solo mancha los muros y las orillas.
            case ABISMO -> pendiente >= 3 ? pared(zona, x, y, z) : suelo(x, z, ruido(x, z + 9000, 50) > 0 ? Blocks.COBBLED_DEEPSLATE : Blocks.TUFF, Blocks.SCULK, 0.13);
            case BOSQUE -> !arriba ? Blocks.DIRT : suelo(x, z, Blocks.PODZOL, Blocks.MOSS_BLOCK, 0.3);
            case CEMENTERIO -> !arriba ? Blocks.DIRT : suelo(x, z, Blocks.GRASS_BLOCK, Blocks.PODZOL, 0.18);
            case CIUDAD -> !arriba ? Blocks.DIRT : suelo(x, z, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, 0.35);
            case HONGOS -> !arriba ? Blocks.DIRT : suelo(x, z, Blocks.MYCELIUM, Blocks.PODZOL, 0.15);
            case PANTANO -> arriba && y > AGUA ? suelo(x, z, Blocks.MUD, Blocks.MOSS_BLOCK, 0.45) : Blocks.MUD;
            default -> Blocks.SOUL_SOIL;
        };
    }

    /** Grietas de sculk que cruzan el suelo del Abismo. */
    private static boolean veta(int x, int z) {
        return Math.abs(ruido(x, z + 700, 44)) < 0.03 + ruido(x + 700, z, 20) * 0.03;
    }

    /** Lo que va bajo la primera capa: nada que se caiga ni hierba enterrada. */
    private static Block debajo(Zona q, Block b) {
        if (b == Blocks.RED_SAND) return Blocks.RED_SANDSTONE;
        if (b == Blocks.WHITE_CONCRETE_POWDER) return Blocks.CALCITE;
        if (b == Blocks.WARPED_NYLIUM || b == Blocks.CRIMSON_NYLIUM) return Blocks.NETHERRACK;
        if (b == Blocks.GRAVEL) return q == Zona.HIELO ? Blocks.STONE : Blocks.COBBLED_DEEPSLATE;
        return b == Blocks.GRASS_BLOCK || b == Blocks.PODZOL || b == Blocks.MYCELIUM || b == Blocks.COARSE_DIRT ? Blocks.DIRT : b;
    }

    /** Roca viva de cortados, barrancos y montañas. */
    static Block pared(Zona zona, int x, int y, int z) {
        double v = ruido3(x, y * 2.2, z, 15);
        return switch (zona) {
            case DESIERTO -> banda(x, y, z);
            case HIELO -> v > 0.15 ? Blocks.PACKED_ICE : v < -0.5 ? Blocks.BLUE_ICE : Blocks.STONE;
            case CENIZA -> v > 0.2 ? Blocks.BLACKSTONE : Blocks.SMOOTH_BASALT;
            case HUESOS -> v > 0.25 ? Blocks.DRIPSTONE_BLOCK : Blocks.CALCITE;
            case CRISTAL -> v > 0.45 ? Blocks.AMETHYST_BLOCK : v > 0.1 ? Blocks.CALCITE : Blocks.SMOOTH_BASALT;
            case CARMESI -> v > 0.25 ? Blocks.BLACKSTONE : Blocks.NETHERRACK;
            case ABISMO -> v > 0.3 ? Blocks.SCULK : v < -0.3 ? Blocks.TUFF : Blocks.DEEPSLATE;
            case BOSQUE, PANTANO -> v > 0.3 ? Blocks.MOSS_BLOCK : v < -0.2 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE;
            case CEMENTERIO, HONGOS -> v > 0.35 ? Blocks.ROOTED_DIRT : v < -0.3 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE;
            default -> v > 0.3 ? Blocks.TUFF : v < -0.4 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE;
        };
    }

    /** Donde un camino cruza un río o un barranco, un puente a la altura del camino. */
    private static void puentes(Lienzo l) {
        for (int x = l.x0; x < l.x0 + 16; x++) for (int z = l.z0; z < l.z0 + 16; z++) {
            double c = camino(x, z);
            if (c > 3.4 || cercaDeObra(x, z, 0)) continue;
            int h = altura(x, z), y = Math.max(AGUA + 2, SUELO + (int) Math.round(previa(x, z)));
            if (y - h < 2 || lejos(Zona.ABISMO, x, z) < 200) continue;
            boolean piedra = switch (zona(x, z)) {
                case BOSQUE, PANTANO, HONGOS, HIELO -> false;
                default -> true;
            };
            Block tabla = piedra ? elige(x, 1, z, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS) : elige(x, 1, z, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS);
            l.caja(x, y, z, x, y + 3, z, Blocks.AIR);
            l.pon(x, y, z, tabla);
            if (piedra) l.pon(x, y - 1, z, Blocks.DEEPSLATE_BRICKS);
            if (c > 2.3 && Math.floorMod(x + z, 7) != 0) l.pon(x, y + 1, z, piedra ? Blocks.DEEPSLATE_BRICK_WALL : Blocks.SPRUCE_FENCE);
            if (Math.floorMod(x, 9) < 2 && Math.floorMod(z, 9) < 2) l.caja(x, h, z, x, y - 1, z, piedra ? Blocks.DEEPSLATE_BRICKS : Blocks.SPRUCE_LOG);
        }
    }

    static int nivelLava() {
        return altura(Zona.CENIZA.x, Zona.CENIZA.z) + 5;
    }

    /** Farolillos de alma junto a los caminos, para orientarse de noche. */
    private static void faroles(Lienzo l) {
        for (int x = l.x0; x < l.x0 + 16; x++) {
            for (int z = l.z0; z < l.z0 + 16; z++) {
                if (azar(x, 3, z) > 0.006) continue;
                double c = camino(x, z);
                if (c < 3.6 || c > 4.8 || cercaDeObra(x, z, 0) || Cuevas.cercaDeBoca(x, z, 2)) continue;
                int h = altura(x, z);
                if (h < AGUA || SUELO + previa(x, z) - h > 1.5) continue;
                l.pon(x, h + 1, z, Blocks.POLISHED_BLACKSTONE_WALL);
                l.pon(x, h + 2, z, Blocks.DARK_OAK_FENCE);
                l.pon(x, h + 3, z, Blocks.SOUL_LANTERN);
            }
        }
    }
}
