package dev.xardas.nekorovitals.crops;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import dev.xardas.nekorovitals.ItemMatch;
import dev.xardas.nekorovitals.JsonFile;
import dev.xardas.nekorovitals.NekoroVitals;
import dev.xardas.nekorovitals.Platform;
import dev.xardas.nekorovitals.temperature.TemperatureConfig;
import dev.xardas.nekorovitals.thirst.ThirstConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** Settings from config/Nekoro/Vitals/crops.json: every tomato and chili pepper plant has its own numbers. */
public final class CropsConfig {
    private static final String DEFAULTS = """
            {
              // How fast plants grow: at "growth": 1 one step per this many random ticks on average (wheat is
              // about 3 to 25).
              "growth_ticks": 6,

              // How many crop stakes can stand on top of each other (right click a stake with a stake to add one).
              // "auto" = as high as the tallest plant grows ("height" below); a number sets it by hand.
              "stake_height": "auto",

              // A picked fruit is a rare one with a chance of 1 in this many, times the plant's rare_chance.
              // Checked from the rarest; the first hit counts.
              "rare": { "prismatic": 5000, "legendary": 1000, "shiny": 500 },

              // Every plant (the keys left out use the mod's own value).
              // mode: "on"; "no_drops" (its seeds never drop, but seeds from anywhere else can be planted and grow);
              //   "off" (cannot be planted and does not grow).
              // seed_chance: seeds from grass (0.02 = 2 %). biome_temperature: [min, max] base temperature of the
              //   biomes where they drop (taiga 0.25, plains 0.8, jungle 0.95, desert and savanna 2.0); left out =
              //   everywhere. Rare plants drop no seeds from grass: their seeds come with their rare fruit.
              // hunger, saturation (like vanilla's saturation modifier) and eat_seconds (1.6 = normal) need a
              //   restart and should be the same on the server and the clients.
              // thirst: points (2 = one drop); below 0 it takes thirst. effect: "cooled" or "warmed" for
              //   effect_seconds at effect_level. heal: health points (1 = half a heart). speed_seconds: Speed.
              // burn_chance (0 to 1) and burn_damage. breath: "flame", "frost" or "none".
              // growth: growth speed, yield: fruits per ripe block on average, rare_chance: chance of the rare
              //   fruits; 1 = normal for all three. height: how many blocks high it grows (tomatoes 3, peppers 2 when
              //   left out; never higher than stake_height).
              "plants": {
                "glacier_tomato": { "seed_chance": 0.02, "hunger": 3, "saturation": 0.4, "thirst": 3, "effect": "cooled", "effect_seconds": 60 },
                "sungold_tomato": { "seed_chance": 0.01, "biome_temperature": [0.95, 2.5], "hunger": 2, "saturation": 0.28, "thirst": 2, "effect": "cooled", "effect_seconds": 50, "growth": 0.8, "yield": 0.7, "rare_chance": 2.5 },
                "pear_tomato": { "seed_chance": 0.01, "biome_temperature": [0.8, 1.0], "hunger": 2, "saturation": 0.24, "eat_seconds": 1.05, "thirst": 2, "effect": "cooled", "effect_seconds": 40, "growth": 1.1, "yield": 1.7 },
                "snow_tomato": { "seed_chance": 0.01, "biome_temperature": [0.15, 0.5], "hunger": 3, "saturation": 0.32, "thirst": 2, "effect": "cooled", "effect_seconds": 120, "breath": "frost", "growth": 0.9, "yield": 0.9, "rare_chance": 0.8 },
                "zebra_tomato": { "seed_chance": 0.01, "biome_temperature": [0.5, 0.8], "hunger": 3, "saturation": 0.24, "thirst": 6, "effect": "cooled", "effect_seconds": 50, "growth": 0.9, "yield": 0.9, "rare_chance": 0.9 },
                "indigo_tomato": { "seed_chance": 0.01, "biome_temperature": [0.6, 0.9], "hunger": 4, "saturation": 0.64, "eat_seconds": 2.0, "thirst": 2, "effect": "cooled", "effect_seconds": 40, "heal": 1, "growth": 0.6 },
                "shiny_tomato": { "mode": "no_drops", "hunger": 4, "saturation": 0.6, "thirst": 4, "effect": "cooled", "effect_seconds": 120, "heal": 1, "breath": "frost" },
                "legendary_tomato": { "mode": "no_drops", "hunger": 6, "saturation": 0.8, "thirst": 5, "effect": "cooled", "effect_seconds": 180, "effect_level": 2, "heal": 2, "breath": "frost" },
                "prismatic_tomato": { "mode": "no_drops", "hunger": 8, "saturation": 1.0, "thirst": 6, "effect": "cooled", "effect_seconds": 240, "effect_level": 2, "heal": 4, "breath": "frost" },

                "chili_pepper": { "seed_chance": 0.02, "hunger": 3, "saturation": 0.4, "thirst": -1, "effect": "warmed", "effect_seconds": 60, "speed_seconds": 20, "burn_chance": 0.04, "burn_damage": 1 },
                "habanero_pepper": { "seed_chance": 0.01, "biome_temperature": [0.95, 2.5], "hunger": 2, "saturation": 0.28, "thirst": -1, "effect": "warmed", "effect_seconds": 66, "speed_seconds": 14, "burn_chance": 0.08, "burn_damage": 1, "growth": 0.8, "yield": 0.7, "rare_chance": 2.5 },
                "banana_pepper": { "seed_chance": 0.01, "biome_temperature": [0.8, 1.0], "hunger": 2, "saturation": 0.24, "eat_seconds": 1.05, "thirst": -1, "effect": "warmed", "effect_seconds": 48, "speed_seconds": 16, "growth": 1.1, "yield": 1.7 },
                "ghost_pepper": { "seed_chance": 0.01, "biome_temperature": [1.5, 2.5], "hunger": 3, "saturation": 0.32, "thirst": -2, "effect": "warmed", "effect_seconds": 130, "speed_seconds": 20, "burn_chance": 1, "burn_damage": 2, "breath": "flame", "growth": 0.9, "yield": 0.9, "rare_chance": 0.8 },
                "jalapeno_pepper": { "seed_chance": 0.01, "biome_temperature": [0.5, 0.95], "hunger": 3, "saturation": 0.36, "effect": "warmed", "effect_seconds": 36, "speed_seconds": 16, "growth": 0.9, "yield": 0.9, "rare_chance": 0.8 },
                "cayenne_pepper": { "seed_chance": 0.01, "biome_temperature": [0.95, 2.5], "hunger": 3, "saturation": 0.52, "eat_seconds": 2.0, "thirst": -1, "effect": "warmed", "effect_seconds": 36, "speed_seconds": 40, "burn_chance": 0.08, "burn_damage": 1, "growth": 0.6, "yield": 0.9, "rare_chance": 0.8 },
                "shiny_pepper": { "mode": "no_drops", "hunger": 4, "saturation": 0.6, "effect": "warmed", "effect_seconds": 120, "speed_seconds": 30, "heal": 1, "breath": "flame" },
                "legendary_pepper": { "mode": "no_drops", "hunger": 6, "saturation": 0.8, "effect": "warmed", "effect_seconds": 180, "effect_level": 2, "speed_seconds": 40, "heal": 2, "breath": "flame" },
                "prismatic_pepper": { "mode": "no_drops", "hunger": 8, "saturation": 1.0, "effect": "warmed", "effect_seconds": 240, "effect_level": 2, "speed_seconds": 60, "heal": 4, "breath": "flame" }
              },

              // Foods of other mods with this mod's effects: item ids or #tags; "like" copies a plant above, and keys
              // like thirst, effect, heal, speed_seconds, burn_chance or breath change it. Hunger, saturation,
              // eating time and the farming keys stay the other mod's. The first entry that matches counts.
              "foods": [
                { "items": ["#c:crops/tomato", "#c:tomatoes"], "like": "glacier_tomato" },
                { "items": ["#c:crops/chile_pepper", "#c:crops/chilepepper", "#c:chilepepper", "#c:chile_peppers"], "like": "chili_pepper" }
              ]
            }
            """;

