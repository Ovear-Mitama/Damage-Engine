package damage.engine;

import damage.engine.network.HandshakeAckPayload;
import damage.engine.network.HandshakePayload;
import damage.engine.util.DamageTrackerHelper;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DamageEngine implements ModInitializer {
	public static final String MOD_ID = "damage-engine";
	public static final String MOD_VERSION = "2.2.4.1";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LOGGER.info("Initializing Damage Engine...");
		DamageEngineConfig.getInstance().load();

		// codec 注册用 Fabric API
		PayloadTypeRegistry.clientboundPlay().register(
			damage.engine.network.DamagePayload.TYPE,
			damage.engine.network.DamagePayload.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(
			HandshakePayload.TYPE,
			HandshakePayload.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay().register(
			HandshakeAckPayload.TYPE,
			HandshakeAckPayload.STREAM_CODEC);
		ServerPlayNetworking.registerGlobalReceiver(HandshakePayload.TYPE, (payload, context) ->
			ServerPlayNetworking.send(context.player(), new HandshakeAckPayload()));

		// Flush any pending (merged) damage payload at the end of each server tick
		ServerTickEvents.END_SERVER_TICK.register(server ->
			DamageTrackerHelper.flushPendingDamage());

		LOGGER.info("Damage Engine initialized.");
	}
}
