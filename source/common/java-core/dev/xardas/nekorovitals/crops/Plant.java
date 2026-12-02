package dev.xardas.nekorovitals.crops;

import java.util.List;
import java.util.function.Supplier;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * One kind of tomato or chili pepper plant: its fruit, seeds and crop block. The six base plants of each crop drop
 * their seeds from grass; the three rare ones (Shiny, Legendary, Prismatic) can come out of any plant of the crop.
 * Numbers are in crops.json (CropsConfig).
 */
public final class Plant {
    /** Rare levels, from the most common to the rarest. */
    public static final String[] RARE = {"shiny", "legendary", "prismatic"};

    public static final List<Plant> TOMATOES = List.of(
            new Plant("glacier_tomato", true, -1), new Plant("sungold_tomato", true, -1),
            new Plant("pear_tomato", true, -1), new Plant("snow_tomato", true, -1),
            new Plant("zebra_tomato", true, -1), new Plant("indigo_tomato", true, -1),
            new Plant("shiny_tomato", true, 0), new Plant("legendary_tomato", true, 1),
            new Plant("prismatic_tomato", true, 2));
    public static final List<Plant> PEPPERS = List.of(
            new Plant("chili_pepper", false, -1), new Plant("habanero_pepper", false, -1),
            new Plant("banana_pepper", false, -1), new Plant("ghost_pepper", false, -1),
            new Plant("jalapeno_pepper", false, -1), new Plant("cayenne_pepper", false, -1),
            new Plant("shiny_pepper", false, 0), new Plant("legendary_pepper", false, 1),
            new Plant("prismatic_pepper", false, 2));
    public static final List<Plant> ALL = java.util.stream.Stream.concat(TOMATOES.stream(), PEPPERS.stream()).toList();

    public final String name;
    public final boolean tomato;
    /** -1 for a base plant, else the index in RARE. */
    public final int rare;
    /** Tomatoes grow three blocks high, peppers two. */
    public final int maxHeight;

    Supplier<Item> fruit, seeds;
    Supplier<Block> crop;

    private Plant(String name, boolean tomato, int rare) {
        this.name = name;
        this.tomato = tomato;
        this.rare = rare;
        this.maxHeight = tomato ? 3 : 2;
    }

    /** The plant with this name, or null. */
    public static Plant byName(String name) {
        for (Plant p : ALL) {
            if (p.name.equals(name)) return p;
        }
        return null;
    }

    public boolean isRare() {
        return rare >= 0;
    }

    public Item fruit() {
        return fruit.get();
    }

    public Item seeds() {
        return seeds.get();
    }

    public Block crop() {
        return crop.get();
    }

    /** The plants of the same crop (tomatoes or peppers). */
    public List<Plant> family() {
        return tomato ? TOMATOES : PEPPERS;
    }

    /** The rare plant of this crop at the given rare level. */
    public Plant rarePlant(int level) {
        return family().get(6 + level);
    }

    /** The plain one of the crop (Glacier Tomato, Chili Pepper): thrown tomatoes look like it. */
    public static Plant plain(boolean tomato) {
        return (tomato ? TOMATOES : PEPPERS).get(0);
    }
}
