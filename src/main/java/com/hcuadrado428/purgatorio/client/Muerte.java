package com.hcuadrado428.purgatorio.client;

import com.hcuadrado428.purgatorio.Purgatorio;
import com.hcuadrado428.purgatorio.Red;
import com.hcuadrado428.purgatorio.Sonidos;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.lwjgl.glfw.GLFW;

import java.util.UUID;

/**
 * Lo que ve quien muere: todo se oscurece, salen sus corazones, el que pierde se parte y vuelve solo a la partida. Sustituye a la
 * pantalla de muerte de vanilla mientras se juega; el que decide cuándo se reaparece es el servidor.
 */
@Mod.EventBusSubscriber(modid = Purgatorio.ID, value = Dist.CLIENT)
public final class Muerte {
    /** Milisegundos desde que se abre: cuándo empiezan a salir los corazones, cuándo tiembla el que se pierde y cuándo se parte. */
    private static final int SALEN = 250, TIEMBLA = 800, PARTE = 1250, CAE = 900;
    private static final int NEGRO = 550, PACIENCIA = 3000;
    /** Lo que se adelanta el sonido de volver: sube durante 1,75 segundos y se corta cuando se abre la pantalla. */
    private static final int VUELTA = 1300;
    private static final ResourceLocation VINETA = new ResourceLocation("textures/misc/vignette.png");

    private static Red.Caida caida;
    private static long inicio, vueltaEn, listoEn;
    private static boolean volviendo, vanilla;
    private static int latidos;
    /** Lo llena que está la barra. No acaba al reaparecer, sino cuando ya se va a ver. */
    private static float barra;

    private Muerte() {}

    /** Cuándo se le parte el corazón a quien está muriendo, para que el de arriba vaya a la vez; 0 si no hay animación. */
    static long parteEn() {
        return Minecraft.getInstance().screen instanceof Pantalla ? inicio + PARTE : 0;
    }

    static void actualizar(Red.Caida m) {
        caida = m;
    }

    // ---------------------------------------------------------------- la pantalla

    @SubscribeEvent
    public static void alAbrir(ScreenEvent.Opening e) {
        if (vanilla || !HudVidas.jugando() || !(e.getNewScreen() instanceof DeathScreen) || e.getNewScreen() instanceof Pantalla) return;
        // Vanilla la vuelve a abrir si algo la cierra: la animación sigue por donde iba.
        if (!(e.getCurrentScreen() instanceof Pantalla)) {
            inicio = Util.getMillis();
            latidos = 0;
            barra = 0F;
            caida = null;
            volviendo = false;
        }
        e.setNewScreen(new Pantalla(((DeathScreen) e.getNewScreen())));
    }

    /** Es una DeathScreen para que vanilla la cierre al reaparecer y los demás mods la traten como tal. */
    private static final class Pantalla extends DeathScreen {
        private final DeathScreen original;

        Pantalla(DeathScreen original) {
            super(original.getTitle(), false);
            this.original = original;
        }

        /** Sin botones, el ratón sobra en mitad de los corazones. */
        @Override
        protected void init() {
            raton(GLFW.GLFW_CURSOR_HIDDEN);
        }

        private void raton(int modo) {
            GLFW.glfwSetInputMode(minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, modo);
        }

        @Override
        public boolean mouseClicked(double x, double y, int boton) {
            return false;
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float pt) {
            long t = Util.getMillis() - inicio;
            fondo(g, width, height, t);
            escena(g, font, width, height, t, 1F);
            sonidos(t);
        }

        @Override
        public void tick() {
            // El servidor no contesta: que al menos se pueda pulsar el botón.
            if (Util.getMillis() - inicio < limite() + 6000) return;
            vanilla = true;
            minecraft.setScreen(original);
            vanilla = false;
        }

        @Override
        public void removed() {
            raton(GLFW.GLFW_CURSOR_NORMAL);
            if (minecraft.player == null || minecraft.player.isDeadOrDying()) return;
            volviendo = true;
            vueltaEn = Util.getMillis();
            listoEn = 0;
        }
    }

    private static int limite() {
        return caida == null ? 3000 : caida.ticks() * 50;
    }

    private static void fondo(GuiGraphics g, int w, int h, long t) {
        float rojo = Mth.clamp(1F - Math.abs(t - 120) / 400F, 0F, 1F);
        boolean eliminado = caida != null && caida.quedan() == 0;
        int fin = eliminado ? Integer.MAX_VALUE : limite();
        // Casi negro antes de que el cuerpo se deshaga en humo, que visto desde dentro tapa la pantalla.
        float a = 0.8F * Mth.clamp(t / 600F, 0F, 1F) + (eliminado ? 0.2F : 0.16F) * Mth.clamp((t - 600) / 350F, 0F, 1F);
        // Acaba en negro del todo, para que no se vea el salto al reaparecer.
        a = Math.max(a, Mth.clamp((t - fin + 450) / 400F, 0F, 1F));
        g.fill(0, 0, w, h, color(0x0A0000, a));
        if (rojo > 0F) g.fill(0, 0, w, h, color(0xB00000, rojo * 0.45F));
        float borde = Mth.clamp(t / 500F, 0F, 1F) * (0.75F + 0.25F * Mth.sin(t / 260F));
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        g.setColor(0F, borde, borde, 1F);
        g.blit(VINETA, 0, 0, -90, 0F, 0F, w, h, w, h);
        g.setColor(1F, 1F, 1F, 1F);
        RenderSystem.defaultBlendFunc();
    }

