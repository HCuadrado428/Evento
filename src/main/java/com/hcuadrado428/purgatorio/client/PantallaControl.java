package com.hcuadrado428.purgatorio.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Botones para lo que se lanza a mano. Cada uno ejecuta el comando, que ya comprueba los permisos. */
public class PantallaControl extends Screen {
    private static final int ALTO = 22;
    private final Screen anterior;
    private String tamano = "600", segundos = "300", cantidad = "10";
    private String mob = "mezcla";
    private int x0, y;

    PantallaControl(Screen anterior) {
        super(Component.translatable("purgatorio.control.titulo"));
        this.anterior = anterior;
    }

    @Override
    protected void init() {
        x0 = width / 2 - 155;
        y = 26;
        fila(b("preparar", "preparar", 100), b("arena", "arena", 100), b("volver", "arena volver", 100));

        EditBox tam = caja(tamano, "tamano", x0 + 62, 44), seg = caja(segundos, "segundos", x0 + 110, 44);
        tam.setResponder(s -> tamano = s);
        seg.setResponder(s -> segundos = s);
        addRenderableWidget(accion("zona_cerrar", () -> "zona cerrar " + numero(tamano) + " " + numero(segundos), x0 + 158, 74));
        addRenderableWidget(accion("zona_centro", () -> "zona centro " + numero(tamano), x0 + 236, 74));
        y += ALTO;

        etiquetada(b("cofres_reponer", "cofres reponer", 62), b("botin", "cofres botin", 56), b("botin_armas", "cofres botin armas", 50), b("herramienta", "cofres herramienta", 68));

        CycleButton<String> tipo = CycleButton.<String>builder(t -> Component.translatable("purgatorio.mob." + t))
                .withValues(List.of("mezcla", "zombi", "esqueleto", "arana", "creeper", "elite")).withInitialValue(mob).displayOnlyValue()
                .create(x0 + 62, y, 70, 20, Component.translatable("purgatorio.control.mobs"), (c, v) -> mob = v);
        addRenderableWidget(tipo);
        EditBox can = caja(cantidad, "cantidad", x0 + 136, 30);
        can.setResponder(s -> cantidad = s);
        addRenderableWidget(accion("mobs_oleada", () -> "mobs oleada " + mob + " " + numero(cantidad), x0 + 170, 46));
        addRenderableWidget(accion("mobs_mantener", () -> "mobs mantener " + numero(cantidad), x0 + 218, 50));
        addRenderableWidget(accion("mobs_limpiar", () -> "mobs limpiar", x0 + 270, 40));
        y += ALTO;

        fila(b("suministro", "suministro", 100), b("revelar", "revelar 10", 100), b("gracia", "gracia 0", 100));
        fila(b("cuevas_cerrar", "cuevas cerrar 5", 100), b("caliente", "caliente azar", 100), b("fauna", "mobs naturales", 100));
        fila(b("pausa", "pausa", 100), b("seguir", "seguir", 100), b("muertes", "muertes", 100));
        fila(b("puerta_abrir", "puerta abrir", 100), b("puerta_cerrar", "puerta cerrar", 100), b("jefe", "jefe", 100));
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose()).bounds(width / 2 - 75, Math.min(y + 8, height - 24), 150, 20).build());
    }

    private record Def(String clave, String comando, int ancho) {}

    private static Def b(String clave, String comando, int ancho) {
        return new Def(clave, comando, ancho);
    }

    private void fila(Def... botones) {
        poner(x0, botones);
    }

    private void etiquetada(Def... botones) {
        poner(x0 + 62, botones);
    }

    private void poner(int x, Def... botones) {
        for (Def d : botones) {
            addRenderableWidget(accion(d.clave, () -> d.comando, x, d.ancho));
            x += d.ancho + 4;
        }
        y += ALTO;
    }

    private Button accion(String clave, java.util.function.Supplier<String> comando, int x, int ancho) {
        return Button.builder(Component.translatable("purgatorio.control." + clave), b -> {
            if (minecraft.player != null) minecraft.player.connection.sendCommand("purgatorio " + comando.get());
        }).bounds(x, y, ancho, 20).build();
    }

    private EditBox caja(String valor, String clave, int x, int ancho) {
        EditBox e = new EditBox(font, x, y + 1, ancho, 18, Component.translatable("purgatorio.control." + clave));
        e.setMaxLength(6);
        e.setFilter(s -> s.chars().allMatch(Character::isDigit));
        e.setValue(valor);
        e.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("purgatorio.control." + clave)));
        return addRenderableWidget(e);
    }

    private static String numero(String s) {
        return s.isEmpty() ? "0" : s;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        g.drawCenteredString(font, title, width / 2, 10, 0xFFFFFF);
        String[] nombres = {"zona", "cofres", "mobs"};
        for (int i = 0; i < nombres.length; i++) g.drawString(font, Component.translatable("purgatorio.control." + nombres[i]), x0 + 2, 26 + ALTO * (i + 1) + 6, 0xA0A0A0);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(anterior);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
