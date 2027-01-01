package com.hcuadrado428.purgatorio.monstruos;

import com.hcuadrado428.purgatorio.Sonidos;
import com.hcuadrado428.purgatorio.mapa.Nivel0;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

/**
 * Una serpiente de tubos que va por el techo del almacén. Se la oye venir; cuando tiene a alguien cerca, baja, lo persigue más deprisa de
 * lo que se corre, muerde y vuelve a subir. Escondida es en el techo. Se mueve por su cuenta, sobre el plano, sin la física de los mobs.
 */
public class Tuberia extends Monstruo {
    public static final int TRAMOS = 11;
    public static final float ANCHO = 1.5F, ALTO = 1.8F, ESCALA = 1.35F;
    /** Lo que mide cada tramo y a qué altura va el centro de la cabeza, en bloques. */
    public static final double TRAMO = 14 / 16.0 * ESCALA, CENTRO = 12 / 16.0 * ESCALA;
    /** Bloques por tick: dando vueltas, buscando por el techo y persiguiendo por el suelo. Un jugador corriendo hace 0,28. */
    private static final double PASEO = 0.13, TECHO = 0.34, CARRERA = 0.46;
    /** Ticks que tarda en bajar o subir, lo más que está en el suelo, lo que descansa arriba y entre mordiscos. */
    private static final int BAJADA = 16, SUELO = 200, ARRIBA = 110, MORDISCO = 24;

    private enum Modo { TECHO, BAJA, SUELO, SUBE }

    private Modo modo = Modo.TECHO;
    private int enModo, espera, quieta, recalcula;
    private double velocidad, ruido;
    private Vec3[] camino = {};
    private int voy;

    /** Por dónde ha pasado la cabeza, lo último primero, y dónde está cada junta del cuerpo en este tick y en el anterior. */
    private final Deque<Vec3> rastro = new ArrayDeque<>();
    private final Vec3[] ahora = new Vec3[TRAMOS + 1], antes = new Vec3[TRAMOS + 1];
    private final Parte[] partes = new Parte[TRAMOS - 1];

