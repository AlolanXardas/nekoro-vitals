package dev.xardas.nekorovitals.api;

import net.minecraft.server.level.ServerPlayer;

import dev.xardas.nekorovitals.diet.DietHolder;

/** For other mods (Nekoro RPG's XP bonus, read through reflection); keep it stable. */
public final class VitalsApi {
    private VitalsApi() { }

    /** The player's food variety tier ("poor", "plain", "good", "great", "excellent", "perfect" by default), "" when off. */
    public static String varietyTier(ServerPlayer player) {
        return ((DietHolder) player).nekorovitals$diet().tierName();
    }
}
