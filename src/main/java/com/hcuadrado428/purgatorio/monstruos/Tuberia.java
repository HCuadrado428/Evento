package com.hcuadrado428.purgatorio.monstruos;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Una serpiente de tubos que va por el techo del almacén. */
public class Tuberia extends Monstruo {
    public static final int TRAMOS = 11;
    public static final float ANCHO = 1.2F, ALTO = 1.2F;

    public Tuberia(EntityType<? extends Tuberia> tipo, Level nivel) {
        super(tipo, nivel);
    }

    public static AttributeSupplier.Builder atributos() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 90).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.FOLLOW_RANGE, 56).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    /** Para que no deje de dibujarse al perder de vista la cabeza. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(TRAMOS);
    }

    @Override
    protected int tarda() {
        return 20;
    }

    @Override
    protected double alcance() {
        return 2.4;
    }

    @Override
    protected void acechar() {}

    @Override
    public boolean esconderse(BlockPos cerca) {
        return false;
    }

    @Override
    protected SoundEvent alSalir() {
        return SoundEvents.IRON_TRAPDOOR_OPEN;
    }
}
