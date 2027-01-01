package com.hcuadrado428.purgatorio.mapa;

import com.hcuadrado428.purgatorio.Bloques;
import com.hcuadrado428.purgatorio.Bloques.Piel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;

/**
 * Las backrooms, debajo de la capa de bedrock y bajo la plaza: un laberinto de habitaciones amarillas sin
 * puertas, y otro piso debajo, el de {@link Nivel1}. Aquí está también dónde van los suelos falsos de las cavernas hondas, que es por donde se entra.
 */
public final class Nivel0 {
    /** Lo más bajo del mundo. */
    public static final int MINIMO = -112;
    /** Del centro a la pared de fuera, y altura a la que se está de pie. */
    public static final int RADIO = 320, PIE = -98;
    static final int SUELO = PIE - 1, TECHO = PIE + 4, LADO = 2 * RADIO + 1;
    /** Trozos de suelo falso en cada caverna honda, y cofres que hay en cada piso. */
    private static final int TRAMPAS = 6, COFRES = 46, COFRES_ABAJO = 26;

    private static final class Plano {
        static final List<Escalera> ESCALERAS = Escalera.repartir(new Random(77));
        static final BitSet MURO = trazar(new Random(1990));
        static final Map<Long, Cuevas.Caverna> TRAMPAS = trampas(new Random(404));
    }

    private Nivel0() {}

    /** Si esa altura es de las backrooms. */
    public static boolean dentro(double y) {
        return y < Mapa.FONDO;
    }

    /** Si es del piso de abajo. */
    public static boolean abajo(double y) {
        return y < Nivel1.TECHO + 1;
    }

    /** A qué altura se está de pie en cada piso. */
    public static int pie(boolean abajo) {
        return abajo ? Nivel1.PIE : PIE;
    }

    /** Si ahí se puede estar: ni pared, ni fuera del recinto, ni en las escaleras. */
    public static boolean libre(boolean abajo, int x, int z) {
        if (Math.abs(x) >= RADIO || Math.abs(z) >= RADIO || (abajo ? !Nivel1.libre(x, z) : Plano.MURO.get(i(x, z)))) return false;
        for (Escalera e : Plano.ESCALERAS) if (e.ocupa(abajo, x, z)) return false;
        return true;
    }

    /** Si por el techo del almacén se puede pasar: las cajas no llegan, pero las paredes sí, y por las escaleras no se cuela nada. */
    public static boolean techoLibre(int x, int z) {
        if (Math.abs(x) >= RADIO || Math.abs(z) >= RADIO || Nivel1.Plano.MURO.get(i(x, z))) return false;
        for (Escalera e : Plano.ESCALERAS) if (e.sala(true, x, z)) return false;
        return true;
    }

    /** De lo que son las paredes de arriba. */
    public static Block pared() {
        return Blocks.STRIPPED_BIRCH_LOG;
    }

    /** El centro de la lámpara del techo más cercana, a ras de él, o null si ahí hay una pared. */
    public static net.minecraft.world.phys.Vec3 lampara(BlockPos b) {
        boolean abajo = abajo(b.getY());
        int cada = abajo ? 11 : 5, fila = abajo ? 5 : 2, x = Math.floorDiv(b.getX(), cada) * cada, z = Math.floorDiv(b.getZ(), cada) * cada + fila;
        for (int i = -1; i <= 2; i++) for (int j = -1; j <= 1; j++) if (!libre(abajo, x + i, z + j)) return null;
        return new net.minecraft.world.phys.Vec3(x + 1, abajo ? Nivel1.TECHO : TECHO, z + 0.5);
    }

    static List<Escalera> escaleras() {
        return Plano.ESCALERAS;
    }

    /** Dónde se pisa para coger cada escalera, arriba o abajo, y hacia dónde mirar. */
    public static List<Puerta> bajadas(boolean abajo) {
        return Plano.ESCALERAS.stream().map(e -> abajo ? new Puerta(new BlockPos(e.x(), Nivel1.PIE, e.z()).relative(e.baja(), Escalera.LARGO + 3), e.baja().getOpposite())
                : new Puerta(new BlockPos(e.x(), PIE, e.z()).relative(e.baja(), -4), e.baja())).toList();
    }

    static int i(int x, int z) {
        return (x + RADIO) * LADO + z + RADIO;
    }

