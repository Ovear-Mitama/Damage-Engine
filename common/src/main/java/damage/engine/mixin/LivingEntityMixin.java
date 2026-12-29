package damage.engine.mixin;

import damage.engine.util.DamageTrackerHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin extends Entity {
    private static final Logger LOGGER = LoggerFactory.getLogger("damage-engine-mixin");

    @Unique
    private DamageTrackerHelper.Snapshot damageEngine$snap;

    /** actuallyHurt 入口收到的伤害（模组与嵌套属性伤害已结算）。 */
    @Unique
    private float damageEngine$effectiveDamage = Float.NaN;

    public LivingEntityMixin(EntityType<?> type, Level world) {
        super(type, world);
    }

    @Inject(method = "hurt", at = @At("HEAD"), require = 0)
    private void onHurtHead(DamageSource source, float amount, CallbackInfoReturnable<Boolean> ci) {
        if (this.level().isClientSide()) return;
        if ((Object) this instanceof Player) return;

        // 仅清理残留快照：上一次 hurt 若被取消(未走到 RETURN)可能遗留旧快照。
        // 快照本体改到 actuallyHurt 捕获，见 onActuallyHurt。
        damageEngine$effectiveDamage = Float.NaN;
        damageEngine$snap = null;
    }

    @Inject(method = "actuallyHurt", at = @At("HEAD"), require = 0)
    private void onActuallyHurt(DamageSource source, float amount, CallbackInfo ci) {
        if (this.level().isClientSide()) return;
        if ((Object) this instanceof Player) return;

        // 快照在 actuallyHurt 捕获：此处位于 hurt 内所有模组改伤与嵌套属性伤害结算之后、
        // 吸收/生命扣减之前，与 NeoForge 侧 LivingDamageEvent.Pre 的时机一致。
        // 嵌套伤害各自在自己的 actuallyHurt 捕获并于自己的 hurt RETURN 消费，不会覆盖主伤害快照。
        damageEngine$effectiveDamage = amount;
        damageEngine$snap = DamageTrackerHelper.capturePreDamage((LivingEntity) (Object) this, source, amount);
    }

    @Inject(method = "hurt", at = @At("RETURN"), require = 0)
    private void onHurtReturn(DamageSource source, float amount, CallbackInfoReturnable<Boolean> ci) {
        if (this.level().isClientSide()) return;
        if ((Object) this instanceof Player) return;

        if (damageEngine$snap != null) {
            boolean accepted = ci.getReturnValue() != null && ci.getReturnValue();
            float effective = Float.isNaN(damageEngine$effectiveDamage)
                ? damageEngine$snap.sourceAmount() : damageEngine$effectiveDamage;
            DamageTrackerHelper.broadcastPostDamage((LivingEntity) (Object) this, source, damageEngine$snap, LOGGER,
                accepted, effective);
            damageEngine$snap = null;
            damageEngine$effectiveDamage = Float.NaN;
        }
    }
}
