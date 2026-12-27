package damage.engine;

import com.mojang.logging.LogUtils;
import damage.engine.util.DamageTrackerHelper;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Mod("damageengine")
public class DamageEngine {
	public static final String MOD_ID = "damageengine";
	public static final String MOD_VERSION = "2.2.4.1";
	public static final Logger LOGGER = LogUtils.getLogger();

	private static final Map<LivingEntity, DamageTrackerHelper.Snapshot> PRE_DAMAGE_SNAPS = new ConcurrentHashMap<>();

	public DamageEngine(IEventBus modEventBus, ModContainer modContainer) {
		LOGGER.info("Initializing Damage Engine...");

		DamageEngineConfig.getInstance().load();

		// 快照在 Pre 捕获：神化的属性伤害是 Incoming 内的嵌套 hurt，在 Incoming 捕获会被其覆盖而丢掉主伤害。
		NeoForge.EVENT_BUS.addListener((LivingIncomingDamageEvent event) ->
			PRE_DAMAGE_SNAPS.remove(event.getEntity()));

		NeoForge.EVENT_BUS.addListener((LivingDamageEvent.Pre event) -> {
			PRE_DAMAGE_SNAPS.remove(event.getEntity());
			PRE_DAMAGE_SNAPS.put(event.getEntity(),
				DamageTrackerHelper.capturePreDamage(event.getEntity(), event.getSource(), event.getNewDamage()));
		});

		NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, (LivingDamageEvent.Post event) -> {
			DamageTrackerHelper.Snapshot snap = PRE_DAMAGE_SNAPS.remove(event.getEntity());
			if (snap != null) {
				// LOWEST：待所有模组改完伤害后取结算后、未被剩余生命截断的最终伤害。
				DamageTrackerHelper.broadcastPostDamage(event.getEntity(), event.getSource(), snap, LOGGER,
					event.getInflictedDamage());
			}
		});

		// Flush any pending (merged) damage payload at the end of each server tick
		NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) ->
			DamageTrackerHelper.flushPendingDamage());
	}
}
