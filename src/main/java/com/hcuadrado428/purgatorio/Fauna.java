package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.mapa.Mapa;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;

/**
 * Los mobs que aparecen solos, según el bioma: animales y hostiles vanilla y, si está Archie's Dinosaurs, sus dinosaurios
 * menos el jefe. Van saliendo poco a poco mientras no haya bastantes, y de cada tipo solo si hay pocos de ese tipo. En las
 * cuevas cada caverna tiene los suyos; en la superficie salen cerca de quien juega y se van cuando no queda nadie alrededor.
 * No se usa la aparición de vanilla porque llena el mapa y no distingue las cuevas.
 */
public final class Fauna {
    /** Partida o tanda a la que pertenece cada uno: los de otra se van al cargarse su chunk. */
    private static final String TANDA = "purgatorio_fauna", HOSTIL = "purgatorio_fauna_hostil", CAVERNA = "purgatorio_fauna_caverna";
    private static final String DINOS = "ec_ad";
    private static final ResourceLocation GUARDIAN = new ResourceLocation(DINOS, "guardian_minion");
    /** Lo que se apunta en vez de la caverna: los de la superficie y los que llama otro. */
    private static final int CAMPO = -1, ESBIRRO = -2, BACKROOMS = -3;
    /** En la superficie: hasta dónde se cuentan los que ya hay, a qué distancia se van y cuánto separa a dos dinosaurios. */
    private static final int RADIO = 70, LEJOS = 110, ENTRE_DINOS = 140;

    /** Los que puede haber a la vez en una caverna. */
    private static final int MANSOS_CAVERNA = 7, HOSTILES_CAVERNA = 5;

    public enum Modo {
        NINGUNO, PACIFICOS, HOSTILES, TODOS;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        boolean admite(boolean hostil) {
            return this == TODOS || this == (hostil ? HOSTILES : PACIFICOS);
        }
    }

    /** Cuándo toca reponer cada clase de cada caverna, en ticks del servidor. */
    private static final Map<Integer, Integer> turnos = new HashMap<>();

    private Fauna() {}

    // ---------------------------------------------------------------- quién vive en cada sitio

    /** Dónde sale: los peces en el agua, y los lavagantes sobre la lava, porque fuera de ella tiritan. */
    private enum Medio {
        SUELO, AGUA, LAVA;

        static Medio de(FluidState f) {
            return f.is(FluidTags.WATER) ? AGUA : f.is(FluidTags.LAVA) ? LAVA : SUELO;
        }
    }

    /** {@code hasta} es también el máximo de ese tipo que puede haber cerca: con tantos ya no salen más. */
    private record Bicho(EntityType<? extends Mob> tipo, int desde, int hasta, Medio medio) {}

    private static Bicho b(EntityType<? extends Mob> tipo, int desde, int hasta) {
        return new Bicho(tipo, desde, hasta, Medio.SUELO);
    }

    private static Bicho agua(EntityType<? extends Mob> tipo, int desde, int hasta) {
        return new Bicho(tipo, desde, hasta, Medio.AGUA);
    }

    private static Bicho lava(EntityType<? extends Mob> tipo, int desde, int hasta) {
        return new Bicho(tipo, desde, hasta, Medio.LAVA);
    }

    /** Un dinosaurio, o null si no está el mod. */
    @SuppressWarnings("unchecked")
    private static Bicho dino(String nombre, int desde, int hasta, Medio medio) {
        ResourceLocation id = new ResourceLocation(DINOS, nombre);
        return ForgeRegistries.ENTITY_TYPES.containsKey(id) ? new Bicho((EntityType<? extends Mob>) ForgeRegistries.ENTITY_TYPES.getValue(id), desde, hasta, medio) : null;
    }

