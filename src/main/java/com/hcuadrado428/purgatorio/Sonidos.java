package com.hcuadrado428.purgatorio;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/** Los sonidos propios. No hace falta registrarlos: van por su nombre y es el cliente quien los busca en sounds.json. */
public final class Sonidos {
    public static final SoundEvent CORAZON = de("muerte.corazon"), ULTIMA = de("muerte.ultima"), ELIMINADO = de("muerte.eliminado"), VUELTA = de("muerte.vuelta"),
            LATIDO = de("muerte.latido"), CANON = de("muerte.canon");
    public static final SoundEvent CUERNO = de("evento.cuerno"), ALARMA = de("evento.alarma"), CUENTA = de("evento.cuenta"), AVISO = de("evento.aviso"), FUERA = de("evento.fuera"),
            SUMINISTRO = de("evento.suministro"), SUMINISTRO_ABIERTO = de("evento.suministro_abierto"), CALIENTE = de("evento.caliente"), REVELAR = de("evento.revelar"),
            CUEVAS_AVISO = de("evento.cuevas_aviso"), CUEVAS_HUNDIDAS = de("evento.cuevas_hundidas"), PUERTA = de("evento.puerta"), SALVADO = de("evento.salvado"),
            ULTIMO = de("evento.ultimo"), FIN = de("evento.fin"), PAUSA = de("evento.pausa"), SIGUE = de("evento.sigue");
    public static final SoundEvent MAPA = de("ambiente.mapa"), CUEVAS = de("ambiente.cuevas"), BACKROOMS = de("ambiente.backrooms");
    public static final SoundEvent GRITO = de("backrooms.grito"), CAIDA = de("backrooms.caida"), SALIDA = de("backrooms.salida"), RATO = de("backrooms.rato"),
            COFRE = de("backrooms.cofre"), SUELO_FALSO = de("backrooms.suelo_falso"), ESCALERA = de("backrooms.escalera");

    /** Los de un monstruo. */
    public record Voz(SoundEvent sale, SoundEvent ambiente, SoundEvent duele, SoundEvent muere) {
        private static Voz de(String quien) {
            return new Voz(Sonidos.de("monstruo." + quien + ".sale"), Sonidos.de("monstruo." + quien + ".ambiente"), Sonidos.de("monstruo." + quien + ".duele"), Sonidos.de("monstruo." + quien + ".muere"));
        }
    }

    public static final Voz EMPAPELADO = Voz.de("empapelado"), LAMPARA = Voz.de("lampara"), BULTO = Voz.de("bulto"), TUBERIA = Voz.de("tuberia");

    private Sonidos() {}

    private static SoundEvent de(String nombre) {
        return SoundEvent.createVariableRangeEvent(new ResourceLocation(Purgatorio.ID, nombre));
    }
}
