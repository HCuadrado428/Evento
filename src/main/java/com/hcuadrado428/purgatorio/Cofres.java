package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.mapa.Mapa;
import com.hcuadrado428.purgatorio.mapa.Nivel0;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Block;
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
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Cofres del evento. Son cofres vanilla que el mod recuerda, rellena y protege. */
public final class Cofres {
    private static final String MARCA = "purgatorio_cofre";
    private static int porRepartir;
    private static int intentos;
    private static double separacion;

    private Cofres() {}

    /** Los del suministro y los de un punto caliente son de quita y pon. */
    enum Clase { NORMAL, SUMINISTRO, CALIENTE }

    static class Cofre {
        Clase clase = Clase.NORMAL;
        /** Momento en que se puede abrir un suministro, y si su rayo sigue encendido. */
        long abre;
        boolean haz;
        /** El que suelta el jefe de la plaza. */
        boolean trofeo;
        /** En las backrooms el botín se decide al abrirlo, según lo que lleve dentro quien lo abre. Mientras, vacío. */
        boolean cerrado;

        /** Momento (tiempo de juego) de la siguiente reposición; 0 si aún no se ha llenado nunca. */
        long proxima;

        /** Lo puso el mapa y no un admin: cambia de sitio en cada partida. */
        final boolean mapa;

        Cofre(long proxima) {
            this(proxima, false);
        }

        Cofre(long proxima, boolean mapa) {
            this.proxima = proxima;
            this.mapa = mapa;
        }
    }

    // ---------------------------------------------------------------- botín

    private static final String PESO = "purgatorio_peso";
    private static final int PESO_NORMAL = 3;

    /** Todos los cofres sacan de aquí. Cuanto más peso, más a menudo sale. */
    static List<ItemStack> botin(DatosEvento datos) {
        boolean modernos = Modernos.hay();
        if (datos.botin == null) datos.botin = botinInicial();
        // Un mundo que ya tenía su lista recibe lo nuevo una sola vez: lo que quite un admin no vuelve.
        else if (modernos && !datos.modernos) Modernos.sumar(datos.botin);
        if (datos.modernos != modernos) {
            datos.modernos = modernos;
            datos.setDirty();
        }
        return datos.botin;
    }

    /** El peso viaja en el propio objeto y se lee en su descripción; al caer en un cofre se borra. */
    static ItemStack conPeso(ItemStack s, int peso) {
        s.getOrCreateTag().putInt(PESO, peso);
        ListTag lineas = new ListTag();
        lineas.add(StringTag.valueOf(Component.Serializer.toJson(Component.translatable("purgatorio.botin.peso." + (peso >= 6 ? "mucho" : peso >= 3 ? "normal" : "poco")).withStyle(ChatFormatting.GRAY))));
        s.getOrCreateTagElement("display").put("Lore", lineas);
        return s;
    }

    static int peso(ItemStack s) {
        return s.getTag() != null && s.getTag().contains(PESO) ? Math.max(1, s.getTag().getInt(PESO)) : PESO_NORMAL;
    }

    private static ItemStack limpio(ItemStack s) {
        ItemStack c = s.copy();
        if (c.getTag() == null || !c.getTag().contains(PESO)) return c;
        c.removeTagKey(PESO);
        CompoundTag d = c.getTagElement("display");
        if (d != null) {
            d.remove("Lore");
            if (d.isEmpty()) c.removeTagKey("display");
        }
        if (c.getTag() != null && c.getTag().isEmpty()) c.setTag(null);
        return c;
    }

    static ItemStack sacar(List<ItemStack> opciones, RandomSource r) {
        int total = 0;
        for (ItemStack s : opciones) total += peso(s);
        if (total == 0) return ItemStack.EMPTY;
        int n = r.nextInt(total);
        for (ItemStack s : opciones) if ((n -= peso(s)) < 0) return limpio(s);
        return ItemStack.EMPTY;
    }

