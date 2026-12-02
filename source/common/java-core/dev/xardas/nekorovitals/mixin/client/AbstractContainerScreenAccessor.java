package dev.xardas.nekorovitals.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** Where a container screen's box is, for the diet line above the inventory. */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
    @Accessor("leftPos")
    int nekorovitals$leftPos();

    @Accessor("topPos")
    int nekorovitals$topPos();
}
