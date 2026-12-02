package dev.xardas.nekorovitals.diet;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Food eaten straight from a placed block (cakes). The game adds the hunger without an item, so the server remembers
 * which block a player is clicking; hunger added during that click is that block's meal (FoodDataMixin).
 */
public final class FoodBlocks {
    /** Vanilla cake: one slice gives this hunger and saturation modifier (CakeBlock.eat). */
    public static final int SLICE_NUTRITION = 2;
    public static final float SLICE_SATURATION_MODIFIER = 0.1F;

    private static ServerPlayer clicking;
    private static String clickedFood;

    private FoodBlocks() { }

    /** Blocks the client shows appetite for (tooltips of their items, Jade). Any block works on the server. */
    public static boolean isFoodBlock(Block block) {
        return block instanceof CakeBlock || block instanceof CandleCakeBlock;
    }

    /** The meal id of a block: its item, a candle cake counts as cake, else the block's own id. */
    public static String foodId(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof CandleCakeBlock) return BuiltInRegistries.ITEM.getKey(Items.CAKE).toString();
        Item item = block.asItem();
        if (item != Items.AIR) return BuiltInRegistries.ITEM.getKey(item).toString();
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    public static void startClick(ServerPlayer player, BlockState state) {
        clicking = player;
        clickedFood = foodId(state);
    }

    public static void endClick() {
        clicking = null;
        clickedFood = null;
    }

    /**
     * Called when hunger is added without an item. Returns how much of it to give (1 = all), after recording the
     * meal, or 1 when no block click is going on. Only the first bite of a click counts.
     */
    public static double blockMeal(int nutrition) {
        ServerPlayer player = clicking;
        String food = clickedFood;
        if (player == null || food == null) return 1;
        clicking = null;
        ((dev.xardas.nekorovitals.VitalsHolder) player).nekorovitals$vitals().thirst().meal(nutrition);
        return ((DietHolder) player).nekorovitals$diet().eatBlock(food);
    }
}
