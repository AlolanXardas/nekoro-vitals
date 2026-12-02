package dev.xardas.nekorovitals.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.xardas.nekorovitals.diet.FoodBlocks;
import net.minecraft.world.food.FoodData;

/** Hunger added without an item (cake bites) during a block click: recorded as a meal and scaled like food items. */
@Mixin(FoodData.class)
public abstract class FoodDataMixin {
    @Unique
    private boolean nekorovitals$scaling;

    @Shadow
    public abstract void eat(int nutrition, float saturationModifier);

    @Inject(method = "eat(IF)V", at = @At("HEAD"), cancellable = true)
    private void nekorovitals$blockMeal(int nutrition, float saturationModifier, CallbackInfo ci) {
        if (nekorovitals$scaling) return;
        double part = FoodBlocks.blockMeal(nutrition);
        if (part >= 1) return;
        ci.cancel();
        nekorovitals$scaling = true;
        try {
            eat(nutrition > 0 ? Math.max(1, (int) Math.round(nutrition * part)) : 0, saturationModifier);
        } finally {
            nekorovitals$scaling = false;
        }
    }
}
