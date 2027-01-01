package damage.engine.client.gui;

import anima.api.AnimaApi;
import com.google.gson.GsonBuilder;
import damage.engine.DamageEngineConfig;
import damage.engine.hud.DamageHud;
import damage.engine.hud.indicator.DamageIndicator;
import mitama.configlib.client.gui.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class AppearanceScreen extends ConfigScreen {
    private final DamageEngineConfig config;
    private String configSnapshot;

    private static final String[] TAB_KEYS = {
        "tab.damage-engine.general",
        "tab.damage-engine.appearance_display",
        "tab.damage-engine.appearance_indicator",
        "tab.damage-engine.appearance_entity",
        "tab.damage-engine.appearance_rating",
        "tab.damage-engine.hit_effect",
        "tab.damage-engine.hit_sound"
    };

    public AppearanceScreen(Screen parent) {
        super(parent, Component.translatable("title.damage-engine.appearance"));
        this.config = DamageEngineConfig.getInstance();
        this.config.load();
        this.configSnapshot = snapshot();
    }

    private String snapshot() {
        return new GsonBuilder().setPrettyPrinting().create().toJson(config);
    }

    @Override
    protected String[] tabKeys() {
        return TAB_KEYS;
    }

    @Override
    protected void buildTab(int tab) {
        switch (tab) {
            case 0 -> initGeneralTab();
            case 1 -> initDisplayTab();
            case 2 -> initIndicatorTab();
            case 3 -> initEntityTab();
            case 4 -> initRatingTab();
            case 5 -> initHitEffectTab();
            case 6 -> initHitSoundTab();
        }
    }

    private void initGeneralTab() {
        addOption(new ButtonActionEntry("option.damage-engine.indicator_font", fontButtonText(),
            () -> this.minecraft.setScreen(new FontSelectScreen(this, config.indicatorFont, v -> {
                config.indicatorFont = v;
                markChanged();
            }))));
    }

    private Component fontButtonText() {
        String f = config.indicatorFont == null ? "" : config.indicatorFont.trim();
        return f.isEmpty() ? Component.translatable("option.damage-engine.indicator_font.default") : Component.literal(f);
    }

    @Override
    protected void saveConfig() {
        config.save();
    }

    @Override
    protected void reloadConfig() {
        config.load();
    }

    @Override
    protected boolean computeDirty() {
        return !snapshot().equals(configSnapshot);
    }

    @Override
    protected Component saveButtonText() {
        return Component.translatable("button.damage-engine.save_close");
    }

    @Override
    protected Component searchHint() {
        return Component.translatable("text.damage-engine.search");
    }

    @Override
    protected Component unsavedChangesTitle() {
        return Component.translatable("text.damage-engine.unsaved_changes_title");
    }

    @Override
    protected Component unsavedChangesMessage() {
        return Component.translatable("text.damage-engine.unsaved_changes");
    }

    @Override
    protected void addFooterWidgets(int footerY) {
        int buttonY = footerY + 5;
        final StyledButton[] previewBtnRef = new StyledButton[1];
        previewBtnRef[0] = new StyledButton(5, buttonY, 80, 20,
            Component.translatable("text.damage-engine.preview").append(": ").append(
                Component.translatable(config.previewEnabled ? "options.on" : "options.off")
                    .withColor(config.previewEnabled ? 0xFFB5F0C6 : 0xFFFC887E)), () -> {
            config.previewEnabled = !config.previewEnabled;
            previewBtnRef[0].setMessage(Component.translatable("text.damage-engine.preview").append(": ").append(
                Component.translatable(config.previewEnabled ? "options.on" : "options.off")
                    .withColor(config.previewEnabled ? 0xFFB5F0C6 : 0xFFFC887E)));
        });
        this.addRenderableWidget(previewBtnRef[0]);
    }

    @Override
    protected void extractFooterOverlay(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float delta) {
        if (config.previewEnabled) {
            new DamageHud().renderPreview(guiGraphics, 30, this.height - 30);
        }
    }

    private static Component modeText(String mode) {
        boolean off = "off".equals(mode) || "block".equals(mode);
        return Component.translatable("option.damage-engine.mode." + mode)
            .withColor(off ? 0xFFFC887E : 0xFFB5F0C6);
    }

    private float indicatorTextScale() {
        try {
            String raw = config.indicatorTextProps;
            if (raw == null || raw.isBlank()) return 1f;
            com.google.gson.JsonElement el = com.google.gson.JsonParser.parseString(raw);
            if (el.isJsonObject()) {
                com.google.gson.JsonObject o = el.getAsJsonObject();
                if (o.has("scale") && !o.get("scale").isJsonNull()) {
                    return o.get("scale").getAsFloat();
                }
            }
        } catch (Exception ignored) {
        }
        return 1f;
    }

    private void setIndicatorTextScale(float scale) {
        float value = Mth.clamp(scale, 0.1f, 5f);
        com.google.gson.JsonObject o;
        try {
            String raw = config.indicatorTextProps;
            o = (raw == null || raw.isBlank())
                ? new com.google.gson.JsonObject()
                : com.google.gson.JsonParser.parseString(raw).getAsJsonObject();
        } catch (Exception e) {
            o = new com.google.gson.JsonObject();
        }
        o.addProperty("scale", value);
        config.indicatorTextProps = o.toString();
    }

    private boolean indicatorDistanceScale() {
        try {
            String raw = config.indicatorTextProps;
            if (raw == null || raw.isBlank()) return false;
            com.google.gson.JsonElement el = com.google.gson.JsonParser.parseString(raw);
            if (el.isJsonObject()) {
                com.google.gson.JsonObject o = el.getAsJsonObject();
                if (o.has("distanceScale") && !o.get("distanceScale").isJsonNull()) {
                    return o.get("distanceScale").getAsBoolean();
                }
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private void setIndicatorDistanceScale(boolean enabled) {
        com.google.gson.JsonObject o;
        try {
            String raw = config.indicatorTextProps;
            o = (raw == null || raw.isBlank())
                ? new com.google.gson.JsonObject()
                : com.google.gson.JsonParser.parseString(raw).getAsJsonObject();
        } catch (Exception e) {
            o = new com.google.gson.JsonObject();
        }
        o.addProperty("distanceScale", enabled);
        config.indicatorTextProps = o.toString();
    }

    private void initDisplayTab() {
        addOption(new HexColorEntry("option.damage-engine.normalColor", config.normalColor, v -> { config.normalColor = v; markChanged(); }));
        addOption(new HexColorEntry("option.damage-engine.critColor", config.critColor, v -> { config.critColor = v; markChanged(); }));
        addOption(new ExpandableHeaderEntry("option.damage-engine.total_damage_colors", "total_damage_colors", v -> refreshOptions()));
        if (isExpanded("total_damage_colors")) {
            config.damageThresholds.sort((a, b) -> Float.compare(a.threshold, b.threshold));
            if (config.damageThresholds.isEmpty()) {
                addOption(new InfoEntry("text.damage-engine.empty_list"));
            }
            for (DamageEngineConfig.DamageThreshold dt : new ArrayList<>(config.damageThresholds)) {
                addOption(new DamageThresholdEntry(dt, () -> {
                    config.damageThresholds.remove(dt);
                    markChanged();
                    refreshOptions();
                }));
            }
            addOption(new AddButtonEntry(() -> {
                float nextVal = 0f;
                if (!config.damageThresholds.isEmpty()) {
                    nextVal = config.damageThresholds.get(config.damageThresholds.size() - 1).threshold + 50f;
                }
                config.damageThresholds.add(new DamageEngineConfig.DamageThreshold(nextVal, 0xFFFFFFFF));
                markChanged();
                refreshOptions();
            }));
        }
        addOption(new HexColorEntry("option.damage-engine.progressBarColor", config.progressBarColor, v -> { config.progressBarColor = v; markChanged(); }));
        addOption(new HexColorEntry("option.damage-engine.comboColor", config.comboColor, v -> { config.comboColor = v; markChanged(); }));
    }

    private void initIndicatorTab() {
        addOption(new ModeSelectorEntry("option.damage-engine.indicatorMode", config.indicatorMode,
            new String[]{"enhanced", "cloud"},
            Component.translatable("hint.damage-engine.indicatorMode"),
            v -> { config.indicatorMode = v; markChanged(); }, AppearanceScreen::modeText));

        addOption(new ButtonActionEntry("option.damage-engine.animationEditor", "button.damage-engine.open",
            () -> openAnimationEditor("indicator")));

        addOption(new NumericEntry("option.damage-engine.indicator_text_scale", indicatorTextScale(),
            v -> { setIndicatorTextScale(v); markChanged(); },
            Component.translatable("hint.damage-engine.indicator_text_scale")));

        addOption(new BooleanOptionEntry("option.damage-engine.indicator_distance_scale", indicatorDistanceScale(),
            v -> { setIndicatorDistanceScale(v); markChanged(); },
            Component.translatable("hint.damage-engine.indicator_distance_scale")));

        addOption(new HexColorEntry("option.damage-engine.damageIndicatorNormalColor", config.damageIndicatorNormalColor, v -> { config.damageIndicatorNormalColor = v; markChanged(); }));
        addOption(new HexColorEntry("option.damage-engine.damageIndicatorCritColor", config.damageIndicatorCritColor, v -> { config.damageIndicatorCritColor = v; markChanged(); }));
        addOption(new BooleanOptionEntry("option.damage-engine.indicatorBold", config.indicatorBold, v -> { config.indicatorBold = v; markChanged(); }));
        addOption(new HexColorEntry("option.damage-engine.healIndicatorColor", config.healIndicatorColor, v -> { config.healIndicatorColor = v; markChanged(); }));

        addOption(new ExpandableHeaderEntry("option.damage-engine.killText", "kill_texts", v -> refreshOptions(),
            Component.translatable("hint.damage-engine.kill_texts")));
        if (isExpanded("kill_texts")) {
            if (config.killTexts == null) config.killTexts = new ArrayList<>();
            if (config.killTexts.isEmpty()) {
                addOption(new InfoEntry("text.damage-engine.empty_list"));
            }
            for (DamageEngineConfig.KillText kt : new ArrayList<>(config.killTexts)) {
                if (kt == null) continue;
                addOption(new KillTextEntry(kt, () -> {
                    config.killTexts.remove(kt);
                    markChanged();
                    refreshOptions();
                }));
            }
            addOption(new AddButtonEntry(() -> {
                config.killTexts.add(new DamageEngineConfig.KillText("Kill!", 1f, config.killTextColor));
                markChanged();
                refreshOptions();
            }));
        }

        addOption(new ExpandableHeaderEntry("option.damage-engine.damage_type_colors", "damage_type_colors", v -> refreshOptions(),
            Component.translatable("hint.damage-engine.damage_type_colors")));
        if (isExpanded("damage_type_colors")) {
            addOption(new BooleanOptionEntry("option.damage-engine.damage_type_colors_enabled",
                config.damageTypeColorsEnabled, v -> { config.damageTypeColorsEnabled = v; markChanged(); }));
            if (config.damageTypeColors == null) config.damageTypeColors = new ArrayList<>();
            if (config.damageTypeColors.isEmpty()) {
                addOption(new InfoEntry("text.damage-engine.empty_list"));
            }
            for (DamageEngineConfig.DamageTypeColor entry : new ArrayList<>(config.damageTypeColors)) {
                if (entry == null) continue;
                addOption(new DamageTypeColorEntry(entry, () -> {
                    config.damageTypeColors.remove(entry);
                    markChanged();
                    refreshOptions();
                }));
            }
            addOption(new AddButtonEntry(() -> {
                config.damageTypeColors.add(new DamageEngineConfig.DamageTypeColor("", 0xFFFFFFFF));
                markChanged();
                refreshOptions();
            }));
        }

        addOption(new ExpandableHeaderEntry("option.damage-engine.unique_weapons", "unique_weapons", v -> refreshOptions(),
            Component.translatable("hint.damage-engine.unique_weapons")));
        if (isExpanded("unique_weapons")) {
            if (config.uniqueWeapons == null) config.uniqueWeapons = new ArrayList<>();
            if (config.uniqueWeapons.isEmpty()) {
                addOption(new InfoEntry("text.damage-engine.empty_list"));
            }
            for (DamageEngineConfig.UniqueWeapon entry : new ArrayList<>(config.uniqueWeapons)) {
                if (entry == null) continue;
                addOption(new UniqueWeaponEntry(entry, () -> {
                    config.uniqueWeapons.remove(entry);
                    markChanged();
                    refreshOptions();
                }));
            }
            addOption(new AddButtonEntry(() -> {
                config.uniqueWeapons.add(new DamageEngineConfig.UniqueWeapon("", 0, "", 0));
                markChanged();
                refreshOptions();
            }));
        }

        addOption(new ButtonActionEntry("option.damage-engine.indicator_texture", Component.literal(">"), () -> {
            playClickSound();
            this.minecraft.setScreen(new IndicatorTextureScreen(this, config));
        }));
    }

    private void initEntityTab() {
        addOption(new BooleanOptionEntry("option.damage-engine.entity_render", config.entityRenderEnabled,
            v -> { config.entityRenderEnabled = v; markChanged(); },
            Component.translatable("hint.damage-engine.entity_render")));
        addOption(new BooleanOptionEntry("option.damage-engine.player_entity_render", config.playerEntityRenderEnabled,
            v -> { config.playerEntityRenderEnabled = v; markChanged(); },
            Component.translatable("hint.damage-engine.player_entity_render")));
        addOption(new ModeSelectorEntry("option.damage-engine.entity_render_rotation", config.entityRenderRotation,
            new String[]{"follow", "custom"}, Component.translatable("hint.damage-engine.entity_render_rotation"),
            v -> { config.entityRenderRotation = v; markChanged(); refreshOptions(); }, AppearanceScreen::modeText));
        IntegerSliderEntry angleEntry = new IntegerSliderEntry("option.damage-engine.entity_render_rotation_angle",
            config.entityRenderRotationAngle, 0, 360, v -> {
                config.entityRenderRotationAngle = v;
                markChanged();
                DamageHud.infoPreviewEntity = this.minecraft.player;
            }, true);
        angleEntry.setEnabled("custom".equals(config.entityRenderRotation));
        addOption(angleEntry);
        addOption(new ExpandableHeaderEntry("option.damage-engine.entity_render_block", "entity_render_block",
            v -> refreshOptions(), Component.translatable("hint.damage-engine.entity_registry_name")));
        if (isExpanded("entity_render_block")) {
            addOption(new BooleanOptionEntry("option.damage-engine.entity_render_block_mode", config.entityRenderBlockMode,
                v -> { config.entityRenderBlockMode = v; markChanged(); },
                Component.translatable("hint.damage-engine.entity_registry_name")));
            if (config.entityRenderRules == null) config.entityRenderRules = new ArrayList<>();
            for (DamageEngineConfig.GlobalEntityRule r : new ArrayList<>(config.entityRenderRules)) {
                if (r == null) continue;
                addOption(new TextFieldWithDeleteEntry("text.damage-engine.registry_name", r.registryName,
                    s -> { r.registryName = s; markChanged(); }, () -> {
                    config.entityRenderRules.remove(r);
                    markChanged();
                    refreshOptions();
                }));
            }
            addOption(new AddButtonEntry(() -> {
                config.entityRenderRules.add(new DamageEngineConfig.GlobalEntityRule("", 0f));
                markChanged();
                refreshOptions();
            }));
        }
        addOption(new BooleanOptionEntry("option.damage-engine.infoNoRoundedBorder", config.infoNoRoundedBorder, v -> { config.infoNoRoundedBorder = v; markChanged(); }));
        addOption(new HexColorEntry("option.damage-engine.infoBackgroundColor", config.infoBackgroundColor, v -> { config.infoBackgroundColor = v; markChanged(); }));
        addOption(new IntegerSliderEntry("option.damage-engine.infoBackgroundOpacity", config.infoBackgroundOpacity, 0, 100, v -> { config.infoBackgroundOpacity = v; markChanged(); }, true));
        addOption(new HexColorEntry("option.damage-engine.infoBarColor", config.infoBarColor, v -> { config.infoBarColor = v; markChanged(); }));
        addOption(new HexColorEntry("option.damage-engine.infoBarHealColor", config.infoBarHealColor, v -> { config.infoBarHealColor = v; markChanged(); }));
        addOption(new HexColorEntry("option.damage-engine.infoBarDamageColor", config.infoBarDamageColor, v -> { config.infoBarDamageColor = v; markChanged(); }));
        addOption(new ButtonActionEntry("option.damage-engine.info_customize", Component.literal(">"), () -> {
            playClickSound();
            this.minecraft.setScreen(new InfoConfigScreen(this, config));
        }));
    }

    private void initRatingTab() {
        addOption(new HexColorEntry("option.damage-engine.ratingScoreColor", config.ratingScoreColor, v -> { config.ratingScoreColor = v; markChanged(); }));

        addOption(new ExpandableHeaderEntry("option.damage-engine.rating_grades", "rating_grades", v -> refreshOptions()));
        if (isExpanded("rating_grades")) {
            config.ratingGrades.sort((a, b) -> Float.compare(b.minScore, a.minScore));
            for (int i = 0; i < config.ratingGrades.size(); i++) {
                config.ratingGrades.get(i).index = i + 1;
            }
            if (config.ratingGrades.isEmpty()) {
                addOption(new InfoEntry("text.damage-engine.empty_list"));
            }
            for (DamageEngineConfig.RatingGrade g : new ArrayList<>(config.ratingGrades)) {
                addOption(new RatingGradeEntry(g, () -> {
                    config.ratingGrades.remove(g);
                    markChanged();
                    refreshOptions();
                }));
            }
            addOption(new AddButtonEntry(() -> {
                int nextIndex = config.ratingGrades.size() + 1;
                config.ratingGrades.add(new DamageEngineConfig.RatingGrade(0f, "F", 0xFFFFFFFF, nextIndex));
                markChanged();
                refreshOptions();
            }));
        }

        addOption(new ExpandableHeaderEntry("option.damage-engine.rating_appearance", "rating_appearance", v -> refreshOptions()));
        if (isExpanded("rating_appearance")) {
            addOption(new BooleanOptionEntry("option.damage-engine.rating_use_images", config.ratingUseImages, v -> {
                config.ratingUseImages = v;
                markChanged();
            }));
            config.ratingGrades.sort((a, b) -> Float.compare(b.minScore, a.minScore));
            for (int i = 0; i < config.ratingGrades.size(); i++) {
                config.ratingGrades.get(i).index = i + 1;
            }
            for (DamageEngineConfig.RatingGrade g : new ArrayList<>(config.ratingGrades)) {
                addOption(new RatingGradeAppearanceEntry(g, config));
            }
        }
    }

    private void openAnimationEditor(String activeId) {
        playClickSound();
        Minecraft mc = Minecraft.getInstance();
        if (!AnimaApi.isConfigWorld()) {
            mc.setScreen(new ConfigWorldNeededScreen(this, () -> openAnimationEditor(activeId)));
            return;
        }
        AnimaApi.openClipEditor(this, "伤害引擎", animationSourceList(), "hit_effect".equals(activeId) ? 1 : 0);
    }

    /** 供 Anima 按键入口 / 顶部「切换 mod」使用：本模组可编辑的动画列表。 */
    public static java.util.List<AnimaApi.ModAnimation> animationSourceList() {
        DamageEngineConfig config = DamageEngineConfig.getInstance();
        java.util.List<AnimaApi.ModAnimation> animations = new java.util.ArrayList<>();
        animations.add(new AnimaApi.ModAnimation("indicator", "伤害跳字",
            DamageIndicator::charClipsJson, DamageIndicator::textPropsJson, DamageIndicator.PREVIEW_TEXT, result -> {
                config.indicatorCharClips = result.clips().toString();
                config.indicatorTextProps = result.textProps().toString();
                config.save();
            }));
        animations.add(new AnimaApi.ModAnimation("hit_effect", "打击粒子",
            () -> parseAnimationClips(config.hitEffectClips), com.google.gson.JsonObject::new, "CRIT", result -> {
                config.hitEffectClips = result.clips().toString();
                config.save();
            }));
        return animations;
    }

    /** 向 Anima 注册本模组的可编辑动画来源。 */
    public static void registerAnimationSource() {
        AnimaApi.registerAnimationSource(new AnimaApi.ModAnimationSource("damage_engine", "伤害引擎", AppearanceScreen::animationSourceList, AppearanceScreen::new));
    }

    private static com.google.gson.JsonArray parseAnimationClips(String json) {
        com.google.gson.JsonArray clips = new com.google.gson.JsonArray();
        if (json != null && !json.isBlank()) {
            try {
                com.google.gson.JsonElement el = com.google.gson.JsonParser.parseString(json);
                if (el.isJsonArray()) clips = el.getAsJsonArray();
            } catch (Exception ignored) {
            }
        }
        return clips;
    }

    private void openHitEffectClipEditor(String currentClips, java.util.function.Consumer<String> onSave) {
        playClickSound();
        Minecraft mc = Minecraft.getInstance();
        if (!anima.api.AnimaApi.isConfigWorld()) {
            mc.setScreen(new ConfigWorldNeededScreen(this, () -> openHitEffectClipEditor(currentClips, onSave)));
            return;
        }
        com.google.gson.JsonArray clips = parseAnimationClips(currentClips);
        anima.api.AnimaApi.openClipEditor(this, clips, new com.google.gson.JsonObject(), "CRIT",
            result -> onSave.accept(result.clips().toString()));
    }

    private static String imageNameForWeapon(String itemId) {
        String s = itemId == null ? "weapon" : itemId.trim().toLowerCase(java.util.Locale.ROOT);
        int idx = s.indexOf(':');
        if (idx >= 0) s = s.substring(idx + 1);
        s = s.replaceAll("[^a-z0-9_.-]", "_");
        if (s.isEmpty()) s = "weapon";
        return "hitfx_" + s;
    }

    private void initHitEffectTab() {
        addOption(new BooleanOptionEntry("option.damage-engine.hitEffectEnabled", config.hitEffectEnabled,
            v -> { config.hitEffectEnabled = v; markChanged(); }));
        addOption(new ButtonActionEntry("option.damage-engine.hitEffectClips", "button.damage-engine.open",
            () -> openAnimationEditor("hit_effect")));

        addOption(new ExpandableHeaderEntry("option.damage-engine.weapon_hit_effects", "weapon_hit_effects", v -> refreshOptions()));
        if (isExpanded("weapon_hit_effects")) {
            if (config.weaponHitEffects.isEmpty()) {
                addOption(new InfoEntry("text.damage-engine.empty_list"));
            }
            for (DamageEngineConfig.WeaponHitEffect e : new ArrayList<>(config.weaponHitEffects)) {
                if (e == null) continue;
                addOption(new WeaponHitEffectEntry(e, () -> {
                    config.weaponHitEffects.remove(e);
                    markChanged();
                    refreshOptions();
                }));
            }
            addOption(new AddButtonEntry(() -> {
                config.weaponHitEffects.add(new DamageEngineConfig.WeaponHitEffect(""));
                markChanged();
                refreshOptions();
            }));
        }
    }

    private void initHitSoundTab() {
        addOption(new BooleanOptionEntry("option.damage-engine.hitSoundEnabled", config.hitSoundEnabled,
            v -> { config.hitSoundEnabled = v; markChanged(); }));
        addOption(new TextFieldEntry("option.damage-engine.hitSoundFile", config.hitSoundFile,
            v -> { config.hitSoundFile = v; markChanged(); }, 64));
        addOption(new ButtonActionEntry("option.damage-engine.hitSoundImport", "button.damage-engine.import_sound", () -> {
            playClickSound();
            damage.engine.hud.HitSoundManager.importSoundFile(name -> {
                if (name != null) {
                    config.hitSoundFile = name;
                    markChanged();
                    refreshOptions();
                }
            });
        }));
        addOption(new NumericEntry("option.damage-engine.hitSoundVolume", config.hitSoundVolume,
            v -> { config.hitSoundVolume = Math.max(0f, Math.min(100f, Math.round(v))); markChanged(); },
            Component.translatable("hint.damage-engine.hitSoundVolume")));

        addOption(new ExpandableHeaderEntry("option.damage-engine.weapon_hit_sounds", "weapon_hit_sounds", v -> refreshOptions()));
        if (isExpanded("weapon_hit_sounds")) {
            if (config.weaponHitSounds.isEmpty()) {
                addOption(new InfoEntry("text.damage-engine.empty_list"));
            }
            for (DamageEngineConfig.WeaponHitSound e : new ArrayList<>(config.weaponHitSounds)) {
                if (e == null) continue;
                addOption(new WeaponHitSoundEntry(e, () -> {
                    config.weaponHitSounds.remove(e);
                    markChanged();
                    refreshOptions();
                }));
            }
            addOption(new AddButtonEntry(() -> {
                config.weaponHitSounds.add(new DamageEngineConfig.WeaponHitSound(""));
                markChanged();
                refreshOptions();
            }));
        }
    }

    static void pickImageFile(String destName, java.util.function.Consumer<Boolean> onDone) {
        Thread thread = new Thread(() -> {
            boolean ok = pickImageFileBlocking(destName);
            Minecraft.getInstance().execute(() -> onDone.accept(ok));
        }, "DE-ImagePicker");
        thread.setDaemon(true);
        thread.start();
    }

    public static void pickHitEffectImage(java.util.function.Consumer<String> onPicked) {
        java.io.File imagesDir = new java.io.File(Minecraft.getInstance().gameDirectory, DamageEngineConfig.getImagesDir().toString());
        String destName = "hitfx_1";
        for (int i = 1; i < 1000; i++) {
            destName = "hitfx_" + i;
            if (!new java.io.File(imagesDir, destName + ".png").exists()
                && !new java.io.File(imagesDir, destName + ".gif").exists()
                && !new java.io.File(imagesDir, destName + ".apng").exists()) break;
        }
        final String chosen = destName;
        pickImageFile(chosen, ok -> {
            if (ok) onPicked.accept(chosen);
        });
    }

    private static java.io.File showAwtImageDialog(java.io.File imagesDir) throws Exception {
        if (java.awt.GraphicsEnvironment.isHeadless()) {
            throw new IllegalStateException("headless");
        }
        final java.io.File[] result = new java.io.File[1];
        java.awt.EventQueue.invokeAndWait(() -> {
            java.awt.Frame frame = new java.awt.Frame();
            java.awt.FileDialog dialog = new java.awt.FileDialog(frame, "Choose Image", java.awt.FileDialog.LOAD);
            dialog.setDirectory(imagesDir.getAbsolutePath());
            dialog.setFile("*.png;*.gif;*.apng");
            dialog.setMultipleMode(false);
            dialog.setAlwaysOnTop(true);
            dialog.setVisible(true);
            String file = dialog.getFile();
            String dir = dialog.getDirectory();
            if (file != null && dir != null) {
                result[0] = new java.io.File(dir, file);
            }
            dialog.dispose();
            frame.dispose();
        });
        return result[0];
    }

    private static java.io.File showPowerShellImageDialog(java.io.File imagesDir) throws Exception {
        String script =
            "try { Add-Type -TypeDefinition 'using System.Runtime.InteropServices; public class DE_DPI { [DllImport(\"user32.dll\")] public static extern bool SetProcessDPIAware(); }'; [DE_DPI]::SetProcessDPIAware() | Out-Null } catch {};" +
            "[System.Reflection.Assembly]::LoadWithPartialName('System.Windows.Forms') | Out-Null;" +
            "$dlg = New-Object System.Windows.Forms.OpenFileDialog;" +
            "$dlg.InitialDirectory = '" + imagesDir.getAbsolutePath().replace("'", "''") + "';" +
            "$dlg.Filter = 'Images (*.png;*.gif;*.apng)|*.png;*.gif;*.apng|All Files (*.*)|*.*';" +
            "$dlg.Title = 'Choose Image';" +
            "$dlg.ShowDialog() | Out-Null;" +
            "'DE_PATH:' + $dlg.FileName";
        String encoded = java.util.Base64.getEncoder().encodeToString(
            script.getBytes(java.nio.charset.StandardCharsets.UTF_16LE));
        ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-EncodedCommand", encoded);
        pb.redirectErrorStream(true);
        Process process = pb.start();
        java.io.BufferedReader reader = new java.io.BufferedReader(
            new java.io.InputStreamReader(process.getInputStream(), java.nio.charset.StandardCharsets.UTF_8));
        String selectedPath = null;
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.trim().isEmpty()) continue;
            if (line.startsWith("DE_PATH:")) {
                selectedPath = line.substring("DE_PATH:".length()).trim();
            } else {
                damage.engine.DamageEngineClient.LOGGER.info("[DE picker] {}", line);
            }
        }
        process.waitFor();
        return selectedPath == null || selectedPath.isEmpty() ? null : new java.io.File(selectedPath);
    }

    private static boolean importImage(java.io.File selectedFile, java.io.File imagesDir, String destName) {
        if (selectedFile == null || !selectedFile.exists()) return false;
        try {
            String lower = selectedFile.getName().toLowerCase();
            String ext = lower.endsWith(".gif") ? ".gif" : lower.endsWith(".apng") ? ".apng" : ".png";
            java.io.File destFile = new java.io.File(imagesDir, destName + ext);
            java.nio.file.Files.copy(selectedFile.toPath(), destFile.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            for (String otherExt : new String[]{".png", ".gif", ".apng"}) {
                if (!otherExt.equals(ext)) {
                    java.nio.file.Files.deleteIfExists(new java.io.File(imagesDir, destName + otherExt).toPath());
                }
            }
            damage.engine.DamageEngineClient.LOGGER.info("[DE] image imported: {} -> {}", selectedFile, destFile);
            return true;
        } catch (Exception e) {
            damage.engine.DamageEngineClient.LOGGER.error("[DE] image import failed: {}", e.toString());
            return false;
        }
    }

    private static boolean pickImageFileBlocking(String destName) {
        java.io.File imagesDir = new java.io.File(Minecraft.getInstance().gameDirectory, DamageEngineConfig.getImagesDir().toString());
        if (!imagesDir.exists()) imagesDir.mkdirs();
        java.io.File selectedFile = null;
        if (System.getProperty("os.name").toLowerCase().startsWith("windows")) {
            boolean dialogShown = false;
            try {
                selectedFile = showAwtImageDialog(imagesDir);
                dialogShown = true;
            } catch (Throwable t) {
                damage.engine.DamageEngineClient.LOGGER.warn("[DE picker] awt dialog unavailable: {}", t.toString());
            }
            if (!dialogShown) {
                try {
                    selectedFile = showPowerShellImageDialog(imagesDir);
                } catch (Throwable t) {
                    damage.engine.DamageEngineClient.LOGGER.warn("[DE picker] powershell dialog failed: {}", t.toString());
                }
            }
        }
        return importImage(selectedFile, imagesDir, destName);
    }

    private static String sanitize(String name) {
        return name.replaceAll("[^a-zA-Z0-9_.-]", "_");
    }

    private class CharacterTextureEntry extends OptionEntry {
        private final DamageEngineConfig.CharacterTexture entry;
        private final EditBox charField;
        private final StyledButton selectImageBtn;
        private final PlainTextButton resetImageBtn;
        private final PlainTextButton delBtn;

        public CharacterTextureEntry(DamageEngineConfig.CharacterTexture entry, Runnable onDelete) {
            this.entry = entry;
            this.charField = new EditBox(Minecraft.getInstance().font, 0, 0, 26, 20, Component.empty());
            this.charField.setBordered(false);
            this.charField.setMaxLength(1);
            this.charField.setValue(entry.character != null ? entry.character : "");
            this.charField.setResponder(s -> {
                entry.character = s;
                markChanged();
            });
            this.selectImageBtn = new StyledButton(0, 0, 100, 20, Component.translatable("option.damage-engine.select_image"), this::onSelectImage);
            this.resetImageBtn = new PlainTextButton(0, 0, 20, 20, Component.literal("×"), this::onResetImage, 0xFFFC887E, 0xFFFBFB54);
            this.delBtn = new PlainTextButton(0, 0, 20, 20, Component.literal("-"), onDelete, 0xFFFFFFFF, 0xFFFBFB54);
        }

        private void onSelectImage() {
            String ch = entry.character == null ? "" : entry.character.trim();
            String destName = "indicator_" + (ch.isEmpty() ? "char" : sanitize(ch));
            pickImageFile(destName, ok -> {
                if (ok) {
                    entry.imageFile = destName;
                    markChanged();
                }
            });
        }

        private void onResetImage() {
            entry.imageFile = "";
            markChanged();
        }

        @Override
        public void renderContent(GuiGraphicsExtractor g, int idx, int y, int x, int ew, int eh,
                                  int mx, int my, boolean hovered, float dt) {
            int rx = x + ew;
            int by = y + 2;
            delBtn.setX(rx - 25);
            delBtn.setY(by);
            delBtn.setWidth(20);
            delBtn.setForceHover(hovered);
            selectImageBtn.setX(rx - 25 - 5 - 20 - 5 - 100);
            selectImageBtn.setY(by);
            selectImageBtn.setWidth(100);
            resetImageBtn.setX(rx - 25 - 5 - 20);
            resetImageBtn.setY(by);
            resetImageBtn.setWidth(20);

            Component label = Component.translatable("text.damage-engine.character");
            int labelW = Minecraft.getInstance().font.width(label);
            g.text(Minecraft.getInstance().font, label, x + 10, y + 8, 0xFFFFFFFF);
            int cx = x + 10 + labelW + 4;
            charField.setX(cx + 4);
            charField.setY(by + 6);
            charField.setWidth(26 - 8);
            charField.setHeight(12);
            drawBox(g, cx, by, 26, 20, charField, mx, my);
            charField.extractRenderState(g, mx, my, dt);

            boolean hasImg = entry.imageFile != null && !entry.imageFile.isEmpty();
            String pt = hasImg ? entry.imageFile : "";
            int mw = selectImageBtn.getX() - 10 - (cx + 26 + 12);
            if (hasImg && !pt.isEmpty()) {
                int tw = Minecraft.getInstance().font.width(pt);
                if (tw > mw) {
                    while (tw > mw - 20 && pt.length() > 4) {
                        pt = pt.substring(0, pt.length() - 1);
                        tw = Minecraft.getInstance().font.width(pt + "...");
                    }
                    pt += "...";
                }
                g.text(Minecraft.getInstance().font, Component.literal(pt), cx + 26 + 12, y + 8, 0xFFA0A0A0);
            }
            resetImageBtn.visible = hasImg;
            resetImageBtn.extractRenderState(g, mx, my, dt);
            selectImageBtn.extractRenderState(g, mx, my, dt);
            delBtn.extractRenderState(g, mx, my, dt);
        }

        private void drawBox(GuiGraphicsExtractor g, int bx, int by, int bw, int bh, EditBox f, int mx, int my) {
            g.fill(bx, by, bx + bw, by + bh, 0x20000000);
            int bc = (f.isFocused() || f.isMouseOver(mx, my)) ? 0xFFFFFFFF : 0xFFA0A0A0;
            g.fill(bx, by, bx + bw, by + 1, bc);
            g.fill(bx, by + bh - 1, bx + bw, by + bh, bc);
            g.fill(bx, by, bx + 1, by + bh, bc);
            g.fill(bx + bw - 1, by, bx + bw, by + bh, bc);
        }

        @Override
        public Component getTooltipAt(int mx, int my) {
            if (charField.isMouseOver(mx, my)) {
                return Component.translatable("hint.damage-engine.indicator_texture_character");
            }
            return null;
        }

        @Override
        public List<? extends GuiEventListener> children() {
            List<GuiEventListener> l = new ArrayList<>();
            l.add(charField);
            l.add(selectImageBtn);
            if (resetImageBtn.visible) l.add(resetImageBtn);
            l.add(delBtn);
            return l;
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            List<NarratableEntry> l = new ArrayList<>();
            l.add(charField);
            l.add(selectImageBtn);
            if (resetImageBtn.visible) l.add(resetImageBtn);
            l.add(delBtn);
            return l;
        }
    }

    private static class DamageThresholdEntry extends OptionEntry {
        private final EditBox valField, colField;
        private final PlainTextButton delBtn;
        private final DamageEngineConfig.DamageThreshold dt;
        private int currentColor;
        private int swatchX, swatchY, swatchSize;

        public DamageThresholdEntry(DamageEngineConfig.DamageThreshold dt, Runnable onDelete) {
            this.dt = dt;
            this.currentColor = dt.color;
            this.valField = new EditBox(Minecraft.getInstance().font, 0, 0, 40, 20, Component.empty());
            this.valField.setBordered(false);
            this.valField.setValue(String.format("%.0f", dt.threshold));
            this.valField.setResponder(s -> {
                try {
                    dt.threshold = Float.parseFloat(s);
                } catch (Exception ignored) {
                }
            });
            this.colField = new EditBox(Minecraft.getInstance().font, 0, 0, 55, 20, Component.empty());
            this.colField.setBordered(false);
            this.colField.setMaxLength(6);
            this.colField.setValue(String.format("%06X", dt.color & 0xFFFFFF));
            this.colField.setResponder(s -> {
                String filtered = s.replaceAll("[^0-9a-fA-F]", "");
                if (!filtered.equals(s)) {
                    this.colField.setValue(filtered);
                    return;
                }
                try {
                    String hex = s.startsWith("#") ? s.substring(1) : s;
                    currentColor = (int) Long.parseLong(hex, 16) | 0xFF000000;
                    dt.color = currentColor;
                } catch (Exception ignored) {
                }
            });
            this.delBtn = new PlainTextButton(0, 0, 20, 20, Component.literal("-"), onDelete, 0xFFFFFFFF, 0xFFFBFB54);
        }

        @Override
        public void renderContent(GuiGraphicsExtractor g, int idx, int y, int x, int ew, int eh,
                                  int mx, int my, boolean hovered, float dt) {
            int rx = x + ew;
            delBtn.setX(rx - 25);
            delBtn.setY(y + 2);
            delBtn.setWidth(20);
            delBtn.setForceHover(hovered);
            int ps = 18, px = rx - 25 - 5 - ps, py = y + 3;
            swatchX = px - 1;
            swatchY = py - 1;
            swatchSize = ps + 2;
            boolean overSwatch = mx >= swatchX && mx <= swatchX + swatchSize && my >= swatchY && my <= swatchY + swatchSize;
            int cbw = 55, cbx = px - 5 - cbw, cby = y + 2, cbh = 20;
            colField.setX(cbx + 4);
            colField.setY(cby + 6);
            colField.setWidth(cbw - 8);
            colField.setHeight(12);
            int vbw = 40, vbx = cbx - 5 - vbw, vby = y + 2, vbh = 20;
            valField.setX(vbx + 4);
            valField.setY(vby + 6);
            valField.setWidth(vbw - 8);
            valField.setHeight(12);
            g.text(Minecraft.getInstance().font, Component.translatable("text.damage-engine.damage_reach"), x + 10, y + 8, 0xFFFFFFFF);
            drawTextBox(g, vbx, vby, vbw, vbh, valField, mx, my);
            drawTextBox(g, cbx, cby, cbw, cbh, colField, mx, my);
            valField.extractRenderState(g, mx, my, dt);
            colField.extractRenderState(g, mx, my, dt);
            delBtn.extractRenderState(g, mx, my, dt);
            g.fill(swatchX, swatchY, swatchX + swatchSize, swatchY + swatchSize, overSwatch ? 0xFFB5F0C6 : 0xFFFFFFFF);
            g.fill(px, py, px + ps, py + ps, 0xFF000000 | (currentColor & 0xFFFFFF));
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean bl) {
            double mx = event.x(), my = event.y();
            if (event.button() == 0 && swatchSize > 0
                && mx >= swatchX && mx <= swatchX + swatchSize
                && my >= swatchY && my <= swatchY + swatchSize) {
                if (Minecraft.getInstance().screen instanceof ConfigScreen s) {
                    s.playClickSound();
                    s.openColorPicker(swatchX, swatchY, currentColor, c -> {
                        currentColor = c | 0xFF000000;
                        dt.color = currentColor;
                        colField.setValue(String.format("%06X", currentColor & 0xFFFFFF));
                    });
                }
                return true;
            }
            return super.mouseClicked(event, bl);
        }

        private void drawTextBox(GuiGraphicsExtractor g, int bx, int by, int bw, int bh, EditBox f, int mx, int my) {
            g.fill(bx, by, bx + bw, by + bh, 0x20000000);
            int bc = (f.isFocused() || f.isMouseOver(mx, my)) ? 0xFFFFFFFF : 0xFFA0A0A0;
            g.fill(bx, by, bx + bw, by + 1, bc);
            g.fill(bx, by + bh - 1, bx + bw, by + bh, bc);
            g.fill(bx, by, bx + 1, by + bh, bc);
            g.fill(bx + bw - 1, by, bx + bw, by + bh, bc);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return Arrays.asList(valField, colField, delBtn);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return Arrays.asList(valField, colField, delBtn);
        }
    }

    private class KillTextEntry extends OptionEntry {
        private final DamageEngineConfig.KillText entry;
        private final EditBox textField;
        private final EditBox weightField;
        private final EditBox colorField;
        private final PlainTextButton delBtn;
        private int currentColor;
        private int swatchX, swatchY, swatchSize;

        public KillTextEntry(DamageEngineConfig.KillText entry, Runnable onDelete) {
            this.entry = entry;
            this.currentColor = entry.resolveColor(config.killTextColor);
            this.textField = new EditBox(Minecraft.getInstance().font, 0, 0, 130, 20, Component.empty());
            this.textField.setBordered(false);
            this.textField.setMaxLength(2048);
            this.textField.setValue(entry.text != null ? entry.text : "");
            this.textField.setResponder(s -> {
                entry.text = s;
                markChanged();
            });
            this.weightField = new EditBox(Minecraft.getInstance().font, 0, 0, 45, 20, Component.empty());
            this.weightField.setBordered(false);
            this.weightField.setMaxLength(7);
            this.weightField.setValue(formatWeight(entry.weight));
            this.weightField.setResponder(s -> {
                String filtered = s.replaceAll("[^0-9.]", "");
                if (!filtered.equals(s)) {
                    this.weightField.setValue(filtered);
                    return;
                }
                try {
                    entry.weight = Mth.clamp(Float.parseFloat(s), 0f, 10000f);
                    markChanged();
                } catch (Exception ignored) {
                }
            });
            this.delBtn = new PlainTextButton(0, 0, 20, 20, Component.literal("-"), onDelete, 0xFFFFFFFF, 0xFFFBFB54);
            this.colorField = new EditBox(Minecraft.getInstance().font, 0, 0, 44, 20, Component.empty());
            this.colorField.setBordered(false);
            this.colorField.setMaxLength(7);
            this.colorField.setValue(String.format("%06X", currentColor & 0xFFFFFF));
            this.colorField.setResponder(s -> {
                String filtered = s.replaceAll("[^0-9a-fA-F]", "");
                if (!filtered.equals(s)) {
                    this.colorField.setValue(filtered);
                    return;
                }
                try {
                    String hex = filtered.startsWith("#") ? filtered.substring(1) : filtered;
                    currentColor = (int) Long.parseLong(hex, 16) | 0xFF000000;
                    entry.color = currentColor;
                    markChanged();
                } catch (Exception ignored) {
                }
            });
        }

        private String formatWeight(float weight) {
            return weight == (int) weight ? String.valueOf((int) weight) : String.valueOf(weight);
        }

        @Override
        public void renderContent(GuiGraphicsExtractor g, int idx, int y, int x, int ew, int eh,
                                  int mx, int my, boolean hovered, float dt) {
            int rx = x + ew;
            delBtn.setX(rx - 25);
            delBtn.setY(y + 2);
            delBtn.setWidth(20);
            delBtn.setForceHover(hovered);
            int ps = 18;
            int bh = 20, by = y + (eh - bh) / 2;
            Component textLabel = Component.translatable("text.damage-engine.kill_text_content");
            Component weightLabel = Component.translatable("text.damage-engine.weight");
            int textLblW = Minecraft.getInstance().font.width(textLabel);
            int weightLblW = Minecraft.getInstance().font.width(weightLabel);
            int available = (rx - 25 - 5) - (x + 10);
            int fixed = textLblW + 4 + 10 + weightLblW + 4 + 8 + 4 + ps + 5;
            int inputW = Mth.clamp((available - fixed) / 3, 40, 90);
            int tx = x + 10 + textLblW + 4;
            int wlx = tx + inputW + 10;
            int wx = wlx + weightLblW + 4;
            int cbx = wx + inputW + 8;
            int px = cbx + inputW + 4;
            int py = y + 3;
            swatchX = px - 1;
            swatchY = py - 1;
            swatchSize = ps + 2;
            boolean overSwatch = mx >= swatchX && mx <= swatchX + swatchSize
                && my >= swatchY && my <= swatchY + swatchSize;
            g.text(Minecraft.getInstance().font, textLabel, x + 10, y + 8, 0xFFFFFFFF);
            g.text(Minecraft.getInstance().font, weightLabel, wlx, y + 8, 0xFFFFFFFF);
            textField.setX(tx + 4);
            textField.setY(by + 6);
            textField.setWidth(inputW - 8);
            textField.setHeight(12);
            weightField.setX(wx + 4);
            weightField.setY(by + 6);
            weightField.setWidth(inputW - 8);
            weightField.setHeight(12);
            colorField.setX(cbx + 4);
            colorField.setY(by + 6);
            colorField.setWidth(inputW - 8);
            colorField.setHeight(12);
            drawBox(g, tx, by, inputW, bh, textField, mx, my);
            drawBox(g, wx, by, inputW, bh, weightField, mx, my);
            drawBox(g, cbx, by, inputW, bh, colorField, mx, my);
            textField.extractRenderState(g, mx, my, dt);
            weightField.extractRenderState(g, mx, my, dt);
            colorField.extractRenderState(g, mx, my, dt);
            delBtn.extractRenderState(g, mx, my, dt);
            g.fill(swatchX, swatchY, swatchX + swatchSize, swatchY + swatchSize,
                overSwatch ? 0xFFB5F0C6 : 0xFFFFFFFF);
            g.fill(px, py, px + ps, py + ps, 0xFF000000 | (currentColor & 0xFFFFFF));
        }

        private void drawBox(GuiGraphicsExtractor g, int bx, int by, int bw, int bh, EditBox f, int mx, int my) {
            g.fill(bx, by, bx + bw, by + bh, 0x20000000);
            int bc = (f.isFocused() || f.isMouseOver(mx, my)) ? 0xFFFFFFFF : 0xFFA0A0A0;
            g.fill(bx, by, bx + bw, by + 1, bc);
            g.fill(bx, by + bh - 1, bx + bw, by + bh, bc);
            g.fill(bx, by, bx + 1, by + bh, bc);
            g.fill(bx + bw - 1, by, bx + bw, by + bh, bc);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean bl) {
            double mx = event.x(), my = event.y();
            if (event.button() == 0 && swatchSize > 0
                && mx >= swatchX && mx <= swatchX + swatchSize
                && my >= swatchY && my <= swatchY + swatchSize) {
                if (Minecraft.getInstance().screen instanceof ConfigScreen s) {
                    s.playClickSound();
                    s.openColorPicker(swatchX, swatchY, currentColor, c -> {
                        currentColor = c | 0xFF000000;
                        entry.color = currentColor;
                        colorField.setValue(String.format("%06X", currentColor & 0xFFFFFF));
                        markChanged();
                    });
                }
                return true;
            }
            return super.mouseClicked(event, bl);
        }

        @Override
        public Component getTooltipAt(int mx, int my) {
            if (weightField.isMouseOver(mx, my)) {
                return Component.translatable("hint.damage-engine.kill_text_weight");
            }
            if (colorField.isMouseOver(mx, my)) {
                return Component.translatable("option.damage-engine.killTextColor");
            }
            if (swatchSize > 0 && mx >= swatchX && mx <= swatchX + swatchSize
                && my >= swatchY && my <= swatchY + swatchSize) {
                return Component.translatable("option.damage-engine.killTextColor");
            }
            return null;
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return Arrays.asList(textField, weightField, colorField, delBtn);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return Arrays.asList(textField, weightField, colorField, delBtn);
        }
    }

    private static class RatingGradeEntry extends OptionEntry {
        private final EditBox scoreField, textField;
        private final PlainTextButton delBtn;

        public RatingGradeEntry(DamageEngineConfig.RatingGrade g, Runnable onDelete) {
            this.scoreField = new EditBox(Minecraft.getInstance().font, 0, 0, 60, 20, Component.empty());
            this.scoreField.setBordered(false);
            this.scoreField.setValue(String.format("%.0f", g.minScore));
            this.scoreField.setResponder(s -> {
                try {
                    g.minScore = Float.parseFloat(s);
                } catch (Exception ignored) {
                }
            });
            this.textField = new EditBox(Minecraft.getInstance().font, 0, 0, 60, 20, Component.empty());
            this.textField.setBordered(false);
            this.textField.setMaxLength(2048);
            this.textField.setValue(g.text);
            this.textField.setResponder(s -> g.text = s);
            this.delBtn = new PlainTextButton(0, 0, 20, 20, Component.literal("-"), onDelete, 0xFFFFFFFF, 0xFFFBFB54);
        }

        @Override
        public void renderContent(GuiGraphicsExtractor g, int idx, int y, int x, int ew, int eh,
                                  int mx, int my, boolean hovered, float dt) {
            int rx = x + ew, bw = 60, bh = 20, by = y + (eh - bh) / 2;
            delBtn.setX(rx - 25);
            delBtn.setY(by);
            delBtn.setWidth(20);
            delBtn.setForceHover(hovered);
            int tbx = rx - 25 - 3 - bw;
            textField.setX(tbx + 4);
            textField.setY(by + 6);
            textField.setWidth(bw - 8);
            textField.setHeight(12);
            int sbx = tbx - 3 - bw;
            scoreField.setX(sbx + 4);
            scoreField.setY(by + 6);
            scoreField.setWidth(bw - 8);
            scoreField.setHeight(12);
            g.text(Minecraft.getInstance().font, Component.literal("≥"), x + 10, y + 8, 0xFFFFFFFF);
            drawBox(g, sbx, by, bw, bh, scoreField, mx, my);
            drawBox(g, tbx, by, bw, bh, textField, mx, my);
            scoreField.extractRenderState(g, mx, my, dt);
            textField.extractRenderState(g, mx, my, dt);
            delBtn.extractRenderState(g, mx, my, dt);
        }

        private void drawBox(GuiGraphicsExtractor g, int bx, int by, int bw, int bh, EditBox f, int mx, int my) {
            g.fill(bx, by, bx + bw, by + bh, 0x20000000);
            int bc = (f.isFocused() || f.isMouseOver(mx, my)) ? 0xFFFFFFFF : 0xFFA0A0A0;
            g.fill(bx, by, bx + bw, by + 1, bc);
            g.fill(bx, by + bh - 1, bx + bw, by + bh, bc);
            g.fill(bx, by, bx + 1, by + bh, bc);
            g.fill(bx + bw - 1, by, bx + bw, by + bh, bc);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return Arrays.asList(scoreField, textField, delBtn);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return Arrays.asList(scoreField, textField, delBtn);
        }
    }

    private static class RatingGradeAppearanceEntry extends OptionEntry {
        private final DamageEngineConfig.RatingGrade grade;
        private final DamageEngineConfig config;
        private final EditBox colField;
        private final StyledButton selectImageBtn;
        private final PlainTextButton resetImageBtn;
        private int currentColor;
        private int swatchX, swatchY, swatchSize;

        public RatingGradeAppearanceEntry(DamageEngineConfig.RatingGrade g, DamageEngineConfig config) {
            this.grade = g;
            this.config = config;
            this.currentColor = g.color;
            this.colField = new EditBox(Minecraft.getInstance().font, 0, 0, 75, 20, Component.empty());
            this.colField.setBordered(false);
            this.colField.setMaxLength(6);
            this.colField.setValue(String.format("%06X", g.color & 0xFFFFFF));
            this.colField.setResponder(s -> {
                String filtered = s.replaceAll("[^0-9a-fA-F]", "");
                if (!filtered.equals(s)) {
                    this.colField.setValue(filtered);
                    return;
                }
                try {
                    String hex = s.startsWith("#") ? s.substring(1) : s;
                    currentColor = (int) Long.parseLong(hex, 16) | 0xFF000000;
                    g.color = currentColor;
                } catch (Exception ignored) {
                }
            });
            this.selectImageBtn = new StyledButton(0, 0, 100, 20, Component.translatable("option.damage-engine.select_image"), this::onSelectImage);
            this.resetImageBtn = new PlainTextButton(0, 0, 20, 20, Component.literal("×"), this::onResetImage, 0xFFFC887E, 0xFFFBFB54);
        }

        private void onSelectImage() {
            String fileName = "rating_" + grade.index;
            pickImageFile(fileName, ok -> {
                if (ok) grade.imagePath = fileName;
            });
        }

        private void onResetImage() {
            grade.imagePath = "";
        }

        @Override
        public void renderContent(GuiGraphicsExtractor g, int idx, int y, int x, int ew, int eh,
                                  int mx, int my, boolean hovered, float dt) {
            int rx = x + ew, by = y + 2;
            if (config.ratingUseImages) {
                boolean hasImg = grade.imagePath != null && !grade.imagePath.isEmpty();
                selectImageBtn.setX(rx - 110);
                selectImageBtn.setY(by);
                selectImageBtn.setWidth(100);
                selectImageBtn.visible = true;
                resetImageBtn.visible = hasImg;
                if (hasImg) {
                    resetImageBtn.setX(rx - 110 - 25);
                    resetImageBtn.setY(by);
                    resetImageBtn.setWidth(20);
                }
                String pt = hasImg ? grade.imagePath : "Not set";
                if (pt.contains("/")) pt = pt.substring(pt.lastIndexOf("/") + 1);
                g.text(Minecraft.getInstance().font, Component.literal(grade.text), x + 10, y + 8, 0xFFFFFFFF);
                int mw = 80, tw = Minecraft.getInstance().font.width(pt);
                if (tw > mw) {
                    while (tw > mw - 20 && pt.length() > 4) {
                        pt = pt.substring(0, pt.length() - 1);
                        tw = Minecraft.getInstance().font.width(pt + "...");
                    }
                    pt += "...";
                }
                int px = rx - 110 - 5 - tw - (hasImg ? 25 : 0) - 5;
                if (px < x + 10) px = x + 10;
                g.text(Minecraft.getInstance().font, Component.literal(pt), px, y + 8, 0xFFFFFFFF);
                resetImageBtn.extractRenderState(g, mx, my, dt);
                selectImageBtn.extractRenderState(g, mx, my, dt);
            } else {
                selectImageBtn.visible = false;
                int sx = x + ew - 110, ps = 17, px = sx + 80, py = by + 1;
                swatchX = px - 1;
                swatchY = py - 1;
                swatchSize = ps + 2;
                boolean overSwatch = mx >= swatchX && mx <= swatchX + swatchSize && my >= swatchY && my <= swatchY + swatchSize;
                colField.setX(sx + 4);
                colField.setY(by + 6);
                colField.setWidth(75 - 8);
                colField.setHeight(12);
                colField.visible = true;
                g.text(Minecraft.getInstance().font, Component.literal(grade.text), x + 10, y + 8, 0xFFFFFFFF);
                drawBox(g, sx, by, 75, 20, colField, mx, my);
                colField.extractRenderState(g, mx, my, dt);
                g.fill(swatchX, swatchY, swatchX + swatchSize, swatchY + swatchSize, overSwatch ? 0xFFB5F0C6 : 0xFFFFFFFF);
                g.fill(px, py, px + ps, py + ps, 0xFF000000 | (currentColor & 0xFFFFFF));
            }
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean bl) {
            double mx = event.x(), my = event.y();
            if (!config.ratingUseImages && event.button() == 0 && swatchSize > 0
                && mx >= swatchX && mx <= swatchX + swatchSize
                && my >= swatchY && my <= swatchY + swatchSize) {
                if (Minecraft.getInstance().screen instanceof ConfigScreen s) {
                    s.playClickSound();
                    s.openColorPicker(swatchX, swatchY, currentColor, c -> {
                        currentColor = c | 0xFF000000;
                        grade.color = currentColor;
                        colField.setValue(String.format("%06X", currentColor & 0xFFFFFF));
                    });
                }
                return true;
            }
            return super.mouseClicked(event, bl);
        }

        private void drawBox(GuiGraphicsExtractor g, int bx, int by, int bw, int bh, EditBox f, int mx, int my) {
            g.fill(bx, by, bx + bw, by + bh, 0x20000000);
            int bc = (f.isFocused() || f.isMouseOver(mx, my)) ? 0xFFFFFFFF : 0xFFA0A0A0;
            g.fill(bx, by, bx + bw, by + 1, bc);
            g.fill(bx, by + bh - 1, bx + bw, by + bh, bc);
            g.fill(bx, by, bx + 1, by + bh, bc);
            g.fill(bx + bw - 1, by, bx + bw, by + bh, bc);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            if (config.ratingUseImages) {
                List<GuiEventListener> l = new ArrayList<>();
                l.add(selectImageBtn);
                if (resetImageBtn.visible) l.add(resetImageBtn);
                return l;
            } else {
                return Collections.singletonList(colField);
            }
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            if (config.ratingUseImages) {
                List<NarratableEntry> l = new ArrayList<>();
                l.add(selectImageBtn);
                if (resetImageBtn.visible) l.add(resetImageBtn);
                return l;
            } else {
                return Collections.singletonList(colField);
            }
        }
    }

    private class DamageTypeColorEntry extends OptionEntry {
        private final DamageEngineConfig.DamageTypeColor entry;
        private final EditBox idField;
        private final EditBox colorField;
        private final PlainTextButton delBtn;
        private int currentColor;
        private int swatchX, swatchY, swatchSize;

        DamageTypeColorEntry(DamageEngineConfig.DamageTypeColor entry, Runnable onDelete) {
            this.entry = entry;
            Component label = Component.translatable("text.damage-engine.damage_type_id");
            setLabel(label);
            this.currentColor = entry.color;
            this.idField = new EditBox(Minecraft.getInstance().font, 0, 0, 120, 20, Component.empty());
            this.idField.setBordered(false);
            this.idField.setMaxLength(128);
            this.idField.setValue(entry.damageTypeId != null ? entry.damageTypeId : "");
            this.idField.setResponder(s -> {
                entry.damageTypeId = s;
                markChanged();
            });
            this.colorField = new EditBox(Minecraft.getInstance().font, 0, 0, 55, 20, Component.empty());
            this.colorField.setBordered(false);
            this.colorField.setMaxLength(6);
            this.colorField.setValue(String.format("%06X", entry.color & 0xFFFFFF));
            this.colorField.setResponder(s -> {
                String filtered = s.replaceAll("[^0-9a-fA-F]", "");
                if (!filtered.equals(s)) {
                    this.colorField.setValue(filtered);
                    return;
                }
                try {
                    currentColor = (int) Long.parseLong(filtered, 16) | 0xFF000000;
                    entry.color = currentColor;
                    markChanged();
                } catch (Exception ignored) {
                }
            });
            this.delBtn = new PlainTextButton(0, 0, 20, 20, Component.literal("-"), onDelete, 0xFFFFFFFF, 0xFFFBFB54);
        }

        @Override
        public void renderContent(GuiGraphicsExtractor g, int idx, int y, int x, int ew, int eh,
                                  int mx, int my, boolean hovered, float dt) {
            int rx = x + ew;
            delBtn.setX(rx - 25);
            delBtn.setY(y + 2);
            delBtn.setWidth(20);
            delBtn.setForceHover(hovered);
            int ps = 18, py = y + 3, px = rx - 25 - 5 - ps;
            swatchX = px - 1;
            swatchY = py - 1;
            swatchSize = ps + 2;
            boolean overSwatch = mx >= swatchX && mx <= swatchX + swatchSize && my >= swatchY && my <= swatchY + swatchSize;
            int cbw = 55, cbx = px - 5 - cbw, cby = y + 2, cbh = 20;
            colorField.setX(cbx + 4);
            colorField.setY(cby + 6);
            colorField.setWidth(cbw - 8);
            colorField.setHeight(12);
            int labelW = Minecraft.getInstance().font.width(label());
            int ix = x + 10 + labelW + 4;
            int iw = Math.max(60, Math.min(170, cbx - 5 - ix));
            idField.setX(ix + 4);
            idField.setY(cby + 6);
            idField.setWidth(iw - 8);
            idField.setHeight(12);
            renderLabel(g, x, y);
            drawBox(g, ix, cby, iw, cbh, idField, mx, my);
            drawBox(g, cbx, cby, cbw, cbh, colorField, mx, my);
            idField.extractRenderState(g, mx, my, dt);
            colorField.extractRenderState(g, mx, my, dt);
            delBtn.extractRenderState(g, mx, my, dt);
            g.fill(swatchX, swatchY, swatchX + swatchSize, swatchY + swatchSize, overSwatch ? 0xFFB5F0C6 : 0xFFFFFFFF);
            g.fill(px, py, px + ps, py + ps, 0xFF000000 | (currentColor & 0xFFFFFF));
        }

        private void drawBox(GuiGraphicsExtractor g, int bx, int by, int bw, int bh, EditBox f, int mx, int my) {
            g.fill(bx, by, bx + bw, by + bh, 0x20000000);
            int bc = (f.isFocused() || f.isMouseOver(mx, my)) ? 0xFFFFFFFF : 0xFFA0A0A0;
            g.fill(bx, by, bx + bw, by + 1, bc);
            g.fill(bx, by + bh - 1, bx + bw, by + bh, bc);
            g.fill(bx, by, bx + 1, by + bh, bc);
            g.fill(bx + bw - 1, by, bx + bw, by + bh, bc);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean bl) {
            double mx = event.x(), my = event.y();
            if (event.button() == 0 && swatchSize > 0
                && mx >= swatchX && mx <= swatchX + swatchSize
                && my >= swatchY && my <= swatchY + swatchSize) {
                if (Minecraft.getInstance().screen instanceof ConfigScreen s) {
                    s.playClickSound();
                    s.openColorPicker(swatchX, swatchY, currentColor, c -> {
                        currentColor = c | 0xFF000000;
                        entry.color = currentColor;
                        colorField.setValue(String.format("%06X", currentColor & 0xFFFFFF));
                        markChanged();
                    });
                }
                return true;
            }
            return super.mouseClicked(event, bl);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return Arrays.asList(idField, colorField, delBtn);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return Arrays.asList(idField, colorField, delBtn);
        }
    }

    private class UniqueWeaponEntry extends OptionEntry {
        private final DamageEngineConfig.UniqueWeapon entry;
        private final EditBox itemField;
        private final EditBox damageColorField;
        private final EditBox killTextField;
        private final EditBox killColorField;
        private final PlainTextButton delBtn;
        private int damageColor;
        private int killColor;
        private int damageSwatchX, damageSwatchY, damageSwatchSize;
        private int killSwatchX, killSwatchY, killSwatchSize;

        UniqueWeaponEntry(DamageEngineConfig.UniqueWeapon entry, Runnable onDelete) {
            this.entry = entry;
            Component label = Component.translatable("text.damage-engine.weapon_id");
            setLabel(label);
            this.damageColor = entry.damageColor;
            this.killColor = entry.killColor;
            this.itemField = new EditBox(Minecraft.getInstance().font, 0, 0, 110, 20, Component.empty());
            this.itemField.setBordered(false);
            this.itemField.setMaxLength(160);
            this.itemField.setValue(entry.itemId != null ? entry.itemId : "");
            this.itemField.setResponder(s -> {
                entry.itemId = s;
                markChanged();
            });
            this.damageColorField = colorField(entry.damageColor, c -> {
                damageColor = c;
                entry.damageColor = c;
            });
            this.killTextField = new EditBox(Minecraft.getInstance().font, 0, 0, 90, 20, Component.empty());
            this.killTextField.setBordered(false);
            this.killTextField.setMaxLength(2048);
            this.killTextField.setValue(entry.killText != null ? entry.killText : "");
            this.killTextField.setResponder(s -> {
                entry.killText = s;
                markChanged();
            });
            this.killColorField = colorField(entry.killColor, c -> {
                killColor = c;
                entry.killColor = c;
            });
            this.delBtn = new PlainTextButton(0, 0, 20, 20, Component.literal("-"), onDelete, 0xFFFFFFFF, 0xFFFBFB54);
        }

        private EditBox colorField(int initial, java.util.function.IntConsumer onColor) {
            EditBox field = new EditBox(Minecraft.getInstance().font, 0, 0, 44, 20, Component.empty());
            field.setBordered(false);
            field.setMaxLength(6);
            if (initial != 0) field.setValue(String.format("%06X", initial & 0xFFFFFF));
            field.setResponder(s -> {
                String filtered = s.replaceAll("[^0-9a-fA-F]", "");
                if (!filtered.equals(s)) {
                    field.setValue(filtered);
                    return;
                }
                if (filtered.isEmpty()) {
                    onColor.accept(0);
                    markChanged();
                    return;
                }
                if (filtered.length() != 6) return;
                try {
                    onColor.accept((int) Long.parseLong(filtered, 16) | 0xFF000000);
                    markChanged();
                } catch (Exception ignored) {
                }
            });
            return field;
        }

        @Override
        public void renderContent(GuiGraphicsExtractor g, int idx, int y, int x, int ew, int eh,
                                  int mx, int my, boolean hovered, float dt) {
            int rx = x + ew;
            int by = y + 2;
            delBtn.setX(rx - 25);
            delBtn.setY(by);
            delBtn.setWidth(20);
            delBtn.setForceHover(hovered);

            int ps = 18;
            int killColorX = rx - 25 - 5 - 44;
            int killSwatchPx = killColorX - 5 - ps;
            int killTextX = killSwatchPx - 5 - 90;
            int damageColorX = killTextX - 10 - 44;
            int damageSwatchPx = damageColorX - 5 - ps;
            int labelW = Minecraft.getInstance().font.width(label());
            int itemX = x + 10 + labelW + 4;
            int itemW = Math.max(60, damageSwatchPx - 5 - itemX);

            killSwatchX = killSwatchPx - 1;
            killSwatchY = by;
            killSwatchSize = ps + 2;
            damageSwatchX = damageSwatchPx - 1;
            damageSwatchY = by;
            damageSwatchSize = ps + 2;
            boolean overDamage = mx >= damageSwatchX && mx <= damageSwatchX + damageSwatchSize
                && my >= damageSwatchY && my <= damageSwatchY + damageSwatchSize;
            boolean overKill = mx >= killSwatchX && mx <= killSwatchX + killSwatchSize
                && my >= killSwatchY && my <= killSwatchY + killSwatchSize;

            itemField.setX(itemX + 4);
            itemField.setY(by + 6);
            itemField.setWidth(itemW - 8);
            itemField.setHeight(12);
            damageColorField.setX(damageColorX + 4);
            damageColorField.setY(by + 6);
            damageColorField.setWidth(44 - 8);
            damageColorField.setHeight(12);
            killTextField.setX(killTextX + 4);
            killTextField.setY(by + 6);
            killTextField.setWidth(90 - 8);
            killTextField.setHeight(12);
            killColorField.setX(killColorX + 4);
            killColorField.setY(by + 6);
            killColorField.setWidth(44 - 8);
            killColorField.setHeight(12);

            renderLabel(g, x, y);
            drawBox(g, itemX, by, itemW, 20, itemField, mx, my);
            drawBox(g, damageColorX, by, 44, 20, damageColorField, mx, my);
            drawBox(g, killTextX, by, 90, 20, killTextField, mx, my);
            drawBox(g, killColorX, by, 44, 20, killColorField, mx, my);
            itemField.extractRenderState(g, mx, my, dt);
            damageColorField.extractRenderState(g, mx, my, dt);
            killTextField.extractRenderState(g, mx, my, dt);
            killColorField.extractRenderState(g, mx, my, dt);
            delBtn.extractRenderState(g, mx, my, dt);

            g.fill(damageSwatchX, damageSwatchY, damageSwatchX + damageSwatchSize, damageSwatchY + damageSwatchSize,
                overDamage ? 0xFFB5F0C6 : 0xFFFFFFFF);
            g.fill(damageSwatchPx, by + 1, damageSwatchPx + ps, by + 1 + ps,
                damageColor != 0 ? (0xFF000000 | (damageColor & 0xFFFFFF)) : 0x40000000);
            g.fill(killSwatchX, killSwatchY, killSwatchX + killSwatchSize, killSwatchY + killSwatchSize,
                overKill ? 0xFFB5F0C6 : 0xFFFFFFFF);
            g.fill(killSwatchPx, by + 1, killSwatchPx + ps, by + 1 + ps,
                killColor != 0 ? (0xFF000000 | (killColor & 0xFFFFFF)) : 0x40000000);
        }

        private void drawBox(GuiGraphicsExtractor g, int bx, int by, int bw, int bh, EditBox f, int mx, int my) {
            g.fill(bx, by, bx + bw, by + bh, 0x20000000);
            int bc = (f.isFocused() || f.isMouseOver(mx, my)) ? 0xFFFFFFFF : 0xFFA0A0A0;
            g.fill(bx, by, bx + bw, by + 1, bc);
            g.fill(bx, by + bh - 1, bx + bw, by + bh, bc);
            g.fill(bx, by, bx + 1, by + bh, bc);
            g.fill(bx + bw - 1, by, bx + bw, by + bh, bc);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean bl) {
            double mx = event.x(), my = event.y();
            if (event.button() == 0) {
                if (damageSwatchSize > 0 && mx >= damageSwatchX && mx <= damageSwatchX + damageSwatchSize
                    && my >= damageSwatchY && my <= damageSwatchY + damageSwatchSize) {
                    if (Minecraft.getInstance().screen instanceof ConfigScreen s) {
                        s.playClickSound();
                        s.openColorPicker(damageSwatchX, damageSwatchY, damageColor != 0 ? damageColor : 0xFFFFFFFF, c -> {
                            damageColor = c | 0xFF000000;
                            entry.damageColor = damageColor;
                            damageColorField.setValue(String.format("%06X", damageColor & 0xFFFFFF));
                            markChanged();
                        });
                    }
                    return true;
                }
                if (killSwatchSize > 0 && mx >= killSwatchX && mx <= killSwatchX + killSwatchSize
                    && my >= killSwatchY && my <= killSwatchY + killSwatchSize) {
                    if (Minecraft.getInstance().screen instanceof ConfigScreen s) {
                        s.playClickSound();
                        s.openColorPicker(killSwatchX, killSwatchY, killColor != 0 ? killColor : 0xFFFC887E, c -> {
                            killColor = c | 0xFF000000;
                            entry.killColor = killColor;
                            killColorField.setValue(String.format("%06X", killColor & 0xFFFFFF));
                            markChanged();
                        });
                    }
                    return true;
                }
            }
            return super.mouseClicked(event, bl);
        }

        @Override
        public Component getTooltipAt(int mx, int my) {
            if (itemField.isMouseOver(mx, my)) {
                return Component.translatable("hint.damage-engine.unique_weapon_id");
            }
            if (damageColorField.isMouseOver(mx, my) || (damageSwatchSize > 0
                && mx >= damageSwatchX && mx <= damageSwatchX + damageSwatchSize
                && my >= damageSwatchY && my <= damageSwatchY + damageSwatchSize)) {
                return Component.translatable("hint.damage-engine.unique_weapon_damage_color");
            }
            if (killTextField.isMouseOver(mx, my)) {
                return Component.translatable("hint.damage-engine.unique_weapon_kill_text");
            }
            if (killColorField.isMouseOver(mx, my) || (killSwatchSize > 0
                && mx >= killSwatchX && mx <= killSwatchX + killSwatchSize
                && my >= killSwatchY && my <= killSwatchY + killSwatchSize)) {
                return Component.translatable("hint.damage-engine.unique_weapon_kill_color");
            }
            return null;
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return Arrays.asList(itemField, damageColorField, killTextField, killColorField, delBtn);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return Arrays.asList(itemField, damageColorField, killTextField, killColorField, delBtn);
        }
    }

    private class WeaponHitEffectEntry extends OptionEntry {
        private final DamageEngineConfig.WeaponHitEffect entry;
        private final EditBox itemField;
        private final PlainTextButton clipsBtn;
        private final PlainTextButton delBtn;

        WeaponHitEffectEntry(DamageEngineConfig.WeaponHitEffect entry, Runnable onDelete) {
            this.entry = entry;
            setLabel(Component.translatable("text.damage-engine.weapon_id"));
            itemField = new EditBox(Minecraft.getInstance().font, 0, 0, 110, 20, Component.empty());
            itemField.setBordered(false);
            itemField.setMaxLength(160);
            itemField.setValue(entry.itemId != null ? entry.itemId : "");
            itemField.setResponder(s -> { entry.itemId = s; markChanged(); });
            clipsBtn = new PlainTextButton(0, 0, 42, 20, Component.translatable("button.damage-engine.particles"),
                () -> openHitEffectClipEditor(entry.clips, v -> { entry.clips = v; markChanged(); }), 0xFFFFFFFF, 0xFFFBFB54);
            delBtn = new PlainTextButton(0, 0, 20, 20, Component.literal("-"), onDelete, 0xFFFFFFFF, 0xFFFBFB54);
        }

        @Override
        public void renderContent(GuiGraphicsExtractor g, int idx, int y, int x, int ew, int eh, int mx, int my, boolean hovered, float dt) {
            int rx = x + ew;
            int by = y + 2;
            delBtn.setX(rx - 25); delBtn.setY(by); delBtn.setWidth(20); delBtn.setForceHover(hovered);
            int btnW = 42;
            int clipX = rx - 25 - 4 - btnW;
            int labelW = Minecraft.getInstance().font.width(label());
            int itemX = x + 10 + labelW + 4;
            int itemW = Math.max(50, clipX - 4 - itemX);
            renderLabel(g, x, y);
            itemField.setX(itemX + 4); itemField.setY(by + 6); itemField.setWidth(itemW - 8); itemField.setHeight(12);
            clipsBtn.setX(clipX); clipsBtn.setY(by); clipsBtn.setWidth(btnW); clipsBtn.setHeight(20);
            drawBox(g, itemX, by, itemW, 20, itemField, mx, my);
            itemField.extractRenderState(g, mx, my, dt);
            clipsBtn.extractRenderState(g, mx, my, dt);
            delBtn.extractRenderState(g, mx, my, dt);
        }

        private void drawBox(GuiGraphicsExtractor g, int bx, int by, int bw, int bh, EditBox f, int mx, int my) {
            g.fill(bx, by, bx + bw, by + bh, 0x20000000);
            int bc = (f.isFocused() || f.isMouseOver(mx, my)) ? 0xFFFFFFFF : 0xFFA0A0A0;
            g.fill(bx, by, bx + bw, by + 1, bc);
            g.fill(bx, by + bh - 1, bx + bw, by + bh, bc);
            g.fill(bx, by, bx + 1, by + bh, bc);
            g.fill(bx + bw - 1, by, bx + bw, by + bh, bc);
        }

        @Override
        public Component getTooltipAt(int mx, int my) {
            if (itemField.isMouseOver(mx, my)) return Component.translatable("hint.damage-engine.unique_weapon_id");
            if (clipsBtn.isMouseOver(mx, my)) return Component.translatable("hint.damage-engine.hitEffectClips");
            return null;
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return Arrays.asList(itemField, clipsBtn, delBtn);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return Arrays.asList(itemField, clipsBtn, delBtn);
        }
    }

    private class WeaponHitSoundEntry extends OptionEntry {
        private final DamageEngineConfig.WeaponHitSound entry;
        private final EditBox itemField;
        private final EditBox fileField;
        private final EditBox volumeField;
        private final PlainTextButton importBtn;
        private final PlainTextButton delBtn;

        WeaponHitSoundEntry(DamageEngineConfig.WeaponHitSound entry, Runnable onDelete) {
            this.entry = entry;
            setLabel(Component.translatable("text.damage-engine.weapon_id"));
            itemField = new EditBox(Minecraft.getInstance().font, 0, 0, 110, 20, Component.empty());
            itemField.setBordered(false);
            itemField.setMaxLength(160);
            itemField.setValue(entry.itemId != null ? entry.itemId : "");
            itemField.setResponder(s -> { entry.itemId = s; markChanged(); });
            fileField = new EditBox(Minecraft.getInstance().font, 0, 0, 80, 20, Component.empty());
            fileField.setBordered(false);
            fileField.setMaxLength(64);
            fileField.setValue(entry.soundFile != null ? entry.soundFile : "");
            fileField.setResponder(s -> { entry.soundFile = s; markChanged(); });
            volumeField = new EditBox(Minecraft.getInstance().font, 0, 0, 30, 20, Component.empty());
            volumeField.setBordered(false);
            volumeField.setMaxLength(6);
            volumeField.setValue(entry.volume > 0f ? String.valueOf(entry.volume) : "");
            volumeField.setResponder(s -> {
                try { entry.volume = s.isBlank() ? 0f : Math.max(0f, Math.min(100f, Float.parseFloat(s))); } catch (Exception ignored) { }
                markChanged();
            });
            importBtn = new PlainTextButton(0, 0, 50, 20, Component.translatable("button.damage-engine.import_sound"), () -> {
                damage.engine.hud.HitSoundManager.importSoundFile(name -> {
                    if (name != null) {
                        entry.soundFile = name;
                        fileField.setValue(name);
                        markChanged();
                    }
                });
            }, 0xFFFFFFFF, 0xFFFBFB54);
            delBtn = new PlainTextButton(0, 0, 20, 20, Component.literal("-"), onDelete, 0xFFFFFFFF, 0xFFFBFB54);
        }

        @Override
        public void renderContent(GuiGraphicsExtractor g, int idx, int y, int x, int ew, int eh, int mx, int my, boolean hovered, float dt) {
            int rx = x + ew;
            int by = y + 2;
            delBtn.setX(rx - 25); delBtn.setY(by); delBtn.setWidth(20); delBtn.setForceHover(hovered);
            int numW = 30, btnW = 50;
            int volX = rx - 25 - 4 - numW;
            int impX = volX - 4 - btnW;
            int fileW = 80;
            int fileX = impX - 4 - fileW;
            int labelW = Minecraft.getInstance().font.width(label());
            int itemX = x + 10 + labelW + 4;
            int itemW = Math.max(50, fileX - 4 - itemX);
            renderLabel(g, x, y);
            itemField.setX(itemX + 4); itemField.setY(by + 6); itemField.setWidth(itemW - 8); itemField.setHeight(12);
            fileField.setX(fileX + 4); fileField.setY(by + 6); fileField.setWidth(fileW - 8); fileField.setHeight(12);
            volumeField.setX(volX + 4); volumeField.setY(by + 6); volumeField.setWidth(numW - 8); volumeField.setHeight(12);
            importBtn.setX(impX); importBtn.setY(by); importBtn.setWidth(btnW); importBtn.setHeight(20);
            drawBox(g, itemX, by, itemW, 20, itemField, mx, my);
            drawBox(g, fileX, by, fileW, 20, fileField, mx, my);
            drawBox(g, volX, by, numW, 20, volumeField, mx, my);
            itemField.extractRenderState(g, mx, my, dt);
            fileField.extractRenderState(g, mx, my, dt);
            volumeField.extractRenderState(g, mx, my, dt);
            importBtn.extractRenderState(g, mx, my, dt);
            delBtn.extractRenderState(g, mx, my, dt);
        }

        private void drawBox(GuiGraphicsExtractor g, int bx, int by, int bw, int bh, EditBox f, int mx, int my) {
            g.fill(bx, by, bx + bw, by + bh, 0x20000000);
            int bc = (f.isFocused() || f.isMouseOver(mx, my)) ? 0xFFFFFFFF : 0xFFA0A0A0;
            g.fill(bx, by, bx + bw, by + 1, bc);
            g.fill(bx, by + bh - 1, bx + bw, by + bh, bc);
            g.fill(bx, by, bx + 1, by + bh, bc);
            g.fill(bx + bw - 1, by, bx + bw, by + bh, bc);
        }

        @Override
        public Component getTooltipAt(int mx, int my) {
            if (itemField.isMouseOver(mx, my)) return Component.translatable("hint.damage-engine.unique_weapon_id");
            if (fileField.isMouseOver(mx, my)) return Component.translatable("hint.damage-engine.hitSoundFile");
            if (volumeField.isMouseOver(mx, my)) return Component.translatable("hint.damage-engine.hitSoundVolume");
            return null;
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return Arrays.asList(itemField, fileField, volumeField, importBtn, delBtn);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return Arrays.asList(itemField, fileField, volumeField, importBtn, delBtn);
        }
    }

    private static class TextFieldEntry extends OptionEntry {
        private final EditBox field;

        TextFieldEntry(String key, String initial, java.util.function.Consumer<String> onChange) {
            this(key, initial, onChange, 16);
        }

        TextFieldEntry(String key, String initial, java.util.function.Consumer<String> onChange, int maxLength) {
            setLabel(key);
            this.field = new EditBox(Minecraft.getInstance().font, 0, 0, 180, 18, Component.empty());
            this.field.setBordered(false);
            this.field.setMaxLength(maxLength);
            this.field.setValue(initial);
            this.field.setResponder(onChange);
        }

        @Override
        public void renderContent(GuiGraphicsExtractor g, int idx, int y, int x, int ew, int eh,
                                  int mx, int my, boolean hovered, float dt) {
            renderLabel(g, x, y);
            layoutTextField(g, field, x, y, ew, mx, my, dt);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(field);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(field);
        }
    }

}