    private static void escena(GuiGraphics g, Font font, int w, int h, long t, float alfa) {
        int maximo = caida != null ? caida.maximo() : HudVidas.maximo(), quedan = caida != null ? caida.quedan() : HudVidas.vidas();
        if (maximo <= 0) return;
        float paso = Math.min(42F, (w - 40F) / maximo), escala = paso / 10.5F, cy = h / 2F - 4F, x0 = w / 2F - paso * (maximo - 1) / 2F;
        RenderSystem.enableBlend();
        for (int i = 0; i < maximo; i++) {
            float sale = Mth.clamp((t - SALEN - i * 45) / 260F, 0F, 1F);
            if (sale <= 0F) continue;
            float e = escala * rebote(sale), x = x0 + i * paso, y = cy;
            Corazones.pintar(g, Corazones.MARCO, x, y, e, alfa);
            boolean pierde = caida != null && i == quedan;
            if (i < quedan) {
                float late = quedan == 1 && t > PARTE + 300 ? 1F + 0.12F * Math.max(0F, Mth.sin(t / 150F)) : 1F;
                Corazones.pintar(g, Corazones.LLENO, x, y, e * late, alfa);
            } else if (pierde && t < PARTE) {
                float n = Mth.clamp((t - TIEMBLA) / (float) (PARTE - TIEMBLA), 0F, 1F);
                x += Mth.sin(t * 0.09F) * 2.2F * n;
                y += Mth.cos(t * 0.13F) * 1.6F * n;
                Corazones.pintar(g, Corazones.LLENO, x, y, e * (1F + 0.18F * n), alfa);
            } else {
                Corazones.pintar(g, Corazones.PERDIDO, x, y, e, alfa * (pierde ? Mth.clamp((t - PARTE) / 350F, 0F, 1F) : 0.85F));
                if (pierde) Corazones.romper(g, x, y, escala, (t - PARTE) / (float) CAE, inicio, alfa);
            }
        }
        if (caida != null) quienHaSido(g, font, w, cy - paso, Mth.clamp((t - SALEN) / 300F, 0F, 1F) * alfa);
        float sale = caida == null ? 1F : Mth.clamp((t - PARTE - 450) / 260F, 0F, 1F);
        if (sale > 0F) {
            float y = cy + paso * 0.5F + 16F;
            if (quedan == 0) {
                texto(g, font, Component.translatable("purgatorio.muerte.cero"), w / 2F, y + 6, 2.6F * rebote(sale), 0xD01818, sale * alfa);
            } else if (quedan == 1) {
                texto(g, font, Component.translatable("purgatorio.muerte.una"), w / 2F, y + 4, 2F * rebote(sale) * (1F + 0.03F * Mth.sin(t / 150F)), 0xFF3030, sale * alfa);
                texto(g, font, Component.translatable("purgatorio.muerte.una.sub"), w / 2F, y + 22, 1F, 0xB0B0B0, sale * alfa);
            } else {
                texto(g, font, Component.translatable("purgatorio.muerte.quedan", quedan), w / 2F, y, 1.4F * rebote(sale), 0xFFFFFF, sale * alfa);
            }
        }
        if (caida != null && quedan > 0) {
            barra = Math.max(barra, avance(t));
            int x = w / 2 - 60, y = h - 34;
            texto(g, font, Component.translatable("purgatorio.muerte.vuelta"), w / 2F, y - 8, 1F, 0xA0A0A0, Mth.clamp((t - SALEN) / 300F, 0F, 1F) * alfa);
            g.fill(x, y, x + 120, y + 2, color(0xFFFFFF, 0.15F * alfa));
            g.fill(x, y, x + Math.round(120 * barra), y + 2, color(0xC03030, 0.9F * alfa));
        }
        RenderSystem.disableBlend();
    }

    /** Hasta reaparecer se sabe lo que falta; después, lo que tarde en cargar el sitio, así que se acerca al final sin llegar. */
    private static float avance(long t) {
        float ida = 0.8F * Mth.clamp(t / (float) limite(), 0F, 1F);
        if (!volviendo) return ida;
        long ahora = Util.getMillis();
        if (listoEn > 0) return Mth.lerp(Mth.clamp((ahora - listoEn) / 180F, 0F, 1F), barra, 1F);
        return 0.8F + 0.17F * (1F - (float) Math.exp(-(ahora - vueltaEn) / 700F));
    }

