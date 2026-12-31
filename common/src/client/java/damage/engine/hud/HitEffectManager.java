package damage.engine.hud;

import anima.api.AnimaApi;
import anima.client.world.ClipParticles;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import damage.engine.DamageEngineConfig;
import damage.engine.client.gui.AppearanceScreen;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 打击粒子：命中时在命中位置播放 Anima 剪辑（粒子剪辑 + 图片剪辑）。
 * 图片剪辑的图片名 / 缩放 / 时长都保存在 Anima 剪辑时间线里，不再有单独的配置项。
 *
 * 渲染由 Anima 的世界渲染钩子驱动，因此不需要额外的 tick 注册。
 */
public final class HitEffectManager {

    private static final Logger LOGGER = LoggerFactory.getLogger("damage-engine");
    private static final float BASE_WORLD_SCALE = 0.025f;
    private static final int MAX_ACTIVE = 64;

    private static final List<ActiveEffect> ACTIVE = new ArrayList<>();
    private static final Map<String, AnimatedTexture> IMAGE_CACHE = new HashMap<>();
    private static boolean imageSourceRegistered;

    static {
        ensureImageSource();
    }

    /** 客户端初始化时调用，确保 Anima 剪辑编辑器的图片源已注册（即使还没命中过）。 */
    public static void init() {
        ensureImageSource();
    }

    private static synchronized void ensureImageSource() {
        if (imageSourceRegistered) return;
        imageSourceRegistered = true;
        // Anima 剪辑编辑器里的「图片」剪辑通过这里解析纹理 / 弹出图片选择框
        AnimaApi.registerWorldImageSource(new AnimaApi.WorldImageSource() {
            @Override
            public AnimaApi.WorldImage resolve(String name) {
                AnimatedTexture tex = loadImage(name);
                return tex == null ? null : new TextureImage(tex);
            }

            @Override
            public void pick(Consumer<String> onPicked) {
                AppearanceScreen.pickHitEffectImage(onPicked);
            }
        });
    }

    private HitEffectManager() {
    }

    private record TextureImage(AnimatedTexture tex) implements AnimaApi.WorldImage {
        @Override
        public Identifier texture() {
            return tex.id;
        }

        @Override
        public int width() {
            return tex.width;
        }

        @Override
        public int height() {
            return tex.height;
        }

        @Override
        public void tick() {
            tex.tick();
        }
    }

    /** Anima 时间线里的一条「图片」剪辑（params.image / params.scale + 时间信息）。 */
    private record ImageClip(float startMs, float durationMs, float speed, String image, float scale) {
    }

    private record ActiveImage(ImageClip clip, AnimatedTexture texture) {
    }

    private static final class ActiveEffect {
        final double x, y, z;
        final long startNanos;
        final int durationMs;
        final ClipParticles.Player particles;
        final List<ActiveImage> images;

