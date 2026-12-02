package dev.xardas.nekorovitals.crops;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;

/** Seeds planted by right clicking a crop stake that stands on farmland. */
public class StakeSeedItem extends Item {
    private final Plant plant;
    private final Supplier<Block> stake;

    public StakeSeedItem(Properties properties, Plant plant, Supplier<Block> stake) {
        super(properties);
        this.plant = plant;
        this.stake = stake;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!level.getBlockState(pos).is(stake.get()) || !level.getBlockState(pos.below()).is(Blocks.FARMLAND)
                || CropsConfig.get().stats(plant).mode() == CropsConfig.Mode.OFF) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            level.setBlock(pos, plant.crop().defaultBlockState(), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.gameEvent(context.getPlayer(), GameEvent.BLOCK_PLACE, pos);
            if (context.getPlayer() != null) context.getItemInHand().consume(1, context.getPlayer());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
