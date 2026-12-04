package dev.xardas.nekorovitals.thirst;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.xardas.nekorovitals.ItemMatch;
import dev.xardas.nekorovitals.JsonFile;
import dev.xardas.nekorovitals.Platform;
import net.minecraft.world.item.ItemStack;

/** Settings from config/Nekoro/Vitals/thirst.json. */
public final class ThirstConfig {
    private static final String DEFAULTS = """
            {
              // Thirst: 20 points, shown as 10 drops above the hunger bar. It drains with the same actions as hunger
              // (running, jumping, healing...), faster in heat.
              "enabled": true,

              // Exhaustion (the hidden value that drains hunger) for one thirst point. Hunger uses 4 and has
              // saturation on top, so 10 drains thirst slowly.
              "exhaustion_per_point": 10,

              // Thirst exhaustion for every block a player breaks (mining, chopping, digging; not grass or flowers):
              // 0.2 with exhaustion_per_point 10 = one point per 50 blocks. 0 = only the normal hunger drain.
              "per_block_broken": 0.2,

              // Each meal takes this part of its hunger value from thirst (washing the food down): 0.25 means a bread
              // (5 hunger) takes about 1 point. Drinks below take nothing.
              "meal_cost": 0.25,

              // Drinking water: Shift + right click on water with an empty hand. Points per sip.
              "water_sip": 1,

              // Damage at 0 thirst, like starving: every 4 seconds; on Easy down to 5 hearts, on Normal to half a heart.
              "damage": 1,

              // Drinks and foods that quench thirst, in points (2 = one drop). The first entry that matches counts.
              // Item ids or #tags. Tomatoes and peppers (also from other mods) are set
              // in crops.json.
              "drinks": [
                { "items": ["minecraft:ominous_bottle"], "thirst": 2 },
                { "items": ["minecraft:potion"], "thirst": 6 },
                { "items": ["minecraft:milk_bucket", "#c:drinks/milk"], "thirst": 8 },
                { "items": ["minecraft:honey_bottle"], "thirst": 4 },
                { "items": ["#c:drinks"], "thirst": 6 },
                { "items": ["#c:foods/soup", "minecraft:mushroom_stew", "minecraft:rabbit_stew", "minecraft:beetroot_soup", "minecraft:suspicious_stew"], "thirst": 4 },
                { "items": ["minecraft:melon_slice"], "thirst": 2 },
                { "items": ["#c:foods/fruit", "minecraft:sweet_berries", "minecraft:glow_berries"], "thirst": 1 }
              ]
            }
            """;

    public record Drink(ItemMatch items, int thirst) { }

    private static volatile ThirstConfig current = new ThirstConfig(new JsonObject());

    public final boolean enabled;
    public final double exhaustionPerPoint;
    public final double mealCost;
    public final double perBlockBroken;
    public final int waterSip;
    public final float damage;
    public final List<Drink> drinks;

    private ThirstConfig(JsonObject root) {
        enabled = JsonFile.bool(root, "enabled", true);
        exhaustionPerPoint = Math.max(0.1, JsonFile.number(root, "exhaustion_per_point", 10));
        mealCost = Math.max(0, JsonFile.number(root, "meal_cost", 0.25));
        perBlockBroken = Math.max(0, JsonFile.number(root, "per_block_broken", 0.2));
        waterSip = Math.max(0, Math.min(20, JsonFile.integer(root, "water_sip", 1)));
        damage = (float) Math.max(0, JsonFile.number(root, "damage", 1));
        List<Drink> all = new ArrayList<>(dev.xardas.nekorovitals.crops.CropsConfig.get().drinks());
        all.addAll(parseDrinks(root));
        drinks = List.copyOf(all);
    }

    static List<Drink> parseDrinks(JsonObject root) {
        List<Drink> list = new ArrayList<>();
        if (root.has("drinks") && root.get("drinks").isJsonArray()) {
            for (JsonElement e : root.getAsJsonArray("drinks")) {
                if (!e.isJsonObject()) continue;
                JsonObject o = e.getAsJsonObject();
                list.add(new Drink(new ItemMatch(JsonFile.strings(o, "items")), JsonFile.integer(o, "thirst", 0)));
            }
        }
        return List.copyOf(list);
    }

    public static ThirstConfig get() {
        return current;
    }

    public static void load() {
        current = new ThirstConfig(JsonFile.read(Platform.INSTANCE.configDir().resolve("Nekoro/Vitals/thirst.json"), DEFAULTS));
    }

    /** Thirst points this item gives when drunk or eaten, or null when it is not a drink. */
    public static Integer drink(List<Drink> drinks, ItemStack stack) {
        for (Drink d : drinks) {
            if (d.items().matches(stack)) return d.thirst();
        }
        return null;
    }
}
