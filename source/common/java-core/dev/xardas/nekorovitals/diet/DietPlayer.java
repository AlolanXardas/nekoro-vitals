package dev.xardas.nekorovitals.diet;

import java.util.ArrayList;
import java.util.List;

import dev.xardas.nekorovitals.NekoroVitals;
import dev.xardas.nekorovitals.Platform;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;

/** The diet of one server player: meal history, favorite food, the tier's attribute bonuses and the client sync. */
public final class DietPlayer {
    private static final String KEY = "nekorovitals:diet";
    private static final String FAVORITE_KEY = "nekorovitals:favorite_food";
    /** Goes up on every config load, so every player gets the new tier effects and numbers. */
    private static volatile int configGeneration;

    private final DietHistory history = new DietHistory();
    /** Attribute modifiers this mod put on the player, to take them off again. */
    private final List<Applied> applied = new ArrayList<>();
    private int appliedGeneration = -1;
    private String appliedTier = null;
    private double hunger = 1;
    private boolean dirty = true;
    /** The favorite food ("" = none) and the meals in a row of the same food that lead to it. */
    private String favorite = "";
    private String streakFood = "";
    private int streak;
    private String newFavorite;
    private int sentValues = -1;

    public static void configChanged() {
        configGeneration++;
    }

    private DietHistory.Rules rules() {
        return DietHistory.Rules.of(DietConfig.get(), FoodValues.current(), favorite);
    }

    /** Counts meals in a row of the same food; the favorite_after-th makes it the favorite. */
    private void countStreak(String id) {
        if (id.equals(streakFood)) streak++;
        else {
            streakFood = id;
            streak = 1;
        }
        if (streak >= DietConfig.get().favoriteAfter && !id.equals(favorite)) {
            favorite = id;
            newFavorite = id;
        }
    }

    /** Records the meal and returns its food values scaled by how recently the same food was eaten. */
    public FoodProperties eat(ItemStack stack, FoodProperties food) {
        DietConfig config = DietConfig.get();
        if (!config.enabled || config.ignored(stack)) return food;
        DietHistory.Rules rules = rules();
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        double part = history.nutrition(id, rules);
        history.add(id, rules);
        countStreak(id);
        dirty = true;
        if (part >= 1) return food;
        int nutrition = food.nutrition() > 0 ? Math.max(1, (int) Math.round(food.nutrition() * part)) : 0;
        return new FoodProperties(nutrition, (float) (food.saturation() * part), food.canAlwaysEat(),
                food.eatSeconds(), food.usingConvertsTo(), food.effects());
    }

    /** A bite of a food block: records the meal and returns how much of its hunger to give. */
    public double eatBlock(String id) {
        DietConfig config = DietConfig.get();
        if (!config.enabled || config.ignoredId(id)) return 1;
        DietHistory.Rules rules = rules();
        double part = history.nutrition(id, rules);
        history.add(id, rules);
        countStreak(id);
        dirty = true;
        return part;
    }

    /** How long eating this food takes now (1 = normal), see DietHistory.eatTime. */
    public double eatTime(ItemStack stack) {
        DietConfig config = DietConfig.get();
        if (!config.enabled || config.ignored(stack)) return 1;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return history.eatTime(id, rules(), config.eatTimeBest, config.eatTimePerLostPoint, config.eatTimeMax);
    }

    /** The name of the variety tier the player has now ("" with the food variety off). */
    public String tierName() {
        return appliedTier == null ? "" : appliedTier;
    }

    public double hungerMultiplier() {
        return DietConfig.get().enabled ? hunger : 1;
    }

    /** Called every tick; does its work once a second. */
    public void tick(ServerPlayer player) {
        if (player.tickCount % 20 != 0) return;
        FoodValues.ensure(player.server);
        if (newFavorite != null) {
            var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.tryParse(newFavorite));
            Component name = item.map(i -> new ItemStack(i).getHoverName()).orElse(Component.literal(newFavorite));
            player.sendSystemMessage(Component.translatable("nekorovitals.diet.favorite", name)
                    .withStyle(ChatFormatting.GOLD));
            newFavorite = null;
        }
        DietConfig config = DietConfig.get();
        boolean newConfig = appliedGeneration != configGeneration;
        boolean newValues = sentValues != FoodValues.version();
        if (!dirty && !newConfig && !newValues) return;
        appliedGeneration = configGeneration;
        dirty = false;
        DietHistory.Rules rules = rules();
        double score = history.score(rules);
        DietConfig.Tier tier = config.enabled ? config.tier(score) : null;
        String tierName = tier == null ? "" : tier.name();
        if (newConfig || !tierName.equals(appliedTier)) apply(player, tier);
        appliedTier = tierName;
        hunger = tier == null ? 1 : tier.hunger();
        boolean sendValues = newValues || newConfig;
        sentValues = FoodValues.version();
        Platform.INSTANCE.sendToPlayer(player, DietPayload.of(config, history, score, tierName, favorite,
                sendValues ? FoodValues.current() : null));
    }

    private void apply(ServerPlayer player, DietConfig.Tier tier) {
        for (Applied a : applied) {
            AttributeInstance instance = player.getAttribute(a.attribute());
            if (instance != null) instance.removeModifier(a.id());
        }
        applied.clear();
        if (tier == null) return;
        for (int i = 0; i < tier.attributes().size(); i++) {
            DietConfig.Bonus bonus = tier.attributes().get(i);
            var holder = BuiltInRegistries.ATTRIBUTE.getHolder(bonus.attribute());
            if (holder.isEmpty()) continue;
            AttributeInstance instance = player.getAttribute(holder.get());
            if (instance == null) continue;
            ResourceLocation id = NekoroVitals.id("diet_" + i);
            instance.addOrUpdateTransientModifier(new AttributeModifier(id, bonus.amount(), bonus.operation()));
            applied.add(new Applied(holder.get(), id));
        }
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    public void save(CompoundTag tag) {
        tag.put(KEY, history.save());
        CompoundTag f = new CompoundTag();
        f.putString("food", favorite);
        f.putString("streak_food", streakFood);
        f.putInt("streak", streak);
        tag.put(FAVORITE_KEY, f);
    }

    public void load(CompoundTag tag) {
        history.load(tag, KEY);
        CompoundTag f = tag.getCompound(FAVORITE_KEY);
        favorite = f.getString("food");
        streakFood = f.getString("streak_food");
        streak = f.getInt("streak");
        dirty = true;
    }

    /** The new player object after death or after leaving the End takes over the history and the favorite food. */
    public void copyFrom(DietPlayer old, boolean died) {
        history.copyFrom(old.history);
        favorite = old.favorite;
        streakFood = old.streakFood;
        streak = old.streak;
        if (died) {
            history.addEmpty(DietConfig.get().deathPenaltyMeals, rules());
            streak = 0;
        }
        dirty = true;
    }

    private record Applied(Holder<Attribute> attribute, ResourceLocation id) { }
}
