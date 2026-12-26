package damage.engine.network;

import damage.engine.DamageEngineClient;
import damage.engine.DamageEngineConfig;
import damage.engine.hud.indicator.DamageIndicator;
import damage.engine.hud.session.DamageSessionManager;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public final class ClientPacketHandler {
    private ClientPacketHandler() {}

    public static void sendHandshakeToServer() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != null
            && NetworkHandler.isRemotePresent(mc.getConnection().getConnection())) {
            NetworkHandler.sendHandshake();
        }
    }

    public static void handleHandshakeAck() {
        DamageEngineClient.serverHasMod = true;
        DamageEngineClient.serverModChecked = true;
    }

    public static void handleDamage(DamagePayload payload) {
        if (!DamageEngineClient.serverHasMod) {
            DamageEngineClient.serverHasMod = true;
            DamageEngineClient.serverModChecked = true;
            damage.engine.client.ClientDowngradeOverlay.reset();
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;

        DamageEngineConfig config = DamageEngineConfig.getInstance();

        if (config.debugShowDamageInfo) {
            if (payload.debugInfo() != null && !payload.debugInfo().isEmpty()) {
                mc.player.displayClientMessage(
                    Component.literal("[DE Debug] ").withStyle(s -> s.withColor(0xB3EDC4))
                        .append(Component.literal(payload.debugInfo()).withStyle(s -> s.withColor(0xFFFFFF))),
                    false
                );
            }
            mc.player.displayClientMessage(
                Component.literal("[DE Debug] ").withStyle(s -> s.withColor(0xB3EDC4))
                    .append(Component.literal("伤害: " + String.format("%.1f", payload.amount())
                    + (payload.isCrit() ? " 暴击" : "") + " | 实体: " + payload.entityId()
                    + " | 投射物: " + (payload.isProjectile() ? "是" : "否")
                    + " | 伤害类型: " + (payload.damageTypeId() != null && !payload.damageTypeId().isEmpty() ? payload.damageTypeId() : "-")).withStyle(s -> s.withColor(0xFFFFFF))),
                false
            );
        }

        boolean isSelfDamage = payload.attackerId() == mc.player.getId();

        if (!isSelfDamage && config.showGlobalDamageIndicator) {
            if (payload.attackerId() > 0 && mc.level != null) {
                net.minecraft.world.entity.Entity attackerEntity = mc.level.getEntity(payload.attackerId());
                if (attackerEntity instanceof net.minecraft.world.entity.LivingEntity le && le.isInvisible()) {
                    return;
                }
            }

            net.minecraft.world.entity.Entity victim = payload.entityId() > 0 && mc.level != null
                ? mc.level.getEntity(payload.entityId()) : null;
            if (damage.engine.client.GlobalDamageFilter.shouldShow(config, mc, victim, payload.posX(), payload.posY(), payload.posZ())) {
                if (config.showDamageIndicator && payload.amount() > 0) {
                    Vec3 pos = DamageEngineClient.blendIndicatorPos(payload.posX(), payload.posY(), payload.posZ(), payload.entityId());
                    DamageIndicator.addIndicator(victim, pos.x, pos.y, pos.z,
                        payload.amount(), payload.isCrit(), false, false, payload.damageTypeId(), payload.weaponId());
                }
                if (config.showKillIndicator && payload.killed()) {
                    Vec3 pos = DamageEngineClient.blendIndicatorPos(payload.posX(), payload.posY(), payload.posZ(), payload.entityId());
                    DamageIndicator.addIndicator(victim, pos.x, pos.y, pos.z,
                        payload.amount(), false, true, false, payload.damageTypeId(), payload.weaponId());
                }
            }
        }

        if (!isSelfDamage) {
            if (config.recordOtherPlayers) {
                DamageSessionManager.getInstance().addOtherPlayerDamage(payload.amount(), payload.isCrit(), payload.attackerId());
            }
            return;
        }

        boolean preferSwitchTarget = false;
        try {
            if (mc.hitResult instanceof EntityHitResult ehr) {
                preferSwitchTarget = ehr.getEntity() != null && ehr.getEntity().getId() == payload.entityId();
            }
        } catch (Exception ignored) {}
        if (payload.isProjectile()) {
            preferSwitchTarget = true;
        }

        net.minecraft.world.entity.Entity selfVictim = payload.entityId() > 0 && mc.level != null
            ? mc.level.getEntity(payload.entityId()) : null;
        float distance = (selfVictim != null && mc.player != null)
            ? (float) Math.sqrt(mc.player.distanceToSqr(selfVictim)) : 0f;
        boolean unseen = payload.killed() && selfVictim != null && mc.player != null
            && damage.engine.hud.rating.CombatContext.isHiddenFromPlayer(selfVictim, mc.player);

        DamageSessionManager.getInstance().addDamage(payload.amount(), payload.isCrit(), payload.entityId(),
            preferSwitchTarget, payload.killed(), distance, unseen);

        Vec3 pos = DamageEngineClient.blendIndicatorPos(payload.posX(), payload.posY(), payload.posZ(), payload.entityId());
        double maxDist = config.globalIndicatorMaxDistance;
        if (!config.isEntityBlocked(selfVictim)
            && (maxDist <= 0 || pos.distanceToSqr(mc.player.position()) <= maxDist * maxDist)) {
            if (config.showDamageIndicator && payload.amount() > 0) {
                DamageIndicator.addIndicator(selfVictim, pos.x, pos.y, pos.z,
                    payload.amount(), payload.isCrit(), false, false, payload.damageTypeId(), payload.weaponId());
            }
            if (config.showKillIndicator && payload.killed()) {
                DamageIndicator.addIndicator(selfVictim, pos.x, pos.y, pos.z,
                    payload.amount(), false, true, false, payload.damageTypeId(), payload.weaponId());
            }
        }
    }
}