    private static List<Bicho> mansos(Mapa.Zona z) {
        return switch (z) {
            case BOSQUE -> List.of(b(EntityType.COW, 2, 3), b(EntityType.PIG, 2, 3), b(EntityType.SHEEP, 2, 3), b(EntityType.CHICKEN, 2, 3), b(EntityType.RABBIT, 2, 3),
                    b(EntityType.WOLF, 2, 2), b(EntityType.FOX, 2, 2), b(EntityType.HORSE, 2, 2), b(EntityType.BEE, 2, 3));
            case CEMENTERIO -> List.of(b(EntityType.CAT, 2, 2), b(EntityType.BAT, 2, 3), b(EntityType.RABBIT, 2, 3), b(EntityType.SKELETON_HORSE, 1, 2));
            case CIUDAD -> List.of(b(EntityType.CAT, 2, 3), b(EntityType.CHICKEN, 2, 3), b(EntityType.PIG, 2, 3), b(EntityType.COW, 2, 2), b(EntityType.WOLF, 2, 2), b(EntityType.DONKEY, 1, 2));
            case HONGOS -> List.of(b(EntityType.MOOSHROOM, 2, 4), b(EntityType.FROG, 2, 3), b(EntityType.SNIFFER, 1, 1));
            case PANTANO -> List.of(b(EntityType.FROG, 2, 3), b(EntityType.TURTLE, 2, 2), b(EntityType.CHICKEN, 2, 3), b(EntityType.PIG, 2, 3));
            case ABISMO -> List.of(b(EntityType.BAT, 2, 4), b(EntityType.SKELETON_HORSE, 1, 2));
            case HIELO -> List.of(b(EntityType.FOX, 2, 3), b(EntityType.POLAR_BEAR, 1, 1), b(EntityType.RABBIT, 2, 3), b(EntityType.WOLF, 2, 2), b(EntityType.SHEEP, 2, 3));
            case CRISTAL -> List.of(b(EntityType.ALLAY, 2, 3), b(EntityType.SHEEP, 2, 3), b(EntityType.HORSE, 2, 2));
            case HUESOS -> List.of(b(EntityType.SKELETON_HORSE, 1, 2), b(EntityType.DONKEY, 1, 2), b(EntityType.RABBIT, 2, 3));
            case DESIERTO -> List.of(b(EntityType.CAMEL, 1, 2), b(EntityType.RABBIT, 2, 3), b(EntityType.DONKEY, 1, 2), b(EntityType.LLAMA, 2, 2));
            case CENIZA -> List.of(lava(EntityType.STRIDER, 2, 4));
            case CARMESI -> List.of(b(EntityType.MOOSHROOM, 2, 4));
            case CENTRO -> List.of(b(EntityType.CHICKEN, 2, 3), b(EntityType.CAT, 2, 2), b(EntityType.RABBIT, 2, 3), b(EntityType.COW, 2, 2), b(EntityType.SHEEP, 2, 2));
        };
    }

    private static List<Bicho> hostiles(Mapa.Zona z) {
        return switch (z) {
            case BOSQUE -> List.of(b(EntityType.ZOMBIE, 1, 2), b(EntityType.SKELETON, 1, 2), b(EntityType.SPIDER, 1, 2), b(EntityType.CREEPER, 1, 1), b(EntityType.WITCH, 1, 1), b(EntityType.ENDERMAN, 1, 1));
            case CEMENTERIO -> List.of(b(EntityType.ZOMBIE, 2, 3), b(EntityType.ZOMBIE_VILLAGER, 1, 2), b(EntityType.SKELETON, 1, 2), b(EntityType.SPIDER, 1, 2), b(EntityType.WITCH, 1, 1));
            case CIUDAD -> List.of(b(EntityType.ZOMBIE, 2, 2), b(EntityType.ZOMBIE_VILLAGER, 1, 2), b(EntityType.PILLAGER, 1, 2), b(EntityType.VINDICATOR, 1, 1), b(EntityType.CREEPER, 1, 1));
            case HONGOS -> List.of(b(EntityType.CREEPER, 1, 1), b(EntityType.SLIME, 1, 2), b(EntityType.SPIDER, 1, 2), b(EntityType.WITCH, 1, 1), b(EntityType.ZOMBIE, 1, 2));
            case PANTANO -> List.of(b(EntityType.SLIME, 1, 2), b(EntityType.DROWNED, 1, 2), b(EntityType.WITCH, 1, 1), b(EntityType.ZOMBIE, 1, 2), b(EntityType.SPIDER, 1, 2));
            case ABISMO -> List.of(b(EntityType.ENDERMAN, 1, 2), b(EntityType.SKELETON, 1, 2), b(EntityType.SPIDER, 1, 2), b(EntityType.ZOMBIE, 2, 2));
            case HIELO -> List.of(b(EntityType.STRAY, 1, 2), b(EntityType.ZOMBIE, 1, 2), b(EntityType.SPIDER, 1, 2), b(EntityType.SKELETON, 1, 2));
            case CRISTAL -> List.of(b(EntityType.ENDERMAN, 1, 1), b(EntityType.ENDERMITE, 2, 3), b(EntityType.SILVERFISH, 2, 3), b(EntityType.CAVE_SPIDER, 1, 2), b(EntityType.SKELETON, 1, 2));
            case HUESOS -> List.of(b(EntityType.SKELETON, 2, 2), b(EntityType.STRAY, 1, 2), b(EntityType.WITHER_SKELETON, 1, 1), b(EntityType.HUSK, 1, 2));
            case DESIERTO -> List.of(b(EntityType.HUSK, 2, 2), b(EntityType.SPIDER, 1, 2), b(EntityType.PILLAGER, 1, 2), b(EntityType.CREEPER, 1, 1), b(EntityType.SKELETON, 1, 2));
            case CENIZA -> List.of(b(EntityType.MAGMA_CUBE, 1, 2), b(EntityType.BLAZE, 1, 1), b(EntityType.WITHER_SKELETON, 1, 1), b(EntityType.HUSK, 1, 2));
            case CARMESI -> List.of(b(EntityType.PIGLIN, 1, 2), b(EntityType.HOGLIN, 1, 1), b(EntityType.ZOMBIFIED_PIGLIN, 2, 2), b(EntityType.MAGMA_CUBE, 1, 2), b(EntityType.PIGLIN_BRUTE, 1, 1));
            case CENTRO -> List.of(b(EntityType.ZOMBIE, 1, 1), b(EntityType.SPIDER, 1, 1), b(EntityType.SKELETON, 1, 1), b(EntityType.CREEPER, 1, 1));
        };
    }

