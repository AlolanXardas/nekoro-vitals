package dev.xardas.nekorovitals.diet;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.xardas.nekorovitals.NekoroVitals;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * The value of every food: how many different basic ingredients it is made of, found by following the recipes of
 * all mods back to items that no recipe makes. Worked out once after the server's recipes load (again after a
 * reload), on the server only; the client gets the result with the diet data.
 */
public final class FoodValues {
    /** Options of one ingredient looked at (a tag can hold many items; the simplest counts). */
    private static final int MAX_OPTIONS = 8;

    private static volatile Map<String, Double> values = Map.of();
    private static volatile int generation = 1;
    private static int builtFor = 0;

    private FoodValues() { }

    /** After a config or data pack reload: worked out again on the next server tick. */
    public static void invalidate() {
        generation++;
    }

    /** Food id to value; foods not in it are worth 1. */
    public static Map<String, Double> current() {
        return values;
    }

    /** Raised each time the values are worked out again (the clients then get them again). */
    public static int version() {
        return builtFor;
    }

    /** Works the values out when they are missing or old; cheap otherwise. */
    public static synchronized void ensure(MinecraftServer server) {
        if (builtFor == generation) return;
        builtFor = generation;
        long start = System.nanoTime();
        try {
            values = Map.copyOf(new Builder(server, DietConfig.get()).build());
            StringBuilder top = new StringBuilder();
            values.entrySet().stream().sorted((a, b) -> Double.compare(b.getValue(), a.getValue())).limit(8)
                    .forEach(e -> top.append(' ').append(e.getKey()).append('=').append(e.getValue()));
            NekoroVitals.LOGGER.info("Food values worked out in {} ms; {} foods are worth more than 1, highest:{}",
                    (System.nanoTime() - start) / 1_000_000, values.size(), top);
            if (DietConfig.get().writeValues) write();
        } catch (Throwable t) {
            NekoroVitals.LOGGER.error("Could not work out the food values; every food is worth 1", t);
            values = Map.of();
        }
    }

    private static void write() {
        StringBuilder text = new StringBuilder("# Foods worth more than 1 (every other food is worth 1)").append(System.lineSeparator());
        values.entrySet().stream()
                .sorted((a, b) -> a.getValue().equals(b.getValue()) ? a.getKey().compareTo(b.getKey())
                        : Double.compare(b.getValue(), a.getValue()))
                .forEach(e -> text.append(e.getValue()).append("  ").append(e.getKey()).append(System.lineSeparator()));
        java.nio.file.Path file = dev.xardas.nekorovitals.Platform.INSTANCE.configDir().resolve("Nekoro/Vitals/food_values.txt");
        try {
            java.nio.file.Files.writeString(file, text.toString());
        } catch (java.io.IOException e) {
            NekoroVitals.LOGGER.warn("Could not write {}", file, e);
        }
    }

    private static final class Builder {
        private final DietConfig config;
        private final Map<Item, List<List<Ingredient>>> recipes = new HashMap<>();
        private final Map<Item, Set<Item>> leaves = new HashMap<>();
        private final Set<Item> visiting = new HashSet<>();

        Builder(MinecraftServer server, DietConfig config) {
            this.config = config;
            RegistryAccess access = server.registryAccess();
            for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
                try {
                    Recipe<?> recipe = holder.value();
                    ItemStack result = recipe.getResultItem(access);
                    if (result == null || result.isEmpty()) continue;
                    List<Ingredient> ingredients = new ArrayList<>();
                    for (Ingredient i : recipe.getIngredients()) {
                        if (!i.isEmpty()) ingredients.add(i);
                    }
                    if (ingredients.isEmpty()) continue;
                    recipes.computeIfAbsent(result.getItem(), k -> new ArrayList<>()).add(ingredients);
                } catch (Throwable ignored) {
                    // a recipe of some mod that cannot say what it makes without a crafting grid
                }
            }
        }

        Map<String, Double> build() {
            Map<String, Double> out = new HashMap<>();
            for (Item item : BuiltInRegistries.ITEM) {
                ItemStack stack = new ItemStack(item);
                boolean food = stack.get(DataComponents.FOOD) != null;
                boolean foodBlock = item instanceof net.minecraft.world.item.BlockItem block
                        && FoodBlocks.isFoodBlock(block.getBlock());
                if (!food && !foodBlock) continue;
                Double manual = manual(stack);
                double value = manual != null ? manual : Math.max(1, Math.min(config.maxValue, leaves(item).size()));
                if (value != 1) out.put(BuiltInRegistries.ITEM.getKey(item).toString(), value);
            }
            return out;
        }

        private Double manual(ItemStack stack) {
            for (DietConfig.Value v : config.values) {
                if (v.items().matches(stack)) return v.value();
            }
            return null;
        }

        /** Items that are not ingredients: containers and water from the config, and tools that stay in the grid. */
        private boolean skipped(Item item) {
            if (item == Items.AIR) return true;
            ItemStack stack = new ItemStack(item);
            if (config.notIngredients.matches(stack)) return true;
            if (stack.isDamageableItem()) return true;
            Item remainder = item.getCraftingRemainingItem();
            return remainder == item;
        }

        /**
         * The basic items this one is made of: the recipe with the fewest of them, each ingredient by its simplest
         * option, leaving out recipes that loop back to the item; itself when no recipe makes it.
         */
        private Set<Item> leaves(Item item) {
            Set<Item> known = leaves.get(item);
            if (known != null) return known;
            if (visiting.contains(item)) return Set.of(item);
            List<List<Ingredient>> options = recipes.get(item);
            if (options == null) {
                leaves.put(item, Set.of(item));
                return Set.of(item);
            }
            visiting.add(item);
            Set<Item> best = null;
            for (List<Ingredient> recipe : options) {
                Set<Item> union = new HashSet<>();
                for (Ingredient ingredient : recipe) {
                    Set<Item> simplest = null;
                    ItemStack[] stacks = ingredient.getItems();
                    for (int i = 0; i < Math.min(MAX_OPTIONS, stacks.length); i++) {
                        Item option = stacks[i].getItem();
                        if (skipped(option)) continue;
                        Set<Item> l = leaves(option);
                        if (simplest == null || l.size() < simplest.size()) simplest = l;
                    }
                    if (simplest != null) union.addAll(simplest);
                    if (union.size() > config.maxValue) break;
                }
                // a recipe that leads back to the item itself (a cake put back together from its slices) is a loop
                if (union.isEmpty() || union.contains(item)) continue;
                if (best == null || union.size() < best.size()) best = union;
            }
            visiting.remove(item);
            Set<Item> result = best == null ? Set.of(item) : best;
            // a loop (a block of the item made back into the item) counts the item itself at that point
            leaves.put(item, result);
            return result;
        }
    }
}
