package dev.xardas.nekorovitals.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.xardas.nekorovitals.VitalsHolder;
import dev.xardas.nekorovitals.diet.EatTime;
import dev.xardas.nekorovitals.pokemon.PokemonPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Eating takes shorter or longer by food variety (the use time is scaled right after it is set); drinking and eating
 * change thirst and may warm or cool; hits between players and Pokemon start a fight for the Pokemon type effects.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Shadow
    protected int useItemRemaining;

    @Shadow
    public abstract ItemStack getUseItem();

    @Inject(method = "startUsingItem", at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/entity/LivingEntity;useItemRemaining:I",
            opcode = org.objectweb.asm.Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void nekorovitals$eatTime(InteractionHand hand, CallbackInfo ci) {
        double multiplier = EatTime.multiplier((LivingEntity) (Object) this, getUseItem());
        if (multiplier != 1 && useItemRemaining > 0) {
            useItemRemaining = Math.max(1, (int) Math.round(useItemRemaining * multiplier));
        }
    }

    @Shadow
    protected ItemStack useItem;

    @Inject(method = "completeUsingItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;finishUsingItem(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;"))
    private void nekorovitals$consumed(CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player && !useItem.isEmpty()) {
            ((VitalsHolder) player).nekorovitals$vitals().consumed(player, useItem.copy());
        }
    }

    @Inject(method = "hurt", at = @At("HEAD"))
    private void nekorovitals$fight(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        PokemonPlayer.onHurt((LivingEntity) (Object) this, source);
    }
}
