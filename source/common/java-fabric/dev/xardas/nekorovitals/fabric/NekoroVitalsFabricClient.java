package dev.xardas.nekorovitals.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import dev.xardas.nekorovitals.crops.VitalsContent;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;

import dev.xardas.nekorovitals.VitalsPayload;
import dev.xardas.nekorovitals.client.ClientDiet;
import dev.xardas.nekorovitals.client.ClientVitals;
import dev.xardas.nekorovitals.diet.DietPayload;

public final class NekoroVitalsFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyBindingHelper.registerKeyBinding(ClientDiet.FRAMES_KEY);
        EntityRendererRegistry.register(VitalsContent.THROWN_TOMATO.get(), ThrownItemRenderer::new);
        VitalsContent.CROPS.forEach(crop -> BlockRenderLayerMap.INSTANCE.putBlock(crop.get(), RenderType.cutout()));
        dev.xardas.nekorovitals.diet.EatTime.client = ClientDiet::eatTime;
        ClientPlayNetworking.registerGlobalReceiver(DietPayload.TYPE,
                (payload, context) -> context.client().execute(() -> ClientDiet.receive(payload.data())));
        ClientPlayNetworking.registerGlobalReceiver(VitalsPayload.TYPE,
                (payload, context) -> context.client().execute(() -> ClientVitals.receive(payload.data())));
        ClientVitals.sender = payload -> {
            if (ClientPlayNetworking.canSend(payload.type())) ClientPlayNetworking.send(payload);
        };
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            ClientDiet.tooltip(stack, lines);
            ClientVitals.tooltip(stack, lines);
        });
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            ScreenEvents.afterRender(screen).register((s, graphics, mouseX, mouseY, delta) ->
                    ClientDiet.renderInventory(s, graphics, mouseX, mouseY));
            ScreenMouseEvents.allowMouseClick(screen).register((s, mouseX, mouseY, button) ->
                    !ClientDiet.clickInventory(s, mouseX, mouseY, button));
            ScreenKeyboardEvents.afterKeyPress(screen).register((s, key, scancode, modifiers) ->
                    ClientDiet.onScreenKey(s, key, scancode));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientDiet.reset();
            ClientVitals.reset();
        });
    }
}
