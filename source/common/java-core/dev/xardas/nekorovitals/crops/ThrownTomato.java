package dev.xardas.nekorovitals.crops;

import dev.xardas.nekorovitals.VitalsRegistry;
import dev.xardas.nekorovitals.temperature.TemperatureConfig;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** A thrown tomato: splats, and whoever it hits gets wet (which cools). */
public class ThrownTomato extends ThrowableItemProjectile {
    public ThrownTomato(EntityType<? extends ThrownTomato> type, Level level) {
        super(type, level);
    }

    public ThrownTomato(Level level, LivingEntity thrower) {
        super(VitalsContent.THROWN_TOMATO.get(), thrower, level);
    }

    @Override
    protected Item getDefaultItem() {
        return Plant.plain(true).fruit();
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id != 3) {
            super.handleEntityEvent(id);
            return;
        }
        ItemParticleOption particle = new ItemParticleOption(ParticleTypes.ITEM, getItem());
        for (int i = 0; i < 12; i++) {
            level().addParticle(particle, getX(), getY(), getZ(), (random.nextDouble() - 0.5) * 0.15,
                    random.nextDouble() * 0.15, (random.nextDouble() - 0.5) * 0.15);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        Entity target = result.getEntity();
        target.hurt(damageSources().thrown(this, getOwner()), 0.0F);
        target.clearFire();
        if (target instanceof LivingEntity living && VitalsRegistry.WET != null) {
            int seconds = Math.max(5, TemperatureConfig.get().wetSeconds);
            living.addEffect(new MobEffectInstance(VitalsRegistry.WET, seconds * 20, 0, false, false, true));
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide) {
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL,
                    0.8F, 1.0F);
            level().broadcastEntityEvent(this, (byte) 3);
            discard();
        }
    }
}
