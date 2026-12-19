package damage.engine.mixin;

import damage.engine.util.DamageTrackerHelper;
import net.minecraft.server.level.ServerLevel;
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
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin extends Entity {
    private static final Logger LOGGER = LoggerFactory.getLogger("damage-engine-mixin");

    @Unique
    private DamageTrackerHelper.Snapshot damageEngine$snap;

    @Unique
    private float damageEngine$effectiveDamage;

    public LivingEntityMixin(EntityType<?> type, Level world) {
        super(type, world);
    }

    @Inject(method = "hurtServer", at = @At("HEAD"), require = 0)
    private void onHurtHead(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> ci) {
        if (this.level().isClientSide()) return;
        if ((Object) this instanceof Player) return;

        damageEngine$effectiveDamage = 0f;
        damageEngine$snap = DamageTrackerHelper.capturePreDamage((LivingEntity) (Object) this, source, amount);
    }

    @ModifyArg(
        method = "actuallyHurt",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"),
        index = 0,
        require = 0
    )
    private float damageEngine$captureEffectiveDamage(float newHealth) {
        if (!this.level().isClientSide() && !((Object) this instanceof Player)) {
            damageEngine$effectiveDamage = ((LivingEntity) (Object) this).getHealth() - newHealth;
        }
        return newHealth;
    }

    @Inject(method = "hurtServer", at = @At("RETURN"), require = 0)
    private void onHurtReturn(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> ci) {
        if (this.level().isClientSide()) return;
        if ((Object) this instanceof Player) return;

        if (damageEngine$snap != null) {
            boolean accepted = ci.getReturnValue() != null && ci.getReturnValue();
            DamageTrackerHelper.broadcastPostDamage((LivingEntity) (Object) this, source, damageEngine$snap,
                LOGGER, accepted, damageEngine$effectiveDamage);
            damageEngine$snap = null;
        }
    }
}
