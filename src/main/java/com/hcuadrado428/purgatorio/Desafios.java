package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.mapa.Mapa;
import com.hcuadrado428.purgatorio.mapa.Mapa.Zona;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * La regla propia de cada bioma. Ninguna mata sin avisar y todas tienen forma de evitarse.
 * Solo afectan a quien juega y a los admins que están de visita.
 */
@Mod.EventBusSubscriber(modid = Purgatorio.ID)
public final class Desafios {
    private static final int CAMPANA = 900;

    private static final class Estado {
        /** Bioma cuya regla se ha anunciado, y el que se está pisando desde hace {@code pisando} ticks. */
        Zona zona, pisa;
        int pisando;
        final Set<Zona> vistas = EnumSet.noneOf(Zona.class);
        /** Frío, calor o ruido, de 0 a 1. Empieza de cero en cada bioma. */
        double medidor;
        /** Tick del siguiente muerto o de la siguiente bola de fuego. */
        int siguiente;
        /** Último tick en que hizo daño en el bosque carmesí. */
        int golpe;
        /** Hasta cuándo no duelen las caídas tras salir de los hongos. */
        int caida;
        boolean niebla;
    }

    private record Meteoro(Vec3 pos, int cae) {}

    private static final Map<UUID, Estado> estados = new HashMap<>();
    private static final List<Meteoro> meteoros = new ArrayList<>();

    private Desafios() {}

    // ---------------------------------------------------------------- a quién y cuándo

    private static boolean afecta(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && p.level().dimension() == Arena.DIMENSION && (Arena.participa(p) || Arena.visita(p));
    }

    /** Si a ese jugador le toca ahora mismo la regla de ese bioma. */
    private static boolean rige(ServerPlayer p, Zona q) {
        return afecta(p) && Mapa.zona(p.getBlockX(), p.getBlockZ()) == q && activo(p.server, q);
    }

    static boolean activo(MinecraftServer server, Zona q) {
        return !DatosEvento.de(server).sinDesafio.contains(q.id());
    }

    /** Con zona null, todos. */
    static void poner(MinecraftServer server, Zona q, boolean si) {
        DatosEvento datos = DatosEvento.de(server);
        for (Zona z : Zona.values()) {
            if (q != null && q != z) continue;
            if (si) datos.sinDesafio.remove(z.id());
            else datos.sinDesafio.add(z.id());
        }
        datos.setDirty();
    }

    static MutableComponent nombre(Zona q) {
        return Component.translatable("purgatorio.bioma." + q.id());
    }

    static MutableComponent regla(Zona q) {
        return Component.translatable("purgatorio.bioma." + q.id() + ".regla");
    }

    /** Al empezar una partida se vuelven a explicar todas las reglas. */
    static void olvidar() {
        meteoros.clear();
        estados.values().forEach(e -> {
            e.vistas.clear();
            e.zona = e.pisa = null;
            e.medidor = 0;
        });
    }

    static void alSalir(ServerPlayer p) {
        estados.remove(p.getUUID());
    }

    @SubscribeEvent
    public static void alCerrar(ServerStoppedEvent e) {
        estados.clear();
        meteoros.clear();
    }

    // ---------------------------------------------------------------- cada tick

    static void alTick(MinecraftServer server) {
        int t = server.getTickCount();
        ServerLevel nivel = Arena.nivel(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Estado e = estados.computeIfAbsent(p.getUUID(), k -> new Estado());
            if (!afecta(p)) {
                if (e.zona == Zona.HIELO) p.setTicksFrozen(0);
                e.zona = e.pisa = null;
                e.medidor = 0;
                niebla(p, e, false);
                continue;
            }
            Zona q = Mapa.zona(p.getBlockX(), p.getBlockZ());
            if (q != e.pisa) {
                e.pisa = q;
                e.pisando = 0;
            }
            // En las fronteras no se repite el aviso a cada paso; al aparecer se espera a que se vaya el título de inicio.
            if (q != e.zona && ++e.pisando >= (e.zona == null ? 90 : 30)) entrar(p, e, q, t);
            if (e.zona == null) continue;
            boolean cueva = bajoTierra(p);
            niebla(p, e, e.zona == Zona.BOSQUE && q == Zona.BOSQUE && !cueva && activo(server, q));
            if (q == e.zona && activo(server, q)) aplicar(nivel, p, e, q, cueva, t);
        }
        if (t % CAMPANA == 0) campana(nivel);
        tickMeteoros(nivel, t);
    }

