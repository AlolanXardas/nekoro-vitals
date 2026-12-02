package dev.xardas.nekorovitals.crops;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.phys.Vec3;

/**
 * Seeds of the base plants from grass: one extra loot pool per plant in the grass loot tables. Whether it drops is
 * decided when the grass breaks (crops.json mode, seed_chance and biome_temperature), so a config reload counts
 * without reloading loot tables.
 */
public final class GrassSeeds {
    private GrassSeeds() { }

    public static boolean isGrass(ResourceKey<LootTable> table) {
        return table.equals(Blocks.SHORT_GRASS.getLootTable()) || table.equals(Blocks.TALL_GRASS.getLootTable())
                || table.equals(Blocks.FERN.getLootTable()) || table.equals(Blocks.LARGE_FERN.getLootTable());
    }

    public static List<LootPool> pools() {
        List<LootPool> pools = new ArrayList<>();
        for (Plant plant : Plant.ALL) {
            if (plant.isRare()) continue;
            SeedCondition condition = new SeedCondition(plant.name);
            pools.add(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                    .add(LootItem.lootTableItem(plant.seeds()))
                    .when(() -> condition)
                    .build());
        }
        return pools;
    }

    /** Registered as nekorovitals:grass_seeds (some mods write loot tables out, so it needs a real type). */
    public static Supplier<LootItemConditionType> TYPE;

    public static final MapCodec<SeedCondition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("plant").forGetter(SeedCondition::plant)).apply(i, SeedCondition::new));

    /** Seeds of one plant (by name): crops.json mode, seed_chance and biome_temperature. */
    public record SeedCondition(String plant) implements LootItemCondition {
        @Override
        public LootItemConditionType getType() {
            return TYPE.get();
        }

        @Override
        public boolean test(LootContext context) {
            Plant p = Plant.byName(plant);
            if (p == null) return false;
            CropsConfig.Stats s = CropsConfig.get().stats(p);
            if (s.mode() != CropsConfig.Mode.ON || s.seedChance() <= 0) return false;
            if (context.getRandom().nextFloat() >= s.seedChance()) return false;
            if (s.minTemperature() <= -100 && s.maxTemperature() >= 100) return true;
            Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
            if (origin == null) return false;
            float t = context.getLevel().getBiome(BlockPos.containing(origin)).value().getBaseTemperature();
            return t >= s.minTemperature() && t <= s.maxTemperature();
        }
    }
}