    public enum Mode { ON, NO_DROPS, OFF }

    public enum Breath { NONE, FLAME, FROST }

    public record Stats(Mode mode, double seedChance, double minTemperature, double maxTemperature, int hunger,
                        float saturation, float eatSeconds, int thirst, ResourceLocation effect, int effectSeconds,
                        int effectLevel, float heal, int speedSeconds, double burnChance, float burnDamage,
                        Breath breath, double growth, double yield, double rareChance, int height) {
        static Stats of(JsonObject o, int defaultHeight) {
            double min = -100, max = 100;
            if (o.has("biome_temperature") && o.get("biome_temperature").isJsonArray()) {
                JsonArray a = o.getAsJsonArray("biome_temperature");
                if (a.size() == 2) {
                    min = a.get(0).getAsDouble();
                    max = a.get(1).getAsDouble();
                }
            }
            String effect = JsonFile.string(o, "effect", "");
            ResourceLocation effectId = effect.isEmpty() ? null
                    : effect.contains(":") ? ResourceLocation.tryParse(effect) : NekoroVitals.id(effect);
            return new Stats(mode(JsonFile.string(o, "mode", "on")),
                    Math.max(0, Math.min(1, JsonFile.number(o, "seed_chance", 0))), min, max,
                    Math.max(0, JsonFile.integer(o, "hunger", 3)),
                    (float) Math.max(0, JsonFile.number(o, "saturation", 0.4)),
                    (float) Math.max(0.05, JsonFile.number(o, "eat_seconds", 1.6)),
                    JsonFile.integer(o, "thirst", 0), effectId,
                    Math.max(0, JsonFile.integer(o, "effect_seconds", 0)),
                    Math.max(1, JsonFile.integer(o, "effect_level", 1)),
                    (float) Math.max(0, JsonFile.number(o, "heal", 0)),
                    Math.max(0, JsonFile.integer(o, "speed_seconds", 0)),
                    Math.max(0, Math.min(1, JsonFile.number(o, "burn_chance", 0))),
                    (float) Math.max(0, JsonFile.number(o, "burn_damage", 1)),
                    breath(JsonFile.string(o, "breath", "none")),
                    Math.max(0, JsonFile.number(o, "growth", 1)),
                    Math.max(0, JsonFile.number(o, "yield", 1)),
                    Math.max(0, JsonFile.number(o, "rare_chance", 1)),
                    Math.max(1, JsonFile.integer(o, "height", defaultHeight)));
        }

        private static Mode mode(String s) {
            return switch (s.toLowerCase(java.util.Locale.ROOT)) {
                case "off" -> Mode.OFF;
                case "no_drops" -> Mode.NO_DROPS;
                default -> Mode.ON;
            };
        }

        private static Breath breath(String s) {
            return switch (s.toLowerCase(java.util.Locale.ROOT)) {
                case "flame" -> Breath.FLAME;
                case "frost" -> Breath.FROST;
                default -> Breath.NONE;
            };
        }
    }

