package dev.xardas.nekorovitals.crops;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Crop stakes: clicking any block of a stake column (stakes and plants on farmland) puts the new stake on top, up to
 * crops.json stake_height. Elsewhere it is placed normally (it only stays on farmland, a stake or a plant).
 */
public class StakeItem extends BlockItem {
    public StakeItem(Block block, Properties properties) {
        super(block, properties);
    }

    private static boolean column(BlockState state) {
        return state.getBlock() instanceof CropStakeBlock || state.getBlock() instanceof StakeCropBlock;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (context.getPlayer() == null || !column(level.getBlockState(pos))) return super.useOn(context);
        BlockPos bottom = pos;
        while (column(level.getBlockState(bottom.below()))) bottom = bottom.below();
        BlockPos top = pos;
        while (column(level.getBlockState(top.above()))) top = top.above();
        if (top.getY() - bottom.getY() + 1 >= CropsConfig.get().stakeHeight) return InteractionResult.FAIL;
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(top).add(0, 0.5, 0), Direction.UP, top, false);
        return place(new BlockPlaceContext(context.getPlayer(), context.getHand(), context.getItemInHand(), hit));
    }
}
