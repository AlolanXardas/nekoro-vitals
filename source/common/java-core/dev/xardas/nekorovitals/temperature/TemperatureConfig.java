package dev.xardas.nekorovitals.temperature;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.xardas.nekorovitals.ItemMatch;
import dev.xardas.nekorovitals.JsonFile;
import dev.xardas.nekorovitals.Platform;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Settings from config/Nekoro/Vitals/temperature.json. */
public final class TemperatureConfig {
    private static final String DEFAULTS = """
            {
              // Temperature: from 10 levels of cold to 10 levels of heat, 0 is moderate. Shown as 10 icons above the
              // armor bar: cold fills them from the left, heat from the right. Each point of protection (armor,
              // enchantments, meals) covers one level and shows as a frame; only the levels outside the frames count.
              "enabled": true,

              // How fast the temperature follows the surroundings, in levels per second.
              "change_per_second": 0.5,

              // Levels outside the frames from which the Cold or Heat effect gets level I, II and III.
              "effect_from": [4, 7, 10],
              // Per effect level: slower mining (0.2 = 20 %), faster hunger in cold and faster thirst in heat
              // (1 = one more time as fast: level I x2, II x3, III x4).
              "mining_per_level": 0.2,
              "hunger_per_level": 1.0,
              "thirst_per_level": 1.0,
              // At level III: damage after this many seconds without cooling down or warming up, then every
              // damage_every seconds. Never while burning: the time starts after the fire is out.
              "damage_after": 30,
              "damage_every": 4,
              "damage": 1,

              // Biomes: from the game's biome temperature (plains 0.8 = moderate; desert 2.0; snowy plains 0.0), times
              // hot_factor above 0.8 and cold_factor below. "biomes" sets the level of some biomes directly
              // (biome ids or #tags; the first match counts).
              "hot_factor": 3,
              "cold_factor": 5,
              "biomes": [
                { "biomes": ["#c:is_savanna"], "temperature": 2 },
                { "biomes": ["#c:is_jungle"], "temperature": 2 }
              ],
              // Added in whole dimensions.
              "dimensions": [
                { "id": "minecraft:the_nether", "temperature": 3 }
              ],
              // Under the open sky: night, and night in dry biomes (deserts get cold); rain and snow.
              "night": -1,
              "dry_night": -6,
              "rain": -1,
              "snow": -2,
              // High up (only in dimensions with a sky): one level colder per this many blocks above altitude_start.
              "altitude_start": 120,
              "altitude_blocks_per_level": 40,
              // Without sky light: the biome counts this much (a roof or a shallow cave), and nothing at all
              // cave_depth blocks below sea level.
              "roofed": 0.5,
              "cave_depth": 8,

              // Wet: in water or rain, and wet_seconds after it. Cools, so it helps in heat and hurts in cold.
              "wet": -2,
              "wet_seconds": 30,
              // In lava and while burning.
              "in_lava": 10,
              "on_fire": 5,

              // Heat and cold sources near the player: the strongest heat and the strongest cold count, within
              // "range" blocks. "lit_only": only while lit (campfires, furnaces). Block ids or #tags.
              "blocks": [
                { "blocks": ["minecraft:lava"], "temperature": 5, "range": 3 },
                { "blocks": ["minecraft:campfire", "minecraft:fire"], "temperature": 3, "range": 3, "lit_only": true },
                { "blocks": ["minecraft:soul_campfire", "minecraft:soul_fire"], "temperature": 2, "range": 3, "lit_only": true },
                { "blocks": ["minecraft:furnace", "minecraft:smoker", "minecraft:blast_furnace", "farmersdelight:stove"], "temperature": 2, "range": 2, "lit_only": true },
                { "blocks": ["minecraft:magma_block"], "temperature": 2, "range": 1 },
                { "blocks": ["minecraft:torch", "minecraft:wall_torch", "minecraft:lantern", "minecraft:soul_torch", "minecraft:soul_wall_torch", "minecraft:soul_lantern"], "temperature": 1, "range": 1 },
                { "blocks": ["minecraft:blue_ice"], "temperature": -4, "range": 2 },
                { "blocks": ["minecraft:packed_ice"], "temperature": -3, "range": 1 },
                { "blocks": ["minecraft:powder_snow"], "temperature": -3, "range": 1 },
                { "blocks": ["minecraft:ice"], "temperature": -2, "range": 1 },
                { "blocks": ["minecraft:snow_block"], "temperature": -1, "range": 1 }
              ],

              // Armor pieces: protection points against heat and cold for each piece worn. The enchantments Heat
              // Resistance and Cold Resistance add one point per level on any armor piece; all points add up.
              "clothing": [
                { "items": ["minecraft:leather_helmet", "minecraft:leather_chestplate", "minecraft:leather_leggings", "minecraft:leather_boots"], "heat": 1, "cold": 1 }
              ],

              // Meals that warm (Warmed: protection against cold) or cool (Cooled: protection against heat) for a
              // while. meal_points: protection points per effect level. Tomatoes and peppers (also from other
              // mods) are set in crops.json.
              "meal_points": 2,
              "meals": [
                { "items": ["#c:foods/soup", "minecraft:mushroom_stew", "minecraft:rabbit_stew", "minecraft:beetroot_soup", "minecraft:suspicious_stew"], "effect": "nekorovitals:warmed", "seconds": 120 },
                { "items": ["minecraft:melon_slice", "#c:drinks/juice"], "effect": "nekorovitals:cooled", "seconds": 60 }
              ]
            }
            """;

