package dev.xardas.nekorovitals.pokemon;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.xardas.nekorovitals.NekoroVitals;
import dev.xardas.nekorovitals.VitalsHolder;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;

/**
 * Pokemon type effects for one server player, worked out once a second: buffs from the own sent-out Pokemon,
 * effects of wild Pokemon the player fights, and heat and cold of fire and ice Pokemon nearby (for the temperature).
 */
public final class PokemonPlayer {
    /** Wild Pokemon this player fights: entity id and the game time of the last hit between them. */
    private final Map<UUID, Long> fights = new HashMap<>();
    private final List<Applied> applied = new ArrayList<>();
    /** Effects this mod gave last time, with their amplifier: taken off again when they no longer apply. */
    private Map<Holder<MobEffect>, Integer> given = new HashMap<>();
    private String appliedKey = "";

    /** For the temperature, from the last update. */
    private int wildHeat, wildCold, helpWarm, helpCool;
    /** Thirst points per second from own Pokemon. */
    private double thirstPerSecond;

    private static final int DURATION = 600;
    private static final int RENEW_BELOW = 220;

    public int wildHeat() { return wildHeat; }
    public int wildCold() { return wildCold; }
    /** Levels toward moderate from own Pokemon (and any player's fire Pokemon nearby). */
    public int helpWarm() { return helpWarm; }
    public int helpCool() { return helpCool; }

    /** A hit between a player and a Pokemon (either way round), from LivingEntity.hurt. */
    public static void onHurt(LivingEntity victim, DamageSource source) {
        if (!TypesConfig.get().enabled || victim.level().isClientSide) return;
        Entity attacker = source.getEntity();
        if (attacker == null) return;
        if (victim instanceof ServerPlayer player && Cobblemon.isPokemon(attacker)) {
            ((VitalsHolder) player).nekorovitals$vitals().pokemon().fight(attacker);
        } else if (attacker instanceof ServerPlayer player && Cobblemon.isPokemon(victim)) {
            ((VitalsHolder) player).nekorovitals$vitals().pokemon().fight(victim);
        }
    }

    private void fight(Entity pokemon) {
        fights.put(pokemon.getUUID(), pokemon.level().getGameTime());
    }

