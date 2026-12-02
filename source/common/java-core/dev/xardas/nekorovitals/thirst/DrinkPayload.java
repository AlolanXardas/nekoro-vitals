package dev.xardas.nekorovitals.thirst;

import dev.xardas.nekorovitals.NekoroVitals;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: the player wants a sip of the water they look at (Shift + right click with an empty hand). */
public record DrinkPayload() implements CustomPacketPayload {
    public static final DrinkPayload INSTANCE = new DrinkPayload();
    public static final Type<DrinkPayload> TYPE = new Type<>(NekoroVitals.id("drink"));
    public static final StreamCodec<FriendlyByteBuf, DrinkPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<DrinkPayload> type() {
        return TYPE;
    }
}
