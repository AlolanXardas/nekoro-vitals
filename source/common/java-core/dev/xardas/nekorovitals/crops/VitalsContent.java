package dev.xardas.nekorovitals.crops;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Blocks, items and the thrown tomato; each loader registers them through its Registrar. */
public final class VitalsContent {
    /** Registers objects the way the current loader wants. */
    public interface Registrar {
        Supplier<Block> block(String name, Supplier<Block> factory);

        Supplier<Item> item(String name, Supplier<Item> factory);

        <T extends Entity> Supplier<EntityType<T>> entity(String name, Supplier<EntityType<T>> factory);

        Supplier<net.minecraft.world.level.storage.loot.predicates.LootItemConditionType> lootCondition(String name,
                Supplier<net.minecraft.world.level.storage.loot.predicates.LootItemConditionType> factory);
    }

    /** Every item in creative tab order (the "Nekoro" tab). */
    public static final List<Supplier<Item>> TAB_ITEMS = new ArrayList<>();

    public static Supplier<Item> NEKORO_ICON;
    public static Supplier<Block> CROP_STAKE;
    /** Every plant's crop block (for the cutout render layer on Fabric). */
    public static final List<Supplier<Block>> CROPS = new ArrayList<>();
    public static Supplier<EntityType<ThrownTomato>> THROWN_TOMATO;

    private VitalsContent() { }

    /** Food values from crops.json (read once at registration; a change needs a restart). */
    private static FoodProperties food(Plant plant) {
        CropsConfig.Stats s = CropsConfig.get().stats(plant);
        float saturation = s.hunger() * s.saturation() * 2.0F;
        return new FoodProperties(s.hunger(), saturation, true, s.eatSeconds(), java.util.Optional.empty(), List.of());
    }

    private static Supplier<Item> item(Registrar r, String name, Supplier<Item> factory) {
        Supplier<Item> item = r.item(name, factory);
        TAB_ITEMS.add(item);
        return item;
    }

    private static Item.Properties fancy(Item.Properties p, Rarity rarity, boolean shiny) {
        p.rarity(rarity);
        if (shiny) p.component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return p;
    }

    public static void registerAll(Registrar r) {
        NEKORO_ICON = r.item(NekoroTab.ICON_NAME, () -> new Item(new Item.Properties()));

        CROP_STAKE = r.block("crop_stake", () -> new CropStakeBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD).strength(0.5F).sound(SoundType.WOOD).noOcclusion().forceSolidOff()
                .pushReaction(PushReaction.DESTROY)));
        for (Plant plant : Plant.ALL) {
            plant.crop = r.block(plant.name + "_crop", () -> new StakeCropBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PLANT).strength(0.5F).sound(SoundType.CROP).noOcclusion().forceSolidOff()
                    .randomTicks().pushReaction(PushReaction.DESTROY), plant, () -> CROP_STAKE.get()));
            CROPS.add(plant.crop);
        }

        item(r, "crop_stake", () -> new StakeItem(CROP_STAKE.get(), new Item.Properties()));
        for (List<Plant> family : List.of(Plant.TOMATOES, Plant.PEPPERS)) {
            for (Plant plant : family) {
                plant.seeds = item(r, plant.name + "_seeds",
                        () -> new StakeSeedItem(new Item.Properties(), plant, () -> CROP_STAKE.get()));
            }
            for (Plant plant : family) {
                plant.fruit = item(r, plant.name, () -> new CropFoodItem(rare(new Item.Properties().food(food(plant)),
                        plant.rare), plant));
            }
        }

        GrassSeeds.TYPE = r.lootCondition("grass_seeds", () -> new net.minecraft.world.level.storage.loot.predicates
                .LootItemConditionType(GrassSeeds.CODEC));

        THROWN_TOMATO = r.entity("thrown_tomato", () -> EntityType.Builder.<ThrownTomato>of(ThrownTomato::new,
                MobCategory.MISC).sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10)
                // not saved with the chunk (a tomato in flight is simply gone); this also skips the data fixer
                // lookup, which logs an error on Fabric for every modded entity
                .noSave().build("thrown_tomato"));
    }

    /** Shiny and Prismatic shine like enchanted items; rare ones get a rarity name color. */
    private static Item.Properties rare(Item.Properties p, int level) {
        switch (level) {
            case 0 -> fancy(p, Rarity.UNCOMMON, true);
            case 1 -> fancy(p, Rarity.RARE, false);
            case 2 -> fancy(p, Rarity.EPIC, true);
            default -> { }
        }
        return p;
    }
}
