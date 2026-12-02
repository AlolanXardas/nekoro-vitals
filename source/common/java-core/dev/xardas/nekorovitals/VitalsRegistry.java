package dev.xardas.nekorovitals;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * The mod's effects (registered by each loader, which then sets the holders here) and the keys of its data-driven
 * enchantments and damage types (data/nekorovitals/...).
 */
public final class VitalsRegistry {
    public static Holder<MobEffect> COLD;
    public static Holder<MobEffect> HEAT;
    public static Holder<MobEffect> WET;
    public static Holder<MobEffect> WARMED;
    public static Holder<MobEffect> COOLED;

    public static final ResourceKey<Enchantment> HEAT_RESISTANCE =
            ResourceKey.create(Registries.ENCHANTMENT, NekoroVitals.id("heat_resistance"));
    public static final ResourceKey<Enchantment> COLD_RESISTANCE =
            ResourceKey.create(Registries.ENCHANTMENT, NekoroVitals.id("cold_resistance"));

    public static final ResourceKey<DamageType> HEAT_DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, NekoroVitals.id("heat"));
    public static final ResourceKey<DamageType> THIRST_DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, NekoroVitals.id("thirst"));

    private VitalsRegistry() { }

    /** Effect names and the effects, in registration order. They do nothing by themselves: the mod's code acts on them. */
    public static Map<String, MobEffect> effects() {
        Map<String, MobEffect> map = new LinkedHashMap<>();
        map.put("cold", new VitalsEffect(MobEffectCategory.HARMFUL, 0x6BC4FF));
        map.put("heat", new VitalsEffect(MobEffectCategory.HARMFUL, 0xFF7A2E));
        map.put("wet", new VitalsEffect(MobEffectCategory.NEUTRAL, 0x3F76E4));
        map.put("warmed", new VitalsEffect(MobEffectCategory.BENEFICIAL, 0xE0A050));
        map.put("cooled", new VitalsEffect(MobEffectCategory.BENEFICIAL, 0x80E0D0));
        return map;
    }

    /** Called by the loader for each registered effect. */
    public static void set(String name, Holder<MobEffect> holder) {
        switch (name) {
            case "cold" -> COLD = holder;
            case "heat" -> HEAT = holder;
            case "wet" -> WET = holder;
            case "warmed" -> WARMED = holder;
            case "cooled" -> COOLED = holder;
            default -> throw new IllegalArgumentException(name);
        }
    }

    public static void registerAll(BiConsumer<String, MobEffect> register) {
        effects().forEach(register);
    }

    /** A plain effect: an icon and a name; Cold, Heat and the others are worked out by the mod each second. */
    public static final class VitalsEffect extends MobEffect {
        public VitalsEffect(MobEffectCategory category, int color) {
            super(category, color);
        }
    }
}
