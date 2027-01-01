package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.mapa.Mapa;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.io.File;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Estado del evento. Se guarda con el mundo, así que sobrevive a un reinicio del servidor. Todo lo que tenga que seguir
 * igual al volver a abrir va aquí, no en variables estáticas: una partida dura varios días.
 */
public class DatosEvento extends SavedData {
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    private static final String NOMBRE = "purgatorio";

    public static class Ficha {
        public String nombre;
        public Rol rol;
        public int vidas;
        /** Ha cruzado la puerta: ya no participa y conserva lo que tenía fuera. */
        public boolean salvado;
        /** Lo que llevaba antes de entrar en la arena, o null si no está dentro. */
        public CompoundTag guardado;
        /** Lo que llevaba al morir sin ser la última, hasta que reaparece. */
        public CompoundTag bolsa;
        /** La última vez que se le vio ya estaba fuera de la zona o en una cueva hundida: al volver no se le mueve. */
        public boolean fuera;
        /** Al volver hay que buscarle sitio, porque el mapa ha cambiado, o vaciarlo, porque la partida es otra. */
        public boolean recolocar, deCero;

        Ficha(String nombre, Rol rol, int vidas) {
            this.nombre = nombre;
            this.rol = rol;
            this.vidas = vidas;
        }
    }

    public boolean enMarcha;
    /** Ticks que quedan de tregua. Con el servidor apagado no corre. */
    public int gracia;
    public final Map<UUID, Ficha> fichas = new LinkedHashMap<>();
    public final Map<BlockPos, Cofres.Cofre> cofres = new LinkedHashMap<>();
    /** Sitios de cofres de partidas anteriores que aún no se han podido retirar. */
    public final Set<BlockPos> sobrantes = new LinkedHashSet<>();
    /** Ticks que faltan para que se cierren las cuevas; 0 si ya lo están y -1 si siguen abiertas. */
    public int cuevas = -1;
    /** El jefe de la plaza, si hay uno, y dónde andaba. */
    public UUID jefe;
    public BlockPos jefeEn;
    /** Lugar que es punto caliente, o null, y cuánto le queda. */
    public String caliente;
    public int calienteTicks, calienteTotal;
    /** Qué mobs aparecen solos, y si un admin los ha quitado hasta la próxima partida. */
    public Fauna.Modo fauna = Fauna.Modo.TODOS;
    public boolean faunaParada;
    public int faunaTanda;
    /** Cavernas que ya tienen a los suyos. */
    public final BitSet faunaMansos = new BitSet(), faunaHostiles = new BitSet();
    /** Lo que puede salir en los cofres, o null si todavía es el de serie. */
    public List<ItemStack> botin;
    /** El botín ya tiene lo de Vanilla Backport. */
    public boolean modernos;
    /** Diseño del mapa al que corresponden los cofres, la zona y la puerta. */
    public int mapa = Mapa.VERSION;
    public double zonaX, zonaZ, zonaTam = Mapa.LADO, zonaObjetivo = Mapa.LADO;
    public long zonaMs;
    /** Las puertas verdes de las backrooms, una por cuadrante. Las que no estén puestas, null. */
    public final BlockPos[] salidas = new BlockPos[4];
    /** Segundos que lleva en las backrooms quien está dentro, conectado o no. */
    public final Map<UUID, Integer> abajo = new HashMap<>();
    /** Trozos de mapa que quedan por generar de {@code /purgatorio preparar}, y mobs que un admin quiere mantener. */
    public int chunksPendientes, mantener;
    /** Si el mundo anunciaba los progresos en el chat antes de empezar, para devolverlo a como estaba al acabar; -1 si no se ha tocado. */
    public int progresos = -1;
    /** Hora del mundo a la que se puso en pausa, o -1 si no lo está. */
    public long pausa = -1;
    /** Premios gordos que ya han salido en esta partida en los cofres de las backrooms. */
    public int gordos;
    /** Base central de la puerta, o null si está cerrada. */
    public BlockPos puerta;
    public Direction.Axis puertaEje = Direction.Axis.X;

