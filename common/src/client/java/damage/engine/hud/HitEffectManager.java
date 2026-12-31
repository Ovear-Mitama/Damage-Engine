package damage.engine.hud;

import anima.api.AnimaApi;
import anima.client.world.ClipParticles;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import damage.engine.DamageEngineConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * 打击特效：命中时在命中位置播放 Anima 粒子剪辑，并可选地绘制一张世界图片
 * （png / gif / apng）。支持按武器 ID 覆盖全局配置。
 *
 * 渲染由 Anima 的世界渲染钩子驱动，因此不需要额外的 tick 注册。
 */
public final class HitEffectManager {

    private static final Logger LOGGER = LoggerFactory.getLogger("damage-engine");
    private static final float BASE_WORLD_SCALE = 0.025f;
    private static final int MAX_ACTIVE = 64;

    private static final List<ActiveEffect> ACTIVE = new ArrayList<>();
    private static final Map<String, AnimatedTexture> IMAGE_CACHE = new HashMap<>();

    private HitEffectManager() {
    }

    private static final class ActiveEffect {
        final double x, y, z;
        final long startNanos;
        final int durationMs;
        final ClipParticles clips;
        final ClipParticles.Player particles;
        final AnimatedTexture image;
        final float imageScale;

        ActiveEffect(double x, double y, double z, long startNanos, int durationMs,
                     ClipParticles clips, ClipParticles.Player particles,
                     AnimatedTexture image, float imageScale) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.startNanos = startNanos;
            this.durationMs = durationMs;
            this.clips = clips;
            this.particles = particles;
            this.image = image;
            this.imageScale = imageScale;
        }
    }

    /** 命中时调用（客户端，位置为跳字所用的命中点）。 */
    public static void spawn(double x, double y, double z, String weaponId) {
        DamageEngineConfig cfg = DamageEngineConfig.getInstance();
        if (!cfg.hitEffectEnabled) return;

        DamageEngineConfig.WeaponHitEffect weapon = cfg.resolveWeaponHitEffect(weaponId);
        String clipsJson = weapon != null && weapon.clips != null && !weapon.clips.isBlank()
            ? weapon.clips : cfg.hitEffectClips;
        String imageName = weapon != null && weapon.image != null && !weapon.image.isBlank()
            ? weapon.image : cfg.hitEffectImage;
        float imageScale = weapon != null && weapon.imageScale > 0f ? weapon.imageScale : cfg.hitEffectImageScale;
        int durationMs = weapon != null && weapon.durationMs > 0 ? weapon.durationMs : cfg.hitEffectDurationMs;
        if (durationMs <= 0) durationMs = 1000;

        ClipParticles template = null;
        ClipParticles.Player player = null;
        if (clipsJson != null && !clipsJson.isBlank()) {
            try {
                JsonElement el = JsonParser.parseString(clipsJson);
                if (el != null && el.isJsonArray()) {
                    template = ClipParticles.parse(el.getAsJsonArray());
                    if (!template.isEmpty()) {
                        player = template.newPlayer();
                        player.restart();
                    }
                }
            } catch (Exception e) {
                LOGGER.warn("Invalid hit effect clips: " + e.getMessage());
            }
        }

        AnimatedTexture image = null;
        if (imageName != null && !imageName.isBlank()) {
            String key = imageName.trim();
            image = IMAGE_CACHE.get(key);
            if (image == null) {
                image = AnimatedTexture.load(Minecraft.getInstance(), key, "hit_effect_");
                if (image != null) IMAGE_CACHE.put(key, image);
            }
        }

        if (player == null && image == null) return;
        if (ACTIVE.size() >= MAX_ACTIVE) ACTIVE.remove(0);
        ACTIVE.add(new ActiveEffect(x, y, z, System.nanoTime(), durationMs, template, player, image, imageScale));
    }

    /** Anima 世界渲染钩子。 */
    public static void renderWorld(PoseStack pose, MultiBufferSource buffers, Camera camera, float partialTick) {
        if (ACTIVE.isEmpty()) return;
        boolean reduceAnimations = DamageEngineConfig.getInstance().reduceAnimations;
        long now = System.nanoTime();
        Iterator<ActiveEffect> it = ACTIVE.iterator();
        while (it.hasNext()) {
            ActiveEffect fx = it.next();
            long elapsedMs = (now - fx.startNanos) / 1_000_000L;
            if (elapsedMs < 0L) { it.remove(); continue; }
            if (elapsedMs > fx.durationMs) {
                it.remove();
                continue;
            }
            if (fx.particles != null && !reduceAnimations) {
                fx.particles.emit(fx.x, fx.y, fx.z, (float) elapsedMs);
            }
            if (fx.image != null) {
                fx.image.tick();
                AnimaApi.drawWorldImage3D(buffers, camera, fx.image.id,
                    fx.x, fx.y, fx.z, fx.image.width, fx.image.height,
                    BASE_WORLD_SCALE * Math.max(0.01f, fx.imageScale), 0xFFFFFFFF, 1f);
            }
        }
    }

    /** 离开世界 / 配置重载时清理正在播放的特效。 */
    public static void clear() {
        ACTIVE.clear();
    }

    /** 资源重载后纹理句柄可能失效，清掉图片缓存强制重新加载。 */
    public static void clearImageCache() {
        IMAGE_CACHE.clear();
    }
}
