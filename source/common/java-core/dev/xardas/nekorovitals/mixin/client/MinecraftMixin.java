package dev.xardas.nekorovitals.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.xardas.nekorovitals.client.ClientVitals;
import net.minecraft.client.Minecraft;

/** Shift + right click on water with an empty hand: a sip of water instead of the normal use. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow
    private int rightClickDelay;

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void nekorovitals$sip(CallbackInfo ci) {
        if (!ClientVitals.trySip()) return;
        // like a normal right click: holding the button repeats every 4 ticks, not every tick
        rightClickDelay = 4;
        ci.cancel();
    }
}
