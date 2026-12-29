package com.hcuadrado428.purgatorio.client;

import com.hcuadrado428.purgatorio.Red;
import com.hcuadrado428.purgatorio.Red.Accion;
import com.hcuadrado428.purgatorio.Red.Fila;
import com.hcuadrado428.purgatorio.Red.Tipo;
import com.hcuadrado428.purgatorio.Rol;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Panel de administración: rango y vidas de cada jugador, y botón de iniciar o detener. */
public class PantallaPanel extends Screen {
    private Red.Panel datos;
    private Lista lista;
    private Button principal;

    public PantallaPanel(Red.Panel datos) {
        super(Component.translatable("purgatorio.panel.titulo"));
        this.datos = datos;
    }

    @Override
    protected void init() {
        double scroll = lista == null ? 0 : lista.getScrollAmount();
        lista = addRenderableWidget(new Lista());
        principal = addRenderableWidget(Button.builder(Component.empty(), b -> pulsarPrincipal())
                .bounds(width / 2 - 154, height - 28, 100, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("purgatorio.panel.control"), b -> minecraft.setScreen(new PantallaControl(this)))
                .bounds(width / 2 - 50, height - 28, 100, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(width / 2 + 54, height - 28, 100, 20).build());
        actualizar(datos);
        lista.setScrollAmount(scroll);
        Red.alServidor(new Accion(Tipo.MIRAR));
    }

    void actualizar(Red.Panel nuevo) {
        datos = nuevo;
        principal.setMessage(Component.translatable(parado() ? "purgatorio.panel.iniciar"
                : datos.enMarcha() ? "purgatorio.panel.detener" : "purgatorio.panel.cancelar"));
        double scroll = lista.getScrollAmount();
        lista.poner(datos.filas());
        lista.setScrollAmount(scroll);
    }

    private boolean parado() {
        return !datos.enMarcha() && datos.cuentaAtras() < 0;
    }

    private void pulsarPrincipal() {
        if (!datos.enMarcha()) {
            Red.alServidor(new Accion(parado() ? Tipo.INICIAR : Tipo.DETENER));
            return;
        }
        minecraft.setScreen(new ConfirmScreen(si -> {
            if (si) Red.alServidor(new Accion(Tipo.DETENER));
            minecraft.setScreen(this);
        }, Component.translatable("purgatorio.panel.confirmar"), Component.translatable("purgatorio.panel.confirmar.detalle")));
    }

    @Override
    public void removed() {
        Red.alServidor(new Accion(Tipo.CERRAR));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        g.drawCenteredString(font, title, width / 2, 8, 0xFFFFFF);
        Component estado = datos.enMarcha() ? Component.translatable("purgatorio.estado.en_marcha").withStyle(ChatFormatting.RED)
                : parado() ? Component.translatable("purgatorio.estado.parado").withStyle(ChatFormatting.GRAY)
                : Component.translatable("purgatorio.estado.cuenta", datos.cuentaAtras()).withStyle(ChatFormatting.GOLD);
        g.drawCenteredString(font, estado, width / 2, 20, 0xFFFFFF);
    }

    private class Lista extends ContainerObjectSelectionList<Entrada> {
        Lista() {
            super(PantallaPanel.this.minecraft, PantallaPanel.this.width, PantallaPanel.this.height, 34, PantallaPanel.this.height - 36, 24);
        }

        void poner(List<Fila> filas) {
            replaceEntries(filas.stream().map(Entrada::new).toList());
        }

        @Override
        public int getRowWidth() {
            return Math.min(380, width - 24);
        }

        @Override
        protected int getScrollbarPosition() {
            return width / 2 + getRowWidth() / 2 + 4;
        }
    }

    private class Entrada extends ContainerObjectSelectionList.Entry<Entrada> {
        private static final int[] ANCHOS = {52, 40, 72};
        private final Fila fila;
        private final List<AbstractWidget> botones = new ArrayList<>();
        private final Button menos;
        private final Button mas;

        Entrada(Fila fila) {
            this.fila = fila;
            for (Rol rol : Rol.values()) {
                boolean puesto = rol == fila.rol();
                MutableComponent texto = rol.nombre().copy();
                Button b = Button.builder(puesto ? texto.withStyle(ChatFormatting.YELLOW) : texto,
                        x -> Red.alServidor(new Accion(Tipo.ROL, fila.id(), rol.ordinal()))).size(ANCHOS[rol.ordinal()], 20).build();
                b.active = !puesto;
                botones.add(b);
            }
            boolean editable = datos.enMarcha() && fila.rol().afectado();
            menos = Button.builder(Component.literal("-"), x -> vidas(-1)).size(16, 20).build();
            menos.active = editable && fila.vidas() > 1;
            mas = Button.builder(Component.literal("+"), x -> vidas(1)).size(16, 20).build();
            mas.active = editable && fila.vidas() < fila.maximo();
            botones.add(menos);
            botones.add(mas);
        }

        private void vidas(int cambio) {
            Red.alServidor(new Accion(Tipo.VIDAS, fila.id(), fila.vidas() + cambio));
        }

        @Override
        public void render(GuiGraphics g, int indice, int y, int x, int ancho, int alto, int mx, int my, boolean encima, float pt) {
            int derecha = x + ancho - 4;
            mas.setPosition(derecha - 16, y);
            menos.setPosition(derecha - 62, y);
            boolean fuera = datos.enMarcha() && fila.rol().afectado() && fila.vidas() <= 0;
            Component vidas = !fila.rol().afectado() ? Component.literal("-")
                    : Component.literal(fila.vidas() + "/" + fila.maximo()).withStyle(fuera ? ChatFormatting.RED : ChatFormatting.WHITE);
            g.drawCenteredString(font, vidas, derecha - 31, y + 6, 0xA0A0A0);

            int bx = derecha - 70;
            for (int i = ANCHOS.length - 1; i >= 0; i--) {
                bx -= ANCHOS[i];
                botones.get(i).setPosition(bx, y);
            }

            PlayerInfo info = minecraft.getConnection() == null ? null : minecraft.getConnection().getPlayerInfo(fila.id());
            ResourceLocation piel = info != null ? info.getSkinLocation() : DefaultPlayerSkin.getDefaultSkin(fila.id());
            PlayerFaceRenderer.draw(g, piel, x + 2, y + 2, 16);
            int color = fuera ? 0xFF5555 : fila.conectado() ? 0xFFFFFF : 0x808080;
            g.drawString(font, font.plainSubstrByWidth(fila.nombre(), bx - x - 26), x + 22, y + 6, color);
            for (AbstractWidget b : botones) b.render(g, mx, my, pt);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return botones;
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return botones;
        }
    }
}
