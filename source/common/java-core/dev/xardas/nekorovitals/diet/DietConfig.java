package dev.xardas.nekorovitals.diet;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.xardas.nekorovitals.JsonFile;
import dev.xardas.nekorovitals.NekoroVitals;
import dev.xardas.nekorovitals.Platform;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;

/** Settings from config/Nekoro/Vitals/variety.json (food variety). Each load builds a new snapshot; code reads {@link #get()}. */
public final class DietConfig {
    private static final String DEFAULTS = """
            {
              // Food variety. The mod remembers the last meals. The variety score (0 to 100) comes from the average
              // value of those meals and gives the effects of its tier; a food eaten many times fills less.
              "enabled": true,

              // A food is worth as much as the number of different basic ingredients in it (worked out from the
              // recipes of all mods: bread = 1, a sandwich with three ingredients = 3), at most max_value.
              // target: the average meal value that gives a score of 100.
              "target": 2,
              "max_value": 6,
              // Values set by hand (item ids or #tags; the first match counts).
              "values": [
                { "items": ["nekorovitals:prismatic_tomato", "nekorovitals:prismatic_pepper"], "value": 25 },
                { "items": ["nekorovitals:legendary_tomato", "nekorovitals:legendary_pepper"], "value": 10 },
                { "items": ["nekorovitals:shiny_tomato", "nekorovitals:shiny_pepper"], "value": 5 }
              ],
              // Not counted as ingredients (containers, water). Tools that stay in the crafting grid never count.
              "not_ingredients": ["minecraft:bowl", "minecraft:glass_bottle", "minecraft:bucket", "minecraft:water_bucket", "minecraft:potion"],

              // Eating the same food this many times in a row makes it the favorite food (only one at a time): it
              // never loses value, and a diet of only it settles at favorite_score.
              // true: writes every food worth more than 1 to config/Nekoro/Vitals/food_values.txt after loading.
              "write_values": false,

              "favorite_after": 100,
              "favorite_score": 60,

              // How many of the last meals are remembered (1 to 256). A score of 100 needs this many different foods
              // in a row. The Vitals screen shows them in rows of 10, so a multiple of 10 fills its rows.
              "meals": 50,

              // A meal is worth 1, minus this much for each time the same food is already remembered: the 2nd time
              // 0.9, the 3rd 0.8 ... and nothing from the 11th time on.
              "repeat_loss": 0.1,

              // Hunger and saturation: full while the food is remembered at most this many times (this meal
              // included), then nutrition_loss less for each further time, down to min_nutrition (0 to 1).
              "full_nutrition_times": 3,
              "nutrition_loss": 0.15,
              "min_nutrition": 0.25,

              // How long eating takes (1 = normal). Foods that raise the variety a lot, or are new, are eaten
              // faster; foods that lower it take longer, the more points they cost, up to eat_time_max.
              "eat_time_best": 0.75,
              "eat_time_per_lost_point": 1.5,
              "eat_time_max": 2.5,

              // Empty meals added on death. They count as the worst meals, so dying never makes the variety better.
              "death_penalty_meals": 8,

              // Foods left out of the variety: they are not counted and always fill fully. Item ids or #tags,
              // e.g. ["minecraft:golden_apple", "#c:foods/candy"].
              "ignored_foods": [],
              // When not empty, only these foods count and every other food is left out. Item ids or #tags.
              "only_foods": [],

              // Tiers, from this score up; the highest matching tier counts.
              // attributes: "amount" is added to the attribute; with "operation": "add_multiplied_base" it is a part
              // of the base value instead (-0.05 = 5 % less). 2 max health = 1 heart.
              // hunger: how fast hunger drains (1 = normal).
              "tiers": [
                {
                  "name": "poor",
                  "from": 0,
                  "attributes": [
                    { "id": "minecraft:generic.max_health", "amount": -2 },
                    { "id": "minecraft:generic.movement_speed", "amount": -0.05, "operation": "add_multiplied_base" }
                  ],
                  "hunger": 1.1
                },
                { "name": "plain", "from": 30 },
                { "name": "good", "from": 60, "hunger": 0.9 },
                {
                  "name": "great",
                  "from": 75,
                  "attributes": [ { "id": "minecraft:generic.max_health", "amount": 2 } ],
                  "hunger": 0.9
                },
                {
                  "name": "excellent",
                  "from": 90,
                  "attributes": [
                    { "id": "minecraft:generic.max_health", "amount": 4 },
                    { "id": "minecraft:generic.movement_speed", "amount": 0.05, "operation": "add_multiplied_base" }
                  ],
                  "hunger": 0.8
                },
                {
                  "name": "perfect",
                  "from": 100,
                  "attributes": [
                    { "id": "minecraft:generic.max_health", "amount": 8 },
                    { "id": "minecraft:generic.movement_speed", "amount": 0.05, "operation": "add_multiplied_base" }
                  ],
                  "hunger": 0.5
                }
              ]
            }
            """;

    public record Bonus(ResourceLocation attribute, double amount, AttributeModifier.Operation operation) { }

    public record Value(dev.xardas.nekorovitals.ItemMatch items, double value) { }

    public record Tier(String name, int from, List<Bonus> attributes, double hunger) { }

    private static volatile DietConfig current = new DietConfig(new JsonObject());

