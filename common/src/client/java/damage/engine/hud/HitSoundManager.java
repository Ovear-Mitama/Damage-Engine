package damage.engine.hud;

import anima.api.AnimaApi;
import damage.engine.DamageEngineConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.valueproviders.ConstantFloat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.FileDialog;
import java.awt.Frame;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 打击音效：把 profile/sounds 目录下导入的 .ogg 文件通过 Anima 的虚拟资源机制
 * 暴露给原版资源系统，并用自定义 SoundInstance 直接播放（不依赖 sounds.json）。
 */
public final class HitSoundManager {

    private static final Logger LOGGER = LoggerFactory.getLogger("damage-engine");
    private static final String NAMESPACE = "damage-engine";
    private static final String SOUND_PATH_PREFIX = "hit_sound/";
    /** 已注册到 Anima 虚拟资源系统的 safe 文件名 → 虚拟资源 Identifier（含 sounds/ 前缀和 .ogg 后缀）。 */
    private static final Map<String, Identifier> REGISTERED = new HashMap<>();

    private HitSoundManager() {
    }

    public static String safeName(String file) {
        if (file == null) return "";
        String n = file.trim().toLowerCase(Locale.ROOT);
        n = n.replace('\\', '/');
        int slash = n.lastIndexOf('/');
        if (slash >= 0) n = n.substring(slash + 1);
        if (n.endsWith(".ogg")) n = n.substring(0, n.length() - 4);
        n = n.replaceAll("[^a-z0-9_.-]", "_");
        return n;
    }

    private static Path getSoundsDir() {
        Minecraft mc = Minecraft.getInstance();
        return mc.gameDirectory.toPath().resolve(DamageEngineConfig.getSoundsDir().toString());
    }

    /** 扫描 settings 目录里的 .ogg 文件并注册为 Anima 虚拟资源（客户端初始化 / 导入后调用）。 */
    public static void reloadAvailable() {
        try {
            Path dir = getSoundsDir();
            Files.createDirectories(dir);
            Map<String, byte[]> found = new HashMap<>();
            File[] files = dir.toFile().listFiles((d, name) -> name.toLowerCase(Locale.ROOT).endsWith(".ogg"));
            if (files != null) {
                for (File f : files) {
                    String safe = safeName(f.getName());
                    if (safe.isEmpty()) continue;
                    try {
                        found.put(safe, Files.readAllBytes(f.toPath()));
                    } catch (Exception e) {
                        LOGGER.warn("Failed to read hit sound file '" + f.getName() + "': " + e.getMessage());
                    }
                }
            }
            // 移除已经不存在的旧资源
            for (String old : new java.util.ArrayList<>(REGISTERED.keySet())) {
                if (!found.containsKey(old)) {
                    AnimaApi.removeVirtualResource(REGISTERED.remove(old));
                }
            }
            // 注册（或更新）现有文件
            for (Map.Entry<String, byte[]> e : found.entrySet()) {
                Identifier virtualId = Identifier.fromNamespaceAndPath(NAMESPACE,
                    "sounds/" + SOUND_PATH_PREFIX + e.getKey() + ".ogg");
                AnimaApi.registerVirtualResource(virtualId, e.getValue());
                REGISTERED.put(e.getKey(), virtualId);
            }
        } catch (Exception e) {
            LOGGER.warn("Failed to scan hit sounds: " + e.getMessage());
        }
    }

    /** 命中时调用（客户端）。 */
    public static void play(double x, double y, double z, String weaponId) {
        DamageEngineConfig cfg = DamageEngineConfig.getInstance();
        if (!cfg.hitSoundEnabled) return;

        DamageEngineConfig.WeaponHitSound weapon = cfg.resolveWeaponHitSound(weaponId);
        String file = weapon != null && weapon.soundFile != null && !weapon.soundFile.isBlank()
            ? weapon.soundFile : cfg.hitSoundFile;
        if (file == null || file.isBlank()) return;
        float volume = weapon != null && weapon.volume > 0f ? weapon.volume : cfg.hitSoundVolume;
        float pitch = weapon != null && weapon.pitch > 0f ? weapon.pitch : cfg.hitSoundPitch;
        if (volume <= 0f) return;

        String safe = safeName(file);
        if (safe.isEmpty()) return;
        Identifier soundId = Identifier.fromNamespaceAndPath(NAMESPACE, SOUND_PATH_PREFIX + safe);
        if (!REGISTERED.containsKey(safe)) {
            // 文件可能在运行期被放入，补一次扫描
            reloadAvailable();
        }

        try {
            WeighedSoundEvents events = new WeighedSoundEvents(soundId, null);
            events.addSound(new Sound(soundId, ConstantFloat.of(1f), ConstantFloat.of(1f), 1,
                Sound.Type.FILE, false, false, 16));
            HitSoundInstance instance = new HitSoundInstance(soundId, events, volume, pitch, x, y, z);
            Minecraft.getInstance().getSoundManager().play(instance);
        } catch (Exception e) {
            LOGGER.warn("Failed to play hit sound '" + file + "': " + e.getMessage());
        }
    }

    /** 弹出系统文件选择框导入一个 .ogg 到 sounds 目录，成功后回调导入的文件名；取消/失败回调 null。 */
    public static void importSoundFile(java.util.function.Consumer<String> onDone) {
        Thread thread = new Thread(() -> {
            String imported = null;
            try {
                FileDialog dialog = new FileDialog((Frame) null, "Select hit sound (.ogg)", FileDialog.LOAD);
                dialog.setFile("*.ogg");
                dialog.setAlwaysOnTop(true);
                dialog.setVisible(true);
                String chosen = dialog.getFile();
                String dir = dialog.getDirectory();
                dialog.dispose();
                if (chosen != null && dir != null) {
                    File src = new File(dir, chosen);
                    Path soundsDir = getSoundsDir();
                    Files.createDirectories(soundsDir);
                    String name = chosen.toLowerCase(Locale.ROOT).endsWith(".ogg") ? chosen : chosen + ".ogg";
                    Files.copy(src.toPath(), soundsDir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
                    imported = name;
                }
            } catch (Exception e) {
                LOGGER.warn("Failed to import hit sound: " + e.getMessage());
            }
            final String result = imported;
            Minecraft.getInstance().execute(() -> {
                if (result != null) reloadAvailable();
                onDone.accept(result);
            });
        }, "damage-engine-sound-picker");
        thread.setDaemon(true);
        thread.start();
    }

    /** 在客户端资源重载（导入音效后）之后确保虚拟资源和图片缓存一致。 */
    public static void refreshAfterReload() {
        reloadAvailable();
        HitEffectManager.clearImageCache();
    }

    /** 直接解析 WeighedSoundEvents 的简单音效实例：不走 sounds.json 注册表。 */
    private static final class HitSoundInstance extends AbstractSoundInstance {
        private final WeighedSoundEvents events;

        HitSoundInstance(Identifier id, WeighedSoundEvents events, float volume, float pitch,
                         double x, double y, double z) {
            super(id, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.events = events;
            this.volume = volume;
            this.pitch = pitch;
            this.x = x;
            this.y = y;
            this.z = z;
            this.attenuation = SoundInstance.Attenuation.LINEAR;
        }

        @Override
        public WeighedSoundEvents resolve(SoundManager soundManager) {
            this.sound = this.events.getSound(this.random);
            return this.events;
        }
    }
}