    // ---------------------------------------------------------------- plano

    /** Paredes en una cuadrícula irregular, más o menos cerrada según la parte, y luego se abre lo que haya quedado aislado. */
    private static BitSet trazar(Random r) {
        BitSet m = new BitSet(LADO * LADO);
        int[] xs = lineas(r, 5, 5), zs = lineas(r, 5, 5);
        for (int a = 1; a < xs.length - 1; a++) for (int b = 0; b < zs.length - 1; b++) tabique(m, r, xs[a], zs[b], zs[b + 1], true);
        for (int b = 1; b < zs.length - 1; b++) for (int a = 0; a < xs.length - 1; a++) tabique(m, r, zs[b], xs[a], xs[a + 1], false);
        // En las salas grandes, pilares sueltos.
        for (int a = 1; a < xs.length - 1; a++) for (int b = 1; b < zs.length - 1; b++) if (cerrado(xs[a], zs[b]) < 0.2 && r.nextInt(3) > 0) {
            int g = 1 + r.nextInt(2);
            for (int x = 0; x < g; x++) for (int z = 0; z < g; z++) m.set(i(xs[a] + x, zs[b] + z));
        }
        // Paredes que no llevan a ninguna parte.
        for (int k = 0; k < 4600; k++) {
            int x = r.nextInt(2 * RADIO - 8) - RADIO + 4, z = r.nextInt(2 * RADIO - 8) - RADIO + 4, d = r.nextInt(4), n = 2 + r.nextInt(3);
            int dx = d == 0 ? 1 : d == 1 ? -1 : 0, dz = d == 2 ? 1 : d == 3 ? -1 : 0;
            if (!m.get(i(x, z)) || m.get(i(x + dx, z + dz)) || Math.max(Math.abs(x + dx * n), Math.abs(z + dz * n)) > RADIO - 2) continue;
            for (int j = 1; j <= n; j++) m.set(i(x + dx * j, z + dz * j));
        }
        cercar(m);
        for (int x = -RADIO + 1; x < RADIO; x++) for (int z = -RADIO + 1; z < RADIO; z++) for (Escalera e : Plano.ESCALERAS) if (e.sala(false, x, z)) m.clear(i(x, z));
        abrir(m, r, false);
        return m;
    }

    static void cercar(BitSet m) {
        for (int k = -RADIO; k <= RADIO; k++) {
            m.set(i(k, -RADIO));
            m.set(i(k, RADIO));
            m.set(i(-RADIO, k));
            m.set(i(RADIO, k));
        }
    }

    /** Dónde van las paredes: separadas entre {@code min} y {@code min + mas - 1}. */
    static int[] lineas(Random r, int min, int mas) {
        List<Integer> l = new ArrayList<>(List.of(-RADIO));
        while (l.get(l.size() - 1) < RADIO - 2 * min - mas + 2) l.add(l.get(l.size() - 1) + min + r.nextInt(mas));
        l.add(RADIO);
        return l.stream().mapToInt(k -> k).toArray();
    }

    /** Qué parte de los tabiques posibles hay: pocos en las salas grandes y muchos en los pasillos. */
    private static double cerrado(int x, int z) {
        double v = Mapa.ruido(x + 5000, z - 5000, 46);
        return v > 0.42 ? 0.13 : v < -0.3 ? 0.74 : 0.52;
    }

    private static void tabique(BitSet m, Random r, int fijo, int desde, int hasta, boolean enX) {
        int medio = (desde + hasta) / 2, n = hasta - desde;
        if (r.nextDouble() > (enX ? cerrado(fijo, medio) : cerrado(medio, fijo))) return;
        int tipo = r.nextInt(10), a = desde, b = hasta, ha = 1, hb = 0;
        if (tipo >= 8) {
            // Medio tabique.
            if (r.nextBoolean()) b = desde + n / 2;
            else a = hasta - n / 2;
        } else if (tipo >= 4) {
            ha = desde + 1 + r.nextInt(Math.max(1, n - 3));
            hb = ha + 1 + r.nextInt(2);
        }
        for (int k = a; k <= b; k++) if (k < ha || k > hb || tipo < 4 || tipo >= 8) m.set(enX ? i(fijo, k) : i(k, fijo));
    }

