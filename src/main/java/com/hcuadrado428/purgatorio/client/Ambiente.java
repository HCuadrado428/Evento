package com.hcuadrado428.purgatorio.client;

import com.hcuadrado428.purgatorio.Arena;
import com.hcuadrado428.purgatorio.Purgatorio;
import com.hcuadrado428.purgatorio.Sonidos;
import com.hcuadrado428.purgatorio.mapa.Mapa;
import com.hcuadrado428.purgatorio.mapa.Nivel0;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * El fondo de cada sitio: la superficie, las cuevas y las backrooms. Uno se va apagando mientras entra el otro. Con el sonido
 * ambiental de los biomas de vanilla volvería a empezar en cada cambio de bioma. Va con el volumen de «Ambiente» de cada uno.
 */
@Mod.EventBusSubscriber(modid = Purgatorio.ID, value = Dist.CLIENT)
public final class Ambiente {
    private enum Sitio {
        MAPA(Sonidos.MAPA, 0.5F), CUEVAS(Sonidos.CUEVAS, 0.3F), BACKROOMS(Sonidos.BACKROOMS, 0.8F);

        final SoundEvent sonido;
        final float volumen;
        Bucle suena;

        Sitio(SoundEvent sonido, float volumen) {
            this.sonido = sonido;
            this.volumen = volumen;
        }
    }

    /** Ticks entre gritos lejanos en las backrooms: entre uno y tres minutos. */
    private static final int GRITO_MIN = 1200, GRITO_MAX = 3600;

    private static Sitio aqui;
    private static int reloj, grito = GRITO_MIN;

    private Ambiente() {}

    @SubscribeEvent
    public static void alTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            aqui = null;
            return;
        }
        if (mc.isPaused()) return;
        if (reloj++ % 10 == 0) aqui = donde(mc.player);
        if (aqui != null && (aqui.suena == null || reloj % 40 == 0 && !mc.getSoundManager().isActive(aqui.suena))) {
            aqui.suena = new Bucle(aqui);
            mc.getSoundManager().play(aqui.suena);
        }
        if (aqui != Sitio.BACKROOMS) grito = Math.max(grito, GRITO_MIN / 2);
        else if (--grito <= 0) gritar(mc);
    }

    private static Sitio donde(LocalPlayer p) {
        if (p.level().dimension() != Arena.DIMENSION) return null;
        if (Nivel0.dentro(p.getY())) return Sitio.BACKROOMS;
        return Mapa.bajoTecho(p.getBlockX(), p.getBlockY(), p.getBlockZ()) ? Sitio.CUEVAS : Sitio.MAPA;
    }

    /** De alguna parte, sin que se sepa bien de dónde. */
    private static void gritar(Minecraft mc) {
        RandomSource r = mc.player.getRandom();
        grito = Mth.nextInt(r, GRITO_MIN, GRITO_MAX);
        double giro = r.nextDouble() * Math.PI * 2, lejos = 18 + r.nextDouble() * 14;
        mc.getSoundManager().play(new SimpleSoundInstance(Sonidos.GRITO, SoundSource.AMBIENT, 3F, 0.8F + r.nextFloat() * 0.25F, r,
                mc.player.getX() + Math.cos(giro) * lejos, mc.player.getY(), mc.player.getZ() + Math.sin(giro) * lejos));
    }

    private static final class Bucle extends AbstractTickableSoundInstance {
        private final Sitio sitio;

        Bucle(Sitio sitio) {
            super(sitio.sonido, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            this.sitio = sitio;
            looping = true;
            delay = 0;
            volume = 0F;
            relative = true;
            attenuation = Attenuation.NONE;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            boolean sigue = aqui == sitio && sitio.suena == this;
            // Tres segundos en entrar y en irse.
            volume = Mth.clamp(volume + (sigue ? 1 : -1) * sitio.volumen / 60F, 0F, sitio.volumen);
            if (sigue || volume > 0F) return;
            stop();
            if (sitio.suena == this) sitio.suena = null;
        }
    }
}
