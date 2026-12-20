package damage.engine.network;

import damage.engine.DamageEngine;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record HandshakeAckPayload() implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<HandshakeAckPayload> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(DamageEngine.MOD_ID, "handshake_ack"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HandshakeAckPayload> STREAM_CODEC = StreamCodec.of(
        (buf, value) -> {},
        buf -> new HandshakeAckPayload()
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
