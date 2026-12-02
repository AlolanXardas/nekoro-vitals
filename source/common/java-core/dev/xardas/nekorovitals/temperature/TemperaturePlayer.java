package dev.xardas.nekorovitals.temperature;

import dev.xardas.nekorovitals.NekoroVitals;
import dev.xardas.nekorovitals.VitalsRegistry;
import dev.xardas.nekorovitals.pokemon.PokemonPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.dimension.DimensionType;

/** Temperature of one server player: follows the surroundings slowly; Cold and Heat effects from what armor leaves. */
public final class TemperaturePlayer {
    private static final String KEY = "nekorovitals:temperature";
    private static final ResourceLocation MINING = NekoroVitals.id("temperature");
    public static final int MAX = 10;

    private double current;
    private int level;
    private int heatProtection, coldProtection;
    /** Effect level 0 to 3, and whether it is cold (else heat). */
    private int tier;
    private boolean cold;
    private int appliedMiningTier;
    private int extremeSeconds;

    public int level() { return level; }
    public int heatProtection() { return heatProtection; }
    public int coldProtection() { return coldProtection; }
    public int tier() { return tier; }
    public boolean cold() { return cold; }

    /** How much faster hunger drains (cold). */
    public double hungerMultiplier() {
        return tier > 0 && cold ? 1 + TemperatureConfig.get().hungerPerLevel * tier : 1;
    }

    /** How much faster thirst drains (heat). */
    public double thirstMultiplier() {
        return tier > 0 && !cold ? 1 + TemperatureConfig.get().thirstPerLevel * tier : 1;
    }

    /** A meal from the "meals" list warms or cools for a while. */
    public void consumed(ServerPlayer player, ItemStack stack) {
        TemperatureConfig config = TemperatureConfig.get();
        if (!config.enabled) return;
        for (TemperatureConfig.Meal meal : config.meals) {
            if (!meal.items().matches(stack)) continue;
            Holder<MobEffect> effect = TemperatureConfig.effect(meal.effect());
            if (effect == null) return;
            // warming ends cooling and the other way round: never both at once
            if (VitalsRegistry.WARMED != null && effect.value() == VitalsRegistry.WARMED.value() && VitalsRegistry.COOLED != null) player.removeEffect(VitalsRegistry.COOLED);
            if (VitalsRegistry.COOLED != null && effect.value() == VitalsRegistry.COOLED.value() && VitalsRegistry.WARMED != null) player.removeEffect(VitalsRegistry.WARMED);
            player.addEffect(new MobEffectInstance(effect, meal.seconds() * 20, meal.level() - 1));
            return;
        }
    }

    /** Once a second, after the Pokemon update. */
    public void update(ServerPlayer player, PokemonPlayer pokemon) {
        TemperatureConfig config = TemperatureConfig.get();
        if (!config.enabled || player.isCreative() || player.isSpectator()) {
            current = 0;
            level = 0;
            setTier(player, 0, false, config);
            extremeSeconds = 0;
            return;
        }
        wet(player, config);
        int target = target(player, config, pokemon);
        double diff = target - current;
        current += Math.max(-config.changePerSecond, Math.min(config.changePerSecond, diff));
        level = (int) Math.max(-MAX, Math.min(MAX, Math.round(current)));
        protection(player, config);
        int uncovered = level < 0 ? Math.max(0, -level - coldProtection) : Math.max(0, level - heatProtection);
        int newTier = uncovered >= config.effectFrom[2] ? 3 : uncovered >= config.effectFrom[1] ? 2
                : uncovered >= config.effectFrom[0] ? 1 : 0;
        setTier(player, newTier, level < 0, config);
        damage(player, config);
    }

    private static void wet(ServerPlayer player, TemperatureConfig config) {
        Holder<MobEffect> wet = VitalsRegistry.WET;
        if (player.isInLava() || player.isOnFire()) {
            if (player.hasEffect(wet)) player.removeEffect(wet);
        } else if (player.isInWaterOrRain() && config.wetSeconds > 0) {
            player.addEffect(new MobEffectInstance(wet, config.wetSeconds * 20, 0, true, false, true));
        }
    }

