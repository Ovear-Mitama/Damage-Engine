package damage.engine;

import damage.engine.client.gui.HomeScreen;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

@Mod(value = "damageengine", dist = Dist.CLIENT)
public class DamageEngineClient {
    public static KeyMapping configKeyBinding;
    public static KeyMapping toggleHudKeyBinding;
    public static KeyMapping clearDamageKeyBinding;
    
    /** Whether the server has Damage Engine installed. Only valid after serverModChecked is true. */
    public static volatile boolean serverHasMod = false;
    /** Whether we have completed the server mod presence check. */
    public static volatile boolean serverModChecked = false;
    /** Tick counter for delayed server mod check. */
    public static int joinCheckTicks = -1;
    
    public static final Logger LOGGER = LogUtils.getLogger();

    public DamageEngineClient(IEventBus modEventBus, ModContainer modContainer) {
        // Create keybindings directly
        configKeyBinding = new KeyMapping(
            "key.damage_engine.config",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            "key.category.damage-engine.general"
        );
        toggleHudKeyBinding = new KeyMapping(
            "key.damage_engine.toggle_hud",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            "key.category.damage-engine.general"
        );
        clearDamageKeyBinding = new KeyMapping(
            "key.damage_engine.clear_damage",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            "key.category.damage-engine.general"
        );

        // Sync to ClientKeybindings holder class for config screen access
        ClientKeybindings.configKeyBinding = configKeyBinding;
        ClientKeybindings.toggleHudKeyBinding = toggleHudKeyBinding;
        ClientKeybindings.clearDamageKeyBinding = clearDamageKeyBinding;

        // Register keybindings via NeoForge event
        modEventBus.addListener(DamageEngineClient::registerKeys);

        // Register config screen
        modContainer.registerExtensionPoint(
            IConfigScreenFactory.class,
            (container, screen) -> new HomeScreen(screen)
        );

        // 跳字走 Anima 的世界渲染（真 3D：透视 + 遮挡），不再画在 2D HUD 层
        anima.api.AnimaApi.onWorldRender(damage.engine.hud.indicator.DamageIndicator::renderWorld);
        // 打击特效（粒子剪辑 + 世界图片）同样挂在 Anima 的世界渲染钩子上
        anima.api.AnimaApi.onWorldRender(damage.engine.hud.HitEffectManager::renderWorld);
        damage.engine.hud.HitEffectManager.init();
        damage.engine.hud.HitSoundManager.reloadAvailable();
        damage.engine.client.gui.AppearanceScreen.registerAnimationSource();

        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
            (net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn event) -> {
                net.minecraft.network.Connection connection = event.getConnection();
                if (connection != null && connection.isConnected()
                    && net.neoforged.neoforge.network.registration.NetworkRegistry.hasChannel(
                        connection, net.minecraft.network.ConnectionProtocol.PLAY,
                        damage.engine.network.HandshakePayload.TYPE.id())) {
                    net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                        new damage.engine.network.HandshakePayload());
                }
            });

        // 离开世界时清掉降级警告，避免残留到下一次进入
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
            (net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) -> {
                damage.engine.client.ClientDowngradeOverlay.reset();
                damage.engine.hud.HitEffectManager.clear();
            });
    }

    @SubscribeEvent
    static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(configKeyBinding);
        event.register(toggleHudKeyBinding);
        event.register(clearDamageKeyBinding);
    }
    
    public static Vec3 blendIndicatorPos(double baseX, double baseY, double baseZ, int entityId) {
        return damage.engine.client.IndicatorPos.blend(baseX, baseY, baseZ, entityId);
    }
}
