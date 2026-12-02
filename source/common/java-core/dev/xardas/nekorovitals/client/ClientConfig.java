package dev.xardas.nekorovitals.client;

import com.google.gson.JsonObject;

import dev.xardas.nekorovitals.JsonFile;
import dev.xardas.nekorovitals.Platform;

/** Client settings from config/Nekoro/Vitals/client.json, read again on every world join. */
public final class ClientConfig {
    private static final String DEFAULTS = """
            {
              // When food tooltips show what eating the food does to your food variety ("Variety +"):
              // "shift" (while Shift is held), "always" or "never".
              "variety_line": "shift",

              // When food tooltips show the hunger and saturation the food gives now: "shift", "always" or "never".
              "food_values": "shift",

              // The hidden variety value of a food: "advanced" (only with advanced tooltips, F3 + H), "always" or
              // "never".
              "food_value": "advanced",

              // When drink tooltips show how much thirst they quench: "shift", "always" or "never".
              "thirst_line": "shift",

              // Blue or orange screen edges while it is too cold or too hot.
              "temperature_edges": true,

              // Numbers for testing next to the bars: saturation and how close the next lost hunger and thirst
              // point is (100 % = lost now), and the exact temperature level.
              "debug": false
            }
            """;

    public enum Show { SHIFT, ALWAYS, NEVER }

    private static ClientConfig current;

    public final Show varietyLine;
    public final Show foodValues;
    public final Show thirstLine;
    public final Show foodValue;
    public final boolean temperatureEdges;
    public final boolean debug;

    private ClientConfig(JsonObject root) {
        varietyLine = show(JsonFile.string(root, "variety_line", "shift"));
        foodValues = show(JsonFile.string(root, "food_values", "shift"));
        thirstLine = show(JsonFile.string(root, "thirst_line", "shift"));
        String value = JsonFile.string(root, "food_value", "advanced");
        foodValue = value.equals("always") ? Show.ALWAYS : value.equals("never") ? Show.NEVER : Show.SHIFT;
        temperatureEdges = JsonFile.bool(root, "temperature_edges", true);
        debug = JsonFile.bool(root, "debug", false);
    }

    private static Show show(String value) {
        return switch (value.toLowerCase(java.util.Locale.ROOT)) {
            case "always" -> Show.ALWAYS;
            case "never" -> Show.NEVER;
            default -> Show.SHIFT;
        };
    }

    public static ClientConfig get() {
        if (current == null) {
            current = new ClientConfig(JsonFile.read(Platform.INSTANCE.configDir().resolve("Nekoro/Vitals/client.json"),
                    DEFAULTS));
        }
        return current;
    }

    /** The file is read again the next time it is needed. */
    public static void reload() {
        current = null;
    }
}
