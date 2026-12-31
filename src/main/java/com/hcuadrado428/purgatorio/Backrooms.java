package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.mapa.Nivel0;
import com.hcuadrado428.purgatorio.monstruos.Bulto;
import com.hcuadrado428.purgatorio.monstruos.Monstruo;
import com.hcuadrado428.purgatorio.monstruos.Monstruos;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Lo que pasa en las backrooms: se entra atravesando un suelo falso y se sale tocando una puerta verde, que deja junto
 * al portal de la plaza. Cuanto más se aguanta, más hostiles vienen y mejores son los cofres. El laberinto lo dibuja
 * {@link Nivel0}.
 */
public final class Backrooms {
    /** Segundos sin nadie más, segundos entre un hostil más y otro, y máximo alrededor de cada uno. */
    private static final int CALMA = 45, MAXIMO = 14;
    /** Lo más cerca y lo más lejos de alguien que aparecen, y lo cerca que puede haber uno de donde cae alguien. */
    private static final int DESDE = 28, HASTA = 46, LIMPIO = 40;
    /** Los que puede haber de más en el piso de abajo. */
    private static final int ABAJO_MAS = 4;
    /** Los que puede haber escondidos alrededor de cada uno nada más llegar, además de los que andan sueltos. */
    private static final int ACECHAN = 2;
    /** Segundos dentro desde los que cambian los hostiles y los cofres. */
    private static final int RATO = 120, MUCHO = 300;
    /** Hasta dónde se cuentan los que ya hay, y a qué distancia de todos se van. */
    private static final int CERCA = 52, LEJOS = 72;

    /** Quien ha tocado el fondo del agujero (true) o la puerta (false). Se le mueve en el tick, no a mitad de su paso. */
    private static final Map<UUID, Boolean> pendientes = new HashMap<>();
    /** Quién está en el piso de abajo, para avisar solo al llegar. */
    private static final Set<UUID> enAlmacen = new HashSet<>();

    private Backrooms() {}

    static boolean dentro(Entity e) {
        return e.level().dimension() == Arena.DIMENSION && Nivel0.dentro(e.getY());
    }

    static boolean almacen(Entity e) {
        return dentro(e) && Nivel0.abajo(e.getY());
    }

    static void cae(ServerPlayer p) {
        if (p.isAlive() && !p.isSpectator() && p.level().dimension() == Arena.DIMENSION) pendientes.put(p.getUUID(), true);
    }

    static void sale(ServerPlayer p) {
        if (p.isAlive() && !p.isSpectator() && dentro(p)) pendientes.put(p.getUUID(), false);
    }

    /** Al que acaba de caer nadie le hace caso, salvo que se lo busque. */
    public static boolean perseguible(ServerPlayer p) {
        return Arena.participa(p) && (!dentro(p) || DatosEvento.de(p.server).abajo.getOrDefault(p.getUUID(), 0) >= CALMA);
    }

    @SubscribeEvent
    public static void alFijarse(LivingChangeTargetEvent e) {
        if (e.getNewTarget() instanceof ServerPlayer p && Fauna.esDeBackrooms(e.getEntity()) && !perseguible(p) && e.getEntity().getLastHurtByMob() != p) e.setCanceled(true);
    }

    // ---------------------------------------------------------------- entrar y salir

