package com.hcuadrado428.purgatorio.client.monstruos;

import com.hcuadrado428.purgatorio.Purgatorio;
import com.hcuadrado428.purgatorio.monstruos.Monstruo;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Un cuerpo de cajas. Cada una tiene su hueco en la textura, que se reparte solo: las que se llaman igual y miden lo mismo lo comparten.
 * Las texturas están pintadas para ese reparto: si cambian las cajas, sus medidas o su orden, hay que volver a pintarlas.
 */
public abstract class Muneco<T extends Monstruo> extends EntityModel<T> {
    /** Lado de la textura. */
    static final int LADO = 128;

    /** La textura de un bloque de Minecraft, y su tinte: para pasar por él. */
    public record Tela(ResourceLocation textura, int color) {
        static Tela de(String bloque, int color) {
            return new Tela(new ResourceLocation("textures/block/" + bloque + ".png"), color);
        }
    }

    /** Cómo está el bicho en este fotograma. {@code fuera} va de 0, escondido, a 1. {@code golpe}, de 0 a 1 mientras ataca. */
    public record Gesto(float fuera, float paso, float prisa, float edad, float giro, float cabeceo, float golpe) {}

    protected static final class Pieza {
        private final Muneco<?> todo;
        final ModelPart m;
        private final boolean suelo;
        private final Map<String, ModelPart> hijas = new HashMap<>();

        private Pieza(Muneco<?> todo, boolean suelo, List<ModelPart.Cube> cajas, float x, float y, float z) {
            this.todo = todo;
            this.suelo = suelo;
            m = new ModelPart(cajas, hijas);
            m.setInitialPose(PartPose.offset(x, y, z));
            m.resetPose();
            todo.piezas.add(this);
        }

        private Pieza con(boolean suelo, List<ModelPart.Cube> cajas, float x, float y, float z) {
            Pieza p = new Pieza(todo, suelo, cajas, x, y, z);
            hijas.put("p" + hijas.size(), p.m);
            return p;
        }

        /** Un sitio donde girar, sin nada. */
        Pieza eje(float x, float y, float z) {
            return con(false, List.of(), x, y, z);
        }

        /** Una parte que cuelga de esta. Cada caja son seis números: esquina y tamaño. */
        Pieza hija(String piel, float x, float y, float z, float... cajas) {
            return con(false, todo.cajas(piel, cajas), x, y, z);
        }

        /** Lo mismo, hecha del bloque por el que se hace pasar. */
        Pieza delSitio(float x, float y, float z, float... cajas) {
            return con(true, todo.cajas(null, cajas), x, y, z);
        }

        /** Solo la cara de abajo de una caja del sitio, con la textura empezando en ese punto para que case con la de los bloques de al lado. */
        Pieza bajoDelSitio(int u, int v, float x, float z, float ancho, float fondo) {
            return con(true, List.of(new ModelPart.Cube(u, v, x, 0, z, ancho, 0, fondo, 0, 0, 0, false, LADO, LADO, Set.of(Direction.UP))), 0, 0, 0);
        }

        /** Una lámina sin grosor, que puede tener agujeros. Cuelga hacia abajo desde ese punto. */
        Pieza lamina(String piel, float x, float y, float z, float dx, int ancho, int alto) {
            int[] h = todo.hueco(piel, ancho, alto, 0, true);
            return con(false, List.of(new ModelPart.Cube(h[0], h[1], dx, 0, 0, ancho, alto, 0, 0, 0, 0, false, LADO, LADO, Set.of(Direction.NORTH))), x, y, z);
        }

        /** Con qué giro está de reposo, en grados. */
        Pieza de(float x, float y, float z) {
            PartPose p = m.getInitialPose();
            m.setInitialPose(PartPose.offsetAndRotation(p.x, p.y, p.z, x * Mth.DEG_TO_RAD, y * Mth.DEG_TO_RAD, z * Mth.DEG_TO_RAD));
            m.resetPose();
            return this;
        }

        /** Le suma ese giro, en grados. */
        void gira(float x, float y, float z) {
            m.xRot += x * Mth.DEG_TO_RAD;
            m.yRot += y * Mth.DEG_TO_RAD;
            m.zRot += z * Mth.DEG_TO_RAD;
        }

        void mueve(float x, float y, float z) {
            m.x += x;
            m.y += y;
            m.z += z;
        }

        void escala(float x, float y, float z) {
            m.xScale = x;
            m.yScale = y;
            m.zScale = z;
        }
    }

    // ---------------------------------------------------------------- reparto de la textura

