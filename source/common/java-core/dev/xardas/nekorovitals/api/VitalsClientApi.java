package dev.xardas.nekorovitals.api;

import dev.xardas.nekorovitals.client.ClientDiet;

/**
 * Client side only: what other Nekoro mods (the settings screen of Nekoro Quality of Life) may switch, through
 * reflection. Keep the names stable.
 */
public final class VitalsClientApi {
    private VitalsClientApi() { }

    /** Whether the food frames in inventories are on. */
    public static boolean foodFrames() {
        return ClientDiet.frames();
    }

    public static void setFoodFrames(boolean on) {
        ClientDiet.setFrames(on);
    }
}