    private static void entrar(ServerPlayer p) {
        ServerLevel nivel = Arena.nivel(p.server);
        BlockPos b = sitio(nivel);
        // Si la zona ya no deja nada de las backrooms dentro, no se puede mandar a nadie a morir allí.
        if (b == null) {
            Arena.aparecer(p);
            return;
        }
        // Dos segundos a oscuras: mientras llega el terreno se vería el cielo.
        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 45, 0, false, false, false));
        // Sin el terreno ya cargado en el servidor no habría suelo todavía, y seguiría cayendo hasta el vacío.
        for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) nivel.getChunk((b.getX() >> 4) + i, (b.getZ() >> 4) + j);
        // Desde el techo, para que se note que se cae.
        ir(p, nivel, Vec3.atBottomCenterOf(b.above(2)));
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("purgatorio.backrooms.sub").withStyle(ChatFormatting.GRAY)));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("purgatorio.backrooms").withStyle(ChatFormatting.YELLOW)));
        p.playNotifySound(Sonidos.CAIDA, SoundSource.MASTER, 1F, 1F);
    }

    /** Un sitio de dentro de la zona, lejos de los demás y sin ninguna puerta a la vista. */
    static BlockPos sitio(ServerLevel nivel) {
        Random r = new Random(nivel.getRandom().nextLong());
        Nivel0.Parte parte = enZona(nivel, -1, 5);
        if (parte == null) return null;
        List<Mob> bichos = Fauna.vivos(nivel.getServer()).stream().filter(Fauna::esDeBackrooms).toList();
        for (int separacion = 48; separacion >= 0; separacion -= 24) {
            int s = separacion;
            BlockPos b = Nivel0.sitio(r, parte, q -> (s == 0 || bichos.stream().noneMatch(m -> m.blockPosition().closerThan(q, LIMPIO))) && (s == 0 || cercana(nivel.getServer(), q, 45) == null && nivel.getNearestPlayer(q.getX(), q.getY(), q.getZ(), s, false) == null));
            if (b != null) return b;
        }
        return null;
    }

    /** Lo que la zona deja de un cuadrante (o de todo, con -1), o null. */
    private static Nivel0.Parte enZona(ServerLevel nivel, int cuadrante, int margen) {
        WorldBorder b = nivel.getWorldBorder();
        return Nivel0.Parte.cuadrante(cuadrante).recortar(b.getMinX() + margen, b.getMinZ() + margen, b.getMaxX() - margen, b.getMaxZ() - margen);
    }

    private static boolean enZona(ServerLevel nivel, BlockPos b, int margen) {
        return nivel.getWorldBorder().getDistanceToBorder(b.getX(), b.getZ()) > margen;
    }

    private static void salir(ServerPlayer p) {
        ServerLevel nivel = Arena.nivel(p.server);
        BlockPos portal = Arena.portal(p.server), sitio = null;
        for (int k = 0; k < 60 && sitio == null; k++) {
            double a = nivel.getRandom().nextDouble() * Math.PI * 2, d = 6 + nivel.getRandom().nextDouble() * 6;
            BlockPos b = Arena.superficie(nivel, portal.getX() + Math.cos(a) * d, portal.getZ() + Math.sin(a) * d);
            // A ras de la plaza, no en lo alto del arco.
            if (b != null && Math.abs(b.getY() - portal.getY()) <= 4 && enZona(nivel, b, 1)) sitio = b;
        }
        if (sitio == null) sitio = Arena.sitioGenerado(nivel, 30);
        ir(p, nivel, Vec3.atBottomCenterOf(sitio));
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(portal.above(3)));
        Arena.proteger(p, 3);
        p.displayClientMessage(Component.translatable("purgatorio.backrooms.fuera").withStyle(ChatFormatting.GREEN), true);
        p.playNotifySound(Sonidos.SALIDA, SoundSource.MASTER, 1F, 1F);
    }

    private static void ir(ServerPlayer p, ServerLevel nivel, Vec3 v) {
        p.stopRiding();
        p.teleportTo(nivel, v.x, v.y, v.z, p.getRandom().nextFloat() * 360F, 0F);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
    }

    // ---------------------------------------------------------------- las puertas verdes

    /** Al empezar cada partida cambian todas de sitio. */
    static void moverPuertas(MinecraftServer server) {
        for (int i = 0; i < 4; i++) mover(server, i);
        asegurar(server);
    }

    private static boolean mover(MinecraftServer server, int i) {
        ServerLevel nivel = Arena.nivel(server);
        DatosEvento datos = DatosEvento.de(server);
        BlockPos antes = datos.salidas[i];
        if (antes != null) for (int y = 0; y < 2; y++) nivel.setBlockAndUpdate(antes.above(y), Blocks.AIR.defaultBlockState());
        datos.salidas[i] = null;
        datos.setDirty();
        Nivel0.Parte parte = enZona(nivel, i, 6);
        Random r = new Random(nivel.getRandom().nextLong());
        for (int lejos = 90; lejos >= 30 && parte != null; lejos -= 30) {
            int l = lejos;
            Nivel0.Puerta p = Nivel0.puerta(r, parte, b -> cercana(server, b, l) == null && (antes == null || !b.closerThan(antes, l)) && !datos.cofres.containsKey(b));
            if (p == null) continue;
            BlockState s = Bloques.PUERTA_VERDE.get().defaultBlockState().setValue(Bloques.PuertaVerde.MIRA, p.mira());
            nivel.setBlockAndUpdate(p.pos(), s.setValue(Bloques.PuertaVerde.MITAD, DoubleBlockHalf.LOWER));
            nivel.setBlockAndUpdate(p.pos().above(), s.setValue(Bloques.PuertaVerde.MITAD, DoubleBlockHalf.UPPER));
            datos.salidas[i] = p.pos();
            return true;
        }
        return false;
    }

    /** Las que la zona haya dejado fuera se ponen dentro, en su cuadrante si queda algo de él. */
    static void asegurar(MinecraftServer server) {
        ServerLevel nivel = Arena.nivel(server);
        DatosEvento datos = DatosEvento.de(server);
        for (int i = 0; i < 4; i++) {
            BlockPos b = datos.salidas[i];
            if (b == null || !enZona(nivel, b, 2) || nivel.isLoaded(b) && !nivel.getBlockState(b).is(Bloques.PUERTA_VERDE.get())) mover(server, i);
        }
    }

    /** La puerta más cercana a ese punto que esté a menos de esa distancia, o null. */
    private static BlockPos cercana(MinecraftServer server, BlockPos de, double hasta) {
        BlockPos mejor = null;
        for (BlockPos b : DatosEvento.de(server).salidas) if (b != null && b.closerThan(de, hasta) && (mejor == null || b.distSqr(de) < mejor.distSqr(de))) mejor = b;
        return mejor;
    }

    /** Para que un admin vaya a verla: el principio de la escalera más cercana, en ese piso. */
    static Nivel0.Puerta escaleraCercana(ServerPlayer p, boolean abajo) {
        return Nivel0.bajadas(abajo).stream().min(java.util.Comparator.comparingDouble(q -> q.pos().distToCenterSqr(p.getX(), q.pos().getY(), p.getZ()))).orElseThrow();
    }

    /** Para que un admin vaya a verla. */
    static BlockPos puertaCercana(ServerPlayer p) {
        asegurar(p.server);
        return cercana(p.server, p.blockPosition(), 1e6);
    }

    // ---------------------------------------------------------------- premio por aguantar

    /** 0 recién llegado, 1 si lleva un rato y 2 si lleva mucho. */
    static int nivel(int segundos) {
        return segundos >= MUCHO ? 2 : segundos >= RATO ? 1 : 0;
    }

    /** En el piso de abajo, uno más. */
    static int nivel(ServerPlayer p) {
        return Math.min(2, nivel(DatosEvento.de(p.server).abajo.getOrDefault(p.getUUID(), 0)) + (almacen(p) ? 1 : 0));
    }

    private static void pisos(List<ServerPlayer> gente) {
        for (ServerPlayer p : gente) {
            if (!almacen(p)) enAlmacen.remove(p.getUUID());
            else if (enAlmacen.add(p.getUUID())) {
                p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
                p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("purgatorio.backrooms.almacen.sub").withStyle(ChatFormatting.GRAY)));
                p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("purgatorio.backrooms.almacen").withStyle(ChatFormatting.DARK_GRAY)));
            }
        }
        enAlmacen.removeIf(id -> gente.stream().noneMatch(p -> p.getUUID().equals(id)));
    }

    private static void avisar(ServerPlayer p, int segundos) {
        if (segundos != RATO && segundos != MUCHO) return;
        p.displayClientMessage(Component.translatable("purgatorio.backrooms.nivel" + nivel(segundos)).withStyle(segundos == MUCHO ? ChatFormatting.GOLD : ChatFormatting.YELLOW), true);
        p.playNotifySound(Sonidos.RATO, SoundSource.MASTER, 1F, segundos == MUCHO ? 0.85F : 1F);
    }

    // ---------------------------------------------------------------- tick

    static void alTick(MinecraftServer server) {
        // Por si acaso: nadie se queda por debajo del mundo.
        for (ServerPlayer p : Arena.nivel(server).players()) if (p.getY() < Nivel0.MINIMO - 1) cae(p);
        if (!pendientes.isEmpty()) {
            Map<UUID, Boolean> ahora = new HashMap<>(pendientes);
            pendientes.clear();
            ahora.forEach((id, cae) -> {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p == null || !p.isAlive() || p.level().dimension() != Arena.DIMENSION) return;
                if (cae) entrar(p);
                else salir(p);
            });
        }
        if (server.getTickCount() % 20 != 7) return;
        ServerLevel nivel = Arena.nivel(server);
        List<ServerPlayer> gente = nivel.players().stream().filter(p -> p.isAlive() && dentro(p) && (Arena.participa(p) || Arena.visita(p))).toList();
        DatosEvento datos = DatosEvento.de(server);
        // A quien no está conectado se le guarda: o se ha cerrado el servidor, o ya se le borró al irse.
        if (datos.abajo.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) != null && gente.stream().noneMatch(p -> p.getUUID().equals(id)))) datos.setDirty();
        List<Mob> suyos = Fauna.vivos(server).stream().filter(Fauna::esDeBackrooms).toList();
        for (Mob m : suyos) if (gente.stream().noneMatch(p -> p.distanceToSqr(m) < LEJOS * LEJOS)) m.discard();
        pisos(gente);
        if (gente.isEmpty()) return;
        asegurar(server);
        datos.setDirty();
        boolean salen = datos.fauna.admite(true) && !datos.faunaParada && !Mobs.pacifico(server);
        List<Mob> vivos = new ArrayList<>(suyos);
        vivos.removeIf(Entity::isRemoved);
        for (ServerPlayer p : gente) {
            int s = datos.abajo.merge(p.getUUID(), 1, Integer::sum);
            avisar(p, s);
            if (!salen || s < CALMA) continue;
            boolean almacen = almacen(p);
            if (nivel.getRandom().nextInt(6) == 0 && vivos.stream().filter(m -> alAcecho(m) && m.distanceToSqr(p) < CERCA * CERCA && almacen(m) == almacen).count() < ACECHAN + nivel(p)) {
                Mob m = emboscar(nivel, p, gente);
                if (m != null) vivos.add(m);
            }
            if (vivos.stream().filter(m -> !alAcecho(m) && m.distanceToSqr(p) < CERCA * CERCA && almacen(m) == almacen).count() >= tope(s) + (almacen ? ABAJO_MAS : 0)) continue;
            // Al principio uno cada diez segundos, más o menos; a los cinco minutos, uno cada dos o tres.
            if (nivel.getRandom().nextInt(Math.max(2, 10 - s / 40)) != 0) continue;
            // Abajo ya empiezan como si se llevara un rato.
            Mob m = sacar(nivel, p, gente, almacen ? s + RATO : s);
            if (m != null) vivos.add(m);
        }
    }

    /** Uno más cada {@link Config#BACKROOMS_RITMO} segundos. */
    static int tope(int segundos) {
        return Math.min(MAXIMO, 1 + (segundos - CALMA) / Config.BACKROOMS_RITMO.get());
    }

    /** Al principio, de los flojos. Los que disparan, envenenan o pegan fuerte vienen después. */
    static List<EntityType<? extends Mob>> quienes(int segundos) {
        List<EntityType<? extends Mob>> l = new ArrayList<>(List.of(EntityType.HUSK, EntityType.SILVERFISH));
        List<EntityType<? extends Mob>> propios = List.of(Monstruos.BULTO.get(), Monstruos.EMPAPELADO.get(), Monstruos.LAMPARA.get());
        l.addAll(List.of(Monstruos.BULTO.get(), Monstruos.BULTO.get()));
        if (segundos >= RATO) l.addAll(List.of(EntityType.SPIDER, EntityType.SKELETON));
        if (segundos >= RATO) l.addAll(propios);
        if (segundos >= (RATO + MUCHO) / 2) l.addAll(List.of(EntityType.ENDERMAN, EntityType.CAVE_SPIDER, EntityType.STRAY));
        if (segundos >= (RATO + MUCHO) / 2) l.addAll(propios);
        if (segundos >= MUCHO) l.addAll(List.of(EntityType.WITHER_SKELETON, EntityType.VINDICATOR));
        if (segundos >= MUCHO) l.addAll(propios);
        return l;
    }

    /** Detrás de alguna pared, para que nadie lo vea aparecer, y a una buena distancia de todos. */
    private static Mob sacar(ServerLevel nivel, ServerPlayer p, List<ServerPlayer> gente, int segundos) {
        List<EntityType<? extends Mob>> l = quienes(segundos);
        // En el almacén no hay moqueta por debajo de la que ir.
        if (almacen(p)) l.removeIf(t -> t == Monstruos.BULTO.get());
        Mob m = poner(nivel, p, gente, l.get(nivel.getRandom().nextInt(l.size())), (q, b) -> !(q instanceof Bulto x) || x.esconderse(b));
        if (m == null) return null;
        AttributeInstance vista = m.getAttribute(Attributes.FOLLOW_RANGE);
        // Al principio dan vueltas y solo van a por quien ven. Con el tiempo, ya salen a buscarlo.
        if (segundos >= RATO && perseguible(p)) {
            if (vista != null) vista.setBaseValue(56);
            m.setTarget(p);
        } else if (vista != null) vista.setBaseValue(24);
        // Entre tanta pared hay que dar rodeos: con lo que buscan de serie se quedan parados detrás de una.
        m.getNavigation().setMaxVisitedNodesMultiplier(4F);
        return m;
    }

    /** Uno que se queda haciéndose pasar por pared o por lámpara hasta que alguien se acerque. */
    private static Mob emboscar(ServerLevel nivel, ServerPlayer p, List<ServerPlayer> gente) {
        EntityType<? extends Mob> tipo = almacen(p) || nivel.getRandom().nextBoolean() ? Monstruos.LAMPARA.get() : Monstruos.EMPAPELADO.get();
        return poner(nivel, p, gente, tipo, (m, b) -> ((Monstruo) m).esconderse(b));
    }

    static boolean alAcecho(Mob m) {
        return m instanceof Monstruo x && x.escondido() && !(x instanceof Bulto);
    }

    private static Mob poner(ServerLevel nivel, ServerPlayer p, List<ServerPlayer> gente, EntityType<? extends Mob> tipo, java.util.function.BiPredicate<Mob, BlockPos> coloca) {
        boolean almacen = almacen(p);
        for (int k = 0; k < 40; k++) {
            double a = nivel.getRandom().nextDouble() * Math.PI * 2, d = DESDE + nivel.getRandom().nextDouble() * (HASTA - DESDE);
            BlockPos b = BlockPos.containing(p.getX() + Math.cos(a) * d, Nivel0.pie(almacen), p.getZ() + Math.sin(a) * d);
            if (!Nivel0.libre(almacen, b.getX(), b.getZ()) || !nivel.isPositionEntityTicking(b) || !enZona(nivel, b, 2)) continue;
            Vec3 v = Vec3.atCenterOf(b.above());
            if (gente.stream().anyMatch(q -> q.distanceToSqr(v) < DESDE * DESDE || q.distanceToSqr(v) < 64 * 64
                    && nivel.clip(new ClipContext(q.getEyePosition(), v, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, q)).getType() == HitResult.Type.MISS)) continue;
            Mob m = Fauna.deBackrooms(nivel, tipo, b, q -> coloca.test(q, b));
            if (m != null) return m;
        }
        return null;
    }

    static void olvidar(MinecraftServer server) {
        DatosEvento.de(server).abajo.clear();
        pendientes.clear();
        enAlmacen.clear();
    }

    /** Irse por su cuenta pone el tiempo a cero. Si es el servidor el que se cierra, no. */
    @SubscribeEvent
    public static void alSalir(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !Evento.cerrando(p.server) && DatosEvento.de(p.server).abajo.remove(p.getUUID()) != null) DatosEvento.de(p.server).setDirty();
    }

    // ---------------------------------------------------------------- las paredes no se tocan

    /** Sin esto se iría en línea recta a picotazos. Un admin en creativo sí puede. */
    private static boolean prohibido(LevelAccessor nivel, BlockPos pos, Entity quien) {
        return nivel instanceof Level l && l.dimension() == Arena.DIMENSION && Nivel0.dentro(pos.getY()) && !(quien instanceof ServerPlayer p && p.isCreative());
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void alRomper(BlockEvent.BreakEvent e) {
        if (prohibido(e.getLevel(), e.getPos(), e.getPlayer())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void alColocar(BlockEvent.EntityPlaceEvent e) {
        if (prohibido(e.getLevel(), e.getPos(), e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void alUsar(PlayerInteractEvent.RightClickBlock e) {
        Item i = e.getItemStack().getItem();
        // Con un mechero se saltaría lo anterior. El cofre que se esté tocando sí se abre.
        if (!e.getLevel().isClientSide && (i instanceof FlintAndSteelItem || i instanceof FireChargeItem) && prohibido(e.getLevel(), e.getPos(), e.getEntity())) e.setUseItem(Event.Result.DENY);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void alUsar(PlayerInteractEvent.RightClickItem e) {
        if (!e.getLevel().isClientSide && e.getItemStack().getItem() instanceof BucketItem && prohibido(e.getLevel(), e.getPos(), e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void alExplotar(ExplosionEvent.Detonate e) {
        if (e.getLevel().dimension() == Arena.DIMENSION) e.getAffectedBlocks().removeIf(b -> Nivel0.dentro(b.getY()));
    }

    @SubscribeEvent
    public static void alCerrar(ServerStoppedEvent e) {
        pendientes.clear();
        enAlmacen.clear();
    }
}
