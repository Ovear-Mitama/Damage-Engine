package damage.engine.util;

import damage.engine.DamageEngineConfig;
import damage.engine.network.DamagePayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.util.Mth;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import org.slf4j.Logger;

import java.lang.reflect.Method;

/**
 * Shared damage tracking logic used by both server-side mixins and events.
 */
public class DamageTrackerHelper {

    public record Snapshot(float prevHealth, float prevAbsorption, boolean wasCrit,
                           int attackerId, double srcX, double srcY, double srcZ, boolean isProjectile,
                           float sourceAmount, String damageTypeId, String weaponId) {}

    // ---- Pending-damage merge: consecutive hurt() calls within the same tick
    // ---- against the same target by the same direct source are merged into one
    // ---- broadcast so players see a single damage float / history entry. ----
    private static int pendingTick = -1;
    private static int pendingTarget = -1;
    private static int pendingDirect = -1;
    private static boolean pending = false;
    private static ServerLevel pendingLevel = null;
    private static float pendingDamage = 0f;
    private static boolean pendingCrit = false;
    private static boolean pendingKilled = false;
    private static int pendingAttackerId = -1;
    private static String pendingDebug = "";
    private static double pendingX, pendingY, pendingZ;
    private static boolean pendingProjectile = false;
    private static String pendingDamageTypeId = "";
    private static String pendingWeaponId = "";

    public static java.util.function.Predicate<ServerPlayer> clientPayloadSupport = player -> true;

    private static Method criticalStrikeCritMethod;
    private static boolean criticalStrikeChecked;

    private static Method criticalStrikeCritMethod() {
        if (!criticalStrikeChecked) {
            criticalStrikeChecked = true;
            try {
                criticalStrikeCritMethod = DamageSource.class.getMethod("rng_isCritical");
            } catch (Throwable ignored) {
                criticalStrikeCritMethod = null;
            }
        }
        return criticalStrikeCritMethod;
    }

