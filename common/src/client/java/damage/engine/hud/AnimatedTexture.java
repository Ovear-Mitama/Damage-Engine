package damage.engine.hud;

import com.mojang.blaze3d.platform.NativeImage;
import damage.engine.DamageEngineClient;
import damage.engine.DamageEngineConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Files;

public class AnimatedTexture {
    public final ResourceLocation id;
    public final int width;
    public final int height;
    private final DynamicTexture dynamicTexture;
    private final NativeImage[] frames;
    private final int[] delays;
    private int frameIndex;
    private long lastFrameTime;

    private AnimatedTexture(ResourceLocation id, int width, int height, DynamicTexture dynamicTexture, NativeImage[] frames, int[] delays) {
        this.id = id;
        this.width = width;
        this.height = height;
        this.dynamicTexture = dynamicTexture;
        this.frames = frames;
        this.delays = delays;
    }

    public void tick() {
        if (frames == null || frames.length <= 1) return;
        long now = System.currentTimeMillis();
        if (now - lastFrameTime >= delays[frameIndex]) {
            lastFrameTime = now;
            frameIndex = (frameIndex + 1) % frames.length;
            dynamicTexture.setPixels(frames[frameIndex]);
            dynamicTexture.upload();
        }
    }

    public static AnimatedTexture load(Minecraft client, String name, String idPrefix) {
        if (name == null || name.trim().isEmpty()) return null;
        String trimmed = name.trim();
        try {
            File imageFile = DamageEngineConfig.resolveImageFile(client.gameDirectory, trimmed);
            if (imageFile == null) return null;

            byte[] data = Files.readAllBytes(imageFile.toPath());
            String safe = trimmed.replaceAll("[^a-zA-Z0-9_.-]", "_");
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("damage-engine", idPrefix + safe);

            if (imageFile.getName().toLowerCase().endsWith(".apng")) {
                ApngDecoder.Animation anim = ApngDecoder.decode(data);
                int frameCount = anim.frames.size();
                if (frameCount == 0) return null;
                NativeImage[] frames = new NativeImage[frameCount];
                int[] delays = new int[frameCount];
                for (int i = 0; i < frameCount; i++) {
                    ApngDecoder.Frame frame = anim.frames.get(i);
                    frames[i] = toNativeImage(frame.argb, anim.width, anim.height);
                    delays[i] = Math.max(20, frame.delayMs);
                }
                DynamicTexture dt = new DynamicTexture(frames[0]);
                client.getTextureManager().register(id, dt);
                return new AnimatedTexture(id, anim.width, anim.height, dt, frames, delays);
            } else if (imageFile.getName().toLowerCase().endsWith(".gif")) {
                Class<?> decoder = Class.forName("de.keksuccino.konkrete.rendering.GifDecoder");
                Object gif = decoder.getMethod("read", byte[].class).invoke(null, (Object) data);
                int frameCount = (int) gif.getClass().getMethod("getFrameCount").invoke(gif);
                NativeImage[] frames = new NativeImage[frameCount];
                int[] delays = new int[frameCount];
                java.lang.reflect.Method getFrame = gif.getClass().getMethod("getFrame", int.class);
                java.lang.reflect.Method getDelay = gif.getClass().getMethod("getDelay", int.class);
                for (int i = 0; i < frameCount; i++) {
                    frames[i] = toNativeImage((BufferedImage) getFrame.invoke(gif, i));
                    delays[i] = Math.max(20, (int) getDelay.invoke(gif, i) * 10);
                }
                DynamicTexture dt = new DynamicTexture(frames[0]);
                client.getTextureManager().register(id, dt);
                return new AnimatedTexture(id, frames[0].getWidth(), frames[0].getHeight(), dt, frames, delays);
            } else {
                NativeImage image;
                try (ByteArrayInputStream input = new ByteArrayInputStream(data)) {
                    image = NativeImage.read(input);
                }
                if (image == null) return null;
                DynamicTexture dt = new DynamicTexture(image);
                client.getTextureManager().register(id, dt);
                return new AnimatedTexture(id, image.getWidth(), image.getHeight(), dt, null, null);
            }
        } catch (Exception e) {
            DamageEngineClient.LOGGER.error("Failed to load texture image '" + trimmed + "': " + e.getMessage());
            return null;
        }
    }

    private static NativeImage toNativeImage(int[] argb, int w, int h) {
        NativeImage img = new NativeImage(NativeImage.Format.RGBA, w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = argb[y * w + x];
                int a = (c >> 24) & 0xFF;
                int r = (c >> 16) & 0xFF;
                int g = (c >> 8) & 0xFF;
                int b = c & 0xFF;
                img.setPixelRGBA(x, y, (a << 24) | (b << 16) | (g << 8) | r);
            }
        }
        return img;
    }

    private static NativeImage toNativeImage(BufferedImage bi) {
        int w = bi.getWidth();
        int h = bi.getHeight();
        NativeImage img = new NativeImage(NativeImage.Format.RGBA, w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = bi.getRGB(x, y);
                int a = (argb >> 24) & 0xFF;
                int r = (argb >> 16) & 0xFF;
                int g = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;
                img.setPixelRGBA(x, y, (a << 24) | (b << 16) | (g << 8) | r);
            }
        }
        return img;
    }
}
