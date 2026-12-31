package com.hcuadrado428.purgatorio.client.monstruos;

import com.hcuadrado428.purgatorio.monstruos.Bulto;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/** Un bulto que va por debajo de la moqueta, con su estela de arrugas. Al llegar, la moqueta se levanta y es una boca. */
public final class ModeloBulto extends Muneco<Bulto> {
    /** La de la moqueta: lana blanca teñida igual que el bloque. */
    private static final Tela MOQUETA = Tela.de("white_wool", 0xBBA257);

    private final Pieza arriba, abajo, garganta, ojos, paladar;
    private final Pieza[] capa = new Pieza[6], arruga = new Pieza[4], lengua = new Pieza[6], comisura = new Pieza[2];
    private final List<Pieza> flecos = new ArrayList<>();

    public ModeloBulto() {
        super("bulto");
        abajo = raiz.hija("mandibula", 0, 24, 10, -10, -1, -17, 20, 1, 17, -7, -1, -20, 14, 1, 3);
        arriba = raiz.eje(0, 23.4F, 10);
        // Cada capa es una placa con las esquinas recortadas.
        float[][] c = {{12, 1.7F, 0, -10.5F}, {10.4F, 1.4F, -1.5F, -10.2F}, {8.6F, 1.3F, -2.8F, -9.9F}, {6.6F, 1.2F, -4, -9.6F}, {4.4F, 1.1F, -5.1F, -9.3F}, {2.2F, 0.8F, -6.1F, -9}};
        for (int k = 0; k < capa.length; k++) {
            float r = c[k][0], h = c[k][1], q = r * 0.42F, m = r * 0.74F;
            capa[k] = arriba.delSitio(0, c[k][2], c[k][3], -r, -h, -q, 2 * r, h + 0.3F, 2 * q, -m, -h, -m, 2 * m, h + 0.3F, 2 * m, -q, -h, -r, 2 * q, h + 0.3F, 2 * r);
        }
        // Hilos que cuelgan del borde.
        flecos.add(arriba.lamina("fleco", 0, 0, -22.3F, -5, 10, 3).de(-8, 0, 0));
        for (int s = -1; s <= 1; s += 2) {
            flecos.add(arriba.lamina("fleco", 7.2F * s, 0, -20.6F, -4, 8, 3).de(-8, -40 * s, 0));
            flecos.add(arriba.lamina("fleco", 11.8F * s, 0, -10.5F, -5, 10, 3).de(0, 90, 8 * -s));
        }
        paladar = arriba.hija("paladar", 0, 0.4F, -10, -10, 0, -7, 20, 1, 16, -7, 0, -10, 14, 1, 3);
        for (int k = 0; k < 7; k++) {
            float x = -8.4F + k * 2.8F, z = Math.max(0, Math.abs(x) - 6) * 1.1F;
            boolean colmillo = k == 1 || k == 5;
            diente(paladar, x, 1, -8.8F + z, colmillo ? 4 : 2, 1, 12, 0);
            if (k < 6) diente(abajo, x + 1.4F, -1, -18.8F + z, k == 0 || k == 5 ? 3 : 2, -1, 12, 0);
        }
        for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 4; k++) {
            diente(paladar, 9 * s, 1, -5 + k * 3.4F, 2 + k % 2, 1, 0, 9 * s);
            diente(abajo, 9 * s, -1, -14 + k * 3.4F, 3 - k % 2, -1, 0, 9 * s);
        }
        garganta = raiz.hija("garganta", 0, 24, 8, -7.5F, -10, -2, 15, 10, 4);
        ojos = garganta.eje(0, -6, -2);
        float[] e = {-3.5F, -1, 3, 1.6F, 1, 2, 2.6F, -2, 2, 5.4F, 0.5F, 1, -6, 2, 1, -0.4F, -2.8F, 1};
        for (int k = 0; k < e.length; k += 3) ojos.hija("ojo", e[k], e[k + 1], 0, -e[k + 2] / 2, -e[k + 2] / 2, -0.4F, e[k + 2], e[k + 2], 1);
        for (int k = 0; k < 6; k++) lengua[k] = (k == 0 ? raiz : lengua[k - 1]).hija(k == 5 ? "lengua_punta" : "lengua", 0, k == 0 ? 22 : 0, k == 0 ? 6 : -4.6F, -2.5F + k * 0.25F, -1 + k * 0.08F, -5, 5 - k * 0.5F, 2 - k * 0.16F, 5);
        for (int k = 0; k < 2; k++) comisura[k] = raiz.lamina("comisura", k == 0 ? -9.8F : 9.8F, 24, 10, -8, 8, 9).de(0, -90, 0);
        // La estela.
        for (int k = 0; k < 4; k++) {
            float a = 8.5F - k * 1.5F;
            arruga[k] = raiz.delSitio(0, 24, 14 + k * 5, -a, -1.4F + k * 0.25F, -3, 2 * a, 1.4F - k * 0.25F, 6, -a * 0.65F, -2.3F + k * 0.4F, -2, 1.3F * a, 1, 4);
        }
    }

    /** Hacia abajo o hacia arriba, según el signo de {@code s}. */
    private void diente(Pieza a, float x, float y, float z, int largo, int s, float gx, float gz) {
        a.hija("diente", x, y, z, -1, s < 0 ? -largo : 0, -1, 2, largo, 2).de(gx * s, 0, gz * s).hija("diente_punta", 0, s * (largo - 0.1F), 0, -0.5F, s < 0 ? -2 : 0, -0.5F, 1, 2, 1);
    }

    @Override
    protected Tela sitio() {
        return MOQUETA;
    }

    @Override
    protected void posar(Gesto g) {
        float f = tramo(g.fuera(), 0, 1), t = g.edad(), w = g.paso() * 1.1F, mueve = Math.min(1, g.prisa() * 1.5F), golpe = Mth.sin(Mth.sqrt(g.golpe()) * Mth.PI);
        // Quieto casi no se nota; en marcha, la moqueta sube y baja.
        float alto = mezcla(0.5F + 0.5F * mueve, 1, f);
        for (int k = 0; k < capa.length; k++) {
            float o = Mth.sin(w - k * 0.7F) * 0.16F * mueve * (1 - f) + Mth.sin(t * 0.08F + k) * 0.05F;
            capa[k].escala(1 + o * 0.4F, alto * (1 + o), 1 - o * 0.3F);
            capa[k].m.y *= alto;
            capa[k].mueve(Mth.sin(w * 0.7F - k * 0.6F) * 0.7F * mueve * (1 - f), 0, 0);
        }
        for (int k = 0; k < 4; k++) {
            arruga[k].escala(1 + Mth.sin(w - 2 - k) * 0.08F, Math.max(0.02F, mueve * (0.75F + Mth.sin(w - 1.5F - k * 1.2F) * 0.35F)), 1);
            arruga[k].mueve(Mth.sin(w * 0.7F - 2 - k * 0.8F) * 1.6F * mueve, 0, -(1 - mueve) * 5);
        }
        float abre = f * (54 + Mth.sin(t * 0.19F) * 7 - golpe * 50);
        arriba.gira(-abre, 0, espasmo(t, 1) * 3 * f);
        arriba.mueve(0, -f * 5, -f * 1);
        abajo.gira(f * (-3 - golpe * 8), 0, 0);
        abajo.mueve(0, -0.4F * f, 0);
        boolean cerrado = f < 0.02F;
        for (Pieza p : new Pieza[]{abajo, garganta, paladar, lengua[0]}) p.m.visible = !cerrado;
        garganta.escala(1, Math.max(0.05F, f), 1);
        ojos.gira(0, 0, Mth.sin(t * 0.07F) * 4);
        for (int k = 0; k < 2; k++) {
            comisura[k].m.visible = !cerrado;
            comisura[k].m.xRot = 0;
            comisura[k].escala(1, -Math.max(0.05F, f * (abre / 56)), 1);
        }
        for (Pieza p : flecos) p.m.visible = !cerrado;
        lengua[0].escala(1, 1, Math.max(0.05F, f * (0.75F + golpe * 0.6F)));
        lengua[0].gira(-16 * f, Mth.sin(t * 0.16F) * 14, 0);
        for (int k = 1; k < 6; k++) lengua[k].gira(Mth.sin(t * 0.22F - k * 0.8F) * 13 + (k < 4 ? 9 : -14), Mth.sin(t * 0.16F - k * 0.7F) * 13, 0);
    }
}
