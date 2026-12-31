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

import java.util.function.BooleanSupplier;

/**
 * El fondo de cada sitio: la superficie, las cuevas y las backrooms. Uno se va apagando mientras entra el otro. Con el sonido
 * ambiental de los biomas de vanilla volvería a empezar en cada cambio de bioma. Va con el volumen de «Ambiente» de cada uno.
 */
@Mod.EventBusSubscriber(modid = Purgatorio.ID, value = Dist.CLIENT)
public final class Ambiente {
    private enum Sitio {
        MAPA(Sonidos.MAPA, 0.5F), CUEVAS(Sonidos.CUEVAS, 0.3F), BACKROOMS(Sonidos.BACKROOMS, 0.8F), ALMACEN(Sonidos.CUEVAS, 0.45F);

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
    private static boolean fuera;
    private static Bucle peligro;
    private static int reloj, grito = GRITO_MIN;

    private Ambiente() {}

    @SubscribeEvent
    public static void alTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            aqui = null;
            fuera = false;
            return;
        }
        if (mc.isPaused()) return;
        if (reloj++ % 10 == 0) {
            aqui = donde(mc.player);
            fuera = aqui != null && HudVidas.jugando() && mc.player.isAlive() && !mc.level.getWorldBorder().isWithinBounds(mc.player.blockPosition());
        }
        if (aqui != null && (aqui.suena == null || reloj % 40 == 0 && !mc.getSoundManager().isActive(aqui.suena))) {
            Sitio s = aqui;
            s.suena = new Bucle(s.sonido, SoundSource.AMBIENT, s.volumen, 60, () -> aqui == s);
            mc.getSoundManager().play(s.suena);
        }
        if (fuera && (peligro == null || !mc.getSoundManager().isActive(peligro))) {
            peligro = new Bucle(Sonidos.FUERA, SoundSource.PLAYERS, 0.9F, 10, () -> fuera);
            mc.getSoundManager().play(peligro);
        }
        if (aqui != Sitio.BACKROOMS && aqui != Sitio.ALMACEN) grito = Math.max(grito, GRITO_MIN / 2);
        else if (--grito <= 0) gritar(mc);
    }

    private static Sitio donde(LocalPlayer p) {
        if (p.level().dimension() != Arena.DIMENSION) return null;
        if (Nivel0.dentro(p.getY())) return Nivel0.abajo(p.getY()) ? Sitio.ALMACEN : Sitio.BACKROOMS;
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

    /** Se repite mientras haga falta: entra y se va en esos ticks. */
    private static final class Bucle extends AbstractTickableSoundInstance {
        private final float tope;
        private final int ticks;
        private final BooleanSupplier sigue;

        Bucle(SoundEvent sonido, SoundSource canal, float tope, int ticks, BooleanSupplier sigue) {
            super(sonido, canal, SoundInstance.createUnseededRandom());
            this.tope = tope;
            this.ticks = ticks;
            this.sigue = sigue;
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
            boolean si = sigue.getAsBoolean();
            volume = Mth.clamp(volume + (si ? 1 : -1) * tope / ticks, 0F, tope);
            if (!si && volume <= 0F) stop();
        }
    }
}