    /** En lo poco profundo no salen calamares: se quedan varados. */
    private static List<Bicho> rio(boolean hostil, boolean hondo) {
        if (hostil) return List.of(agua(EntityType.DROWNED, 1, 2));
        List<Bicho> l = new ArrayList<>(List.of(agua(EntityType.SALMON, 2, 3), agua(EntityType.COD, 2, 3), agua(EntityType.TROPICAL_FISH, 2, 3)));
        if (hondo) l.add(agua(EntityType.SQUID, 1, 2));
        return l;
    }

    private static List<Bicho> mansos(String gruta) {
        return switch (gruta) {
            case "jardin" -> List.of(agua(EntityType.AXOLOTL, 3, 4), b(EntityType.RABBIT, 3, 4), b(EntityType.FROG, 3, 4), b(EntityType.BEE, 3, 4));
            case "osario" -> List.of(b(EntityType.SKELETON_HORSE, 2, 2), b(EntityType.BAT, 3, 4));
            case "ruedo" -> List.of(b(EntityType.SKELETON_HORSE, 2, 2), b(EntityType.HORSE, 2, 2));
            case "mina" -> List.of(b(EntityType.BAT, 3, 4), b(EntityType.DONKEY, 2, 2));
            case "setas" -> List.of(b(EntityType.MOOSHROOM, 3, 4), b(EntityType.SNIFFER, 2, 2));
            case "raices" -> List.of(b(EntityType.SNIFFER, 2, 2), b(EntityType.RABBIT, 3, 4), b(EntityType.BAT, 3, 4));
            case "geoda" -> List.of(b(EntityType.ALLAY, 3, 4), b(EntityType.BAT, 3, 4));
            case "glaciar" -> List.of(b(EntityType.FOX, 3, 4), b(EntityType.POLAR_BEAR, 2, 2), b(EntityType.RABBIT, 3, 4));
            case "templo" -> List.of(b(EntityType.CAMEL, 2, 2), b(EntityType.CAT, 3, 3));
            case "magma" -> List.of(lava(EntityType.STRIDER, 3, 4));
            case "distorsion" -> List.of(b(EntityType.ALLAY, 3, 4));
            case "carmesi" -> List.of(b(EntityType.MOOSHROOM, 3, 4));
            case "mar" -> List.of(agua(EntityType.GLOW_SQUID, 3, 4), agua(EntityType.DOLPHIN, 2, 2), agua(EntityType.COD, 3, 4), agua(EntityType.TROPICAL_FISH, 3, 4));
            case "luciernagas" -> List.of(b(EntityType.FROG, 3, 4), b(EntityType.BEE, 3, 4));
            case "arrecife" -> List.of(b(EntityType.TURTLE, 3, 4));
            case "panal" -> List.of(b(EntityType.BEE, 3, 4));
            default -> List.of(b(EntityType.BAT, 3, 4));
        };
    }

