package damage.engine.hud;

import damage.engine.hud.format.DamageNumberFormat;
import damage.engine.hud.indicator.DamageIndicator;
import damage.engine.hud.info.EntityIconRenderer;
import damage.engine.hud.session.DamageSessionManager;

import damage.engine.DamageEngineClient;
import damage.engine.DamageEngineConfig;
import damage.engine.hud.rating.RatingManager;
import damage.engine.hud.rating.RatingRenderer;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.Camera;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


public class DamageHud {
    /**
     * 主 HUD 的渲染状态持有者。
     * <p>
     * 惯性偏移存在实例里,而 HUD 本体和成就弹窗等分属不同的渲染阶段(不同的 mixin),
     * 必须共用同一个实例才能拿到同一份偏移。编辑器和配置界面的预览各自 new 实例,与它无关。
     */
    public static final DamageHud INSTANCE = new DamageHud();

    private float smoothProgress = 0f;
    private boolean isRefilling = false;
    private int lastComboCount = 0;
    private int infoLastTargetId = -1;
    /** 上一次记录的目标所在 ClientLevel。重生/跨维度会整体替换 level 实例，旧实体 id 随之失效。 */
    private ClientLevel infoLastLevel = null;
    /** 非玩家追踪目标:用于直接渲染 3D 头像 */
    private LivingEntity infoAvatarEntity = null;
    private LivingEntity infoEntityPreview = null;
    private String infoEntityPreviewType = null;
    /** 当前追踪的实体(玩家或非玩家),供配置界面预览复用 */
    private LivingEntity infoTrackedEntity = null;
    /** 当前模块的屏幕变换(GUI 实体渲染状态与 scissor 都用屏幕坐标,不套用 pose) */
    private float moduleScreenX = 0f;
    private float moduleScreenY = 0f;
    private float moduleScreenScaleX = 1f;
    private float moduleScreenScaleY = 1f;
    private float infoSmoothRatio = -1f;
    private float infoLagRatio = -1f;
    private float infoHealRatio = -1f;
    private boolean infoLagHold = false;
    private boolean infoHealHold = false;
    private float infoAvatarFactor = 0f;
    private float infoAvatarAlpha = 0f;
    private boolean infoSwitching = false;
    private long infoSwitchStartMs = 0;
    private float infoPrevSmoothRatio = -1f;
    private float infoPrevLagRatio = -1f;
    private float infoPrevHealRatio = -1f;
    private boolean infoPrevDamageTailActive = false;
    private long infoLayoutLastUpdateMs = 0;
    private long infoLastUpdateMs = 0;
    private long infoHealthLastUpdateMs = 0;
    private float infoAlpha = 0f;
    private boolean infoFading = false;
    private long infoFadeStartMs = 0;
    private static final long INFO_FADE_MS = 500;
    private static final long INFO_SWITCH_MS = 500;
    private boolean infoDeathDrain = false;
    private boolean infoDamageTailActive = false;
    private boolean infoDamageTailPending = false;
    private boolean infoHasSnapshot = false;
    private String infoName = "";
    private boolean infoIsPlayer = false;
    private ResourceLocation infoPlayerSkin = null;
    private ResourceLocation infoPrevPlayerSkin = null;
    private float infoHealth = 0f;
    private float infoMaxHealth = 1f;
    private float infoAbsorption = 0f;
    private int infoArmor = 0;

    public static float lastAutoArmorOffsetX = 0f;
    public static float lastAutoArmorOffsetY = 0f;

    private static final long HISTORY_ANIM_MS = 150;
    /** 伤害记录每一行的高度(像素)。 */
    private static final int HISTORY_SLOT_H = 10;

    private float contentRightX = 20f;
    private String previewGrade = "";
    private int previewGradeColor = 0xFFFFFFFF;

    public static float infoPreviewHealth = 10f;
    public static LivingEntity infoPreviewEntity = null;

    public LivingEntity getTrackedEntity() {
        return infoTrackedEntity;
    }

    public void setModuleScreenPos(float x, float y) {
        this.moduleScreenX = x;
        this.moduleScreenY = y;
    }

    public void setModuleScreenScale(float scaleX, float scaleY) {
        this.moduleScreenScaleX = scaleX;
        this.moduleScreenScaleY = scaleY;
    }

    private static float infoBoundsMinX = 0f;
    private static float infoBoundsMinY = 0f;
    private static float infoBoundsMaxX = 0f;
    private static float infoBoundsMaxY = 0f;
    private static float totalBoundsMinX = 0f;
    private static float totalBoundsMinY = 0f;
    private static float totalBoundsMaxX = 0f;
    private static float totalBoundsMaxY = 0f;

    public static float[] getLastInfoBounds() {
        return infoBoundsMaxX > infoBoundsMinX
            ? new float[]{infoBoundsMinX, infoBoundsMinY, infoBoundsMaxX - infoBoundsMinX, infoBoundsMaxY - infoBoundsMinY}
            : null;
    }

    public static float[] getLastTotalBounds() {
        return totalBoundsMaxX > totalBoundsMinX
            ? new float[]{totalBoundsMinX, totalBoundsMinY, totalBoundsMaxX - totalBoundsMinX, totalBoundsMaxY - totalBoundsMinY}
            : null;
    }

    // ---- HUD 独立帧率上限：所有 HUD 动画/状态更新共用一个量化时钟 ----
    private static long hudTimeMs = 0L;
    private static long hudTimeStep = Long.MIN_VALUE;

    /** 当前 HUD 量化时钟（毫秒）。受通用设置里的 HUD 帧率上限约束。 */
    public long hudTimeMs() {
        return hudTimeMs;
    }

    // ---- 性能叠加层：各子系统的实际渲染帧率 ----
    private static long hudFpsWindowStartMs = 0L;
    private static int hudFpsFrames = 0;
    private static int hudFpsValue = 0;

    private static void measureHudFps(long now) {
        if (hudFpsWindowStartMs == 0L) {
            hudFpsWindowStartMs = now;
            return;
        }
        hudFpsFrames++;
        long elapsed = now - hudFpsWindowStartMs;
        if (elapsed >= 1000L) {
            hudFpsValue = (int) Math.round(hudFpsFrames * 1000.0 / elapsed);
            hudFpsFrames = 0;
            hudFpsWindowStartMs = now;
        }
    }

    private void renderPerformanceOverlay(GuiGraphics guiGraphics, Minecraft client, DamageEngineConfig config) {
        if (!config.debugShowPerformance) return;
        Font font = client.font;
        DamageSessionManager session = DamageSessionManager.getInstance();
        String title = "DE 性能";
        String hudLine = "HUD 渲染: " + hudFpsValue + " FPS" + fpsCapSuffix(config.hudMaxFps);
        String numberLine = "跳字渲染: " + DamageIndicator.currentFps() + " FPS"
            + fpsCapSuffix(config.indicatorMaxFps) + "  活跃: " + DamageIndicator.activeCount();
        String sessionLine;
        boolean active = session.isActive();
        if (active) {
            float idleSec = (System.currentTimeMillis() - session.getLastHitTime()) / 1000f;
            sessionLine = "会话: 开启  闲置 " + (Math.round(idleSec * 10) / 10f) + " 秒";
        } else {
            sessionLine = "会话: 关闭";
        }

        int x = 4;
        int y = 4;
        int width = Math.max(Math.max(font.width(title), font.width(hudLine)),
            Math.max(font.width(numberLine), font.width(sessionLine))) + 8;
        int height = font.lineHeight * 4 + 6;
        guiGraphics.fill(x, y, x + width, y + height, 0x90000000);
        int tx = x + 4;
        int ty = y + 3;
        guiGraphics.drawString(font, title, tx, ty, 0xFFB1EAC2, false);
        guiGraphics.drawString(font, hudLine, tx, ty + font.lineHeight, 0xFFFFFFFF, false);
        guiGraphics.drawString(font, numberLine, tx, ty + font.lineHeight * 2, 0xFFFFFFFF, false);
        guiGraphics.drawString(font, sessionLine, tx, ty + font.lineHeight * 3, 0xFFA0A0A0, false);
    }

    private static String fpsCapSuffix(int cap) {
        return cap > 0 ? "（上限 " + cap + "）" : "";
    }

    /**
     * 每帧刷新 HUD 时钟。达到上限时返回同一个时间戳，动画便只在步进边界推进；
     * HUD 的绘制本身仍每帧执行，不会闪烁。0 = 跟随游戏帧率。
     */
    private static long updateHudTime() {
        long now = System.currentTimeMillis();
        int maxFps = DamageEngineConfig.getInstance().hudMaxFps;
        if (maxFps <= 0) {
            hudTimeMs = now;
            return now;
        }
        long stepMs = Math.max(1L, 1000L / maxFps);
        long step = now / stepMs;
        if (step != hudTimeStep) {
            hudTimeStep = step;
            hudTimeMs = step * stepMs;
        }
        return hudTimeMs;
    }

    public void cyclePreviewGrades() {
        List<DamageEngineConfig.RatingGrade> grades = DamageEngineConfig.getInstance().ratingGrades;
        if (grades != null && !grades.isEmpty()) {
            int idx = (int)((System.currentTimeMillis() / 1500) % grades.size());
            previewGrade = grades.get(idx).text;
            previewGradeColor = grades.get(idx).color;
        }
    }

    public void onHudRender(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        try {
            Minecraft client = Minecraft.getInstance();
            if (client.screen instanceof damage.engine.client.gui.DamageConfigScreen) return;
            if (client.screen instanceof damage.engine.client.gui.HudEditorScreen) return;

            DamageEngineConfig config = DamageEngineConfig.getInstance();
            updateHudTime();
            measureHudFps(System.currentTimeMillis());

            if (config.hideOnF1 && client.options.hideGui) return;

            DamageSessionManager session = DamageSessionManager.getInstance();

            renderSection(() -> updateInfoAnimation(session, client));
            // 各模块独立兜底：单个模块异常时只丢失该模块，不再让整套 HUD 消失
            renderSection(() -> {
                if (config.showInfo && infoAlpha > 0.01f) {
                    float a = infoAlpha;
                    renderModule(guiGraphics, config.infoConfig, client, a, () -> {
                        renderInfo(guiGraphics, session, false, a, client);
                    });
                }
            });

            renderSection(() -> {
                if (config.showDamage && config.showDamageDisplay) {
                    if (session.isActive()) {
                        float globalAlpha = 1.0f;
                        if (config.resetEnabled) {
                            long now = hudTimeMs;
                            long timeSinceLast = now - session.getLastHitTime();
                            long resetTimeMs = (long) (config.resetTime * 1000);
                            if (timeSinceLast > resetTimeMs) {
                                float fadeProgress = (timeSinceLast - resetTimeMs) / 1000.0f;
                                globalAlpha = 1.0f - fadeProgress;
                                if (globalAlpha < 0) globalAlpha = 0;
                            }
                            globalAlpha = Mth.clamp(globalAlpha, 0.0f, 1.0f);
                        }
                        if (globalAlpha > 0.01f) {
                            renderDamageContent(guiGraphics, session.getTotalDamage(), session.getComboCount(),
                                session.getRemainingTimeProgress(), session.getDamageHistory(), false, globalAlpha);
                        }
                    } else {
                        lastComboCount = 0;
                    }
                } else {
                    lastComboCount = 0;
                }
            });

            renderSection(() -> {
                // 评分模块最后绘制：保证在伤害 HUD 之上，淡出时不会被遮挡后“重新出现”
                RatingManager rating = RatingManager.getInstance();
                float ratingAlpha = rating.getFadeAlpha();
                // 极低透明度下文字容易出现残影/闪烁，低于 5/255 直接不画
                if (ratingAlpha > 5f / 255f) {
                    if (config.showRating) {
                        renderModule(guiGraphics, config.ratingConfig, client, ratingAlpha, () -> {
                            renderRatingGrade(guiGraphics, false, ratingAlpha, client);
                        });
                    }
                    if (config.showRatingScore) {
                        renderModule(guiGraphics, config.ratingScoreConfig, client, ratingAlpha, () -> {
                            renderRatingScore(guiGraphics, false, ratingAlpha, client);
                        });
                    }
                }
            });

            renderSection(() -> {
                suspendGlobalShift(guiGraphics);
                try {
                    DamageIndicator.renderHud(guiGraphics);
                }
                finally {
                    resumeGlobalShift(guiGraphics);
                }
            });

            // 性能叠加层固定在左上角，不参与整层 HUD 惯性偏移
            renderSection(() -> {
                if (config.debugShowPerformance) {
                    suspendGlobalShift(guiGraphics);
                    try {
                        renderPerformanceOverlay(guiGraphics, client, config);
                    }
                    finally {
                        resumeGlobalShift(guiGraphics);
                    }
                }
            });

            // 客户端降级警告同样固定在左上角（10 秒后自动消失）
            renderSection(() -> {
                suspendGlobalShift(guiGraphics);
                try {
                    damage.engine.client.ClientDowngradeOverlay.render(guiGraphics);
                }
                finally {
                    resumeGlobalShift(guiGraphics);
                }
            });
        }
        catch (Exception e) {
            e.printStackTrace();
        }
    }

