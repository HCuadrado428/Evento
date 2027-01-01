package com.hcuadrado428.purgatorio.monstruos;

import com.hcuadrado428.purgatorio.Sonidos;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** Algo que se mueve por debajo de la moqueta. Se le ve venir: cuando llega, abre la boca. */
public class Bulto extends Monstruo {
    public static final float ANCHO = 1.1F, ALTO = 0.8F;

    public Bulto(EntityType<? extends Bulto> tipo, Level nivel) {
        super(tipo, nivel);
    }

    public static AttributeSupplier.Builder atributos() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 38).add(Attributes.MOVEMENT_SPEED, 0.34).add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.FOLLOW_RANGE, 22).add(Attributes.KNOCKBACK_RESISTANCE, 0.5);
    }

    @Override
    protected int tarda() {
        return 7;
    }

    /** Este no se para: va escondido. */
    @Override
    protected boolean parado() {
        return false;
    }

    @Override
    protected double alcance() {
        return 1.9;
    }

    @Override
    protected void acechar() {
        LivingEntity p = getTarget();
        if (p != null && distanceToSqr(p) < 9 && hasLineOfSight(p)) salir();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || escondido() || !isAlive() || isNoAi()) return;
        LivingEntity p = getTarget();
        if (p == null || distanceToSqr(p) > 36) esconder(true);
    }

    @Override
    public boolean doHurtTarget(Entity e) {
        return !escondido() && super.doHurtTarget(e);
    }

    @Override
    public boolean esconderse(BlockPos cerca) {
        esconder(true);
        return true;
    }

    @Override
    protected SoundEvent alSalir() {
        return Sonidos.BULTO.sale();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return Sonidos.BULTO.ambiente();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource s) {
        return Sonidos.BULTO.duele();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return Sonidos.BULTO.muere();
    }

    @Override
    protected void playStepSound(BlockPos b, net.minecraft.world.level.block.state.BlockState s) {
        playSound(SoundEvents.WOOL_STEP, 0.3F, 0.6F);
    }

    @Override
    public int getAmbientSoundInterval() {
        return 70;
    }
}