    public static DatosEvento de(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(DatosEvento::cargar, DatosEvento::new, NOMBRE);
    }

    /** Lo escribe ya, sin esperar al guardado de cada cinco minutos: si el servidor se cae, no se pierde. */
    static void escribir(MinecraftServer server) {
        de(server).setDirty();
        server.overworld().getDataStorage().save();
    }

    // ---------------------------------------------------------------- el archivo

    /**
     * Vanilla escribe encima del archivo que ya hay: si el servidor muere en ese momento queda a medias y se pierde el evento.
     * Aquí se escribe aparte y se cambia de golpe, y se conserva el anterior.
     */
    @Override
    public void save(File archivo) {
        if (!isDirty()) return;
        CompoundTag t = new CompoundTag();
        t.put("data", save(new CompoundTag()));
        NbtUtils.addCurrentDataVersion(t);
        Path bueno = archivo.toPath(), nuevo = bueno.resolveSibling(NOMBRE + ".dat_nuevo");
        try {
            NbtIo.writeCompressed(t, nuevo.toFile());
            try (FileChannel c = FileChannel.open(nuevo, StandardOpenOption.WRITE)) {
                c.force(true);
            }
            if (Files.exists(bueno)) Files.copy(bueno, copia(bueno), StandardCopyOption.REPLACE_EXISTING);
            cambiar(nuevo, bueno);
            setDirty(false);
        } catch (IOException x) {
            LOG.error("Purgatorio: no se ha podido guardar el evento en {}. Se volverá a intentar", bueno, x);
        }
    }

    /** En Windows un antivirus puede tenerlo cogido un momento: se insiste un poco. */
    private static void cambiar(Path nuevo, Path bueno) throws IOException {
        for (int k = 0; ; k++) {
            try {
                Files.move(nuevo, bueno, StandardCopyOption.REPLACE_EXISTING);
                return;
            } catch (IOException x) {
                if (k == 9) throw x;
                java.util.concurrent.locks.LockSupport.parkNanos(20_000_000L);
            }
        }
    }

    private static Path copia(Path bueno) {
        return bueno.resolveSibling(NOMBRE + ".dat_copia");
    }

    private static boolean seLee(Path p) {
        try {
            CompoundTag t = NbtIo.readCompressed(p.toFile());
            if (!t.contains("data", Tag.TAG_COMPOUND)) return false;
            cargar(t.getCompound("data"));
            return true;
        } catch (IOException | RuntimeException x) {
            LOG.error("Purgatorio: {} no se puede leer", p, x);
            return false;
        }
    }

    /** Antes de abrir el mundo: con el archivo roto, vanilla empezaría un evento vacío sin avisar. */
    static void revisar(Path datos) {
        Path bueno = datos.resolve(NOMBRE + ".dat"), copia = copia(bueno);
        if (!Files.exists(bueno) || seLee(bueno)) return;
        try {
            Files.copy(bueno, bueno.resolveSibling(NOMBRE + ".dat_roto"), StandardCopyOption.REPLACE_EXISTING);
            if (!Files.exists(copia) || !seLee(copia)) {
                LOG.error("Purgatorio: tampoco hay una copia que sirva. El evento empieza de cero");
                return;
            }
            Files.copy(copia, bueno, StandardCopyOption.REPLACE_EXISTING);
            LOG.warn("Purgatorio: el archivo del evento estaba roto. Se ha recuperado la copia anterior");
        } catch (IOException x) {
            LOG.error("Purgatorio: no se ha podido recuperar la copia del evento", x);
        }
    }

    // ---------------------------------------------------------------- lo que contiene

    public boolean eliminado(UUID id) {
        Ficha f = fichas.get(id);
        return enMarcha && f != null && f.rol.afectado() && !f.salvado && f.vidas <= 0;
    }

    /** Sigue jugando: participa, le quedan vidas y no ha cruzado la puerta. */
    public boolean jugando(UUID id) {
        Ficha f = fichas.get(id);
        return enMarcha && f != null && f.rol.afectado() && !f.salvado && f.vidas > 0;
    }

