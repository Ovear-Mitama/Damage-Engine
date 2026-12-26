package damage.engine.mixin.client;

import damage.engine.hud.DamageHud;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class HudRenderMixin {

    @Inject(method = "render", at = @At("HEAD"))
    private void damageEngine$updateInertia(GuiGraphics guiGraphics, float partialTick, CallbackInfo ci) {
        DamageHud.INSTANCE.updateHudInertia();
        DamageHud.INSTANCE.beginGlobalShift(guiGraphics);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void damageEngine$onHudRender(GuiGraphics guiGraphics, float partialTick, CallbackInfo ci) {
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
        com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        try {
            DamageHud.INSTANCE.onHudRender(guiGraphics, partialTick);
        } finally {
            DamageHud.INSTANCE.endGlobalShift(guiGraphics);
        }
    }

    @Inject(method = "renderVignette", at = @At("HEAD"), require = 0)
    private void damageEngine$suspendShiftForVignette(GuiGraphics guiGraphics, net.minecraft.world.entity.Entity entity, CallbackInfo ci) {
        DamageHud.INSTANCE.suspendGlobalShift(guiGraphics);
    }

    @Inject(method = "renderVignette", at = @At("RETURN"), require = 0)
    private void damageEngine$resumeShiftForVignette(GuiGraphics guiGraphics, net.minecraft.world.entity.Entity entity, CallbackInfo ci) {
        DamageHud.INSTANCE.resumeGlobalShift(guiGraphics);
    }

    @Inject(method = "renderPortalOverlay", at = @At("HEAD"), require = 0)
    private void damageEngine$suspendShiftForPortal(GuiGraphics guiGraphics, float strength, CallbackInfo ci) {
        DamageHud.INSTANCE.suspendGlobalShift(guiGraphics);
    }

    @Inject(method = "renderPortalOverlay", at = @At("RETURN"), require = 0)
    private void damageEngine$resumeShiftForPortal(GuiGraphics guiGraphics, float strength, CallbackInfo ci) {
        DamageHud.INSTANCE.resumeGlobalShift(guiGraphics);
    }

    @Inject(method = "renderSpyglassOverlay", at = @At("HEAD"), require = 0)
    private void damageEngine$suspendShiftForSpyglass(GuiGraphics guiGraphics, float scale, CallbackInfo ci) {
        DamageHud.INSTANCE.suspendGlobalShift(guiGraphics);
    }

    @Inject(method = "renderSpyglassOverlay", at = @At("RETURN"), require = 0)
    private void damageEngine$resumeShiftForSpyglass(GuiGraphics guiGraphics, float scale, CallbackInfo ci) {
        DamageHud.INSTANCE.resumeGlobalShift(guiGraphics);
    }

    @Inject(method = "renderTextureOverlay", at = @At("HEAD"), require = 0)
    private void damageEngine$suspendShiftForTexture(GuiGraphics guiGraphics, net.minecraft.resources.ResourceLocation texture, float alpha, CallbackInfo ci) {
        DamageHud.INSTANCE.suspendGlobalShift(guiGraphics);
    }

    @Inject(method = "renderTextureOverlay", at = @At("RETURN"), require = 0)
    private void damageEngine$resumeShiftForTexture(GuiGraphics guiGraphics, net.minecraft.resources.ResourceLocation texture, float alpha, CallbackInfo ci) {
        DamageHud.INSTANCE.resumeGlobalShift(guiGraphics);
    }
}
