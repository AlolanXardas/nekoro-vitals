package dev.xardas.nekorovitals.pokemon;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.xardas.nekorovitals.JsonFile;
import dev.xardas.nekorovitals.NekoroVitals;
import dev.xardas.nekorovitals.Platform;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/** Settings from config/Nekoro/Vitals/pokemon.json: what each Pokemon type does. */
public final class TypesConfig {
    private static final String DEFAULTS = """
            {
              // Effects of Pokemon types (needs Cobblemon). A Pokemon with two types does both.
              "enabled": true,

              // Heat and cold around fire and ice Pokemon reach this many blocks.
              "temperature_range": 3,
              // Several Pokemon: false = the strongest heat and the strongest cold count, true = they add up.
              "sum_same": false,
              // A wild Pokemon affects a player it fights (the player hit it or it hit the player; Pokemon battles do
              // not count) for this many seconds after the last hit, within fight_range blocks.
              "fight_seconds": 10,
              "fight_range": 8,
              // A sent-out Pokemon helps its trainer within this many blocks (it follows the trainer anyway).
              "own_range": 64,

              // Each type can have:
              //   "temperature": heat (+) or cold (-) around the Pokemon at level 1, and "temperature_at_100" at
              //       level 100, in temperature levels. A wild Pokemon is a normal heat or cold source; a player's
              //       Pokemon never makes it worse for anyone, it only moves the temperature toward moderate.
              //   "own": what the trainer gets while the Pokemon is sent out (not from a pasture):
              //       "effects": [{ "id": effect, "level": 1, "in_water": only in water, "enabled": true }]
              //       "attributes": [{ "id": attribute, "amount": x, "operation": "add_value", "enabled": true }]
              //       "cooling" / "warming": temperature levels toward moderate
              //       "thirst_per_minute": thirst points given back
              //       "burning_speed": fire goes out this many times faster
              //       "glowing_range": hostile mobs within this many blocks glow
              //   "wild": what a wild Pokemon does to a player it fights: "effects" as above.
              "types": {
                "fire": {
                  "temperature": 2, "temperature_at_100": 6,
                  "own": { "burning_speed": 2 }
                },
                "ice": {
                  "temperature": -2, "temperature_at_100": -6
                },
                "water": {
                  "own": {
                    "cooling": 2,
                    "thirst_per_minute": 3,
                    "effects": [ { "id": "minecraft:dolphins_grace", "in_water": true, "enabled": false } ],
                    "attributes": [ { "id": "minecraft:generic.oxygen_bonus", "amount": 1, "enabled": false } ]
                  }
                },
                "ground": { "own": { "effects": [ { "id": "minecraft:haste" } ] } },
                "rock": { "own": { "effects": [ { "id": "minecraft:haste" } ] } },
                "steel": { "own": { "effects": [ { "id": "minecraft:haste" } ] } },
                "psychic": {
                  "own": { "glowing_range": 16 },
                  "wild": { "effects": [ { "id": "minecraft:nausea" } ] }
                },
                "dark": {
                  "own": { "effects": [ { "id": "minecraft:night_vision" } ] },
                  "wild": { "effects": [ { "id": "minecraft:blindness" } ] }
                },
                "ghost": { "wild": { "effects": [ { "id": "minecraft:darkness" } ] } },
                "poison": { "wild": { "effects": [ { "id": "minecraft:poison" } ] } },
                "fairy": {
                  "own": { "effects": [ { "id": "minecraft:regeneration" } ] },
                  "wild": { "effects": [ { "id": "minecraft:weakness" } ] }
                }
              }
            }
            """;

    public record EffectEntry(Holder<MobEffect> effect, int amplifier, boolean inWater) { }

    public record AttributeEntry(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) { }

    public record Own(List<EffectEntry> effects, List<AttributeEntry> attributes, int cooling, int warming,
                      double thirstPerMinute, double burningSpeed, int glowingRange) {
        static final Own NONE = new Own(List.of(), List.of(), 0, 0, 0, 1, 0);
    }

    public record TypeRules(int temperature, int temperatureAt100, Own own, List<EffectEntry> wild) {
        /** Heat (+) or cold (-) of a Pokemon of this level. */
        public int temperature(int level) {
            if (temperature == 0 && temperatureAt100 == 0) return 0;
            double t = Math.max(0, Math.min(1, (level - 1) / 99.0));
            return (int) Math.round(temperature + (temperatureAt100 - temperature) * t);
        }
    }

    private static volatile TypesConfig current = new TypesConfig(new JsonObject());