    private static List<Bicho> hostiles(String gruta) {
        return switch (gruta) {
            case "osario" -> List.of(b(EntityType.WITHER_SKELETON, 2, 2), b(EntityType.SKELETON, 2, 3));
            case "mina" -> List.of(b(EntityType.SKELETON, 2, 3), b(EntityType.CAVE_SPIDER, 2, 3), b(EntityType.ZOMBIE, 2, 3), b(EntityType.CREEPER, 2, 2));
            case "setas" -> List.of(b(EntityType.CREEPER, 2, 2), b(EntityType.SLIME, 2, 3), b(EntityType.WITCH, 2, 2));
            case "jardin" -> List.of(b(EntityType.SLIME, 2, 3), b(EntityType.SPIDER, 2, 3));
            case "raices" -> List.of(b(EntityType.SPIDER, 2, 3), b(EntityType.CREEPER, 2, 2));
            case "profunda" -> List.of(b(EntityType.ENDERMAN, 2, 2), b(EntityType.SKELETON, 2, 3), b(EntityType.ZOMBIE, 2, 3));
            case "glaciar" -> List.of(b(EntityType.STRAY, 2, 3), b(EntityType.ZOMBIE, 2, 3));
            case "templo" -> List.of(b(EntityType.HUSK, 2, 3), b(EntityType.PILLAGER, 2, 2));
            case "ruedo" -> List.of(b(EntityType.HUSK, 2, 3), b(EntityType.VINDICATOR, 2, 2));
            case "magma" -> List.of(b(EntityType.MAGMA_CUBE, 2, 3), b(EntityType.BLAZE, 2, 2), b(EntityType.WITHER_SKELETON, 2, 2));
            case "carmesi" -> List.of(b(EntityType.HOGLIN, 2, 2), b(EntityType.PIGLIN, 2, 3), b(EntityType.ZOMBIFIED_PIGLIN, 2, 3));
            case "distorsion" -> List.of(b(EntityType.PIGLIN, 2, 3), b(EntityType.ENDERMAN, 2, 2));
            case "mar" -> List.of(agua(EntityType.DROWNED, 2, 2), agua(EntityType.GUARDIAN, 2, 2));
            case "geoda" -> List.of(b(EntityType.SILVERFISH, 3, 4), b(EntityType.ENDERMITE, 3, 4));
            case "luciernagas", "arrecife" -> List.of(b(EntityType.SPIDER, 2, 3), b(EntityType.DROWNED, 2, 2));
            case "panal" -> List.of(b(EntityType.SPIDER, 2, 3), b(EntityType.CAVE_SPIDER, 2, 3));
            case "cobre" -> List.of(b(EntityType.ZOMBIE, 2, 3), b(EntityType.SKELETON, 2, 3), b(EntityType.CREEPER, 2, 2));
            default -> List.of(b(EntityType.ZOMBIE, 2, 3), b(EntityType.SPIDER, 2, 3));
        };
    }

    /** El único dinosaurio que no busca pelea es el Therimoss; los demás cuentan como hostiles. */
    private static Bicho dino(Mapa.Zona z, boolean hostil) {
        if (!hostil) return z == Mapa.Zona.BOSQUE ? dino("therimoss", 1, 1, Medio.SUELO) : null;
        return switch (z) {
            case ABISMO -> dino("sculkraptor", 2, 2, Medio.SUELO);
            case HONGOS, PANTANO -> dino("lushsaur", 1, 1, Medio.SUELO);
            case CENIZA, CARMESI -> dino("obsidiceratops", 1, 1, Medio.SUELO);
            // Mide cinco bloques de alto y vuela: en una cueva acaba metido en el techo.
            case CRISTAL -> dino("chorusoatl", 1, 1, Medio.SUELO);
            default -> null;
        };
    }

    private static Bicho dino(String gruta, boolean hostil) {
        if (!hostil) return gruta.equals("raices") ? dino("therimoss", 1, 1, Medio.SUELO) : null;
        return switch (gruta) {
            case "profunda" -> dino("sculkraptor", 2, 3, Medio.SUELO);
            case "jardin", "luciernagas" -> dino("lushsaur", 1, 1, Medio.SUELO);
            case "magma", "carmesi", "distorsion" -> dino("obsidiceratops", 1, 1, Medio.SUELO);
            case "mar" -> dino("coralosaur", 1, 1, Medio.AGUA);
            default -> null;
        };
    }

    // ---------------------------------------------------------------- órdenes

    /** Cambia lo que aparece solo. Lo que hubiera se va. */
    static void poner(MinecraftServer server, Modo modo) {
        DatosEvento.de(server).fauna = modo;
        renovar(server);
    }

    /** Se van todos y dejan de salir, sin olvidar lo que hubiera elegido el admin para la próxima partida. */
    static int parar(MinecraftServer server) {
        int n = renovar(server);
        DatosEvento.de(server).faunaParada = true;
        return n;
    }

    /** Vacía el mapa para que se vuelva a poblar. */
    static int renovar(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        datos.faunaTanda++;
        datos.faunaParada = false;
        datos.faunaMansos.clear();
        datos.faunaHostiles.clear();
        datos.setDirty();
        turnos.clear();
        List<Mob> l = vivos(server);
        l.forEach(Entity::discard);
        return l.size();
    }

    static List<Mob> vivos(MinecraftServer server) {
        List<Mob> l = new ArrayList<>();
        for (Entity e : Arena.nivel(server).getAllEntities()) if (e instanceof Mob m && m.isAlive() && m.getPersistentData().contains(TANDA)) l.add(m);
        return l;
    }

    // ---------------------------------------------------------------- aparecer

