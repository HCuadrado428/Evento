package com.hcuadrado428.purgatorio.client.monstruos;

import com.hcuadrado428.purgatorio.monstruos.Tuberia;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Una serpiente de tubos oxidados. La boca es un tubo reventado, los ojos son dos manómetros y lleva una llave de paso por cresta. */
public final class ModeloTuberia extends Muneco<Tuberia> {
    /** Lo que mide cada tramo, en píxeles. */
    static final float LARGO = 14;
    /** Cuánto se agranda al dibujarla. */
    static final float ESCALA = Tuberia.ESCALA;
    private static final int TRAMOS = Tuberia.TRAMOS;

    private final Pieza cabeza, llave, garganta, rotura;
    private final Pieza[] tramo = new Pieza[TRAMOS], petalo = new Pieza[4], pico = new Pieza[4], ojo = new Pieza[2], aguja = new Pieza[2], cable = new Pieza[4];
    /** Por dónde pasa el cuerpo, en píxeles y desde la cabeza: un punto más que tramos. Lo pone la entidad en cada fotograma. */
    private final float[][] huesos = new float[TRAMOS + 1][3];

    public ModeloTuberia() {
        super("tuberia");
        for (int k = 0; k < TRAMOS; k++) {
            boolean verde = k % 3 == 1;
            tramo[k] = raiz.hija(verde ? "cano_verde" : "cano", 0, 0, 0, -6, -3.5F, 1, 12, 7, 13, -3.5F, -6, 1, 7, 12, 13, -5, -5, 1, 10, 10, 13);
            tramo[k].hija("brida", 0, 0, 0, -8, -4.5F, -1, 16, 9, 3, -4.5F, -8, -1, 9, 16, 3, -6.6F, -6.6F, -1.1F, 13, 13, 3.2F);
            // Salidas cegadas, cada una por un lado.
            if (k % 4 == 2) {
                Pieza codo = tramo[k].eje(0, 0, 8).de(0, 0, k * 70);
                codo.hija("codo", 0, -5, 0, -2, -5, -2, 4, 5, 4);
                codo.hija("tapon", 0, -10, 0, -3, -2, -3, 6, 2, 6);
            }
        }
        rotura = tramo[TRAMOS - 1].hija("rotura", 0, 0, 13.6F, -5, -5, 0, 10, 10, 1);
        for (int k = 0; k < 4; k++) cable[k] = (k == 0 ? rotura : cable[k - 1]).hija(k == 3 ? "cable_punta" : "cable", k == 0 ? 2 : 0, k == 0 ? 2 : 0, k == 0 ? 1 : 4.7F, -0.5F, -0.5F, 0, 1, 1, 5);

        cabeza = raiz.eje(0, 0, 0);
        cabeza.hija("collar", 0, 0, 0, -9, -5, -3, 18, 10, 4, -5, -9, -3, 10, 18, 4, -7.4F, -7.4F, -3.1F, 15, 15, 4.2F);
        // La boca está hueca: cuatro paredes, cuatro esquinas y el fondo.
        for (int k = 0; k < 4; k++) {
            Pieza lado = cabeza.eje(0, 0, -3).de(0, 0, 90 * k);
            lado.hija("pared", 0, 0, 0, -5, -8, -11, 10, 2, 11);
            lado.hija("esquina", 0, 0, 0, 4.2F, -6.8F, -10.9F, 2.6F, 2.6F, 11);
            // Dientes de tornillo, hacia dentro y hacia delante.
            for (int i = -1; i <= 1; i++) lado.hija("tornillo", i * 3.4F, -6.2F, -9.8F + Math.abs(i) * 0.6F, -1, 0, -1, 2, i == 0 ? 2 : 1, 2).de(-28, 0, 0).hija("rosca", 0, i == 0 ? 1.9F : 0.9F, 0, -0.5F, 0, -0.5F, 1, 2, 1);
            // La chapa reventada, doblada hacia fuera.
            petalo[k] = lado.hija("petalo", 0, -7, -10.8F, -4.5F, -0.5F, -7, 9, 1, 7);
            petalo[k].lamina("sierra", 0, 0, -6.9F, -4.5F, 9, 4).de(-90, 0, 0);
            pico[k] = lado.eje(5.4F, -5.4F, -10.8F).de(0, 0, 45).hija("pico", 0, 0, 0, -2, -0.5F, -5, 4, 1, 5);
            pico[k].lamina("sierra_chica", 0, 0, -4.9F, -2, 4, 3).de(-90, 0, 0);
        }
        garganta = cabeza.hija("caldera", 0, 0, -6, -6, -6, 0, 12, 12, 1);
        for (int k = 0; k < 2; k++) {
            float s = k == 0 ? -1 : 1;
            cabeza.hija("cuello_ojo", 7 * s, -7, -1, -1, -3, -1, 2, 4, 2).de(0, 0, 38 * s);
            ojo[k] = cabeza.eje(9.2F * s, -9.6F, -3.2F).de(8, 16 * -s, 0);
            ojo[k].hija("aro", 0, 0, 0, -3.5F, -2.5F, -1, 7, 5, 3, -2.5F, -3.5F, -1, 5, 7, 3);
            ojo[k].hija("esfera", 0, 0, 0, -2.5F, -2.5F, -1.3F, 5, 5, 1);
            aguja[k] = ojo[k].hija("aguja", 0, 0, -1.5F, -0.5F, -2.4F, -0.1F, 1, 3, 0.3F);
        }
        cabeza.hija("vastago", 0, -9, -0.5F, -1, -4, -1, 2, 5, 2);
        llave = cabeza.eje(0, -13, -0.5F);
        llave.hija("cubo", 0, 0, 0, -1.5F, -1, -1.5F, 3, 2, 3);
        for (int k = 0; k < 4; k++) {
            Pieza r = llave.eje(0, 0, 0).de(0, 90 * k, 0);
            r.hija("radio", 0, 0, 0, -0.5F, -0.5F, -5, 1, 1, 4);
            r.hija("volante", 0, 0, 0, -3, -0.8F, -6, 6, 1.6F, 1.6F);
            r.eje(0, 0, 0).de(0, 45, 0).hija("volante_esquina", 0, 0, 0, -1.6F, -0.8F, -6.4F, 3.2F, 1.6F, 1.6F);
        }
        ondular(0);
    }

