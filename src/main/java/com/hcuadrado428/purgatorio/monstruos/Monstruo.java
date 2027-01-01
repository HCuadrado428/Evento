package com.hcuadrado428.purgatorio.monstruos;

import com.hcuadrado428.purgatorio.Backrooms;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Lo que tienen en común los de las backrooms: se hacen pasar por parte del sitio hasta que les conviene. */
public abstract class Monstruo extends Monster {
    private static final EntityDataAccessor<Boolean> ESCONDIDO = SynchedEntityData.defineId(Monstruo.class, EntityDataSerializers.BOOLEAN);
    /** Cuánto ha salido, de 0 a 1, en este tick y en el anterior. */
    private float fuera = 1, antes = 1;

    protected Monstruo(EntityType<? extends Monstruo> tipo, Level nivel) {
        super(tipo, nivel);
        xpReward = 0;
    }

    /** Ticks que tarda en salir. */
    protected abstract int tarda();

    /** Hasta dónde pega, en bloques desde su centro. */
    protected abstract double alcance();

    /** Mira si es el momento de dejarse ver. Solo en el servidor y mientras está escondido. */
    protected abstract void acechar();

    protected abstract SoundEvent alSalir();

    /** Busca dónde esconderse alrededor de ese sitio y se queda ahí. */
    public abstract boolean esconderse(BlockPos cerca);

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new Pegar());
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.7, 40));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // Solo a quien ve.
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, this::presa));
    }

    /** Nunca a quien acaba de llegar. */
    protected boolean presa(LivingEntity e) {
        return e instanceof ServerPlayer p && p.isAlive() && !p.isCreative() && !p.isSpectator() && Backrooms.perseguible(p);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ESCONDIDO, false);
    }

    public boolean escondido() {
        return entityData.get(ESCONDIDO);
    }

    protected void esconder(boolean v) {
        entityData.set(ESCONDIDO, v);
    }

    protected void salir() {
        if (!escondido()) return;
        esconder(false);
        playSound(alSalir(), 1.4F, 0.9F + random.nextFloat() * 0.2F);
    }

    /** Deja de esperar y va a por él, esté donde esté. */
    public void cazar(LivingEntity e) {
        salir();
        setTarget(e);
    }

    public float fuera(float parcial) {
        return Mth.lerp(parcial, antes, fuera);
    }

    /** Quieto mientras está escondido y mientras sale. */
    protected boolean parado() {
        return fuera < 1;
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || parado();
    }

    @Override
    public void tick() {
        super.tick();
        antes = fuera;
        // Al aparecer ya está como deba estar.
        if (tickCount <= 2) antes = fuera = escondido() ? 0 : 1;
        else fuera = Mth.clamp(fuera + (escondido() ? -1F : 1F) / tarda(), 0, 1);
        if (!level().isClientSide && isAlive() && escondido() && tickCount % 4 == 0) acechar();
    }

    @Override
    public boolean hurt(DamageSource s, float cuanto) {
        boolean v = super.hurt(s, cuanto);
        if (v && !level().isClientSide && s.getEntity() != null) salir();
        return v;
    }

    @Override
    public boolean isPushable() {
        return !escondido() && super.isPushable();
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putBoolean("escondido", escondido());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        esconder(t.getBoolean("escondido"));
    }

    /** Los que tienen los brazos largos no pegan a través de las paredes. */
    private final class Pegar extends MeleeAttackGoal {
        Pegar() {
            super(Monstruo.this, 1.0, true);
        }

        @Override
        protected double getAttackReachSqr(LivingEntity e) {
            double d = alcance() + e.getBbWidth() / 2;
            return d * d;
        }

        @Override
        protected void checkAndPerformAttack(LivingEntity e, double d) {
            if (hasLineOfSight(e)) super.checkAndPerformAttack(e, d);
        }
    }
}
