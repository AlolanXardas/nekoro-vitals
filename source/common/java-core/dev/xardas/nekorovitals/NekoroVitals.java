package dev.xardas.nekorovitals;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

/** Shared names; the entry points are NekoroVitalsNeoForge and NekoroVitalsFabric. */
public final class NekoroVitals {
    public static final String MOD_ID = "nekorovitals";
    public static final Logger LOGGER = LogUtils.getLogger();

    private NekoroVitals() { }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
