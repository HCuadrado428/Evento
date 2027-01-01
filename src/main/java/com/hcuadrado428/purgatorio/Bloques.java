package com.hcuadrado428.purgatorio;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Los bloques de las backrooms: el suelo que no lo es, el fondo del agujero, la puerta verde y la moqueta. Usan texturas de Minecraft. */
public final class Bloques {
    private static final DeferredRegister<Block> REGISTRO = DeferredRegister.create(ForgeRegistries.BLOCKS, Purgatorio.ID);
    public static final RegistryObject<Block> SUELO_FALSO = REGISTRO.register("suelo_falso", SueloFalso::new),
            UMBRAL = REGISTRO.register("umbral", Umbral::new), PUERTA_VERDE = REGISTRO.register("puerta_verde", PuertaVerde::new),
            MOQUETA = REGISTRO.register("moqueta", () -> new Block(BlockBehaviour.Properties.copy(Blocks.BROWN_WOOL).noLootTable())),
            ESCALERA = REGISTRO.register("escalera_mecanica", EscaleraMecanica::new),
            /* Las lámparas del techo que ya no lucen, de cada piso. */
            FUNDIDA = REGISTRO.register("lampara_fundida", Bloques::fundida), FUNDIDA_BLANCA = REGISTRO.register("lampara_fundida_blanca", Bloques::fundida);

    private Bloques() {}

    private static Block fundida() {
        return new Block(BlockBehaviour.Properties.copy(Blocks.OCHRE_FROGLIGHT).lightLevel(s -> 0).noLootTable());
    }

    static void registrar(IEventBus bus) {
        REGISTRO.register(bus);
    }

    /** Suelos de las cavernas hondas que sabe imitar. Cada uno se llama como su bloque. */
    public enum Piel implements StringRepresentable {
        AMETHYST_BLOCK, CALCITE, SMOOTH_BASALT, SNOW_BLOCK, PACKED_ICE, NETHERRACK, WARPED_NYLIUM, CRIMSON_NYLIUM, SAND, GRAVEL, SCULK, DEEPSLATE_TILES, TUFF,
        DRIPSTONE_BLOCK, MOSS_BLOCK, MUD, MOSSY_COBBLESTONE, WEATHERED_CUT_COPPER, OXIDIZED_CUT_COPPER, SOUL_SAND, SOUL_SOIL;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        /** La que se ve igual que ese bloque, o null. */
        public static Piel de(Block b) {
            String id = BuiltInRegistries.BLOCK.getKey(b).getPath();
            for (Piel p : values()) if (p.getSerializedName().equals(id)) return p;
            return null;
        }
    }

    /** Parece suelo y no sostiene a nadie. Cerca se oye un zumbido y cae algo de polvo amarillo: hay que fijarse. */
    public static final class SueloFalso extends Block {
        public static final EnumProperty<Piel> PIEL = EnumProperty.create("piel", Piel.class);

        SueloFalso() {
            super(BlockBehaviour.Properties.of().noCollission().strength(1.5F).noLootTable());
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(PIEL);
        }

        @Override
        public void animateTick(BlockState s, Level nivel, BlockPos pos, RandomSource r) {
            if (r.nextInt(18) == 0) nivel.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.YELLOW_TERRACOTTA.defaultBlockState()), pos.getX() + r.nextDouble(), pos.getY() + 1.12, pos.getZ() + r.nextDouble(), 0, 0, 0);
            if (r.nextInt(160) == 0) nivel.playLocalSound(pos, Sonidos.SUELO_FALSO, SoundSource.BLOCKS, 0.5F, 0.9F + r.nextFloat() * 0.2F, false);
        }
    }

    /** Un peldaño que arrastra a quien lo pisa, hacia arriba o hacia abajo. */
    public static final class EscaleraMecanica extends StairBlock {
        public static final BooleanProperty SUBE = BooleanProperty.create("sube");
        /** Lo que empuja en cada tick. Con el rozamiento sale a unos dos bloques por segundo. */
        private static final double EMPUJE = 0.08, TOPE = 0.14;

        EscaleraMecanica() {
            super(Blocks.GRAY_CONCRETE::defaultBlockState, BlockBehaviour.Properties.of().sound(SoundType.METAL).strength(-1F, 3600000F).noLootTable());
            registerDefaultState(defaultBlockState().setValue(SUBE, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(SUBE);
        }

        /** A los jugadores los mueve su propio juego y a los demás el servidor: esto se llama en los dos. */
        @Override
        public void stepOn(Level nivel, BlockPos pos, BlockState s, Entity e) {
            Direction d = s.getValue(SUBE) ? s.getValue(FACING) : s.getValue(FACING).getOpposite();
            Vec3 v = e.getDeltaMovement();
            if (v.x * d.getStepX() + v.z * d.getStepZ() < TOPE) e.setDeltaMovement(v.add(d.getStepX() * EMPUJE, 0, d.getStepZ() * EMPUJE));
            super.stepOn(nivel, pos, s, e);
        }

        @Override
        public void animateTick(BlockState s, Level nivel, BlockPos pos, RandomSource r) {
            if (r.nextInt(220) == 0) nivel.playLocalSound(pos, Sonidos.ESCALERA, SoundSource.BLOCKS, 0.5F, 0.95F + r.nextFloat() * 0.1F, false);
        }
    }

    /** Negro. Quien lo toca cae en las backrooms. */
    public static final class Umbral extends Block {
        Umbral() {
            super(BlockBehaviour.Properties.of().noCollission().strength(-1F, 3600000F).noLootTable());
        }

        @Override
        public void entityInside(BlockState s, Level nivel, BlockPos pos, Entity e) {
            if (e instanceof ServerPlayer p) Backrooms.cae(p);
        }
    }

    /** Va pegada a una pared. No se abre: basta con tocarla. */
    public static final class PuertaVerde extends Block {
        public static final DirectionProperty MIRA = HorizontalDirectionalBlock.FACING;
        public static final EnumProperty<DoubleBlockHalf> MITAD = BlockStateProperties.DOUBLE_BLOCK_HALF;
        private static final VoxelShape NORTE = box(0, 0, 13, 16, 16, 16), SUR = box(0, 0, 0, 16, 16, 3), OESTE = box(13, 0, 0, 16, 16, 16), ESTE = box(0, 0, 0, 3, 16, 16);

        PuertaVerde() {
            super(BlockBehaviour.Properties.of().noCollission().noOcclusion().strength(-1F, 3600000F).lightLevel(s -> 9).noLootTable());
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(MIRA, MITAD);
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter nivel, BlockPos pos, CollisionContext c) {
            return switch (s.getValue(MIRA)) {
                case SOUTH -> SUR;
                case WEST -> OESTE;
                case EAST -> ESTE;
                default -> NORTE;
            };
        }

        @Override
        public void entityInside(BlockState s, Level nivel, BlockPos pos, Entity e) {
            // El hueco es de un bloque entero y la puerta, de tres píxeles: hay que llegar hasta ella.
            Direction d = s.getValue(MIRA);
            if (e instanceof ServerPlayer p && p.getBoundingBox().intersects(getShape(s, nivel, pos, CollisionContext.empty()).bounds().move(pos).inflate(Math.abs(d.getStepX()) * 0.25, 0, Math.abs(d.getStepZ()) * 0.25))) Backrooms.sale(p);
        }

        @Override
        public InteractionResult use(BlockState s, Level nivel, BlockPos pos, Player quien, InteractionHand mano, BlockHitResult golpe) {
            if (quien instanceof ServerPlayer p) Backrooms.sale(p);
            return InteractionResult.sidedSuccess(nivel.isClientSide);
        }
    }
}
