package damage.engine.hud.indicator;

import anima.client.world.WorldText3D;
import damage.engine.DamageEngineConfig;
import damage.engine.hud.AnimatedTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class IndicatorTextureRenderer {
    private static final Map<String, AnimatedTexture> GLYPHS = new HashMap<>();
    private static String cacheKey = null;
    private static long lastRefreshMs = 0L;

    private IndicatorTextureRenderer() {
    }

    public static boolean canRender(String text) {
        if (!DamageEngineConfig.getInstance().indicatorTextureEnabled || text == null || text.isEmpty()) return false;
        refreshCache();
        for (int i = 0; i < text.length(); i++) {
            if (glyphFor(text.charAt(i)) == null) return false;
        }
        return true;
    }

    public static float measureWidth(String text, float scale) {
        if (text == null || text.isEmpty()) return 0f;
        Layout layout = layout(text, scale, true);
        return layout == null ? 0f : layout.totalWidth;
    }

    public static float measureHeight(String text, float scale) {
        if (text == null || text.isEmpty()) return 0f;
        Layout layout = layout(text, scale, true);
        return layout == null ? 0f : layout.maxHeight;
    }

    private static AnimatedTexture glyphFor(char ch) {
        DamageEngineConfig config = DamageEngineConfig.getInstance();
        if (config.indicatorCharacterTextures == null) return null;
        for (DamageEngineConfig.CharacterTexture ct : config.indicatorCharacterTextures) {
            if (ct == null || ct.character == null || ct.character.isEmpty()) continue;
            if (ct.character.charAt(0) != ch) continue;
            if (ct.imageFile == null || ct.imageFile.trim().isEmpty()) return null;
            String file = ct.imageFile.trim();
            AnimatedTexture glyph = GLYPHS.get(file);
            if (glyph == null) {
                glyph = AnimatedTexture.load(Minecraft.getInstance(), file, "indicator_glyph_");
                if (glyph != null) GLYPHS.put(file, glyph);
            }
            return glyph;
        }
        return null;
    }

    private static void refreshCache() {
        long now = System.currentTimeMillis();
        if (now - lastRefreshMs < 500L) return;
        lastRefreshMs = now;
        DamageEngineConfig config = DamageEngineConfig.getInstance();
        StringBuilder key = new StringBuilder(config.indicatorTextureEnabled ? "1" : "0");
        if (config.indicatorCharacterTextures != null) {
            for (DamageEngineConfig.CharacterTexture ct : config.indicatorCharacterTextures) {
                if (ct == null) continue;
                key.append('|').append(ct.character).append('=').append(ct.imageFile);
                File f = imageFile(ct.imageFile);
                if (f != null && f.exists()) key.append('@').append(f.lastModified());
            }
        }
        String newKey = key.toString();
        if (newKey.equals(cacheKey)) return;
        cacheKey = newKey;
        GLYPHS.clear();
    }

    private static File imageFile(String name) {
        return DamageEngineConfig.resolveImageFile(Minecraft.getInstance().gameDirectory, name);
    }

    private static float gapSpacing(char ch) {
        DamageEngineConfig config = DamageEngineConfig.getInstance();
        float base = config.indicatorTextureSpacing;
        if (config.indicatorCharacterTextures != null) {
            for (DamageEngineConfig.CharacterTexture ct : config.indicatorCharacterTextures) {
                if (ct == null || ct.character == null || ct.character.isEmpty()) continue;
                if (ct.character.charAt(0) == ch) return base + ct.spacing;
            }
        }
        return base;
    }

    private static float charOffsetY(char ch) {
        DamageEngineConfig config = DamageEngineConfig.getInstance();
        if (config.indicatorCharacterTextures != null) {
            for (DamageEngineConfig.CharacterTexture ct : config.indicatorCharacterTextures) {
                if (ct == null || ct.character == null || ct.character.isEmpty()) continue;
                if (ct.character.charAt(0) == ch) return ct.offsetY;
            }
        }
        return 0f;
    }

    private static float charScale(char ch) {
        DamageEngineConfig config = DamageEngineConfig.getInstance();
        if (config.indicatorCharacterTextures != null) {
            for (DamageEngineConfig.CharacterTexture ct : config.indicatorCharacterTextures) {
                if (ct == null || ct.character == null || ct.character.isEmpty()) continue;
                if (ct.character.charAt(0) == ch) {
                    return ct.scale > 0f ? Mth.clamp(ct.scale, 0.1f, 4f) : 1f;
                }
            }
        }
        return 1f;
    }

    private static final class Layout {
        int[] widths;
        int[] heights;
        float[] gaps;
        int maxHeight;
        float totalWidth;
    }

    private static Layout layout(String text, float scale, boolean allowFontFallback) {
        Font font = Minecraft.getInstance().font;
        int length = text.length();
        Layout layout = new Layout();
        layout.widths = new int[length];
        layout.heights = new int[length];
        layout.gaps = new float[length];
        for (int i = 0; i < length; i++) {
            String ch = String.valueOf(text.charAt(i));
            AnimatedTexture glyph = glyphFor(text.charAt(i));
            if (glyph == null && !allowFontFallback) return null;
            float glyphScale = scale * charScale(text.charAt(i));
            layout.widths[i] = glyph != null
                ? Math.max(1, Math.round(glyph.width * glyphScale))
                : Math.max(1, Math.round(font.width(ch) * glyphScale));
            layout.heights[i] = glyph != null
                ? Math.max(1, Math.round(glyph.height * glyphScale))
                : Math.max(1, Math.round(font.lineHeight * glyphScale));
            layout.maxHeight = Math.max(layout.maxHeight, layout.heights[i]);
            layout.totalWidth += layout.widths[i];
        }
        for (int i = 0; i < length - 1; i++) {
            layout.gaps[i] = gapSpacing(text.charAt(i)) * scale;
            layout.totalWidth += layout.gaps[i];
        }
        return layout;
    }

    public static void draw(GuiGraphics g, String text, float centerX, float centerY, int color,
                            float alpha, float scale, long timeMs) {
        draw(g, text, centerX, centerY, color, alpha, scale, timeMs, null);
    }

    public static void draw(GuiGraphics g, String text, float centerX, float centerY, int color,
                            float alpha, float scale, long timeMs, WorldText3D.Glyph[] glyphs) {
        if (!DamageEngineConfig.getInstance().indicatorTextureEnabled || text == null || text.isEmpty()) return;
        refreshCache();
        DamageEngineConfig config = DamageEngineConfig.getInstance();
        Layout layout = layout(text, scale, false);
        if (layout == null) return;

        float finalAlpha = Mth.clamp(alpha, 0f, 1f);
        if (finalAlpha <= 0.02f) return;

        int length = text.length();
        boolean animated = glyphs != null && glyphs.length == length;
        float x = centerX - layout.totalWidth / 2f;
        float baselineY = centerY - layout.maxHeight / 2f;

        int baseRgb = color & 0x00FFFFFF;
        int gradientRgb = config.indicatorTextureGradientColor & 0x00FFFFFF;
        for (int i = 0; i < length; i++) {
            int rgb = baseRgb;
            if (config.indicatorTextureGradient && length > 1) {
                float t = i / (float) (length - 1);
                rgb = lerpColor(baseRgb, gradientRgb, t);
            }
            WorldText3D.Glyph glyphAnim = animated ? glyphs[i] : null;
            float gdx = 0f;
            float gdy = 0f;
            float gs = 1f;
            float ga = 1f;
            float rot = 0f;
            if (glyphAnim != null) {
                gdx = glyphAnim.dx;
                gdy = glyphAnim.dy;
                gs = glyphAnim.scale;
                ga = glyphAnim.alpha;
                rot = glyphAnim.rot;
            }
            int a = Mth.clamp(Math.round(finalAlpha * ga * 255f), 0, 255);
            if (a <= 4) {
                x += layout.widths[i] + layout.gaps[i];
                continue;
            }
            AnimatedTexture glyph = glyphFor(text.charAt(i));
            if (glyph == null) {
                x += layout.widths[i] + layout.gaps[i];
                continue;
            }
            glyph.tick();
            float y = baselineY + (layout.maxHeight - layout.heights[i]) / 2f
                + charOffsetY(text.charAt(i)) * scale;
            int dw = Math.max(1, Math.round(layout.widths[i] * gs));
            int dh = Math.max(1, Math.round(layout.heights[i] * gs));
            float drawX = x + gdx + (layout.widths[i] - dw) / 2f;
            float drawY = y + gdy + (layout.heights[i] - dh) / 2f;
            var pose = g.pose();
            pose.pushPose();
            pose.translate(drawX, drawY, 0f);
            if (Math.abs(rot) >= 0.001f) {
                pose.translate(dw / 2f, dh / 2f, 0f);
                pose.mulPose(new Quaternionf().rotateZ(rot));
                pose.translate(-dw / 2f, -dh / 2f, 0f);
            }
            g.setColor(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f, a / 255f);
            g.blit(glyph.id, 0, 0, dw, dh, 0f, 0f, glyph.width, glyph.height, glyph.width, glyph.height);
            g.setColor(1f, 1f, 1f, 1f);
            pose.popPose();
            x += layout.widths[i] + layout.gaps[i];
        }
    }

    public static List<float[]> drawEditorPreview(GuiGraphics g, String text, float centerX, float centerY,
                                                  int color, float alpha, float scale, long timeMs) {
        List<float[]> boxes = new ArrayList<>();
        if (text == null || text.isEmpty()) return boxes;
        refreshCache();
        DamageEngineConfig config = DamageEngineConfig.getInstance();
        Font font = Minecraft.getInstance().font;
        Layout layout = layout(text, scale, true);
        if (layout == null) return boxes;

        float finalAlpha = Mth.clamp(alpha, 0f, 1f);
        if (finalAlpha <= 0.02f) return boxes;

        int length = text.length();
        float x = centerX - layout.totalWidth / 2f;
        float baselineY = centerY - layout.maxHeight / 2f;
        int baseRgb = color & 0x00FFFFFF;
        int gradientRgb = config.indicatorTextureGradientColor & 0x00FFFFFF;
        for (int i = 0; i < length; i++) {
            int rgb = baseRgb;
            if (config.indicatorTextureGradient && length > 1) {
                float t = i / (float) (length - 1);
                rgb = lerpColor(baseRgb, gradientRgb, t);
            }
            int argb = (Math.round(finalAlpha * 255f) << 24) | rgb;
            AnimatedTexture glyph = glyphFor(text.charAt(i));
            float y = baselineY + (layout.maxHeight - layout.heights[i]) / 2f
                + charOffsetY(text.charAt(i)) * scale;
            if (glyph == null) {
                var pose = g.pose();
                pose.pushPose();
                pose.translate(x, y, 0f);
                float glyphScale = scale * charScale(text.charAt(i));
                pose.scale(glyphScale, glyphScale, 1f);
                g.drawString(font, Component.literal(String.valueOf(text.charAt(i))), 0, 0, argb, false);
                g.setColor(1f, 1f, 1f, 1f);
                pose.popPose();
            } else {
                glyph.tick();
                int a = (argb >>> 24) & 0xFF;
                g.setColor(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f, a / 255f);
                g.blit(glyph.id, Math.round(x), Math.round(y), layout.widths[i], layout.heights[i],
                    0f, 0f, glyph.width, glyph.height, glyph.width, glyph.height);
                g.setColor(1f, 1f, 1f, 1f);
            }
            boxes.add(new float[]{Math.round(x), Math.round(y), layout.widths[i], layout.heights[i], i});
            x += layout.widths[i] + layout.gaps[i];
        }
        return boxes;
    }

    private static int lerpColor(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;
        int br = (b >> 16) & 0xFF;
        int bg = (b >> 8) & 0xFF;
        int bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * t);
        int g = Math.round(ag + (bg - ag) * t);
        int bl = Math.round(ab + (bb - ab) * t);
        return (r << 16) | (g << 8) | bl;
    }
}