    /** Sin nadie que le diga por dónde va: una ese que se levanta por delante. */
    void ondular(float t) {
        float x = 0, y = 12, z = 3;
        for (int k = 0; k <= TRAMOS; k++) {
            huesos[k][0] = x;
            huesos[k][1] = y;
            huesos[k][2] = z;
            float giro = Mth.sin(k * 0.55F + 0.3F - t * 0.08F) * 44, baja = k < 3 ? 12 - k * 4 : 0, c = Mth.cos(baja * Mth.DEG_TO_RAD);
            x += Mth.sin(giro * Mth.DEG_TO_RAD) * c * LARGO;
            y = Math.min(17, y + Mth.sin(baja * Mth.DEG_TO_RAD) * LARGO);
            z += Mth.cos(giro * Mth.DEG_TO_RAD) * c * LARGO;
        }
    }

    /** El cuerpo va por donde ha pasado la cabeza: de sitios del mundo a píxeles del modelo. */
    @Override
    public void setupAnim(Tuberia e, float paso, float prisa, float edad, float giro, float cabeceo) {
        float parcial = edad - e.tickCount, g = (180 - Mth.rotLerp(parcial, e.yBodyRotO, e.yBodyRot)) * Mth.DEG_TO_RAD, c = Mth.cos(g), s = Mth.sin(g);
        double x = Mth.lerp(parcial, e.xOld, e.getX()), y = Mth.lerp(parcial, e.yOld, e.getY()), z = Mth.lerp(parcial, e.zOld, e.getZ());
        for (int k = 0; k <= TRAMOS; k++) {
            Vec3 v = e.junta(k, parcial);
            double dx = v.x - x, dz = v.z - z;
            huesos[k][0] = (float) -(dx * c - dz * s) * 16 / ESCALA;
            huesos[k][1] = (float) -(v.y - y) * 16 / ESCALA + 24.016F;
            huesos[k][2] = (float) (dx * s + dz * c) * 16 / ESCALA;
        }
        super.setupAnim(e, paso, prisa, edad, giro, cabeceo);
    }

    @Override
    protected Tela sitio() {
        return Tela.de("lightning_rod", 0xFFFFFF);
    }

    /** El fuego de dentro sube y baja. */
    @Override
    protected float brillo(Gesto g) {
        return Mth.clamp(0.78F + Mth.sin(g.edad() * 0.21F) * 0.14F + Mth.sin(g.edad() * 0.53F) * 0.08F + g.golpe() * 0.4F, 0, 1);
    }

    @Override
    protected void posar(Gesto g) {
        float t = g.edad(), golpe = Mth.sin(Mth.sqrt(g.golpe()) * Mth.PI), abre = Mth.clamp(0.62F + Mth.sin(t * 0.13F) * 0.16F + (g.golpe() > 0 ? 0.4F - golpe * 1.3F : 0), 0, 1) * g.fuera();
        float[] a = huesos[0];
        cabeza.mueve(a[0], a[1], a[2]);
        cabeza.gira(g.cabeceo() + espasmo(t, 2) * 3, g.giro(), espasmo(t, 1) * 7 + Mth.sin(t * 0.06F) * 3);
        for (int k = 0; k < TRAMOS; k++) {
            float[] p = huesos[k], q = huesos[k + 1];
            float dx = q[0] - p[0], dy = q[1] - p[1], dz = q[2] - p[2], l = Math.max(0.01F, Mth.sqrt(dx * dx + dy * dy + dz * dz));
            // Hacia la cola se va estrechando.
            float e = 1 - 0.42F * Math.max(0, k - 2) / (TRAMOS - 3F);
            tramo[k].mueve(p[0], p[1], p[2]);
            tramo[k].m.yRot = (float) Mth.atan2(dx, dz);
            tramo[k].m.xRot = -(float) Math.asin(Mth.clamp(dy / l, -1, 1));
            tramo[k].m.zRot = k * 0.5F;
            tramo[k].escala(e, e, l / LARGO);
        }
        for (int k = 0; k < 4; k++) {
            petalo[k].gira(mezcla(26, -48, abre) + espasmo(t, 11 + k) * 6, 0, 0);
            pico[k].gira(mezcla(30, -34, abre) + espasmo(t, 21 + k) * 8, 0, 0);
            cable[k].gira(-12 + Mth.sin(t * 0.17F + k) * 10, Mth.sin(t * 0.13F + k * 1.3F) * 14, 0);
        }
        llave.gira(0, t * 2 + golpe * 160, 0);
        // Las agujas suben con la presión: al atacar se van al tope.
        for (int k = 0; k < 2; k++) {
            aguja[k].gira(0, 0, mezcla(-70 + Mth.sin(t * 0.11F + k) * 22, 120, golpe) + espasmo(t, 31 + k) * 24);
            ojo[k].gira(Mth.sin(t * 0.09F + k * 2) * 5, espasmo(t, 41 + k) * 16, 0);
        }
    }
}