    private static boolean isCriticalStrikeCrit(DamageSource source) {
        Method method = criticalStrikeCritMethod();
        if (method == null) return false;
        try {
            return Boolean.TRUE.equals(method.invoke(source));
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Flushes the pending (merged) damage payload if any. Called from platform
     * server-tick hooks so the last hit of a session is never lost.
     */
    public static void flushPendingDamage() {
        if (!pending || pendingLevel == null) return;
        DamagePayload payload = new DamagePayload(pendingTarget, pendingDamage, pendingCrit,
            pendingAttackerId, pendingDebug,
            pendingX, pendingY, pendingZ, pendingProjectile, pendingKilled,
            pendingDamageTypeId, pendingWeaponId);

        ClientboundCustomPayloadPacket packet = new ClientboundCustomPayloadPacket(payload);
        for (ServerPlayer player : pendingLevel.players()) {
            if (clientPayloadSupport.test(player)) {
                player.connection.send(packet);
            }
        }

        pending = false;
        pendingLevel = null;
    }

    /**
     * Captures the entity's state before damage is applied.
     */
    public static Snapshot capturePreDamage(LivingEntity self, DamageSource source, float amount) {
        float prevHealth = self.getHealth();
        float prevAbsorption = self.getAbsorptionAmount();

        boolean hasCriticalStrike = criticalStrikeCritMethod() != null;
        boolean wasCrit = hasCriticalStrike && isCriticalStrikeCrit(source);
        if (!hasCriticalStrike && source.getEntity() instanceof Player attacker) {
            if (attacker.fallDistance > 0.0F && !attacker.onGround()
                && !attacker.onClimbable() && !attacker.isInWater()) {
                wasCrit = true;
            }
        }

        int attackerId = -1;
        Entity attacker = source.getEntity();
        Entity directSource = source.getDirectEntity();

        // For projectiles, use the owner as the real attacker
        if (attacker instanceof Projectile proj) {
            Entity owner = proj.getOwner();
            if (owner != null) {
                attacker = owner;
            }
        }

        if (attacker == null) {
            if (directSource instanceof OwnableEntity ownable) {
                attacker = ownable.getOwner();
            } else if (directSource instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal crystal) {
                if (crystal instanceof AttackerAccessor accessor) {
                    attacker = accessor.damageEngine$getAttacker();
                }
            }
        }

        if (attacker == null && (source.is(DamageTypes.ON_FIRE) || source.is(DamageTypes.IN_FIRE))) {
            // 阳光燃烧属于环境伤害:白天露天且未在水/雨中时不归属给最后攻击者,
            // 否则"打过一下的怪被太阳烧"会把这串燃烧跳伤全算成玩家造成的。
            if (!isSunlightBurn(self)) {
                attacker = self.getLastAttacker();
            }
        }

        if (attacker != null) {
            attackerId = attacker.getId();
        }

        boolean isProjectile = false;
        double srcX, srcY, srcZ;

        // Treat any projectile as a "bow-like" hit so guns (and other projectile
        // sources) use the same handling as bows.
        boolean projectileLike = directSource instanceof Projectile && !(directSource instanceof AbstractThrownPotion);

        if (projectileLike) {
            isProjectile = true;
            // Clamp the projectile hit point into the victim's AABB so the float
            // stays on the victim no matter where the projectile reports its position.
            AABB box = self.getBoundingBox();
            srcX = Math.clamp(directSource.getX(), box.minX, box.maxX);
            srcY = Math.clamp(directSource.getY(), box.minY, box.maxY);
            srcZ = Math.clamp(directSource.getZ(), box.minZ, box.maxZ);
        } else if (attacker != null) {
            AABB box = self.getBoundingBox();
            srcX = Math.clamp(attacker.getX(), box.minX, box.maxX);
            srcY = (box.minY + box.maxY) * 0.5;
            srcZ = Math.clamp(attacker.getZ(), box.minZ, box.maxZ);
        } else {
            AABB box = self.getBoundingBox();
            srcX = self.getX();
            srcY = (box.minY + box.maxY) * 0.5;
            srcZ = self.getZ();
        }

        String damageTypeId = "";
        try {
            net.minecraft.core.Holder<net.minecraft.world.damagesource.DamageType> holder = source.typeHolder();
            java.util.Optional<net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType>> key =
                holder.unwrapKey();
            if (key.isPresent()) {
                damageTypeId = key.get().identifier().toString();
            } else {
                damageTypeId = source.type().msgId();
            }
        } catch (Exception ignored) {
        }

        String weaponId = "";
        if (attacker instanceof LivingEntity livingAttacker) {
            net.minecraft.world.item.ItemStack held = livingAttacker.getMainHandItem();
            if (held != null && !held.isEmpty()) {
                try {
                    net.minecraft.resources.Identifier itemKey = net.minecraft.core.registries.BuiltInRegistries.ITEM
                        .getKey(held.getItem());
                    if (itemKey != null) weaponId = itemKey.toString();
                } catch (Exception ignored) {
                }
            }
        }

        return new Snapshot(prevHealth, prevAbsorption, wasCrit, attackerId, srcX, srcY, srcZ, isProjectile,
            amount, damageTypeId, weaponId);
    }

    /**
     * Calculates actual damage and broadcasts the payload after damage is applied.
     */
    public static void broadcastPostDamage(LivingEntity self, DamageSource source, Snapshot snap, Logger logger) {
        broadcastPostDamage(self, source, snap, logger, false, snap.sourceAmount);
    }

    /**
     * @param effectiveDamage 结算后的最终伤害（护甲/附魔/药水/减伤均已扣完，但未被剩余生命截断）。
     *                        NeoForge 传入 LivingDamageEvent.Post#getInflictedDamage()。
     */
    public static void broadcastPostDamage(LivingEntity self, DamageSource source, Snapshot snap, Logger logger,
        float effectiveDamage) {
        broadcastPostDamage(self, source, snap, logger, true, effectiveDamage);
    }

    public static void broadcastPostDamage(LivingEntity self, DamageSource source, Snapshot snap, Logger logger,
        boolean hurtAccepted, float effectiveDamage) {
        float currentHealth = self.getHealth();
        float currentAbsorption = self.getAbsorptionAmount();
        float healthLost = snap.prevHealth - currentHealth;
        float absorptionLost = snap.prevAbsorption - currentAbsorption;
        float actualDamage = healthLost + absorptionLost;

        if (actualDamage <= 0f && hurtAccepted) {
            actualDamage = effectiveDamage;
        }

        // Crit is determined server-side (melee crit).
        boolean crit = snap.wasCrit;

        String debugInfo = "";
        if (DamageEngineConfig.getInstance().debugMode) {
            String attackerName = source.type().msgId();
            if (snap.attackerId != -1 && self.level() instanceof ServerLevel serverWorld) {
                Entity attacker = serverWorld.getEntity(snap.attackerId);
                if (attacker != null) {
                    attackerName = attacker.getName().getString();
                }
            }
            debugInfo = String.format("%s 造成伤害%.1f 伤害对象 %s",
            attackerName, actualDamage, self.getName().getString());
            logger.info(debugInfo);
        }

        boolean killed = (!self.isAlive() || self.getHealth() <= 0f) && snap.prevHealth > 0f;

        // 原版会把伤害截断到目标剩余生命,所以满血打死一只 20 血的怪永远只显示 20。
        // 开启"伤害溢出显示"后改用结算后的最终伤害：不能用 hurt() 的原始入伤，
        // 否则护甲/附魔/药水/韧性等减伤尚未生效，显示值会虚高。
        if ((actualDamage > 0 || killed) && DamageEngineConfig.getInstance().showDamageOverflow) {
            actualDamage = Math.max(effectiveDamage, actualDamage);
        }

        if ((actualDamage > 0 || killed) && self.level() instanceof ServerLevel sw) {
            int tick = (int) sw.getGameTime();
            int directId = source.getDirectEntity() != null ? source.getDirectEntity().getId() : -1;
            int targetId = self.getId();

            // Same tick + same level + same direct source + same target: this is a
            // repeated hurt() of the same hit. Merge the damage into the pending
            // payload instead of broadcasting duplicates. pendingLevel identity
            // guards against cross-dimension id reuse.
            if (pending && pendingTick == tick && pendingLevel == sw
                && pendingTarget == targetId && pendingDirect == directId) {
                pendingDamage += actualDamage;
                pendingCrit |= crit;
                pendingKilled |= killed;
                return;
            }

            // Different hit: flush whatever was pending, then start a new one.
            flushPendingDamage();
            pending = true;
            pendingTick = tick;
            pendingTarget = targetId;
            pendingDirect = directId;
            pendingLevel = sw;
            pendingDamage = actualDamage;
            pendingCrit = crit;
            pendingKilled = killed;
            pendingAttackerId = snap.attackerId;
            pendingDebug = debugInfo;
            pendingX = snap.srcX;
            pendingY = snap.srcY;
            pendingZ = snap.srcZ;
            pendingProjectile = snap.isProjectile;
            pendingDamageTypeId = snap.damageTypeId;
            pendingWeaponId = snap.weaponId;
        }
    }

    /**
     * 判断该生物的燃烧是否更可能来自阳光(而非玩家点火)。
     * 条件:白天、露天、未在水/雨中、且不免疫火焰。
     */
    private static boolean isSunlightBurn(LivingEntity self) {
        try {
            if (!self.fireImmune()) {
                return self.level().isBrightOutside()
                    && !self.isInWaterOrRain()
                    && self.level().canSeeSky(net.minecraft.core.BlockPos.containing(self.getX(), self.getEyeY(), self.getZ()));
            }
        } 
        catch (Exception ignored) {  }
        return false;
    }
}