    /** 模块级兜底：单个模块渲染异常不应导致整套 HUD 消失。 */
    private static void renderSection(Runnable action) {
        try {
            action.run();
        }
        catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void renderPreview(GuiGraphics guiGraphics, int centerX, int centerY) {
        DamageEngineConfig config = DamageEngineConfig.getInstance();
        Minecraft client = Minecraft.getInstance();
        updateHudTime();

        // 有正在进行的伤害会话时直接用实时数据预览：内容宽度与实际完全一致，
        // 避免示例数字与真实数字宽度不同造成的细微位置偏差。
        DamageSessionManager session = DamageSessionManager.getInstance();
        boolean live = session.isActive();
        int previewLimit = config.historyLimit;
        float total;
        int combo;
        float progress;
        List<DamageSessionManager.DamageEntry> history;
        if (live) {
            total = session.getTotalDamage();
            combo = session.getComboCount();
            progress = session.getRemainingTimeProgress();
            history = session.getDamageHistory();
        }
        else {
            total = 0;
            history = new ArrayList<>();
            for (int i = 0; i < previewLimit; i++) {
                boolean isCrit = i >= previewLimit - 3;
                float dmg = 1.5f + i * 0.3f;
                total += dmg;
                history.add(new DamageSessionManager.DamageEntry(dmg, isCrit, 0, -1));
            }
            combo = previewLimit;
            progress = 0.7f;
        }

        List<DamageEngineConfig.RatingGrade> grades = config.ratingGrades;
        if (grades != null && !grades.isEmpty()) {
            int idx = (int)((System.currentTimeMillis() / 1500) % grades.size());
            previewGrade = grades.get(idx).text;
            previewGradeColor = grades.get(idx).color;
        }

        renderDamageContent(guiGraphics, total, combo, progress, history, true, 1.0f);

        if (config.showInfo) {
            renderModule(guiGraphics, config.infoConfig, client, 1.0f, () -> {
                renderInfo(guiGraphics, null, true, 1.0f, client);
            });
        }
    }

    private void renderDamageContent(GuiGraphics guiGraphics, float total, int combo, float targetProgress, List<DamageSessionManager.DamageEntry> history, boolean isPreview, float globalAlpha) {
        DamageEngineConfig config = DamageEngineConfig.getInstance();
        Minecraft client = Minecraft.getInstance();

        if (isPreview) {
            if (config.showRating) {
                renderModule(guiGraphics, config.ratingConfig, client, globalAlpha, () -> {
                    renderRatingGrade(guiGraphics, true, globalAlpha, client);
                });
            }
            if (config.showRatingScore) {
                renderModule(guiGraphics, config.ratingScoreConfig, client, globalAlpha, () -> {
                    renderRatingScore(guiGraphics, true, globalAlpha, client);
                });
            }
        }

        if (!isPreview || config.showDamageDisplay) {
            renderModule(guiGraphics, config.totalDamageConfig, client, globalAlpha, () -> {
                renderTotalDamage(guiGraphics, total, targetProgress, isPreview, globalAlpha, combo, client);

                if (config.showDamageHistory) {
                    renderHistory(guiGraphics, history, isPreview, globalAlpha, client);
                }
            });
        }
    }

    public void renderRatingGrade(GuiGraphics guiGraphics, boolean isPreview, float globalAlpha, Minecraft client) {
        RatingRenderer.renderGrade(guiGraphics, isPreview, globalAlpha, client, previewGrade, previewGradeColor);
    }

    public void renderRatingScore(GuiGraphics guiGraphics, boolean isPreview, float globalAlpha, Minecraft client) {
        RatingRenderer.renderScore(guiGraphics, isPreview, globalAlpha, client);
    }

    public void renderModule(GuiGraphics guiGraphics, DamageEngineConfig.ModuleConfig moduleConfig, Minecraft client, float globalAlpha, Runnable renderAction) {
        if (!moduleConfig.enabled) return;

        int guiWidth = client.getWindow().getGuiScaledWidth();
        int guiHeight = client.getWindow().getGuiScaledHeight();

        DamageEngineConfig layout = DamageEngineConfig.getInstance();
        // 还没有布局基准时，把当前窗口记为基准：之后缩放窗口整套 HUD 等比缩放，
        // 控件之间的相对位置保持不变（否则仍会按宽度比例被拉伸）。
        if (layout.hudLayoutBaseHeight <= 0f) {
            layout.hudLayoutBaseWidth = guiWidth;
            layout.hudLayoutBaseHeight = guiHeight;
        }
        int x = layout.resolveHudX(moduleConfig, guiWidth, guiHeight);
        int y = layout.resolveHudY(moduleConfig, guiHeight);
        float moduleScaleX = layout.resolveHudScaleX(moduleConfig, guiHeight);
        float moduleScaleY = layout.resolveHudScaleY(moduleConfig, guiHeight);

        // 屏幕坐标系里的子项(实体头像走 GUI 实体管线,不吃 pose)必须自己带上偏移;
        // 用浮点不用取整,否则位移会被量化成一格一格,看着不平滑。
        // 缩放必须用 resolveHudScale 的结果(含窗口布局缩放),不能只用模块自身的 scale:
        // 否则窗口尺寸/界面缩放变化后头像仍按旧比例绘制,会偏右并压到血条上。
        this.moduleScreenX = x + inertiaX;
        this.moduleScreenY = y + inertiaY;
        this.moduleScreenScaleX = moduleScaleX;
        this.moduleScreenScaleY = moduleScaleY;

        // "整层 HUD"模式已由外层统一偏移,这里不再叠加。用浮点不用取整,否则位移会被量化成一格一格。
        float inertiaOffX = applyOwnInertiaOffset() ? inertiaX : 0f;
        float inertiaOffY = applyOwnInertiaOffset() ? inertiaY : 0f;

        guiGraphics.pose().pushPose();
        try {
            guiGraphics.pose().translate(x + inertiaOffX, y + inertiaOffY, 0f);
            guiGraphics.pose().scale(moduleScaleX, moduleScaleY, 1f);

            renderAction.run();
        } finally {
            // 即使模块渲染抛异常也要把矩阵栈还原，避免后续模块/HUD 被整体带偏
            guiGraphics.pose().popPose();
        }
    }

    // ---- HUD 惯性:视角转动/移动时整层 HUD 先朝反方向让一点,再靠临界阻尼弹簧平滑回正 ----

    /** 视角每转 1 度,HUD 反向让出多少像素。 */
    private static final float INERTIA_GAIN = 0.22f;
    /** 每移动 1 格,HUD 反向让出多少像素。 */
    private static final float INERTIA_MOVE_GAIN = 4.0f;
    /** 弹簧刚度,越大回正越快。 */
    private static final float INERTIA_STIFFNESS = 220f;
    /** 最大让位距离(像素)。 */
    private static final float INERTIA_MAX_OFFSET = 6f;

    /**
     * HUD 惯性要求的最低 HUD 帧率。低于该值时惯性会以很粗的步进推进，
     * 看起来是整层 HUD 在一跳一跳地抖，所以直接停用。
     */
    private static final int HUD_INERTIA_MIN_FPS = 30;

    private static boolean isInertiaAllowed() {
        DamageEngineConfig config = DamageEngineConfig.getInstance();
        if (config.reduceAnimations) return false;
        int cap = config.hudMaxFps;
        return cap <= 0 || cap >= HUD_INERTIA_MIN_FPS;
    }

    private float inertiaX = 0f;
    private float inertiaY = 0f;
    private float inertiaVelX = 0f;
    private float inertiaVelY = 0f;
    private float inertiaPrevYaw = 0f;
    private float inertiaPrevPitch = 0f;
    private Vec3 inertiaPrevPos = null;
    private long inertiaLastMs = 0L;
    private boolean inertiaPrevInit = false;
    /** 整层偏移当前是否已经压进 HUD 的矩阵栈 */
    private boolean globalShiftActive = false;
    /** 已压进矩阵栈的偏移量,用于给整屏特效临时抵消 */
    private float globalShiftX = 0f;
    private float globalShiftY = 0f;

    /**
     * 当前整层偏移。只在"整层 HUD"模式下、且偏移非 0 时才有值(见 {@link #beginGlobalShift}),
     * 供不经过 HUD 矩阵栈的自绘模组跟随 —— 比如 Xaero 小地图,它把坐标提交给原版的
     * PictureInPicture 延迟渲染状态,pose 平移对它无效,只能按这个偏移改它提交的坐标。
     */
    public float getGlobalShiftX() {
        return globalShiftX;
    }

    public float getGlobalShiftY() {
        return globalShiftY;
    }

    public float getInertiaShiftX() {
        return "all".equals(DamageEngineConfig.getInstance().hudInertiaMode) && isInertiaAllowed() ? inertiaX : 0f;
    }

    public float getInertiaShiftY() {
        return "all".equals(DamageEngineConfig.getInstance().hudInertiaMode) && isInertiaAllowed() ? inertiaY : 0f;
    }

    public boolean isGlobalShiftPushed() {
        return globalShiftActive;
    }

    /** 只让 DE 自己的 HUD 让位时才在模块变换里叠偏移;"整层 HUD"模式由外层统一偏移。 */
    private static boolean applyOwnInertiaOffset() {
        return "de_only".equals(DamageEngineConfig.getInstance().hudInertiaMode);
    }

    /** 当前惯性强度倍率:100 = 默认幅度。 */
    private static float inertiaStrength() {
        return Mth.clamp(DamageEngineConfig.getInstance().hudInertiaStrength, 0, 200) / 100f;
    }

    /**
     * 每帧更新惯性偏移。朝反方向的位移由本帧视角变化量与位移量直接推动,回正交给弹簧,
     * 所以转动视角或移动时 HUD 会先让开、随后自己平滑归位且不过冲。
     */
    public void updateHudInertia() {
        Minecraft client = Minecraft.getInstance();
        // 惯性用真实帧时间更新（不跟随 HUD 帧率上限），保证位移连续；低帧率时直接停用
        long now = System.currentTimeMillis();
        if (!isInertiaAllowed()) {
            inertiaX = 0f;
            inertiaY = 0f;
            inertiaVelX = 0f;
            inertiaVelY = 0f;
            inertiaPrevInit = false;
            inertiaLastMs = now;
            return;
        }
        float rawDt = inertiaLastMs == 0L ? 0.016f : (now - inertiaLastMs) / 1000.0f;
        inertiaLastMs = now;
        // 上一帧隔太久说明 HUD 这段时间没渲染(F1 隐藏/切界面),当作重新开始,免得一开就甩一下
        if (rawDt > 0.25f) {
            inertiaPrevInit = false;
        }
        float dt = Mth.clamp(rawDt, 1f / 240f, 0.1f);

        Camera camera = client.level == null ? null : client.gameRenderer.getMainCamera();
        if (camera == null || "off".equals(DamageEngineConfig.getInstance().hudInertiaMode)) {
            // 关掉或还没进世界:本帧不再推动,只让弹簧把残余偏移收回去
            inertiaPrevInit = false;
        }
        else {
            // 取相机朝向/位置而不是 player.getYRot():后者一个 tick 才更新一次,
            // 按帧读会变成"一跳一跳",看起来卡顿,单帧 delta 也大得离谱。
            float yaw = camera.getYRot();
            float pitch = camera.getXRot();
            Vec3 pos = camera.getPosition();
            float strength = inertiaStrength();
            if (inertiaPrevInit) {
                float dYaw = Mth.wrapDegrees(yaw - inertiaPrevYaw);
                float dPitch = pitch - inertiaPrevPitch;
                // 一帧转 90 度以上只可能是传送/切维度,不当玩家操作
                if (Math.abs(dYaw) < 90f && Math.abs(dPitch) < 90f) {
                    // 向右转 yaw 增大、向下看 pitch 增大,HUD 要往屏幕反方向走,所以是减
                    inertiaX -= dYaw * INERTIA_GAIN * strength;
                    inertiaY -= dPitch * INERTIA_GAIN * strength;
                }
                if (inertiaPrevPos != null) {
                    Vec3 delta = pos.subtract(inertiaPrevPos);
                    // 一帧走 4 格以上(含飞行/坐骑)只可能是传送
                    if (delta.lengthSqr() < 16.0) {
                        // 把世界位移转到视角坐标系:此时 x 是左右、y 是上下,
                        // 往哪边走 HUD 就往屏幕反方向让。视角系 y 向上、GUI 的 y 向下,故 y 取加号。
                        Vector3f v = camera.rotation()
                            .transform(new Vector3f((float) delta.x, (float) delta.y, (float) delta.z));
                        inertiaX -= v.x * INERTIA_MOVE_GAIN * strength;
                        inertiaY += v.y * INERTIA_MOVE_GAIN * strength;
                    }
                }
            }
            inertiaPrevYaw = yaw;
            inertiaPrevPitch = pitch;
            inertiaPrevPos = pos;
            inertiaPrevInit = true;
        }

        float maxOffset = INERTIA_MAX_OFFSET * inertiaStrength();
        float damp = 2f * (float) Math.sqrt(INERTIA_STIFFNESS);
        inertiaVelX += (-INERTIA_STIFFNESS * inertiaX - damp * inertiaVelX) * dt;
        inertiaVelY += (-INERTIA_STIFFNESS * inertiaY - damp * inertiaVelY) * dt;
        inertiaX = Mth.clamp(inertiaX + inertiaVelX * dt, -maxOffset, maxOffset);
        inertiaY = Mth.clamp(inertiaY + inertiaVelY * dt, -maxOffset, maxOffset);

        if (Math.abs(inertiaX) < 0.02f && Math.abs(inertiaVelX) < 0.02f) {
            inertiaX = 0f;
            inertiaVelX = 0f;
        }
        if (Math.abs(inertiaY) < 0.02f && Math.abs(inertiaVelY) < 0.02f) {
            inertiaY = 0f;
            inertiaVelY = 0f;
        }
    }

    /**
     * "整层 HUD"模式下,把偏移压到整个 HUD 的矩阵栈上,让原版和其它模组的 HUD 一起让位。
     * 偏移为 0 时不压栈,常态下没有任何额外开销。需与 {@link #endGlobalShift} 成对调用。
     */
    public void beginGlobalShift(GuiGraphics guiGraphics) {
        globalShiftActive = false;
        globalShiftX = 0f;
        globalShiftY = 0f;
        if (!"all".equals(DamageEngineConfig.getInstance().hudInertiaMode)) return;
        if (!isInertiaAllowed()) return;
        if (inertiaX == 0f && inertiaY == 0f) return;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(inertiaX, inertiaY, 0f);
        globalShiftX = inertiaX;
        globalShiftY = inertiaY;
        globalShiftActive = true;
    }

    public void endGlobalShift(GuiGraphics guiGraphics) {
        if (globalShiftActive) {
            guiGraphics.pose().popPose();
            globalShiftActive = false;
            globalShiftX = 0f;
            globalShiftY = 0f;
        }
    }

    /**
     * 临时抵消整层偏移,供整屏特效(暗角、传送门、望远镜)使用。
     * <p>
     * 那些是铺满整屏的渐变,属于"屏幕特效"而不是 HUD;整屏渐变被平移几像素时,
     * 人的感知是"整个屏幕在晃",比 HUD 移动明显得多,所以它们不参与让位。
     * 必须与 {@link #resumeGlobalShift} 成对调用。
     */
    public void suspendGlobalShift(GuiGraphics guiGraphics) {
        if (!globalShiftActive) return;
        guiGraphics.pose().translate(-globalShiftX, -globalShiftY, 0f);
    }

    public void resumeGlobalShift(GuiGraphics guiGraphics) {
        if (!globalShiftActive) return;
        guiGraphics.pose().translate(globalShiftX, globalShiftY, 0f);
    }

    /** 总伤害与伤害记录的对齐:默认靠右(数字右边缘对齐),靠左时改为左边缘对齐。 */
    private static boolean isAlignLeft() {
        return "left".equals(DamageEngineConfig.getInstance().alignMode);
    }

    public void renderTotalDamage(GuiGraphics guiGraphics, float total, float targetProgress, boolean isPreview, float globalAlpha, int combo, Minecraft client) {
        updateHudTime();
        Font font = client.font;
        int baseAlpha = (int)(255 * globalAlpha);

        int decimalPlaces = DamageEngineConfig.getInstance().decimalPlaces;
        String totalText = formatDamage(total, decimalPlaces);

        int color = 0xFFFFFFFF;
        float bestThreshold = -1f;

        List<DamageEngineConfig.DamageThreshold> thresholds = DamageEngineConfig.getInstance().damageThresholds;
        if (thresholds != null) {
             for (DamageEngineConfig.DamageThreshold dt : thresholds) {
                 if (total >= dt.threshold) {
                     if (dt.threshold > bestThreshold) {
                         bestThreshold = dt.threshold;
                         color = dt.color;
                     }
                 }
             }
        }

        int colorWithAlpha = (color & 0x00FFFFFF) | (baseAlpha << 24);

        boolean showCombo = DamageEngineConfig.getInstance().showCombo;
        float labelScale = 0.9f;
        int labelAlpha = baseAlpha;
        int labelColor = (0xFFFFFF) | (labelAlpha << 24);

        String damageLabel = "damage";
        String comboText = showCombo && combo > 0 ? "x" + combo : "";
        String anchorLabel = comboText.isEmpty() ? damageLabel : damageLabel + "  " + comboText;
        int anchorW = font.width(anchorLabel);
        float contentHalfWidth = (anchorW * labelScale) / 2.0f;
        contentRightX = contentHalfWidth;

        guiGraphics.pose().pushPose();
        guiGraphics.pose().scale(labelScale, labelScale, 1f);
        // Label shifts down when progress bar is hidden
        boolean hasProgressBar = DamageEngineConfig.getInstance().showProgressBar && DamageEngineConfig.getInstance().resetEnabled;
        int labelY = hasProgressBar ? -15 : -12;
        guiGraphics.drawString(font, damageLabel, -anchorW / 2, labelY, labelColor, true);
        if (!comboText.isEmpty()) {
            int comboColorCfg = DamageEngineConfig.getInstance().comboColor;
            int comboColor = (comboColorCfg & 0x00FFFFFF) | (labelAlpha << 24);
            // 连击右对齐到固定锚点右端，与进度条 / 总伤害数字的右边缘一致
            guiGraphics.drawString(font, comboText, anchorW / 2 - font.width(comboText), labelY, comboColor, true);
        }
        guiGraphics.pose().popPose();

        if (DamageEngineConfig.getInstance().showProgressBar && DamageEngineConfig.getInstance().resetEnabled) {
            if (isPreview || DamageEngineConfig.getInstance().reduceAnimations) {
                // 预览 / 减少动画：进度条不做平滑回填，直接跟随真实进度
                smoothProgress = targetProgress;
                lastComboCount = combo;
                isRefilling = false;
            } else {
                float delta = 1.0f;

                if (combo > lastComboCount) {
                    if (combo == 1) {
                        smoothProgress = 1.0f;
                        isRefilling = false;
                    } else {
                        isRefilling = true;
                    }
                    lastComboCount = combo;
                }

                if (isRefilling) {
                     float refillSpeed = 0.1f * delta;
                     smoothProgress += refillSpeed;
                     if (smoothProgress >= targetProgress) {
                         smoothProgress = targetProgress;
                         isRefilling = false;
                     }
                } else {
                    long resetTimeMs = (long)(DamageEngineConfig.getInstance().resetTime * 1000);
                     if (resetTimeMs > 0) {
                        long timeSinceLast = 0;
                         if (!isPreview) {
                            DamageSessionManager session = DamageSessionManager.getInstance();
                            timeSinceLast = hudTimeMs - session.getLastHitTime();
                        }
                        float realProgress = 1.0f - (float)timeSinceLast / (float)resetTimeMs;
                        smoothProgress = Mth.clamp(realProgress, 0.0f, 1.0f);
                    }
                    else {
                        smoothProgress = 0.0f;
                    }
                }
                smoothProgress = Mth.clamp(smoothProgress, 0.0f, 1.0f);
            }

            float barWidth = contentHalfWidth * 2.0f;
            int barHeight = 1;
            float barX = -contentHalfWidth;
            int barY = -4;

            int bgAlpha = (int)(100 * globalAlpha);
            guiGraphics.fill((int)barX, barY, (int)(barX + barWidth), barY + barHeight, (bgAlpha << 24));

            int barColor = DamageEngineConfig.getInstance().progressBarColor | 0xFF000000;

            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(barX, barY, 0f);
            guiGraphics.pose().scale(barWidth * smoothProgress, (float)barHeight, 1f);
            guiGraphics.fill(0, 0, 1, 1, barColor);
            guiGraphics.pose().popPose();
        }

        float damageScale = 1.5f;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().scale(damageScale, damageScale, 1f);
        int textWidth = font.width(totalText);
        float rightEdgeInScale = contentHalfWidth / damageScale;
        float textX = isAlignLeft() ? -rightEdgeInScale : (rightEdgeInScale - textWidth);
        guiGraphics.drawString(font, totalText, (int)textX, 0, colorWithAlpha, true);
        guiGraphics.pose().popPose();

        float numberLeft;
        float numberRight;
        if (isAlignLeft()) {
            numberLeft = -contentHalfWidth;
            numberRight = -contentHalfWidth + textWidth * damageScale;
        } else {
            numberRight = contentHalfWidth;
            numberLeft = contentHalfWidth - textWidth * damageScale;
        }
        totalBoundsMinX = Math.min(-contentHalfWidth, numberLeft);
        totalBoundsMaxX = Math.max(contentHalfWidth, numberRight);
        totalBoundsMinY = labelY * labelScale;
        totalBoundsMaxY = font.lineHeight * damageScale;
    }

    public void renderHistory(GuiGraphics guiGraphics, List<DamageSessionManager.DamageEntry> history, boolean isPreview, float globalAlpha, Minecraft client) {
        updateHudTime();
        DamageEngineConfig config = DamageEngineConfig.getInstance();
        Font font = client.font;
        int limit = config.historyLimit;
        int decimalPlaces = config.historyDecimalPlaces;
        boolean recordOtherPlayers = config.recordOtherPlayers;
        // 减少动画：跳过滑入 / 淡入，条目直接出现在最终位置
        boolean reduceAnimations = config.reduceAnimations;
        long disappearTimeMs = (long)(config.historyDisappearanceTime * 1000);
        long fadeStartMs = Math.max(0, disappearTimeMs - 1000);
        int critColorCfg = config.critColor;
        int normalColorCfg = config.normalColor;
        boolean alignLeft = isAlignLeft();

        int renderIndex = 0;
        // 直接遍历现有列表，避免每帧复制一份历史记录
        List<DamageSessionManager.DamageEntry> renderList = (history != null) ? history : java.util.Collections.emptyList();

        long now = hudTimeMs;

        // 与最新条目同一时间刻到达的算一批:它们作为一整组自上而下滑入,
        // 整列老条目也一次整体下移对应的格数(而不是每来一条就各自动一下)。
        long newestTs = renderList.isEmpty() ? now : renderList.get(renderList.size() - 1).timestamp();
        int batchCount = 0;
        for (int i = renderList.size() - 1; i >= 0; i--) {
            if (renderList.get(i).timestamp() != newestTs) break;
            batchCount++;
        }
        if (batchCount < 1) batchCount = 1;
        float settleProgress = (isPreview || reduceAnimations) ? 1.0f
            : Mth.clamp((now - newestTs) / (float)HISTORY_ANIM_MS, 0.0f, 1.0f);

        int baseY = 15;

        // Player avatar for preview when recording other players.
        // In preview the player may not be in-game (e.g. opened from Mod Menu on the
        // main menu), so fall back to the SkinManager lookup via the game profile.
        ResourceLocation previewSkin = null;
        if (isPreview && recordOtherPlayers) {
            previewSkin = getPreviewSkin(client);
        }
        int avatarGap = (previewSkin != null) ? 11 : 0;

        for (int i = renderList.size() - 1; i >= 0; i--) {
            if (renderIndex >= limit) break;
            DamageSessionManager.DamageEntry entry = renderList.get(i);
            if (entry == null) continue;

            long timeAlive = isPreview ? 0 : (now - entry.timestamp());
            float finalItemAlpha = 1.0f;

            if (!isPreview) {
                if (timeAlive > fadeStartMs) {
                    finalItemAlpha = (disappearTimeMs - timeAlive) / 1000f;
                }
            }

            // 只有还在自己入场窗口内的条目做淡入。
            // 按条目自己的年龄算而不是按整批的进度算,否则一条已经在淡入的条目
            // 会因为随后又来了一条而把进度重置,表现为"闪一下又消失"。
            float entryAlphaMul = 1.0f;
            if (!isPreview && !reduceAnimations) {
                float ownProgress = Mth.clamp((now - entry.timestamp()) / (float)HISTORY_ANIM_MS, 0.0f, 1.0f);
                if (ownProgress < 1.0f) entryAlphaMul = ownProgress;
            }

            finalItemAlpha *= globalAlpha * entryAlphaMul;
            if (finalItemAlpha <= 0) continue;
            finalItemAlpha = Mth.clamp(finalItemAlpha, 0.0f, 1.0f);
            int itemAlpha = (int)(255 * finalItemAlpha);
            if (itemAlpha < 5) continue;

            int entryColor = entry.isCrit() ? critColorCfg : normalColorCfg;
            int itemColorWithAlpha = (entryColor & 0x00FFFFFF) | (itemAlpha << 24);

            String valText = formatDamage(entry.damage(), decimalPlaces);
            int textWidth = font.width(valText);

            float targetY = baseY + renderIndex * HISTORY_SLOT_H;
            // 自上而下:整列从"上方 batchCount 格"落到目标位。
            // 于是新的一批是从列表顶边上方落下来的,而老条目正好从它们下移前的原位开始,
            // 一次整体下移 batchCount 格。
            float yPos = settleProgress >= 1.0f
                ? targetY
                : Mth.lerp(settleProgress, targetY - batchCount * HISTORY_SLOT_H, targetY);

            // 靠右:每行的右边缘对齐;靠左:左边缘对齐
            float xPos = alignLeft ? -contentRightX : (contentRightX - textWidth);
            // 头像始终挂在数字外侧(靠右时在左、靠左时在右),别压到数字上
            int avatarX = alignLeft ? (int)(xPos + textWidth + 2) : (int)(xPos - 11);

            // Draw player avatar for other players' damage entries
            if (!isPreview && recordOtherPlayers && entry.attackerId() > 0 && client.level != null) {
                Entity attackerEntity = client.level.getEntity(entry.attackerId());
                if (attackerEntity instanceof AbstractClientPlayer attackerPlayer) {
                    ResourceLocation skinTex = attackerPlayer.getSkin().texture();
                    if (skinTex != null) {
                        int faceColor = ((int)(255 * finalItemAlpha) << 24) | 0xFFFFFF;
                        drawPlayerFace(guiGraphics, skinTex, avatarX, (int)yPos, 8, true, faceColor);
                    }
                }
            }

            // Draw player avatar for preview mode
            if (avatarGap > 0 && previewSkin != null) {
                int faceColor = ((int)(255 * finalItemAlpha) << 24) | 0xFFFFFF;
                int previewAvatarX = alignLeft ? (int)(xPos + textWidth + 2) : (int)(xPos - avatarGap);
                drawPlayerFace(guiGraphics, previewSkin, previewAvatarX, (int)yPos, 8, true, faceColor);
            }

            guiGraphics.drawString(font, valText, (int)xPos, (int)yPos, itemColorWithAlpha, true);
            totalBoundsMinX = Math.min(totalBoundsMinX, xPos);
            totalBoundsMaxX = Math.max(totalBoundsMaxX, xPos + textWidth);
            totalBoundsMaxY = Math.max(totalBoundsMaxY, yPos + font.lineHeight);
            renderIndex++;
        }
    }

    private void updateInfoAnimation(DamageSessionManager session, Minecraft client) {
        long now = hudTimeMs;
        float dt = infoLastUpdateMs == 0 ? 0.016f : (now - infoLastUpdateMs) / 1000.0f;
        dt = Mth.clamp(dt, 0.0f, 0.1f);
        infoLastUpdateMs = now;

        ClientLevel currentLevel = client.level;
        if (currentLevel != infoLastLevel) {
            infoLastLevel = currentLevel;
            // 重生/切换维度会创建新的 ClientLevel，旧目标 id 不再指向原实体。
            // 清掉目标并保留最后一次真实血量直接淡出，不能当作“目标死亡”抽干到 0。
            session.clearInfo();
            infoLastTargetId = -1;
            infoDeathDrain = false;
            infoSwitching = false;
            if (currentLevel == null) {
                // 离开世界：直接清空，避免下次进入时闪出旧快照
                infoHasSnapshot = false;
                infoFading = false;
                infoAlpha = 0.0f;
                infoAvatarAlpha = 0.0f;
                infoHealthLastUpdateMs = 0;
            }
            else if (infoHasSnapshot && !infoFading && infoAlpha > 0.01f) {
                infoFading = true;
                infoFadeStartMs = now;
            }
        }

        // 准心指向生物时优先显示该生物（原版 crosshairPickEntity 已按实体交互距离拾取）
        LivingEntity crosshairTarget = null;
        if (DamageEngineConfig.getInstance().crosshairEntityInfo) {
            String distStr = DamageEngineConfig.getInstance().crosshairEntityInfoDistance;
            if ("vanilla".equalsIgnoreCase(distStr)) {
                if (client.crosshairPickEntity instanceof LivingEntity le
                    && le != client.player && le.isAlive()
                    && le.level() == client.level) {
                    crosshairTarget = le;
                }
            } else {
                double dist;
                try {
                    dist = Double.parseDouble(distStr);
                } catch (Exception e) {
                    dist = -1;
                }
                if (dist > 0 && client.player != null) {
                    net.minecraft.world.phys.HitResult hit = client.player.pick(dist, 1.0f, false);
                    if (hit instanceof net.minecraft.world.phys.EntityHitResult ehr
                        && ehr.getEntity() instanceof LivingEntity le
                        && le != client.player && le.isAlive()
                        && le.level() == client.level) {
                        crosshairTarget = le;
                    }
                }
            }
        }
        boolean crosshairActive = crosshairTarget != null;
        int candidateTargetId = crosshairActive
            ? crosshairTarget.getId()
            : (session.isInfoActive() ? session.getLastTargetEntityId() : infoLastTargetId);

        LivingEntity target = crosshairTarget;
        if (target == null && candidateTargetId != -1 && client.level != null) {
            Entity e = client.level.getEntity(candidateTargetId);
            if (e instanceof net.minecraft.world.entity.boss.EnderDragonPart part) {
                // 末影龙的碰撞箱由部件实体组成,统一映射到本体
                e = part.parentMob;
            }
            if (e instanceof LivingEntity le) {
                target = le;
            }
        }

        boolean shouldBeActive = (crosshairActive || session.isInfoActive()) && target != null && target.isAlive();

        if (shouldBeActive) {
            boolean wasInactive = !infoHasSnapshot || infoAlpha <= 0.01f;
            boolean targetAvatar = target instanceof AbstractClientPlayer;

            int targetId = candidateTargetId;
            if (targetId != infoLastTargetId) {
                if (!wasInactive && infoSmoothRatio >= 0) {
                    infoPrevSmoothRatio = infoSmoothRatio;
                    infoPrevLagRatio = infoLagRatio;
                    infoPrevHealRatio = infoHealRatio;
                    infoPrevDamageTailActive = infoDamageTailActive;
                    infoPrevPlayerSkin = infoPlayerSkin;
                    infoSwitching = true;
                    infoSwitchStartMs = now;
                }
                else {
                    infoSwitching = false;
                }
                infoLastTargetId = targetId;
                infoSmoothRatio = -1f;
                infoLagRatio = -1f;
                infoHealRatio = -1f;
                infoLagHold = false;
                infoHealHold = false;
                infoDamageTailActive = false;
                infoDamageTailPending = false;
                infoHealthLastUpdateMs = 0;
            }

            captureInfoSnapshot(target);
            infoFading = false;
            infoAlpha = 1.0f;
            infoDeathDrain = false;
            if (wasInactive) {
                // 面板本来就没显示时，头像槽直接按最终状态展开：
                // 非玩家实体在开启实体渲染时也应有头像，避免出现「左侧慢慢变宽」的入场动画。
                boolean hasAvatar = shouldShowAvatar(targetAvatar, infoAvatarEntity, client);
                infoAvatarFactor = hasAvatar ? 1.0f : 0.0f;
                infoAvatarAlpha = infoAvatarFactor;
                infoPrevPlayerSkin = null;
            }
            return;
        }

        if (!infoDeathDrain && !infoFading && candidateTargetId != -1 && (session.isInfoActive() || infoHasSnapshot)) {
            if (target != null && !target.isAlive()) {
                // 实体仍在当前世界，只是死亡：保留死亡抽干动画
                captureInfoSnapshot(target);
                infoHealth = 0f;
                infoAbsorption = 0f;
                infoDeathDrain = true;
                infoFading = false;
                infoAlpha = 1.0f;
                session.clearInfo();
                return;
            }
            // 目标已不在当前世界（重生/跨维度/区块卸载）：保持最后一次真实血量，
            // 直接走淡出，不再把血量归零后播放抽干动画。
            infoDeathDrain = false;
            infoLastTargetId = -1;
            session.clearInfo();
            if (!infoFading) {
                infoFading = true;
                infoFadeStartMs = now;
            }
            return;
        }

        if (infoDeathDrain) {
            float eps = 0.1f;
            if (infoSmoothRatio >= 0 && infoLagRatio >= 0 && infoHealRatio >= 0
                && infoSmoothRatio <= eps && infoLagRatio <= eps && infoHealRatio <= eps) {
                infoDeathDrain = false;
                infoFading = true;
                infoFadeStartMs = now;
                infoLastTargetId = -1;
            }
            else {
                infoFading = false;
                infoAlpha = 1.0f;
            }
        }
        else if (infoHasSnapshot && !infoFading && infoAlpha > 0.01f) {
            infoFading = true;
            infoFadeStartMs = now;
        }

        if (infoFading) {
            float t = (now - infoFadeStartMs) / (float)INFO_FADE_MS;
            infoAlpha = 1.0f - Mth.clamp(t, 0.0f, 1.0f);
            if (infoAlpha <= 0.01f) {
                infoAlpha = 0.0f;
                infoFading = false;
                infoHasSnapshot = false;
                infoLastTargetId = -1;
                infoLayoutLastUpdateMs = 0;
                infoSmoothRatio = -1f;
                infoLagRatio = -1f;
                infoHealRatio = -1f;
                infoLagHold = false;
                infoHealHold = false;
                infoDeathDrain = false;
                infoDamageTailActive = false;
                infoDamageTailPending = false;
                infoAvatarAlpha = 0f;
                infoSwitching = false;
                infoPrevSmoothRatio = -1f;
                infoPrevLagRatio = -1f;
                infoPrevHealRatio = -1f;
                infoPrevDamageTailActive = false;
                infoHealthLastUpdateMs = 0;
            }
        }
        else if (infoDeathDrain) {
            infoAlpha = 1.0f;
        }
        else {
            infoAlpha = 0.0f;
        }
    }

    private void captureInfoSnapshot(LivingEntity target) {
        infoHasSnapshot = true;
        infoTrackedEntity = target;
        infoName = target.getName().getString();
        infoIsPlayer = target instanceof AbstractClientPlayer;
        if (infoIsPlayer) {
            infoPlayerSkin = ((AbstractClientPlayer) target).getSkin().texture();
            // 玩家开启玩家实体渲染时也直接绘制 3D 模型
            infoAvatarEntity = target;
        }
        else {
            infoPlayerSkin = null;
            // 非玩家实体:保留引用以便直接渲染 3D 头像(死亡淡出期间仍可绘制)
            infoAvatarEntity = target;
        }
        infoHealth = target.getHealth();
        float newMaxHealth = target.getMaxHealth();
        // 只在拿到有效最大值时更新;死亡实体的 getMaxHealth() 可能返回 0,
        // 保留上次有效值,避免血条数字退化成 "0/1"。
        if (newMaxHealth > 0) {
            infoMaxHealth = newMaxHealth;
        }
        infoAbsorption = target.getAbsorptionAmount();
        infoArmor = target.getArmorValue();
    }

    /**
     * Returns the local player's skin texture for HUD preview rendering.
     * When in-game use the player entity directly; otherwise (e.g. preview opened
     * from the main menu) fall back to the SkinManager lookup via the game profile.
     */
    private static ResourceLocation getPreviewSkin(Minecraft client) {
        if (client.player != null) {
            return client.player.getSkin().texture();
        }
        if (client.getSkinManager() != null && client.getGameProfile() != null) {
            try {
                return client.getSkinManager().getInsecureSkin(client.getGameProfile()).texture();
            } catch (Throwable t) {
                return null;
            }
        }
        return null;
    }

    public void renderInfo(GuiGraphics guiGraphics, DamageSessionManager session, boolean isPreview, float globalAlpha, Minecraft client) {
        updateHudTime();
        float health;
        float maxHealth;
        float absorption;
        String fullName;
        boolean isPlayer;
        ResourceLocation playerSkin;

        if (isPreview) {
            // 预览实体不在当前世界时回退为玩家
            LivingEntity previewEntity = (infoPreviewEntity != null && infoPreviewEntity.isAlive()
                && client.level != null && infoPreviewEntity.level() == client.level) ? infoPreviewEntity : null;
            if (previewEntity != null) {
                isPlayer = previewEntity instanceof AbstractClientPlayer;
                fullName = previewEntity.getName().getString();
                health = previewEntity.getHealth();
                maxHealth = previewEntity.getMaxHealth();
                absorption = previewEntity.getAbsorptionAmount();
                if (isPlayer) {
                    playerSkin = ((AbstractClientPlayer) previewEntity).getSkin().texture();
                    infoAvatarEntity = previewEntity;
                } else {
                    playerSkin = null;
                    infoAvatarEntity = previewEntity;
                }
            } else {
                health = infoPreviewHealth;
                maxHealth = 20.0f;
                absorption = 0.0f;
                isPlayer = true;
                fullName = client.player != null ? client.player.getName().getString() : "Player";
                playerSkin = getPreviewSkin(client);
                infoAvatarEntity = client.player;
            }
        } 
        else {
            if (!infoHasSnapshot) return;
            health = infoHealth;
            maxHealth = infoMaxHealth;
            absorption = infoAbsorption;
            fullName = infoName;
            isPlayer = infoIsPlayer;
            playerSkin = infoPlayerSkin;
        }

        int hp = Math.max(0, Math.round(health + absorption));
        int maxHp = maxHealth > 0f ? Math.max(1, Math.round(maxHealth)) : 0;
        int armor = isPreview ? 0 : infoArmor;
        float ratio = maxHealth > 0f ? Mth.clamp(health / maxHealth, 0.0f, 1.0f) : 0.0f;

        int baseAlpha = (int)(255 * globalAlpha);
        if (baseAlpha < 5) return;

        long now = hudTimeMs;
        float layoutDt = infoLayoutLastUpdateMs == 0 ? 0.016f : (now - infoLayoutLastUpdateMs) / 1000.0f;
        layoutDt = Mth.clamp(layoutDt, 0.0f, 0.1f);
        infoLayoutLastUpdateMs = now;

        // 头像槽展开条件与实际绘制条件保持一致
        boolean reduceAnimations = DamageEngineConfig.getInstance().reduceAnimations;
        float targetAvatar = shouldShowAvatar(isPlayer, infoAvatarEntity, client) ? 1.0f : 0.0f;
        if (isPreview) {
            // 预览直接采用最终状态，不做入场/收起动画
            infoAvatarFactor = targetAvatar;
            infoAvatarAlpha = targetAvatar;
        }
        else if (reduceAnimations || DamageEngineConfig.getInstance().infoCustomLayoutEnabled) {
            // 减少动画 / 自定义布局：头像槽直接展开到最终宽度
            infoAvatarFactor = targetAvatar;
            infoAvatarAlpha = targetAvatar;
        } 
        else {
            float avatarSmoothing = 1.0f - (float)Math.pow(0.0001, layoutDt);
            infoAvatarFactor += (targetAvatar - infoAvatarFactor) * avatarSmoothing;
            infoAvatarFactor = Mth.clamp(infoAvatarFactor, 0.0f, 1.0f);

            float targetAvatarAlpha = targetAvatar;
            infoAvatarAlpha += (targetAvatarAlpha - infoAvatarAlpha) * avatarSmoothing;
            infoAvatarAlpha = Mth.clamp(infoAvatarAlpha, 0.0f, 1.0f);
        }

        int panelH = DamageEngineConfig.getInstance().infoBackgroundHeight > 0
            ? DamageEngineConfig.getInstance().infoBackgroundHeight : 30;

        int bgOpacity = Mth.clamp(DamageEngineConfig.getInstance().infoBackgroundOpacity, 0, 100);
        int bgBaseAlpha = (int)Math.round(255 * (bgOpacity / 100.0f));
        int bgAlpha = (int)Math.round(bgBaseAlpha * globalAlpha);
        if (globalAlpha < 0.99f && bgAlpha < 25) {
            bgAlpha = Math.min(bgBaseAlpha, 25);
        }
        if (infoFading) {
            bgAlpha = (int)(bgBaseAlpha * infoAlpha);
        }
        int bgColor = DamageEngineConfig.getInstance().infoBackgroundColor;
        int bg = (bgColor & 0x00FFFFFF) | (bgAlpha << 24);

        int barW = Math.max(20, DamageEngineConfig.getInstance().infoBarWidth);
        int barX = -barW / 2;
        int baseY = -panelH / 2;
        int barH = 5;
        int barY = baseY + (panelH - barH) / 2;
        Font font = client.font;
        DamageEngineConfig cfg = DamageEngineConfig.getInstance();

        String hpText = maxHp > 0 ? hp + "/" + maxHp : "";
        DamageEngineConfig.InfoElement hpEl = cfg.infoHealth;
        float[] hpAnchor = anchorPoint(hpEl.anchor, barX, barY, barW, barH);
        int heartX = Math.round(hpAnchor[0] + hpEl.offsetX);
        int heartY = Math.round(hpAnchor[1] + hpEl.offsetY);
        int hpTextRight = heartX + 10 + font.width(hpText);

        boolean showArmor = (cfg.showInfoArmor || isPreview) && cfg.infoArmor.enabled && maxHp > 0;
        String armorText = String.valueOf(armor);
        DamageEngineConfig.InfoElement armorEl = cfg.infoArmor;
        int armorX;
        int armorY;
        if (cfg.infoArmorAuto) {
            armorX = hpTextRight + 8;
            armorY = heartY;
        } else {
            float[] armorAnchor = anchorPoint(armorEl.anchor, barX, barY, barW, barH);
            armorX = Math.round(armorAnchor[0] + armorEl.offsetX);
            armorY = Math.round(armorAnchor[1] + armorEl.offsetY);
        }
        int armorTextRight = armorX + 10 + font.width(armorText);
        float[] armorAnchorNow = anchorPoint(armorEl.anchor, barX, barY, barW, barH);
        lastAutoArmorOffsetX = armorX - armorAnchorNow[0];
        lastAutoArmorOffsetY = armorY - armorAnchorNow[1];

        int textsRight = Integer.MIN_VALUE;
        if (cfg.infoTextElements != null) {
            for (DamageEngineConfig.TextElement te : cfg.infoTextElements) {
                if (te == null || !te.enabled) continue;
                String text = resolveTextExpression(te.expression, fullName, health, maxHealth, absorption, armor, hp, maxHp);
                float[] ta = anchorPoint(te.anchor, barX, barY, barW, barH);
                int tx = Math.round(ta[0] + te.offsetX);
                textsRight = Math.max(textsRight, tx + font.width(text));
            }
        }

        int avatarSize = 24;
        int avatarSlotFull = avatarSize + 3;
        float layoutAvatarFactor = infoAvatarFactor;
        int avatarSlot = (int)Math.round(avatarSlotFull * layoutAvatarFactor);
        int gap = 2;
        int leftPad = 2;
        int rightPad = 2;

        int contentLeft = barX - gap - avatarSlot;
        int autoLeft = contentLeft - leftPad;
        int baseRight = barX + barW + rightPad;
        int contentRight = Math.max(baseRight,
            Math.max(hpTextRight, Math.max(showArmor ? armorTextRight : Integer.MIN_VALUE, textsRight))) + rightPad;
        int panelW = contentRight - autoLeft;
        int baseX = autoLeft;
        if (cfg.infoBackgroundWidth > 0) {
            int centerX = (autoLeft + baseRight) / 2;
            panelW = cfg.infoBackgroundWidth;
            baseX = centerX - panelW / 2;
        }
        float[] avatarAnchor = anchorPoint(DamageEngineConfig.getInstance().infoAvatar.anchor, barX, barY, barW, barH);
        int avatarDrawX = Math.round(avatarAnchor[0] + DamageEngineConfig.getInstance().infoAvatar.offsetX);
        int avatarY = Math.round(avatarAnchor[1] + DamageEngineConfig.getInstance().infoAvatar.offsetY);
        // 玩家脸固定 16px,在更大的头像槽内居中
        int faceSize = 16;
        int faceOffset = (avatarSize - faceSize) / 2;

        ResourceLocation skinToDraw = playerSkin;

        float switchT = 1.0f;
        if (infoSwitching) {
            if (reduceAnimations) {
                // 减少动画：切换目标时不做过场，直接显示新目标
                infoSwitching = false;
                infoPrevPlayerSkin = null;
            } 
            else {
                switchT = (hudTimeMs - infoSwitchStartMs) / (float)INFO_SWITCH_MS;
                if (switchT >= 1.0f) {
                    switchT = 1.0f;
                    infoSwitching = false;
                    infoPrevPlayerSkin = null;
                } 
                else if (switchT < 0.0f) {
                    switchT = 0.0f;
                }
            }
        } 
        else {
            switchT = 1.0f;
        }

        boolean isSameSkin = (infoPrevPlayerSkin != null && skinToDraw != null && infoPrevPlayerSkin.equals(skinToDraw));

        int layerMin = 0;
        int layerMax = 0;
        layerMin = Math.min(layerMin, cfg.infoBackgroundLayer);
        layerMax = Math.max(layerMax, cfg.infoBackgroundLayer);
        for (DamageEngineConfig.InfoElement le : new DamageEngineConfig.InfoElement[]{cfg.infoName, cfg.infoAvatar, cfg.infoBar, cfg.infoHealth, cfg.infoArmor, cfg.infoEntity}) {
            if (le == null) continue;
            layerMin = Math.min(layerMin, le.layer);
            layerMax = Math.max(layerMax, le.layer);
        }
        if (cfg.infoTextElements != null) {
            for (DamageEngineConfig.TextElement te : cfg.infoTextElements) {
                if (te == null) continue;
                layerMin = Math.min(layerMin, te.layer);
                layerMax = Math.max(layerMax, te.layer);
            }
        }
        for (int layer = layerMin; layer <= layerMax; layer++) {
        if (cfg.showInfoBackground && cfg.infoBackgroundLayer == layer) {
            if (cfg.infoNoRoundedBorder) {
                guiGraphics.fill(baseX - 2, baseY - 2, baseX + panelW + 2, baseY + panelH + 2, bg);
            }
            else {
                drawRoundedRect(guiGraphics, baseX - 2, baseY - 2, panelW + 4, panelH + 4, 3, bg);
            }
        }
        final float avSwitchT = switchT;
        boolean playerEntityRender = isPlayer && cfg.playerEntityRenderEnabled && infoAvatarEntity != null
            && infoAvatarEntity.level() == client.level;
        if (infoAvatarAlpha > 0.01f && cfg.infoAvatar.layer == layer) {
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
            com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
            if (isPlayer && !playerEntityRender) {
                DamageEngineConfig.InfoElement avEl = DamageEngineConfig.getInstance().infoAvatar;
                elementScale(guiGraphics, avEl.width, avEl.height, avatarDrawX, avatarY, () -> {
                    guiGraphics.pose().pushPose();
                    if (isSameSkin || !infoSwitching) {
                        if (skinToDraw != null) {
                            int faceAlpha = (int)(255 * infoAvatarAlpha * globalAlpha);
                            drawPlayerFace(guiGraphics, skinToDraw, avatarDrawX + faceOffset, avatarY + faceOffset, faceSize, true, (faceAlpha << 24) | 0xFFFFFF);
                        }
                    } else {
                        if (avSwitchT < 0.5f) {
                            if (infoPrevPlayerSkin != null) {
                                float localT = avSwitchT * 2.0f;
                                float alpha = infoAvatarAlpha * (1.0f - localT) * globalAlpha;
                                int faceAlpha = (int)(255 * alpha);
                                drawPlayerFace(guiGraphics, infoPrevPlayerSkin, avatarDrawX + faceOffset, avatarY + faceOffset, faceSize, true, (faceAlpha << 24) | 0xFFFFFF);
                            }
                        } else {
                            if (skinToDraw != null) {
                                float localT = (avSwitchT - 0.5f) * 2.0f;
                                float alpha = infoAvatarAlpha * localT * globalAlpha;
                                int faceAlpha = (int)(255 * alpha);
                                drawPlayerFace(guiGraphics, skinToDraw, avatarDrawX + faceOffset, avatarY + faceOffset, faceSize, true, (faceAlpha << 24) | 0xFFFFFF);
                            }
                        }
                    }
                    guiGraphics.pose().popPose();
                });
            } else if (infoAvatarEntity != null && (playerEntityRender || canRenderEntityAvatar(infoAvatarEntity, client))) {
                float desiredX = moduleScreenX + avatarDrawX * moduleScreenScaleX;
                float desiredY = moduleScreenY + avatarY * moduleScreenScaleY;
                int slotX = (int) Math.floor(desiredX);
                int slotY = (int) Math.floor(desiredY);
                float subPixelX = desiredX - slotX;
                float subPixelY = desiredY - slotY;
                int slotSize = Math.round(avatarSize * Math.min(moduleScreenScaleX, moduleScreenScaleY)
                    * DamageEngineConfig.getInstance().infoAvatar.width);
                if (slotSize > 0) {
                    float fade = infoAvatarAlpha * globalAlpha;
                    boolean followRotation = "follow".equals(DamageEngineConfig.getInstance().entityRenderRotation);
                    int rotationAngle = DamageEngineConfig.getInstance().entityRenderRotationAngle;
                    guiGraphics.flush();
                    com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
                    EntityIconRenderer.render(guiGraphics, infoAvatarEntity, slotX, slotY, slotSize,
                        subPixelX, subPixelY, fade, followRotation, rotationAngle);
                }
            }
            guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
            com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
        }

        DamageEngineConfig.InfoElement entityEl = DamageEngineConfig.getInstance().infoEntity;
        if (entityEl.enabled && cfg.entityRenderEnabled && client.level != null && entityEl.layer == layer) {
            LivingEntity infoEntity = resolveInfoEntity(client);
            if (infoEntity != null && !isEntityRenderBlocked(infoEntity) && infoEntity.level() == client.level) {
                float[] entityAnchor = anchorPoint(entityEl.anchor, barX, barY, barW, barH);
                int entityDrawX = Math.round(entityAnchor[0] + entityEl.offsetX);
                int entityDrawY = Math.round(entityAnchor[1] + entityEl.offsetY);
                float desiredX = moduleScreenX + entityDrawX * moduleScreenScaleX;
                float desiredY = moduleScreenY + entityDrawY * moduleScreenScaleY;
                int slotX = (int) Math.floor(desiredX);
                int slotY = (int) Math.floor(desiredY);
                int slotSize = Math.round(24 * Math.min(moduleScreenScaleX, moduleScreenScaleY) * entityEl.width);
                if (slotSize > 0) {
                    boolean followRotation = "follow".equals(DamageEngineConfig.getInstance().entityRenderRotation);
                    int rotationAngle = DamageEngineConfig.getInstance().entityRenderRotationAngle;
                    EntityIconRenderer.render(guiGraphics, infoEntity, slotX, slotY, slotSize,
                        desiredX - slotX, desiredY - slotY, globalAlpha, followRotation, rotationAngle);
                }
            }
        }

        DamageEngineConfig.InfoElement barEl = DamageEngineConfig.getInstance().infoBar;
        float[] barAnchor = anchorPoint(barEl.anchor, barX, barY, barW, barH);
        int drawBarX = Math.round(barAnchor[0] + barEl.offsetX);
        int drawBarY = Math.round(barAnchor[1] + barEl.offsetY);

        int textColor = (0x00FFFFFF) | (baseAlpha << 24);

        if (DamageEngineConfig.getInstance().infoName.enabled && DamageEngineConfig.getInstance().infoName.layer == layer) {
            DamageEngineConfig.InfoElement nameEl = DamageEngineConfig.getInstance().infoName;
            float[] nameAnchor = anchorPoint(nameEl.anchor, barX, barY, barW, barH);
            int nameX = Math.round(nameAnchor[0] + nameEl.offsetX);
            int nameY = Math.round(nameAnchor[1] + nameEl.offsetY);
            String name = fullName;
            int maxTextWidth = barW;
            if (font.width(name) > maxTextWidth) {
                String raw = name;
                while (!raw.isEmpty() && font.width(raw + "\u2026") > maxTextWidth) {
                    raw = raw.substring(0, raw.length() - 1);
                }
                name = raw.isEmpty() ? "" : raw + "\u2026";
            }
            final String displayName = name;
            elementScale(guiGraphics, nameEl.width, nameEl.height, nameX, nameY,
                () -> guiGraphics.drawString(font, Component.literal(displayName), nameX, nameY, textColor, true));
        }

        boolean rounded = !DamageEngineConfig.getInstance().infoNoRoundedBorder;
        boolean smoothEnabled = DamageEngineConfig.getInstance().infoBarSmoothEnabled;
        boolean healEnabled = DamageEngineConfig.getInstance().infoBarHealEnabled;
        boolean tailEnabled = DamageEngineConfig.getInstance().infoBarDamageTailEnabled;

        boolean ringBar = DamageEngineConfig.getInstance().infoBarRingEnabled;
        float ringOuter = Math.max(2f, DamageEngineConfig.getInstance().infoBarRingRadius);
        float ringInner = Math.min(DamageEngineConfig.getInstance().infoBarRingInnerRadius, ringOuter - 1f);
        int ringCx = drawBarX + Math.round(ringOuter);
        int ringCy = drawBarY + Math.round(ringOuter);

        if (barEl.enabled && barEl.layer == layer) {
            int barBg = ((int)(128 * globalAlpha) << 24);
            elementScale(guiGraphics, barEl.width, barEl.height, drawBarX, drawBarY, () -> {
                if (ringBar) {
                    drawInfoBarRing(guiGraphics, ringCx, ringCy, ringOuter, ringInner, 0f, 1f, 0, (int)(128 * globalAlpha));
                } else if (rounded) {
                    drawRoundedRect(guiGraphics, drawBarX, drawBarY, barW, barH, barH / 2, barBg);
                } else {
                    guiGraphics.fill(drawBarX, drawBarY, drawBarX + barW, drawBarY + barH, barBg);
                }
            });
        }

        if (layer == layerMin) {
        float dt = infoHealthLastUpdateMs == 0 ? 0.016f : (now - infoHealthLastUpdateMs) / 1000.0f;
        infoHealthLastUpdateMs = now;
        dt = Mth.clamp(dt, 0.0f, 0.1f);

        if (reduceAnimations || !smoothEnabled) {
            infoSmoothRatio = ratio;
            infoLagRatio = ratio;
            infoHealRatio = ratio;
            infoLagHold = false;
            infoHealHold = false;
            infoDamageTailActive = false;
            infoDamageTailPending = false;
        } else if (infoSmoothRatio < 0) {
            infoSmoothRatio = ratio;
            infoLagRatio = ratio;
            infoHealRatio = ratio;
            infoLagHold = false;
            infoHealHold = false;
            infoDamageTailActive = false;
            infoDamageTailPending = false;
        } else {
            float prevSmooth = infoSmoothRatio;

            float downSmoothing = 1.0f - (float)Math.pow(0.001, dt);
            float upSmoothing = 1.0f - (float)Math.pow(0.05, dt);
            float smoothing = ratio < prevSmooth ? downSmoothing : upSmoothing;
            infoSmoothRatio += (ratio - infoSmoothRatio) * smoothing;

            if (ratio < prevSmooth - 0.0001f) {
                infoLagHold = true;
                infoDamageTailActive = true;
                infoDamageTailPending = true;
                infoLagRatio = Math.max(infoLagRatio, prevSmooth);
            }
            if (ratio > prevSmooth + 0.0001f) {
                infoHealHold = true;
            }

            if (infoLagHold) {
                if (Math.abs(infoSmoothRatio - ratio) < 0.0025f) {
                    infoLagHold = false;
                }
            }

            float tailSmoothing = 1.0f - (float)Math.pow(0.02, dt);
            if (infoDamageTailActive) {
                if (infoDamageTailPending) {
                    if (!infoLagHold || infoHealHold) {
                        infoDamageTailPending = false;
                    } else {
                        infoLagRatio = Math.max(infoLagRatio, prevSmooth);
                    }
                }

                if (!infoDamageTailPending) {
                    infoLagRatio += (infoSmoothRatio - infoLagRatio) * tailSmoothing;
                }
            } else if (!infoLagHold) {
                infoLagRatio += (ratio - infoLagRatio) * tailSmoothing;
            }

            if (infoHealHold) {
                if (infoHealRatio < 0) infoHealRatio = prevSmooth;
                infoHealRatio += (ratio - infoHealRatio) * downSmoothing;
                if (Math.abs(infoSmoothRatio - ratio) < 0.0025f) {
                    infoHealHold = false;
                    infoHealRatio = infoSmoothRatio;
                }
            } else {
                infoHealRatio = infoSmoothRatio;
            }
        }

        infoSmoothRatio = Mth.clamp(infoSmoothRatio, 0.0f, 1.0f);
        infoLagRatio = Mth.clamp(infoLagRatio, 0.0f, 1.0f);
        infoHealRatio = Mth.clamp(infoHealRatio, 0.0f, 1.0f);
        }
        int barColor = DamageEngineConfig.getInstance().infoBarColor;
        int healColorBase = DamageEngineConfig.getInstance().infoBarHealColor;
        int damageColorBase = DamageEngineConfig.getInstance().infoBarDamageColor;

        AnimatedTexture barTexture = DamageEngineConfig.getInstance().infoBarTextureEnabled
            ? loadInfoBarTexture(client, DamageEngineConfig.getInstance().infoBarTexture) : null;

        if (barEl.enabled && barEl.layer == layer) {
            elementScale(guiGraphics, barEl.width, barEl.height, drawBarX, drawBarY, () -> {
            if (oldAlphaMul() > 0.01f && infoPrevSmoothRatio >= 0) {
                float oldMul = oldAlphaMul();
                float s = Mth.clamp(infoPrevSmoothRatio, 0.0f, 1.0f);
                float lag = Mth.clamp(infoPrevLagRatio, 0.0f, 1.0f);
                float heal = Mth.clamp(infoPrevHealRatio, 0.0f, 1.0f);
                int a = (int)(baseAlpha * oldMul);

                drawInfoBarSeg(guiGraphics, barTexture, drawBarX, drawBarY, barW, barH, 0f, s,
                    barColor, a, rounded, ringBar, ringCx, ringCy, ringOuter, ringInner);

                if (healEnabled && heal > s) {
                    int healAlpha = (int)(a * 0.45f);
                    drawInfoBarSeg(guiGraphics, barTexture, drawBarX, drawBarY, barW, barH, s, heal,
                        healColorBase, healAlpha, rounded, ringBar, ringCx, ringCy, ringOuter, ringInner);
                }

                if (tailEnabled && infoPrevDamageTailActive && lag > s) {
                    drawInfoBarSeg(guiGraphics, barTexture, drawBarX, drawBarY, barW, barH, s, lag,
                        damageColorBase, a, rounded, ringBar, ringCx, ringCy, ringOuter, ringInner);
                }
            }

            if (newAlphaMul() > 0.01f) {
                float newMul = newAlphaMul();
                int a = (int)(baseAlpha * newMul);

                drawInfoBarSeg(guiGraphics, barTexture, drawBarX, drawBarY, barW, barH, 0f, infoSmoothRatio,
                    barColor, a, rounded, ringBar, ringCx, ringCy, ringOuter, ringInner);

                if (healEnabled && infoHealRatio > infoSmoothRatio) {
                    int healAlpha = (int)(a * 0.45f);
                    drawInfoBarSeg(guiGraphics, barTexture, drawBarX, drawBarY, barW, barH, infoSmoothRatio, infoHealRatio,
                        healColorBase, healAlpha, rounded, ringBar, ringCx, ringCy, ringOuter, ringInner);
                }

                if (tailEnabled && infoDamageTailActive && infoLagRatio > infoSmoothRatio) {
                    drawInfoBarSeg(guiGraphics, barTexture, drawBarX, drawBarY, barW, barH, infoSmoothRatio, infoLagRatio,
                        damageColorBase, a, rounded, ringBar, ringCx, ringCy, ringOuter, ringInner);
                    if (Math.abs(infoLagRatio - infoSmoothRatio) < 0.0025f) {
                        infoDamageTailActive = false;
                    }
                }
            }
            });
        }

        if (hpEl.enabled && hpEl.layer == layer) {
            boolean hasAbsorption = absorption > 0.01f;
            ResourceLocation heartTexture = ResourceLocation.withDefaultNamespace(hasAbsorption ? "hud/heart/absorbing_full" : "hud/heart/full");
            elementScale(guiGraphics, hpEl.width, hpEl.height, heartX, heartY, () -> {
                if (maxHp > 0) {
                    guiGraphics.drawString(font, Component.literal(hpText), heartX + 10, heartY, textColor, true);
                }
                guiGraphics.blitSprite(ResourceLocation.withDefaultNamespace("hud/heart/container"), heartX, heartY, 9, 9);
                guiGraphics.blitSprite(heartTexture, heartX, heartY, 9, 9);
            });
        }

        if (showArmor && armorEl.layer == layer) {
            elementScale(guiGraphics, armorEl.width, armorEl.height, armorX, armorY, () -> {
                guiGraphics.blitSprite(ResourceLocation.withDefaultNamespace("hud/armor_full"), armorX, armorY, 9, 9);
                guiGraphics.drawString(font, Component.literal(armorText), armorX + 10, armorY, textColor, true);
            });
        }

        for (DamageEngineConfig.TextElement te : DamageEngineConfig.getInstance().infoTextElements) {
            if (te == null || !te.enabled || te.layer != layer) continue;
            String text = resolveTextExpression(te.expression, fullName, health, maxHealth, absorption, armor, hp, maxHp);
            float[] ta = anchorPoint(te.anchor, barX, barY, barW, barH);
            int tx = Math.round(ta[0] + te.offsetX);
            int ty = Math.round(ta[1] + te.offsetY);
            int teColor = (te.color & 0x00FFFFFF) | (textColor & 0xFF000000);
            elementScale(guiGraphics, te.width, te.height, tx, ty,
                () -> guiGraphics.drawString(font, Component.literal(text), tx, ty, teColor, true));
        }

        }
        infoBoundsMinX = baseX - 2;
        infoBoundsMinY = baseY - 2;
        infoBoundsMaxX = baseX + panelW + 2;
        infoBoundsMaxY = baseY + panelH + 2;
    }

    /** 当前目标是否应显示头像槽。 */
    private static boolean shouldShowAvatar(boolean isPlayer, LivingEntity entity, Minecraft client) {
        if (!DamageEngineConfig.getInstance().infoAvatar.enabled) return false;
        return isPlayer || canRenderEntityAvatar(entity, client);
    }

    /** 非玩家实体的 3D 头像能否绘制。 */
    private static boolean canRenderEntityAvatar(LivingEntity entity, Minecraft client) {
        if (entity == null || client.level == null) return false;
        return DamageEngineConfig.getInstance().entityRenderEnabled
            && entity.level() == client.level
            && !isEntityRenderBlocked(entity);
    }

    private LivingEntity resolveInfoEntity(Minecraft client) {
        String typeId = DamageEngineConfig.getInstance().infoEntityType;
        if (typeId == null || typeId.isBlank()) typeId = "minecraft:zombie";
        if (infoEntityPreview != null && typeId.equals(infoEntityPreviewType) && infoEntityPreview.level() == client.level) {
            return infoEntityPreview;
        }
        infoEntityPreviewType = typeId;
        infoEntityPreview = null;
        try {
            ResourceLocation id = ResourceLocation.tryParse(typeId.contains(":") ? typeId : "minecraft:" + typeId);
            if (id == null) return null;
            net.minecraft.world.entity.EntityType<?> type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(id);
            if (type == null) return null;
            Entity created = type.create(client.level);
            infoEntityPreview = created instanceof LivingEntity living ? living : null;
        } catch (Exception ignored) {
        }
        return infoEntityPreview;
    }

    private static boolean isEntityRenderBlocked(Entity entity) {
        DamageEngineConfig config = DamageEngineConfig.getInstance();
        if (entity == null || config.entityRenderRules == null || config.entityRenderRules.isEmpty()) {
            return false;
        }
        String regName = null;
        try {
            net.minecraft.resources.ResourceLocation key = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            regName = key == null ? null : key.toString();
        } catch (Exception ignored) {
            regName = null;
        }
        boolean hasAll = false;
        boolean hasMatch = false;
        for (DamageEngineConfig.GlobalEntityRule r : config.entityRenderRules) {
            if (r == null || r.registryName == null || r.registryName.trim().isEmpty()) continue;
            if (r.isAll()) {
                hasAll = true;
            } else if (regName != null && r.registryName.trim().equalsIgnoreCase(regName)) {
                hasMatch = true;
            }
        }
        if (config.entityRenderBlockMode) {
            return hasAll || hasMatch;
        }
        return !(hasAll || hasMatch);
    }

    private static float[] anchorPoint(String anchor, float barX, float barY, float barW, float barH) {
        float cx = barX + barW / 2f;
        float cy = barY + barH / 2f;
        float left = barX;
        float right = barX + barW;
        float top = barY;
        float bottom = barY + barH;
        switch (anchor == null ? "TOP_LEFT" : anchor) {
            case "TOP": return new float[]{cx, top};
            case "TOP_RIGHT": return new float[]{right, top};
            case "LEFT": return new float[]{left, cy};
            case "CENTER": return new float[]{cx, cy};
            case "RIGHT": return new float[]{right, cy};
            case "BOTTOM_LEFT": return new float[]{left, bottom};
            case "BOTTOM": return new float[]{cx, bottom};
            case "BOTTOM_RIGHT": return new float[]{right, bottom};
            default: return new float[]{left, top};
        }
    }

    private static void elementScale(GuiGraphics g, float w, float h, float ox, float oy, Runnable draw) {
        if (Math.abs(w - 1f) < 0.001f && Math.abs(h - 1f) < 0.001f) {
            draw.run();
            return;
        }
        var pose = g.pose();
        pose.pushPose();
        pose.translate(ox, oy, 0f);
        pose.scale(w, h, 1f);
        pose.translate(-ox, -oy, 0f);
        draw.run();
        pose.popPose();
    }

    public static String previewText(String expr, Minecraft client) {
        LivingEntity e = (infoPreviewEntity != null && infoPreviewEntity.isAlive()) ? infoPreviewEntity : null;
        float health, maxHealth, absorption;
        String name;
        if (e != null) {
            health = e.getHealth();
            maxHealth = e.getMaxHealth();
            absorption = e.getAbsorptionAmount();
            name = e.getName().getString();
        } else {
            health = infoPreviewHealth;
            maxHealth = 20.0f;
            absorption = 0.0f;
            name = client != null && client.player != null ? client.player.getName().getString() : "Player";
        }
        int hp = Math.max(0, Math.round(health + absorption));
        int maxHp = maxHealth > 0f ? Math.max(1, Math.round(maxHealth)) : 0;
        return resolveTextExpression(expr, name, health, maxHealth, absorption, 0, hp, maxHp);
    }

    private static String resolveTextExpression(String expr, String name, float health, float maxHealth, float absorption, int armor, int hp, int maxHp) {
        if (expr == null) return "";
        return expr
            .replace("{name}", name == null ? "" : name)
            .replace("{health}", String.valueOf(Math.round(health)))
            .replace("{max_health}", String.valueOf(maxHp))
            .replace("{absorption}", String.valueOf(Math.round(absorption)))
            .replace("{armor}", String.valueOf(armor));
    }

    private static final Map<String, AnimatedTexture> INFO_BAR_TEXTURES = new HashMap<>();

    private static AnimatedTexture loadInfoBarTexture(Minecraft client, String name) {
        if (name == null || name.isEmpty()) return null;
        AnimatedTexture cached = INFO_BAR_TEXTURES.get(name);
        if (cached != null) return cached;
        AnimatedTexture result = AnimatedTexture.load(client, name, "info_bar_");
        if (result != null) {
            INFO_BAR_TEXTURES.put(name, result);
        }
        return result;
    }

    public static void clearInfoBarTextureCache() {
        INFO_BAR_TEXTURES.clear();
    }

    private static void drawInfoBarFill(GuiGraphics guiGraphics, AnimatedTexture texture, int barX, int barY, int barW, int barH, float ratio, int solidColor, int alpha, boolean rounded) {
        int fillW = (int)Math.floor(barW * Mth.clamp(ratio, 0.0f, 1.0f));
        if (fillW <= 0) return;
        if (texture != null) {
            texture.tick();
            int srcW = Math.max(1, Math.round(texture.width * ((float)fillW / (float)barW)));
            guiGraphics.setColor(1.0f, 1.0f, 1.0f, Mth.clamp(alpha, 0, 255) / 255f);
            guiGraphics.blit(texture.id, barX, barY, fillW, barH, 0.0f, 0.0f,
                srcW, texture.height, texture.width, texture.height);
            guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        } else {
            drawBarStyleSegment(guiGraphics, barX, barY, barW, barH,
                barX, barX + fillW, solidColor & 0x00FFFFFF, alpha, rounded);
        }
    }

    private float oldAlphaMul() {
        if (infoSwitching) {
            return 1.0f - Mth.clamp((hudTimeMs - infoSwitchStartMs) / (float)INFO_SWITCH_MS, 0.0f, 1.0f);
        }
        return 0.0f;
    }

    private float newAlphaMul() {
        if (infoSwitching) {
            return Mth.clamp((hudTimeMs - infoSwitchStartMs) / (float)INFO_SWITCH_MS, 0.0f, 1.0f);
        }
        return 1.0f;
    }

    private String formatDamage(float damage, int decimalPlaces) {
        return DamageNumberFormat.formatDamage(damage, decimalPlaces);
    }

    private static void drawInfoBarRing(GuiGraphics guiGraphics, int centerX, int centerY, float outer, float inner,
                                        float from, float to, int rgb, int alpha) {
        float f = Mth.clamp(from, 0f, 1f);
        float t = Mth.clamp(to, 0f, 1f);
        if (t <= f || alpha <= 0) return;
        int a = Mth.clamp(alpha, 0, 255);
        int rOut = (int) Math.ceil(outer);
        float outer2 = outer * outer;
        float inner2 = inner * inner;
        final int n = 8;
        final float step = 1f / n;
        for (int dy = -rOut; dy < rOut; dy++) {
            for (int dx = -rOut; dx < rOut; dx++) {
                int hits = 0;
                for (int sy = 0; sy < n; sy++) {
                    float py = dy + (sy + 0.5f) * step;
                    for (int sx = 0; sx < n; sx++) {
                        float px = dx + (sx + 0.5f) * step;
                        float d2 = px * px + py * py;
                        if (d2 > outer2 || d2 < inner2) continue;
                        float ang = (float)(Math.atan2(px, -py) / (Math.PI * 2));
                        if (ang < 0) ang += 1f;
                        if (ang >= f && ang < t) hits++;
                    }
                }
                if (hits == 0) continue;
                float cov = hits / (float)(n * n);
                float a01 = Mth.clamp((cov - 0.18f) / 0.64f, 0f, 1f);
                int pa = Math.round(a * a01);
                if (pa <= 0) continue;
                guiGraphics.fill(centerX + dx, centerY + dy, centerX + dx + 1, centerY + dy + 1,
                    (pa << 24) | (rgb & 0xFFFFFF));
            }
        }
    }

    private static void drawInfoBarTextureSegment(GuiGraphics guiGraphics, AnimatedTexture texture,
                                                  int barX, int barY, int barW, int barH, float from, float to, int alpha) {
        float f = Mth.clamp(from, 0f, 1f);
        float t = Mth.clamp(to, 0f, 1f);
        if (t <= f) return;
        texture.tick();
        int x0 = barX + Math.round(barW * f);
        int x1 = barX + Math.round(barW * t);
        int w = x1 - x0;
        if (w <= 0) return;
        int srcW = Math.max(1, Math.round(texture.width * (t - f)));
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, Mth.clamp(alpha, 0, 255) / 255f);
        guiGraphics.blit(texture.id, x0, barY, w, barH, texture.width * f, 0.0f,
            srcW, texture.height, texture.width, texture.height);
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private static void drawInfoBarSeg(GuiGraphics guiGraphics, AnimatedTexture texture,
                                       int barX, int barY, int barW, int barH, float from, float to,
                                       int rgb, int alpha, boolean rounded, boolean ring,
                                       int centerX, int centerY, float outer, float inner) {
        if (to <= from) return;
        if (ring) {
            drawInfoBarRing(guiGraphics, centerX, centerY, outer, inner, from, to, rgb, alpha);
        } else if (texture != null) {
            drawInfoBarTextureSegment(guiGraphics, texture, barX, barY, barW, barH, from, to, alpha);
        } else {
            int x0 = barX + (int)Math.floor(barW * from);
            int x1 = barX + (int)Math.floor(barW * to);
            drawBarStyleSegment(guiGraphics, barX, barY, barW, barH, x0, x1, rgb & 0x00FFFFFF, alpha, rounded);
        }
    }

    private static void drawRoundedRect(GuiGraphics guiGraphics, int x, int y, int w, int h, int radius, int color) {
        if (radius <= 0 || w < radius * 2 || h < radius * 2) {
            guiGraphics.fill(x, y, x + w, y + h, color);
            return;
        }
        guiGraphics.fill(x, y + radius, x + w, y + h - radius, color);
        for (int i = 0; i < radius; i++) {
            int indent = radius - i - 1;
            guiGraphics.fill(x + indent, y + i, x + w - indent, y + i + 1, color);
        }
        for (int i = 0; i < radius; i++) {
            int indent = radius - i - 1;
            guiGraphics.fill(x + indent, y + h - i - 1, x + w - indent, y + h - i, color);
        }
    }

    /**
     * 在圆角血条里填一段区间 [fromX, toX)，形状与渐变由血条颜色按缓存好的样式图绘制。
     * 平滑动画每帧只改变绘制的宽度，不再逐像素重算颜色。
     */
    private static void drawBarStyleSegment(GuiGraphics guiGraphics, int barX, int barY, int barW, int barH,
                                            int fromX, int toX, int rgb, int alpha, boolean rounded) {
        int x0 = Math.max(fromX, barX);
        int x1 = Math.min(toX, barX + barW);
        if (x1 <= x0) return;
        int a = Mth.clamp(alpha, 0, 255);
        BarStyle style = barStyle(barW, barH, rounded);
        if (style == null) {
            guiGraphics.fill(x0, barY, x1, barY + barH, (a << 24) | (rgb & 0xFFFFFF));
            return;
        }
        int srcX = x0 - barX;
        int srcW = x1 - x0;
        guiGraphics.setColor(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f, a / 255f);
        guiGraphics.blit(style.id, x0, barY, srcW, barH, (float) srcX, 0f,
            srcW, barH, style.width, style.height);
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private static final Map<String, BarStyle> BAR_STYLE_CACHE = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, BarStyle> eldest) {
            return size() > 24;
        }
    };
    private static int barStyleCounter = 0;

