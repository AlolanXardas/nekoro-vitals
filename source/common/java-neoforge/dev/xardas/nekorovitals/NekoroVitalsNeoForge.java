package dev.xardas.nekorovitals;

import java.util.function.Supplier;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.registries.DeferredRegister;

import dev.xardas.nekorovitals.crops.CropsConfig;
import dev.xardas.nekorovitals.crops.GrassSeeds;
import dev.xardas.nekorovitals.crops.NekoroTab;
import dev.xardas.nekorovitals.crops.VitalsContent;
import dev.xardas.nekorovitals.diet.DietConfig;
import dev.xardas.nekorovitals.diet.FoodValues;
import dev.xardas.nekorovitals.diet.DietPayload;
import dev.xardas.nekorovitals.diet.DietPlayer;
import dev.xardas.nekorovitals.neoforge.NeoForgeClient;
import dev.xardas.nekorovitals.pokemon.TypesConfig;
import dev.xardas.nekorovitals.temperature.TemperatureConfig;
import dev.xardas.nekorovitals.thirst.DrinkPayload;
import dev.xardas.nekorovitals.thirst.ThirstConfig;

/** NeoForge entry point: connects NeoForge's events to the shared code. */
@Mod(NekoroVitals.MOD_ID)
public final class NekoroVitalsNeoForge {
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, NekoroVitals.MOD_ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NekoroVitals.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NekoroVitals.MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, NekoroVitals.MOD_ID);
    private static final DeferredRegister<net.minecraft.world.level.storage.loot.predicates.LootItemConditionType> CONDITIONS =
            DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, NekoroVitals.MOD_ID);

    public NekoroVitalsNeoForge(IEventBus modBus) {
        VitalsRegistry.registerAll((name, effect) -> VitalsRegistry.set(name, EFFECTS.register(name, () -> effect)));
        EFFECTS.register(modBus);
        VitalsContent.registerAll(new VitalsContent.Registrar() {
            @Override
            public Supplier<Block> block(String name, Supplier<Block> factory) {
                return BLOCKS.register(name, factory);
            }

            @Override
            public Supplier<Item> item(String name, Supplier<Item> factory) {
                return ITEMS.register(name, factory);
            }

            @Override
            public <T extends Entity> Supplier<EntityType<T>> entity(String name, Supplier<EntityType<T>> factory) {
                return ENTITIES.register(name, factory);
            }

            @Override
            public Supplier<net.minecraft.world.level.storage.loot.predicates.LootItemConditionType> lootCondition(
                    String name, Supplier<net.minecraft.world.level.storage.loot.predicates.LootItemConditionType> factory) {
                return CONDITIONS.register(name, factory);
            }
        });
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        CONDITIONS.register(modBus);
        modBus.addListener((RegisterEvent event) -> event.register(Registries.CREATIVE_MODE_TAB, helper -> {
            if (!NekoroTab.registered()) {
                helper.register(NekoroTab.KEY, CreativeModeTab.builder().title(Component.translatable(NekoroTab.TITLE))
                        .icon(NekoroTab::icon).build());
            }
        }));
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == NekoroTab.KEY) VitalsContent.TAB_ITEMS.forEach(item -> event.accept(item.get()));
        });
        NeoForge.EVENT_BUS.addListener((LootTableLoadEvent event) -> {
            if (GrassSeeds.isGrass(net.minecraft.resources.ResourceKey.create(Registries.LOOT_TABLE, event.getName()))) {
                GrassSeeds.pools().forEach(pool -> event.getTable().addPool(pool));
            }
        });
        // optional: players with the mod can join servers without it, and the other way round
        modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("1").optional()
                .playToClient(DietPayload.TYPE, DietPayload.STREAM_CODEC,
                        (DietPayload payload, IPayloadContext context) -> context.enqueueWork(
                                () -> NeoForgeClient.receive(payload)))
                .playToClient(VitalsPayload.TYPE, VitalsPayload.STREAM_CODEC,
                        (VitalsPayload payload, IPayloadContext context) -> context.enqueueWork(
                                () -> NeoForgeClient.receive(payload)))
                .playToServer(DrinkPayload.TYPE, DrinkPayload.STREAM_CODEC,
                        (DrinkPayload payload, IPayloadContext context) -> context.enqueueWork(() -> {
                            if (context.player() instanceof ServerPlayer player) {
                                ((VitalsHolder) player).nekorovitals$vitals().thirst().sip(player);
                            }
                        })));
        var bus = NeoForge.EVENT_BUS;
        // loaded with the server, when every mod's attributes exist
        bus.addListener((ServerStartingEvent event) -> reload());
        bus.addListener((net.neoforged.neoforge.event.server.ServerStartedEvent event) -> FoodValues.ensure(event.getServer()));
        bus.addListener((AddReloadListenerEvent event) -> reload());
        if (FMLEnvironment.dist.isClient()) NeoForgeClient.init(modBus);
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
