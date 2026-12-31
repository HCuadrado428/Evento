package com.hcuadrado428.purgatorio;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/** Los sonidos propios. No hace falta registrarlos: van por su nombre y es el cliente quien los busca en sounds.json. */
public final class Sonidos {
    public static final SoundEvent CORAZON = de("muerte.corazon"), ULTIMA = de("muerte.ultima"), ELIMINADO = de("muerte.eliminado"), VUELTA = de("muerte.vuelta");
    public static final SoundEvent CUERNO = de("evento.cuerno"), ALARMA = de("evento.alarma");
    public static final SoundEvent MAPA = de("ambiente.mapa"), CUEVAS = de("ambiente.cuevas"), BACKROOMS = de("ambiente.backrooms"), GRITO = de("backrooms.grito");

    private Sonidos() {}

    private static SoundEvent de(String nombre) {
        return SoundEvent.createVariableRangeEvent(new ResourceLocation(Purgatorio.ID, nombre));
    }
}