    public final boolean enabled;
    public final int temperatureRange;
    public final boolean sumSame;
    public final int fightSeconds;
    public final int fightRange;
    public final int ownRange;
    public final Map<String, TypeRules> types;

    private TypesConfig(JsonObject root) {
        enabled = JsonFile.bool(root, "enabled", true);
        temperatureRange = Math.max(0, Math.min(16, JsonFile.integer(root, "temperature_range", 3)));
        sumSame = JsonFile.bool(root, "sum_same", false);
        fightSeconds = Math.max(1, JsonFile.integer(root, "fight_seconds", 10));
        fightRange = Math.max(1, Math.min(64, JsonFile.integer(root, "fight_range", 8)));
        ownRange = Math.max(1, Math.min(128, JsonFile.integer(root, "own_range", 64)));
        Map<String, TypeRules> map = new HashMap<>();
        JsonObject typesJson = JsonFile.obj(root, "types");
        for (String name : typesJson.keySet()) {
            if (!typesJson.get(name).isJsonObject()) continue;
            JsonObject t = typesJson.getAsJsonObject(name);
            JsonObject own = JsonFile.obj(t, "own");
            Own ownRules = new Own(effects(own), attributes(own), JsonFile.integer(own, "cooling", 0),
                    JsonFile.integer(own, "warming", 0), JsonFile.number(own, "thirst_per_minute", 0),
                    Math.max(1, JsonFile.number(own, "burning_speed", 1)), JsonFile.integer(own, "glowing_range", 0));
            map.put(name.toLowerCase(Locale.ROOT), new TypeRules(JsonFile.integer(t, "temperature", 0),
                    JsonFile.integer(t, "temperature_at_100", JsonFile.integer(t, "temperature", 0)), ownRules,
                    effects(JsonFile.obj(t, "wild"))));
        }
        types = Map.copyOf(map);
    }

    private static List<JsonObject> list(JsonObject o, String key) {
        List<JsonObject> out = new ArrayList<>();
        if (o.has(key) && o.get(key).isJsonArray()) {
            for (JsonElement e : o.getAsJsonArray(key)) {
                if (e.isJsonObject() && JsonFile.bool(e.getAsJsonObject(), "enabled", true)) out.add(e.getAsJsonObject());
            }
        }
        return out;
    }

    private static List<EffectEntry> effects(JsonObject o) {
        List<EffectEntry> out = new ArrayList<>();
        for (JsonObject e : list(o, "effects")) {
            String id = JsonFile.string(e, "id", "");
            ResourceLocation key = ResourceLocation.tryParse(id);
            var holder = key == null ? java.util.Optional.<Holder.Reference<MobEffect>>empty() : BuiltInRegistries.MOB_EFFECT.getHolder(key);
            if (holder.isEmpty()) {
                NekoroVitals.LOGGER.warn("pokemon.json: unknown effect \"{}\"", id);
                continue;
            }
            out.add(new EffectEntry(holder.get(), Math.max(0, JsonFile.integer(e, "level", 1) - 1),
                    JsonFile.bool(e, "in_water", false)));
        }
        return List.copyOf(out);
    }

    private static List<AttributeEntry> attributes(JsonObject o) {
        List<AttributeEntry> out = new ArrayList<>();
        for (JsonObject a : list(o, "attributes")) {
            String id = JsonFile.string(a, "id", "");
            ResourceLocation key = ResourceLocation.tryParse(id);
            var holder = key == null ? java.util.Optional.<Holder.Reference<Attribute>>empty() : BuiltInRegistries.ATTRIBUTE.getHolder(key);
            if (holder.isEmpty()) {
                NekoroVitals.LOGGER.warn("pokemon.json: unknown attribute \"{}\"", id);
                continue;
            }
            AttributeModifier.Operation operation = switch (JsonFile.string(a, "operation", "add_value")) {
                case "add_multiplied_base" -> AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
                case "add_multiplied_total" -> AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
                default -> AttributeModifier.Operation.ADD_VALUE;
            };
            out.add(new AttributeEntry(holder.get(), JsonFile.number(a, "amount", 0), operation));
        }
        return List.copyOf(out);
    }

    public static TypesConfig get() {
        return current;
    }

    public static void load() {
        current = new TypesConfig(JsonFile.read(Platform.INSTANCE.configDir().resolve("Nekoro/Vitals/pokemon.json"), DEFAULTS));
    }

    public TypeRules type(String name) {
        return types.get(name);
    }
}
