package dev.xardas.nekorovitals.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.xardas.nekorovitals.client.ClientDiet;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

/** Food frames on inventory slots only (not on creative tab icons or JEI's item list). */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
    @Inject(method = "renderSlot", at = @At("TAIL"))
    private void nekorovitals$foodFrame(GuiGraphics graphics, Slot slot, CallbackInfo ci) {
        ClientDiet.renderFrame(graphics, slot.getItem(), slot.x, slot.y);
    }
}