    private static volatile CropsConfig current;

    public final int growthTicks;
    public final int stakeHeight;
    private final List<Food> foods = new ArrayList<>();

    /** A food of another mod with the effects of a plant. */
    private record Food(ItemMatch items, Stats stats) { }
    /** Chance of 1 in this many, by rare level (Plant.RARE order). */
    private final int[] rareOneIn = new int[Plant.RARE.length];
    private final Map<String, Stats> stats = new HashMap<>();

    private CropsConfig(JsonObject root, JsonObject defaults) {
        growthTicks = Math.max(1, JsonFile.integer(root, "growth_ticks", JsonFile.integer(defaults, "growth_ticks", 6)));
        JsonObject rare = JsonFile.obj(root, "rare");
        JsonObject rareDefaults = JsonFile.obj(defaults, "rare");
        for (int i = 0; i < Plant.RARE.length; i++) {
            rareOneIn[i] = Math.max(0, JsonFile.integer(rare, Plant.RARE[i], JsonFile.integer(rareDefaults, Plant.RARE[i], 0)));
        }
        JsonObject plants = JsonFile.obj(root, "plants");
        JsonObject plantDefaults = JsonFile.obj(defaults, "plants");
        Map<String, JsonObject> plantJson = new HashMap<>();
        for (Plant plant : Plant.ALL) {
            // the plant's own defaults, with the file's keys on top
            JsonObject merged = JsonFile.obj(plantDefaults, plant.name).deepCopy();
            JsonObject own = JsonFile.obj(plants, plant.name);
            for (String key : own.keySet()) merged.add(key, own.get(key));
            plantJson.put(plant.name, merged);
            stats.put(plant.name, Stats.of(merged, plant.maxHeight));
        }
        int tallest = 1;
        for (Stats st : stats.values()) tallest = Math.max(tallest, st.height());
        var stake = root.get("stake_height");
        stakeHeight = stake != null && stake.isJsonPrimitive() && stake.getAsJsonPrimitive().isNumber()
                ? Math.max(1, stake.getAsInt()) : tallest;
        JsonArray foodList = root.has("foods") && root.get("foods").isJsonArray() ? root.getAsJsonArray("foods")
                : defaults.getAsJsonArray("foods");
        for (var e : foodList) {
            if (!e.isJsonObject()) continue;
            JsonObject o = e.getAsJsonObject();
            JsonObject like = plantJson.get(JsonFile.string(o, "like", ""));
            JsonObject merged = like == null ? new JsonObject() : like.deepCopy();
            for (String key : o.keySet()) {
                if (!key.equals("items") && !key.equals("like")) merged.add(key, o.get(key));
            }
            foods.add(new Food(new ItemMatch(JsonFile.strings(o, "items")), Stats.of(merged, 1)));
        }
    }

