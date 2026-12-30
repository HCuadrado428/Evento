package com.hcuadrado428.purgatorio;

import com.hcuadrado428.purgatorio.mapa.Mapa;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Estado del evento. Se guarda con el mundo, así que sobrevive a un reinicio del servidor. */
public class DatosEvento extends SavedData {
    public static class Ficha {
        public String nombre;
        public Rol rol;
        public int vidas;
        /** Ha cruzado la puerta: ya no participa y conserva lo que tenía fuera. */
        public boolean salvado;
        /** Lo que llevaba antes de entrar en la arena, o null si no está dentro. */
        public CompoundTag guardado;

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
    /** Premios gordos que ya han salido en esta partida en los cofres de las backrooms. */
    public int gordos;
    /** Base central de la puerta, o null si está cerrada. */
    public BlockPos puerta;
    public Direction.Axis puertaEje = Direction.Axis.X;

    public static DatosEvento de(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(DatosEvento::cargar, DatosEvento::new, "purgatorio");
    }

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
            d.fichas.put(c.getUUID("id"), f);
        }
        for (Tag t : tag.getList("cofres", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Cofres.Cofre cofre = new Cofres.Cofre(c.getLong("proxima"), c.contains("mapa") ? c.getBoolean("mapa") : Mapa.cofres().contains(BlockPos.of(c.getLong("pos"))));
            cofre.clase = Cofres.Clase.values()[Math.min(c.getByte("clase"), Cofres.Clase.values().length - 1)];
            cofre.abre = c.getLong("abre");
            cofre.haz = c.getBoolean("haz");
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
        tag.putInt("cuevas", cuevas);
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