    public final boolean enabled;
    public final double target;
    public final int maxValue;
    public final List<Value> values;
    public final dev.xardas.nekorovitals.ItemMatch notIngredients;
    public final int favoriteAfter;
    public final boolean writeValues;
    public final double favoriteScore;
    public final int meals;
    public final double repeatLoss;
    public final int fullNutritionTimes;
    public final double nutritionLoss;
    public final double minNutrition;
    public final int deathPenaltyMeals;
    public final double eatTimeBest;
    public final double eatTimePerLostPoint;
    public final double eatTimeMax;
    /** ignored_foods and only_foods. */
    public final FoodFilter filter;
    /** Sorted by {@link Tier#from()}, lowest first; never empty. */
    public final List<Tier> tiers;

    private DietConfig(JsonObject root) {
        enabled = JsonFile.bool(root, "enabled", true);
        target = Math.max(0.1, JsonFile.number(root, "target", 2));
        maxValue = Math.max(1, JsonFile.integer(root, "max_value", 6));
        List<Value> valueList = new ArrayList<>();
        if (root.has("values") && root.get("values").isJsonArray()) {
            for (JsonElement e : root.getAsJsonArray("values")) {
                if (!e.isJsonObject()) continue;
                JsonObject o = e.getAsJsonObject();
                valueList.add(new Value(new dev.xardas.nekorovitals.ItemMatch(JsonFile.strings(o, "items")),
                        Math.max(0, JsonFile.number(o, "value", 1))));
            }
        }
        values = List.copyOf(valueList);
        notIngredients = new dev.xardas.nekorovitals.ItemMatch(root.has("not_ingredients")
                ? JsonFile.strings(root, "not_ingredients")
                : List.of("minecraft:bowl", "minecraft:glass_bottle", "minecraft:bucket", "minecraft:water_bucket", "minecraft:potion"));
        favoriteAfter = Math.max(2, JsonFile.integer(root, "favorite_after", 100));
        writeValues = JsonFile.bool(root, "write_values", false);
        favoriteScore = Math.max(0, Math.min(100, JsonFile.number(root, "favorite_score", 60)));
        meals = Math.max(1, Math.min(256, JsonFile.integer(root, "meals", 50)));
        repeatLoss = Math.max(0, Math.min(1, JsonFile.number(root, "repeat_loss", 0.1)));
        fullNutritionTimes = Math.max(1, Math.min(256, JsonFile.integer(root, "full_nutrition_times", 3)));
        nutritionLoss = Math.max(0, Math.min(1, JsonFile.number(root, "nutrition_loss", 0.15)));
        minNutrition = Math.max(0, Math.min(1, JsonFile.number(root, "min_nutrition", 0.25)));
        eatTimeBest = Math.max(0.1, Math.min(10, JsonFile.number(root, "eat_time_best", 0.75)));
        eatTimePerLostPoint = Math.max(0, Math.min(10, JsonFile.number(root, "eat_time_per_lost_point", 1.5)));
        eatTimeMax = Math.max(0.1, Math.min(10, JsonFile.number(root, "eat_time_max", 2.5)));
        deathPenaltyMeals = Math.max(0, Math.min(256, JsonFile.integer(root, "death_penalty_meals", 8)));
        filter = new FoodFilter(JsonFile.strings(root, "ignored_foods"), JsonFile.strings(root, "only_foods"));
        List<Tier> list = new ArrayList<>();
        if (root.has("tiers") && root.get("tiers").isJsonArray()) {
            for (JsonElement e : root.getAsJsonArray("tiers")) {
                if (e.isJsonObject()) list.add(tier(e.getAsJsonObject()));
            }
        }
        if (list.isEmpty()) list.add(new Tier("plain", 0, List.of(), 1));
        list.sort((a, b) -> Integer.compare(a.from(), b.from()));
        tiers = List.copyOf(list);
    }

    private static Tier tier(JsonObject o) {
        List<Bonus> bonuses = new ArrayList<>();
        if (o.has("attributes") && o.get("attributes").isJsonArray()) {
            for (JsonElement e : o.getAsJsonArray("attributes")) {
                if (!e.isJsonObject()) continue;
                JsonObject b = e.getAsJsonObject();
                ResourceLocation id = ResourceLocation.tryParse(JsonFile.string(b, "id", ""));
                if (id == null || BuiltInRegistries.ATTRIBUTE.getHolder(id).isEmpty()) {
                    NekoroVitals.LOGGER.warn("Variety tier: unknown attribute \"{}\"", JsonFile.string(b, "id", ""));
                    continue;
                }
                AttributeModifier.Operation operation = switch (JsonFile.string(b, "operation", "add_value")) {
                    case "add_multiplied_base" -> AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
                    case "add_multiplied_total" -> AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
                    default -> AttributeModifier.Operation.ADD_VALUE;
                };
                bonuses.add(new Bonus(id, JsonFile.number(b, "amount", 0), operation));
            }
        }
        return new Tier(JsonFile.string(o, "name", "tier"), JsonFile.integer(o, "from", 0), List.copyOf(bonuses),
                Math.max(0, JsonFile.number(o, "hunger", 1)));
    }

    public static DietConfig get() {
        return current;
    }

    public static void load() {
        current = new DietConfig(JsonFile.read(Platform.INSTANCE.configDir().resolve("Nekoro/Vitals/variety.json"), DEFAULTS));
    }

    public boolean ignored(ItemStack stack) {
        return filter.ignored(stack);
    }

    /** For food blocks, which have no item stack: their item id, or the block id. */
    public boolean ignoredId(String id) {
        return filter.ignoredId(id);
    }

    /** The tier for a score from 0 to 100. */
    public Tier tier(double score) {
        Tier found = tiers.get(0);
        for (Tier t : tiers) {
            if (score + 1e-6 >= t.from()) found = t;
        }
        return found;
    }
}
