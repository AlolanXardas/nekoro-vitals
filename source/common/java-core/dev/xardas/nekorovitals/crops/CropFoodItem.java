package dev.xardas.nekorovitals.crops;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Tomatoes and chili peppers; what eating them does is in CropEffects and crops.json. Base tomatoes can be thrown
 * (Shift + right click); rare ones never, to not waste them.
 */
public class CropFoodItem extends Item {
    private final Plant plant;

    public CropFoodItem(Properties properties, Plant plant) {
        super(properties);
        this.plant = plant;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!plant.tomato || plant.isRare() || !player.isShiftKeyDown()) return super.use(level, player, hand);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW,
                SoundSource.NEUTRAL, 0.5F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
        if (!level.isClientSide) {
            ThrownTomato tomato = new ThrownTomato(level, player);
            tomato.setItem(stack.copyWithCount(1));
            tomato.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.5F, 1.0F);
            level.addFreshEntity(tomato);
        }
        stack.consume(1, player);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    public Plant plant() {
        return plant;
    }
}