    public static CropsConfig get() {
        CropsConfig c = current;
        if (c == null) {
            load();
            c = current;
        }
        return c;
    }

    public static void load() {
        JsonObject defaults = JsonFile.parseText(DEFAULTS);
        current = new CropsConfig(JsonFile.read(Platform.INSTANCE.configDir().resolve("Nekoro/Vitals/crops.json"),
                DEFAULTS), defaults);
    }

    public Stats stats(Plant plant) {
        return stats.get(plant.name);
    }

    /** The plant numbers that apply when this is eaten: one of this mod's fruits or a "foods" entry; or null. */
    public Stats eaten(ItemStack stack) {
        if (stack.getItem() instanceof CropFoodItem crop) return stats(crop.plant());
        for (Food f : foods) {
            if (f.items().matches(stack)) return f.stats();
        }
        return null;
    }

    /** Fruits of one ripe block: the plant's own, sometimes a rare one (with its seeds when that plant is "on"). */
    public List<ItemStack> harvest(Plant plant, RandomSource random) {
        Stats s = stats(plant);
        int count = (int) s.yield();
        if (random.nextDouble() < s.yield() - count) count++;
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Plant rare = rollRare(plant, s, random);
            if (rare == null) {
                out.add(new ItemStack(plant.fruit()));
                continue;
            }
            out.add(new ItemStack(rare.fruit()));
            if (stats(rare).mode() == Mode.ON) out.add(new ItemStack(rare.seeds()));
        }
        return out;
    }

    /** A rare plant of the crop by chance (never the plant itself), or null. */
    private Plant rollRare(Plant plant, Stats s, RandomSource random) {
        if (s.rareChance() <= 0) return null;
        for (int level = Plant.RARE.length - 1; level >= 0; level--) {
            if (level == plant.rare || rareOneIn[level] <= 0) continue;
            if (random.nextDouble() * rareOneIn[level] < s.rareChance()) return plant.rarePlant(level);
        }
        return null;
    }

    /** Thirst entries for the fruits, put before thirst.json's own list. */
    public List<ThirstConfig.Drink> drinks() {
        List<ThirstConfig.Drink> list = new ArrayList<>();
        for (Plant plant : Plant.ALL) {
            Stats s = stats(plant);
            list.add(new ThirstConfig.Drink(match(plant), s.thirst()));
        }
        for (Food f : foods) list.add(new ThirstConfig.Drink(f.items(), f.stats().thirst()));
        return list;
    }

    /** Warming and cooling of the fruits, put before temperature.json's own list. */
    public List<TemperatureConfig.Meal> meals() {
        List<TemperatureConfig.Meal> list = new ArrayList<>();
        for (Plant plant : Plant.ALL) {
            Stats s = stats(plant);
            if (s.effect() != null && s.effectSeconds() > 0) {
                list.add(new TemperatureConfig.Meal(match(plant), s.effect(), s.effectSeconds(), s.effectLevel()));
            }
        }
        for (Food f : foods) {
            Stats s = f.stats();
            if (s.effect() != null && s.effectSeconds() > 0) {
                list.add(new TemperatureConfig.Meal(f.items(), s.effect(), s.effectSeconds(), s.effectLevel()));
            }
        }
        return list;
    }

    private static ItemMatch match(Plant plant) {
        return new ItemMatch(List.of(NekoroVitals.MOD_ID + ":" + plant.name));
    }
}