    public Tuberia(EntityType<? extends Tuberia> tipo, Level nivel) {
        super(tipo, nivel);
        for (int k = 0; k < partes.length; k++) partes[k] = new Parte(this);
        setId(ENTITY_COUNTER.getAndAdd(partes.length + 1) + 1);
        noPhysics = true;
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder atributos() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 110).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 10).add(Attributes.ARMOR, 4).add(Attributes.FOLLOW_RANGE, 56).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    /** Todo lo lleva {@link #customServerAiStep}. */
    @Override
    protected void registerGoals() {}

    @Override
    protected int tarda() {
        return BAJADA;
    }

    @Override
    protected boolean parado() {
        return false;
    }

    @Override
    protected double alcance() {
        return 2.1;
    }

    private static double altura(boolean techo) {
        return Nivel0.pie(true) + (techo ? 3.95 : 0);
    }

    @Override
    public boolean esconderse(BlockPos b) {
        if (!Rastreo.cabe(true, b.getX() + 0.5, b.getZ() + 0.5)) return false;
        float g = random.nextFloat() * 360;
        moveTo(b.getX() + 0.5, altura(true), b.getZ() + 0.5, g, 0);
        girar(g);
        poner(Modo.TECHO);
        rastro.clear();
        return true;
    }

    private void poner(Modo m) {
        modo = m;
        enModo = 0;
        camino = new Vec3[0];
        esconder(m == Modo.TECHO || m == Modo.SUBE);
    }

    private void girar(float g) {
        setYRot(g);
        setYBodyRot(g);
        setYHeadRot(g);
    }

    // ---------------------------------------------------------------- qué hace

    /** Nadie más lejos, ni en el otro piso. */
    private boolean vale(LivingEntity e) {
        return e != null && presa(e) && e.level() == level() && Nivel0.dentro(e.getY()) && Nivel0.abajo(e.getY()) && distanceToSqr(e) < 60 * 60;
    }

    @Override
    protected void acechar() {}

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        enModo++;
        if (espera > 0) espera--;
        if (quieta > 0) quieta--;
        LivingEntity presa = getTarget();
        if (!vale(presa) || tickCount % 40 == 0) {
            presa = null;
            for (Player p : level().players()) if (vale(p) && (presa == null || distanceToSqr(p) < distanceToSqr(presa))) presa = p;
            setTarget(presa);
            presa = getTarget();
        }
        switch (modo) {
            case TECHO -> {
                andar(true, presa, presa == null ? PASEO : TECHO);
                if (presa != null && espera == 0 && horizontal(presa) < 8.5 && puedeBajar(presa)) bajar();
            }
            case BAJA, SUBE -> {
                boolean baja = modo == Modo.BAJA;
                double f = Math.min(1, enModo / (double) BAJADA), y = Mth.lerp(f * f * (3 - 2 * f), altura(baja), altura(!baja));
                Vec3 v = new Vec3(-Mth.sin(getYRot() * Mth.DEG_TO_RAD), 0, Mth.cos(getYRot() * Mth.DEG_TO_RAD)).scale(0.16);
                boolean sigue = Rastreo.cabe(true, getX() + v.x, getZ() + v.z) && Rastreo.cabe(false, getX() + v.x, getZ() + v.z);
                if (baja && presa != null) encarar(presa.getX() - getX(), presa.getZ() - getZ(), 14);
                setXRot((float) (Mth.sin((float) (f * Math.PI)) * (baja ? 52 : -46)));
                setPos(getX() + (sigue ? v.x : 0), y, getZ() + (sigue ? v.z : 0));
                if (f >= 1) {
                    poner(baja ? Modo.SUELO : Modo.TECHO);
                    if (!baja) espera = ARRIBA;
                    velocidad = baja ? 0.25 : velocidad;
                    setXRot(0);
                }
            }
            case SUELO -> {
                // A quien está dando un mordisco se le da un respiro.
                if (quieta == 0) andar(false, presa, CARRERA);
                if (presa != null && espera == 0 && horizontal(presa) < alcance() + presa.getBbWidth() / 2 && Math.abs(presa.getY() - getY()) < 2 && hasLineOfSight(presa)) {
                    encarar(presa.getX() - getX(), presa.getZ() - getZ(), 180);
                    swing(InteractionHand.MAIN_HAND);
                    if (doHurtTarget(presa)) presa.knockback(0.9, getX() - presa.getX(), getZ() - presa.getZ());
                    espera = MORDISCO;
                    quieta = 14;
                    velocidad = 0;
                }
                // Cansada, sin nadie o sin forma de llegar, arriba otra vez.
                if ((enModo > SUELO || presa == null || enModo > 30 && camino.length == 0 && horizontal(presa) > 4) && Rastreo.cabe(true, getX(), getZ())) subir();
            }
        }
    }

    private double horizontal(Entity e) {
        return Math.hypot(e.getX() - getX(), e.getZ() - getZ());
    }

    private boolean puedeBajar(LivingEntity presa) {
        return Rastreo.cabe(false, getX(), getZ()) && presa.getY() < altura(false) + 1.5 && Rastreo.recto(false, getX(), getZ(), presa.getX(), presa.getZ());
    }

    private void bajar() {
        poner(Modo.BAJA);
        espera = 4;
        playSound(Sonidos.TUBERIA.sale(), 2.2F, 0.95F + random.nextFloat() * 0.1F);
        if (level() instanceof ServerLevel n) n.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.6, getZ(), 26, 0.5, 0.3, 0.5, 0.06);
    }

    private void subir() {
        poner(Modo.SUBE);
        playSound(Sonidos.TUBERIA.ambiente(), 1.6F, 0.7F);
    }

    /** Un balazo en el techo la hace bajar, si puede. */
    @Override
    protected void salir() {
        if (modo == Modo.TECHO && Rastreo.cabe(false, getX(), getZ())) bajar();
    }

    /** Gira hacia ahí como mucho esos grados y dice cuántos le quedaban. */
    private float encarar(double dx, double dz, float tope) {
        float falta = Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90 - getYRot());
        girar(getYRot() + Mth.clamp(falta, -tope, tope));
        return Math.abs(falta);
    }

    /** Un paso hacia la presa, o hacia donde le dé. Frena en los giros: es lo que salva a quien dobla las esquinas. */
    private void andar(boolean techo, LivingEntity presa, double tope) {
        if (--recalcula <= 0 || voy >= camino.length) {
            recalcula = presa == null ? 200 : techo ? 15 : 6;
            double hx, hz;
            if (presa != null) {
                hx = presa.getX();
                hz = presa.getZ();
            } else {
                hx = getX() + random.nextInt(49) - 24;
                hz = getZ() + random.nextInt(49) - 24;
            }
            BlockPos h = junto(techo, hx, hz);
            camino = h == null ? new Vec3[0] : Rastreo.camino(techo, getX(), getZ(), h.getX() + 0.5, h.getZ() + 0.5);
            voy = 0;
            if (camino.length == 0) recalcula = 20;
        }
        if (voy >= camino.length) {
            velocidad *= 0.8;
            return;
        }
        // Derecha al punto más lejano al que se pueda ir recto.
        for (int k = Math.min(camino.length - 1, voy + 9); k > voy; k--) {
            if (Rastreo.recto(techo, getX(), getZ(), camino[k].x, camino[k].z)) {
                voy = k;
                break;
            }
        }
        double dx = camino[voy].x - getX(), dz = camino[voy].z - getZ(), d = Math.hypot(dx, dz);
        float falta = d < 0.05 ? 0 : encarar(dx, dz, techo ? 16 : 20);
        velocidad = Mth.lerp(techo ? 0.12 : 0.22, velocidad, tope * (1 - 0.75 * Math.min(1, falta / 80)));
        double paso = Math.min(d, velocidad);
        if (d > 1e-3) setPos(getX() + dx / d * paso, altura(techo), getZ() + dz / d * paso);
        if (d - paso < 0.3) voy++;
        ruido += paso;
        // Los golpes por los tubos, más seguidos cuanto más corre.
        if (ruido > (techo ? 2.6 : 3.4)) {
            ruido = 0;
            playSound(Sonidos.TUBERIA.ambiente(), techo ? presa == null ? 1F : 1.9F : 1.3F, techo ? 0.9F + random.nextFloat() * 0.25F : 1.15F + random.nextFloat() * 0.2F);
        }
    }

    /** La casilla libre más cercana a ese punto. */
    private static BlockPos junto(boolean techo, double x, double z) {
        BlockPos b = BlockPos.containing(x, 0, z);
        for (int r = 0; r <= 5; r++) for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j++) if (Math.max(Math.abs(i), Math.abs(j)) == r && Rastreo.libre(techo, b.getX() + i, b.getZ() + j)) return b.offset(i, 0, j);
        return null;
    }

    // ---------------------------------------------------------------- el cuerpo

    @Override
    public void tick() {
        super.tick();
        noPhysics = true;
        Vec3 c = position().add(0, CENTRO, 0);
        // Recién aparecida, o si la han llevado a otro sitio: estirada hacia atrás.
        if (rastro.isEmpty() || rastro.peekFirst().distanceToSqr(c) > 25) {
            rastro.clear();
            Vec3 atras = new Vec3(Mth.sin(yBodyRot * Mth.DEG_TO_RAD), 0, -Mth.cos(yBodyRot * Mth.DEG_TO_RAD));
            for (int k = 0; k < 2 * TRAMOS + 2; k++) rastro.addLast(c.add(atras.scale(k * TRAMO / 2)));
            juntas(c);
        }
        if (rastro.peekFirst().distanceToSqr(c) > 0.02) rastro.addFirst(c);
        System.arraycopy(ahora, 0, antes, 0, ahora.length);
        juntas(c);
        for (int k = 0; k < partes.length; k++) partes[k].seguir(ahora[k + 1].add(ahora[k + 2]).scale(0.5));
    }

    /** Cada junta, a su distancia de la cabeza por donde ha pasado. */
    private void juntas(Vec3 c) {
        ahora[0] = c;
        int k = 1, usados = 0;
        double falta = TRAMO;
        Vec3 p = c;
        for (Iterator<Vec3> i = rastro.iterator(); i.hasNext() && k <= TRAMOS; usados++) {
            Vec3 q = i.next();
            double d = p.distanceTo(q);
            while (d >= falta && k <= TRAMOS) {
                p = p.add(q.subtract(p).scale(falta / d));
                ahora[k++] = p;
                d -= falta;
                falta = TRAMO;
            }
            falta -= d;
            p = q;
        }
        for (; k <= TRAMOS; k++) ahora[k] = p;
        while (rastro.size() > usados + 4) rastro.removeLast();
    }

    /** Dónde está esa junta ahora mismo, para dibujarla. */
    public Vec3 junta(int k, float parcial) {
        return ahora[k] == null || antes[k] == null ? position().add(0, CENTRO, 0) : antes[k].lerp(ahora[k], parcial);
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return partes;
    }

    /** Las partes llevan los números que siguen al suyo, en el servidor y en el cliente. */
    @Override
    public void setId(int id) {
        super.setId(id);
        if (partes != null) for (int k = 0; k < partes.length; k++) partes[k].setId(id + 1 + k);
    }

    /** El cuerpo es de hierro: entra la mitad. Donde duele es en la cabeza. */
    private boolean enElCuerpo(DamageSource s, float cuanto) {
        return hurt(s, cuanto * 0.5F);
    }

    /** Un trozo de cuerpo al que se puede dar. */
    public static final class Parte extends PartEntity<Tuberia> {
        private Parte(Tuberia t) {
            super(t);
            refreshDimensions();
        }

        private void seguir(Vec3 centro) {
            Vec3 v = position();
            setPos(centro.x, centro.y - 0.55, centro.z);
            xo = xOld = v.x;
            yo = yOld = v.y;
            zo = zOld = v.z;
        }

        @Override
        protected void defineSynchedData() {}

        @Override
        protected void readAdditionalSaveData(CompoundTag t) {}

        @Override
        protected void addAdditionalSaveData(CompoundTag t) {}

        @Override
        public boolean isPickable() {
            return true;
        }

        @Override
        public boolean hurt(DamageSource s, float cuanto) {
            return !isInvulnerableTo(s) && getParent().enElCuerpo(s, cuanto);
        }

        @Override
        public boolean is(Entity e) {
            return this == e || getParent() == e;
        }

        @Override
        public EntityDimensions getDimensions(Pose p) {
            return EntityDimensions.fixed(1.1F, 1.1F);
        }

        @Override
        public boolean shouldBeSaved() {
            return false;
        }

        @Override
        public Packet<ClientGamePacketListener> getAddEntityPacket() {
            throw new UnsupportedOperationException();
        }
    }

    // ---------------------------------------------------------------- lo que no es como en los demás

    @Override
    public void travel(Vec3 v) {
        calculateEntityAnimation(false);
    }

    @Override
    protected float tickHeadTurn(float giro, float paso) {
        yBodyRot = yHeadRot = getYRot();
        return paso;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity e) {}

    @Override
    public void knockback(double f, double x, double z) {}

    @Override
    protected float getStandingEyeHeight(Pose p, EntityDimensions d) {
        return (float) CENTRO;
    }

    /** Para que no deje de dibujarse al perder de vista la cabeza. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(TRAMOS);
    }

    @Override
    protected void tickDeath() {
        super.tickDeath();
        if (deathTime != 2 || !(level() instanceof ServerLevel n)) return;
        for (Vec3 v : ahora) {
            n.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CUT_COPPER.defaultBlockState()), v.x, v.y, v.z, 14, 0.35, 0.35, 0.35, 0.1);
            n.sendParticles(ParticleTypes.LARGE_SMOKE, v.x, v.y, v.z, 4, 0.3, 0.3, 0.3, 0.02);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        // Vuelva como vuelva, desde el techo.
        modo = Modo.TECHO;
        esconder(true);
    }

    @Override
    protected SoundEvent alSalir() {
        return Sonidos.TUBERIA.sale();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource s) {
        return Sonidos.TUBERIA.duele();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return Sonidos.TUBERIA.muere();
    }
}
