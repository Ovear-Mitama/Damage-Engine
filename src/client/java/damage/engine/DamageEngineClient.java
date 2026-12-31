package damage.engine;

import damage.engine.hud.session.DamageSessionManager;
import damage.engine.hud.indicator.DamageIndicator;
import damage.engine.hud.rating.RatingManager;
import damage.engine.network.DamagePayload;
import damage.engine.network.HandshakeAckPayload;
import damage.engine.network.HandshakePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DamageEngineClient implements ClientModInitializer {
    public static KeyMapping configKeyBinding;
    public static KeyMapping toggleHudKeyBinding;
    public static KeyMapping clearDamageKeyBinding;
    
    public static volatile boolean serverHasMod = false;
    public static volatile boolean serverModChecked = false;
    public static int joinCheckTicks = -1;
    
    public static final Logger LOGGER = LoggerFactory.getLogger("damage-engine");

    @Override
    public void onInitializeClient() {
        System.setProperty("java.awt.headless", "false");
        configKeyBinding = ClientKeybindings.configKeyBinding;
        toggleHudKeyBinding = ClientKeybindings.toggleHudKeyBinding;
        clearDamageKeyBinding = ClientKeybindings.clearDamageKeyBinding;
        KeyMapping.resetMapping();

        // 客户端命令：/damage_engine clear 清空当前伤害与评分数据
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(ClientCommands.literal("damage_engine")
                .then(ClientCommands.literal("clear").executes(ctx -> {
                    DamageSessionManager.getInstance().reset();
                    RatingManager.getInstance().reset();
                    DamageIndicator.clearAll();
                    ctx.getSource().sendFeedback(Component.translatable("command.damage-engine.cleared"));
                    return 1;
                }))));

        // 伤害跳字交给 Anima 在世界渲染阶段画真 3D 文字（有透视、随距离缩放、会被方块遮挡）
        anima.api.AnimaApi.onWorldRender(DamageIndicator::renderWorld);
        // 打击特效（粒子剪辑 + 世界图片）同样挂在 Anima 的世界渲染钩子上
        anima.api.AnimaApi.onWorldRender(damage.engine.hud.HitEffectManager::renderWorld);
        damage.engine.hud.HitEffectManager.init();
        damage.engine.hud.HitSoundManager.reloadAvailable();
        damage.engine.client.gui.AppearanceScreen.registerAnimationSource();

        // 进入服务器/世界时重置服务端 mod 检测状态；单机世界由 ClientTickMixin 直接标记
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            serverHasMod = false;
            serverModChecked = false;
            joinCheckTicks = 40;
            damage.engine.client.ClientDowngradeOverlay.reset();
            ClientPlayNetworking.send(new HandshakePayload());
        });

        // 服务端装了本模组时会回一个 ack
        ClientPlayNetworking.registerGlobalReceiver(HandshakeAckPayload.TYPE, (payload, context) -> {
            serverHasMod = true;
            serverModChecked = true;
        });

        // 离开世界时清掉降级警告，避免残留到下一次进入
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            damage.engine.client.ClientDowngradeOverlay.reset();
            damage.engine.hud.HitEffectManager.clear();
        });

        // 标准 Fabric API 接收 S2C 伤害包
        ClientPlayNetworking.registerGlobalReceiver(DamagePayload.TYPE, (payload, context) -> {
            if (!serverHasMod) {
                serverHasMod = true;
                serverModChecked = true;
            }

            Minecraft mc = Minecraft.getInstance();
            mc.execute(() -> {
                if (mc.level == null || mc.player == null) return;
                
                DamageEngineConfig config = DamageEngineConfig.getInstance();
                
                if (config.debugShowDamageInfo) {
                    DamagePayload dp = payload;
                    if (dp.debugInfo() != null && !dp.debugInfo().isEmpty()) {
                        mc.player.sendSystemMessage(
                            Component.literal("[DE Debug] ").withColor(0xB3EDC4)
                                .append(Component.literal(dp.debugInfo()).withColor(0xFFFFFF))
                        );
                    }
                    mc.player.sendSystemMessage(
                        Component.literal("[DE Debug] ").withColor(0xB3EDC4)
                            .append(Component.literal("伤害: " + String.format("%.1f", dp.amount()) 
                            + (dp.isCrit() ? " 暴击" : "") + " | 实体: " + dp.entityId()
                            + " | 投射物: " + (dp.isProjectile() ? "是" : "否")
                            + " | 伤害类型: " + (dp.damageTypeId() != null && !dp.damageTypeId().isEmpty() ? dp.damageTypeId() : "-")).withColor(0xFFFFFF))
                    );
                }

                DamagePayload dp = payload;
                boolean isSelfDamage = dp.attackerId() == mc.player.getId();

                // Handle global damage indicators (damage caused by others)
                if (!isSelfDamage && config.showGlobalDamageIndicator) {
                    // Skip if attacker is invisible
                    if (dp.attackerId() > 0 && mc.level != null) {
                        net.minecraft.world.entity.Entity attackerEntity = mc.level.getEntity(dp.attackerId());
                        if (attackerEntity instanceof net.minecraft.world.entity.LivingEntity le && le.isInvisible()) {
                            return;
                        }
                    }

                    // 分项设置:玩家使用玩家显示距离,非玩家实体按实体规则(注册名/All);
                    // 感知过滤开启时,只有"看不见且听不见"的受害生物才隐藏跳字
                    net.minecraft.world.entity.Entity victim = dp.entityId() > 0 && mc.level != null
                        ? mc.level.getEntity(dp.entityId()) : null;
                    if (damage.engine.client.GlobalDamageFilter.shouldShow(config, mc, victim, dp.posX(), dp.posY(), dp.posZ())) {
                        if (config.showDamageIndicator && dp.amount() > 0) {
                            Vec3 pos = blendIndicatorPos(dp.posX(), dp.posY(), dp.posZ(), dp.entityId());
                            DamageIndicator.addIndicator(victim, pos.x, pos.y, pos.z,
                                dp.amount(), dp.isCrit(), false, false, dp.damageTypeId(), dp.weaponId());
                        }
                        if (config.showKillIndicator && dp.killed()) {
                            Vec3 pos = blendIndicatorPos(dp.posX(), dp.posY(), dp.posZ(), dp.entityId());
                            DamageIndicator.addIndicator(victim, pos.x, pos.y, pos.z,
                                dp.amount(), false, true, false, dp.damageTypeId(), dp.weaponId());
                        }
                    }
                }

                // Only process self damage for session tracking
                if (!isSelfDamage) {
                    if (config.recordOtherPlayers) {
                        DamageSessionManager.getInstance().addOtherPlayerDamage(dp.amount(), dp.isCrit(), dp.attackerId());
                    }
                    return;
                }
                
                // 准星命中的实体交给会话判断(末影龙需从部件映射到本体),命中时强制切换信息面板目标
                net.minecraft.world.entity.Entity crosshair = mc.hitResult instanceof EntityHitResult ehr
                    ? ehr.getEntity() : null;
                boolean preferSwitchTarget = DamageSessionManager.isSameVictim(crosshair, dp.entityId());
                // 远程命中通常超出准心拾取距离，准心命中的不是受害实体；
                // 这类伤害直接切换信息面板目标，否则第二箭会一直停留在第一个目标上。
                if (dp.isProjectile()) {
                    preferSwitchTarget = true;
                }

                net.minecraft.world.entity.Entity selfVictim = dp.entityId() > 0 && mc.level != null
                    ? mc.level.getEntity(dp.entityId()) : null;
                float distance = (selfVictim != null && mc.player != null)
                    ? (float) Math.sqrt(mc.player.distanceToSqr(selfVictim)) : 0f;
                boolean unseen = dp.killed() && selfVictim != null && mc.player != null
                    && damage.engine.hud.rating.CombatContext.isHiddenFromPlayer(selfVictim, mc.player);

                DamageSessionManager.getInstance().addDamage(dp.amount(), dp.isCrit(), dp.entityId(),
                    preferSwitchTarget, dp.killed(), distance, unseen);
                
                Vec3 pos = blendIndicatorPos(dp.posX(), dp.posY(), dp.posZ(), dp.entityId());
                double maxDist = config.globalIndicatorMaxDistance;
                damage.engine.hud.HitEffectManager.spawn(pos.x, pos.y, pos.z, dp.weaponId());
                damage.engine.hud.HitSoundManager.play(pos.x, pos.y, pos.z, dp.weaponId());
                // 黑名单命中(如训练假人)时不再显示自身伤害跳字
                if (!config.isEntityBlocked(selfVictim)
                    && (maxDist <= 0 || pos.distanceToSqr(mc.player.position()) <= maxDist * maxDist)) {
                    if (config.showDamageIndicator && dp.amount() > 0) {
                        DamageIndicator.addIndicator(selfVictim, pos.x, pos.y, pos.z,
                            dp.amount(), dp.isCrit(), false, false, dp.damageTypeId(), dp.weaponId());
                    }
                    if (config.showKillIndicator && dp.killed()) {
                        DamageIndicator.addIndicator(selfVictim, pos.x, pos.y, pos.z,
                            dp.amount(), false, true, false, dp.damageTypeId(), dp.weaponId());
                    }
                }
            });
        });
    }
    
    public static Vec3 blendIndicatorPos(double baseX, double baseY, double baseZ, int entityId) {
        return damage.engine.client.IndicatorPos.blend(baseX, baseY, baseZ, entityId);
    }
}
