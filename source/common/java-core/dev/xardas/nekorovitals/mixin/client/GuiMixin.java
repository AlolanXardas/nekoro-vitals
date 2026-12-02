package dev.xardas.nekorovitals.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.xardas.nekorovitals.client.ClientDiet;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Food frames on the hotbar. */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Inject(method = "renderSlot", at = @At("TAIL"))
    private void nekorovitals$foodFrame(GuiGraphics graphics, int x, int y, DeltaTracker delta, Player player,
                                        ItemStack stack, int seed, CallbackInfo ci) {
        ClientDiet.renderFrame(graphics, stack, x, y);
    }
}
