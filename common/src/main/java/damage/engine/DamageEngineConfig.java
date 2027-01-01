package damage.engine;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class DamageEngineConfig {
    
    private static final Path CONFIG_DIR = Path.of("config", "damage-engine");
    private static final Path LEGACY_PROFILES_DIR = CONFIG_DIR.resolve("profiles");
    private static final DamageEngineConfig INSTANCE = new DamageEngineConfig();
    
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // ========== General ==========
    public boolean showDamage = true;
    /** 进入世界时检测到服务端未安装本模组，在左上角显示客户端降级警告叠加层。 */
    public boolean showClientDowngradeWarning = true;
    /**
     * 减少动画：关闭/简化纯装饰性的逐帧动画（HUD 惯性、伤害记录滑入、评分滚动、
     * 血条平滑、跳字逐字动画与漂移等），用于在低配机器或高负载战斗时换回帧率。
     * 关闭时保持原有表现不变。
     */
    public boolean reduceAnimations = false;
    /**
     * 整个 DE HUD 的独立帧率上限（FPS）。0 = 跟随游戏帧率（不限制）；
     * 大于 0 时 HUD 的动画/状态更新不超过该频率，HUD 本身仍然每帧绘制。
     */
    public int hudMaxFps = 60;
    /**
     * 伤害跳字的独立帧率上限（FPS）。0 = 跟随游戏帧率（不限制）；
     * 大于 0 时跳字的动画/属性更新不超过该频率，文字本身仍然每帧绘制。
     */
    public int indicatorMaxFps = 0;
    public boolean hideOnF1 = true;
    /** HUD 惯性:off = 关闭, de_only = 只让 DE 自己的 HUD 让位, all = 整层 HUD 一起让位。 */
    public String hudInertiaMode = "de_only";
    /** HUD 惯性强度(百分比),100 = 默认幅度。 */
    public int hudInertiaStrength = 100;
    public boolean numberSeparator = true; // true = "1,000", false = "1000"
    public boolean abbreviateNumbers = false; // true = "1.5K", false = "1,500"
    public boolean showDamageOverflow = false; // true = 显示未被目标血量截断的伤害
    
    // ========== Damage Display ==========
    public boolean showDamageDisplay = true;
    /** 总伤害与伤害记录的对齐方式:right = 靠右(数字右边缘对齐), left = 靠左。 */
    public String alignMode = "right";
    public int decimalPlaces = 1;
    public int normalColor = 0xFFFFFFFF;
    public int critColor = 0xFFD700;
    public boolean resetEnabled = true;
    public float resetTime = 10.0f;
    public boolean showProgressBar = true;
    public int progressBarColor = 0xFFFFFFFF;
    public boolean showCombo = true;
    public int comboColor = 0xFFAA00;
    public boolean showDamageHistory = true;
    public boolean recordOtherPlayers = false;
    public boolean shareDamage = true;
    public float historyDisappearanceTime = 10.0f;
    public int historyLimit = 20;
    public int historyDecimalPlaces = 1;
    
    // ========== Damage Indicator ==========
    public boolean showDamageIndicator = true;
    // 合并跳字:把同一目标短时间内受到的伤害合并成一个数字(默认关);建议配合追踪模式
    public boolean indicatorMerge = false;
    // 追踪模式:off = 停在命中点, entity = 跟随受害实体, crosshair = 跟随准心
    public String indicatorTrackMode = "off";
    // 旧版「追踪实体」开关:只用于读取旧配置,逻辑已改用 indicatorTrackMode
    public boolean indicatorTrackEntity = false;
    public int indicatorDecimalPlaces = 1;
    public String indicatorMode = "enhanced"; // "enhanced" or "cloud"
    // 跳字逐字剪辑(动画编辑器保存的 JSON;为空时用 DamageIndicator 里的默认剪辑)
    public String indicatorCharClips = "";
    // 跳字文本属性(编辑器保存的位置/缩放/透明度/时长/距离缩放 JSON)
    public String indicatorTextProps = "";
    public boolean indicatorBold = false;
    public String indicatorFont = "";
    /** 同时存在的跳字数量上限；0 = 无限制，超过时移除最旧的跳字。 */
    public int indicatorMaxCount = 0;
    public boolean showHealIndicator = false;
    public int healIndicatorColor = 0xFFB1EAC2;
    public boolean indicatorPrefixSign = false;
    public boolean showGlobalDamageIndicator = false;
    // 全局伤害跳字 - 玩家显示距离(0 = 无限制)
    public float globalIndicatorMaxDistance = 128.0f;
    // 感知过滤:看不见且听不见该生物时,隐藏其受到的伤害跳字
    public boolean globalIndicatorSmartHide = false;
    // 全局伤害跳字 - 非玩家实体整体模式(false=显示/白名单, true=屏蔽/黑名单)
    public boolean globalEntityBlockMode = false;
    // 全局伤害跳字 - 非玩家实体规则(注册名 All 表示全体,与具体注册名互斥)
    public List<GlobalEntityRule> globalEntityRules = new ArrayList<>();
    public String killText = "Kill!";
    /**
     * 击杀文本列表：每次击杀按权重随机抽一条，避免长期只看到同一句话。
     * 权重 ≤ 0 或文本为空表示不参与抽取。
     */
    public List<KillText> killTexts = new ArrayList<>();
    public int killTextColor = 0xFFF9867D;
    public boolean showKillIndicator = true;
    public int damageIndicatorNormalColor = 0xFFFFFFFF;
    public int damageIndicatorCritColor = 0xFFD700;
    public int damageIndicatorKillColor = 0xFFFC887E;
    public boolean damageTypeColorsEnabled = true;
    public List<DamageTypeColor> damageTypeColors = new ArrayList<>();
    public List<UniqueWeapon> uniqueWeapons = new ArrayList<>();
    public boolean indicatorTextureEnabled = false;
    public List<CharacterTexture> indicatorCharacterTextures = new ArrayList<>();
    public float indicatorTextureScale = 1.0f;
    public float indicatorTextureSpacing = 0f;
    public boolean indicatorTextureBlink = false;
    public float indicatorTextureBlinkSpeed = 1.5f;
    public boolean indicatorTextureGradient = false;
    public int indicatorTextureGradientColor = 0xFFB1EAC6;

    // ========== Hit Effect ==========
    public boolean hitEffectEnabled = false;
    public String hitEffectClips = "";
    public List<WeaponHitEffect> weaponHitEffects = new ArrayList<>();

    // ========== Hit Sound ==========
    public boolean hitSoundEnabled = false;
    public String hitSoundFile = "";
    public float hitSoundVolume = 100f;
    public List<WeaponHitSound> weaponHitSounds = new ArrayList<>();
    
    // ========== Entity Info ==========
    public boolean showInfo = true;
    public float infoTrackTime = 15.0f;
    public boolean showInfoArmor = true;
    // 实体信息面板是否渲染生物实体(3D 模型)
    public boolean entityRenderEnabled = true;
    // 玩家头像是否渲染为玩家实体(3D 模型)
    public boolean playerEntityRenderEnabled = false;
    // 生物实体渲染名单模式:false = 仅渲染名单内实体, true = 屏蔽名单内实体
    public boolean entityRenderBlockMode = false;
    public List<GlobalEntityRule> entityRenderRules = new ArrayList<>();
    // 生物实体渲染朝向:"follow" = 跟随实际朝向(以玩家视角为基准),"custom" = 按自定义角度
    public String entityRenderRotation = "custom";
    // 自定义朝向角度(0~360,0 = 正面朝向观察者,角度增大为顺时针)
    public int entityRenderRotationAngle = 30;
    // 准心指向生物时在信息面板显示该生物(按原版实体交互距离)
    public boolean crosshairEntityInfo = false;
    public String crosshairEntityInfoDistance = "vanilla";
    public boolean infoNoRoundedBorder = false;
    public int infoBackgroundColor = 0xFF000000;
    public int infoBackgroundOpacity = 25;
    public int infoBarColor = 0xFFB1EAC2;
    public int infoBarHealColor = 0xFFB1EAC2;
    public int infoBarDamageColor = 0xFFF9867D;
    public int infoBarWidth = 80;
    public boolean showInfoBackground = true;
    /** 自定义布局：一旦调整过元素，信息面板不再使用展开/收起动画参与布局。 */
    public boolean infoCustomLayoutEnabled = false;
    public int infoBackgroundWidth = 0;
    public int infoBackgroundHeight = 0;
    public int infoBackgroundLayer = 0;
    public InfoElement infoName = new InfoElement("TOP_LEFT", 0f, -12f);
    public InfoElement infoAvatar = new InfoElement("TOP_LEFT", -29f, -9f);
    public InfoElement infoBar = new InfoElement("TOP_LEFT", 0f, 0f);
    public InfoElement infoHealth = new InfoElement("BOTTOM_LEFT", 0f, 3f);
    public InfoElement infoArmor = new InfoElement("BOTTOM_LEFT", 46f, 3f);
    public boolean infoArmorAuto = true;
    public List<TextElement> infoTextElements = new ArrayList<>();
    public boolean infoBarTextureEnabled = false;
    public String infoBarTexture = "";
    public boolean infoBarSmoothEnabled = true;
    public boolean infoBarDamageTailEnabled = true;
    public boolean infoBarHealEnabled = true;
    public boolean infoBarRingEnabled = false;
    public float infoBarRingRadius = 22f;
    public float infoBarRingInnerRadius = 15f;
    public InfoElement infoEntity = new InfoElement("BOTTOM_RIGHT", 0f, 3f);
    public String infoEntityType = "minecraft:zombie";
    
    // ========== Rating ==========
    // 评分等级默认关闭（分数显示仍保持默认开启）
    public boolean showRating = false;
    // 评分分数显示(类似 COD 的加分提示)
    public boolean showRatingScore = false;
    // 加分时是否显示加分项目名称(连击/暴击/伤害加成等)
    public boolean showRatingScoreSource = true;
    // 加分提示同时显示的最大条数,超出后最旧的条目不再显示
    public int ratingScoreMaxGains = 5;
    // 评分总分的颜色
    public int ratingScoreColor = 0xFFB1EAC2;
    public float ratingResetTime = 20f;
    // 连击在该时间内没有新命中则重置（秒）
    public float comboResetTime = 10f;
    // 加分规则(内置 + 自定义)，表达式支持 {combo} {crit} {damage} {kill} {unseen} {meter} 等
    public List<BonusRule> bonusRules = new ArrayList<>();
    public boolean ratingUseImages = false;
    public List<RatingGrade> ratingGrades = new ArrayList<>();
    
    // ========== Debug ==========
    public boolean debugMode = false;
    public boolean debugShowDamageInfo = false;
    /** 屏幕左上角显示 DE 性能叠加层（HUD FPS / 跳字 FPS / 活跃数量等）。 */
    public boolean debugShowPerformance = false;
    
    // ========== Preview ==========
    public boolean previewEnabled = false;
    public boolean hasShownWelcomeMessage = false;
    
    // ========== Module Configs ==========
    public ModuleConfig totalDamageConfig = new ModuleConfig(0.8171875f, 0.38462415f, 0.95652175f);
    public ModuleConfig comboConfig = new ModuleConfig(0.8828125f, 0.2611276f, 0.95652175f);
    public ModuleConfig historyConfig = new ModuleConfig(0.9359375f, 0.3305973f, 0.95652175f);
    public ModuleConfig infoConfig = new ModuleConfig(0.6359375f, 0.38017642f, 0.5539445f);
    public ModuleConfig ratingConfig = new ModuleConfig(0.7867187f, 0.31508327f, 1.4066461f);
    public ModuleConfig ratingScoreConfig = new ModuleConfig(0.5953125f, 0.43195266f, 1.0f);

    /**
     * HUD 布局基准尺寸（GUI 像素），在 HUD 编辑器保存时记录。
     * 窗口缩放时整套 HUD（位置 + 尺寸）按同一比例缩放，控件之间的相对位置保持不变。
     * 0 = 尚未记录，按当前窗口 1:1 处理。
     */
    public float hudLayoutBaseWidth = 0f;
    public float hudLayoutBaseHeight = 0f;
    
    public List<DamageThreshold> damageThresholds = new ArrayList<>();

    // ========== Inner Classes ==========

    public static class ModuleConfig {
        public float x;
        public float y;
        public float scale;
        public float widthScale = 1f;
        public float heightScale = 1f;
        public boolean enabled;

        public ModuleConfig() {
            this.enabled = true;
        }

        /**
         * 屏幕横坐标：始终按屏幕比例定位。
         * 所有模块共用同一套比例坐标，窗口缩放时它们之间的相对位置不会漂移。
         */
        public int resolveScreenX(int guiWidth) {
            if (x == -1.0f) return guiWidth / 2;
            return Math.round(x * guiWidth);
        }

        public int resolveScreenY(int guiHeight) {
            if (y == -1.0f) return guiHeight / 2;
            return Math.round(y * guiHeight);
        }

        public ModuleConfig(float x, float y, float scale) {
            this.x = x;
            this.y = y;
            this.scale = scale;
            this.widthScale = 1f;
            this.heightScale = 1f;
            this.enabled = true;
        }
    }

    public static class InfoElement {
        public boolean enabled = true;
        public String anchor = "CENTER";
        public float offsetX = 0f;
        public float offsetY = 0f;
        public float width = 1f;
        public float height = 1f;
        public int layer = 0;

        public InfoElement() {
        }

        public InfoElement(String anchor, float offsetX, float offsetY) {
            this.anchor = anchor;
            this.offsetX = offsetX;
            this.offsetY = offsetY;
            this.width = 1f;
            this.height = 1f;
        }
    }

    public static class TextElement extends InfoElement {
        public String expression = "{health}";
        public int color = 0xFFFFFF;

        public TextElement() {
        }

        public TextElement(String expression) {
            this.expression = expression;
        }
    }

    public static class DamageTypeColor {
        public String damageTypeId = "";
        public int color = 0xFFFFFFFF;

        public DamageTypeColor() {
        }

        public DamageTypeColor(String damageTypeId, int color) {
            this.damageTypeId = damageTypeId;
            this.color = color;
        }

        public boolean matches(String id) {
            String a = normalizeId(damageTypeId);
            return !a.isEmpty() && a.equals(normalizeId(id));
        }
    }

    public static class CharacterTexture {
        public String character = "";
        public String imageFile = "";
        public float spacing = 0f;
        public float scale = 1f;
        public float offsetY = 0f;

        public CharacterTexture() {
        }

        public CharacterTexture(String character, String imageFile) {
            this.character = character;
            this.imageFile = imageFile;
            this.spacing = 0f;
            this.scale = 1f;
            this.offsetY = 0f;
        }
    }

    public static class UniqueWeapon {
        public String itemId = "";
        public int damageColor = 0;
        public String killText = "";
        public int killColor = 0;

        public UniqueWeapon() {
        }

        public UniqueWeapon(String itemId, int damageColor, String killText, int killColor) {
            this.itemId = itemId;
            this.damageColor = damageColor;
            this.killText = killText;
            this.killColor = killColor;
        }

        public boolean matches(String id) {
            String a = normalizeId(itemId);
            return !a.isEmpty() && a.equals(normalizeId(id));
        }
    }

    public static class WeaponHitEffect {
        public String itemId = "";
        public String clips = "";

        public WeaponHitEffect() {
        }

        public WeaponHitEffect(String itemId) {
            this.itemId = itemId;
        }

        public boolean matches(String id) {
            String a = normalizeId(itemId);
            return !a.isEmpty() && a.equals(normalizeId(id));
        }
    }

    public static class WeaponHitSound {
        public String itemId = "";
        public String soundFile = "";
        public float volume = 0f;

        public WeaponHitSound() {
        }

        public WeaponHitSound(String itemId) {
            this.itemId = itemId;
        }

        public boolean matches(String id) {
            String a = normalizeId(itemId);
            return !a.isEmpty() && a.equals(normalizeId(id));
        }
    }

    private static String normalizeId(String id) {
        if (id == null) return "";
        String trimmed = id.trim().toLowerCase(java.util.Locale.ROOT);
        if (trimmed.isEmpty()) return "";
        return trimmed.indexOf(':') < 0 ? "minecraft:" + trimmed : trimmed;
    }

    public int resolveDamageTypeColor(String damageTypeId) {
        if (!damageTypeColorsEnabled || damageTypeId == null || damageTypeColors == null) return 0;
        for (DamageTypeColor entry : damageTypeColors) {
            if (entry != null && entry.matches(damageTypeId)) return entry.color;
        }
        return 0;
    }

    public UniqueWeapon resolveUniqueWeapon(String itemId) {
        if (itemId == null || itemId.isEmpty() || uniqueWeapons == null) return null;
        for (UniqueWeapon entry : uniqueWeapons) {
            if (entry != null && entry.matches(itemId)) return entry;
        }
        return null;
    }

    public WeaponHitEffect resolveWeaponHitEffect(String itemId) {
        if (itemId == null || itemId.isEmpty() || weaponHitEffects == null) return null;
        for (WeaponHitEffect entry : weaponHitEffects) {
            if (entry != null && entry.matches(itemId)) return entry;
        }
        return null;
    }

    public WeaponHitSound resolveWeaponHitSound(String itemId) {
        if (itemId == null || itemId.isEmpty() || weaponHitSounds == null) return null;
        for (WeaponHitSound entry : weaponHitSounds) {
            if (entry != null && entry.matches(itemId)) return entry;
        }
        return null;
    }

    public static class DamageThreshold {
        public float threshold;
        public int color;
        
        public DamageThreshold() {
        }
        
        public DamageThreshold(float threshold, int color) {
            this.threshold = threshold;
            this.color = color;
        }
    }

    /**
     * 一条加分规则。
     * <p>expression 支持占位符与 + - * / 和括号，例如 {@code {kill} * 50}、{@code {damage:1}}。</p>
     */
    public static class BonusRule {
        /** 唯一标识；内置规则使用固定 id。 */
        public String id = "";
        /** 显示名称；内置规则留空时使用语言文件中的名称。 */
        public String name = "";
        /** 计分表达式。 */
        public String expression = "0";
        public boolean enabled = true;
        public boolean builtin = false;
        /** 持续项：不产生浮动提示，累计值常驻显示在评分界面。 */
        public boolean continuous = false;

        public BonusRule() {
        }

        public BonusRule(String id, String name, String expression, boolean builtin, boolean continuous) {
            this.id = id;
            this.name = name;
            this.expression = expression;
            this.builtin = builtin;
            this.continuous = continuous;
        }
    }

    public static List<CharacterTexture> defaultCharacterTextures() {
        List<CharacterTexture> list = new ArrayList<>();
        for (char c : "0123456789.-+".toCharArray()) {
            list.add(new CharacterTexture(String.valueOf(c), ""));
        }
        return list;
    }

    public static List<DamageTypeColor> defaultDamageTypeColors() {
        List<DamageTypeColor> list = new ArrayList<>();
        list.add(new DamageTypeColor("minecraft:in_fire", 0xFFFF8C42));
        list.add(new DamageTypeColor("minecraft:on_fire", 0xFFFF8C42));
        list.add(new DamageTypeColor("minecraft:lava", 0xFFFF5A1F));
        list.add(new DamageTypeColor("minecraft:hot_floor", 0xFFFF7A33));
        list.add(new DamageTypeColor("minecraft:magic", 0xFFC77DFF));
        list.add(new DamageTypeColor("minecraft:indirect_magic", 0xFFC77DFF));
        list.add(new DamageTypeColor("minecraft:wither", 0xFF8B8B8B));
        list.add(new DamageTypeColor("minecraft:fall", 0xFFB0B0B0));
        list.add(new DamageTypeColor("minecraft:explosion", 0xFFFFC04D));
        list.add(new DamageTypeColor("minecraft:player_explosion", 0xFFFFC04D));
        list.add(new DamageTypeColor("minecraft:drown", 0xFF66CCFF));
        list.add(new DamageTypeColor("minecraft:freeze", 0xFF8FE3FF));
        list.add(new DamageTypeColor("minecraft:thorns", 0xFF9AD0C2));
        return list;
    }

    /** 默认加分规则。 */
    public static List<BonusRule> defaultBonusRules() {
        List<BonusRule> list = new ArrayList<>();
        list.add(new BonusRule("combo", "", "{combo,time:combo_time} * 0.2", true, true));
        list.add(new BonusRule("killstreak", "", "{killstreak,time:20000} * 10", true, true));
        list.add(new BonusRule("crit", "", "{crit:5}", true, false));
        list.add(new BonusRule("damage", "", "{damage:1}", true, true));
        list.add(new BonusRule("kill", "", "{kill:25}", true, false));
        list.add(new BonusRule("unseen", "", "{unseen:20}", true, false));
        list.add(new BonusRule("distance", "", "{kill_meter} > 5 ? {kill_meter} * 2 : 0", true, false));
        list.add(new BonusRule("mace", "", "{mace:10}", true, false));
        list.add(new BonusRule("spear", "", "{spear:10}", true, false));
        list.add(new BonusRule("weapon_switch", "", "{weapon_switch:5}", true, false));
        return list;
    }

    /** 旧版本默认表达式迁移到新格式，用户自定义过的值保持不动。 */
    private void migrateBonusRules() {
        if (bonusRules == null) return;
        for (BonusRule rule : bonusRules) {
            if (rule == null || !rule.builtin) continue;
            String expr = rule.expression == null ? "" : rule.expression.trim();
            switch (rule.id) {
                case "combo" -> {
                    if (expr.equals("{combo} * 2") || expr.equals("{combo} * 0.2")) {
                        rule.expression = "{combo,time:combo_time} * 0.2";
                    }
                    rule.continuous = true;
                }
                case "crit" -> {
                    if (expr.equals("{crit} * 5")) rule.expression = "{crit:5}";
                }
                case "kill" -> {
                    if (expr.equals("{kill} * 50")) rule.expression = "{kill:25}";
                }
                case "unseen" -> {
                    if (expr.equals("{unseen} * 20")) rule.expression = "{unseen:20}";
                }
                case "killstreak" -> {
                    if (expr.equals("{连杀} * 10") || expr.equals("{killstreak} * 10")) {
                        rule.expression = "{killstreak,time:20000} * 10";
                    }
                }
                case "distance" -> {
                    if (expr.equals("{kill_meter}") || expr.equals("{kill_meter} * 2")
                        || expr.equals("{kill} * {meter} * 5")) {
                        rule.expression = "{kill_meter} > 5 ? {kill_meter} * 2 : 0";
                    }
                }
                default -> {
                }
            }
        }
        // 旧配置补上后来新增的内置项
        ensureBuiltinRule("killstreak", "{killstreak,time:20000} * 10", true);
        ensureBuiltinRule("mace", "{mace:10}", false);
        ensureBuiltinRule("spear", "{spear:10}", false);
        ensureBuiltinRule("weapon_switch", "{weapon_switch:5}", false);
    }

    /** 补齐缺失的内置加分项；已存在时只同步“持续项”标记。 */
    private void ensureBuiltinRule(String id, String expression, boolean continuous) {
        for (BonusRule rule : bonusRules) {
            if (rule != null && id.equals(rule.id)) {
                if (continuous) rule.continuous = true;
                return;
            }
        }
        bonusRules.add(new BonusRule(id, "", expression, true, continuous));
    }

    /**
     * 全局伤害跳字 - 非玩家实体规则。
     * registryName 为实体注册名;特殊值 "All" 表示全体实体(与具体注册名项互斥,存在 All 时不可再添加)。
     * distance 为显示距离(0 = 无限制)。整体 显示/屏蔽 由 {@link #globalEntityBlockMode} 控制。
     */
    public static class GlobalEntityRule {
        public String registryName = "";
        public float distance = 0f;

        public GlobalEntityRule() {
        }

        public GlobalEntityRule(String registryName, float distance) {
            this.registryName = registryName;
            this.distance = distance;
        }

        public boolean isAll() {
            return registryName != null && "All".equalsIgnoreCase(registryName);
        }
    }
    
    /**
     * 一条击杀文本。weight 为抽取权重（默认 1）；weight ≤ 0 或 text 为空时不参与抽取。
     * color 为该条文本的颜色；0 = 回退到旧的全局 {@link DamageEngineConfig#killTextColor}。
     */
    public static class KillText {
        public String text = "Kill!";
        public float weight = 1f;
        public int color = 0;

        public KillText() {
        }

        public KillText(String text, float weight) {
            this(text, weight, 0);
        }

        public KillText(String text, float weight, int color) {
            this.text = text;
            this.weight = weight;
            this.color = color;
        }

        /** 该条是否可用于抽取。 */
        public boolean isSelectable() {
            return text != null && !text.isEmpty() && weight > 0f;
        }

        /** 实际渲染颜色：未单独设置时使用全局击杀文本颜色。 */
        public int resolveColor(int fallback) {
            return color != 0 ? color : fallback;
        }
    }

    /** 按权重随机抽一条击杀文本条目；没有可用条目时返回 null。 */
    public KillText pickKillTextEntry() {
        float total = 0f;
        if (killTexts != null) {
            for (KillText k : killTexts) {
                if (k != null && k.isSelectable()) total += k.weight;
            }
        }
        if (total > 0f) {
            float roll = java.util.concurrent.ThreadLocalRandom.current().nextFloat() * total;
            for (KillText k : killTexts) {
                if (k == null || !k.isSelectable()) continue;
                roll -= k.weight;
                if (roll < 0f) return k;
            }
        }
        return null;
    }

    /**
     * 按权重随机抽一条击杀文本；没有可用条目时回退到旧字段 {@link #killText}。
     */
    public String pickKillText() {
        KillText picked = pickKillTextEntry();
        if (picked != null && picked.text != null) return picked.text;
        // 全部为空/权重为 0：优先取第一条非空文本，否则回到旧字段
        if (killTexts != null) {
            for (KillText k : killTexts) {
                if (k != null && k.text != null && !k.text.isEmpty()) return k.text;
            }
        }
        return killText == null || killText.isEmpty() ? "Kill!" : killText;
    }

    /**
     * 解析击杀文本 JSON：支持字符串、[字符串/对象...] 数组；对象字段为 text / weight / color。
     * 返回 null 表示不是数组形态（交给旧字段处理）。
     */
    private static List<KillText> parseKillTextArray(JsonElement el) {
        if (el == null || !el.isJsonArray()) return null;
        List<KillText> list = new ArrayList<>();
        for (JsonElement item : el.getAsJsonArray()) {
            if (item == null || item.isJsonNull()) continue;
            if (item.isJsonPrimitive()) {
                String text = item.getAsString();
                if (!text.isEmpty()) list.add(new KillText(text, 1f));
            } else if (item.isJsonObject()) {
                JsonObject o = item.getAsJsonObject();
                String text = o.has("text") && !o.get("text").isJsonNull() ? o.get("text").getAsString() : "";
                float weight = o.has("weight") && !o.get("weight").isJsonNull() ? o.get("weight").getAsFloat() : 1f;
                int color = o.has("color") && !o.get("color").isJsonNull() ? o.get("color").getAsInt() : 0;
                if (!text.isEmpty()) list.add(new KillText(text, weight, color));
            }
        }
        return list;
    }

    public static class RatingGrade {
        public float minScore;
        public String text;
        public int color;
        public int index;
        public String imagePath;
        
        public RatingGrade() {
            this.index = 0;
            this.imagePath = "";
        }
        
        public RatingGrade(float minScore, String text, int color) {
            this(minScore, text, color, 0);
        }
        
        public RatingGrade(float minScore, String text, int color, int index) {
            this.minScore = minScore;
            this.text = text;
            this.color = color;
            this.index = index;
            this.imagePath = "";
        }
    }

    private DamageEngineConfig() {
        infoEntity.enabled = false;
        damageThresholds.add(new DamageThreshold(0f, 0xFFFFFFFF));
        damageThresholds.add(new DamageThreshold(25f, 0x3FA9F0));
        damageThresholds.add(new DamageThreshold(50f, 0xFC54FC));
        damageThresholds.add(new DamageThreshold(100f, 0xFFD700));
        
        ratingGrades.add(new RatingGrade(1000f, "S", 0xFFD700, 1));
        ratingGrades.add(new RatingGrade(500f, "A", 0xFF6347, 2));
        ratingGrades.add(new RatingGrade(250f, "B", 0x00BFFF, 3));
        ratingGrades.add(new RatingGrade(100f, "C", 0x32CD32, 4));
        ratingGrades.add(new RatingGrade(20f, "D", 0xA0A0A0, 5));

        // 全局伤害跳字 - 非玩家实体默认包含一项 All(全体实体,距离 0 = 无限制)
        globalEntityRules.add(new GlobalEntityRule("All", 0f));

        damageTypeColors.addAll(defaultDamageTypeColors());

        indicatorCharacterTextures.addAll(defaultCharacterTextures());

        killTexts.add(new KillText("Kill!", 1f, killTextColor));
    }

    public static DamageEngineConfig getInstance() {
        return INSTANCE;
    }

    // ---- HUD 布局：基准尺寸 + 统一缩放，保证窗口变化时控件相对位置不变 ----

    /** 当前窗口相对布局基准的整体缩放系数（以高度为准，避免窗口变宽时横向距离被拉伸）。 */
    public float hudLayoutScale(int guiHeight) {
        if (hudLayoutBaseHeight <= 0f) return 1f;
        return guiHeight / hudLayoutBaseHeight;
    }

    /** 布局基准宽度；未记录时退回当前宽度（等价 1:1）。 */
    public float hudBaseWidth(int guiWidth) {
        return hudLayoutBaseWidth > 0f ? hudLayoutBaseWidth : guiWidth;
    }

    public int resolveHudX(ModuleConfig m, int guiWidth, int guiHeight) {
        return Math.round(m.x * hudBaseWidth(guiWidth) * hudLayoutScale(guiHeight));
    }

    public int resolveHudY(ModuleConfig m, int guiHeight) {
        return m.resolveScreenY(guiHeight);
    }

    /** 模块最终缩放：用户设定的缩放 × 整体布局缩放。 */
    public float resolveHudScale(ModuleConfig m, int guiHeight) {
        return m.scale * hudLayoutScale(guiHeight);
    }

    public float resolveHudScaleX(ModuleConfig m, int guiHeight) {
        float w = m.widthScale > 0f ? m.widthScale : 1f;
        return m.scale * w * hudLayoutScale(guiHeight);
    }

    public float resolveHudScaleY(ModuleConfig m, int guiHeight) {
        float h = m.heightScale > 0f ? m.heightScale : 1f;
        return m.scale * h * hudLayoutScale(guiHeight);
    }

    /**
     * 全局伤害跳字 - 解析受害实体的显示距离(分项设置)。
     * <ul>
     *   <li>受害者为玩家:返回 {@link #globalIndicatorMaxDistance}(玩家显示距离,0 = 无限制)</li>
     *   <li>受害者为非玩家实体:由 {@link #globalEntityBlockMode} 与 {@link #globalEntityRules} 决定,
     *       显示模式(白名单)仅列表内实体(具体注册名或 All)显示;屏蔽模式(黑名单)列表内实体屏蔽,
     *       其余实体显示(距离取 All 项,无 All 时默认 {@link #DEFAULT_NON_PLAYER_DISTANCE});
     *       返回 null 表示不显示</li>
     * </ul>
     */
    public static final float DEFAULT_NON_PLAYER_DISTANCE = 128f;

    public Float resolveGlobalIndicatorDistance(Entity victim) {
        if (victim instanceof Player) {
            return globalIndicatorMaxDistance;
        }
        if (globalEntityRules == null || globalEntityRules.isEmpty()) {
            return null; // 未配置任何规则:不显示非玩家实体跳字
        }
        String regName = null;
        try {
            net.minecraft.resources.Identifier key = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType());
            regName = key == null ? null : key.toString();
        } catch (Exception ignored) {
            regName = null;
        }
        GlobalEntityRule allRule = null;
        GlobalEntityRule match = null;
        for (GlobalEntityRule r : globalEntityRules) {
            if (r == null || r.registryName == null || r.registryName.trim().isEmpty()) continue;
            if (r.isAll()) {
                allRule = r;
                continue;
            }
            if (regName != null && r.registryName.trim().equalsIgnoreCase(regName)) {
                match = r;
            }
        }
        GlobalEntityRule effective = match != null ? match : allRule;
        if (!globalEntityBlockMode) {
            // 显示模式(白名单):仅列表内实体(具体或 All)显示
            return effective != null ? effective.distance : null;
        }
        // 屏蔽模式(黑名单):列表内实体屏蔽;其余实体显示,距离取 All 项,无 All 时用默认距离
        if (effective != null) {
            return null;
        }
        return allRule != null ? allRule.distance : DEFAULT_NON_PLAYER_DISTANCE;
    }

    /**
     * 伤害跳字黑名单：屏蔽模式下列表内的非玩家实体命中时不显示伤害/击杀跳字。
     * <p>与 {@link #resolveGlobalIndicatorDistance} 不同，该判定同时作用于玩家自己造成的伤害，
     * 用于屏蔽训练假人等自带跳字的实体。</p>
     */
    public boolean isEntityBlocked(Entity victim) {
        if (!globalEntityBlockMode || victim == null) return false;
        if (victim instanceof Player) return false;
        if (globalEntityRules == null || globalEntityRules.isEmpty()) return false;
        String regName = null;
        try {
            net.minecraft.resources.Identifier key = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType());
            regName = key == null ? null : key.toString();
        } catch (Exception ignored) {
        }
        for (GlobalEntityRule r : globalEntityRules) {
            if (r == null || r.registryName == null || r.registryName.trim().isEmpty()) continue;
            if (r.isAll()) return true;
            if (regName != null && r.registryName.trim().equalsIgnoreCase(regName)) return true;
        }
        return false;
    }

    public static Path getProfileDir(String profile) {
        return CONFIG_DIR.resolve(profile);
    }

    public static Path getConfigFile(String profile) {
        return getProfileDir(profile).resolve("config.json");
    }

    public static Path getImagesDir() {
        return getProfileDir(currentProfile).resolve("images");
    }

    public static Path getSoundsDir() {
        return getProfileDir(currentProfile).resolve("sounds");
    }

    public static File resolveImageFile(File gameDirectory, String name) {
        if (name == null || name.trim().isEmpty()) return null;
        File base = new File(gameDirectory, getImagesDir().toString() + "/" + name.trim());
        File png = new File(base.getPath() + ".png");
        if (png.exists()) return png;
        File gif = new File(base.getPath() + ".gif");
        if (gif.exists()) return gif;
        File apng = new File(base.getPath() + ".apng");
        if (apng.exists()) return apng;
        return null;
    }

    public static List<String> getProfileNames() {
        List<String> names = new ArrayList<>();
        try {
            if (!Files.exists(CONFIG_DIR)) {
                Files.createDirectories(CONFIG_DIR);
            }
            File[] files = CONFIG_DIR.toFile().listFiles(File::isDirectory);
            if (files != null) {
                for (File f : files) {
                    if (new File(f, "config.json").exists()) {
                        names.add(f.getName());
                    }
                }
            }
        } catch (Exception ignored) {}
        if (names.isEmpty()) {
            names.add("default");
        }
        return names;
    }

    private static Path configPath;
    private static String currentProfile = "default";

    public static String getCurrentProfile() {
        return currentProfile;
    }

    public static void setCurrentProfile(String profile) {
        currentProfile = profile;
        configPath = getConfigFile(profile);
    }

    private static Path getConfigPath() {
        if (configPath == null) {
            configPath = getConfigFile("default");
        }
        return configPath;
    }

    private void migrateLegacyLayout() {
        try {
            Path oldConfig = CONFIG_DIR.resolve("config.json");
            Path defaultConfig = getConfigFile("default");
            if (Files.exists(oldConfig) && !Files.exists(defaultConfig)) {
                Files.createDirectories(getProfileDir("default"));
                Files.move(oldConfig, defaultConfig);
            }
            if (Files.isDirectory(LEGACY_PROFILES_DIR)) {
                File[] files = LEGACY_PROFILES_DIR.toFile().listFiles((d, n) -> n.endsWith(".json"));
                if (files != null) {
                    for (File f : files) {
                        String name = f.getName().replace(".json", "");
                        Path target = getConfigFile(name);
                        if (!Files.exists(target)) {
                            Files.createDirectories(getProfileDir(name));
                            Files.move(f.toPath(), target);
                        }
                    }
                }
            }
            Path oldImages = CONFIG_DIR.resolve("images");
            Path defaultImages = getProfileDir("default").resolve("images");
            if (Files.isDirectory(oldImages) && !Files.isDirectory(defaultImages)) {
                Files.createDirectories(getProfileDir("default"));
                Files.move(oldImages, defaultImages);
            }
        } catch (Exception ignored) {}
    }

    public void load() {
        load(null);
    }

    public void load(String profile) {
        try {
            if (!Files.exists(CONFIG_DIR)) {
                Files.createDirectories(CONFIG_DIR);
            }
            if (profile != null) {
                setCurrentProfile(profile);
            }
            migrateLegacyLayout();
            Path path = getConfigPath();
            if (!Files.exists(path)) {
                save();
                return;
            }
            
            try (Reader reader = Files.newBufferedReader(path)) {
                JsonObject raw = JsonParser.parseReader(reader).getAsJsonObject();
                // 旧字段 killText 也接受数组形态（元素为字符串或 {text, weight, color}），
                // 先摘出来单独解析，避免 Gson 把 String 字段当数组时报错。
                List<KillText> killTextArray = parseKillTextArray(raw.get("killText"));
                if (killTextArray != null) {
                    raw.remove("killText");
                }
                DamageEngineConfig loaded = GSON.fromJson(raw, DamageEngineConfig.class);
                if (loaded != null) {
                    if (killTextArray != null && (loaded.killTexts == null || loaded.killTexts.isEmpty())) {
                        loaded.killTexts = killTextArray;
                    }
                    // 旧配置没有该字段：默认开启客户端降级警告
                    if (!raw.has("showClientDowngradeWarning")) {
                        loaded.showClientDowngradeWarning = true;
                    }
                    if (!raw.has("damageTypeColors")) {
                        loaded.damageTypeColors = defaultDamageTypeColors();
                    }
                    if (!raw.has("infoBarWidth")) {
                        loaded.infoBarWidth = 80;
                    }
                    if (loaded.infoName == null) loaded.infoName = new InfoElement("TOP_LEFT", 0f, -12f);
                    if (loaded.infoAvatar == null) loaded.infoAvatar = new InfoElement("TOP_LEFT", -29f, -9f);
                    if (loaded.infoBar == null) loaded.infoBar = new InfoElement("TOP_LEFT", 0f, 0f);
                    if (loaded.infoHealth == null) loaded.infoHealth = new InfoElement("BOTTOM_LEFT", 0f, 3f);
                    if (loaded.infoArmor == null) loaded.infoArmor = new InfoElement("BOTTOM_LEFT", 46f, 3f);
                    if (loaded.infoEntity == null) loaded.infoEntity = new InfoElement("BOTTOM_RIGHT", 0f, 3f);
                    if (!raw.has("infoEntity")) loaded.infoEntity.enabled = false;
                    if (loaded.infoEntityType == null || loaded.infoEntityType.isEmpty()) loaded.infoEntityType = "minecraft:zombie";
                    for (InfoElement el : new InfoElement[]{loaded.infoName, loaded.infoAvatar, loaded.infoBar, loaded.infoHealth, loaded.infoArmor, loaded.infoEntity}) {
                        if (el.width <= 0f) el.width = 1f;
                        if (el.height <= 0f) el.height = 1f;
                    }
                    if (!raw.has("showInfoBackground")) loaded.showInfoBackground = true;
                    if (!raw.has("infoBarSmoothEnabled")) loaded.infoBarSmoothEnabled = true;
                    if (!raw.has("infoBarDamageTailEnabled")) loaded.infoBarDamageTailEnabled = true;
                    if (!raw.has("infoBarHealEnabled")) loaded.infoBarHealEnabled = true;
                    if (loaded.infoBarTexture == null) loaded.infoBarTexture = "";
                    for (ModuleConfig module : new ModuleConfig[]{
                        loaded.totalDamageConfig, loaded.comboConfig, loaded.historyConfig,
                        loaded.infoConfig, loaded.ratingConfig, loaded.ratingScoreConfig}) {
                        if (module != null) {
                            if (module.widthScale <= 0f) module.widthScale = 1f;
                            if (module.heightScale <= 0f) module.heightScale = 1f;
                            if (Math.abs(module.widthScale - module.heightScale) > 0.001f) {
                                float avg = (module.widthScale + module.heightScale) / 2f;
                                module.widthScale = avg;
                                module.heightScale = avg;
                            }
                        }
                    }
                    copyFrom(loaded);
                    // 旧配置没有该字段：迁移到新的默认值 60（显式写过 0 的保持不变）
                    if (!raw.has("hudMaxFps")) {
                        this.hudMaxFps = 60;
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void copyFrom(DamageEngineConfig loaded) {
        // General
        this.showDamage = loaded.showDamage;
        this.showClientDowngradeWarning = loaded.showClientDowngradeWarning;
        this.reduceAnimations = loaded.reduceAnimations;
        this.hudMaxFps = Math.max(0, loaded.hudMaxFps);
        this.indicatorMaxFps = Math.max(0, loaded.indicatorMaxFps);
        this.hideOnF1 = loaded.hideOnF1;
        this.hudInertiaMode = loaded.hudInertiaMode != null ? loaded.hudInertiaMode : "de_only";
        this.hudInertiaStrength = loaded.hudInertiaStrength > 0 ? loaded.hudInertiaStrength : 100;
        this.numberSeparator = loaded.numberSeparator;
        this.abbreviateNumbers = loaded.abbreviateNumbers;
        this.showDamageOverflow = loaded.showDamageOverflow;
        
        // Damage Display
        this.showDamageDisplay = loaded.showDamageDisplay;
        this.alignMode = loaded.alignMode != null ? loaded.alignMode : "right";
        this.decimalPlaces = loaded.decimalPlaces;
        this.normalColor = loaded.normalColor;
        this.critColor = loaded.critColor;
        this.resetEnabled = loaded.resetEnabled;
        this.resetTime = loaded.resetTime;
        this.showProgressBar = loaded.showProgressBar;
        this.progressBarColor = loaded.progressBarColor;
        this.showCombo = loaded.showCombo;
        this.comboColor = loaded.comboColor;
        this.showDamageHistory = loaded.showDamageHistory;
        this.recordOtherPlayers = loaded.recordOtherPlayers;
        this.shareDamage = loaded.shareDamage;
        this.historyDisappearanceTime = loaded.historyDisappearanceTime;
        this.historyLimit = loaded.historyLimit;
        this.historyDecimalPlaces = loaded.historyDecimalPlaces;
        
        // Damage Indicator
        this.showDamageIndicator = loaded.showDamageIndicator;
        this.indicatorMerge = loaded.indicatorMerge;
        // 旧配置只有布尔开关：true 迁移为「跟随实体」，false 为「关闭」
        this.indicatorTrackMode = loaded.indicatorTrackMode != null && !loaded.indicatorTrackMode.isEmpty()
            ? loaded.indicatorTrackMode
            : (loaded.indicatorTrackEntity ? "entity" : "off");
        this.indicatorDecimalPlaces = loaded.indicatorDecimalPlaces;
        this.indicatorMode = loaded.indicatorMode != null ? loaded.indicatorMode : "enhanced";
        this.indicatorCharClips = loaded.indicatorCharClips != null ? loaded.indicatorCharClips : "";
        this.indicatorTextProps = loaded.indicatorTextProps != null ? loaded.indicatorTextProps : "";
        this.indicatorBold = loaded.indicatorBold;
        this.indicatorFont = loaded.indicatorFont != null ? loaded.indicatorFont : "";
        this.indicatorMaxCount = Math.max(0, loaded.indicatorMaxCount);
        this.showHealIndicator = loaded.showHealIndicator;
        this.healIndicatorColor = loaded.healIndicatorColor;
        this.indicatorPrefixSign = loaded.indicatorPrefixSign;
        this.showGlobalDamageIndicator = loaded.showGlobalDamageIndicator;
        // 0 = 无限制,保留 0;负数视为无效回退默认
        this.globalIndicatorMaxDistance = loaded.globalIndicatorMaxDistance >= 0 ? loaded.globalIndicatorMaxDistance : 128.0f;
        this.globalIndicatorSmartHide = loaded.globalIndicatorSmartHide;
        this.globalEntityBlockMode = loaded.globalEntityBlockMode;
        if (loaded.globalEntityRules != null) {
            this.globalEntityRules = loaded.globalEntityRules;
        }
        this.killText = loaded.killText != null ? loaded.killText : "Kill!";
        // 击杀文本列表：新配置优先；旧配置只有单字符串时迁移成一条权重 1 的条目
        if (loaded.killTexts != null && !loaded.killTexts.isEmpty()) {
            this.killTexts = loaded.killTexts;
            // 旧条目没有单独颜色（0）：用全局击杀文本颜色补齐
            for (KillText k : this.killTexts) {
                if (k != null && k.color == 0) k.color = loaded.killTextColor;
            }
            syncLegacyKillText();
        } else {
            this.killTexts = new ArrayList<>();
            this.killTexts.add(new KillText(this.killText, 1f, loaded.killTextColor));
        }
        this.killTextColor = loaded.killTextColor;
        this.showKillIndicator = loaded.showKillIndicator;
        this.damageIndicatorNormalColor = loaded.damageIndicatorNormalColor;
        this.damageIndicatorCritColor = loaded.damageIndicatorCritColor;
        this.damageIndicatorKillColor = loaded.damageIndicatorKillColor;
        this.damageTypeColorsEnabled = loaded.damageTypeColorsEnabled;
        if (loaded.damageTypeColors != null) this.damageTypeColors = loaded.damageTypeColors;
        if (loaded.uniqueWeapons != null) this.uniqueWeapons = loaded.uniqueWeapons;
        this.indicatorTextureEnabled = loaded.indicatorTextureEnabled;
        if (loaded.indicatorCharacterTextures != null) {
            this.indicatorCharacterTextures = loaded.indicatorCharacterTextures;
        } else {
            this.indicatorCharacterTextures = defaultCharacterTextures();
        }
        this.indicatorTextureScale = loaded.indicatorTextureScale > 0f ? loaded.indicatorTextureScale : 1f;
        this.indicatorTextureSpacing = loaded.indicatorTextureSpacing;
        this.indicatorTextureBlink = loaded.indicatorTextureBlink;
        this.indicatorTextureBlinkSpeed = loaded.indicatorTextureBlinkSpeed > 0f ? loaded.indicatorTextureBlinkSpeed : 1.5f;
        this.indicatorTextureGradient = loaded.indicatorTextureGradient;
        this.indicatorTextureGradientColor = loaded.indicatorTextureGradientColor;

        // Hit Effect / Hit Sound
        this.hitEffectEnabled = loaded.hitEffectEnabled;
        this.hitEffectClips = loaded.hitEffectClips == null ? "" : loaded.hitEffectClips;
        if (loaded.weaponHitEffects != null) this.weaponHitEffects = loaded.weaponHitEffects;
        this.hitSoundEnabled = loaded.hitSoundEnabled;
        this.hitSoundFile = loaded.hitSoundFile == null ? "" : loaded.hitSoundFile;
        // 旧版本音量使用 0–1 的比例（默认 1.0），新版本是 0–100 的百分比：旧值自动换算
        float volume = loaded.hitSoundVolume;
        if (volume > 0f && volume <= 1f) volume *= 100f;
        this.hitSoundVolume = Math.max(0f, Math.min(100f, volume));
        if (loaded.weaponHitSounds != null) {
            this.weaponHitSounds = loaded.weaponHitSounds;
            for (WeaponHitSound w : this.weaponHitSounds) {
                if (w != null && w.volume > 0f && w.volume <= 1f) w.volume *= 100f;
            }
        }
        
        // Entity Info
        this.showInfo = loaded.showInfo;
        this.infoTrackTime = loaded.infoTrackTime;
        this.showInfoArmor = loaded.showInfoArmor;
        this.entityRenderEnabled = loaded.entityRenderEnabled;
        this.playerEntityRenderEnabled = loaded.playerEntityRenderEnabled;
        this.entityRenderBlockMode = loaded.entityRenderBlockMode;
        if (loaded.entityRenderRules != null) {
            this.entityRenderRules = loaded.entityRenderRules;
        }
        // 旧版本写下的 "fixed" 与现在的 "custom" 同义(都是"不跟随、按固定角度")
        this.entityRenderRotation = ("custom".equals(loaded.entityRenderRotation) || "fixed".equals(loaded.entityRenderRotation)) ? "custom" : "follow";
        this.entityRenderRotationAngle = loaded.entityRenderRotationAngle;
        this.crosshairEntityInfo = loaded.crosshairEntityInfo;
        this.crosshairEntityInfoDistance = loaded.crosshairEntityInfoDistance != null ? loaded.crosshairEntityInfoDistance : "vanilla";
        this.infoNoRoundedBorder = loaded.infoNoRoundedBorder;
        this.infoBackgroundColor = loaded.infoBackgroundColor;
        this.infoBackgroundOpacity = loaded.infoBackgroundOpacity;
        this.infoBarColor = loaded.infoBarColor;
        this.infoBarHealColor = loaded.infoBarHealColor;
        this.infoBarDamageColor = loaded.infoBarDamageColor;
        this.infoBarWidth = loaded.infoBarWidth > 0 ? loaded.infoBarWidth : 80;
        this.showInfoBackground = loaded.showInfoBackground;
        this.infoCustomLayoutEnabled = loaded.infoCustomLayoutEnabled;
        this.infoName = loaded.infoName;
        this.infoAvatar = loaded.infoAvatar;
        this.infoBar = loaded.infoBar;
        this.infoHealth = loaded.infoHealth;
        this.infoArmor = loaded.infoArmor;
        this.infoArmorAuto = loaded.infoArmorAuto;
        this.infoBarTextureEnabled = loaded.infoBarTextureEnabled;
        this.infoBarTexture = loaded.infoBarTexture != null ? loaded.infoBarTexture : "";
        this.infoBarSmoothEnabled = loaded.infoBarSmoothEnabled;
        this.infoBarDamageTailEnabled = loaded.infoBarDamageTailEnabled;
        this.infoBarHealEnabled = loaded.infoBarHealEnabled;
        this.infoBarRingEnabled = loaded.infoBarRingEnabled;
        this.infoBarRingRadius = loaded.infoBarRingRadius > 0f ? loaded.infoBarRingRadius : 22f;
        this.infoBarRingInnerRadius = loaded.infoBarRingInnerRadius > 0f ? loaded.infoBarRingInnerRadius : 15f;
        this.infoEntity = loaded.infoEntity;
        this.infoEntityType = loaded.infoEntityType;
        this.infoBackgroundWidth = loaded.infoBackgroundWidth;
        this.infoBackgroundHeight = loaded.infoBackgroundHeight;
        this.infoBackgroundLayer = loaded.infoBackgroundLayer;
        if (loaded.infoTextElements != null) this.infoTextElements = loaded.infoTextElements;
        
        // Rating
        this.showRating = loaded.showRating;
        this.showRatingScore = loaded.showRatingScore;
        this.showRatingScoreSource = loaded.showRatingScoreSource;
        this.ratingScoreMaxGains = Math.max(1, Math.min(10, loaded.ratingScoreMaxGains));
        // 旧默认 10 秒迁移到新的 20 秒；用户其它取值保持不动
        this.ratingResetTime = Math.abs(loaded.ratingResetTime - 10f) < 0.001f
            ? 20f : loaded.ratingResetTime;
        this.comboResetTime = loaded.comboResetTime > 0f ? loaded.comboResetTime : 10f;
        this.ratingUseImages = loaded.ratingUseImages;
        this.bonusRules = (loaded.bonusRules != null && !loaded.bonusRules.isEmpty())
            ? loaded.bonusRules : defaultBonusRules();
        migrateBonusRules();
        if (loaded.ratingGrades != null && !loaded.ratingGrades.isEmpty()) {
            this.ratingGrades = loaded.ratingGrades;
            for (int i = 0; i < this.ratingGrades.size(); i++) {
                this.ratingGrades.get(i).index = i + 1;
            }
        }
        
        // Debug
        this.debugMode = loaded.debugMode;
        this.debugShowDamageInfo = loaded.debugShowDamageInfo;
        this.debugShowPerformance = loaded.debugShowPerformance;
        
        // Preview
        this.previewEnabled = loaded.previewEnabled;
        this.hasShownWelcomeMessage = loaded.hasShownWelcomeMessage;
        
        // Module configs
        if (loaded.totalDamageConfig != null) this.totalDamageConfig = loaded.totalDamageConfig;
        if (loaded.comboConfig != null) this.comboConfig = loaded.comboConfig;
        if (loaded.historyConfig != null) this.historyConfig = loaded.historyConfig;
        if (loaded.infoConfig != null) this.infoConfig = loaded.infoConfig;
        if (loaded.ratingConfig != null) this.ratingConfig = loaded.ratingConfig;
        if (loaded.ratingScoreConfig != null) this.ratingScoreConfig = loaded.ratingScoreConfig;

        this.hudLayoutBaseWidth = loaded.hudLayoutBaseWidth;
        this.hudLayoutBaseHeight = loaded.hudLayoutBaseHeight;
        
        if (loaded.damageThresholds != null) {
            this.damageThresholds = loaded.damageThresholds;
        }
    }

    /** 把列表里第一条非空文本同步回旧字段 killText，保证旧版本读配置时仍能拿到文本。 */
    private void syncLegacyKillText() {
        if (killTexts != null) {
            for (KillText k : killTexts) {
                if (k != null && k.text != null && !k.text.isEmpty()) {
                    killText = k.text;
                    return;
                }
            }
        }
        if (killText == null || killText.isEmpty()) killText = "Kill!";
    }

    public void save() {
        try {
            syncLegacyKillText();
            Files.createDirectories(getConfigPath().getParent());
            try (Writer writer = Files.newBufferedWriter(getConfigPath())) {
                GSON.toJson(this, writer);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    
    public void resetToDefaults() {
        applyHardcodedDefaults();
        save();
    }
    
    private void applyHardcodedDefaults() {
        // General
        showDamage = true;
        showClientDowngradeWarning = true;
        reduceAnimations = false;
        hudMaxFps = 60;
        indicatorMaxFps = 0;
        hideOnF1 = true;
        hudInertiaMode = "de_only";
        hudInertiaStrength = 100;
        numberSeparator = true;
        abbreviateNumbers = false;
        showDamageOverflow = false;
        
        // Damage Display
        showDamageDisplay = true;
        alignMode = "right";
        decimalPlaces = 1;
        normalColor = 0xFFFFFFFF;
        critColor = 0xFFD700;
        resetEnabled = true;
        resetTime = 10.0f;
        showProgressBar = true;
        progressBarColor = 0xFFFFFFFF;
        showCombo = true;
        comboColor = 0xFFAA00;
        showDamageHistory = true;
        recordOtherPlayers = false;
        shareDamage = true;
        historyDisappearanceTime = 10.0f;
        historyLimit = 20;
        historyDecimalPlaces = 1;
        
        // Damage Indicator
        showDamageIndicator = true;
        indicatorMerge = false;
        indicatorTrackMode = "off";
        indicatorTrackEntity = false;
        indicatorDecimalPlaces = 1;
        indicatorMode = "enhanced";
        indicatorCharClips = "";
        indicatorTextProps = "";
        indicatorBold = false;
        indicatorFont = "";
        indicatorMaxCount = 0;
        showHealIndicator = false;
        healIndicatorColor = 0xFFB1EAC2;
        indicatorPrefixSign = false;
        showGlobalDamageIndicator = false;
        globalIndicatorMaxDistance = 128.0f;
        globalIndicatorSmartHide = false;
        globalEntityBlockMode = false;
        globalEntityRules.clear();
        // 重置后默认包含一项 All(全体实体,距离 0 = 无限制)
        globalEntityRules.add(new GlobalEntityRule("All", 0f));
        killText = "Kill!";
        killTextColor = 0xFFF9867D;
        killTexts.clear();
        killTexts.add(new KillText("Kill!", 1f, killTextColor));
        showKillIndicator = true;
        damageIndicatorNormalColor = 0xFFFFFFFF;
        damageIndicatorCritColor = 0xFFD700;
        damageIndicatorKillColor = 0xFFFC887E;
        damageTypeColorsEnabled = true;
        damageTypeColors.clear();
        damageTypeColors.addAll(defaultDamageTypeColors());
        uniqueWeapons.clear();
        indicatorTextureEnabled = false;
        indicatorCharacterTextures.clear();
        indicatorCharacterTextures.addAll(defaultCharacterTextures());
        indicatorTextureScale = 1.0f;
        indicatorTextureSpacing = 0f;
        indicatorTextureBlink = false;
        indicatorTextureBlinkSpeed = 1.5f;
        indicatorTextureGradient = false;
        indicatorTextureGradientColor = 0xFFB1EAC6;

        // Hit Effect / Hit Sound
        hitEffectEnabled = false;
        hitEffectClips = "";
        weaponHitEffects.clear();
        hitSoundEnabled = false;
        hitSoundFile = "";
        hitSoundVolume = 100f;
        weaponHitSounds.clear();
        
        // Entity Info
        showInfo = true;
        infoTrackTime = 15.0f;
        showInfoArmor = true;
        entityRenderEnabled = true;
        playerEntityRenderEnabled = false;
        entityRenderBlockMode = false;
        entityRenderRules.clear();
        entityRenderRotation = "custom";
        entityRenderRotationAngle = 30;
        crosshairEntityInfo = false;
        crosshairEntityInfoDistance = "vanilla";
        infoNoRoundedBorder = false;
        infoBackgroundColor = 0xFF000000;
        infoBackgroundOpacity = 25;
        infoBarColor = 0xFFB1EAC2;
        infoBarHealColor = 0xFFB1EAC2;
        infoBarDamageColor = 0xFFF9867D;
        infoBarWidth = 80;
        showInfoBackground = true;
        infoCustomLayoutEnabled = false;
        infoBackgroundWidth = 0;
        infoBackgroundHeight = 0;
        infoBackgroundLayer = 0;
        infoName = new InfoElement("TOP_LEFT", 0f, -12f);
        infoAvatar = new InfoElement("TOP_LEFT", -29f, -9f);
        infoBar = new InfoElement("TOP_LEFT", 0f, 0f);
        infoHealth = new InfoElement("BOTTOM_LEFT", 0f, 3f);
        infoArmor = new InfoElement("BOTTOM_LEFT", 46f, 3f);
        infoArmorAuto = true;
        infoTextElements.clear();
        infoBarTextureEnabled = false;
        infoBarTexture = "";
        infoBarSmoothEnabled = true;
        infoBarDamageTailEnabled = true;
        infoBarHealEnabled = true;
        infoBarRingEnabled = false;
        infoBarRingRadius = 22f;
        infoBarRingInnerRadius = 15f;
        infoEntity = new InfoElement("BOTTOM_RIGHT", 0f, 3f);
        infoEntity.enabled = false;
        infoEntityType = "minecraft:zombie";
        
        // Rating
        showRating = false;
        showRatingScore = false;
        showRatingScoreSource = true;
        ratingScoreMaxGains = 5;
        ratingScoreColor = 0xFFB1EAC2;
        ratingResetTime = 20f;
        comboResetTime = 10f;
        ratingUseImages = false;
        bonusRules.clear();
        bonusRules.addAll(defaultBonusRules());
        ratingGrades.clear();
        ratingGrades.add(new RatingGrade(1000f, "S", 0xFFD700, 1));
        ratingGrades.add(new RatingGrade(500f, "A", 0xFF6347, 2));
        ratingGrades.add(new RatingGrade(250f, "B", 0x00BFFF, 3));
        ratingGrades.add(new RatingGrade(100f, "C", 0x32CD32, 4));
        ratingGrades.add(new RatingGrade(20f, "D", 0xA0A0A0, 5));
        
        // Debug
        debugMode = false;
        debugShowDamageInfo = false;
        debugShowPerformance = false;
        
        // Preview
        previewEnabled = false;
        
        // Module configs
        totalDamageConfig = new ModuleConfig(0.8171875f, 0.38462415f, 0.95652175f);
        comboConfig = new ModuleConfig(0.8828125f, 0.2611276f, 0.95652175f);
        historyConfig = new ModuleConfig(0.9359375f, 0.3305973f, 0.95652175f);
        infoConfig = new ModuleConfig(0.6359375f, 0.38017642f, 0.5539445f);
        ratingConfig = new ModuleConfig(0.7867187f, 0.31508327f, 1.4066461f);
        ratingScoreConfig = new ModuleConfig(0.5953125f, 0.43195266f, 1.0f);
        hudLayoutBaseWidth = 0f;
        hudLayoutBaseHeight = 0f;
        
        damageThresholds.clear();
        damageThresholds.add(new DamageThreshold(0f, 0xFFFFFFFF));
        damageThresholds.add(new DamageThreshold(25f, 0x3FA9F0));
        damageThresholds.add(new DamageThreshold(50f, 0xFC54FC));
        damageThresholds.add(new DamageThreshold(100f, 0xFFD700));
    }
}
