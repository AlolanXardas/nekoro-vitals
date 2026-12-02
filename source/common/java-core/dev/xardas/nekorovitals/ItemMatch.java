package dev.xardas.nekorovitals;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** A list of item ids and #item tags from a config file. */
public final class ItemMatch {
    public final List<String> text;
    private final List<ResourceLocation> ids = new ArrayList<>();
    private final List<TagKey<Item>> tags = new ArrayList<>();

    public ItemMatch(List<String> values) {
        text = List.copyOf(values);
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

    public boolean matches(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (ids.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()))) return true;
        for (TagKey<Item> tag : tags) {
            if (stack.is(tag)) return true;
        }
        return false;
    }

    public ListTag save() {
        ListTag list = new ListTag();
        for (String s : text) list.add(StringTag.valueOf(s));
        return list;
    }

    public static ItemMatch load(ListTag list) {
        List<String> values = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) values.add(list.getString(i));
        return new ItemMatch(values);
    }

    public static ItemMatch load(net.minecraft.nbt.CompoundTag tag, String key) {
        return load(tag.getList(key, Tag.TAG_STRING));
    }
}
