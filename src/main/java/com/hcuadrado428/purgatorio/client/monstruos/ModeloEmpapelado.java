package com.hcuadrado428.purgatorio.client.monstruos;

import com.hcuadrado428.purgatorio.monstruos.Empapelado;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/** Hecho del papel de la pared: hojas sueltas sobre un armazón de listones, hueco por dentro, con brazos de papel plegado que se estiran. */
public final class ModeloEmpapelado extends Muneco<Empapelado> {
    private static final Tela PARED = Tela.de("stripped_birch_log", 0xDCDCDC);
    private static final int PLIEGUES = 10;

    private final Pieza cadera, torso, pecho, cuello, cabeza, labioI, labioD, hojaI, hojaD, frente;
    private final Pieza[] muslo = new Pieza[2], canilla = new Pieza[2], pie = new Pieza[2], hombro = new Pieza[2], mano = new Pieza[2];
    private final Pieza[][] pliegue = new Pieza[2][PLIEGUES], dedo = new Pieza[2][4];
    private final List<Pieza> tiras = new ArrayList<>();

    public ModeloEmpapelado() {
        super("empapelado");
        cadera = raiz.hija("cadera", 0, -0.5F, 0, -3, -1, -1, 6, 2, 2);
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? -1 : 1;
            muslo[i] = cadera.hija("muslo", 2.3F * s, 0, 0, -1.5F, 0, -1.5F, 3, 12, 3);
            canilla[i] = muslo[i].hija("canilla", 0, 12, 0, -1, 0, -1, 2, 12, 2);
            pie[i] = canilla[i].hija("pie", 0, 12, 0, -1.5F, -0.5F, -5, 3, 1, 6);
            tira("tira", muslo[i], 1.6F * s, 1, 0, 3, 9, -14 * s);
            tira("tira_vieja", canilla[i], 1.1F * s, 1, 0.2F, 2, 9, -13 * s);
        }
        // El tronco: por dentro no hay nada, y por delante las costillas.
        torso = cadera.hija("vientre", 0, -1, 0, -2, -8, -1, 4, 8, 2);
        pecho = torso.hija("pecho", 0, -7.5F, 0, -4, -10, -2, 8, 10, 4);
        // La espalda es una hoja entera, y le cuelga hecha jirones.
        pecho.lamina("espalda", 0, -10, 2.2F, -5, 10, 13).de(3, 0, 0);
        tiras.add(pecho.lamina("jirones", 0, 2.6F, 2.8F, -5, 10, 12).de(-22, 0, 0));
        // Las dos hojas del pecho, abiertas como un abrigo.
        hojaI = pecho.lamina("solapa_i", -4.1F, -10.2F, -2.1F, 0, 5, 17);
        hojaD = pecho.lamina("solapa_d", 4.1F, -10.2F, -2.1F, -5, 5, 17);
        pecho.hija("hombros", 0, -9.4F, 0, -6, -1, -1, 12, 2, 2);
        cuello = pecho.hija("cuello", 0, -9.6F, 0, -1, -6, -1, 2, 7, 2);
        tira("tira_vieja", cuello, 0.9F, -5, 0, 2, 8, -9);
        // La cara es un desgarrón que se abre de arriba abajo, con dientes de astilla.
        cabeza = cuello.hija("cabeza", 0, -5.4F, -0.4F, -3, -8.6F, -2, 6, 9, 5);
        frente = cabeza.lamina("frente", 0, -8.9F, -2.3F, -3, 6, 4);
        labioI = cabeza.hija("labio_i", -3, -8.6F, -2, 0, 0, -0.6F, 3, 9, 0.6F);
        labioD = cabeza.hija("labio_d", 3, -8.6F, -2, -3, 0, -0.6F, 3, 9, 0.6F);
        labioI.lamina("dientes_i", 2.7F, 0, -0.3F, 0, 3, 9).de(0, 62, 0);
        labioD.lamina("dientes_d", -2.7F, 0, -0.3F, -3, 3, 9).de(0, -62, 0);
        tira("tira", cabeza, -3.1F, -8, 1.4F, 3, 13, 9);
        tira("tira_vieja", cabeza, 3.1F, -8.4F, 0.4F, 2, 9, -14);
        tiras.add(cabeza.lamina("nuca", 0, -8.7F, 3.2F, -3, 6, 15).de(8, 0, 2));
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? -1 : 1;
            hombro[i] = pecho.hija("hombro", 5.8F * s, -9, 0, -1, -1, -1, 2, 2, 2);
            tira(i == 0 ? "tira" : "tira_vieja", hombro[i], 1.4F * s, -0.8F, 0, 3, 9 + i * 3, -12 * s);
            Pieza p = hombro[i];
            for (int k = 0; k < PLIEGUES; k++) {
                float a = 2 - k * 0.06F;
                p = pliegue[i][k] = p.hija((k % 2 == 0 ? "pliegue_a" : "pliegue_b") + (k > 5 ? "_sucio" : ""), 0, k == 0 ? 0.5F : 4, 0, -a, 0, -0.25F, 2 * a, 4.2F, 0.5F);
            }
            mano[i] = p.hija("mano", 0, 4, 0, -2, -0.5F, -1, 4, 3, 2);
            for (int k = 0; k < 4; k++) {
                float x = k == 3 ? 1.8F * -s : -1.5F + k * 1.5F;
                dedo[i][k] = mano[i].hija("dedo", x, k == 3 ? 0.6F : 2.2F, 0, -0.5F, 0, -0.5F, 1, k == 3 ? 3 : 5, 1).de(-14, 0, k == 3 ? 40 * s : (k - 1) * -8);
                dedo[i][k].hija("una", 0, k == 3 ? 2.8F : 4.8F, 0, -0.4F, -0.2F, -0.4F, 0.8F, k == 3 ? 3 : 4, 0.8F).de(30, 0, 0);
            }
        }
    }

    /** Un jirón pegado por arriba, de canto. */
    private void tira(String piel, Pieza a, float x, float y, float z, int ancho, int largo, float abre) {
        tiras.add(a.lamina(piel, x, y, z, -ancho / 2F, ancho, largo).de(0, 90, abre));
    }

    @Override
    protected Tela sitio() {
        return PARED;
    }

    /** Pegado a la pared es todo del mismo papel. */
    @Override
    protected boolean tapado(Gesto g) {
        return g.fuera() < 0.06F;
    }

    @Override
    protected void posar(Gesto g) {
        // Se despega de arriba abajo: primero la cabeza, luego los brazos y al final las piernas.
        float f = g.fuera(), alto = tramo(f, 0, 0.55F), medio = tramo(f, 0.2F, 0.8F), bajo = tramo(f, 0.45F, 1), t = g.edad();
        raiz.escala(mezcla(1.06F, 1, bajo), 1, mezcla(0.09F, 1, medio));
        raiz.mueve(0, 0, mezcla(Empapelado.ANCHO * 8 - 0.3F, 0, medio));
        float mueve = Math.min(1, g.prisa()) * bajo, w = g.paso() * 0.75F, golpe = Mth.sin(Mth.sqrt(g.golpe()) * Mth.PI);
        cadera.mueve(0, mezcla(0, 1.2F + Math.abs(Mth.cos(w)) * 1.2F * mueve, bajo), 0);
        torso.gira(alto * (16 + 8 * mueve), 0, Mth.sin(w) * 5 * mueve);
        pecho.gira(alto * 24 + golpe * 10, Mth.sin(w) * 9 * mueve, 0);
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? -1 : 1, c = Mth.cos(w + i * Mth.PI);
            muslo[i].gira(mezcla(0, -22 + c * 44 * mueve, bajo), 0, -4 * s * bajo);
            canilla[i].gira(mezcla(0, 30 + Math.max(0, Mth.sin(w + i * Mth.PI)) * 34 * mueve, bajo), 0, 0);
            pie[i].gira(mezcla(80, -6, bajo), 0, 0);
        }
        // Con la cabeza ladeada y a tirones.
        cuello.gira(6 * alto, 0, 0);
        cabeza.gira(-33 * alto + g.cabeceo() * 0.7F * bajo + espasmo(t, 1) * 14 * alto, g.giro() * 0.7F * bajo + espasmo(t, 2) * 22 * alto, (13 + Mth.sin(t * 0.05F) * 5 + espasmo(t, 3) * 16) * alto);
        float boca = alto * (0.6F + 0.22F * Mth.sin(t * 0.13F) + golpe * 0.5F);
        labioI.gira(0, 88 * boca, 0);
        labioD.gira(0, -88 * boca, 0);
        frente.gira(alto * (-34 + Mth.sin(t * 0.09F) * 5), 0, 0);
        float abre = alto * (44 + Mth.sin(t * 0.11F) * 7 + mueve * 14);
        hojaI.gira(0, abre, 0);
        hojaD.gira(0, -abre * 0.75F, 0);
        // Los brazos son acordeones: recogidos cuando anda, y al pegar se estiran.
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? -1 : 1, c = Mth.cos(w + i * Mth.PI + Mth.PI);
            float pega = i == 0 ? golpe : golpe * 0.75F;
            hombro[i].gira(mezcla(0, -46 + c * 20 * mueve - pega * 52, medio), 0, medio * (-9 * s + pega * 9 * s));
            float dobla = mezcla(54, 50 + Mth.sin(t * 0.17F + i * 2) * 4 - mueve * 6 - pega * 38, medio);
            for (int k = 0; k < PLIEGUES; k++) pliegue[i][k].gira(k == 0 ? -dobla : k % 2 == 0 ? -2 * dobla : 2 * dobla, 0, 0);
            mano[i].gira(PLIEGUES % 2 == 0 ? -dobla : dobla, 0, 0);
            for (int k = 0; k < 4; k++) dedo[i][k].gira(medio * (Mth.sin(t * 0.21F + k * 1.3F + i) * 10 - pega * 25) + (1 - medio) * 14, 0, 0);
        }
        for (int k = 0; k < tiras.size(); k++) tiras.get(k).gira((Mth.sin(t * 0.12F + k * 1.7F) * 4 + mueve * 12) * medio, 0, Mth.sin(t * 0.1F + k) * 3 * medio);
        if (medio < 1) for (Pieza p : tiras) {
            p.m.xRot *= medio;
            p.m.zRot *= medio;
            p.m.visible = medio > 0.02F;
        }
    }
}
