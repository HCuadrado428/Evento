package com.hcuadrado428.purgatorio;

import net.minecraft.network.chat.Component;

public enum Rol {
    JUGADOR("jugador"),
    NINO("nino"),
    NO_AFECTADO("no_afectado");

    public final String id;

    Rol(String id) {
        this.id = id;
    }

    public boolean afectado() {
        return this != NO_AFECTADO;
    }

    public int vidasMaximas() {
        return switch (this) {
            case JUGADOR -> Config.VIDAS_JUGADOR.get();
            case NINO -> Config.VIDAS_NINO.get();
            case NO_AFECTADO -> 0;
        };
    }

    public Component nombre() {
        return Component.translatable("purgatorio.rol." + id);
    }

    public static Rol porId(String id) {
        for (Rol rol : values()) if (rol.id.equals(id)) return rol;
        return JUGADOR;
    }
}
