package dev.xardas.nekorovitals;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: thirst and temperature for the HUD, and (after joining or a config reload) the drink list. */
public record VitalsPayload(CompoundTag data) implements CustomPacketPayload {
    public static final Type<VitalsPayload> TYPE = new Type<>(NekoroVitals.id("vitals"));
    public static final StreamCodec<FriendlyByteBuf, VitalsPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.COMPOUND_TAG, VitalsPayload::data, VitalsPayload::new);

    @Override
    public Type<VitalsPayload> type() {
        return TYPE;
    }
}
