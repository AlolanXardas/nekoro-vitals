package dev.xardas.nekorovitals.diet;

import dev.xardas.nekorovitals.NekoroVitals;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: the player's meal history, the numbers to work with it, the score, the tier name, the favorite
 * food and (after joining or a reload) the food values.
 */
public record DietPayload(CompoundTag data) implements CustomPacketPayload {
    public static final Type<DietPayload> TYPE = new Type<>(NekoroVitals.id("diet"));
    public static final StreamCodec<FriendlyByteBuf, DietPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.COMPOUND_TAG, DietPayload::data, DietPayload::new);

    static DietPayload of(DietConfig config, DietHistory history, double score, String tier, String favorite,
                          java.util.Map<String, Double> values) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("enabled", config.enabled);
        tag.put("meals", history.save());
        tag.putInt("count", config.meals);
        tag.putDouble("repeat_loss", config.repeatLoss);
        tag.putInt("full_times", config.fullNutritionTimes);
        tag.putDouble("nutrition_loss", config.nutritionLoss);
        tag.putDouble("min", config.minNutrition);
        tag.putDouble("score", score);
        tag.putString("tier", tier);
        config.filter.save(tag);
        tag.putDouble("eat_best", config.eatTimeBest);
        tag.putDouble("eat_per_point", config.eatTimePerLostPoint);
        tag.putDouble("eat_max", config.eatTimeMax);
        tag.putDouble("target", config.target);
        tag.putDouble("favorite_score", config.favoriteScore);
        tag.putString("favorite", favorite);
        if (values != null) {
            CompoundTag v = new CompoundTag();
            values.forEach(v::putDouble);
            tag.put("values", v);
        }
        return new DietPayload(tag);
    }

    @Override
    public Type<DietPayload> type() {
        return TYPE;
    }
}