    private static boolean bajoTierra(ServerPlayer p) {
        return p.getY() < p.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getBlockX(), p.getBlockZ()) - 8;
    }

    private static void entrar(ServerPlayer p, Estado e, Zona q, int t) {
        if (e.zona == Zona.HONGOS) e.caida = t + 80;
        if (e.zona == Zona.HIELO) p.setTicksFrozen(0);
        e.zona = q;
        e.medidor = 0;
        e.golpe = t;
        e.siguiente = t + 160 + p.getRandom().nextInt(120);
        boolean activo = activo(p.server, q);
        if (e.vistas.add(q)) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(8, 70, 15));
            p.connection.send(new ClientboundSetSubtitleTextPacket(activo ? regla(q).withStyle(ChatFormatting.GRAY) : Component.empty()));
            p.connection.send(new ClientboundSetTitleTextPacket(nombre(q).withStyle(color(q))));
        } else {
            p.displayClientMessage(activo ? nombre(q).withStyle(color(q)).append(": ").append(regla(q).withStyle(ChatFormatting.GRAY)) : nombre(q).withStyle(color(q)), true);
        }
    }

    private static ChatFormatting color(Zona q) {
        return switch (q) {
            case BOSQUE, PANTANO -> ChatFormatting.DARK_GREEN;
            case HIELO -> ChatFormatting.AQUA;
            case ABISMO -> ChatFormatting.DARK_AQUA;
            case CRISTAL -> ChatFormatting.LIGHT_PURPLE;
            case DESIERTO, CENIZA -> ChatFormatting.GOLD;
            case HONGOS, CARMESI -> ChatFormatting.RED;
            default -> ChatFormatting.WHITE;
        };
    }

    private static void aplicar(ServerLevel nivel, ServerPlayer p, Estado e, Zona q, boolean cueva, int t) {
        switch (q) {
            case HIELO -> {
                // Abriga una pieza de cuero, igual que en la nieve en polvo de vanilla, o estar pegado a una luz.
                boolean abrigado = !p.canFreeze() || nivel.getBrightness(LightLayer.BLOCK, p.blockPosition()) >= 12;
                e.medidor = limitar(e.medidor + (abrigado ? -1 / 80.0 : 1 / 900.0));
                // Vanilla pone la pantalla helada, frena y hace el daño; le resta 2 por tick, de ahí el margen.
                p.setTicksFrozen((int) (e.medidor * (p.getTicksRequiredToFreeze() + 5)));
                medidor(p, e, "frio", ChatFormatting.AQUA, t);
            }
            case DESIERTO -> {
                boolean sol = !cueva && nivel.canSeeSky(p.blockPosition()) && metal(p) >= 2;
                e.medidor = limitar(e.medidor + (sol ? 1 / 400.0 : -1 / 100.0));
                if (e.medidor >= 1 && t % 20 == 0) {
                    efecto(p, MobEffects.MOVEMENT_SLOWDOWN, 40, 1);
                    efecto(p, MobEffects.HUNGER, 40, 1);
                }
                medidor(p, e, "calor", ChatFormatting.GOLD, t);
            }
            case ABISMO -> {
                e.medidor = limitar(e.medidor + (p.isSprinting() ? 1 / 140.0 : p.isCrouching() ? -1 / 80.0 : -1 / 200.0));
                if (e.medidor >= 1) {
                    e.medidor = 0;
                    efecto(p, MobEffects.DARKNESS, 160, 0);
                    efecto(p, MobEffects.GLOWING, 160, 0);
                    sonido(nivel, p.position(), SoundEvents.WARDEN_ROAR, 2F, 1F);
                    p.displayClientMessage(Component.translatable("purgatorio.desafio.oido").withStyle(ChatFormatting.DARK_AQUA), true);
                } else medidor(p, e, "ruido", ChatFormatting.DARK_AQUA, t);
            }
            case PANTANO -> {
                if (p.isInWater() && !p.hasEffect(MobEffects.POISON)) efecto(p, MobEffects.POISON, 70, 0);
            }
            case HONGOS -> {
                if (t % 20 == 0) efecto(p, MobEffects.JUMP, 40, 2);
            }
            case CARMESI -> {
                if (t - e.golpe > 600 && t % 20 == 0) efecto(p, MobEffects.HUNGER, 40, 1);
            }
            case CENIZA -> {
                if (t < e.siguiente) return;
                e.siguiente = t + 200 + p.getRandom().nextInt(120);
                if (cueva || !nivel.canSeeSky(p.blockPosition())) return;
                Vec3 v = new Vec3(p.getX() + p.getRandom().nextGaussian(), 0, p.getZ() + p.getRandom().nextGaussian());
                int y = nivel.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(v.x), (int) Math.floor(v.z));
                meteoros.add(new Meteoro(new Vec3(v.x, y, v.z), t + 36));
                sonido(nivel, p.position(), SoundEvents.GHAST_SHOOT, 1.5F, 0.6F);
            }
            case CEMENTERIO -> {
                if (t < e.siguiente) return;
                e.siguiente = t + 300 + p.getRandom().nextInt(200);
                muerto(nivel, p);
            }
            default -> {}
        }
    }

    private static double limitar(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static void efecto(ServerPlayer p, MobEffect que, int ticks, int nivel) {
        p.addEffect(new MobEffectInstance(que, ticks, nivel, true, false, true));
    }

    private static void sonido(ServerLevel nivel, Vec3 v, SoundEvent s, float volumen, float tono) {
        nivel.playSound(null, v.x, v.y, v.z, s, SoundSource.HOSTILE, volumen, tono);
    }

    private static void medidor(ServerPlayer p, Estado e, String clave, ChatFormatting color, int t) {
        if (t % 10 != 0 || e.medidor < 0.08) return;
        int n = (int) Math.ceil(e.medidor * 10);
        p.displayClientMessage(Component.translatable("purgatorio.desafio." + clave).append(" ").withStyle(color)
                .append(Component.literal("|".repeat(n)).withStyle(e.medidor > 0.75 ? ChatFormatting.RED : color))
                .append(Component.literal("|".repeat(10 - n)).withStyle(ChatFormatting.DARK_GRAY)), true);
    }

    private static int metal(ServerPlayer p) {
        int n = 0;
        for (ItemStack s : p.getArmorSlots()) if (s.getItem() instanceof ArmorItem a && a.getMaterial() != ArmorMaterials.LEATHER) n++;
        return n;
    }

    private static void niebla(ServerPlayer p, Estado e, boolean si) {
        if (e.niebla == si) return;
        e.niebla = si;
        Red.enviar(p, new Red.Niebla(si));
    }

    /** En la ciudad, a la vez para todos: se les ve a través de las paredes. */
    private static void campana(ServerLevel nivel) {
        for (ServerPlayer p : nivel.players()) {
            if (!rige(p, Zona.CIUDAD)) continue;
            efecto(p, MobEffects.GLOWING, 100, 0);
            sonido(nivel, p.position(), SoundEvents.BELL_BLOCK, 2F, 0.6F);
        }
    }

    /** Se levanta cerca, nunca encima, y sin juntar más de tres por jugador. */
    private static void muerto(ServerLevel nivel, ServerPlayer p) {
        if (Mobs.pacifico(p.server) || Mobs.cerca(nivel, p.position(), 28) >= 3) return;
        for (int i = 0; i < 12; i++) {
            double a = p.getRandom().nextDouble() * Math.PI * 2, d = 7 + p.getRandom().nextDouble() * 6;
            BlockPos pos = Arena.cerca(nivel, p.position(), p.getX() + Math.cos(a) * d, p.getZ() + Math.sin(a) * d);
            if (pos == null || Math.abs(pos.getY() - p.getY()) > 8 || Mobs.crear(nivel, p.getRandom().nextInt(3) == 0 ? Mobs.Tipo.ESQUELETO : Mobs.Tipo.ZOMBI, pos) == null) continue;
            Vec3 v = Vec3.atBottomCenterOf(pos);
            nivel.sendParticles(ParticleTypes.SOUL, v.x, v.y + 0.3, v.z, 25, 0.4, 0.4, 0.4, 0.03);
            sonido(nivel, v, SoundEvents.SOUL_ESCAPE, 2F, 0.7F);
            return;
        }
    }

    private static void particula(ServerLevel nivel, ParticleOptions tipo, double x, double y, double z, int n, double ancho, double fuerza) {
        for (ServerPlayer p : nivel.players()) nivel.sendParticles(p, tipo, true, x, y, z, n, ancho, 0.1, ancho, fuerza);
    }

    private static void tickMeteoros(ServerLevel nivel, int t) {
        for (Iterator<Meteoro> i = meteoros.iterator(); i.hasNext(); ) {
            Meteoro m = i.next();
            int falta = m.cae - t;
            if (falta > 0) {
                // Un círculo en el suelo marca de dónde hay que apartarse mientras cae.
                double a = t * 0.9;
                for (int k = 0; k < 4; k++) particula(nivel, ParticleTypes.FLAME, m.pos.x + Math.cos(a + k * 1.571) * 2.6, m.pos.y + 0.15, m.pos.z + Math.sin(a + k * 1.571) * 2.6, 1, 0, 0);
                particula(nivel, ParticleTypes.LAVA, m.pos.x, m.pos.y + falta * 0.9, m.pos.z, 3, 0.2, 0);
                particula(nivel, ParticleTypes.LARGE_SMOKE, m.pos.x, m.pos.y + falta * 0.9, m.pos.z, 4, 0.2, 0);
                continue;
            }
            i.remove();
            particula(nivel, ParticleTypes.EXPLOSION_EMITTER, m.pos.x, m.pos.y + 0.5, m.pos.z, 1, 0, 0);
            sonido(nivel, m.pos, SoundEvents.GENERIC_EXPLODE, 1.5F, 1.1F);
            // Sin romper bloques: solo daña a quien siga dentro del círculo.
            for (LivingEntity v : nivel.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(m.pos, 6, 5, 6))) {
                if (v.position().subtract(m.pos).horizontalDistance() > 2.8 || v instanceof ServerPlayer p && !afecta(p)) continue;
                if (v.hurt(nivel.damageSources().explosion(null, null), 6F)) v.setSecondsOnFire(3);
            }
        }
    }

    // ---------------------------------------------------------------- daño, curación y saltos

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void alDanar(LivingDamageEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0 || !(e.getSource().getEntity() instanceof ServerPlayer p) || p == e.getEntity() || e.getSource().is(DamageTypes.THORNS)) return;
        // Lo que sobra del golpe que remata no cuenta.
        float hecho = Math.min(e.getAmount(), e.getEntity().getHealth());
        if (rige(p, Zona.CRISTAL)) {
            // El eco nunca mata: deja medio corazón.
            float eco = Math.min(hecho * 0.25F, p.getHealth() - 1);
            if (eco > 0) p.hurt(p.damageSources().thorns(e.getEntity()), eco);
        } else if (rige(p, Zona.CARMESI)) {
            p.heal(hecho * 0.25F);
            Estado x = estados.get(p.getUUID());
            if (x != null) x.golpe = p.server.getTickCount();
        }
    }

    /** En los huesos no cura la comida; las pociones, la manzana dorada y demás, sí. */
    @SubscribeEvent
    public static void alCurarse(LivingHealEvent e) {
        if (e.getAmount() <= 1 && e.getEntity() instanceof ServerPlayer p && !p.hasEffect(MobEffects.REGENERATION) && rige(p, Zona.HUESOS)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void alCaer(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Estado x = estados.get(p.getUUID());
        if (rige(p, Zona.HONGOS) || x != null && p.server.getTickCount() < x.caida) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void alSaltar(LivingEvent.LivingJumpEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && rige(p, Zona.HONGOS)) p.causeFoodExhaustion(0.7F);
    }
}