    public record Source(int temperature, int range, boolean litOnly) { }

    public record Clothing(ItemMatch items, int heat, int cold) { }

    public record Meal(ItemMatch items, ResourceLocation effect, int seconds, int level) { }

    private record BiomeRule(List<ResourceLocation> ids, List<TagKey<Biome>> tags, int temperature) {
        boolean matches(Holder<Biome> biome) {
            for (ResourceLocation id : ids) {
                if (biome.is(id)) return true;
            }
            for (TagKey<Biome> tag : tags) {
                if (biome.is(tag)) return true;
            }
            return false;
        }
    }

    private record BlockRule(List<ResourceLocation> ids, List<TagKey<Block>> tags, Source source) { }

    private static volatile TemperatureConfig current = new TemperatureConfig(new JsonObject());

    public final boolean enabled;
    public final double changePerSecond;
    public final int[] effectFrom;
    public final double miningPerLevel, hungerPerLevel, thirstPerLevel;
    public final int damageAfter, damageEvery;
    public final float damage;
    public final double hotFactor, coldFactor;
    private final List<BiomeRule> biomes;
    public final Map<ResourceLocation, Integer> dimensions = new java.util.HashMap<>();
    public final int night, dryNight, rain, snow;
    public final int altitudeStart, altitudeBlocksPerLevel;
    public final double roofed;
    public final int caveDepth;
    public final int wet, wetSeconds, inLava, onFire;
    private final List<BlockRule> blockRules;
    public final int maxRange;
    public final List<Clothing> clothing;
    public final int mealPoints;
    public final List<Meal> meals;
    /** Block to source, filled as blocks are met (null = no source). */
    private final Map<Block, Source[]> blockCache = new IdentityHashMap<>();