    /** The level the surroundings set now, from -10 to 10. */
    private static int target(ServerPlayer player, TemperatureConfig config, PokemonPlayer pokemon) {
        ServerLevel world = player.serverLevel();
        DimensionType dimension = world.dimensionType();
        BlockPos feet = player.blockPosition();
        BlockPos head = BlockPos.containing(player.getEyePosition());
        Holder<Biome> biome = world.getBiome(feet);
        int biomeLevel = config.biome(biome);
        double base = biomeLevel;
        boolean sky = world.canSeeSky(head);
        if (dimension.hasSkyLight() && world.getBrightness(LightLayer.SKY, head) == 0) {
            base *= feet.getY() < world.getSeaLevel() - config.caveDepth ? 0 : config.roofed;
        }
        int t = (int) Math.round(base);
        t += config.dimensions.getOrDefault(world.dimension().location(), 0);
        if (sky && !dimension.hasFixedTime() && !world.isDay()) {
            t += !biome.value().hasPrecipitation() && biomeLevel >= 3 ? config.dryNight : config.night;
        }
        if (sky && world.isRaining()) {
            Biome.Precipitation precipitation = biome.value().getPrecipitationAt(head);
            if (precipitation == Biome.Precipitation.RAIN) t += config.rain;
            else if (precipitation == Biome.Precipitation.SNOW) t += config.snow;
        }
        if (dimension.hasSkyLight() && !dimension.hasCeiling() && feet.getY() > config.altitudeStart) {
            t -= (feet.getY() - config.altitudeStart) / config.altitudeBlocksPerLevel;
        }
        if (player.hasEffect(VitalsRegistry.WET)) t += config.wet;

        int heat = 0, coldest = 0;
        if (player.isInLava()) heat = Math.max(heat, config.inLava);
        if (player.isOnFire()) heat = Math.max(heat, config.onFire);
        int r = config.maxRange;
        if (r > 0) {
            double cx = player.getX(), cy = player.getY() + player.getBbHeight() / 2, cz = player.getZ();
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            BlockPos center = BlockPos.containing(cx, cy, cz);
            for (int dx = -r; dx <= r; dx++) {
                for (int dy = -r; dy <= r; dy++) {
                    for (int dz = -r; dz <= r; dz++) {
                        pos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                        BlockState state = world.getBlockState(pos);
                        if (state.isAir()) continue;
                        TemperatureConfig.Source source = config.source(state);
                        if (source == null || source.temperature() == 0) continue;
                        if (source.temperature() > 0 ? source.temperature() <= heat : source.temperature() >= coldest) continue;
                        double distX = pos.getX() + 0.5 - cx, distY = pos.getY() + 0.5 - cy, distZ = pos.getZ() + 0.5 - cz;
                        double range = source.range() + 0.5;
                        if (distX * distX + distY * distY + distZ * distZ > range * range) continue;
                        if (source.litOnly() && state.hasProperty(BlockStateProperties.LIT)
                                && !state.getValue(BlockStateProperties.LIT)) continue;
                        if (source.temperature() > 0) heat = source.temperature();
                        else coldest = source.temperature();
                    }
                }
            }
        }
        heat = Math.max(heat, pokemon.wildHeat());
        coldest = Math.min(coldest, pokemon.wildCold());
        t += heat + coldest;
        // own Pokemon (and any player's fire and ice Pokemon) only bring it toward moderate
        if (t < 0) t = Math.min(0, t + pokemon.helpWarm());
        else if (t > 0) t = Math.max(0, t + pokemon.helpCool());
        return Math.max(-MAX, Math.min(MAX, t));
    }