    private static class BarStyle {
        final ResourceLocation id;
        final int width;
        final int height;

        BarStyle(ResourceLocation id, int width, int height) {
            this.id = id;
            this.width = width;
            this.height = height;
        }
    }

    private static BarStyle barStyle(int width, int height, boolean rounded) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || width <= 0 || height <= 0) return null;
        String key = width + "x" + height + (rounded ? ":r" : ":f");
        BarStyle cached = BAR_STYLE_CACHE.get(key);
        if (cached != null) return cached;
        try {
            NativeImage image = new NativeImage(NativeImage.Format.RGBA, width, height, false);
            int radius = rounded && height >= 4 ? height / 2 : 0;
            for (int y = 0; y < height; y++) {
                int inset = 0;
                if (radius > 0) {
                    if (y < radius) inset = radius - y - 1;
                    else if (y >= height - radius) inset = radius - (height - 1 - y) - 1;
                }
                for (int x = 0; x < width; x++) {
                    boolean inside = x >= inset && x < width - inset;
                    image.setPixelRGBA(x, y, inside ? (255 << 24) | 0xFFFFFF : 0);
                }
            }
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("damage-engine", "bar_style_" + (barStyleCounter++));
            client.getTextureManager().register(id, new DynamicTexture(image));
            BarStyle style = new BarStyle(id, width, height);
            BAR_STYLE_CACHE.put(key, style);
            return style;
        } catch (Exception e) {
            return null;
        }
    }

    private static void drawPlayerFace(GuiGraphics guiGraphics, ResourceLocation skinTexture, int x, int y, int size, boolean hatVisible, int color) {
        float alpha = ((color >>> 24) & 0xFF) / 255f;
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, alpha);
        net.minecraft.client.gui.components.PlayerFaceRenderer.draw(guiGraphics, skinTexture, x, y, size, hatVisible, false);
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
    }
}
