package com.hcuadrado428.purgatorio.client.monstruos;

import com.hcuadrado428.purgatorio.monstruos.Lampara;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/** Una lámpara del techo: dos bloques de ranaluz, como las demás. Se dobla por la mitad como un cepo, con cristales rotos por dientes, y anda con patas de cable. */
public final class ModeloLampara extends Muneco<Lampara> {
    private final Pieza cuerpo, cuello, motor, garganta;
    private final Pieza[] hoja = new Pieza[2], caja = new Pieza[2], grietas = new Pieza[2], cable = new Pieza[9];
    private final List<Pieza> dientes = new ArrayList<>();
    private final Pieza[][] pata = new Pieza[6][3];
    private final Tela techo;

    /** Según de qué piso sea. */
    public ModeloLampara(boolean almacen) {
        super(almacen ? "lampara_blanca" : "lampara");
        techo = Tela.de(almacen ? "pearlescent_froglight_top" : "ochre_froglight_top", 0xFFFFFF);
        cuerpo = raiz.eje(0, 9, 3);
        motor = cuerpo.hija("motor", 0, 0, 0, -5, -3, -1, 10, 6, 7);
        motor.hija("tapa", 0, -3, 2.5F, -3, -1, -2, 6, 1, 4);
        cuello = cuerpo.eje(0, 0, -2);
        garganta = cuello.hija("garganta", 0, 0, 0, -6, -1.5F, -3, 12, 3, 4);
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? 1 : -1, z = i == 0 ? 0 : -8;
            // Media lámpara: la caja por detrás, y por dentro la ranaluz, con la textura en el mismo sitio que la de los bloques.
            hoja[i] = cuello.eje(0, 0, -2.5F);
            caja[i] = hoja[i].hija("hoja", 0, 0, 0, -16, -3, z, 32, 2.96F, 8);
            hoja[i].bajoDelSitio(8, i == 0 ? 0 : 8, -16, z, 32, 8);
            grietas[i] = hoja[i].lamina("grietas", 0, 0.05F, i == 0 ? 0 : -8, -16, 32, 8).de(90, 0, 0);
            dientes.add(hoja[i].lamina(i == 0 ? "cristales_a" : "cristales_b", 0, -0.2F, 7.6F * s, -16, 32, 7).de(-10 * s, 0, 0));
            for (int j = -1; j <= 1; j += 2) dientes.add(hoja[i].lamina("cristales_l", 15.6F * j, -0.2F, z + 4, -4, 8, 5).de(0, j * s > 0 ? 90 : -90, 0));
        }
        // Tres cables arrancados del techo.
        for (int k = 0; k < 9; k++) cable[k] = (k % 3 == 0 ? cuerpo : cable[k - 1]).hija(k % 3 == 2 ? "cable_punta" : k / 3 == 1 ? "cable_rojo" : "cable", k % 3 == 0 ? (k / 3 - 1) * 3.4F : 0, k % 3 == 0 ? -3 : -4.7F, k % 3 == 0 ? 3 : 0, -0.5F, -5, -0.5F, 1, 5, 1);
        for (int k = 0; k < 6; k++) {
            float s = k % 2 == 0 ? -1 : 1;
            pata[k][0] = cuerpo.hija("anca", 5 * s, 0.5F, (k / 2 - 1) * 2.4F + 2, s < 0 ? -3 : 0, -1, -1, 3, 2, 2);
            pata[k][1] = pata[k][0].hija("femur", 2.6F * s, 0, 0, s < 0 ? -13 : 0, -0.9F, -0.9F, 13, 1.8F, 1.8F);
            pata[k][1].hija("rodilla", 13 * s, 0, 0, -1.5F, -1.5F, -1.5F, 3, 3, 3);
            pata[k][2] = pata[k][1].hija("tibia", 13 * s, 0, 0, s < 0 ? -11 : 0, -0.7F, -0.7F, 11, 1.4F, 1.4F);
            pata[k][2].hija("punta", 11 * s, 0, 0, s < 0 ? -11 : 0, -0.45F, -0.45F, 11, 0.9F, 0.9F);
        }
    }

    @Override
    protected Tela sitio() {
        return techo;
    }

    /** La de un bloque que da luz. */
    @Override
    protected int luzSitio(int luz) {
        return LightTexture.pack(15, 0);
    }

    /** Escondida luce como las demás, y solo muy de vez en cuando falla un instante. En marcha, parpadea. */
    @Override
    protected float tono(Gesto g) {
        if (g.fuera() > 0) return 0.35F + 0.65F * brillo(g);
        int n = Mth.floor(g.edad() / 60);
        float t = g.edad() % 60;
        return Math.floorMod(n * 7919 + n * n * 31, 7) == 0 && (t < 2 || t > 4 && t < 7) ? 0.55F : 1;
    }

    @Override
    protected float brillo(Gesto g) {
        if (g.fuera() <= 0) return 1;
        // Escondida luce como las demás; en marcha, parpadea.
        float e = espasmo(g.edad(), 9);
        return Math.min(1, Mth.clamp(1 - Math.abs(e) * 1.1F, 0, 1) + (g.golpe() > 0 ? 0.6F : 0));
    }

    @Override
    protected void posar(Gesto g) {
        float f = g.fuera(), cae = tramo(f, 0, 0.35F), sale = tramo(f, 0.25F, 1), t = g.edad(), w = g.paso() * 1.5F, mueve = Math.min(1, g.prisa() * 1.4F) * sale;
        float golpe = Mth.sin(Mth.sqrt(g.golpe()) * Mth.PI), escondida = 24 - Lampara.ALTO * 16 + 0.1F;
        cuerpo.mueve(0, mezcla(escondida - 9, Mth.sin(t * 0.25F) * 0.5F - Math.abs(Mth.sin(w)) * 0.8F * mueve - golpe * 2, sale), mezcla(1.5F, -golpe * 5, sale));
        cuerpo.gira(golpe * 12 * sale, 0, Mth.sin(w * 0.5F) * 4 * mueve);
        cuello.gira(mezcla(0, -68 + g.cabeceo() * 0.4F, sale), g.giro() * 0.4F * sale, espasmo(t, 4) * 12 * sale);
        // Plana es una lámpara; doblada, una boca.
        float cierra = sale * (38 + Mth.sin(t * 0.35F) * 7 + Math.max(0, espasmo(t, 5)) * 28 + golpe * 44);
        hoja[0].gira(-cierra, 0, 0);
        hoja[1].gira(cierra, 0, 0);
        float d = Math.max(0.01F, tramo(f, 0.3F, 0.7F));
        for (Pieza p : dientes) {
            p.escala(1, d, 1);
            p.m.visible = d > 0.02F;
        }
        // Colgada del techo no se ve nada más que la luz.
        motor.m.visible = garganta.m.visible = f > 0.02F;
        for (Pieza p : caja) p.m.visible = f > 0.02F;
        for (Pieza p : grietas) p.m.visible = d > 0.02F;
        // Escondida, lo de detrás está metido en el techo.
        motor.mueve(0, (sale - 1) * 5, 0);
        garganta.mueve(0, (sale - 1) * 5, 0);
        for (int k = 0; k < 9; k++) {
            cable[k].escala(1, k % 3 == 0 ? Math.max(0.01F, sale) : 1, 1);
            cable[k].gira((k % 3 == 0 ? -20 : -34) + Mth.sin(t * 0.2F + k) * 9 - mueve * 12, 0, (k / 3 - 1) * 14 + Mth.sin(t * 0.17F + k * 2) * 7);
        }
        for (int k = 0; k < 6; k++) {
            float s = k % 2 == 0 ? -1 : 1, fase = w + (k % 2 == k / 2 % 2 ? 0 : Mth.PI), alza = Math.max(0, Mth.sin(fase)) * mueve, va = Mth.cos(fase) * mueve;
            // Recogidas dentro del techo, y fuera como las de una araña.
            pata[k][0].gira(0, s * ((k / 2 - 1) * -38 + va * 24) * sale, 0);
            pata[k][1].gira(0, 0, s * mezcla(-80, -38 - alza * 22 - espasmo(t, 10 + k) * 5, sale));
            pata[k][2].gira(0, 0, s * mezcla(150, 112 + alza * 16, sale));
        }
        for (Pieza[] p : pata) p[0].m.visible = cae > 0.02F;
        for (int k = 0; k < 9; k += 3) cable[k].m.visible = sale > 0.02F;
        for (Pieza[] p : pata) p[0].escala(Math.max(0.01F, cae), Math.max(0.01F, cae), Math.max(0.01F, cae));
    }
}