    /** Dónde va cada piel: esquina, medidas y si es lámina. */
    final Map<String, int[]> pieles = new LinkedHashMap<>();
    /** Estantes de la textura: altura a la que empieza, lo que mide de alto y hasta dónde está lleno. */
    private final List<int[]> estantes = new ArrayList<>();

    private int[] hueco(String piel, int w, int h, int d, boolean lamina) {
        return pieles.computeIfAbsent(piel + ":" + w + ":" + h + ":" + d, k -> {
            int ancho = lamina ? w : 2 * (w + d), alto = h + d;
            int[] mejor = null;
            for (int[] e : estantes) if (e[1] >= alto && e[2] + ancho <= LADO && (mejor == null || e[1] < mejor[1])) mejor = e;
            int fin = estantes.isEmpty() ? 0 : estantes.get(estantes.size() - 1)[0] + estantes.get(estantes.size() - 1)[1];
            if ((mejor == null || mejor[1] > alto + 3) && fin + alto <= LADO) estantes.add(mejor = new int[]{fin, alto, 0});
            if (mejor == null) throw new IllegalStateException("No cabe " + k + " en la textura de " + getClass().getSimpleName());
            int[] r = {mejor[2], mejor[0], w, h, d, lamina ? 1 : 0};
            mejor[2] += ancho;
            return r;
        });
    }

    /** Las medidas que no son enteras se dibujan con los píxeles de la entera más cercana. */
    private List<ModelPart.Cube> cajas(String piel, float... c) {
        List<ModelPart.Cube> l = new ArrayList<>();
        for (int k = 0; k + 5 < c.length; k += 6) {
            int w = Math.max(1, Math.round(c[k + 3])), h = Math.max(1, Math.round(c[k + 4])), d = Math.max(1, Math.round(c[k + 5]));
            float gx = (c[k + 3] - w) / 2, gy = (c[k + 4] - h) / 2, gz = (c[k + 5] - d) / 2;
            // Las del sitio se repiten sin más; solo cambian de punto de partida.
            int[] q = piel == null ? new int[]{l.size() * 5, l.size() * 3} : hueco(piel, w, h, d, false);
            l.add(new ModelPart.Cube(q[0], q[1], c[k] + gx, c[k + 1] + gy, c[k + 2] + gz, w, h, d, gx, gy, gz, false, LADO, LADO, EnumSet.allOf(Direction.class)));
        }
        return l;
    }

    // ---------------------------------------------------------------- pintar

    private final List<Pieza> piezas = new ArrayList<>();
    protected final Pieza raiz = new Pieza(this, false, List.of(), 0, 0, 0);
    private final ResourceLocation piel, luces;
    private float brillo = 1, tono = 1;
    private boolean tapado;
    /** Hacia dónde mira, en grados. */
    private float rumbo;

    protected Muneco(String nombre) {
        piel = new ResourceLocation(Purgatorio.ID, "textures/entity/" + nombre + ".png");
        luces = new ResourceLocation(Purgatorio.ID, "textures/entity/" + nombre + "_luz.png");
    }

    public ResourceLocation piel() {
        return piel;
    }

    /** Coloca las partes. */
    protected abstract void posar(Gesto g);

    /** Cuánto brilla lo que brilla, de 0 a 1. */
    protected float brillo(Gesto g) {
        return 1;
    }

    /** El bloque por el que se hace pasar. */
    protected abstract Tela sitio();

    /** Si ahora mismo se tapa entero con él. */
    protected boolean tapado(Gesto g) {
        return false;
    }

    public final void preparar(Gesto g) {
        for (Pieza p : piezas) {
            p.m.resetPose();
            p.m.visible = true;
            p.escala(1, 1, 1);
        }
        posar(g);
        brillo = brillo(g);
        tapado = tapado(g);
        tono = tono(g);
    }

    @Override
    public void setupAnim(T e, float paso, float prisa, float edad, float giro, float cabeceo) {
        rumbo = e.yBodyRot;
        preparar(new Gesto(e.fuera(edad - e.tickCount), paso, prisa, edad + e.getId() * 37, giro, cabeceo, attackTime));
    }

    /** Lo pinta la capa de {@link Dibujante}, que son varias pasadas. */
    @Override
    public void renderToBuffer(PoseStack pila, VertexConsumer v, int luz, int capa, float r, float g, float b, float a) {}

    public interface Tinta {
        /** {@code luz}: con brillo propio. */
        VertexConsumer de(ResourceLocation textura, boolean luz);
    }