    /** Once a second. */
    public void update(ServerPlayer player) {
        TypesConfig config = TypesConfig.get();
        wildHeat = wildCold = helpWarm = helpCool = 0;
        thirstPerSecond = 0;
        Class<? extends Entity> pokemonClass = config.enabled ? Cobblemon.entityClass() : null;
        if (pokemonClass == null || player.isSpectator()) {
            fights.clear();
            applyAttributes(player, List.of());
            applyEffects(player, new LinkedHashMap<>());
            return;
        }
        ServerLevel level = player.serverLevel();
        int range = Math.max(config.ownRange, config.temperatureRange);
        List<? extends Entity> near = level.getEntitiesOfClass(pokemonClass, player.getBoundingBox().inflate(range));

        Map<Holder<MobEffect>, TypesConfig.EffectEntry> ownEffects = new LinkedHashMap<>();
        java.util.Set<TypesConfig.AttributeEntry> ownAttributes = new java.util.LinkedHashSet<>();
        int cooling = 0, warming = 0, glowing = 0;
        double burning = 1;
        double tempRangeSq = (config.temperatureRange + 0.5) * (config.temperatureRange + 0.5);
        int heatWild = 0, coldWild = 0, heatOwned = 0, coldOwned = 0;

        for (Entity entity : near) {
            Cobblemon.Info info = Cobblemon.info(entity);
            if (info == null || !entity.isAlive()) continue;
            boolean close = entity.distanceToSqr(player) <= tempRangeSq;
            boolean mine = !info.wild() && player.getUUID().equals(info.owner()) && !info.tethered()
                    && entity.distanceToSqr(player) <= (double) config.ownRange * config.ownRange;
            for (String typeName : info.types()) {
                TypesConfig.TypeRules type = config.type(typeName);
                if (type == null) continue;
                int t = type.temperature(info.level());
                if (close && t != 0) {
                    if (info.wild()) {
                        if (t > 0) heatWild = add(heatWild, t, config.sumSame);
                        else coldWild = add(coldWild, t, config.sumSame);
                    } else {
                        if (t > 0) heatOwned = add(heatOwned, t, config.sumSame);
                        else coldOwned = add(coldOwned, t, config.sumSame);
                    }
                }
                if (!mine) continue;
                TypesConfig.Own own = type.own();
                for (TypesConfig.EffectEntry e : own.effects()) {
                    if (e.inWater() && !player.isInWater()) continue;
                    TypesConfig.EffectEntry old = ownEffects.get(e.effect());
                    if (old == null || old.amplifier() < e.amplifier()) ownEffects.put(e.effect(), e);
                }
                ownAttributes.addAll(own.attributes());
                cooling = Math.max(cooling, own.cooling());
                warming = Math.max(warming, own.warming());
                glowing = Math.max(glowing, own.glowingRange());
                burning = Math.max(burning, own.burningSpeed());
                thirstPerSecond = Math.max(thirstPerSecond, own.thirstPerMinute() / 60);
            }
        }
        wildHeat = heatWild;
        wildCold = coldWild;
        helpWarm = Math.max(heatOwned, warming);
        helpCool = Math.min(coldOwned, -cooling);

        applyAttributes(player, new ArrayList<>(ownAttributes));
        if (burning > 1 && player.isOnFire()) {
            player.setRemainingFireTicks(Math.max(0, player.getRemainingFireTicks() - (int) Math.round(20 * (burning - 1))));
        }
        if (glowing > 0) {
            for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(glowing),
                    m -> m instanceof Enemy && m.isAlive())) {
                mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, true, false, false));
            }
        }
        if (thirstPerSecond > 0) ((VitalsHolder) player).nekorovitals$vitals().thirst().addSlowly(thirstPerSecond);
        wildFights(player, level, config, ownEffects);
        applyEffects(player, ownEffects);
    }

    private static int add(int current, int value, boolean sum) {
        if (sum) return current + value;
        return Math.abs(value) > Math.abs(current) ? value : current;
    }

    /** Adds the effects of the wild Pokemon this player fights. */
    private void wildFights(ServerPlayer player, ServerLevel level, TypesConfig config,
                            Map<Holder<MobEffect>, TypesConfig.EffectEntry> effects) {
        long now = level.getGameTime();
        double rangeSq = (double) config.fightRange * config.fightRange;
        for (Iterator<Map.Entry<UUID, Long>> it = fights.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Long> fight = it.next();
            if (now - fight.getValue() > config.fightSeconds * 20L) {
                it.remove();
                continue;
            }
            Entity entity = level.getEntity(fight.getKey());
            Cobblemon.Info info = entity == null ? null : Cobblemon.info(entity);
            if (info == null || !info.wild() || !entity.isAlive()) {
                it.remove();
                continue;
            }
            if (entity.distanceToSqr(player) > rangeSq) continue;
            for (String typeName : info.types()) {
                TypesConfig.TypeRules type = config.type(typeName);
                if (type == null) continue;
                for (TypesConfig.EffectEntry e : type.wild()) {
                    if (e.inWater() && !player.isInWater()) continue;
                    TypesConfig.EffectEntry old = effects.get(e.effect());
                    if (old == null || old.amplifier() < e.amplifier()) effects.put(e.effect(), e);
                }
            }
        }
    }

    /**
     * Gives the effects that apply now and takes off the ones this mod gave before that no longer apply. They last
     * 30 seconds and are renewed below 11 seconds, so their icons never blink, Night Vision never flickers and
     * Regeneration or Poison keep their normal pace.
     */
    private void applyEffects(ServerPlayer player, Map<Holder<MobEffect>, TypesConfig.EffectEntry> effects) {
        Map<Holder<MobEffect>, Integer> now = new HashMap<>();
        for (TypesConfig.EffectEntry e : effects.values()) {
            now.put(e.effect(), e.amplifier());
            MobEffectInstance current = player.getEffect(e.effect());
            if (current != null && current.getAmplifier() >= e.amplifier()
                    && (current.isInfiniteDuration() || current.getDuration() > RENEW_BELOW)) continue;
            player.addEffect(new MobEffectInstance(e.effect(), DURATION, e.amplifier(), true, false, true));
        }
        for (Map.Entry<Holder<MobEffect>, Integer> old : given.entrySet()) {
            if (now.containsKey(old.getKey())) continue;
            MobEffectInstance current = player.getEffect(old.getKey());
            if (current != null && current.isAmbient() && current.getAmplifier() == old.getValue()
                    && !current.isInfiniteDuration() && current.getDuration() <= DURATION) {
                player.removeEffect(old.getKey());
            }
        }
        given = now;
    }

    private void applyAttributes(ServerPlayer player, List<TypesConfig.AttributeEntry> entries) {
        StringBuilder key = new StringBuilder();
        for (TypesConfig.AttributeEntry e : entries) key.append(e).append(';');
        if (key.toString().equals(appliedKey)) return;
        appliedKey = key.toString();
        for (Applied a : applied) {
            AttributeInstance instance = player.getAttribute(a.attribute());
            if (instance != null) instance.removeModifier(a.id());
        }
        applied.clear();
        for (int i = 0; i < entries.size(); i++) {
            TypesConfig.AttributeEntry e = entries.get(i);
            AttributeInstance instance = player.getAttribute(e.attribute());
            if (instance == null) continue;
            ResourceLocation id = NekoroVitals.id("pokemon_" + i);
            instance.addOrUpdateTransientModifier(new AttributeModifier(id, e.amount(), e.operation()));
            applied.add(new Applied(e.attribute(), id));
        }
    }

    private record Applied(Holder<Attribute> attribute, ResourceLocation id) { }
}
