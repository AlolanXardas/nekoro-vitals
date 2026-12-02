package dev.xardas.nekorovitals.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.xardas.nekorovitals.VitalsHolder;
import dev.xardas.nekorovitals.VitalsPlayer;
import dev.xardas.nekorovitals.diet.DietHolder;
import dev.xardas.nekorovitals.diet.DietPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** Keeps each player's diet, thirst and temperature: saved with the player, carried over after death, ticked. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin implements DietHolder, VitalsHolder {
    @Unique
    private final DietPlayer nekorovitals$diet = new DietPlayer();

    @Unique
    private final VitalsPlayer nekorovitals$vitals = new VitalsPlayer();

    @Override
    public DietPlayer nekorovitals$diet() {
        return nekorovitals$diet;
    }

    @Override
    public VitalsPlayer nekorovitals$vitals() {
        return nekorovitals$vitals;
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void nekorovitals$save(CompoundTag tag, CallbackInfo ci) {
        nekorovitals$diet.save(tag);
        nekorovitals$vitals.save(tag);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void nekorovitals$load(CompoundTag tag, CallbackInfo ci) {
        nekorovitals$diet.load(tag);
        nekorovitals$vitals.load(tag);
    }

    @Inject(method = "restoreFrom", at = @At("TAIL"))
    private void nekorovitals$restore(ServerPlayer old, boolean keepEverything, CallbackInfo ci) {
        nekorovitals$diet.copyFrom(((DietHolder) old).nekorovitals$diet(), !keepEverything);
        nekorovitals$vitals.copyFrom(((VitalsHolder) old).nekorovitals$vitals(), !keepEverything);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void nekorovitals$tick(CallbackInfo ci) {
        nekorovitals$diet.tick((ServerPlayer) (Object) this);
        nekorovitals$vitals.tick((ServerPlayer) (Object) this);
    }
}