    /** La cara del que te ha matado y con qué. Los objetos no se pueden dibujar medio transparentes: entran y salen de golpe. */
    private static void quienHaSido(GuiGraphics g, Font font, int w, float y, float alfa) {
        if (alfa < 0.05F || caida.quien().getString().isEmpty()) return;
        Component t = Component.translatable("purgatorio.muerte.por", caida.quien());
        boolean cara = !caida.asesino().equals(Red.NADIE), arma = !caida.con().isEmpty();
        int ancho = font.width(t) + (cara ? 20 : 0) + (arma ? 20 : 0), x = (w - ancho) / 2, yy = Math.round(y) - 10;
        if (cara) {
            g.setColor(1F, 1F, 1F, alfa);
            PlayerFaceRenderer.draw(g, piel(caida.asesino()), x, yy, 14);
            g.setColor(1F, 1F, 1F, 1F);
            RenderSystem.enableBlend();
            x += 20;
        }
        g.drawString(font, t, x, yy + 3, color(0xE0E0E0, alfa));
        if (arma && alfa > 0.5F) g.renderItem(caida.con(), x + font.width(t) + 4, yy - 1);
    }

    private static void sonidos(long t) {
        if (latidos == 0) suena(SoundEvents.WARDEN_HEARTBEAT, 0.9F, 1F);
        if (latidos == 0 || latidos == 1 && t >= TIEMBLA) {
            if (latidos == 1) suena(SoundEvents.WARDEN_HEARTBEAT, 1.1F, 1F);
            latidos++;
        }
        if (latidos == 2 && t >= PARTE && caida != null) {
            latidos = 3;
            suena(Sonidos.CORAZON, 1F, 1F);
        }
        if (latidos == 3 && t >= PARTE + 450) {
            latidos = 4;
            if (caida.quedan() == 0) suena(Sonidos.ELIMINADO, 1F, 1F);
            else if (caida.quedan() == 1) suena(Sonidos.ULTIMA, 1F, 0.9F);
        }
        if (latidos == 4 && caida.quedan() > 0 && t >= limite() - VUELTA) {
            latidos = 5;
            suena(Sonidos.VUELTA, 1F, 0.7F);
        }
    }

    // ---------------------------------------------------------------- la vuelta

    /** Negro hasta que hay suelo dibujado, y se aclara poco a poco. */
    @SubscribeEvent
    public static void alDibujar(RenderGuiEvent.Post e) {
        if (!volviendo) return;
        Minecraft mc = Minecraft.getInstance();
        long ahora = Util.getMillis();
        if (mc.player == null || mc.level == null) return;
        if (listoEn == 0 && (ahora - vueltaEn > PACIENCIA || ahora - vueltaEn > 150 && mc.levelRenderer.isChunkCompiled(mc.player.blockPosition()))) listoEn = ahora;
        // Primero se llena la barra y entonces se aclara.
        float a = listoEn == 0 ? 1F : Math.min(1F, 1F - (ahora - listoEn - 180) / (float) NEGRO);
        if (a <= 0F) {
            volviendo = false;
            return;
        }
        int w = e.getWindow().getGuiScaledWidth(), h = e.getWindow().getGuiScaledHeight();
        // Por delante de los objetos de la barra, que se dibujan con profundidad.
        e.getGuiGraphics().pose().pushPose();
        e.getGuiGraphics().pose().translate(0F, 0F, 900F);
        e.getGuiGraphics().fill(0, 0, w, h, color(0x0A0000, a));
        escena(e.getGuiGraphics(), mc.font, w, h, ahora - inicio, a);
        e.getGuiGraphics().pose().popPose();
    }

    @SubscribeEvent
    public static void alDesconectar(ClientPlayerNetworkEvent.LoggingOut e) {
        caida = null;
        volviendo = false;
    }

    // ---------------------------------------------------------------- utilidades

    /** Se pasa un poco y vuelve. */
    static float rebote(float t) {
        float u = t - 1F;
        return 1F + 2.7F * u * u * u + 1.7F * u * u;
    }

    static int color(int rgb, float alfa) {
        return Mth.clamp((int) (alfa * 255), 0, 255) << 24 | rgb;
    }

    private static void texto(GuiGraphics g, Font font, Component t, float x, float y, float escala, int rgb, float alfa) {
        // Por debajo de 4 la fuente lo toma por opaco.
        if (alfa < 0.03F || escala <= 0F) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0F);
        g.pose().scale(escala, escala, 1F);
        g.drawString(font, t, -font.width(t) / 2, -4, color(rgb, alfa));
        g.pose().popPose();
    }

    static ResourceLocation piel(UUID id) {
        Minecraft mc = Minecraft.getInstance();
        PlayerInfo i = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(id);
        return i == null ? DefaultPlayerSkin.getDefaultSkin(id) : i.getSkinLocation();
    }

    static void suena(SoundEvent s, float tono, float volumen) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, tono, volumen));
    }
}
