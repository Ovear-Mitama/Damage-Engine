package damage.engine;

import com.mojang.logging.LogUtils;
import damage.engine.compat.tacz.TaczCompat;
import damage.engine.util.DamageTrackerHelper;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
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
	public static final String MOD_VERSION = "2.3.1.2027";
	public static final Logger LOGGER = LogUtils.getLogger();

	private static final Map<LivingEntity, DamageTrackerHelper.Snapshot> PRE_DAMAGE_SNAPS = new ConcurrentHashMap<>();

	public DamageEngine(IEventBus modEventBus, ModContainer modContainer) {
		LOGGER.info("Initializing Damage Engine...");

		DamageEngineConfig.getInstance().load();

		// Mod compat: allow external mods (e.g. TACZ) to resolve the attacker from
		// the direct damage source (bullet). Reflection-based helper keeps this safe
		// whether TACZ is present or not.
		DamageTrackerHelper.setAttackerResolver((victim, directSource, source) ->
			TaczCompat.tryGetTaczShooter(directSource));
		LOGGER.info("TACZ compatibility attacker resolver registered.");

		// TaCZ (NeoForge port) compatibility (headshot -> crit). Only when TaCZ is installed.
		// Reflective call: TaczNeoCompat may be excluded from the build when the TaCZ
		// jar is unavailable (see build.gradle), so a hard reference would break it.
		if (ModList.get().isLoaded("tacz")) {
			try {
				Class<?> cls = Class.forName("damage.engine.compat.tacz.TaczNeoCompat");
				cls.getMethod("init").invoke(null);
			} catch (Throwable t) {
				LOGGER.warn("Failed to enable TaCZ compatibility: {}", t.toString());
			}
		}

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
				DamageTrackerHelper.broadcastPostDamage(event.getEntity(), event.getSource(), snap, LOGGER, true,
					event.getNewDamage());
			}
		});

		// Flush any pending (merged) damage payload at the end of each server tick
		// (TACZ fires hurt() twice per hit, merged into one payload).
		NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) ->
			DamageTrackerHelper.flushPendingDamage());
	}
}
