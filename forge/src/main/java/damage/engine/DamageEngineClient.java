package damage.engine;

import damage.engine.client.gui.HomeScreen;
import damage.engine.network.ClientPacketHandler;
import damage.engine.network.NetworkHandler;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

public class DamageEngineClient {
    public static KeyMapping configKeyBinding;
    public static KeyMapping toggleHudKeyBinding;
    public static KeyMapping clearDamageKeyBinding;

    public static volatile boolean serverHasMod = false;
    public static volatile boolean serverModChecked = false;
    public static int joinCheckTicks = -1;
    public static boolean handshakeSent = false;
    public static Runnable handshakeSender = null;

    public static final Logger LOGGER = LogUtils.getLogger();

    public DamageEngineClient() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        handshakeSender = ClientPacketHandler::sendHandshakeToServer;
        NetworkHandler.clientPacketHandler = ClientPacketHandler::handleDamage;
        NetworkHandler.clientAckHandler = ClientPacketHandler::handleHandshakeAck;

        anima.api.AnimaApi.onWorldRender(damage.engine.hud.indicator.DamageIndicator::renderWorld);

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

        ClientKeybindings.configKeyBinding = configKeyBinding;
        ClientKeybindings.toggleHudKeyBinding = toggleHudKeyBinding;
        ClientKeybindings.clearDamageKeyBinding = clearDamageKeyBinding;

        modEventBus.addListener(this::registerKeys);

        modEventBus.addListener((FMLClientSetupEvent event) -> {
            ModContainer container = net.minecraftforge.fml.ModList.get()
                .getModContainerById("damageengine").orElseThrow();
            container.registerExtensionPoint(
                ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, screen) -> new HomeScreen(screen))
            );
        });

        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.RenderGuiEvent.Pre ev) -> {
            damage.engine.hud.DamageHud.INSTANCE.updateHudInertia();
            damage.engine.hud.DamageHud.INSTANCE.beginGlobalShift(ev.getGuiGraphics());
        });

        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.RenderGuiEvent.Post ev) -> {
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
            com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
            try {
                damage.engine.hud.DamageHud.INSTANCE.onHudRender(ev.getGuiGraphics(), ev.getPartialTick());
            } finally {
                damage.engine.hud.DamageHud.INSTANCE.endGlobalShift(ev.getGuiGraphics());
            }
        });

        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent ev) -> {
            damage.engine.client.ClientHealthMonitor.onTick(ev.getEntity());
        });

        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.ProjectileImpactEvent ev) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            if (!(ev.getRayTraceResult() instanceof EntityHitResult hit)) return;
            if (ev.getProjectile().getOwner() == mc.player && hit.getEntity() != null) {
                damage.engine.client.ClientAttackTracker.getInstance().recordAttack(hit.getEntity().getId());
            }
        });

        MinecraftForge.EVENT_BUS.addListener(
            (net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingIn ev) -> {
                serverHasMod = false;
                serverModChecked = false;
                handshakeSent = false;
                damage.engine.client.ClientDowngradeOverlay.reset();
                if (Minecraft.getInstance().getSingleplayerServer() != null) {
                    serverHasMod = true;
                    serverModChecked = true;
                    joinCheckTicks = -1;
                } else {
                    joinCheckTicks = 40;
                }
            });
        MinecraftForge.EVENT_BUS.addListener(
            (net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut ev) -> {
                serverHasMod = false;
                serverModChecked = false;
                handshakeSent = false;
                joinCheckTicks = -1;
                damage.engine.client.ClientDowngradeOverlay.reset();
            });

        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ClientTickEvent ev) -> {
            if (ev.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;

            if (joinCheckTicks > 0) {
                joinCheckTicks--;
                if (joinCheckTicks == 0 && !serverModChecked) {
                    if (mc.getSingleplayerServer() != null) {
                        serverHasMod = true;
                        serverModChecked = true;
                        damage.engine.client.ClientDowngradeOverlay.reset();
                    } else if (!handshakeSent) {
                        handshakeSent = true;
                        if (handshakeSender != null) {
                            handshakeSender.run();
                        }
                        joinCheckTicks = 40;
                    } else {
                        serverHasMod = false;
                        serverModChecked = true;
                        if (DamageEngineConfig.getInstance().showClientDowngradeWarning) {
                            damage.engine.client.ClientDowngradeOverlay.trigger();
                        } else {
                            damage.engine.client.ClientDowngradeOverlay.reset();
                        }
                    }
                }
            }

            if (mc.options.keyAttack.isDown() && mc.hitResult instanceof EntityHitResult ehr
                && ehr.getEntity() != null && mc.player.getAttackStrengthScale(0.5f) >= 0.9f) {
                damage.engine.client.ClientAttackTracker.getInstance().recordAttack(ehr.getEntity().getId());
            }

            DamageEngineConfig config = DamageEngineConfig.getInstance();
            if (!config.hasShownWelcomeMessage) {
                mc.player.displayClientMessage(
                    Component.translatable("text.damage-engine.welcome_message").withStyle(s -> s.withColor(0xB1EAC2)),
                    false
                );
                config.hasShownWelcomeMessage = true;
                config.save();
            }

            if (ClientKeybindings.configKeyBinding != null) {
                while (ClientKeybindings.configKeyBinding.consumeClick()) {
                    mc.setScreen(new HomeScreen(mc.screen));
                }
            }
            if (ClientKeybindings.toggleHudKeyBinding != null) {
                while (ClientKeybindings.toggleHudKeyBinding.consumeClick()) {
                    config.showDamage = !config.showDamage;
                    config.save();
                }
            }
            if (ClientKeybindings.clearDamageKeyBinding != null) {
                while (ClientKeybindings.clearDamageKeyBinding.consumeClick()) {
                    damage.engine.hud.session.DamageSessionManager.getInstance().reset();
                    damage.engine.hud.indicator.DamageIndicator.clearAll();
                }
            }

            if (!mc.isPaused()) {
                damage.engine.hud.session.DamageSessionManager.getInstance().tick();
                damage.engine.hud.indicator.DamageIndicator.tickAndCleanup();
                damage.engine.client.ClientAttackTracker.getInstance().cleanup();
                damage.engine.client.ClientHealthMonitor.cleanup();
                damage.engine.client.ClientDowngradeOverlay.tick();
            }
        });
    }

    private void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(configKeyBinding);
        event.register(toggleHudKeyBinding);
        event.register(clearDamageKeyBinding);
    }

    public static Vec3 blendIndicatorPos(double baseX, double baseY, double baseZ, int entityId) {
        return damage.engine.client.IndicatorPos.blend(baseX, baseY, baseZ, entityId);
    }
}
