package damage.engine;

import com.mojang.logging.LogUtils;
import damage.engine.compat.tacz.TaczCompat;
import damage.engine.network.NetworkHandler;
import damage.engine.util.DamageTrackerHelper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Mod("damageengine")
public class DamageEngine {
	public static final String MOD_ID = "damageengine";
	public static final String MOD_VERSION = "2.3.0";
	public static final Logger LOGGER = LogUtils.getLogger();

	private static final Map<Integer, DamageTrackerHelper.Snapshot> PRE_DAMAGE_SNAPS = new ConcurrentHashMap<>();
	private static final Map<Integer, net.minecraft.world.damagesource.DamageSource> PRE_DAMAGE_SOURCES = new ConcurrentHashMap<>();
	private static final Map<Integer, net.minecraft.server.level.ServerLevel> PRE_DAMAGE_LEVELS = new ConcurrentHashMap<>();
	private static final Map<Integer, Float> EFFECTIVE_DAMAGE = new ConcurrentHashMap<>();

	public DamageEngine() {
		LOGGER.info("Initializing Damage Engine (Forge 1.20.1)...");

		DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
			org.spongepowered.asm.mixin.Mixins.addConfiguration("damage-engine.dummy.mixins.json"));

		DamageEngineConfig.getInstance().load();

		NetworkHandler.init();

		DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> new DamageEngineClient());

		DamageTrackerHelper.setAttackerResolver((victim, directSource, source) ->
			TaczCompat.tryGetTaczShooter(directSource));

		try {
			Class.forName("com.tacz.guns.api.event.common.EntityHurtByGunEvent$Pre");
			damage.engine.compat.tacz.TaczForgeCompat.register(MinecraftForge.EVENT_BUS);
			LOGGER.info("TaCZ headshot event hook registered.");
		} catch (Throwable t) {
		}

		try {
			Class.forName("yesman.epicfight.main.EpicFightMod");
			MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, (LivingHurtEvent event) -> {
				int id = event.getEntity().getId();
				if (PRE_DAMAGE_SNAPS.containsKey(id)) {
					PRE_DAMAGE_SNAPS.put(id,
						DamageTrackerHelper.capturePreDamage(event.getEntity(), event.getSource(), event.getAmount()));
				}
			});
			LOGGER.info("Epic Fight compatibility handler registered.");
		} catch (Throwable t) {
		}

		MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (LivingHurtEvent event) -> {
			if (event.getEntity().level() instanceof net.minecraft.server.level.ServerLevel sl) {
				int id = event.getEntity().getId();
				PRE_DAMAGE_LEVELS.put(id, sl);
				PRE_DAMAGE_SOURCES.put(id, event.getSource());
				PRE_DAMAGE_SNAPS.putIfAbsent(id,
					DamageTrackerHelper.capturePreDamage(event.getEntity(), event.getSource(), event.getAmount()));
			}
		});

		MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, (LivingDamageEvent event) -> {
			if (!(event.getEntity().level() instanceof net.minecraft.server.level.ServerLevel)) return;
			int id = event.getEntity().getId();
			if (PRE_DAMAGE_SNAPS.containsKey(id)) {
				EFFECTIVE_DAMAGE.merge(id, event.getAmount(), Float::sum);
			}
		});

		MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ServerTickEvent event) -> {
			if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
			if (!PRE_DAMAGE_SNAPS.isEmpty()) {
				for (Integer id : new ArrayList<>(PRE_DAMAGE_SNAPS.keySet())) {
					DamageTrackerHelper.Snapshot snap = PRE_DAMAGE_SNAPS.remove(id);
					net.minecraft.world.damagesource.DamageSource source = PRE_DAMAGE_SOURCES.remove(id);
					net.minecraft.server.level.ServerLevel level = PRE_DAMAGE_LEVELS.remove(id);
					Float effective = EFFECTIVE_DAMAGE.remove(id);
					if (snap == null || level == null || source == null) continue;
					net.minecraft.world.entity.Entity e = level.getEntity(id);
					if (e instanceof net.minecraft.world.entity.LivingEntity le) {
						DamageTrackerHelper.broadcastPostDamage(le, source, snap, LOGGER, true,
							effective != null ? effective : snap.sourceAmount());
					}
				}
			}
			DamageTrackerHelper.flushPendingDamage();
		});
	}
}