    /** Une todas las habitaciones: donde una pared separa dos partes incomunicadas, un hueco. Por la escalera no se pasa andando. */
    static void abrir(BitSet m, Random r, boolean abajo) {
        List<Integer> escalera = new ArrayList<>();
        for (Escalera e : Plano.ESCALERAS) for (int x = e.x() - 16; x <= e.x() + 16; x++) for (int z = e.z() - 16; z <= e.z() + 16; z++) if (e.ocupa(abajo, x, z)) escalera.add(i(x, z));
        escalera.forEach(m::set);
        int[] grupo = new int[LADO * LADO];
        for (int k = 0; k < grupo.length; k++) grupo[k] = k;
        for (int x = -RADIO + 1; x < RADIO; x++) for (int z = -RADIO + 1; z < RADIO; z++) if (!m.get(i(x, z))) juntar(m, grupo, x, z);
        List<int[]> paredes = new ArrayList<>();
        for (int x = -RADIO + 2; x < RADIO - 1; x++) for (int z = -RADIO + 2; z < RADIO - 1; z++) if (m.get(i(x, z))) paredes.add(new int[]{x, z});
        java.util.Set<Integer> fijas = new java.util.HashSet<>(escalera);
        paredes.removeIf(p -> fijas.contains(i(p[0], p[1])));
        Collections.shuffle(paredes, r);
        for (int vuelta = 0; vuelta < 3; vuelta++) for (int[] p : paredes) {
            int x = p[0], z = p[1];
            if (!m.get(i(x, z))) continue;
            boolean lados = separa(m, grupo, i(x - 1, z), i(x + 1, z)), frente = separa(m, grupo, i(x, z - 1), i(x, z + 1));
            if (!lados && !frente) continue;
            // De dos bloques de ancho, que se pueda pasar corriendo.
            int ox = lados ? x : x + 1, oz = lados ? z + 1 : z;
            for (int[] q : new int[][]{{x, z}, {ox, oz}}) if (Math.max(Math.abs(q[0]), Math.abs(q[1])) < RADIO && !fijas.contains(i(q[0], q[1]))) {
                m.clear(i(q[0], q[1]));
                juntar(m, grupo, q[0], q[1]);
            }
        }
        escalera.forEach(m::clear);
    }

    private static boolean separa(BitSet m, int[] grupo, int a, int b) {
        return !m.get(a) && !m.get(b) && raiz(grupo, a) != raiz(grupo, b);
    }

    private static void juntar(BitSet m, int[] grupo, int x, int z) {
        for (int k : new int[]{i(x - 1, z), i(x + 1, z), i(x, z - 1), i(x, z + 1)}) if (!m.get(k)) grupo[raiz(grupo, k)] = raiz(grupo, i(x, z));
    }

    private static int raiz(int[] grupo, int k) {
        while (grupo[k] != k) k = grupo[k] = grupo[grupo[k]];
        return k;
    }

    // ---------------------------------------------------------------- sitios

    /** Un rectángulo del laberinto, límites incluidos. */
    public record Parte(int x0, int z0, int x1, int z1) {
        /** Una de las cuatro esquinas, o el laberinto entero si no es del 0 al 3. */
        public static Parte cuadrante(int i) {
            int n = RADIO - 2;
            return i < 0 || i > 3 ? new Parte(-n, -n, n, n) : new Parte(i % 2 == 0 ? -n : 1, i / 2 == 0 ? -n : 1, i % 2 == 0 ? -1 : n, i / 2 == 0 ? -1 : n);
        }

        /** Lo que queda dentro de la zona, o null si nada. */
        public Parte recortar(double ax, double az, double bx, double bz) {
            Parte p = new Parte(Math.max(x0, (int) Math.ceil(ax)), Math.max(z0, (int) Math.ceil(az)), Math.min(x1, (int) Math.floor(bx)), Math.min(z1, (int) Math.floor(bz)));
            return p.x0 > p.x1 || p.z0 > p.z1 ? null : p;
        }

        int x(Random r) {
            return x0 + r.nextInt(x1 - x0 + 1);
        }

        int z(Random r) {
            return z0 + r.nextInt(z1 - z0 + 1);
        }
    }