    private TemperatureConfig(JsonObject root) {
        enabled = JsonFile.bool(root, "enabled", true);
        changePerSecond = Math.max(0.05, JsonFile.number(root, "change_per_second", 0.5));
        int[] from = {4, 7, 10};
        if (root.has("effect_from") && root.get("effect_from").isJsonArray()) {
            var arr = root.getAsJsonArray("effect_from");
            for (int i = 0; i < Math.min(3, arr.size()); i++) from[i] = arr.get(i).getAsInt();
        }
        effectFrom = from;
        miningPerLevel = Math.max(0, Math.min(0.33, JsonFile.number(root, "mining_per_level", 0.2)));
        hungerPerLevel = Math.max(0, JsonFile.number(root, "hunger_per_level", 1.0));
        thirstPerLevel = Math.max(0, JsonFile.number(root, "thirst_per_level", 1.0));
        damageAfter = Math.max(0, JsonFile.integer(root, "damage_after", 30));
        damageEvery = Math.max(1, JsonFile.integer(root, "damage_every", 4));
        damage = (float) Math.max(0, JsonFile.number(root, "damage", 1));
        hotFactor = JsonFile.number(root, "hot_factor", 3);
        coldFactor = JsonFile.number(root, "cold_factor", 5);
        List<BiomeRule> biomeRules = new ArrayList<>();
        for (JsonObject o : objects(root, "biomes")) {
            List<ResourceLocation> ids = new ArrayList<>();
            List<TagKey<Biome>> tags = new ArrayList<>();
            for (String s : JsonFile.strings(o, "biomes")) {
                if (s.startsWith("#")) {
                    ResourceLocation t = ResourceLocation.tryParse(s.substring(1));
                    if (t != null) tags.add(TagKey.create(Registries.BIOME, t));
                } else {
                    ResourceLocation id = ResourceLocation.tryParse(s);
                    if (id != null) ids.add(id);
                }
            }
            biomeRules.add(new BiomeRule(ids, tags, JsonFile.integer(o, "temperature", 0)));
        }
        biomes = List.copyOf(biomeRules);
        for (JsonObject o : objects(root, "dimensions")) {
            ResourceLocation id = ResourceLocation.tryParse(JsonFile.string(o, "id", ""));
            if (id != null) dimensions.put(id, JsonFile.integer(o, "temperature", 0));
        }
        night = JsonFile.integer(root, "night", -1);
        dryNight = JsonFile.integer(root, "dry_night", -6);
        rain = JsonFile.integer(root, "rain", -1);
        snow = JsonFile.integer(root, "snow", -2);
        altitudeStart = JsonFile.integer(root, "altitude_start", 120);
        altitudeBlocksPerLevel = Math.max(1, JsonFile.integer(root, "altitude_blocks_per_level", 40));
        roofed = Math.max(0, Math.min(1, JsonFile.number(root, "roofed", 0.5)));
        caveDepth = JsonFile.integer(root, "cave_depth", 8);
        wet = JsonFile.integer(root, "wet", -2);
        wetSeconds = Math.max(0, JsonFile.integer(root, "wet_seconds", 30));
        inLava = JsonFile.integer(root, "in_lava", 10);
        onFire = JsonFile.integer(root, "on_fire", 5);
        List<BlockRule> rules = new ArrayList<>();
        int range = 0;
        for (JsonObject o : objects(root, "blocks")) {
            List<ResourceLocation> ids = new ArrayList<>();
            List<TagKey<Block>> tags = new ArrayList<>();
            for (String s : JsonFile.strings(o, "blocks")) {
                if (s.startsWith("#")) {
                    ResourceLocation t = ResourceLocation.tryParse(s.substring(1));
                    if (t != null) tags.add(TagKey.create(Registries.BLOCK, t));
                } else {
                    ResourceLocation id = ResourceLocation.tryParse(s);
                    if (id != null) ids.add(id);
                }
            }
            Source source = new Source(JsonFile.integer(o, "temperature", 0),
                    Math.max(0, Math.min(6, JsonFile.integer(o, "range", 1))), JsonFile.bool(o, "lit_only", false));
            range = Math.max(range, source.range());
            rules.add(new BlockRule(ids, tags, source));
        }
        blockRules = List.copyOf(rules);
        maxRange = range;
        List<Clothing> clothes = new ArrayList<>();
        for (JsonObject o : objects(root, "clothing")) {
            clothes.add(new Clothing(new ItemMatch(JsonFile.strings(o, "items")), JsonFile.integer(o, "heat", 0),
                    JsonFile.integer(o, "cold", 0)));
        }
        clothing = List.copyOf(clothes);
        mealPoints = Math.max(0, JsonFile.integer(root, "meal_points", 2));
        List<Meal> mealList = new ArrayList<>(dev.xardas.nekorovitals.crops.CropsConfig.get().meals());
        for (JsonObject o : objects(root, "meals")) {
            ResourceLocation effect = ResourceLocation.tryParse(JsonFile.string(o, "effect", ""));
            if (effect == null) continue;
            mealList.add(new Meal(new ItemMatch(JsonFile.strings(o, "items")), effect,
                    Math.max(1, JsonFile.integer(o, "seconds", 60)), Math.max(1, JsonFile.integer(o, "level", 1))));
        }
        meals = List.copyOf(mealList);
    }

    static List<JsonObject> objects(JsonObject root, String key) {
        List<JsonObject> list = new ArrayList<>();
        if (root.has(key) && root.get(key).isJsonArray()) {
            for (JsonElement e : root.getAsJsonArray(key)) {
                if (e.isJsonObject()) list.add(e.getAsJsonObject());
            }
        }
        return list;
    }

    public static TemperatureConfig get() {
        return current;
    }

    public static void load() {
        current = new TemperatureConfig(JsonFile.read(Platform.INSTANCE.configDir().resolve("Nekoro/Vitals/temperature.json"), DEFAULTS));
    }

    /** The biome's own level, before weather, time and height. */
    public int biome(Holder<Biome> biome) {
        for (BiomeRule rule : biomes) {
            if (rule.matches(biome)) return rule.temperature();
        }
        double t = biome.value().getBaseTemperature() - 0.8;
        return (int) Math.round(t * (t >= 0 ? hotFactor : coldFactor));
    }

    /** The heat or cold source of this block, or null. */
    public Source source(BlockState state) {
        Block block = state.getBlock();
        Source[] cached;
        synchronized (blockCache) {
            cached = blockCache.get(block);
            if (cached == null) {
                cached = new Source[] {find(block, state)};
                blockCache.put(block, cached);
            }
        }
        return cached[0];
    }

    private Source find(Block block, BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
        for (BlockRule rule : blockRules) {
            if (rule.ids().contains(id)) return rule.source();
            for (TagKey<Block> tag : rule.tags()) {
                if (state.is(tag)) return rule.source();
            }
        }
        return null;
    }

    public static Holder<MobEffect> effect(ResourceLocation id) {
        return BuiltInRegistries.MOB_EFFECT.getHolder(id).map(h -> (Holder<MobEffect>) h).orElse(null);
    }
}