    private static List<ItemStack> botinInicial() {
        List<ItemStack> l = new ArrayList<>();
        for (Item i : List.of(Items.STONE_SWORD, Items.STONE_AXE, Items.STONE_PICKAXE, Items.BOW, Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE,
                Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS)) l.add(conPeso(new ItemStack(i), 8));
        l.add(conPeso(new ItemStack(Items.ARROW, 12), 10));
        l.add(conPeso(new ItemStack(Items.BREAD, 4), 12));
        l.add(conPeso(new ItemStack(Items.COOKED_BEEF, 3), 10));
        l.add(conPeso(new ItemStack(Items.TORCH, 12), 12));
        for (Item i : List.of(Items.IRON_SWORD, Items.IRON_AXE, Items.IRON_PICKAXE, Items.CROSSBOW, Items.SHIELD, Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE,
                Items.CHAINMAIL_LEGGINGS, Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS)) l.add(conPeso(new ItemStack(i), 3));
        l.add(conPeso(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.HEALING), 4));
        l.add(conPeso(PotionUtils.setPotion(new ItemStack(Items.SPLASH_POTION), Potions.HEALING), 3));
        l.add(conPeso(new ItemStack(Items.GOLDEN_APPLE), 3));
        l.add(conPeso(new ItemStack(Items.COBWEB, 3), 3));
        // Como mucho dos piezas de diamante: el conjunto completo casi triplica lo que aguanta un jugador.
        for (Item i : List.of(Items.DIAMOND_SWORD, Items.DIAMOND_HELMET, Items.DIAMOND_BOOTS, Items.ENDER_PEARL)) l.add(conPeso(new ItemStack(i), 1));
        l.add(conPeso(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.STRONG_HEALING), 1));
        Modernos.sumar(l);
        l.addAll(Armas.botin());
        return l;
    }

    /** Vuelve al botín de serie, por ejemplo tras instalar TaCZ en un mundo que ya tenía el evento. */
    static void restaurarBotin(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        datos.botin = botinInicial();
        datos.modernos = Modernos.hay();
        datos.setDirty();
    }

    /**
     * Un cofre grande donde el admin deja lo que puede salir. Repetir un objeto lo hace más probable.
     * Las armas de fuego y su munición van en otro cofre: todo junto no cabe.
     */
    static void editarBotin(ServerPlayer p, boolean deFuego) {
        DatosEvento datos = DatosEvento.de(p.server);
        List<ItemStack> actual = botin(datos).stream().filter(s -> deFuego(s) == deFuego).toList();
        List<ItemStack> noCaben = actual.subList(Math.min(54, actual.size()), actual.size());
        SimpleContainer caja = new SimpleContainer(54) {
            @Override
            public void stopOpen(Player quien) {
                List<ItemStack> l = new ArrayList<>();
                for (int i = 0; i < getContainerSize(); i++) if (!getItem(i).isEmpty()) l.add(getItem(i).copy());
                l.addAll(noCaben);
                botin(datos).stream().filter(s -> deFuego(s) != deFuego).forEach(l::add);
                datos.botin = l;
                datos.setDirty();
            }
        };
        for (int i = 0; i < actual.size() && i < 54; i++) caja.setItem(i, actual.get(i).copy());
        p.openMenu(new SimpleMenuProvider((id, inv, q) -> ChestMenu.sixRows(id, inv, caja), Component.translatable(deFuego ? "purgatorio.cofre.botin.armas" : "purgatorio.cofre.botin")));
    }

    private static boolean deFuego(ItemStack s) {
        return Armas.esArma(s) || Armas.esMunicion(s);
    }

    // ---------------------------------------------------------------- colocar

    /** Cofre marcado: al ponerlo en la arena queda registrado. */
    static ItemStack herramienta() {
        ItemStack s = new ItemStack(Items.CHEST, 64);
        CompoundTag datosForge = new CompoundTag();
        datosForge.putBoolean(MARCA, true);
        s.getOrCreateTagElement("BlockEntityTag").put("ForgeData", datosForge);
        s.setHoverName(Component.translatable("purgatorio.cofre.herramienta").withStyle(x -> x.withItalic(false)));
        return s;
    }

    private static void ponerBloque(ServerLevel nivel, BlockPos pos) {
        // Mirando a un lado libre, para que se pueda abrir de frente.
        Direction lado = Direction.Plane.HORIZONTAL.stream().filter(d -> nivel.getBlockState(pos.relative(d)).isAir()).findFirst().orElse(Direction.NORTH);
        nivel.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, lado));
    }

    private static void colocar(ServerLevel nivel, BlockPos pos) {
        ponerBloque(nivel, pos);
        DatosEvento datos = DatosEvento.de(nivel.getServer());
        datos.cofres.put(pos.immutable(), new Cofre(0));
        datos.sobrantes.remove(pos);
        datos.setDirty();
    }

    /** Los cofres del diseño del mapa. Devuelve cuántos hay. El bloque se coloca solo cuando alguien se acerca. */
    static int registrarMapa(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        // Si ya los hay, quizá barajados para una partida, añadir los del diseño los pondría dos veces.
        if (datos.cofres.values().stream().noneMatch(c -> c.mapa)) {
            for (BlockPos pos : Mapa.cofres()) datos.cofres.putIfAbsent(pos, new Cofre(0, true));
            datos.setDirty();
        }
        return (int) datos.cofres.values().stream().filter(c -> c.mapa).count();
    }

    /**
     * Cambia de sitio los cofres del mapa, en la superficie y en las cuevas. Los que haya puesto un admin no se tocan.
     * Los viejos se retiran según se cargue cada zona, para no cargar el mapa entero de golpe.
     */
    static int barajar(MinecraftServer server) {
        DatosEvento datos = DatosEvento.de(server);
        List<BlockPos> viejos = datos.cofres.entrySet().stream().filter(x -> x.getValue().mapa).map(Map.Entry::getKey).toList();
        if (viejos.isEmpty()) return 0;
        viejos.forEach(datos.cofres::remove);
        datos.sobrantes.addAll(viejos);
        List<BlockPos> nuevos = Mapa.cofresAlAzar(new java.util.Random());
        for (BlockPos pos : nuevos) if (datos.cofres.putIfAbsent(pos, new Cofre(0, true)) == null) datos.sobrantes.remove(pos);
        datos.setDirty();
        return nuevos.size();
    }

    private static void retirarSobrantes(ServerLevel nivel, DatosEvento datos) {
        if (datos.sobrantes.removeIf(pos -> {
            if (!nivel.isLoaded(pos)) return false;
            if (nivel.getBlockEntity(pos) instanceof ChestBlockEntity c) {
                c.clearContent();
                nivel.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
            return true;
        })) datos.setDirty();
    }

    /** Un sitio al azar puede caer en un tronco o una farola: se corre a un hueco cercano donde se pueda estar de pie. */
    private static BlockPos hueco(ServerLevel nivel, DatosEvento datos, BlockPos pos) {
        for (int r = 0; r <= 5; r++) for (int k = 0; k < (r == 0 ? 1 : 8); k++) {
            double a = k * Math.PI / 4;
            BlockPos q = pos.offset((int) Math.round(Math.cos(a) * r), 0, (int) Math.round(Math.sin(a) * r));
            if (!nivel.isLoaded(q)) continue;
            q = Arena.hueco(nivel, q, 2);
            if (q != null && nivel.getBlockState(q).canBeReplaced() && !datos.cofres.containsKey(q)) return q;
        }
        return null;
    }

    static void repartir(MinecraftServer server, int cantidad) {
        porRepartir = cantidad;
        intentos = cantidad * 12;
        // En una zona pequeña no caben tan separados: se deja lo que permita el sitio que hay.
        separacion = Math.min(Config.ENTRE_COFRES.get(), Arena.nivel(server).getWorldBorder().getSize() / Math.sqrt(cantidad) * 0.55);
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
        datos.cofres.values().stream().filter(c -> c.clase != Clase.SUMINISTRO).forEach(c -> c.proxima = 0);
        datos.setDirty();
        return datos.cofres.size();
    }

    /** Cae a la vista de todos y tarda un rato en poder abrirse: da tiempo a llegar y a pelearlo. */
    static BlockPos suministro(MinecraftServer server) {
        BlockPos pos = Arena.sitioGenerado(Arena.nivel(server), 40);
        Component donde = soltar(server, pos, false);
        Evento.titulo(server, Component.translatable("purgatorio.suministro").withStyle(ChatFormatting.GOLD), donde.copy().withStyle(ChatFormatting.GRAY));
        int espera = Config.PRECINTO.get();
        // También en el chat: el título se va en unos segundos y quien esté mirando un cofre no lo ve.
        server.getPlayerList().broadcastSystemMessage((espera == 0 ? Component.translatable("purgatorio.suministro.cae", pos.getX(), pos.getY(), pos.getZ())
                : Component.translatable("purgatorio.suministro.cae.espera", pos.getX(), pos.getY(), pos.getZ(), Minieventos.tiempo(espera))).withStyle(ChatFormatting.GOLD), false);
        Evento.sonido(server, Sonidos.SUMINISTRO, 1F, 1F);
        return pos;
    }

    /** El del jefe: como un suministro, donde ha caído y con más premio. */
    static Component trofeo(MinecraftServer server, BlockPos pos) {
        Evento.sonido(server, Sonidos.SUMINISTRO, 1F, 1F);
        return soltar(server, pos, true);
    }

    /** Devuelve dónde está y cuándo se abre. */
    private static Component soltar(MinecraftServer server, BlockPos pos, boolean trofeo) {
        ServerLevel nivel = Arena.nivel(server);
        colocar(nivel, pos);
        DatosEvento datos = DatosEvento.de(server);
        long ahora = server.overworld().getGameTime();
        int espera = Config.PRECINTO.get();
        // Mismo botín que los demás, pero más cantidad: con la munición escasa, es lo que merece una pelea.
        if (nivel.getBlockEntity(pos) instanceof ChestBlockEntity c) {
            llenarSuministro(c, botin(datos), nivel.getRandom());
            if (trofeo) sumarTrofeo(c, botin(datos), nivel.getRandom());
            Cofre cofre = datos.cofres.get(pos);
            cofre.clase = Clase.SUMINISTRO;
            cofre.haz = true;
            cofre.trofeo = trofeo;
            cofre.abre = ahora + espera * 20L;
            // Si nadie va a por él, se retira solo.
            cofre.proxima = cofre.abre + SUMINISTRO_DURA;
        }
        LightningBolt rayo = EntityType.LIGHTNING_BOLT.create(nivel);
        if (rayo != null) {
            rayo.moveTo(Vec3.atBottomCenterOf(pos));
            rayo.setVisualOnly(true);
            nivel.addFreshEntity(rayo);
        }
        Component donde = Component.translatable("purgatorio.puerta.donde", pos.getX(), pos.getY(), pos.getZ());
        return espera == 0 ? donde : Component.translatable("purgatorio.suministro.sub", donde, Minieventos.reloj(espera));
    }

    private static final long SUMINISTRO_DURA = 12000;

    /** Los que aún no se pueden abrir y cuándo se podrán. */
    static Map<BlockPos, Long> precintados(MinecraftServer server, long ahora) {
        Map<BlockPos, Long> m = new HashMap<>();
        DatosEvento.de(server).cofres.forEach((pos, c) -> {
            if (c.clase == Clase.SUMINISTRO && c.abre > ahora) m.put(pos, c.abre);
        });
        return m;
    }

    static void quitarSuministros(MinecraftServer server) {
        quitar(server, Clase.SUMINISTRO);
    }

    private static void quitar(MinecraftServer server, Clase clase) {
        DatosEvento datos = DatosEvento.de(server);
        for (BlockPos pos : datos.cofres.entrySet().stream().filter(x -> x.getValue().clase == clase).map(Map.Entry::getKey).toList()) {
            datos.cofres.remove(pos);
            datos.sobrantes.add(pos);
            datos.setDirty();
        }
        retirarSobrantes(Arena.nivel(server), datos);
    }

    // ---------------------------------------------------------------- punto caliente

    private static final int RADIO_CALIENTE = 34;

    /** Rellena ya los cofres que haya en ese lugar y añade los que falten hasta tener unos cuantos. */
    static void calentar(MinecraftServer server, String lugar, int cuantos) {
        ServerLevel nivel = Arena.nivel(server);
        DatosEvento datos = DatosEvento.de(server);
        BlockPos centro = Mapa.centro(lugar);
        int hay = 0, dentro = Mapa.hueco(lugar);
        for (Map.Entry<BlockPos, Cofre> x : datos.cofres.entrySet()) if (x.getValue().clase == Clase.NORMAL && enCaliente(datos, x.getKey())) {
            x.getValue().proxima = 0;
            hay++;
        }
        for (int k = 0; k < 400 && hay < cuantos; k++) {
            double a = nivel.getRandom().nextDouble() * Math.PI * 2, d = dentro + nivel.getRandom().nextDouble() * (RADIO_CALIENTE - 7);
            BlockPos pos = Arena.superficie(nivel, centro.getX() + Math.cos(a) * d, centro.getZ() + Math.sin(a) * d);
            // Al principio solo a pie de suelo; si no hay manera, vale una cubierta o un tejado.
            if (pos == null || !nivel.getWorldBorder().isWithinBounds(pos) || k < 250 && Math.abs(pos.getY() - Mapa.pie(pos.getX(), pos.getZ())) > 1) continue;
            boolean lejos = true;
            for (BlockPos otro : datos.cofres.keySet()) if (otro.closerThan(pos, 9)) lejos = false;
            if (!lejos) continue;
            colocar(nivel, pos);
            datos.cofres.get(pos).clase = Clase.CALIENTE;
            hay++;
        }
    }

    static void quitarCalientes(MinecraftServer server) {
        quitar(server, Clase.CALIENTE);
    }

    private static boolean enCaliente(DatosEvento datos, BlockPos pos) {
        if (datos.caliente == null || Mapa.bajoTecho(pos.getX(), pos.getY(), pos.getZ())) return false;
        BlockPos c = Mapa.centro(datos.caliente);
        return Math.hypot(c.getX() - pos.getX(), c.getZ() - pos.getZ()) < Mapa.hueco(datos.caliente) + RADIO_CALIENTE;
    }

    // ---------------------------------------------------------------- reposición

    static void alTick(MinecraftServer server) {
        ServerLevel nivel = Arena.nivel(server);
        if (porRepartir > 0) {
            if (intentos-- <= 0) porRepartir = 0;
            else repartirUno(nivel);
        }
        DatosEvento datos = DatosEvento.de(server);
        if (server.getTickCount() % 20 != 0) return;
        if (!datos.sobrantes.isEmpty()) retirarSobrantes(nivel, datos);
        if (!datos.enMarcha && !Arena.hayVisita(server)) return;
        Map<BlockPos, Cofre> movidos = new HashMap<>();
        long ahora = server.overworld().getGameTime();
        for (Iterator<Map.Entry<BlockPos, Cofre>> it = datos.cofres.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, Cofre> x = it.next();
            BlockPos pos = x.getKey();
            Cofre cofre = x.getValue();
            // De quita y pon y ya sin nada: desaparece. A quien lo tenga abierto se le cierra la ventana.
            if (cofre.clase == Clase.SUMINISTRO && ahora >= cofre.abre && nivel.isLoaded(pos) && nivel.getBlockEntity(pos) instanceof ChestBlockEntity vacio && vacio.isEmpty()) {
                nivel.levelEvent(2001, pos, Block.getId(nivel.getBlockState(pos)));
                nivel.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                it.remove();
                datos.setDirty();
                continue;
            }
            if (ahora < cofre.proxima || !nivel.isLoaded(pos) || !nivel.getWorldBorder().isWithinBounds(pos)) continue;
            int d = Config.DISTANCIA_REPOSICION.get();
            // La primera vez se llena aunque haya alguien al lado.
            if (cofre.clase == Clase.SUMINISTRO) {
                // Ya lo han abierto hace un rato, o nadie lo ha querido.
                if (nivel.players().stream().anyMatch(p -> Arena.participa(p) && p.blockPosition().closerThan(pos, 6))) continue;
                it.remove();
                datos.sobrantes.add(pos);
                datos.setDirty();
                continue;
            }
            if (cofre.proxima > 0 && d > 0 && nivel.players().stream().anyMatch(p -> Arena.participa(p) && p.blockPosition().closerThan(pos, d))) continue;
            if (cofre.proxima == 0 && cofre.mapa && !(nivel.getBlockEntity(pos) instanceof ChestBlockEntity) && !Arena.seCabe(nivel, pos)) {
                BlockPos otro = hueco(nivel, datos, pos);
                it.remove();
                if (otro != null) movidos.put(otro.immutable(), cofre);
                datos.setDirty();
                continue;
            }
            if (cofre.proxima == 0 && nivel.getBlockState(pos).canBeReplaced()) ponerBloque(nivel, pos);
            if (nivel.getBlockEntity(pos) instanceof ChestBlockEntity c) {
                if (Nivel0.dentro(pos.getY())) {
                    c.clearContent();
                    cofre.cerrado = true;
                }
                else if (enCaliente(datos, pos)) llenarCaliente(c, botin(datos), nivel.getRandom());
                else llenar(c, botin(datos), nivel.getRandom());
                cofre.proxima = ahora + Config.REPOSICION.get() * 20L;
            } else {
                it.remove();
            }
            datos.setDirty();
        }
        movidos.forEach(datos.cofres::putIfAbsent);
    }

    private static void repartirUno(ServerLevel nivel) {
        BlockPos pos = Arena.sitioAleatorio(nivel, 0);
        for (BlockPos otro : DatosEvento.de(nivel.getServer()).cofres.keySet()) if (otro.closerThan(pos, separacion)) return;
        colocar(nivel, pos);
        porRepartir--;
    }

    /** Lo normal de un cofre: pocas armas, a medio cargar, y munición contada. */
    private static void llenar(ChestBlockEntity c, List<ItemStack> opciones, RandomSource r) {
        c.clearContent();
        if (r.nextDouble() < Config.ARMA_COFRE.get()) {
            ItemStack arma = sacar(opciones.stream().filter(Armas::esArma).toList(), r);
            Armas.vaciarAMedias(arma, r);
            meter(c, arma, r);
        }
        if (r.nextDouble() < Config.MUNICION_COFRE.get()) {
            meter(c, balas(opciones, r), r);
        }
        enseres(c, opciones, r.nextIntBetweenInclusive(3, 5), r);
    }

    /** Un montón pequeño, de los que hay que contar. */
    private static ItemStack balas(List<ItemStack> opciones, RandomSource r) {
        ItemStack s = sacar(opciones.stream().filter(Armas::esMunicion).toList(), r);
        if (!s.isEmpty()) s.setCount(Math.max(1, (int) Math.round(s.getCount() * Config.MUNICION_CANTIDAD.get())));
        return algunos(s, r);
    }

    static ItemStack balasSueltas(MinecraftServer server, RandomSource r) {
        return balas(botin(DatosEvento.de(server)), r);
    }

    /** Punto caliente: la mitad con arma llena, siempre un buen montón de munición y nada de lo corriente. */
    private static void llenarCaliente(ChestBlockEntity c, List<ItemStack> opciones, RandomSource r) {
        c.clearContent();
        if (r.nextInt(2) == 0) {
            ItemStack arma = sacar(opciones.stream().filter(Armas::esArma).toList(), r);
            meter(c, arma, r);
            meter(c, Armas.repuesto(arma), r);
        }
        meter(c, algunos(sacar(opciones.stream().filter(Armas::esMunicion).toList(), r), r), r);
        enseres(c, buenos(opciones), 4, r);
    }

    /**
     * En las backrooms. Al poco de entrar es algo mejor que arriba; con un rato dentro ya no trae nada corriente, siempre
     * hay hierro y es más fácil un arma, y aguantando mucho, el premio gordo: arma llena, munición y quizá diamante.
     */
    private static void llenarBackrooms(ChestBlockEntity c, List<ItemStack> opciones, int nivel, RandomSource r) {
        c.clearContent();
        if (nivel == 2) {
            ItemStack arma = sacar(opciones.stream().filter(Armas::esArma).toList(), r);
            meter(c, arma, r);
            meter(c, Armas.repuesto(arma), r);
            meter(c, algunos(sacar(opciones.stream().filter(Armas::esMunicion).toList(), r), r), r);
            if (r.nextInt(2) == 0) meter(c, sacar(opciones.stream().filter(s -> Modernos.de(s, "diamond_")).toList(), r), r);
        } else {
            double veces = nivel == 1 ? 3 : 1.5;
            if (r.nextDouble() < Config.ARMA_COFRE.get() * veces) {
                ItemStack arma = sacar(opciones.stream().filter(Armas::esArma).toList(), r);
                Armas.vaciarAMedias(arma, r);
                meter(c, arma, r);
            }
            if (r.nextDouble() < Config.MUNICION_COFRE.get() * veces) meter(c, balas(opciones, r), r);
        }
        if (nivel > 0) {
            meter(c, sacar(opciones.stream().filter(s -> Modernos.de(s, "iron_")).toList(), r), r);
            if (nivel == 2 || r.nextInt(2) == 0) meter(c, sacar(opciones.stream().filter(s -> s.is(Items.GOLDEN_APPLE)).toList(), r), r);
        }
        // El diamante, para quien aguanta: antes solo sale con la suerte de cualquier cofre.
        List<ItemStack> buenos = buenos(opciones).stream().filter(s -> nivel == 2 || !Modernos.de(s, "diamond_")).toList();
        enseres(c, buenos, nivel == 0 ? 2 : 4, r);
        if (nivel == 0) enseres(c, opciones, 2, r);
    }

    /** Alguien abre por primera vez un cofre de las backrooms. */
    private static void destapar(ServerLevel nivel, BlockPos pos, Cofre cofre, ServerPlayer p) {
        if (!cofre.cerrado || p.isSpectator() || !(nivel.getBlockEntity(pos) instanceof ChestBlockEntity c)) return;
        DatosEvento datos = DatosEvento.de(nivel.getServer());
        int n = Backrooms.nivel(p);
        // Los gordos van contados: cuando se acaban, los siguientes son de los de en medio.
        if (n == 2 && datos.gordos >= Config.BACKROOMS_GORDOS.get()) n = 1;
        if (n == 2) datos.gordos++;
        llenarBackrooms(c, botin(datos), n, nivel.getRandom());
        cofre.cerrado = false;
        cofre.proxima = nivel.getServer().overworld().getGameTime() + Config.REPOSICION.get() * 20L;
        datos.setDirty();
        if (n > 0) p.displayClientMessage(Component.translatable("purgatorio.backrooms.cofre" + n).withStyle(n == 2 ? ChatFormatting.GOLD : ChatFormatting.YELLOW), true);
        if (n == 2) nivel.playSound(null, pos, Sonidos.COFRE, net.minecraft.sounds.SoundSource.BLOCKS, 1F, 1F);
    }

    private static List<ItemStack> buenos(List<ItemStack> opciones) {
        List<ItemStack> l = opciones.stream().filter(s -> !deFuego(s) && peso(s) < 6 && !Modernos.corriente(s)).toList();
        return l.isEmpty() ? opciones : l;
    }

    /** El del suministro: arma segura, cargada del todo, con repuesto y otro montón entero de munición. */
    private static void llenarSuministro(ChestBlockEntity c, List<ItemStack> opciones, RandomSource r) {
        c.clearContent();
        ItemStack arma = sacar(opciones.stream().filter(Armas::esArma).toList(), r);
        meter(c, arma, r);
        meter(c, Armas.repuesto(arma), r);
        meter(c, sacar(opciones.stream().filter(Armas::esMunicion).toList(), r), r);
        enseres(c, opciones, 7, r);
    }

    /** Otra arma con lo suyo, dos piezas de diamante distintas y encantadas, y manzanas doradas, una de ellas de las buenas: da para que se lo repartan varios. */
    private static void sumarTrofeo(ChestBlockEntity c, List<ItemStack> opciones, RandomSource r) {
        ItemStack arma = sacar(opciones.stream().filter(Armas::esArma).toList(), r);
        meter(c, arma, r);
        meter(c, Armas.repuesto(arma), r);
        List<ItemStack> diamante = new ArrayList<>(opciones.stream().filter(s -> Modernos.de(s, "diamond_")).toList());
        for (int i = 0; i < 2 && !diamante.isEmpty(); i++) {
            ItemStack pieza = sacar(diamante, r);
            diamante.removeIf(s -> s.is(pieza.getItem()));
            meter(c, EnchantmentHelper.enchantItem(r, pieza, 25, false), r);
        }
        meter(c, new ItemStack(Items.GOLDEN_APPLE, 3), r);
        meter(c, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE), r);
    }

    private static void enseres(ChestBlockEntity c, List<ItemStack> opciones, int cuantos, RandomSource r) {
        List<ItemStack> resto = opciones.stream().filter(s -> !deFuego(s)).toList();
        for (int i = 0; i < cuantos; i++) meter(c, algunos(sacar(resto, r), r), r);
    }

    /** Entre la mitad y todos los que hay. */
    private static ItemStack algunos(ItemStack s, RandomSource r) {
        if (s.getCount() > 1) s.setCount(r.nextIntBetweenInclusive((s.getCount() + 1) / 2, s.getCount()));
        return s;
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
        if (!c.getPersistentData().contains(MARCA)) return;
        c.getPersistentData().remove(MARCA);
        if (nivel.dimension() != Arena.DIMENSION) {
            if (e.getEntity() instanceof ServerPlayer p) p.displayClientMessage(Component.translatable("purgatorio.cofre.fuera").withStyle(ChatFormatting.RED), true);
            return;
        }
        c.setCustomName(null);
        DatosEvento datos = DatosEvento.de(nivel.getServer());
        datos.cofres.put(e.getPos().immutable(), new Cofre(0));
        datos.sobrantes.remove(e.getPos());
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
        Cofre c = e.getLevel() instanceof ServerLevel n ? en(n, e.getPos()) : null;
        if (c != null && c.clase == Clase.SUMINISTRO && !e.getEntity().isShiftKeyDown() && e.getLevel() instanceof ServerLevel nivel) {
            long ahora = nivel.getServer().overworld().getGameTime();
            if (c.abre > ahora) {
                e.setUseBlock(Event.Result.DENY);
                e.setCanceled(true);
                e.getEntity().displayClientMessage(Component.translatable("purgatorio.suministro.cerrado", Minieventos.reloj((int) ((c.abre - ahora + 19) / 20))).withStyle(ChatFormatting.RED), true);
                return;
            }
            if (c.haz) {
                // Abierto: se apaga el rayo y el cofre se queda un rato por si alguien llega tarde.
                c.haz = false;
                c.proxima = ahora + Config.REPOSICION.get() * 20L;
                DatosEvento.de(nivel.getServer()).setDirty();
            }
        }
        if (e.getLevel() instanceof ServerLevel nivel && en(nivel, e.getPos()) != null && e.getEntity().isShiftKeyDown()
                && e.getEntity().getMainHandItem().isEmpty() && e.getEntity().getOffhandItem().isEmpty()) {
            e.setUseBlock(Event.Result.DENY);
            e.setCanceled(true);
            return;
        }
        if (c != null && e.getEntity() instanceof ServerPlayer p && !p.isShiftKeyDown()) destapar(p.serverLevel(), e.getPos(), c, p);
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
