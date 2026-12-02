package dev.xardas.nekorovitals.jade;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

import dev.xardas.nekorovitals.NekoroVitals;
import dev.xardas.nekorovitals.client.ClientDiet;

/** Jade: a placed cake shows the same appetite line and bite values as its item. Only loaded by Jade. */
@WailaPlugin
public final class VitalsJadePlugin implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Appetite.INSTANCE, CakeBlock.class);
        registration.registerBlockComponent(Appetite.INSTANCE, CandleCakeBlock.class);
    }

    private enum Appetite implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = NekoroVitals.id("appetite");

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            List<Component> lines = new ArrayList<>();
            ClientDiet.blockTooltip(accessor.getBlockState(), lines);
            lines.forEach(tooltip::add);
        }
    }
}