    static void alTick(MinecraftServer server) {
        if (server.getTickCount() % 40 != 11) return;
        DatosEvento datos = DatosEvento.de(server);
        ServerLevel nivel = Arena.nivel(server);
        List<ServerPlayer> gente = nivel.players().stream().filter(p -> p.isAlive() && (Arena.participa(p) || Arena.visita(p))).toList();
        if (gente.isEmpty()) return;
        List<Mob> vivos = vivos(server);
        vivos.removeIf(m -> {
            boolean sobra = caverna(m) < 0 && gente.stream().noneMatch(p -> p.distanceToSqr(m) < (nivel.getWorldBorder().isWithinBounds(m.blockPosition()) ? LEJOS * LEJOS : 32 * 32));
            if (sobra) m.discard();
            return sobra;
        });
        if (datos.faunaParada) return;
        for (boolean hostil : new boolean[]{false, true}) {
            if (!datos.fauna.admite(hostil) || hostil && Mobs.pacifico(server)) continue;
            for (ServerPlayer p : gente) {
                cuevas(nivel, datos, p, vivos, hostil);
                if (!Mapa.bajoTecho(p.getBlockX(), p.getBlockY(), p.getBlockZ())) campo(nivel, p, gente, vivos, hostil);
            }
        }
    }

    /** Uno al azar de los tipos de los que hay pocos, o null si ya hay bastantes de todos. */
    private static Bicho falta(List<Bicho> l, List<Mob> cerca, Random r) {
        List<Bicho> pocos = l.stream().filter(b -> faltan(b, cerca) > 0).toList();
        return pocos.isEmpty() ? null : pocos.get(r.nextInt(pocos.size()));
    }

    private static int faltan(Bicho b, List<Mob> cerca) {
        return b.hasta - (int) cerca.stream().filter(m -> m.getType() == b.tipo).count();
    }

    /** Cada caverna se puebla al acercarse alguien. Después van volviendo los que falten, sin que nadie los vea salir. */
    private static void cuevas(ServerLevel nivel, DatosEvento datos, ServerPlayer p, List<Mob> vivos, boolean hostil) {
        BitSet hechas = hostil ? datos.faunaHostiles : datos.faunaMansos;
        int ahora = nivel.getServer().getTickCount(), espera = Config.VUELVEN_CUEVAS.get() * 20, tope = hostil ? HOSTILES_CAVERNA : MANSOS_CAVERNA;
        for (int i = 0; i < Mapa.cuantasCavernas(); i++) {
            boolean otraVez = hechas.get(i);
            // Para reponer hay que estar dentro: desde lejos no se ven los del otro extremo y saldrían de más.
            if (!Mapa.cercaDeCaverna(i, p.getX(), p.getY(), p.getZ(), otraVez ? 0 : 40)) continue;
            int turno = i * 2 + (hostil ? 1 : 0), caverna = i;
            if (otraVez && (espera == 0 || ahora < turnos.computeIfAbsent(turno, k -> ahora + espera))) continue;
            Random r = new Random(nivel.getRandom().nextLong());
            String gruta = Mapa.tipoCaverna(i);
            List<Mob> suyos = new ArrayList<>(vivos.stream().filter(m -> caverna(m) == caverna && es(m, hostil)).toList());
            boolean salen = suyos.size() >= tope;
            // La primera vez salen de varios tipos; luego, de uno en uno.
            for (int k = 0; k < (otraVez ? 1 : 4) && suyos.size() < tope; k++) {
                // Un dinosaurio muerto tarda bastante más en tener relevo.
                Bicho q = k == 0 && r.nextInt(otraVez ? 10 : 2) == 0 && suyos.stream().noneMatch(Fauna::esDino) ? dino(gruta, hostil) : null;
                if (q == null) q = falta(hostil ? hostiles(gruta) : mansos(gruta), suyos, r);
                if (q == null) {
                    salen = true;
                    break;
                }
                int quiero = Math.min(tope - suyos.size(), Math.min(faltan(q, suyos), q.desde + r.nextInt(q.hasta - q.desde + 1)));
                List<Mob> nuevos = poblar(nivel, i, q, quiero, otraVez ? 28 : 16, hostil, r);
                suyos.addAll(nuevos);
                vivos.addAll(nuevos);
                salen |= !nuevos.isEmpty();
            }
            // Si no encuentra sitio ahora, por ejemplo porque aún no se ha cargado, lo vuelve a intentar luego.
            if (!salen) continue;
            hechas.set(i);
            turnos.put(turno, ahora + espera);
            datos.setDirty();
        }
    }

