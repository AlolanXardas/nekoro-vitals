package dev.xardas.nekorovitals.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.xardas.nekorovitals.VitalsHolder;
import dev.xardas.nekorovitals.diet.FoodBlocks;
import dev.xardas.nekorovitals.thirst.ThirstConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Remembers which block a player is clicking, so a cake bite (hunger without an item) counts as that meal. Breaking
 * blocks costs thirst (thirst.json per_block_broken; user, 2026-12-03: mining and chopping should make you thirsty).
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {
    @Shadow
    protected ServerLevel level;

    @Shadow
    @Final
    protected ServerPlayer player;

    /** Whether the block being broken takes effort (not grass or flowers, which break at once). */
    @Unique
    private boolean nekorovitals$hardBlock;

    @Inject(method = "destroyBlock", at = @At("HEAD"))
    private void nekorovitals$beforeBreak(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        nekorovitals$hardBlock = level.getBlockState(pos).getDestroySpeed(level, pos) > 0;
    }

    @Inject(method = "destroyBlock", at = @At("RETURN"))
    private void nekorovitals$afterBreak(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || !nekorovitals$hardBlock || player.isCreative() || player.isSpectator()) return;
        double cost = ThirstConfig.get().perBlockBroken;
        if (cost > 0) ((VitalsHolder) player).nekorovitals$vitals().thirst().addExhaustion(cost);
    }
    @Inject(method = "useItemOn", at = @At("HEAD"))
    private void nekorovitals$startClick(ServerPlayer player, Level level, ItemStack stack, InteractionHand hand,
                                         BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        FoodBlocks.startClick(player, level.getBlockState(hit.getBlockPos()));
    }

    @Inject(method = "useItemOn", at = @At("RETURN"))
    private void nekorovitals$endClick(ServerPlayer player, Level level, ItemStack stack, InteractionHand hand,
                                       BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        FoodBlocks.endClick();
    }
}
