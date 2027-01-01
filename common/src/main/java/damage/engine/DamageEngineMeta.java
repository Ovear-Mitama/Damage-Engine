package damage.engine;

/**
 * Version metadata shared by both loader entrypoints.
 * Keep in sync with gradle.properties (mod_version).
 */
public final class DamageEngineMeta {
    private static final String FALLBACK_VERSION = "2.3.1.2027";

    public static final String VERSION = resolveVersion();

    /** Current loader platform: "fabric" or "neoforge". Detected at runtime via reflection. */
    public static final String PLATFORM;

    /**
     * 当前运行的 Minecraft 版本(如 "1.21.1")。版本检查要用它去匹配 Modrinth 的
     * game_versions，写死会在升版本时漏改，所以统一从运行时取。
     */
    public static String mcVersion() {
        return net.minecraft.SharedConstants.getCurrentVersion().getName();
    }

    private static String resolveVersion() {
        try {
            Class<?> loaderClass = Class.forName("net.fabricmc.loader.api.FabricLoader");
            Class<?> containerClass = Class.forName("net.fabricmc.loader.api.ModContainer");
            Class<?> metadataClass = Class.forName("net.fabricmc.loader.api.metadata.ModMetadata");
            Class<?> versionClass = Class.forName("net.fabricmc.loader.api.Version");
            Object loader = loaderClass.getMethod("getInstance").invoke(null);
            Object optional = loaderClass.getMethod("getModContainer", String.class)
                .invoke(loader, "damage-engine");
            if (optional instanceof java.util.Optional<?> opt && opt.isPresent()) {
                Object container = opt.get();
                Object metadata = containerClass.getMethod("getMetadata").invoke(container);
                Object version = metadataClass.getMethod("getVersion").invoke(metadata);
                Object friendly = versionClass.getMethod("getFriendlyString").invoke(version);
                if (friendly != null) {
                    return friendly.toString();
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            Class<?> modListClass = Class.forName("net.neoforged.fml.ModList");
            Class<?> containerClass = Class.forName("net.neoforged.fml.ModContainer");
            Object modList = modListClass.getMethod("get").invoke(null);
            Object optional = modListClass.getMethod("getModContainerById", String.class)
                .invoke(modList, "damageengine");
            if (optional instanceof java.util.Optional<?> opt && opt.isPresent()) {
                Object container = opt.get();
                Object modInfo = containerClass.getMethod("getModInfo").invoke(container);
                Object version = modInfo.getClass().getMethod("getVersion").invoke(modInfo);
                if (version != null) {
                    return version.toString();
                }
            }
        } catch (Throwable ignored) {
        }
        return FALLBACK_VERSION;
    }

    static {
        String platform = "neoforge";
        try {
            Class.forName("net.fabricmc.loader.api.FabricLoader");
            platform = "fabric";
        } catch (ClassNotFoundException ignored) {
            // NeoForge: fabric-loader is not present
        }
        PLATFORM = platform;
    }

    private DamageEngineMeta() {}
}