    public final void pintar(PoseStack pila, Tinta tinta, int luz, int capa) {
        Tela t = sitio();
        float r = (t.color >> 16 & 255) / 255F * tono, g = (t.color >> 8 & 255) / 255F * tono, b = (t.color & 255) / 255F * tono;
        if (solo(true, tapado)) raiz.m.render(pila, new ComoBloque(tinta.de(t.textura, false), pila.last().normal()), luzSitio(luz), capa, r, g, b, 1);
        if (tapado) return;
        solo(false, true);
        raiz.m.render(pila, tinta.de(piel, false), luz, capa, 1, 1, 1, 1);
        if (brillo > 0.02F) raiz.m.render(pila, tinta.de(luces, true), net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, capa, brillo, brillo, brillo, 1);
    }

    /** Con qué luz se ve lo que está hecho del bloque: la del sitio, si no la da él. */
    protected int luzSitio(int luz) {
        return luz;
    }

    /** Cuánto se aclara u oscurece lo que está hecho del bloque. */
    protected float tono(Gesto g) {
        return 1;
    }

    /** Deja a la vista solo las partes hechas del sitio, solo las otras o todas. */
    private boolean solo(boolean delSitio, boolean suyas) {
        boolean hay = false;
        for (Pieza p : piezas) hay |= !(p.m.skipDraw = p.suelo ? !delSitio : !suyas);
        return hay;
    }

    /**
     * Hace que una caja se vea igual que un bloque: textura que se repite cada 16 píxeles y las sombras de los bloques, que
     * van por caras y no por dónde da la luz.
     */
    private final class ComoBloque implements VertexConsumer {
        private final VertexConsumer v;
        private final Vector3f arriba, frente, lado;
        private final float f, l;

        ComoBloque(VertexConsumer v, Matrix3f m) {
            this.v = v;
            arriba = m.transform(new Vector3f(0, -1, 0));
            frente = m.transform(new Vector3f(0, 0, -1));
            lado = m.transform(new Vector3f(1, 0, 0));
            float s = Mth.sin(rumbo * Mth.DEG_TO_RAD);
            f = 0.8F - 0.2F * s * s;
            l = 0.6F + 0.2F * s * s;
        }

        @Override
        public void vertex(float x, float y, float z, float r, float g, float b, float a, float tu, float tv, int capa, int luz, float nx, float ny, float nz) {
            float p = arriba.dot(nx, ny, nz), q = frente.dot(nx, ny, nz), w = lado.dot(nx, ny, nz), s = (p * p * (p > 0 ? 1 : 0.5F) + q * q * f + w * w * l) / Math.max(1E-6F, p * p + q * q + w * w);
            // Con la normal hacia arriba el juego no añade más sombra.
            v.vertex(x, y, z, r * s, g * s, b * s, a, tu * LADO / 16, -tv * LADO / 16, capa, luz, arriba.x, arriba.y, arriba.z);
        }

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            return v.vertex(x, y, z);
        }

        @Override
        public VertexConsumer color(int r, int g, int b, int a) {
            return v.color(r, g, b, a);
        }

        @Override
        public VertexConsumer uv(float x, float y) {
            return v.uv(x, y);
        }

        @Override
        public VertexConsumer overlayCoords(int x, int y) {
            return v.overlayCoords(x, y);
        }

        @Override
        public VertexConsumer uv2(int x, int y) {
            return v.uv2(x, y);
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            return v.normal(x, y, z);
        }

        @Override
        public void endVertex() {
            v.endVertex();
        }

        @Override
        public void defaultColor(int r, int g, int b, int a) {
            v.defaultColor(r, g, b, a);
        }

        @Override
        public void unsetDefaultColor() {
            v.unsetDefaultColor();
        }
    }

    // ---------------------------------------------------------------- cuentas

    /** De 0 a 1 mientras {@code f} va de {@code a} a {@code b}, con arranque y frenada suaves. */
    static float tramo(float f, float a, float b) {
        float t = Mth.clamp((f - a) / (b - a), 0, 1);
        return t * t * (3 - 2 * t);
    }

    static float mezcla(float a, float b, float t) {
        return a + (b - a) * t;
    }

    /** Un espasmo de vez en cuando, entre -1 y 1. */
    static float espasmo(float edad, int cual) {
        int n = Mth.floor(edad / 2.5F);
        long h = (n * 341873128712L + cual * 132897987541L) * 6364136223846793005L;
        return (h >>> 40 & 7) != 0 ? 0 : (h >>> 44 & 255) / 127.5F - 1;
    }
}
