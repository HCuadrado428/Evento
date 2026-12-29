package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.mapa.Mapa;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Cofres del evento. Son cofres vanilla que el mod recuerda, rellena y protege. */
public final class Cofres {
    private static final String MARCA = "purgatorio_cofre";
    private static int porRepartir;
    private static int intentos;

    private Cofres() {}

    public enum Tipo {
        COMUN("comun", 3, 5, ChatFormatting.WHITE),
        RARO("raro", 3, 5, ChatFormatting.AQUA),
        LEGENDARIO("legendario", 3, 4, ChatFormatting.GOLD);

        public final String id;
        final int minimo;
        final int maximo;
        final ChatFormatting color;

        Tipo(String id, int minimo, int maximo, ChatFormatting color) {
            this.id = id;
            this.minimo = minimo;
            this.maximo = maximo;
            this.color = color;
        }

        Component nombre() {
            return Component.translatable("purgatorio.cofre." + id).withStyle(s -> s.withColor(color).withItalic(false));
        }

        double probabilidadArma() {
            return switch (this) {
                case COMUN -> Config.ARMA_COMUN.get();
                case RARO -> Config.ARMA_RARO.get();
                case LEGENDARIO -> Config.ARMA_LEGENDARIO.get();
            };
        }

        static Tipo porId(String id) {
            for (Tipo t : values()) if (t.id.equals(id)) return t;
            return COMUN;
        }
    }

    static class Cofre {
        final Tipo tipo;
        /** Momento (tiempo de juego) de la siguiente reposición; 0 si aún no se ha llenado nunca. */
        long proxima;

        Cofre(Tipo tipo, long proxima) {
            this.tipo = tipo;
            this.proxima = proxima;
        }
    }

    // ---------------------------------------------------------------- botín

    static List<ItemStack> botin(DatosEvento datos, Tipo tipo) {
        return datos.botin.computeIfAbsent(tipo, Cofres::botinInicial);
    }

