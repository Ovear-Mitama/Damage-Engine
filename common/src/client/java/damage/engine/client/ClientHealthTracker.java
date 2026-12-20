package damage.engine.client;

import damage.engine.DamageEngineClient;
import damage.engine.DamageEngineConfig;
import damage.engine.hud.indicator.DamageIndicator;
import damage.engine.hud.session.DamageSessionManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Client-side health tracker that detects damage by monitoring entity health changes.
 * Only active when the server does NOT have Damage Engine installed (client-only mode).
 * 
 * Limitations in client-only mode:
 * - Cannot identify attacker (cannot filter for player's own damage)
 * - Cannot detect critical hits
 * - Cannot detect projectile vs. melee attacks
 * - Damage indicator position is approximate (entity position)
 */
public class ClientHealthTracker {

    /**
     * Called by the client mixin when a living entity's health or absorption changes.
     * Only processes damage when in confirmed client-only mode.
     */
    public static void onEntityDamaged(LivingEntity entity, float damageAmount, boolean killed) {
        if (!DamageEngineClient.serverModChecked || DamageEngineClient.serverHasMod) {
            return;
        }

        DamageEngineConfig config = DamageEngineConfig.getInstance();
        if (!config.showDamage) return;

        // Check if player recently attacked this entity
        boolean isSelfDamage = ClientAttackTracker.getInstance().wasRecentlyAttacked(entity.getId());

        // Handle global damage indicators (damage caused by others)
        if (!isSelfDamage && config.showGlobalDamageIndicator) {
            // Calculate distance for culling
            Minecraft client = Minecraft.getInstance();
            if (client.player != null) {
                // 分项设置:玩家使用玩家显示距离,非玩家实体按实体规则(注册名/All)
                Float maxDist = config.resolveGlobalIndicatorDistance(entity);
                if (maxDist == null) {
                    return; // 该受害实体被屏蔽或未配置显示
                }
                double dx = entity.getX() - client.player.getX();
                double dy = entity.getY() - client.player.getY();
                double dz = entity.getZ() - client.player.getZ();
                double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);

                if (maxDist <= 0 || distance <= maxDist) {
                    Vec3 pos = DamageEngineClient.blendIndicatorPos(
                        entity.getX(),
                        entity.getY() + entity.getEyeHeight() * 0.6,
                        entity.getZ(),
                        entity.getId()
                    );

                    if (config.showDamageIndicator && damageAmount > 0) {
                        DamageIndicator.addIndicator(entity, pos.x, pos.y, pos.z,
                            damageAmount,
                            false,  // Cannot detect crit in client-only mode
                            false
                        );
                    }

                    if (config.showKillIndicator && killed) {
                        DamageIndicator.addIndicator(entity, pos.x, pos.y, pos.z,
                            damageAmount,
                            false,
                            true
                        );
                    }
                }
            }
            return; // Don't process further for global damage
        }

        // Only track damage for entities the player recently attacked (melee or projectile)
        if (!isSelfDamage) {
            return;
        }

        // 准星命中的实体交给会话判断(末影龙需从部件映射到本体),命中时强制切换信息面板目标
        Minecraft client = Minecraft.getInstance();
        Entity crosshair = client.hitResult instanceof EntityHitResult ehr ? ehr.getEntity() : null;
        // 没有准心实体（远程/爆炸等）：直接切换到本次受伤的目标
        boolean preferSwitchTarget = crosshair == null
            || DamageSessionManager.isSameVictim(crosshair, entity.getId());

        float distance = client.player != null
            ? damage.engine.hud.rating.CombatContext.distance(client.player, entity) : 0f;
        boolean unseen = killed && client.player != null
            && damage.engine.hud.rating.CombatContext.isHiddenFromPlayer(entity, client.player);
        DamageSessionManager.getInstance().addDamage(damageAmount, false, entity.getId(),
            preferSwitchTarget, killed, distance, unseen);

        // Blend indicator position toward crosshair hit point
        Vec3 pos = DamageEngineClient.blendIndicatorPos(
            entity.getX(),
            entity.getY() + entity.getEyeHeight() * 0.6,
            entity.getZ(),
            entity.getId()
        );

        // Add damage indicator using blended position, capped by the configured max distance
        if (client.player != null) {
            double maxDist = config.globalIndicatorMaxDistance;
            // 黑名单命中(如训练假人)时不再显示自身伤害跳字
            if (!config.isEntityBlocked(entity)
                && (maxDist <= 0 || pos.distanceToSqr(client.player.position()) <= maxDist * maxDist)) {
                String weaponId = heldItemId(client);
                if (config.showDamageIndicator && damageAmount > 0) {
                    DamageIndicator.addIndicator(entity, pos.x, pos.y, pos.z,
                        damageAmount,
                        false,  // Cannot detect crit in client-only mode
                        false,
                        false,
                        "",
                        weaponId
                    );
                }

                if (config.showKillIndicator && killed) {
                    DamageIndicator.addIndicator(entity, pos.x, pos.y, pos.z,
                        damageAmount,
                        false,
                        true,
                        false,
                        "",
                        weaponId
                    );
                }
            }
        }
    }

    private static String heldItemId(Minecraft client) {
        if (client.player == null) return "";
        net.minecraft.world.item.ItemStack stack = client.player.getMainHandItem();
        if (stack == null || stack.isEmpty()) return "";
        try {
            net.minecraft.resources.Identifier key = net.minecraft.core.registries.BuiltInRegistries.ITEM
                .getKey(stack.getItem());
            return key == null ? "" : key.toString();
        } catch (Exception ignored) {
            return "";
        }
    }
}
