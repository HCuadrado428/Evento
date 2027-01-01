package com.hcuadrado428.purgatorio.monstruos;

import com.hcuadrado428.purgatorio.Sonidos;
import com.hcuadrado428.purgatorio.mapa.Nivel0;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Parece parte de la pared. Se despega cuando le das la espalda, y tiene los brazos muy largos. Es de papel: arde. */
public class Empapelado extends Monstruo {
    /** Entre 0,75 y 1 de ancho no: al buscar camino se quedan clavados en el primer bloque. */
    public static final float ANCHO = 0.7F, ALTO = 2.9F;
    /** Ticks sin nadie a quien seguir hasta que vuelve a pegarse a una pared. */
    private static final int ABURRIDO = 300;
    private int solo;

    public Empapelado(EntityType<? extends Empapelado> tipo, Level nivel) {
        super(tipo, nivel);
        setMaxUpStep(1F);
    }

    public static AttributeSupplier.Builder atributos() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 46).add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.KNOCKBACK_RESISTANCE, 0.2);
    }

    @Override
    protected int tarda() {
        return 26;
    }

    @Override
    protected double alcance() {
        return 2.9;
    }

    @Override
    protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
        return 2.5F;
    }

    @Override
    protected void acechar() {
        for (Player p : level().players()) {
            double d = distanceTo(p);
            if (d > 7 || !presa(p) || !hasLineOfSight(p)) continue;
            // Si se le arriman mucho, o en cuanto dejan de mirarle.
            Vec3 aEl = position().add(0, 1.5, 0).subtract(p.getEyePosition()).normalize();
            if (d < 1.9 || p.getLookAngle().dot(aEl) < 0.1) {
                salir();
                setTarget(p);
                return;
            }
        }
    }

    @Override
    public boolean esconderse(BlockPos cerca) {
        // Si ahí no hay pared, en la más cercana: suelto en medio de una sala no engaña a nadie.
        for (int r = 0; r <= 8; r++) for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j++) {
            if (Math.max(Math.abs(i), Math.abs(j)) != r || !Nivel0.libre(false, cerca.getX() + i, cerca.getZ() + j)) continue;
            for (Direction d : Direction.Plane.HORIZONTAL.shuffledCopy(random)) if (pegarse(cerca.offset(i, 0, j), d)) return true;
        }
        return false;
    }

    /** De espaldas a la pared que haya en esa dirección, si es del papel del que está hecho. */
    private boolean pegarse(BlockPos b, Direction d) {
        for (int y = 0; y < 3; y++) if (!level().getBlockState(b.relative(d).above(y)).is(Nivel0.pared()) || !level().getBlockState(b.above(y)).isAir()) return false;
        double hueco = 0.5 - ANCHO / 2 - 0.005;
        float g = d.getOpposite().toYRot();
        moveTo(b.getX() + 0.5 + d.getStepX() * hueco, b.getY(), b.getZ() + 0.5 + d.getStepZ() * hueco, g, 0);
        setYBodyRot(g);
        setYHeadRot(g);
        setDeltaMovement(Vec3.ZERO);
        getNavigation().stop();
        setTarget(null);
        esconder(true);
        return true;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        solo = getTarget() == null ? solo + 1 : 0;
        // Que no lo vea nadie al hacerlo.
        if (solo > ABURRIDO && solo % 40 == 0 && level().getNearestPlayer(this, 24) == null) esconderse(blockPosition());
    }

    @Override
    public boolean hurt(DamageSource s, float cuanto) {
        return super.hurt(s, s.is(DamageTypeTags.IS_FIRE) ? cuanto * 2 : cuanto);
    }

    @Override
    protected SoundEvent alSalir() {
        return Sonidos.EMPAPELADO.sale();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return escondido() ? null : Sonidos.EMPAPELADO.ambiente();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource s) {
        return Sonidos.EMPAPELADO.duele();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return Sonidos.EMPAPELADO.muere();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 50;
    }
}