    /** Un punto cualquiera de esa parte donde caer, o null si no hay ninguno que valga. */
    public static BlockPos sitio(Random r, Parte parte, Predicate<BlockPos> vale) {
        for (int k = 0; k < 600; k++) {
            int x = parte.x(r), z = parte.z(r);
            BlockPos p = new BlockPos(x, PIE, z);
            if (libre(false, x, z) && libre(false, x + 1, z) && libre(false, x - 1, z) && libre(false, x, z + 1) && libre(false, x, z - 1) && vale.test(p)) return p;
        }
        return null;
    }

    /** Dónde cabe la puerta: contra una pared lisa y con sitio delante. */
    public static Puerta puerta(Random r, Parte parte, Predicate<BlockPos> vale) {
        for (int k = 0; k < 4000; k++) {
            int x = parte.x(r), z = parte.z(r);
            Direction d = Direction.Plane.HORIZONTAL.getRandomDirection(net.minecraft.util.RandomSource.create(r.nextLong())), l = d.getClockWise();
            boolean cabe = libre(false, x, z) && libre(false, x + d.getStepX(), z + d.getStepZ()) && libre(false, x + 2 * d.getStepX(), z + 2 * d.getStepZ());
            for (int j = -1; j <= 1 && cabe; j++) cabe = muro(x - d.getStepX() + l.getStepX() * j, z - d.getStepZ() + l.getStepZ() * j) && libre(false, x + l.getStepX() * j, z + l.getStepZ() * j);
            BlockPos p = new BlockPos(x, PIE, z);
            if (cabe && vale.test(p)) return new Puerta(p, d);
        }
        return null;
    }

    public record Puerta(BlockPos pos, Direction mira) {}

    private static boolean muro(int x, int z) {
        return Math.abs(x) <= RADIO && Math.abs(z) <= RADIO && Plano.MURO.get(i(x, z));
    }

    /** Junto a las paredes y separados. En el piso de abajo hay menos. */
    static List<BlockPos> cofres(Random r) {
        List<BlockPos> l = cofres(r, false, COFRES, 62);
        l.addAll(cofres(r, true, COFRES_ABAJO, 80));
        return l;
    }

    private static List<BlockPos> cofres(Random r, boolean abajo, int cuantos, int separacion) {
        List<BlockPos> l = new ArrayList<>();
        for (int k = 0; k < 60000 && l.size() < cuantos; k++) {
            int x = r.nextInt(2 * RADIO - 1) - RADIO + 1, z = r.nextInt(2 * RADIO - 1) - RADIO + 1;
            if (!libre(abajo, x, z) || libre(abajo, x + 1, z) && libre(abajo, x - 1, z) && libre(abajo, x, z + 1) && libre(abajo, x, z - 1)) continue;
            boolean lejos = true;
            for (BlockPos q : l) if (Math.hypot(q.getX() - x, q.getZ() - z) < separacion) lejos = false;
            // Ni en el paso de una escalera.
            for (Escalera e : Plano.ESCALERAS) if (e.sala(abajo, x, z)) lejos = false;
            if (lejos) l.add(new BlockPos(x, pie(abajo), z));
        }
        return l;
    }

    // ---------------------------------------------------------------- construir

    static void generar(Lienzo l) {
        if (!l.toca(0, 0, RADIO + 1)) return;
        for (int x = l.x0; x < l.x0 + 16; x++) for (int z = l.z0; z < l.z0 + 16; z++) {
            for (int y = MINIMO; y < Mapa.FONDO; y++) l.pon(x, y, z, Blocks.BEDROCK);
            if (Math.max(Math.abs(x), Math.abs(z)) > RADIO) continue;
            l.pon(x, SUELO, z, Bloques.MOQUETA.get());
            boolean muro = Plano.MURO.get(i(x, z));
            for (int y = PIE; y < TECHO; y++) l.pon(x, y, z, muro ? pared() : Blocks.AIR);
            // Fluorescentes en filas. Alguno está fundido, y hay partes enteras a oscuras.
            boolean tubo = !muro && Math.floorMod(x, 5) < 2 && Math.floorMod(z, 5) == 2, fundido = Mapa.azar(Math.floorDiv(x, 5), 17, Math.floorDiv(z, 5)) < 0.14 || Mapa.ruido(x - 900, z + 900, 30) > 0.55;
            l.pon(x, TECHO, z, tubo ? fundido ? Bloques.FUNDIDA.get() : Blocks.OCHRE_FROGLIGHT : Blocks.SMOOTH_SANDSTONE);
            Nivel1.columna(l, x, z);
        }
        for (Escalera e : Plano.ESCALERAS) e.construir(l);
    }

