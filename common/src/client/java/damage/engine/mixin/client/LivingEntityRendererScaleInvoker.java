package damage.engine.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 暴露 {@code LivingEntityRenderer#scale}（protected）给 {@code EntityIconRenderer} 读取体型缩放。
 * <p>
 * 26.2 起 NeoForge 端不能用 AT 把它改 public：原版多个子类（AvatarRenderer / SlimeRenderer /
 * CreeperRenderer …）以 protected 覆写该方法，基类被 AT 改 public 后 neoform 重编译原版源码会报
 * "attempting to assign weaker access privileges"。Mixin Invoker 不改可见性，双端通用。
 */
@Mixin(LivingEntityRenderer.class)
public interface LivingEntityRendererScaleInvoker {
    @Invoker("scale")
    void damageEngine$invokeScale(LivingEntityRenderState state, PoseStack poseStack);
}