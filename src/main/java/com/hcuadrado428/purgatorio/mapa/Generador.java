package com.hcuadrado428.purgatorio.mapa;

import com.hcuadrado428.purgatorio.Purgatorio;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Stream;

/** Lleva el diseño de {@link Mapa} a los chunks de la dimensión. */
public final class Generador extends ChunkGenerator {
    public static final Codec<Generador> CODEC = RecordCodecBuilder.create(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource)).apply(i, Generador::new));

    public static void registrar(IEventBus bus) {
        DeferredRegister<Codec<? extends ChunkGenerator>> generadores = DeferredRegister.create(Registries.CHUNK_GENERATOR, Purgatorio.ID);
        generadores.register("mapa", () -> CODEC);
        generadores.register(bus);
        DeferredRegister<Codec<? extends BiomeSource>> fuentes = DeferredRegister.create(Registries.BIOME_SOURCE, Purgatorio.ID);
        fuentes.register("mapa", () -> Biomas.CODEC);
        fuentes.register(bus);
    }

    /** Un bioma por zona, en el orden de {@link Mapa.Zona}, detrás uno por bioma subterráneo y al final los de los dos pisos de las backrooms. */
    public static final class Biomas extends BiomeSource {
        static final Codec<Biomas> CODEC = Biome.CODEC.listOf().fieldOf("biomes").xmap(Biomas::new, b -> b.biomas).codec();
        private final List<Holder<Biome>> biomas;

        Biomas(List<Holder<Biome>> biomas) {
            this.biomas = biomas;
        }

        @Override
        protected Codec<? extends BiomeSource> codec() {
            return CODEC;
        }

        @Override
        protected Stream<Holder<Biome>> collectPossibleBiomes() {
            return biomas.stream();
        }

        @Override
        public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler s) {
            // Los mundos creados antes de que las cuevas tuvieran bioma propio usan en ellas el de la superficie.
            int g = y << 2 > 48 ? -1 : Mapa.bajoTierra(x << 2, y << 2, z << 2), i = Mapa.Zona.values().length + g;
            // Tampoco tienen el del piso de abajo.
            if (g >= 0 && i == biomas.size()) i--;
            return biomas.get(g >= 0 && i < biomas.size() ? i : Mapa.zona(x << 2, z << 2).ordinal());
        }
    }

    private Generador(BiomeSource biomas) {
        super(biomas);
    }

    @Override
    protected Codec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor e, Blender b, RandomState r, StructureManager s, ChunkAccess chunk) {
        return CompletableFuture.supplyAsync(() -> {
            Mapa.generar(new Lienzo(chunk));
            Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
            return chunk;
        }, e);
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types t, LevelHeightAccessor l, RandomState r) {
        return Mapa.altura(x, z) + 1;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor l, RandomState r) {
        BlockState[] c = new BlockState[Mapa.altura(x, z) + 1 - l.getMinBuildHeight()];
        Arrays.fill(c, Blocks.DEEPSLATE.defaultBlockState());
        return new NoiseColumn(l.getMinBuildHeight(), c);
    }

    @Override
    public void buildSurface(WorldGenRegion w, StructureManager s, RandomState r, ChunkAccess c) {}

    @Override
    public void applyCarvers(WorldGenRegion w, long l, RandomState r, BiomeManager b, StructureManager s, ChunkAccess c, GenerationStep.Carving p) {}

    @Override
    public void applyBiomeDecoration(WorldGenLevel w, ChunkAccess c, StructureManager s) {}

    @Override
    public void spawnOriginalMobs(WorldGenRegion w) {}

    @Override
    public int getMinY() {
        return Nivel0.MINIMO;
    }

    @Override
    public int getGenDepth() {
        return 320 - Nivel0.MINIMO;
    }

    @Override
    public int getSeaLevel() {
        return Mapa.AGUA;
    }

    @Override
    public void addDebugScreenInfo(List<String> l, RandomState r, BlockPos p) {}
}
