package damage.engine;

import damage.engine.compat.tacz.TaczCompat;
import damage.engine.network.DamagePayload;
import damage.engine.util.DamageTrackerHelper;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.netty.buffer.Unpooled;

public class DamageEngine implements ModInitializer {
	public static final String MOD_ID = "damage-engine";
	public static final String MOD_VERSION = "2.3.0";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static final ResourceLocation DAMAGE_PACKET_ID = new ResourceLocation(MOD_ID, "damage_packet");
	public static final ResourceLocation HANDSHAKE_PACKET_ID = new ResourceLocation(MOD_ID, "handshake");
	public static final ResourceLocation HANDSHAKE_ACK_PACKET_ID = new ResourceLocation(MOD_ID, "handshake_ack");

	@Override
	public void onInitialize() {
		LOGGER.info("Initializing Damage Engine...");
		DamageEngineConfig.getInstance().load();

		ServerPlayNetworking.registerGlobalReceiver(HANDSHAKE_PACKET_ID,
			(server, player, handler, buf, responseSender) -> {
				if (ServerPlayNetworking.canSend(player, HANDSHAKE_ACK_PACKET_ID)) {
					ServerPlayNetworking.send(player, HANDSHAKE_ACK_PACKET_ID, new FriendlyByteBuf(Unpooled.buffer()));
				}
			});

		DamageTrackerHelper.setBroadcaster((payload, level) -> {
			for (ServerPlayer player : level.players()) {
				if (!ServerPlayNetworking.canSend(player, DAMAGE_PACKET_ID)) {
					continue;
				}
				FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
				buf.writeVarInt(payload.entityId());
				buf.writeFloat(payload.amount());
				buf.writeBoolean(payload.isCrit());
				buf.writeVarInt(payload.attackerId());
				buf.writeUtf(payload.debugInfo() != null ? payload.debugInfo() : "");
				buf.writeDouble(payload.posX());
				buf.writeDouble(payload.posY());
				buf.writeDouble(payload.posZ());
				buf.writeBoolean(payload.isProjectile());
				buf.writeBoolean(payload.killed());
				buf.writeUtf(payload.damageTypeId() != null ? payload.damageTypeId() : "");
				buf.writeUtf(payload.weaponId() != null ? payload.weaponId() : "");
				ServerPlayNetworking.send(player, DAMAGE_PACKET_ID, buf);
			}
		});

		DamageTrackerHelper.setAttackerResolver((victim, directSource, source) ->
			TaczCompat.tryGetTaczShooter(directSource));

		if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("tacz")) {
			try {
				Class<?> cls = Class.forName("damage.engine.compat.tacz.TaczFabricCompat");
				cls.getMethod("init").invoke(null);
			} catch (Throwable t) {
				LOGGER.warn("Failed to enable TaCZ compatibility: {}", t.toString());
			}
		}

		ServerTickEvents.END_SERVER_TICK.register(server ->
			DamageTrackerHelper.flushPendingDamage());

		LOGGER.info("Damage Engine initialized.");
	}
}
