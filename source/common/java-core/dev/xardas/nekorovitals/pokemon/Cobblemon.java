package dev.xardas.nekorovitals.pokemon;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import dev.xardas.nekorovitals.NekoroVitals;
import net.minecraft.world.entity.Entity;

/**
 * Reads Pokemon entities of Cobblemon through reflection, so the mod needs no Cobblemon jar to build and runs
 * without Cobblemon (then this part is off). Only Cobblemon's own method names are used, which are the same on
 * every loader.
 */
public final class Cobblemon {
    private static boolean tried;
    private static Class<? extends Entity> entityClass;
    private static Method getPokemon, getTethering, getLevel, getTypes, isWild, getOwnerUUID, typeName;

    private Cobblemon() { }

    /** What the mod needs to know about one Pokemon. */
    public record Info(Entity entity, int level, List<String> types, boolean wild, UUID owner, boolean tethered) { }

    @SuppressWarnings("unchecked")
    private static synchronized boolean init() {
        if (tried) return entityClass != null;
        tried = true;
        try {
            ClassLoader loader = Cobblemon.class.getClassLoader();
            Class<?> entity = Class.forName("com.cobblemon.mod.common.entity.pokemon.PokemonEntity", false, loader);
            Class<?> pokemon = Class.forName("com.cobblemon.mod.common.pokemon.Pokemon", false, loader);
            Class<?> type = Class.forName("com.cobblemon.mod.common.api.types.ElementalType", false, loader);
            getPokemon = entity.getMethod("getPokemon");
            getTethering = entity.getMethod("getTethering");
            getLevel = pokemon.getMethod("getLevel");
            getTypes = pokemon.getMethod("getTypes");
            isWild = pokemon.getMethod("isWild");
            getOwnerUUID = pokemon.getMethod("getOwnerUUID");
            typeName = type.getMethod("getName");
            entityClass = (Class<? extends Entity>) entity;
            NekoroVitals.LOGGER.info("Cobblemon found: Pokemon type effects are on");
        } catch (ClassNotFoundException e) {
            entityClass = null;
        } catch (Throwable t) {
            NekoroVitals.LOGGER.warn("Cobblemon found, but its Pokemon could not be read; Pokemon type effects are off", t);
            entityClass = null;
        }
        return entityClass != null;
    }

    public static boolean available() {
        return init();
    }

    /** The Pokemon entity class, or null without Cobblemon. */
    public static Class<? extends Entity> entityClass() {
        return init() ? entityClass : null;
    }

    public static boolean isPokemon(Entity entity) {
        return init() && entityClass.isInstance(entity);
    }

    /** Null when the entity is no Pokemon or cannot be read. */
    public static Info info(Entity entity) {
        if (!isPokemon(entity)) return null;
        try {
            Object pokemon = getPokemon.invoke(entity);
            if (pokemon == null) return null;
            List<String> types = new ArrayList<>(2);
            for (Object t : (Iterable<?>) getTypes.invoke(pokemon)) {
                types.add(((String) typeName.invoke(t)).toLowerCase(Locale.ROOT));
            }
            return new Info(entity, (Integer) getLevel.invoke(pokemon), types, (Boolean) isWild.invoke(pokemon),
                    (UUID) getOwnerUUID.invoke(pokemon), getTethering.invoke(entity) != null);
        } catch (Throwable t) {
            return null;
        }
    }
}
