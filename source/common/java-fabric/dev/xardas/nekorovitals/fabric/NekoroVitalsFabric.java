package dev.xardas.nekorovitals.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import java.util.function.Supplier;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.registries.BuiltInRegistries;

import dev.xardas.nekorovitals.NekoroVitals;
import dev.xardas.nekorovitals.crops.CropsConfig;
import dev.xardas.nekorovitals.crops.GrassSeeds;
import dev.xardas.nekorovitals.crops.NekoroTab;
import dev.xardas.nekorovitals.crops.VitalsContent;
import dev.xardas.nekorovitals.diet.FoodValues;
import dev.xardas.nekorovitals.VitalsHolder;
import dev.xardas.nekorovitals.VitalsPayload;
import dev.xardas.nekorovitals.VitalsPlayer;
import dev.xardas.nekorovitals.VitalsRegistry;
import dev.xardas.nekorovitals.pokemon.TypesConfig;
import dev.xardas.nekorovitals.temperature.TemperatureConfig;
import dev.xardas.nekorovitals.thirst.DrinkPayload;
import dev.xardas.nekorovitals.thirst.ThirstConfig;

import dev.xardas.nekorovitals.diet.DietConfig;
import dev.xardas.nekorovitals.diet.DietPayload;
import dev.xardas.nekorovitals.diet.DietPlayer;

/** Fabric entry point: connects Fabric API events to the shared code. */
public final class NekoroVitalsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        VitalsRegistry.registerAll((name, effect) -> VitalsRegistry.set(name,
                Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, NekoroVitals.id(name), effect)));
        VitalsContent.registerAll(new VitalsContent.Registrar() {
            @Override
            public Supplier<Block> block(String name, Supplier<Block> factory) {
                Block block = Registry.register(BuiltInRegistries.BLOCK, NekoroVitals.id(name), factory.get());
                return () -> block;
            }

            @Override
            public Supplier<Item> item(String name, Supplier<Item> factory) {
                Item item = Registry.register(BuiltInRegistries.ITEM, NekoroVitals.id(name), factory.get());
                return () -> item;
            }

            @Override
            public <T extends Entity> Supplier<EntityType<T>> entity(String name, Supplier<EntityType<T>> factory) {
                EntityType<T> type = Registry.register(BuiltInRegistries.ENTITY_TYPE, NekoroVitals.id(name), factory.get());
                return () -> type;
            }

            @Override
            public Supplier<net.minecraft.world.level.storage.loot.predicates.LootItemConditionType> lootCondition(
                    String name, Supplier<net.minecraft.world.level.storage.loot.predicates.LootItemConditionType> factory) {
                var type = Registry.register(BuiltInRegistries.LOOT_CONDITION_TYPE, NekoroVitals.id(name), factory.get());
                return () -> type;
            }
        });
        if (!NekoroTab.registered()) {
            Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, NekoroTab.KEY, FabricItemGroup.builder()
                    .title(Component.translatable(NekoroTab.TITLE)).icon(NekoroTab::icon).build());
        }
        ItemGroupEvents.modifyEntriesEvent(NekoroTab.KEY).register(entries ->
                VitalsContent.TAB_ITEMS.forEach(item -> entries.accept(item.get())));
        LootTableEvents.MODIFY.register((key, builder, source, registries) -> {
            if (source.isBuiltin() && GrassSeeds.isGrass(key)) GrassSeeds.pools().forEach(builder::pool);
        });
        PayloadTypeRegistry.playS2C().register(DietPayload.TYPE, DietPayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(VitalsPayload.TYPE, VitalsPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(DrinkPayload.TYPE, DrinkPayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(DrinkPayload.TYPE, (payload, context) -> context.server().execute(
                () -> ((VitalsHolder) context.player()).nekorovitals$vitals().thirst().sip(context.player())));
        // loaded with the server, when every mod's attributes exist
        ServerLifecycleEvents.SERVER_STARTING.register(server -> reload());
        ServerLifecycleEvents.SERVER_STARTED.register(FoodValues::ensure);
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> reload());
    }

    private static void reload() {
        // first: thirst and temperature take the fruits' entries from it
        CropsConfig.load();
        DietConfig.load();
        ThirstConfig.load();
        TemperatureConfig.load();
        TypesConfig.load();
        FoodValues.invalidate();
        DietPlayer.configChanged();
        VitalsPlayer.configChanged();
    }
}