    private static DatosEvento cargar(CompoundTag tag) {
        DatosEvento d = new DatosEvento();
        d.enMarcha = tag.getBoolean("enMarcha");
        d.gracia = tag.getInt("gracia");
        for (Tag t : tag.getList("fichas", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Ficha f = new Ficha(c.getString("nombre"), Rol.porId(c.getString("rol")), c.getInt("vidas"));
            f.salvado = c.getBoolean("salvado");
            if (c.contains("guardado")) f.guardado = c.getCompound("guardado");
            if (c.contains("bolsa")) f.bolsa = c.getCompound("bolsa");
            f.fuera = c.getBoolean("fuera");
            f.recolocar = c.getBoolean("recolocar");
            f.deCero = c.getBoolean("deCero");
            if (c.contains("abajo")) d.abajo.put(c.getUUID("id"), c.getInt("abajo"));
            d.fichas.put(c.getUUID("id"), f);
        }
        for (Tag t : tag.getList("cofres", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Cofres.Cofre cofre = new Cofres.Cofre(c.getLong("proxima"), c.contains("mapa") ? c.getBoolean("mapa") : Mapa.cofres().contains(BlockPos.of(c.getLong("pos"))));
            cofre.clase = Cofres.Clase.values()[Math.min(c.getByte("clase"), Cofres.Clase.values().length - 1)];
            cofre.abre = c.getLong("abre");
            cofre.haz = c.getBoolean("haz");
            cofre.trofeo = c.getBoolean("trofeo");
            cofre.cerrado = c.getBoolean("cerrado");
            d.cofres.put(BlockPos.of(c.getLong("pos")), cofre);
        }
        if (tag.contains("botin", Tag.TAG_LIST)) {
            d.botin = new ArrayList<>();
            for (Tag t : tag.getList("botin", Tag.TAG_COMPOUND)) d.botin.add(ItemStack.of((CompoundTag) t));
            d.botin.removeIf(ItemStack::isEmpty);
        }
        d.modernos = tag.getBoolean("modernos");
        d.mapa = tag.getInt("mapa");
        d.cuevas = tag.contains("cuevas") ? tag.getInt("cuevas") : -1;
        if (tag.contains("caliente") && Mapa.lugares().contains(tag.getString("caliente"))) d.caliente = tag.getString("caliente");
        d.calienteTicks = tag.getInt("calienteTicks");
        if (tag.hasUUID("jefe")) d.jefe = tag.getUUID("jefe");
        if (tag.contains("jefeEn")) d.jefeEn = BlockPos.of(tag.getLong("jefeEn"));
        d.calienteTotal = tag.getInt("calienteTotal");
        // Hasta la 0.12 se llamaba "fauna" y venía apagado: con otro nombre, los mundos de entonces estrenan el valor nuevo.
        if (tag.contains("naturales")) d.fauna = Fauna.Modo.values()[Math.min(tag.getByte("naturales"), Fauna.Modo.values().length - 1)];
        d.faunaParada = tag.getBoolean("faunaParada");
        d.faunaTanda = tag.getInt("faunaTanda");
        d.faunaMansos.or(BitSet.valueOf(tag.getLongArray("faunaMansos")));
        d.faunaHostiles.or(BitSet.valueOf(tag.getLongArray("faunaHostiles")));
        for (long p : tag.getLongArray("sobrantes")) d.sobrantes.add(BlockPos.of(p));
        if (tag.contains("zonaTam")) {
            d.zonaX = tag.getDouble("zonaX");
            d.zonaZ = tag.getDouble("zonaZ");
            d.zonaTam = tag.getDouble("zonaTam");
            d.zonaObjetivo = tag.getDouble("zonaObjetivo");
            d.zonaMs = tag.getLong("zonaMs");
        }
        for (int i = 0; i < d.salidas.length; i++) if (tag.contains("salida" + i)) d.salidas[i] = BlockPos.of(tag.getLong("salida" + i));
        d.gordos = tag.getInt("gordos");
        d.chunksPendientes = tag.getInt("chunksPendientes");
        d.mantener = tag.getInt("mantener");
        d.progresos = tag.contains("progresos") ? tag.getInt("progresos") : -1;
        d.pausa = tag.contains("pausa") ? tag.getLong("pausa") : -1;
        if (tag.contains("puerta")) {
            d.puerta = BlockPos.of(tag.getLong("puerta"));
            d.puertaEje = tag.getBoolean("puertaEjeZ") ? Direction.Axis.Z : Direction.Axis.X;
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("enMarcha", enMarcha);
        tag.putInt("gracia", gracia);
        ListTag lista = new ListTag();
        fichas.forEach((id, f) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", id);
            c.putString("nombre", f.nombre);
            c.putString("rol", f.rol.id);
            c.putInt("vidas", f.vidas);
            c.putBoolean("salvado", f.salvado);
            if (f.guardado != null) c.put("guardado", f.guardado);
            if (f.bolsa != null) c.put("bolsa", f.bolsa);
            if (f.fuera) c.putBoolean("fuera", true);
            if (f.recolocar) c.putBoolean("recolocar", true);
            if (f.deCero) c.putBoolean("deCero", true);
            if (abajo.containsKey(id)) c.putInt("abajo", abajo.get(id));
            lista.add(c);
        });
        tag.put("fichas", lista);
        ListTag cofresNbt = new ListTag();
        cofres.forEach((pos, cofre) -> {
            CompoundTag c = new CompoundTag();
            c.putLong("pos", pos.asLong());
            c.putLong("proxima", cofre.proxima);
            c.putBoolean("mapa", cofre.mapa);
            if (cofre.cerrado) c.putBoolean("cerrado", true);
            if (cofre.clase != Cofres.Clase.NORMAL) {
                c.putByte("clase", (byte) cofre.clase.ordinal());
                c.putLong("abre", cofre.abre);
                c.putBoolean("haz", cofre.haz);
                if (cofre.trofeo) c.putBoolean("trofeo", true);
            }
            cofresNbt.add(c);
        });
        tag.put("cofres", cofresNbt);
        if (botin != null) {
            ListTag l = new ListTag();
            for (ItemStack s : botin) l.add(s.save(new CompoundTag()));
            tag.put("botin", l);
        }
        tag.putBoolean("modernos", modernos);
        tag.putInt("mapa", mapa);
        for (int i = 0; i < salidas.length; i++) if (salidas[i] != null) tag.putLong("salida" + i, salidas[i].asLong());
        tag.putInt("gordos", gordos);
        tag.putInt("chunksPendientes", chunksPendientes);
        tag.putInt("mantener", mantener);
        tag.putInt("progresos", progresos);
        tag.putLong("pausa", pausa);
        tag.putInt("cuevas", cuevas);
        if (jefe != null) tag.putUUID("jefe", jefe);
        if (jefeEn != null) tag.putLong("jefeEn", jefeEn.asLong());
        if (caliente != null) tag.putString("caliente", caliente);
        tag.putInt("calienteTicks", calienteTicks);
        tag.putInt("calienteTotal", calienteTotal);
        tag.putByte("naturales", (byte) fauna.ordinal());
        tag.putBoolean("faunaParada", faunaParada);
        tag.putInt("faunaTanda", faunaTanda);
        tag.putLongArray("faunaMansos", faunaMansos.toLongArray());
        tag.putLongArray("faunaHostiles", faunaHostiles.toLongArray());
        tag.putLongArray("sobrantes", sobrantes.stream().mapToLong(BlockPos::asLong).toArray());
        tag.putDouble("zonaX", zonaX);
        tag.putDouble("zonaZ", zonaZ);
        tag.putDouble("zonaTam", zonaTam);
        tag.putDouble("zonaObjetivo", zonaObjetivo);
        tag.putLong("zonaMs", zonaMs);
        if (puerta != null) {
            tag.putLong("puerta", puerta.asLong());
            tag.putBoolean("puertaEjeZ", puertaEje == Direction.Axis.Z);
        }
        return tag;
    }
}
