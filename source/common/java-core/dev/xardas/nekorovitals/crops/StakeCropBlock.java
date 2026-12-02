package dev.xardas.nekorovitals.crops;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A plant growing up crop stakes (tomatoes, chili peppers; see Plant): four stages; when ripe it grows onto a stake above it, up
 * to maxHeight blocks. Right click picks every ripe block of the column without breaking it (it goes back one
 * stage). Breaking it leaves the stake.
 */
public class StakeCropBlock extends Block implements BonemealableBlock {
    public static final int MAX_AGE = 3;
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, MAX_AGE);
    private static final VoxelShape OUTLINE = Block.box(2, 0, 2, 14, 16, 14);

    private final Plant plant;
    private final Supplier<Block> stake;

    public StakeCropBlock(Properties properties, Plant plant, Supplier<Block> stake) {
        super(properties);
        this.plant = plant;
        this.stake = stake;
        registerDefaultState(stateDefinition.any().setValue(AGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return CropStakeBlock.SHAPE;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(plant.seeds());
    }

    /** The lowest block stands on farmland; the others on the same crop. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.is(this) || below.is(Blocks.FARMLAND);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.DOWN && !state.canSurvive(level, pos)) level.scheduleTick(pos, this, 1);
        return state;
    }

    /** Without support (the crop below was broken, or the farmland turned to dirt): drops and leaves the stake. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.canSurvive(level, pos)) return;
        Block.dropResources(state, level, pos);
        if (state.getValue(AGE) == MAX_AGE) pick(random).forEach(stack -> Block.popResource(level, pos, stack));
        level.setBlock(pos, stake.get().defaultBlockState(), Block.UPDATE_ALL);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getRawBrightness(pos, 0) < 9) return;
        CropsConfig config = CropsConfig.get();
        CropsConfig.Stats stats = config.stats(plant);
        if (stats.mode() == CropsConfig.Mode.OFF) return;
        if (random.nextDouble() * config.growthTicks >= stats.growth()) return;
        grow(level, pos, state);
    }

    private boolean canGrowUp(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.above()).is(stake.get()) && height(level, pos) < Math.min(CropsConfig.get().stats(plant).height(), CropsConfig.get().stakeHeight);
    }

    /** Blocks of this crop from pos down. */
    private int height(LevelReader level, BlockPos pos) {
        int h = 0;
        BlockPos.MutableBlockPos p = pos.mutable();
        while (level.getBlockState(p).is(this)) {
            h++;
            p.move(Direction.DOWN);
        }
        return h;
    }

    private void grow(Level level, BlockPos pos, BlockState state) {
        int age = state.getValue(AGE);
        if (age < MAX_AGE) level.setBlock(pos, state.setValue(AGE, age + 1), Block.UPDATE_CLIENTS);
        else if (canGrowUp(level, pos)) level.setBlock(pos.above(), defaultBlockState(), Block.UPDATE_ALL);
    }

    private java.util.List<ItemStack> pick(RandomSource random) {
        return CropsConfig.get().harvest(plant, random);
    }

    /** Picks every ripe block of the column. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        BlockPos bottom = pos;
        while (level.getBlockState(bottom.below()).is(this)) bottom = bottom.below();
        boolean any = false;
        for (BlockPos p = bottom; level.getBlockState(p).is(this); p = p.above()) {
            BlockState s = level.getBlockState(p);
            if (s.getValue(AGE) < MAX_AGE) continue;
            any = true;
            if (level.isClientSide) continue;
            level.setBlock(p, s.setValue(AGE, MAX_AGE - 1), Block.UPDATE_CLIENTS);
            for (ItemStack picked : pick(level.random)) {
                if (!player.addItem(picked)) Block.popResource(level, p, picked);
            }
        }
        if (!any) return InteractionResult.PASS;
        if (!level.isClientSide) {
            level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1.0F,
                    0.8F + level.random.nextFloat() * 0.4F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Broken by a player: the stake stays. */
    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        if (level.getBlockState(pos).isAir()) level.setBlock(pos, stake.get().defaultBlockState(), Block.UPDATE_ALL);
    }

    /** A ripe crop broken in survival also drops its fruit (the loot table gives the seeds). */
    @Override
    public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state, BlockEntity blockEntity,
                              ItemStack tool) {
        super.playerDestroy(level, player, pos, state, blockEntity, tool);
        if (!level.isClientSide && state.getValue(AGE) == MAX_AGE) {
            pick(level.random).forEach(stack -> Block.popResource(level, pos, stack));
        }
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        if (CropsConfig.get().stats(plant).mode() == CropsConfig.Mode.OFF) return false;
        return state.getValue(AGE) < MAX_AGE || canGrowUp(level, pos);
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        grow(level, pos, state);
    }
}
