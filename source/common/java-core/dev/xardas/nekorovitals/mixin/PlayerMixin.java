package dev.xardas.nekorovitals.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.xardas.nekorovitals.VitalsHolder;
import dev.xardas.nekorovitals.diet.DietHolder;
import dev.xardas.nekorovitals.diet.EatTime;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Eating records the meal and fills less for a recent food; the diet tier and cold change how fast hunger drains, and
 * the same exhaustion drains thirst.
 */
@Mixin(Player.class)
public abstract class PlayerMixin {
    @Unique
    private ItemStack nekorovitals$eating = ItemStack.EMPTY;

    @Inject(method = "eat(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/food/FoodProperties;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("HEAD"))
    private void nekorovitals$rememberFood(Level level, ItemStack food, FoodProperties properties,
                                           CallbackInfoReturnable<ItemStack> cir) {
        nekorovitals$eating = food;
    }

    @ModifyArg(method = "eat(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/food/FoodProperties;)Lnet/minecraft/world/item/ItemStack;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/food/FoodData;eat(Lnet/minecraft/world/food/FoodProperties;)V"))
    private FoodProperties nekorovitals$scaleFood(FoodProperties properties) {
        ItemStack food = nekorovitals$eating;
        nekorovitals$eating = ItemStack.EMPTY;
        // Eating while full (always edible food such as golden apples or tomatoes) is left out of the variety.
        if (EatTime.full((Player) (Object) this)) return properties;
        if ((Object) this instanceof DietHolder holder && !food.isEmpty()) return holder.nekorovitals$diet().eat(food, properties);
        return properties;
    }

    @ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
    private float nekorovitals$hungerDrain(float exhaustion) {
        if (!((Object) this instanceof ServerPlayer player)) return exhaustion;
        float hunger = ((VitalsHolder) player).nekorovitals$vitals().exhaustion(player, exhaustion);
        return (float) (hunger * ((DietHolder) player).nekorovitals$diet().hungerMultiplier());
    }
}
