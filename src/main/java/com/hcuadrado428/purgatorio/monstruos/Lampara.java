package com.hcuadrado428.purgatorio.monstruos;

import com.hcuadrado428.purgatorio.Sonidos;
import com.hcuadrado428.purgatorio.mapa.Nivel0;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Una lámpara del techo como las demás, hasta que alguien pasa por debajo. Rápida y floja. */
public class Lampara extends Monstruo {
    public static final float ANCHO = 1.2F, ALTO = 0.9F;
    private static final EntityDataAccessor<Boolean> BLANCA = SynchedEntityData.defineId(Lampara.class, EntityDataSerializers.BOOLEAN);

    public Lampara(EntityType<? extends Lampara> tipo, Level nivel) {
        super(tipo, nivel);
        setMaxUpStep(1F);
    }

    public static AttributeSupplier.Builder atributos() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 18).add(Attributes.MOVEMENT_SPEED, 0.33).add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(BLANCA, false);
    }

    /** Las del piso de abajo dan una luz más fría. */
    public boolean blanca() {
        return entityData.get(BLANCA);
    }

    @Override
    public void tick() {
        if (tickCount <= 1 && !level().isClientSide) entityData.set(BLANCA, Nivel0.abajo(getY()));
        super.tick();
        if (level().isClientSide || !isNoGravity() || escondido()) return;
        setNoGravity(false);
    }

    @Override
    protected int tarda() {
        return 16;
    }

    @Override
    protected double alcance() {
        return 1.7;
    }

    @Override
    protected void acechar() {
        for (Player p : level().players()) {
            if (!presa(p) || Math.hypot(p.getX() - getX(), p.getZ() - getZ()) > 2.6 || Math.abs(p.getY() - getY()) > 6 || !hasLineOfSight(p)) continue;
            salir();
            setTarget(p);
            return;
        }
    }

    @Override
    public boolean esconderse(BlockPos cerca) {
        Vec3 v = Nivel0.lampara(cerca);
        if (v == null) return false;
        moveTo(v.x, v.y - ALTO, v.z, 0, 0);
        setYBodyRot(0);
        setYHeadRot(0);
        setDeltaMovement(Vec3.ZERO);
        setNoGravity(true);
        entityData.set(BLANCA, Nivel0.abajo(getY()));
        esconder(true);
        return true;
    }

    @Override
    public boolean causeFallDamage(float alto, float por, DamageSource s) {
        return false;
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        entityData.set(BLANCA, Nivel0.abajo(getY()));
    }

    @Override
    protected SoundEvent alSalir() {
        return Sonidos.LAMPARA.sale();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return escondido() ? null : Sonidos.LAMPARA.ambiente();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource s) {
        return Sonidos.LAMPARA.duele();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return Sonidos.LAMPARA.muere();
    }

    @Override
    protected void playStepSound(BlockPos b, net.minecraft.world.level.block.state.BlockState s) {
        playSound(SoundEvents.SPIDER_STEP, 0.25F, 1.5F);
    }

    @Override
    public int getAmbientSoundInterval() {
        return 60;
    }
}
