package damage.engine.mixin.client;

import damage.engine.hud.DamageHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 26.4.1：Hud.extractRenderState / extractCameraOverlays 均改为单参 (GuiGraphicsExtractor)，
// DeltaTracker 改从 Minecraft 取。
@Mixin(Hud.class)
public class HudRenderMixin {

    // HUD 惯性要在原版 HUD 画之前算好,"整层 HUD"模式下还得先把偏移压进矩阵栈,
    // 这样后面所有层(原版 + Fabric HUD API 织进来的其它模组层)才会一起跟着让位。
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void damageEngine$updateInertia(GuiGraphicsExtractor guiGraphics, CallbackInfo ci) {
        DamageHud.INSTANCE.updateHudInertia();
        DamageHud.INSTANCE.beginGlobalShift(guiGraphics);
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void damageEngine$onHudRender(GuiGraphicsExtractor guiGraphics, CallbackInfo ci) {
        try {
            // 此时整层偏移(若有)还在栈上,DE 自己的 HUD 也就跟着走了
            DamageHud.INSTANCE.onHudRender(guiGraphics, Minecraft.getInstance().getDeltaTracker());
            // 伤害跳字不再画在 HUD 上：改为交给 Anima 在世界渲染阶段画真 3D 文字
            // （见 DamageIndicator.renderWorld，由 DamageEngineClient 注册到 AnimaApi.onWorldRender）
        } finally {
            DamageHud.INSTANCE.endGlobalShift(guiGraphics);
        }
    }

    // 暗角/传送门/望远镜这些是铺满整屏的渐变,属于屏幕特效而非 HUD。
    // 整屏渐变被平移几像素时感知上是"整个屏幕在晃",比 HUD 移动明显得多,所以这里抵消掉让位。
    @Inject(method = "extractCameraOverlays", at = @At("HEAD"))
    private void damageEngine$suspendShiftForScreenEffects(GuiGraphicsExtractor guiGraphics, CallbackInfo ci) {
        DamageHud.INSTANCE.suspendGlobalShift(guiGraphics);
    }

    @Inject(method = "extractCameraOverlays", at = @At("RETURN"))
    private void damageEngine$resumeShiftForScreenEffects(GuiGraphicsExtractor guiGraphics, CallbackInfo ci) {
        DamageHud.INSTANCE.resumeGlobalShift(guiGraphics);
    }
}