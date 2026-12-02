package dev.xardas.nekorovitals.crops;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Healing, Speed, burning and breath of an eaten tomato or pepper (this mod's or a "foods" entry of crops.json).
 * Thirst, warming and cooling go through thirst and temperature.
 */
public final class CropEffects {
    private CropEffects() { }

    public static void eaten(ServerPlayer player, ItemStack stack) {
        CropsConfig.Stats s = CropsConfig.get().eaten(stack);
        if (s == null) return;
        ServerLevel level = player.serverLevel();
        if (s.heal() > 0) player.heal(s.heal());
        if (s.speedSeconds() > 0) player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, s.speedSeconds() * 20));
        if (s.burnChance() > 0 && s.burnDamage() > 0 && level.random.nextDouble() < s.burnChance()) {
            player.hurt(player.damageSources().onFire(), s.burnDamage());
        }
        switch (s.breath()) {
            case FLAME -> {
                breathe(level, player, ParticleTypes.FLAME);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRECHARGE_USE,
                        SoundSource.PLAYERS, 0.6F, 1.2F);
            }
            case FROST -> {
                breathe(level, player, ParticleTypes.SNOWFLAKE);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.POWDER_SNOW_STEP,
                        SoundSource.PLAYERS, 1.0F, 1.2F);
                player.clearFire();
            }
            default -> { }
        }
    }

    /** A puff of particles out of the mouth. */
    private static void breathe(ServerLevel level, ServerPlayer player, ParticleOptions particle) {
        Vec3 look = player.getLookAngle();
        Vec3 mouth = player.getEyePosition().add(look.scale(0.4)).add(0, -0.15, 0);
        level.sendParticles(particle, mouth.x, mouth.y, mouth.z, 16, 0.12, 0.08, 0.12, 0.03);
    }
}
