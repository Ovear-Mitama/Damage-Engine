package damage.engine.hud;

import com.mojang.blaze3d.platform.NativeImage;
import damage.engine.DamageEngineClient;
import damage.engine.DamageEngineConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureProvider2d;
import net.minecraft.resources.Identifier;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Files;

public class AnimatedTexture {
    public final Identifier id;
    public final int width;
    public final int height;
    private final NativeImage[] frames;
    private final int[] delays;
    private int frameIndex;
    private long lastFrameTime;

    private AnimatedTexture(Identifier id, int width, int height, NativeImage[] frames, int[] delays) {
        this.id = id;
        this.width = width;
        this.height = height;
        this.frames = frames;
        this.delays = delays;
    }

    public void tick() {
        if (frames == null || frames.length <= 1) return;
        long now = System.currentTimeMillis();
        if (now - lastFrameTime >= delays[frameIndex]) {
            lastFrameTime = now;
            frameIndex = (frameIndex + 1) % frames.length;
            // 26.4.1：重新注册 provider 释放旧纹理，下次采样惰性上传新帧
            registerTexture(Minecraft.getInstance(), id, frames[frameIndex]);
        }
    }

    private static void registerTexture(Minecraft client, Identifier id, NativeImage image) {
        client.getTextureManager().registerProvider(id, new TextureProvider2d() {
            @Override
            public TextureContents prepareState(net.minecraft.server.packs.resources.ResourceManager rm, Identifier rid) {
                return new TextureContents(image, null);
            }
        });
    }

    public static AnimatedTexture load(Minecraft client, String name, String idPrefix) {
        if (name == null || name.trim().isEmpty()) return null;
        String trimmed = name.trim();
        try {
            File imageFile = DamageEngineConfig.resolveImageFile(client.gameDirectory, trimmed);
            if (imageFile == null) return null;

            byte[] data = Files.readAllBytes(imageFile.toPath());
            String safe = trimmed.replaceAll("[^a-zA-Z0-9_.-]", "_");
            Identifier id = Identifier.fromNamespaceAndPath("damage-engine", idPrefix + safe);

            if (imageFile.getName().toLowerCase().endsWith(".gif")) {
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
                registerTexture(client, id, frames[0]);
                return new AnimatedTexture(id, frames[0].getWidth(), frames[0].getHeight(), frames, delays);
            } else {
                NativeImage image;
                try (ByteArrayInputStream input = new ByteArrayInputStream(data)) {
                    image = NativeImage.read(input);
                }
                if (image == null) return null;
                registerTexture(client, id, image);
                return new AnimatedTexture(id, image.getWidth(), image.getHeight(), null, null);
            }
        } catch (Exception e) {
            DamageEngineClient.LOGGER.error("Failed to load texture image '" + trimmed + "': " + e.getMessage());
            return null;
        }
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
                img.setPixelABGR(x, y, (a << 24) | (b << 16) | (g << 8) | r);
            }
        }
        return img;
    }
}
