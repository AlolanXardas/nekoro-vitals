package dev.xardas.nekorovitals.diet;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Which foods the diet ignores: the ones on the ignored list, and when the only list is not empty, every food not on
 * it. Entries are item ids or #item tags. Used by the server and, sent with the diet data, by the client.
 */
public final class FoodFilter {
    private final List<String> ignoredText;
    private final List<String> onlyText;
    private final Entries ignored;
    private final Entries only;

    public FoodFilter(List<String> ignored, List<String> only) {
        this.ignoredText = List.copyOf(ignored);
        this.onlyText = List.copyOf(only);
        this.ignored = new Entries(ignored);
        this.only = new Entries(only);
    }

    public static final FoodFilter NONE = new FoodFilter(List.of(), List.of());

    /** Whether this food is left out of the diet (always fills fully, never counts as a meal). */
    public boolean ignored(ItemStack stack) {
        if (ignored.matches(stack)) return true;
        return !only.isEmpty() && !only.matches(stack);
    }

    /** For food blocks (cakes): their item id, or the block id when they have no item. */
    public boolean ignoredId(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null) return false;
        var item = BuiltInRegistries.ITEM.getOptional(key);
        if (item.isPresent()) return ignored(new ItemStack(item.get()));
        if (ignored.ids.contains(key)) return true;
        return !only.isEmpty() && !only.ids.contains(key);
    }

    public void save(CompoundTag tag) {
        tag.put("ignored", list(ignoredText));
        tag.put("only", list(onlyText));
    }

    public static FoodFilter load(CompoundTag tag) {
        return new FoodFilter(strings(tag.getList("ignored", Tag.TAG_STRING)), strings(tag.getList("only", Tag.TAG_STRING)));
    }

    private static ListTag list(List<String> values) {
        ListTag list = new ListTag();
        for (String s : values) list.add(StringTag.valueOf(s));
        return list;
    }

    private static List<String> strings(ListTag list) {
        List<String> values = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) values.add(list.getString(i));
        return values;
    }

    private static final class Entries {
        final List<ResourceLocation> ids = new ArrayList<>();
        final List<TagKey<Item>> tags = new ArrayList<>();

        Entries(List<String> values) {
            for (String s : values) {
                if (s.startsWith("#")) {
                    ResourceLocation tag = ResourceLocation.tryParse(s.substring(1));
                    if (tag != null) tags.add(TagKey.create(Registries.ITEM, tag));
                } else {
                    ResourceLocation item = ResourceLocation.tryParse(s);
                    if (item != null) ids.add(item);
                }
            }
        }

        boolean isEmpty() {
            return ids.isEmpty() && tags.isEmpty();
        }

        boolean matches(ItemStack stack) {
            if (ids.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()))) return true;
            for (TagKey<Item> tag : tags) {
                if (stack.is(tag)) return true;
            }
            return false;
        }
    }
}
