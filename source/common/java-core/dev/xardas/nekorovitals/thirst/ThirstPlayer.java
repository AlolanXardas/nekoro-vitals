package dev.xardas.nekorovitals.thirst;

import dev.xardas.nekorovitals.VitalsRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Thirst of one server player: 0 to 20 points, drained by exhaustion like hunger. */
public final class ThirstPlayer {
    public static final int MAX = 20;
    private static final String KEY = "nekorovitals:thirst";
    /** Ticks between two sips of water. */
    private static final int SIP_COOLDOWN = 8;

    private int level = MAX;
    private double exhaustion;
    /** Thirst points given back slowly (water Pokemon), below one point. */
    private double partial;
    private int damageTimer;
    private long lastSip;

    public int level() {
        return ThirstConfig.get().enabled ? level : MAX;
    }

    /** Exhaustion from the game's hunger drain, already scaled by heat. */
    public void addExhaustion(double amount) {
        if (!ThirstConfig.get().enabled || amount <= 0) return;
        exhaustion += amount;
        double per = ThirstConfig.get().exhaustionPerPoint;
        while (exhaustion >= per) {
            exhaustion -= per;
            level = Math.max(0, level - 1);
        }
    }

    /** Part of the way to losing the next point (0 to 1), for the debug numbers. */
    public double progress() {
        return exhaustion / ThirstConfig.get().exhaustionPerPoint;
    }

    public void add(int points) {
        if (!ThirstConfig.get().enabled) return;
        level = Math.max(0, Math.min(MAX, level + points));
    }

    /** Points below one are collected until they make a whole point. */
    public void addSlowly(double points) {
        if (!ThirstConfig.get().enabled || points <= 0 || level >= MAX) return;
        partial += points;
        if (partial >= 1) {
            int whole = (int) partial;
            partial -= whole;
            add(whole);
        }
    }

    /** A meal of this hunger value: some thirst is used for it. */
    public void meal(int nutrition) {
        ThirstConfig config = ThirstConfig.get();
        if (!config.enabled || nutrition <= 0) return;
        addExhaustion(nutrition * config.mealCost * config.exhaustionPerPoint);
    }

    /** An item was drunk or eaten (the stack as it was before). */
    public void consumed(ItemStack stack) {
        ThirstConfig config = ThirstConfig.get();
        if (!config.enabled) return;
        Integer drink = ThirstConfig.drink(config.drinks, stack);
        if (drink != null) {
            add(drink);
            return;
        }
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food != null) meal(food.nutrition());
    }

    /** Shift + right click on water with an empty hand (sent by the client); checked again here. */
    public void sip(ServerPlayer player) {
        ThirstConfig config = ThirstConfig.get();
        if (!config.enabled || config.waterSip <= 0 || level >= MAX) return;
        long now = player.level().getGameTime();
        if (now - lastSip < SIP_COOLDOWN) return;
        if (!player.getMainHandItem().isEmpty()) return;
        HitResult hit = player.pick(player.blockInteractionRange() + 1, 1, true);
        if (hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = ((BlockHitResult) hit).getBlockPos();
        if (!player.level().getFluidState(pos).is(FluidTags.WATER)) return;
        lastSip = now;
        add(config.waterSip);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_DRINK,
                SoundSource.PLAYERS, 0.5F, player.level().random.nextFloat() * 0.1F + 0.9F);
    }

    /** Every tick: damage at 0, refilling on Peaceful. */
    public void tick(ServerPlayer player) {
        ThirstConfig config = ThirstConfig.get();
        if (!config.enabled) return;
        Difficulty difficulty = player.level().getDifficulty();
        if (difficulty == Difficulty.PEACEFUL) {
            if (player.tickCount % 20 == 0) add(1);
            damageTimer = 0;
            return;
        }
        if (level > 0 || player.isCreative() || player.isSpectator()) {
            damageTimer = 0;
            return;
        }
        if (++damageTimer < 80) return;
        damageTimer = 0;
        float health = player.getHealth();
        if (health > 10 || difficulty == Difficulty.HARD || health > 1 && difficulty == Difficulty.NORMAL) {
            DamageSource source = new DamageSource(player.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                    .getHolderOrThrow(VitalsRegistry.THIRST_DAMAGE));
            player.hurt(source, config.damage);
        }
    }

    public void save(CompoundTag tag) {
        CompoundTag t = new CompoundTag();
        t.putInt("level", level);
        t.putDouble("exhaustion", exhaustion);
        tag.put(KEY, t);
    }

    public void load(CompoundTag tag) {
        if (!tag.contains(KEY)) return;
        CompoundTag t = tag.getCompound(KEY);
        level = Math.max(0, Math.min(MAX, t.getInt("level")));
        exhaustion = t.getDouble("exhaustion");
    }

    /** After death the thirst starts full; after leaving the End it is kept. */
    public void copyFrom(ThirstPlayer old, boolean died) {
        if (died) return;
        level = old.level;
        exhaustion = old.exhaustion;
    }
}
