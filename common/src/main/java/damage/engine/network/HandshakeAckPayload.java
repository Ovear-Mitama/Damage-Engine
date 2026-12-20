package damage.engine.network;

import damage.engine.DamageEngine;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record HandshakeAckPayload() implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<HandshakeAckPayload> TYPE = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(DamageEngine.MOD_ID, "handshake_ack"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HandshakeAckPayload> STREAM_CODEC = StreamCodec.of(
        (buf, value) -> {},
        buf -> new HandshakeAckPayload()
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
