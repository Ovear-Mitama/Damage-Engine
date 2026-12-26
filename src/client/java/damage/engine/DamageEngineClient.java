package damage.engine;

import damage.engine.hud.session.DamageSessionManager;
import damage.engine.hud.indicator.DamageIndicator;
import damage.engine.hud.rating.RatingManager;
import damage.engine.network.DamagePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;

import io.netty.buffer.Unpooled;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DamageEngineClient implements ClientModInitializer {
    public static KeyMapping configKeyBinding;
    public static KeyMapping toggleHudKeyBinding;
    public static KeyMapping clearDamageKeyBinding;

    public static volatile boolean serverHasMod = false;
    public static volatile boolean serverModChecked = false;
    public static int joinCheckTicks = -1;

    public static final Logger LOGGER = LoggerFactory.getLogger("damage-engine");

    @Override
    public void onInitializeClient() {
        System.setProperty("java.awt.headless", "false");
        configKeyBinding = ClientKeybindings.configKeyBinding;
        toggleHudKeyBinding = ClientKeybindings.toggleHudKeyBinding;
        clearDamageKeyBinding = ClientKeybindings.clearDamageKeyBinding;
        KeyMapping.resetMapping();

        anima.api.AnimaApi.onWorldRender(DamageIndicator::renderWorld);

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(ClientCommandManager.literal("damage_engine")
                .then(ClientCommandManager.literal("clear").executes(ctx -> {
                    DamageSessionManager.getInstance().reset();
                    RatingManager.getInstance().reset();
                    DamageIndicator.clearAll();
                    ctx.getSource().sendFeedback(Component.translatable("command.damage-engine.cleared"));
                    return 1;
                }))));

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (client.getSingleplayerServer() == null
                && ClientPlayNetworking.canSend(DamageEngine.HANDSHAKE_PACKET_ID)) {
                ClientPlayNetworking.send(DamageEngine.HANDSHAKE_PACKET_ID, new FriendlyByteBuf(Unpooled.buffer()));
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(DamageEngine.HANDSHAKE_ACK_PACKET_ID,
            (client, handler, buf, responseSender) -> {
                serverHasMod = true;
                serverModChecked = true;
            });

        ClientPlayNetworking.registerGlobalReceiver(DamageEngine.DAMAGE_PACKET_ID,
            (client, handler, buf, responseSender) -> {
                int entityId = buf.readVarInt();
                float amount = buf.readFloat();
                boolean isCrit = buf.readBoolean();
                int attackerId = buf.readVarInt();
                String debugInfo = buf.readUtf();
                double posX = buf.readDouble();
                double posY = buf.readDouble();
                double posZ = buf.readDouble();
                boolean isProjectile = buf.readBoolean();
                boolean killed = buf.readBoolean();
                String damageTypeId = buf.readUtf();
                String weaponId = buf.readUtf();
                DamagePayload dp = new DamagePayload(entityId, amount, isCrit, attackerId, debugInfo,
                    posX, posY, posZ, isProjectile, killed, damageTypeId, weaponId);

                if (!serverHasMod) {
                    serverHasMod = true;
                    serverModChecked = true;
                    damage.engine.client.ClientDowngradeOverlay.reset();
                }

                client.execute(() -> handleDamage(dp));
            });
    }

    private static void handleDamage(DamagePayload dp) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;

        DamageEngineConfig config = DamageEngineConfig.getInstance();

        if (config.debugShowDamageInfo) {
            if (dp.debugInfo() != null && !dp.debugInfo().isEmpty()) {
                mc.player.displayClientMessage(
                    Component.literal("[DE Debug] ").withStyle(s -> s.withColor(0xB3EDC4))
                        .append(Component.literal(dp.debugInfo()).withStyle(s -> s.withColor(0xFFFFFF))),
                    false
                );
            }
            mc.player.displayClientMessage(
                Component.literal("[DE Debug] ").withStyle(s -> s.withColor(0xB3EDC4))
                    .append(Component.literal("伤害: " + String.format("%.1f", dp.amount())
                    + (dp.isCrit() ? " 暴击" : "") + " | 实体: " + dp.entityId()
                    + " | 投射物: " + (dp.isProjectile() ? "是" : "否")
                    + " | 伤害类型: " + (dp.damageTypeId() != null && !dp.damageTypeId().isEmpty() ? dp.damageTypeId() : "-")).withStyle(s -> s.withColor(0xFFFFFF))),
                false
            );
        }

        boolean isSelfDamage = dp.attackerId() == mc.player.getId();

        if (!isSelfDamage && config.showGlobalDamageIndicator) {
            if (dp.attackerId() > 0 && mc.level != null) {
                net.minecraft.world.entity.Entity attackerEntity = mc.level.getEntity(dp.attackerId());
                if (attackerEntity instanceof net.minecraft.world.entity.LivingEntity le && le.isInvisible()) {
                    return;
                }
            }

            net.minecraft.world.entity.Entity victim = dp.entityId() > 0 && mc.level != null
                ? mc.level.getEntity(dp.entityId()) : null;
            if (damage.engine.client.GlobalDamageFilter.shouldShow(config, mc, victim, dp.posX(), dp.posY(), dp.posZ())) {
                if (config.showDamageIndicator && dp.amount() > 0) {
                    Vec3 pos = blendIndicatorPos(dp.posX(), dp.posY(), dp.posZ(), dp.entityId());
                    DamageIndicator.addIndicator(victim, pos.x, pos.y, pos.z,
                        dp.amount(), dp.isCrit(), false, false, dp.damageTypeId(), dp.weaponId());
                }
                if (config.showKillIndicator && dp.killed()) {
                    Vec3 pos = blendIndicatorPos(dp.posX(), dp.posY(), dp.posZ(), dp.entityId());
                    DamageIndicator.addIndicator(victim, pos.x, pos.y, pos.z,
                        dp.amount(), false, true, false, dp.damageTypeId(), dp.weaponId());
                }
            }
        }

        if (!isSelfDamage) {
            if (config.recordOtherPlayers) {
                DamageSessionManager.getInstance().addOtherPlayerDamage(dp.amount(), dp.isCrit(), dp.attackerId());
            }
            return;
        }

        boolean preferSwitchTarget = false;
        try {
            if (mc.hitResult instanceof EntityHitResult ehr) {
                preferSwitchTarget = ehr.getEntity() != null && ehr.getEntity().getId() == dp.entityId();
            }
        } catch (Exception ignored) {}
        if (dp.isProjectile()) {
            preferSwitchTarget = true;
        }

        net.minecraft.world.entity.Entity selfVictim = dp.entityId() > 0 && mc.level != null
            ? mc.level.getEntity(dp.entityId()) : null;
        float distance = (selfVictim != null && mc.player != null)
            ? (float) Math.sqrt(mc.player.distanceToSqr(selfVictim)) : 0f;
        boolean unseen = dp.killed() && selfVictim != null && mc.player != null
            && damage.engine.hud.rating.CombatContext.isHiddenFromPlayer(selfVictim, mc.player);

        DamageSessionManager.getInstance().addDamage(dp.amount(), dp.isCrit(), dp.entityId(),
            preferSwitchTarget, dp.killed(), distance, unseen);

        Vec3 pos = blendIndicatorPos(dp.posX(), dp.posY(), dp.posZ(), dp.entityId());
        double maxDist = config.globalIndicatorMaxDistance;
        if (!config.isEntityBlocked(selfVictim)
            && (maxDist <= 0 || pos.distanceToSqr(mc.player.position()) <= maxDist * maxDist)) {
            if (config.showDamageIndicator && dp.amount() > 0) {
                DamageIndicator.addIndicator(selfVictim, pos.x, pos.y, pos.z,
                    dp.amount(), dp.isCrit(), false, false, dp.damageTypeId(), dp.weaponId());
            }
            if (config.showKillIndicator && dp.killed()) {
                DamageIndicator.addIndicator(selfVictim, pos.x, pos.y, pos.z,
                    dp.amount(), false, true, false, dp.damageTypeId(), dp.weaponId());
            }
        }
    }

    public static Vec3 blendIndicatorPos(double baseX, double baseY, double baseZ, int entityId) {
        return damage.engine.client.IndicatorPos.blend(baseX, baseY, baseZ, entityId);
    }
}