    /** Points from armor pieces, enchantments and meal effects. */
    private void protection(ServerPlayer player, TemperatureConfig config) {
        int heat = 0, coldPoints = 0;
        var enchantments = player.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> heatRes = enchantments.getHolder(VitalsRegistry.HEAT_RESISTANCE).orElse(null);
        Holder<Enchantment> coldRes = enchantments.getHolder(VitalsRegistry.COLD_RESISTANCE).orElse(null);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            for (TemperatureConfig.Clothing c : config.clothing) {
                if (c.items().matches(stack)) {
                    heat += c.heat();
                    coldPoints += c.cold();
                    break;
                }
            }
            if (heatRes != null) heat += EnchantmentHelper.getItemEnchantmentLevel(heatRes, stack);
            if (coldRes != null) coldPoints += EnchantmentHelper.getItemEnchantmentLevel(coldRes, stack);
        }
        MobEffectInstance warmed = player.getEffect(VitalsRegistry.WARMED);
        if (warmed != null) coldPoints += (warmed.getAmplifier() + 1) * config.mealPoints;
        MobEffectInstance cooled = player.getEffect(VitalsRegistry.COOLED);
        if (cooled != null) heat += (cooled.getAmplifier() + 1) * config.mealPoints;
        heatProtection = heat;
        coldProtection = coldPoints;
    }

    private void setTier(ServerPlayer player, int newTier, boolean isCold, TemperatureConfig config) {
        tier = newTier;
        cold = isCold;
        Holder<MobEffect> active = newTier == 0 ? null : isCold ? VitalsRegistry.COLD : VitalsRegistry.HEAT;
        for (Holder<MobEffect> effect : java.util.List.of(VitalsRegistry.COLD, VitalsRegistry.HEAT)) {
            MobEffectInstance current = player.getEffect(effect);
            if (effect != active) {
                if (current != null) player.removeEffect(effect);
                continue;
            }
            int amplifier = newTier - 1;
            // 30 seconds, renewed below 11, so the icon never blinks; taken off as soon as it no longer applies
            if (current != null && current.getAmplifier() == amplifier && current.getDuration() > 220) continue;
            if (current != null && current.getAmplifier() != amplifier) player.removeEffect(effect);
            player.addEffect(new MobEffectInstance(effect, 600, amplifier, true, false, true));
        }
        if (appliedMiningTier != newTier) {
            appliedMiningTier = newTier;
            AttributeInstance mining = player.getAttribute(Attributes.BLOCK_BREAK_SPEED);
            if (mining != null) {
                mining.removeModifier(MINING);
                if (newTier > 0 && config.miningPerLevel > 0) {
                    mining.addTransientModifier(new AttributeModifier(MINING, -config.miningPerLevel * newTier,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
            }
        }
    }

    /** Level III for too long hurts; never while burning (the time starts when the fire is out). */
    private void damage(ServerPlayer player, TemperatureConfig config) {
        if (tier < 3 || config.damage <= 0) {
            extremeSeconds = 0;
            return;
        }
        if (player.isOnFire() || player.isInLava()) {
            extremeSeconds = 0;
            return;
        }
        extremeSeconds++;
        if (extremeSeconds <= config.damageAfter) return;
        if ((extremeSeconds - config.damageAfter - 1) % config.damageEvery != 0) return;
        DamageSource source = cold ? player.damageSources().freeze()
                : new DamageSource(player.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(VitalsRegistry.HEAT_DAMAGE));
        player.hurt(source, config.damage);
    }

    public void save(CompoundTag tag) {
        CompoundTag t = new CompoundTag();
        t.putDouble("current", current);
        tag.put(KEY, t);
    }

    public void load(CompoundTag tag) {
        if (tag.contains(KEY)) current = tag.getCompound(KEY).getDouble("current");
    }

    /** After death the temperature starts at moderate; after leaving the End it is kept. */
    public void copyFrom(TemperaturePlayer old, boolean died) {
        if (!died) current = old.current;
    }
}