    private static List<Mob> poblar(ServerLevel nivel, int caverna, Bicho q, int quiero, int lejos, boolean hostil, Random r) {
        List<Mob> l = new ArrayList<>();
        for (int k = 0; k < 160 && l.size() < quiero; k++) {
            BlockPos pos = Mapa.sitioEnCaverna(caverna, r, q.medio == Medio.AGUA ? Blocks.WATER : q.medio == Medio.LAVA ? Blocks.LAVA : null);
            if (pos == null || !nivel.isPositionEntityTicking(pos) || !nivel.getWorldBorder().isWithinBounds(pos)) continue;
            if (nivel.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), lejos, false) != null) continue;
            if (q.medio == Medio.SUELO) pos = Arena.hueco(nivel, pos, 3);
            else if (Medio.de(nivel.getFluidState(pos)) != q.medio) continue;
            Mob m = pos == null ? null : crear(nivel, q, pos, hostil, caverna);
            if (m != null) l.add(m);
        }
        return l;
    }

    /** Alrededor de quien está en la superficie, hasta un tope que comparten los que van juntos. */
    private static void campo(ServerLevel nivel, ServerPlayer p, List<ServerPlayer> gente, List<Mob> vivos, boolean hostil) {
        RandomSource r = nivel.getRandom();
        int tope = (hostil ? Config.HOSTILES_ALREDEDOR : Config.ANIMALES_ALREDEDOR).get();
        List<Mob> cerca = vivos.stream().filter(m -> caverna(m) == CAMPO && es(m, hostil) && m.distanceToSqr(p) < RADIO * RADIO).toList();
        int hay = cerca.size();
        // Con menos de la mitad salen cada diez segundos, más o menos; de ahí al tope, cada medio minuto.
        if (hay >= tope || r.nextInt(hay * 2 < tope ? 5 : 15) != 0) return;
        Random azar = new Random(r.nextLong());
        for (int k = 0; k < 16; k++) {
            double a = r.nextDouble() * Math.PI * 2, d = 26 + r.nextDouble() * 22;
            int x = Mth.floor(p.getX() + Math.cos(a) * d), z = Mth.floor(p.getZ() + Math.sin(a) * d);
            BlockPos pos = sitio(nivel, x, z);
            if (pos == null || Jefe.suyo(nivel.getServer(), x, z) || !discreto(nivel, gente, pos)) continue;
            Medio medio = Medio.de(nivel.getFluidState(pos));
            Bicho q = medio != Medio.SUELO || r.nextInt(8) != 0 || vivos.stream().anyMatch(m -> esDino(m) && Math.hypot(m.getX() - x, m.getZ() - z) < ENTRE_DINOS) ? null : dino(Mapa.zona(x, z), hostil);
            if (q == null) {
                List<Bicho> l = medio == Medio.AGUA ? rio(hostil, nivel.getFluidState(pos.below(2)).is(FluidTags.WATER)) : hostil ? hostiles(Mapa.zona(x, z)) : mansos(Mapa.zona(x, z));
                q = falta(l, cerca, azar);
                if (q == null) continue;
            }
            // La lava es poca: a quien vive en ella se le busca un sitio cerca.
            for (int j = 0; j < 80 && q.medio == Medio.LAVA && medio != Medio.LAVA; j++) {
                BlockPos otro = sitio(nivel, x + r.nextInt(49) - 24, z + r.nextInt(49) - 24);
                if (otro == null || Medio.de(nivel.getFluidState(otro)) != Medio.LAVA || !discreto(nivel, gente, otro)) continue;
                pos = otro;
                medio = Medio.LAVA;
            }
            if (medio != q.medio) continue;
            int quiero = Math.min(tope - hay, Math.min(faltan(q, cerca), q.desde + r.nextInt(q.hasta - q.desde + 1))), puestos = 0;
            for (int j = 0; j < 12 && puestos < quiero; j++) {
                BlockPos otro = j == 0 ? pos : sitio(nivel, pos.getX() + r.nextInt(9) - 4, pos.getZ() + r.nextInt(9) - 4);
                if (otro == null || Medio.de(nivel.getFluidState(otro)) != medio) continue;
                Mob m = crear(nivel, q, otro, hostil, CAMPO);
                if (m == null && j == 0) break;
                if (m == null) continue;
                vivos.add(m);
                puestos++;
            }
            if (puestos > 0) return;
        }
    }

    /** Suelo firme a ras del terreno, no una copa ni un tejado; dentro del agua si la hay y cubre, o la superficie de la lava. */
    private static BlockPos sitio(ServerLevel nivel, int x, int z) {
        BlockPos pos = new BlockPos(x, 0, z);
        if (!nivel.isPositionEntityTicking(pos) || !nivel.getWorldBorder().isWithinBounds(pos)) return null;
        pos = pos.atY(nivel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 2);
        if (nivel.getFluidState(pos).is(FluidTags.WATER) && nivel.getFluidState(pos.above()).is(FluidTags.WATER)) return pos;
        if (nivel.getFluidState(pos.above()).is(FluidTags.LAVA)) return pos.above();
        pos = Arena.superficie(nivel, x, z);
        return pos != null && Math.abs(pos.getY() - Mapa.pie(x, z)) <= 2 ? pos : null;
    }

    /** Ni encima de nadie ni apareciendo de la nada delante de sus ojos. */
    private static boolean discreto(ServerLevel nivel, List<ServerPlayer> gente, BlockPos pos) {
        Vec3 v = Vec3.atCenterOf(pos.above());
        for (ServerPlayer p : gente) {
            double d = p.getEyePosition().distanceTo(v);
            if (d < 22) return false;
            if (d > 40 || v.subtract(p.getEyePosition()).normalize().dot(p.getLookAngle()) < 0.3) continue;
            if (nivel.clip(new ClipContext(p.getEyePosition(), v, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) return false;
        }
        return true;
    }

    private static Item mano(EntityType<?> tipo, RandomSource r) {
        if (tipo == EntityType.SKELETON || tipo == EntityType.STRAY) return Items.BOW;
        if (tipo == EntityType.WITHER_SKELETON) return Items.STONE_SWORD;
        if (tipo == EntityType.PILLAGER) return Items.CROSSBOW;
        if (tipo == EntityType.VINDICATOR) return Items.IRON_AXE;
        if (tipo == EntityType.PIGLIN || tipo == EntityType.ZOMBIFIED_PIGLIN) return Items.GOLDEN_SWORD;
        if (tipo == EntityType.PIGLIN_BRUTE) return Items.GOLDEN_AXE;
        return tipo == EntityType.DROWNED && r.nextInt(3) == 0 ? Items.TRIDENT : Items.AIR;
    }

    private static Mob crear(ServerLevel nivel, Bicho q, BlockPos pos, boolean hostil, int caverna) {
        return crear(nivel, q, pos, hostil, caverna, m -> true);
    }

    /** {@code coloca} lo deja en su sitio antes de que entre en el mundo, o dice que no puede. */
    private static Mob crear(ServerLevel nivel, Bicho q, BlockPos pos, boolean hostil, int caverna, Predicate<Mob> coloca) {
        Mob m = q.tipo.create(nivel);
        if (m == null) return null;
        RandomSource r = nivel.getRandom();
        if (m instanceof Slime s) s.setSize(2, true);
        m.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, r.nextFloat() * 360F, 0F);
        // Los anchos no caben a ras de suelo donde hay escalones: se dejan caer desde un poco más arriba.
        for (int k = 0; !nivel.noCollision(m); k++) {
            if (q.medio != Medio.SUELO || m.getBbWidth() < 1.5F || k == 2) return null;
            m.setPos(m.getX(), m.getY() + 1, m.getZ());
        }
        SpawnGroupData grupo = m instanceof Zombie ? new Zombie.ZombieGroupData(false, false) : null;
        ForgeEventFactory.onFinalizeSpawn(m, nivel, nivel.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, grupo, null);
        m.ejectPassengers();
        if (m instanceof AgeableMob a) a.setBaby(false);
        if (m instanceof Zombie z) z.setBaby(false);
        if (m instanceof Piglin z) z.setBaby(false);
        if (m instanceof Slime s) s.setSize(2, true);
        // Nuestros biomas no llevan las etiquetas de vanilla, así que el pelaje se elige aquí.
        String lugar = caverna < 0 ? Mapa.zona(pos.getX(), pos.getZ()).id() : Mapa.tipoCaverna(caverna);
        boolean nieve = lugar.equals("hielo") || lugar.equals("glaciar");
        if (m instanceof Fox f) f.setVariant(nieve ? Fox.Type.SNOW : Fox.Type.RED);
        if (m instanceof Rabbit c && (nieve || lugar.equals("desierto"))) c.setVariant(nieve ? Rabbit.Variant.WHITE : Rabbit.Variant.GOLD);
        if (m instanceof MushroomCow v && r.nextInt(3) == 0) v.setVariant(MushroomCow.MushroomType.BROWN);
        for (EquipmentSlot s : EquipmentSlot.values()) {
            m.setItemSlot(s, s == EquipmentSlot.MAINHAND ? new ItemStack(mano(q.tipo, r)) : ItemStack.EMPTY);
            m.setDropChance(s, 0F);
        }
        // Nadie recoge del suelo lo que suelta un jugador al morir.
        m.setCanPickUpLoot(false);
        m.setPersistenceRequired();
        CompoundTag t = m.getPersistentData();
        t.putInt(TANDA, DatosEvento.de(nivel.getServer()).faunaTanda);
        t.putBoolean(HOSTIL, hostil);
        t.putInt(CAVERNA, caverna);
        AttributeInstance vida = m.getAttribute(Attributes.MAX_HEALTH);
        if (esDino(m) && vida != null) {
            vida.setBaseValue(Math.max(Math.min(20, vida.getBaseValue()), vida.getBaseValue() * Config.FUERZA_DINOS.get()));
            m.setHealth(m.getMaxHealth());
        }
        return coloca.test(m) && nivel.addFreshEntity(m) ? m : null;
    }

    /** Uno de los de las backrooms. */
    static Mob deBackrooms(ServerLevel nivel, EntityType<? extends Mob> tipo, BlockPos pos, Predicate<Mob> coloca) {
        return crear(nivel, b(tipo, 1, 1), pos, true, BACKROOMS, coloca);
    }

    static boolean esDeBackrooms(Entity e) {
        return e.getPersistentData().contains(TANDA) && caverna(e) == BACKROOMS;
    }

    private static boolean es(Entity e, boolean hostil) {
        return e != null && e.getPersistentData().contains(TANDA) && e.getPersistentData().getBoolean(HOSTIL) == hostil;
    }

    /** Número de la caverna en la que vive, o negativo si no es de ninguna. */
    private static int caverna(Entity e) {
        return e.getPersistentData().getInt(CAVERNA);
    }

    private static boolean esDino(Entity e) {
        return e != null && esDino(e.getType());
    }

    private static boolean esDino(EntityType<?> tipo) {
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(tipo);
        return id != null && id.getNamespace().equals(DINOS);
    }

    // ---------------------------------------------------------------- comportamiento

    @SubscribeEvent
    public static void alCargar(EntityJoinLevelEvent e) {
        if (!(e.getLevel() instanceof ServerLevel nivel) || nivel.dimension() != Arena.DIMENSION) return;
        CompoundTag t = e.getEntity().getPersistentData();
        if (e.loadedFromDisk()) {
            if (t.contains(TANDA) && (caverna(e.getEntity()) < 0 || t.getInt(TANDA) != DatosEvento.de(nivel.getServer()).faunaTanda)) e.setCanceled(true);
        } else if (GUARDIAN.equals(ForgeRegistries.ENTITY_TYPES.getKey(e.getEntity().getType()))) {
            // Los que llama el Coralosaur se van con los demás.
            t.putInt(TANDA, DatosEvento.de(nivel.getServer()).faunaTanda);
            t.putBoolean(HOSTIL, true);
            t.putInt(CAVERNA, ESBIRRO);
        }
    }

    /** Los mansos lo son de verdad: ni las abejas pican si se las molesta. El Therimoss sí se defiende. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void alAtacar(LivingAttackEvent e) {
        Entity quien = e.getSource().getEntity();
        if (e.getEntity() instanceof ServerPlayer && es(quien, false) && !esDino(quien)) e.setCanceled(true);
    }

    /** Los dinosaurios están pensados para gente con armadura de diamante, y aquí se empieza sin nada. */
    @SubscribeEvent
    public static void alHerir(LivingHurtEvent e) {
        Entity quien = e.getSource().getEntity();
        if (e.getEntity() instanceof ServerPlayer && esDino(quien) && quien.getPersistentData().contains(TANDA)) e.setAmount((float) (e.getAmount() * Config.FUERZA_DINOS.get()));
    }

    /** En el evento no se doman ni se montan: cruzar el mapa volando rompería la partida. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void alTocar(PlayerInteractEvent.EntityInteract e) {
        if (!intocable(e.getEntity(), e.getTarget())) return;
        e.setCancellationResult(InteractionResult.FAIL);
        e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void alTocar(PlayerInteractEvent.EntityInteractSpecific e) {
        if (!intocable(e.getEntity(), e.getTarget())) return;
        e.setCancellationResult(InteractionResult.FAIL);
        e.setCanceled(true);
    }

    private static boolean intocable(Player quien, Entity e) {
        return quien instanceof ServerPlayer p && Arena.participa(p) && esDino(e);
    }

    /** Los hostiles guardan a veces algo de munición; los mansos dan solo lo suyo. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void alSoltar(LivingDropsEvent e) {
        LivingEntity m = e.getEntity();
        if (!m.getPersistentData().contains(TANDA) || !(m.level() instanceof ServerLevel nivel)) return;
        RandomSource r = nivel.getRandom();
        boolean dino = esDino(m), hostil = es(m, true);
        if (dino) {
            // Con sus piezas se fabrican armas y armaduras que dejarían atrás a las de los cofres: dan comida y munición.
            e.getDrops().clear();
            if (caverna(m) == ESBIRRO) return;
            if (m.getMaxHealth() > 30) soltar(e, nivel, new ItemStack(Items.COOKED_BEEF, 2 + r.nextInt(3)));
        }
        // En las backrooms no se acaban nunca: si soltaran munición, bastaría con quedarse.
        if (hostil && caverna(m) != BACKROOMS && r.nextFloat() < (dino ? 1F : caverna(m) < 0 ? 0.12F : 0.25F)) soltar(e, nivel, Cofres.balasSueltas(nivel.getServer(), r));
    }

    private static void soltar(LivingDropsEvent e, ServerLevel nivel, ItemStack s) {
        if (!s.isEmpty()) e.getDrops().add(new ItemEntity(nivel, e.getEntity().getX(), e.getEntity().getY(), e.getEntity().getZ(), s));
    }

    @SubscribeEvent
    public static void alCerrar(ServerStoppedEvent e) {
        turnos.clear();
    }
}
