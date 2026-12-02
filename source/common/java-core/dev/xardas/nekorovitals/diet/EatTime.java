package dev.xardas.nekorovitals.diet;

import java.util.function.ToDoubleFunction;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * How long eating takes, by food variety (DietHistory.eatTime). Worked out the same way on the server (from the
 * player's history) and on the client for the own player (from the synced history), so the eating animation fits.
 */
public final class EatTime {
    /** Set by the client entry point (ClientDiet.eatTime); a dedicated server never uses it. */
    public static ToDoubleFunction<ItemStack> client = stack -> 1;

    private EatTime() { }

    /** A full hunger bar: food eaten now is not counted in the variety and takes the normal time. */
    public static boolean full(Player player) {
        return !player.getFoodData().needsFood();
    }

    /** A part of the normal eating time (1 = normal) for this entity starting to eat this stack. */
    public static double multiplier(LivingEntity entity, ItemStack stack) {
        if (stack.isEmpty() || stack.get(DataComponents.FOOD) == null) return 1;
        if (entity instanceof Player player && full(player)) return 1;
        if (entity instanceof ServerPlayer player) return ((DietHolder) player).nekorovitals$diet().eatTime(stack);
        if (entity.level().isClientSide && entity instanceof Player player && player.isLocalPlayer()) {
            return client.applyAsDouble(stack);
        }
        return 1;
    }
}
