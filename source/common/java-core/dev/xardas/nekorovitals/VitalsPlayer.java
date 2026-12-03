package dev.xardas.nekorovitals;

import dev.xardas.nekorovitals.pokemon.PokemonPlayer;
import dev.xardas.nekorovitals.temperature.TemperatureConfig;
import dev.xardas.nekorovitals.temperature.TemperaturePlayer;
import dev.xardas.nekorovitals.thirst.ThirstConfig;
import dev.xardas.nekorovitals.thirst.ThirstPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Thirst, temperature and Pokemon effects of one server player, and the HUD sync. */
public final class VitalsPlayer {
    /** Goes up on every config load, so the drink list is sent again. */
    private static volatile int configGeneration;

    private final ThirstPlayer thirst = new ThirstPlayer();
    private final TemperaturePlayer temperature = new TemperaturePlayer();
    private final PokemonPlayer pokemon = new PokemonPlayer();
    private int hungerProgress, thirstProgress;
    private int sentGeneration = -1;
    private String sent = "";

    public static void configChanged() {
        configGeneration++;
    }

    public ThirstPlayer thirst() { return thirst; }
    public TemperaturePlayer temperature() { return temperature; }
    public PokemonPlayer pokemon() { return pokemon; }

    /** Exhaustion from the game (running, jumping, healing...): drains thirst; returns the hunger exhaustion. */
    public float exhaustion(ServerPlayer player, float amount) {
        if (player.getAbilities().invulnerable) return amount;
        thirst.addExhaustion(amount * temperature.thirstMultiplier());
        return (float) (amount * temperature.hungerMultiplier());
    }

    /** An item was drunk or eaten; the stack as it was before. */
    public void consumed(ServerPlayer player, ItemStack stack) {
        thirst.consumed(stack);
        temperature.consumed(player, stack);
        dev.xardas.nekorovitals.crops.CropEffects.eaten(player, stack);
    }

    public void tick(ServerPlayer player) {
        thirst.tick(player);
        if (player.tickCount % 20 == 0) {
            pokemon.update(player);
            temperature.update(player, pokemon);
        }
        sync(player);
    }

    /** Sends the HUD values when they changed, and the drink list after joining or a config reload. */
    private void sync(ServerPlayer player) {
        ThirstConfig thirstConfig = ThirstConfig.get();
        TemperatureConfig tempConfig = TemperatureConfig.get();
        // debug numbers (client.json "debug"): hunger and thirst progress to the next lost point, once a second
        if (player.tickCount % 20 == 0) {
            hungerProgress = Math.round(player.getFoodData().getExhaustionLevel() / 4.0F * 100);
            thirstProgress = (int) Math.round(thirst.progress() * 100);
        }
        String now = thirstConfig.enabled + "," + thirst.level() + "," + tempConfig.enabled + "," + temperature.level()
                + "," + temperature.heatProtection() + "," + temperature.coldProtection() + "," + temperature.tier()
                + "," + temperature.cold() + "," + hungerProgress + "," + thirstProgress;
        boolean rules = sentGeneration != configGeneration;
        if (!rules && now.equals(sent)) return;
        sent = now;
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("thirst_on", thirstConfig.enabled);
        tag.putInt("thirst", thirst.level());
        tag.putBoolean("temperature_on", tempConfig.enabled);
        tag.putInt("temperature", temperature.level());
        tag.putInt("heat_protection", temperature.heatProtection());
        tag.putInt("cold_protection", temperature.coldProtection());
        tag.putInt("tier", temperature.tier());
        tag.putBoolean("cold", temperature.cold());
        tag.putInt("hunger_progress", hungerProgress);
        tag.putInt("thirst_progress", thirstProgress);
        if (rules) {
            sentGeneration = configGeneration;
            ListTag drinks = new ListTag();
            for (ThirstConfig.Drink d : thirstConfig.drinks) {
                CompoundTag entry = new CompoundTag();
                entry.put("items", d.items().save());
                entry.putInt("thirst", d.thirst());
                drinks.add(entry);
            }
            tag.put("drinks", drinks);
            tag.putDouble("meal_cost", thirstConfig.mealCost);
        }
        Platform.INSTANCE.sendToPlayer(player, new VitalsPayload(tag));
    }

    public void save(CompoundTag tag) {
        thirst.save(tag);
        temperature.save(tag);
    }

    public void load(CompoundTag tag) {
        thirst.load(tag);
        temperature.load(tag);
    }

    public void copyFrom(VitalsPlayer old, boolean died) {
        thirst.copyFrom(old.thirst, died);
        temperature.copyFrom(old.temperature, died);
    }
}
