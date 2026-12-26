package damage.engine.network;

import damage.engine.DamageEngine;
import damage.engine.util.DamageTrackerHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Consumer;
import java.util.function.Supplier;

public class NetworkHandler {
    private static final String PROTOCOL_VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(DamageEngine.MOD_ID, "main"),
        () -> PROTOCOL_VERSION,
        PROTOCOL_VERSION::equals,
        PROTOCOL_VERSION::equals
    );

    private static int packetId = 0;

    public static Consumer<DamagePayload> clientPacketHandler = null;
    public static Runnable clientAckHandler = null;

    public static void init() {
        CHANNEL.registerMessage(packetId++, DamagePacket.class, DamagePacket::encode, DamagePacket::decode, DamagePacket::handle);
        CHANNEL.registerMessage(packetId++, HandshakePacket.class, HandshakePacket::encode, HandshakePacket::decode, HandshakePacket::handle);
        CHANNEL.registerMessage(packetId++, HandshakeAckPacket.class, HandshakeAckPacket::encode, HandshakeAckPacket::decode, HandshakeAckPacket::handle);

        DamageTrackerHelper.setBroadcaster(NetworkHandler::broadcastDamage);
    }

    public static void broadcastDamage(DamagePayload payload, ServerLevel level) {
        DamagePacket packet = new DamagePacket(payload);
        for (ServerPlayer player : level.players()) {
            if (CHANNEL.isRemotePresent(player.connection.connection)) {
                CHANNEL.sendTo(packet, player.connection.connection, NetworkDirection.PLAY_TO_CLIENT);
            }
        }
    }

    public static void sendHandshake() {
        CHANNEL.sendToServer(new HandshakePacket());
    }

    public static boolean isRemotePresent(net.minecraft.network.Connection connection) {
        return connection != null && CHANNEL.isRemotePresent(connection);
    }

    public static class DamagePacket {
        private final DamagePayload payload;

        public DamagePacket(DamagePayload payload) {
            this.payload = payload;
        }

        public static void encode(DamagePacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.payload.entityId());
            buf.writeFloat(msg.payload.amount());
            buf.writeBoolean(msg.payload.isCrit());
            buf.writeVarInt(msg.payload.attackerId());
            buf.writeUtf(msg.payload.debugInfo() != null ? msg.payload.debugInfo() : "");
            buf.writeDouble(msg.payload.posX());
            buf.writeDouble(msg.payload.posY());
            buf.writeDouble(msg.payload.posZ());
            buf.writeBoolean(msg.payload.isProjectile());
            buf.writeBoolean(msg.payload.killed());
            buf.writeUtf(msg.payload.damageTypeId() != null ? msg.payload.damageTypeId() : "");
            buf.writeUtf(msg.payload.weaponId() != null ? msg.payload.weaponId() : "");
        }

        public static DamagePacket decode(FriendlyByteBuf buf) {
            DamagePayload payload = new DamagePayload(
                buf.readVarInt(), buf.readFloat(), buf.readBoolean(),
                buf.readVarInt(), buf.readUtf(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readBoolean(), buf.readBoolean(),
                buf.readUtf(), buf.readUtf()
            );
            return new DamagePacket(payload);
        }

        public static void handle(DamagePacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                Consumer<DamagePayload> handler = clientPacketHandler;
                if (handler != null) {
                    handler.accept(msg.payload);
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public static class HandshakePacket {
        public HandshakePacket() {}

        public static void encode(HandshakePacket msg, FriendlyByteBuf buf) {}

        public static HandshakePacket decode(FriendlyByteBuf buf) {
            return new HandshakePacket();
        }

        public static void handle(HandshakePacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer sender = ctx.get().getSender();
                if (sender != null && CHANNEL.isRemotePresent(sender.connection.connection)) {
                    CHANNEL.sendTo(new HandshakeAckPacket(), sender.connection.connection, NetworkDirection.PLAY_TO_CLIENT);
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public static class HandshakeAckPacket {
        public HandshakeAckPacket() {}

        public static void encode(HandshakeAckPacket msg, FriendlyByteBuf buf) {}

        public static HandshakeAckPacket decode(FriendlyByteBuf buf) {
            return new HandshakeAckPacket();
        }

        public static void handle(HandshakeAckPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                Runnable handler = clientAckHandler;
                if (handler != null) {
                    handler.run();
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }
}