        ActiveEffect(double x, double y, double z, long startNanos, int durationMs,
                     ClipParticles.Player particles, List<ActiveImage> images) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.startNanos = startNanos;
            this.durationMs = durationMs;
            this.particles = particles;
            this.images = images;
        }
    }

    private static AnimatedTexture loadImage(String name) {
        if (name == null || name.isBlank()) return null;
        String key = name.trim();
        AnimatedTexture image = IMAGE_CACHE.get(key);
        if (image == null) {
            image = AnimatedTexture.load(Minecraft.getInstance(), key, "hit_effect_");
            if (image != null) IMAGE_CACHE.put(key, image);
        }
        return image;
    }

    private static float number(JsonObject o, String key, float fallback) {
        try {
            JsonElement e = o.get(key);
            return e == null || e.isJsonNull() ? fallback : e.getAsFloat();
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    /** 时间线上所有剪辑的最晚结束时间（毫秒），即整段演出的时长。 */
    private static float maxClipEnd(JsonArray clips) {
        float end = 0f;
        for (JsonElement el : clips) {
            if (!el.isJsonObject()) continue;
            JsonObject o = el.getAsJsonObject();
            float start = number(o, "start", 0f);
            float duration = Math.max(0f, number(o, "duration", 1000f));
            float speed = number(o, "speed", 1f);
            if (speed <= 0f) speed = 1f;
            end = Math.max(end, start + duration / speed);
        }
        return end;
    }

    private static List<ImageClip> parseImageClips(JsonArray clips) {
        List<ImageClip> out = new ArrayList<>();
        for (JsonElement el : clips) {
            if (!el.isJsonObject()) continue;
            JsonObject o = el.getAsJsonObject();
            JsonElement effect = o.get("effect");
            if (effect == null || effect.isJsonNull() || !"image".equals(effect.getAsString())) continue;
            float start = number(o, "start", 0f);
            float duration = Math.max(1f, number(o, "duration", 1000f));
            float speed = number(o, "speed", 1f);
            if (speed <= 0f) speed = 1f;
            String image = "";
            float scale = 1f;
            JsonElement paramsEl = o.get("params");
            if (paramsEl != null && paramsEl.isJsonPrimitive()) {
                try {
                    JsonElement parsed = JsonParser.parseString(paramsEl.getAsString());
                    if (parsed != null && parsed.isJsonObject()) {
                        JsonObject p = parsed.getAsJsonObject();
                        JsonElement img = p.get("image");
                        if (img != null && !img.isJsonNull()) image = img.getAsString().trim();
                        scale = Math.max(0.01f, number(p, "scale", 1f));
                    }
                } catch (RuntimeException ignored) {
                }
            }
            out.add(new ImageClip(start, duration, speed, image, scale));
        }
        return out;
    }

    /** 命中时调用（客户端，位置为跳字所用的命中点）。 */
    public static void spawn(double x, double y, double z, String weaponId) {
        DamageEngineConfig cfg = DamageEngineConfig.getInstance();
        if (!cfg.hitEffectEnabled) return;

        DamageEngineConfig.WeaponHitEffect weapon = cfg.resolveWeaponHitEffect(weaponId);
        String clipsJson = weapon != null && weapon.clips != null && !weapon.clips.isBlank()
            ? weapon.clips : cfg.hitEffectClips;
        if (clipsJson == null || clipsJson.isBlank()) return;

        ClipParticles.Player player = null;
        List<ActiveImage> images = new ArrayList<>();
        int durationMs = 0;
        try {
            JsonElement el = JsonParser.parseString(clipsJson);
            if (el != null && el.isJsonArray()) {
                JsonArray clips = el.getAsJsonArray();
                ClipParticles template = ClipParticles.parse(clips);
                if (!template.isEmpty()) {
                    player = template.newPlayer();
                    player.restart();
                }
                for (ImageClip clip : parseImageClips(clips)) {
                    if (clip.image().isEmpty()) continue;
                    AnimatedTexture tex = loadImage(clip.image());
                    if (tex != null) images.add(new ActiveImage(clip, tex));
                }
                durationMs = Math.round(maxClipEnd(clips));
            }
        } catch (Exception e) {
            LOGGER.warn("Invalid hit effect clips: " + e.getMessage());
        }

        if (player == null && images.isEmpty()) return;
        if (durationMs <= 0) durationMs = 1000;
        if (ACTIVE.size() >= MAX_ACTIVE) ACTIVE.remove(0);
        ACTIVE.add(new ActiveEffect(x, y, z, System.nanoTime(), durationMs, player, images));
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
            for (ActiveImage ai : fx.images) {
                ImageClip clip = ai.clip();
                float localMs = ((float) elapsedMs - clip.startMs()) * clip.speed();
                if (localMs < 0f || localMs > clip.durationMs()) continue;
                AnimatedTexture tex = ai.texture();
                tex.tick();
                AnimaApi.drawWorldImage3D(buffers, camera, tex.id,
                    fx.x, fx.y, fx.z, tex.width, tex.height,
                    BASE_WORLD_SCALE * clip.scale(), 0xFFFFFFFF, 1f);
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