    private static List<ItemStack> botinInicial(Tipo tipo) {
        List<ItemStack> l = new ArrayList<>(Armas.botin(tipo));
        switch (tipo) {
            case COMUN -> {
                for (Item i : List.of(Items.WOODEN_SWORD, Items.STONE_SWORD, Items.STONE_AXE, Items.STONE_PICKAXE, Items.BOW, Items.LEATHER_HELMET,
                        Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS, Items.CHAINMAIL_BOOTS)) l.add(new ItemStack(i));
                l.add(new ItemStack(Items.ARROW, 8));
                l.add(new ItemStack(Items.BREAD, 4));
                l.add(new ItemStack(Items.APPLE, 4));
                l.add(new ItemStack(Items.COOKED_BEEF, 2));
                l.add(new ItemStack(Items.TORCH, 8));
            }
            case RARO -> {
                for (Item i : List.of(Items.IRON_SWORD, Items.IRON_AXE, Items.CROSSBOW, Items.SHIELD, Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE,
                        Items.CHAINMAIL_LEGGINGS, Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS)) l.add(new ItemStack(i));
                l.add(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.HEALING));
                l.add(PotionUtils.setPotion(new ItemStack(Items.SPLASH_POTION), Potions.HEALING));
                l.add(new ItemStack(Items.GOLDEN_APPLE));
                l.add(new ItemStack(Items.ARROW, 16));
                l.add(new ItemStack(Items.COOKED_BEEF, 6));
                l.add(new ItemStack(Items.COBWEB, 3));
            }
            case LEGENDARIO -> {
                // Como mucho dos piezas de diamante: el conjunto completo casi triplica lo que aguanta un jugador.
                for (Item i : List.of(Items.DIAMOND_SWORD, Items.DIAMOND_HELMET, Items.DIAMOND_BOOTS, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS,
                        Items.ENDER_PEARL)) l.add(new ItemStack(i));
                l.add(new ItemStack(Items.GOLDEN_APPLE, 2));
                l.add(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.STRONG_HEALING));
            }
        }
        return l;
    }

    /** Vuelve al botín de serie, por ejemplo tras instalar TaCZ en un mundo que ya tenía el evento. */
    static void restaurarBotin(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        datos.botin.clear();
        for (Tipo t : Tipo.values()) botin(datos, t);
        datos.setDirty();
    }

    /** Un cofre grande donde el admin deja lo que puede salir. Repetir un objeto lo hace más probable. */
    static void editarBotin(ServerPlayer p, Tipo tipo) {
        DatosEvento datos = DatosEvento.de(p.server);
        SimpleContainer caja = new SimpleContainer(54) {
            @Override
            public void stopOpen(Player quien) {
                List<ItemStack> l = new ArrayList<>();
                for (int i = 0; i < getContainerSize(); i++) if (!getItem(i).isEmpty()) l.add(getItem(i).copy());
                datos.botin.put(tipo, l);
                datos.setDirty();
            }
        };
        List<ItemStack> actual = botin(datos, tipo);
        for (int i = 0; i < actual.size() && i < 54; i++) caja.setItem(i, actual.get(i).copy());
        p.openMenu(new SimpleMenuProvider((id, inv, q) -> ChestMenu.sixRows(id, inv, caja), Component.translatable("purgatorio.cofre.botin", tipo.nombre())));
    }

    // ---------------------------------------------------------------- colocar

    /** Cofre con el tipo grabado: al ponerlo en la arena queda registrado. */
    static ItemStack herramienta(Tipo tipo) {
        ItemStack s = new ItemStack(Items.CHEST, 64);
        CompoundTag datosForge = new CompoundTag();
        datosForge.putString(MARCA, tipo.id);
        s.getOrCreateTagElement("BlockEntityTag").put("ForgeData", datosForge);
        s.setHoverName(tipo.nombre());
        return s;
    }

    private static void ponerBloque(ServerLevel nivel, BlockPos pos, Tipo tipo) {
        // Mirando a un lado libre, para que se pueda abrir de frente.
        Direction lado = Direction.Plane.HORIZONTAL.stream().filter(d -> nivel.getBlockState(pos.relative(d)).isAir()).findFirst().orElse(Direction.NORTH);
        nivel.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, lado));
        if (nivel.getBlockEntity(pos) instanceof ChestBlockEntity c) c.setCustomName(tipo.nombre());
    }

    private static void colocar(ServerLevel nivel, BlockPos pos, Tipo tipo) {
        ponerBloque(nivel, pos, tipo);
        DatosEvento datos = DatosEvento.de(nivel.getServer());
        datos.cofres.put(pos.immutable(), new Cofre(tipo, 0));
        datos.setDirty();
    }

    /** Los cofres del diseño del mapa. El bloque se coloca solo cuando alguien se acerca. */
    static int registrarMapa(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        int n = 0;
        for (Map.Entry<BlockPos, Tipo> x : Mapa.cofres().entrySet()) {
            if (datos.cofres.putIfAbsent(x.getKey(), new Cofre(x.getValue(), 0)) == null) n++;
        }
        datos.setDirty();
        return n;
    }

    static void repartir(int cantidad) {
        porRepartir = cantidad;
        intentos = cantidad * 6;
    }

    static int quitarTodos(MinecraftServer server) {
        porRepartir = 0;
        ServerLevel nivel = Arena.nivel(server);
        DatosEvento datos = DatosEvento.de(server);
        int n = datos.cofres.size();
        for (BlockPos pos : datos.cofres.keySet()) {
            if (nivel.getBlockEntity(pos) instanceof ChestBlockEntity c) {
                c.clearContent();
                nivel.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
        }
        datos.cofres.clear();
        datos.setDirty();
        return n;
    }

    static int reponerTodos(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        datos.cofres.values().forEach(c -> c.proxima = 0);
        datos.setDirty();
        return datos.cofres.size();
    }

    static BlockPos suministro(MinecraftServer server) {
        ServerLevel nivel = Arena.nivel(server);
        BlockPos pos = Arena.sitioAleatorio(nivel, 40);
        colocar(nivel, pos, Tipo.LEGENDARIO);
        LightningBolt rayo = EntityType.LIGHTNING_BOLT.create(nivel);
        if (rayo != null) {
            rayo.moveTo(Vec3.atBottomCenterOf(pos));
            rayo.setVisualOnly(true);
            nivel.addFreshEntity(rayo);
        }
        Evento.titulo(server, Component.translatable("purgatorio.suministro").withStyle(ChatFormatting.GOLD),
                Component.translatable("purgatorio.puerta.donde", pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.GRAY));
        Evento.sonido(server, SoundEvents.BELL_BLOCK, 1F, 0.6F);
        return pos;
    }

    // ---------------------------------------------------------------- reposición

    static void alTick(MinecraftServer server) {
        ServerLevel nivel = Arena.nivel(server);
        if (porRepartir > 0) {
            if (intentos-- <= 0) porRepartir = 0;
            else repartirUno(nivel);
        }
        DatosEvento datos = DatosEvento.de(server);
        if (server.getTickCount() % 20 != 0 || !datos.enMarcha && !Arena.hayVisita(server)) return;
        long ahora = server.overworld().getGameTime();
        for (Iterator<Map.Entry<BlockPos, Cofre>> it = datos.cofres.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, Cofre> x = it.next();
            BlockPos pos = x.getKey();
            Cofre cofre = x.getValue();
            if (ahora < cofre.proxima || !nivel.isLoaded(pos) || !nivel.getWorldBorder().isWithinBounds(pos)) continue;
            int d = Config.DISTANCIA_REPOSICION.get();
            // La primera vez se llena aunque haya alguien al lado.
            if (cofre.proxima > 0 && d > 0 && nivel.players().stream().anyMatch(p -> Arena.participa(p) && p.blockPosition().closerThan(pos, d))) continue;
            if (cofre.proxima == 0 && nivel.getBlockState(pos).canBeReplaced()) ponerBloque(nivel, pos, cofre.tipo);
            if (nivel.getBlockEntity(pos) instanceof ChestBlockEntity c) {
                llenar(c, botin(datos, cofre.tipo), cofre.tipo, nivel.getRandom());
                cofre.proxima = ahora + Config.REPOSICION.get() * 20L;
            } else {
                it.remove();
            }
            datos.setDirty();
        }
    }

    private static void repartirUno(ServerLevel nivel) {
        BlockPos pos = Arena.sitioAleatorio(nivel, 0);
        for (BlockPos otro : DatosEvento.de(nivel.getServer()).cofres.keySet()) if (otro.closerThan(pos, 8)) return;
        float r = nivel.getRandom().nextFloat();
        colocar(nivel, pos, r < 0.70F ? Tipo.COMUN : r < 0.95F ? Tipo.RARO : Tipo.LEGENDARIO);
        porRepartir--;
    }

    private static void llenar(ChestBlockEntity c, List<ItemStack> opciones, Tipo tipo, RandomSource r) {
        c.clearContent();
        List<ItemStack> armas = opciones.stream().filter(Armas::esArma).toList(), resto = opciones.stream().filter(s -> !Armas.esArma(s)).toList();
        // El arma va aparte, con su propia probabilidad, y siempre con munición de repuesto.
        if (!armas.isEmpty() && r.nextDouble() < tipo.probabilidadArma()) {
            ItemStack arma = armas.get(r.nextInt(armas.size())).copy();
            meter(c, arma, r);
            meter(c, Armas.repuesto(arma), r);
        }
        if (resto.isEmpty()) return;
        int n = r.nextIntBetweenInclusive(tipo.minimo, tipo.maximo);
        for (int i = 0; i < n; i++) {
            ItemStack s = resto.get(r.nextInt(resto.size())).copy();
            if (s.getCount() > 1) s.setCount(r.nextIntBetweenInclusive((s.getCount() + 1) / 2, s.getCount()));
            meter(c, s, r);
        }
    }

    private static void meter(ChestBlockEntity c, ItemStack s, RandomSource r) {
        if (s.isEmpty()) return;
        int hueco = r.nextInt(c.getContainerSize());
        while (!c.getItem(hueco).isEmpty()) hueco = (hueco + 1) % c.getContainerSize();
        c.setItem(hueco, s);
    }

    // ---------------------------------------------------------------- eventos de Forge

    private static Cofre en(ServerLevel nivel, BlockPos pos) {
        return nivel.dimension() == Arena.DIMENSION ? DatosEvento.de(nivel.getServer()).cofres.get(pos) : null;
    }

    @SubscribeEvent
    public static void alColocar(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getLevel() instanceof ServerLevel nivel) || !(nivel.getBlockEntity(e.getPos()) instanceof ChestBlockEntity c)) return;
        String tipo = c.getPersistentData().getString(MARCA);
        if (tipo.isEmpty()) return;
        c.getPersistentData().remove(MARCA);
        if (nivel.dimension() != Arena.DIMENSION) {
            if (e.getEntity() instanceof ServerPlayer p) p.displayClientMessage(Component.translatable("purgatorio.cofre.fuera").withStyle(ChatFormatting.RED), true);
            return;
        }
        DatosEvento datos = DatosEvento.de(nivel.getServer());
        datos.cofres.put(e.getPos().immutable(), new Cofre(Tipo.porId(tipo), 0));
        datos.setDirty();
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void alRomper(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel nivel) || en(nivel, e.getPos()) == null) return;
        if (e.getPlayer() instanceof ServerPlayer p && p.hasPermissions(2) && !Arena.participa(p)) {
            DatosEvento datos = DatosEvento.de(nivel.getServer());
            datos.cofres.remove(e.getPos());
            datos.setDirty();
        } else {
            e.setCanceled(true);
        }
    }

    /** Agachado y con las manos vacías es como Carry On se lleva los bloques. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void alUsar(PlayerInteractEvent.RightClickBlock e) {
        if (e.getLevel() instanceof ServerLevel nivel && en(nivel, e.getPos()) != null && e.getEntity().isShiftKeyDown()
                && e.getEntity().getMainHandItem().isEmpty() && e.getEntity().getOffhandItem().isEmpty()) {
            e.setUseBlock(Event.Result.DENY);
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void alExplotar(ExplosionEvent.Detonate e) {
        if (e.getLevel() instanceof ServerLevel nivel && nivel.dimension() == Arena.DIMENSION) e.getAffectedBlocks().removeIf(pos -> en(nivel, pos) != null);
    }

    @SubscribeEvent
    public static void alCerrar(ServerStoppedEvent e) {
        porRepartir = 0;
    }
}
