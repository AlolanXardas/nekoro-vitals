package dev.xardas.nekorovitals.fabric.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.xardas.nekorovitals.client.ClientVitals;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;

/**
 * Fabric HUD (vanilla layout): temperature above the armor bar, thirst above the hunger bar (the air bubbles move up
 * one row while it shows), colored edges with the camera overlays. NeoForge uses its HUD layers instead.
 */
@Mixin(Gui.class)
public abstract class FabricGuiMixin {
    @Unique
    private static boolean nekorovitals$thirstDrawn;

    @Inject(method = "renderPlayerHealth", at = @At("HEAD"))
    private void nekorovitals$start(GuiGraphics graphics, CallbackInfo ci) {
        nekorovitals$thirstDrawn = false;
    }

    @Inject(method = "renderArmor", at = @At("TAIL"))
    private static void nekorovitals$temperature(GuiGraphics graphics, Player player, int y, int heartRows,
                                                 int rowHeight, int x, CallbackInfo ci) {
        int armorY = y - (heartRows - 1) * rowHeight - 10;
        ClientVitals.renderTemperature(graphics, x, player.getArmorValue() > 0 ? armorY - 10 : armorY);
    }

    @Inject(method = "renderFood", at = @At("TAIL"))
    private void nekorovitals$thirst(GuiGraphics graphics, Player player, int y, int x, CallbackInfo ci) {
        if (!ClientVitals.thirstShown()) return;
        ClientVitals.renderThirst(graphics, x, y - 10);
        nekorovitals$thirstDrawn = true;
    }

    /** renderPlayerHealth draws only the air bubbles itself; they go one row higher above the drops. */
    @ModifyArg(method = "renderPlayerHealth", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V"),
            index = 2)
    private int nekorovitals$airUp(int y) {
        return nekorovitals$thirstDrawn ? y - 10 : y;
    }

    @Inject(method = "renderCameraOverlays", at = @At("TAIL"))
    private void nekorovitals$edges(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        ClientVitals.renderVignette(graphics);
    }
}