    /** Chunks con un trozo de suelo falso, y la caverna en la que caen. */
    private static Map<Long, Cuevas.Caverna> trampas(Random r) {
        Map<Long, Cuevas.Caverna> m = new HashMap<>();
        for (Cuevas.Caverna c : Cuevas.cavernas()) {
            if (!c.honda() || c.liquido() != null) continue;
            int hechas = 0;
            for (int k = 0; k < 400 && hechas < TRAMPAS; k++) {
                int cx = Math.floorDiv(c.x() + r.nextInt(2 * c.radio()) - c.radio(), 16), cz = Math.floorDiv(c.z() + r.nextInt(2 * c.radio()) - c.radio(), 16);
                double d = c.d(cx * 16 + 8, cz * 16 + 8);
                boolean lejos = d < 0.68 && !Cuevas.cercaDePozo(cx * 16 + 8, cz * 16 + 8, 18);
                for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) lejos &= !m.containsKey(clave(cx + i, cz + j));
                if (!lejos) continue;
                m.put(clave(cx, cz), c);
                hechas++;
            }
        }
        return m;
    }

    private static long clave(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    /** Los chunks donde puede haber suelo falso, para encontrarlo sin recorrer el mapa. */
    public static List<BlockPos> chunksConTrampa() {
        return Plano.TRAMPAS.entrySet().stream().map(x -> new BlockPos((int) (x.getKey() >> 32) * 16 + 8, x.getValue().y(), (int) (long) x.getKey() * 16 + 8)).toList();
    }

    /** Se pone al final, cuando ya está todo: imita al suelo que haya, sea el que sea. */
    static void trampa(Lienzo l) {
        Cuevas.Caverna c = Plano.TRAMPAS.get(clave(Math.floorDiv(l.x0, 16), Math.floorDiv(l.z0, 16)));
        if (c == null) return;
        Random r = Lienzo.azar(l.x0, l.z0, 404);
        for (int k = 0; k < 160; k++) if (poner(l, c, l.x0 + 3 + r.nextInt(10), l.z0 + 3 + r.nextInt(10))) return;
    }

    private static boolean poner(Lienzo l, Cuevas.Caverna c, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int s0 = c.suelo(x, z, c.d(x, z)), fondo = Math.max(Mapa.FONDO + 1, s0 - 7);
        if (s0 - fondo < 5) return false;
        // Ni debajo de un cofre.
        for (BlockPos q : Mapa.cofres()) if (Math.abs(q.getY() - s0) < 6 && Math.hypot(q.getX() - x, q.getZ() - z) < 5) return false;
        Map<BlockPos, Piel> pieles = new HashMap<>();
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            if (dx * dx + dz * dz > 5) continue;
            int s = c.suelo(x + dx, z + dz, c.d(x + dx, z + dz));
            if (Math.abs(s - s0) > 1) return false;
            Piel piel = Piel.de(l.chunk.getBlockState(p.set(x + dx, s, z + dz)).getBlock());
            if (piel == null) return false;
            pieles.put(p.immutable(), piel);
            for (int y = 1; y <= 3; y++) {
                BlockState e = l.chunk.getBlockState(p.set(x + dx, s + y, z + dz));
                if (e.blocksMotion() || !e.getFluidState().isEmpty()) return false;
            }
            for (int y = fondo; y < s; y++) if (!l.chunk.getBlockState(p.set(x + dx, y, z + dz)).blocksMotion()) return false;
        }
        Block falso = Bloques.SUELO_FALSO.get(), umbral = Bloques.UMBRAL.get();
        pieles.forEach((q, piel) -> {
            l.pon(q.getX(), q.getY(), q.getZ(), falso.defaultBlockState().setValue(Bloques.SueloFalso.PIEL, piel));
            for (int y = fondo; y < q.getY(); y++) l.pon(q.getX(), y, q.getZ(), y < fondo + 2 ? umbral.defaultBlockState() : Lienzo.AIRE);
        });
        return true;
    }
}
