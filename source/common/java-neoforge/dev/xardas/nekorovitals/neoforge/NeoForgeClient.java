package dev.xardas.nekorovitals.neoforge;

import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import dev.xardas.nekorovitals.NekoroVitals;
import dev.xardas.nekorovitals.VitalsPayload;
import dev.xardas.nekorovitals.client.ClientDiet;
import dev.xardas.nekorovitals.client.ClientVitals;
import dev.xardas.nekorovitals.diet.DietPayload;

/** Client-only NeoForge hooks. */
public final class NeoForgeClient {
    private NeoForgeClient() { }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent event) -> event.register(ClientDiet.FRAMES_KEY));
        dev.xardas.nekorovitals.diet.EatTime.client = ClientDiet::eatTime;
        ClientVitals.sender = PacketDistributor::sendToServer;
        modBus.addListener(NeoForgeClient::layers);
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerEntityRenderer(
                dev.xardas.nekorovitals.crops.VitalsContent.THROWN_TOMATO.get(), ThrownItemRenderer::new));
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((ItemTooltipEvent event) -> {
            ClientDiet.tooltip(event.getItemStack(), event.getToolTip());
            ClientVitals.tooltip(event.getItemStack(), event.getToolTip());
        });
        bus.addListener((ScreenEvent.Render.Post event) -> ClientDiet.renderInventory(event.getScreen(),
                event.getGuiGraphics(), event.getMouseX(), event.getMouseY()));
        bus.addListener((ScreenEvent.MouseButtonPressed.Pre event) -> {
            if (ClientDiet.clickInventory(event.getScreen(), event.getMouseX(), event.getMouseY(), event.getButton())) {
                event.setCanceled(true);
            }
        });
        // Post: only keys the screen did not use (so typing in a search box never switches anything)
        bus.addListener((ScreenEvent.KeyPressed.Post event) ->
                ClientDiet.onScreenKey(event.getScreen(), event.getKeyCode(), event.getScanCode()));
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            ClientDiet.reset();
            ClientVitals.reset();
        });
    }

    public static void receive(DietPayload payload) {
        ClientDiet.receive(payload.data());
    }

    public static void receive(VitalsPayload payload) {
        ClientVitals.receive(payload.data());
    }

    /** Temperature above the armor bar, thirst above the hunger bar, colored edges with the other camera overlays. */
    private static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.ARMOR_LEVEL, NekoroVitals.id("temperature"), (graphics, delta) -> {
            if (!ClientVitals.temperatureShown()) return;
            var gui = Minecraft.getInstance().gui;
            ClientVitals.renderTemperature(graphics, graphics.guiWidth() / 2 - 91, graphics.guiHeight() - gui.leftHeight);
            gui.leftHeight += 10;
        });
        event.registerAbove(VanillaGuiLayers.FOOD_LEVEL, NekoroVitals.id("thirst"), (graphics, delta) -> {
            if (!ClientVitals.thirstShown()) return;
            var gui = Minecraft.getInstance().gui;
            ClientVitals.renderThirst(graphics, graphics.guiWidth() / 2 + 91, graphics.guiHeight() - gui.rightHeight);
            gui.rightHeight += 10;
        });
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, NekoroVitals.id("temperature_edges"),
                (graphics, delta) -> ClientVitals.renderVignette(graphics));
    }
}
