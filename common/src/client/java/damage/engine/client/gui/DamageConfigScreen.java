package damage.engine.client.gui;

import com.google.gson.GsonBuilder;
import damage.engine.ClientKeybindings;
import damage.engine.DamageEngineClient;
import damage.engine.DamageEngineConfig;
import damage.engine.hud.DamageHud;
import mitama.configlib.client.gui.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class DamageConfigScreen extends ConfigScreen {
    private final DamageEngineConfig config;
    private String configSnapshot;

    private static final String[] TAB_KEYS = {
        "tab.damage-engine.general",
        "tab.damage-engine.damage_interface",
        "tab.damage-engine.damage_numbers",
        "tab.damage-engine.entity_info",
        "tab.damage-engine.rating",
        "tab.damage-engine.hit_effect",
        "tab.damage-engine.hit_sound",
        "tab.damage-engine.keybinds",
        "tab.damage-engine.other"
    };

    public DamageConfigScreen(Screen parent) {
        super(parent, Component.translatable("title.damage-engine.config"));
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
            case 1 -> initDamageInterfaceTab();
            case 2 -> initDamageNumbersTab();
            case 3 -> initEntityInfoTab();
            case 4 -> initRatingTab();
            case 5 -> initHitEffectTab();
            case 6 -> initHitSoundTab();
            case 7 -> initKeybindsTab();
            case 8 -> initOtherTab();
        }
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
        int footerY = this.height - 35;

        if (DamageEngineClient.serverModChecked && !DamageEngineClient.serverHasMod) {
            String[] lines = Component.translatable("text.damage-engine.client_mode_hint").getString().split("\n");
            int hintX = 5;
            int hintY = footerY - 30;
            for (int i = 0; i < lines.length; i++) {
                guiGraphics.text(this.font, Component.literal(lines[i]).withColor(0xFFFC887E), hintX, hintY + i * 12, 0xFFFC887E);
            }
        }

        if (config.previewEnabled) {
            new DamageHud().renderPreview(guiGraphics, 30, this.height - 30);
        }
    }

    public void onBonusConfigChanged() {
        markChanged();
        refreshOptions();
    }

    private static Component modeText(String mode) {
        boolean off = "off".equals(mode) || "block".equals(mode);
        return Component.translatable("option.damage-engine.mode." + mode)
            .withColor(off ? 0xFFFC887E : 0xFFB5F0C6);
    }

    private void initGeneralTab() {
        addOption(new BooleanOptionEntry("option.damage-engine.showDamage", config.showDamage, v -> { config.showDamage = v; markChanged(); }));
        addOption(new BooleanOptionEntry("option.damage-engine.client_downgrade_warning",
            config.showClientDowngradeWarning,
            v -> { config.showClientDowngradeWarning = v; markChanged(); },
            Component.translatable("hint.damage-engine.client_downgrade_warning")));
        addOption(new BooleanOptionEntry("option.damage-engine.reduceAnimations", config.reduceAnimations,
            v -> { config.reduceAnimations = v; markChanged(); },
            Component.translatable("hint.damage-engine.reduceAnimations")));
        addOption(new NumericEntry("option.damage-engine.hudMaxFps", config.hudMaxFps,
            v -> { config.hudMaxFps = Mth.clamp(Math.round(v), 0, 480); markChanged(); },
            Component.translatable("hint.damage-engine.hudMaxFps")));
        addOption(new ButtonActionEntry("option.damage-engine.edit_pos_label", "button.damage-engine.adjust", () -> {
            playClickSound();
            this.minecraft.setScreen(new HudEditorScreen(this));
        }));
        addOption(new ModeSelectorEntry("option.damage-engine.hudInertia", config.hudInertiaMode,
            new String[]{"off", "de_only", "all"},
            Component.translatable("hint.damage-engine.hudInertia"),
            v -> { config.hudInertiaMode = v; markChanged(); }, DamageConfigScreen::modeText));
        addOption(new IntegerSliderEntry("option.damage-engine.hudInertiaStrength", config.hudInertiaStrength,
            10, 200, v -> { config.hudInertiaStrength = v; markChanged(); }, true, "%"));
        addOption(new SeparatorToggleEntry("option.damage-engine.numberSeparator", config.numberSeparator, v -> { config.numberSeparator = v; markChanged(); }));
        addOption(new BooleanOptionEntry("option.damage-engine.abbreviateNumbers", config.abbreviateNumbers,
            v -> { config.abbreviateNumbers = v; markChanged(); },
            Component.translatable("hint.damage-engine.abbreviateNumbers")));
        addOption(new BooleanOptionEntry("option.damage-engine.showDamageOverflow", config.showDamageOverflow,
            v -> { config.showDamageOverflow = v; markChanged(); },
            Component.translatable("hint.damage-engine.showDamageOverflow")));
        addOption(new BooleanOptionEntry("option.damage-engine.hideOnF1", config.hideOnF1, v -> { config.hideOnF1 = v; markChanged(); }));
    }

    private void initDamageInterfaceTab() {
        addOption(new BooleanOptionEntry("option.damage-engine.showDamageDisplay", config.showDamageDisplay, v -> { config.showDamageDisplay = v; markChanged(); }));
        addOption(new ModeSelectorEntry("option.damage-engine.alignMode", config.alignMode,
            new String[]{"right", "left"},
            Component.translatable("hint.damage-engine.alignMode"),
            v -> { config.alignMode = v; markChanged(); }, DamageConfigScreen::modeText));
        addOption(new IntegerSliderEntry("option.damage-engine.decimalPlaces", config.decimalPlaces, 0, 10, v -> { config.decimalPlaces = v; markChanged(); }, true));
        addOption(new BooleanOptionEntry("option.damage-engine.resetEnabled", config.resetEnabled, v -> { config.resetEnabled = v; markChanged(); }));
        addOption(new NumericEntry("option.damage-engine.resetTime", config.resetTime, v -> { config.resetTime = v; markChanged(); }));
        addOption(new BooleanOptionEntry("option.damage-engine.showProgressBar", config.showProgressBar, v -> { config.showProgressBar = v; markChanged(); }));
        addOption(new BooleanOptionEntry("option.damage-engine.showCombo", config.showCombo, v -> { config.showCombo = v; markChanged(); }));
        addOption(new BooleanOptionEntry("option.damage-engine.showDamageHistory", config.showDamageHistory, v -> { config.showDamageHistory = v; markChanged(); }));
        addOption(new BooleanOptionEntry("option.damage-engine.recordOtherPlayers", config.recordOtherPlayers, v -> { config.recordOtherPlayers = v; markChanged(); }));
        addOption(new NumericEntry("option.damage-engine.historyDisappearanceTime", config.historyDisappearanceTime, v -> { config.historyDisappearanceTime = v; markChanged(); }));
        addOption(new IntegerSliderEntry("option.damage-engine.historyLimit", config.historyLimit, 1, 50, v -> { config.historyLimit = v; markChanged(); }, true));
        addOption(new IntegerSliderEntry("option.damage-engine.historyDecimalPlaces", config.historyDecimalPlaces, 0, 10, v -> { config.historyDecimalPlaces = v; markChanged(); }, true));
    }

    private void initDamageNumbersTab() {
        addOption(new BooleanOptionEntry("option.damage-engine.showDamageIndicator", config.showDamageIndicator, v -> { config.showDamageIndicator = v; markChanged(); }));
        addOption(new NumericEntry("option.damage-engine.indicatorMaxFps", config.indicatorMaxFps,
            v -> { config.indicatorMaxFps = Mth.clamp(Math.round(v), 0, 480); markChanged(); },
            Component.translatable("hint.damage-engine.indicatorMaxFps")));
        addOption(new NumericEntry("option.damage-engine.indicatorMaxCount", config.indicatorMaxCount,
            v -> { config.indicatorMaxCount = Mth.clamp(Math.round(v), 0, 1000); markChanged(); },
            Component.translatable("hint.damage-engine.indicatorMaxCount")));
        addOption(new BooleanOptionEntry("option.damage-engine.indicator_merge", config.indicatorMerge,
            v -> { config.indicatorMerge = v; markChanged(); },
            Component.translatable("hint.damage-engine.indicator_merge")));
        addOption(new ModeSelectorEntry("option.damage-engine.indicator_track_mode", config.indicatorTrackMode,
            new String[]{"off", "entity", "crosshair"},
            Component.translatable("hint.damage-engine.indicator_track_mode"),
            v -> { config.indicatorTrackMode = v; markChanged(); }, DamageConfigScreen::modeText));
        addOption(new IntegerSliderEntry("option.damage-engine.indicatorDecimalPlaces", config.indicatorDecimalPlaces, 0, 10, v -> { config.indicatorDecimalPlaces = v; markChanged(); }, true));
        addOption(new BooleanOptionEntry("option.damage-engine.showHealIndicator", config.showHealIndicator, v -> { config.showHealIndicator = v; markChanged(); }));

        addOption(new ExpandableHeaderEntry("option.damage-engine.global_damage_numbers", "global_damage_numbers", v -> refreshOptions()));
        if (isExpanded("global_damage_numbers")) {
            addOption(new BooleanOptionEntry("option.damage-engine.showGlobalDamageIndicator", config.showGlobalDamageIndicator, v -> { config.showGlobalDamageIndicator = v; markChanged(); }));
            addOption(new NumericEntry("option.damage-engine.global_player_distance", config.globalIndicatorMaxDistance,
                v -> { config.globalIndicatorMaxDistance = v; markChanged(); },
                Component.translatable("hint.damage-engine.globalIndicatorMaxDistance")));
            addOption(new BooleanOptionEntry("option.damage-engine.global_smart_hide", config.globalIndicatorSmartHide,
                v -> { config.globalIndicatorSmartHide = v; markChanged(); },
                Component.translatable("hint.damage-engine.global_smart_hide")));
            addOption(new ExpandableHeaderEntry("option.damage-engine.non_player_entities", "non_player_entities", v -> refreshOptions(),
                Component.translatable("hint.damage-engine.non_player_entities")));
            if (isExpanded("non_player_entities")) {
                addOption(new ModeSelectorEntry("option.damage-engine.entity_mode",
                    config.globalEntityBlockMode ? "block" : "show",
                    new String[]{"show", "block"}, null,
                    v -> { config.globalEntityBlockMode = "block".equals(v); markChanged(); }, DamageConfigScreen::modeText));
                if (config.globalEntityRules.isEmpty()) {
                    addOption(new InfoEntry("text.damage-engine.empty_list"));
                }
                for (DamageEngineConfig.GlobalEntityRule r : new ArrayList<>(config.globalEntityRules)) {
                    if (r == null) continue;
                    addOption(new GlobalEntityRuleEntry(r, () -> {
                        config.globalEntityRules.remove(r);
                        markChanged();
                        refreshOptions();
                    }));
                }
                addOption(new AddButtonEntry(() -> {
                    config.globalEntityRules.add(new DamageEngineConfig.GlobalEntityRule("", 0f));
                    markChanged();
                    refreshOptions();
                }));
            }
        }
        addOption(new BooleanOptionEntry("option.damage-engine.indicatorPrefixSign", config.indicatorPrefixSign, v -> { config.indicatorPrefixSign = v; markChanged(); }));
        addOption(new BooleanOptionEntry("option.damage-engine.showKillIndicator", config.showKillIndicator, v -> { config.showKillIndicator = v; markChanged(); }));
    }

    private void initEntityInfoTab() {
        addOption(new BooleanOptionEntry("option.damage-engine.showInfo", config.showInfo, v -> { config.showInfo = v; markChanged(); }));
        addOption(new NumericEntry("option.damage-engine.infoTrackTime", config.infoTrackTime, v -> { config.infoTrackTime = v; markChanged(); }));
        addOption(new BooleanOptionEntry("option.damage-engine.showInfoArmor", config.showInfoArmor,
            v -> { config.showInfoArmor = v; markChanged(); }));
        addOption(new BooleanOptionEntry("option.damage-engine.crosshair_entity_info", config.crosshairEntityInfo,
            v -> { config.crosshairEntityInfo = v; markChanged(); },
            Component.translatable("hint.damage-engine.crosshair_entity_info")));
        addOption(new TextFieldEntry("option.damage-engine.crosshair_entity_distance", config.crosshairEntityInfoDistance,
            v -> { config.crosshairEntityInfoDistance = v; markChanged(); }));
    }

    private void initRatingTab() {
        addOption(new BooleanOptionEntry("option.damage-engine.showRating", config.showRating, v -> { config.showRating = v; markChanged(); }));
        addOption(new BooleanOptionEntry("option.damage-engine.showRatingScore", config.showRatingScore, v -> { config.showRatingScore = v; markChanged(); }));
        addOption(new BooleanOptionEntry("option.damage-engine.showRatingScoreSource", config.showRatingScoreSource, v -> { config.showRatingScoreSource = v; markChanged(); }));
        addOption(new IntegerSliderEntry("option.damage-engine.ratingScoreMaxGains", config.ratingScoreMaxGains, 1, 10, v -> { config.ratingScoreMaxGains = v; markChanged(); }, true));
        addOption(new NumericEntry("option.damage-engine.ratingResetTime", config.ratingResetTime, v -> { config.ratingResetTime = v; markChanged(); }));
        addOption(new NumericEntry("option.damage-engine.comboResetTime", config.comboResetTime, v -> { config.comboResetTime = v; markChanged(); }));

        addOption(new ButtonActionEntry("option.damage-engine.rating_points",
            Component.literal(">"), () -> {
            playClickSound();
            this.minecraft.setScreen(new BonusConfigScreen(this, config));
        }));
    }

    /** 打开 Anima 的剪辑编辑器，编辑一段打击粒子剪辑。 */
    private void openHitEffectClipEditor(String currentClips, java.util.function.Consumer<String> onSave) {
        playClickSound();
        Minecraft mc = Minecraft.getInstance();
        if (!anima.api.AnimaApi.isConfigWorld()) {
            mc.setScreen(new ConfigWorldNeededScreen(this));
            return;
        }
        com.google.gson.JsonArray clips = new com.google.gson.JsonArray();
        if (currentClips != null && !currentClips.isBlank()) {
            try {
                com.google.gson.JsonElement el = com.google.gson.JsonParser.parseString(currentClips);
                if (el.isJsonArray()) clips = el.getAsJsonArray();
            } catch (Exception ignored) {
            }
        }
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
            () -> openHitEffectClipEditor(config.hitEffectClips, v -> { config.hitEffectClips = v; markChanged(); })));
        addOption(new TextFieldEntry("option.damage-engine.hitEffectImage", config.hitEffectImage,
            v -> { config.hitEffectImage = v; markChanged(); }, 64));
        addOption(new ButtonActionEntry("option.damage-engine.hitEffectImagePick", "button.damage-engine.pick_image", () -> {
            playClickSound();
            AppearanceScreen.pickImageFile("hit_effect", ok -> {
                if (ok) {
                    config.hitEffectImage = "hit_effect";
                    markChanged();
                    refreshOptions();
                }
            });
        }));
        addOption(new NumericEntry("option.damage-engine.hitEffectImageScale", config.hitEffectImageScale,
            v -> { config.hitEffectImageScale = v; markChanged(); },
            Component.translatable("hint.damage-engine.hitEffectImageScale")));
        addOption(new NumericEntry("option.damage-engine.hitEffectDurationMs", config.hitEffectDurationMs,
            v -> { config.hitEffectDurationMs = Math.max(50, Math.round(v)); markChanged(); },
            Component.translatable("hint.damage-engine.hitEffectDurationMs")));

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
            v -> { config.hitSoundVolume = v; markChanged(); },
            Component.translatable("hint.damage-engine.hitSoundVolume")));
        addOption(new NumericEntry("option.damage-engine.hitSoundPitch", config.hitSoundPitch,
            v -> { config.hitSoundPitch = v; markChanged(); },
            Component.translatable("hint.damage-engine.hitSoundPitch")));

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

    private void initKeybindsTab() {
        Component unbound = Component.translatable("key.damage_engine.not_bound");
        Component conflict = Component.translatable("text.damage-engine.key_conflict");
        if (ClientKeybindings.configKeyBinding != null) {
            addOption(new KeybindEntry("key.damage_engine.config", ClientKeybindings.configKeyBinding, unbound, conflict));
        }
        if (ClientKeybindings.toggleHudKeyBinding != null) {
            addOption(new KeybindEntry("key.damage_engine.toggle_hud", ClientKeybindings.toggleHudKeyBinding, unbound, conflict));
        }
        if (ClientKeybindings.clearDamageKeyBinding != null) {
            addOption(new KeybindEntry("key.damage_engine.clear_damage", ClientKeybindings.clearDamageKeyBinding, unbound, conflict));
        }
    }

    private void initOtherTab() {
        addOption(new BooleanOptionEntry("option.damage-engine.shareDamage", config.shareDamage, v -> { config.shareDamage = v; markChanged(); }));
        addOption(new ExpandableHeaderEntry("option.damage-engine.debugMode", "debugMode", v -> refreshOptions()));
        if (isExpanded("debugMode")) {
            addOption(new BooleanOptionEntry("option.damage-engine.debugShowDamageInfo", config.debugShowDamageInfo, v -> { config.debugShowDamageInfo = v; markChanged(); }));
            addOption(new BooleanOptionEntry("option.damage-engine.debugShowPerformance", config.debugShowPerformance,
                v -> { config.debugShowPerformance = v; markChanged(); }));
        }

        addOption(new ResetButtonEntry("option.damage-engine.reset",
            Component.translatable("gui.reset"),
            Component.translatable("gui.confirm"),
            Component.translatable("text.damage-engine.reset_done"),
            () -> {
                config.resetToDefaults();
                KeyMapping.resetMapping();
                this.minecraft.options.save();
                clearDirty();
                this.init();
            }));
    }

    private class WeaponHitEffectEntry extends OptionEntry {
        private final DamageEngineConfig.WeaponHitEffect entry;
        private final EditBox itemField;
        private final EditBox scaleField;
        private final EditBox durationField;
        private final PlainTextButton clipsBtn;
        private final PlainTextButton imageBtn;
        private final PlainTextButton delBtn;

        WeaponHitEffectEntry(DamageEngineConfig.WeaponHitEffect entry, Runnable onDelete) {
            this.entry = entry;
            setLabel(Component.translatable("text.damage-engine.weapon_id"));
            itemField = new EditBox(Minecraft.getInstance().font, 0, 0, 110, 20, Component.empty());
            itemField.setBordered(false);
            itemField.setMaxLength(160);
            itemField.setValue(entry.itemId != null ? entry.itemId : "");
            itemField.setResponder(s -> { entry.itemId = s; markChanged(); });
            scaleField = new EditBox(Minecraft.getInstance().font, 0, 0, 30, 20, Component.empty());
            scaleField.setBordered(false);
            scaleField.setMaxLength(6);
            scaleField.setValue(entry.imageScale > 0f ? String.valueOf(entry.imageScale) : "");
            scaleField.setResponder(s -> {
                try { entry.imageScale = s.isBlank() ? 0f : Float.parseFloat(s); } catch (Exception ignored) { }
                markChanged();
            });
            durationField = new EditBox(Minecraft.getInstance().font, 0, 0, 44, 20, Component.empty());
            durationField.setBordered(false);
            durationField.setMaxLength(7);
            durationField.setValue(entry.durationMs > 0 ? String.valueOf(entry.durationMs) : "");
            durationField.setResponder(s -> {
                try { entry.durationMs = s.isBlank() ? 0 : Integer.parseInt(s); } catch (Exception ignored) { }
                markChanged();
            });
            clipsBtn = new PlainTextButton(0, 0, 42, 20, Component.translatable("button.damage-engine.particles"),
                () -> openHitEffectClipEditor(entry.clips, v -> { entry.clips = v; markChanged(); }), 0xFFFFFFFF, 0xFFFBFB54);
            imageBtn = new PlainTextButton(0, 0, 42, 20, Component.translatable("button.damage-engine.image"), () -> {
                String dest = imageNameForWeapon(entry.itemId);
                AppearanceScreen.pickImageFile(dest, ok -> {
                    if (ok) {
                        entry.image = dest;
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
            int durW = 44, scaleW = 30, btnW = 42;
            int durX = rx - 25 - 4 - durW;
            int scaleX = durX - 4 - scaleW;
            int imgX = scaleX - 4 - btnW;
            int clipX = imgX - 4 - btnW;
            int labelW = Minecraft.getInstance().font.width(label());
            int itemX = x + 10 + labelW + 4;
            int itemW = Math.max(50, clipX - 4 - itemX);
            renderLabel(g, x, y);
            itemField.setX(itemX + 4); itemField.setY(by + 6); itemField.setWidth(itemW - 8); itemField.setHeight(12);
            scaleField.setX(scaleX + 4); scaleField.setY(by + 6); scaleField.setWidth(scaleW - 8); scaleField.setHeight(12);
            durationField.setX(durX + 4); durationField.setY(by + 6); durationField.setWidth(durW - 8); durationField.setHeight(12);
            clipsBtn.setX(clipX); clipsBtn.setY(by); clipsBtn.setWidth(btnW); clipsBtn.setHeight(20);
            imageBtn.setX(imgX); imageBtn.setY(by); imageBtn.setWidth(btnW); imageBtn.setHeight(20);
            drawBox(g, itemX, by, itemW, 20, itemField, mx, my);
            drawBox(g, scaleX, by, scaleW, 20, scaleField, mx, my);
            drawBox(g, durX, by, durW, 20, durationField, mx, my);
            itemField.extractRenderState(g, mx, my, dt);
            scaleField.extractRenderState(g, mx, my, dt);
            durationField.extractRenderState(g, mx, my, dt);
            clipsBtn.extractRenderState(g, mx, my, dt);
            imageBtn.extractRenderState(g, mx, my, dt);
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
            if (scaleField.isMouseOver(mx, my)) return Component.translatable("hint.damage-engine.hitEffectImageScale");
            if (durationField.isMouseOver(mx, my)) return Component.translatable("hint.damage-engine.hitEffectDurationMs");
            if (imageBtn.isMouseOver(mx, my)) return Component.translatable("hint.damage-engine.hitEffectImage");
            if (clipsBtn.isMouseOver(mx, my)) return Component.translatable("hint.damage-engine.hitEffectClips");
            return null;
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return Arrays.asList(itemField, scaleField, durationField, clipsBtn, imageBtn, delBtn);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return Arrays.asList(itemField, scaleField, durationField, clipsBtn, imageBtn, delBtn);
        }
    }

    private class WeaponHitSoundEntry extends OptionEntry {
        private final DamageEngineConfig.WeaponHitSound entry;
        private final EditBox itemField;
        private final EditBox fileField;
        private final EditBox volumeField;
        private final EditBox pitchField;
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
                try { entry.volume = s.isBlank() ? 0f : Float.parseFloat(s); } catch (Exception ignored) { }
                markChanged();
            });
            pitchField = new EditBox(Minecraft.getInstance().font, 0, 0, 30, 20, Component.empty());
            pitchField.setBordered(false);
            pitchField.setMaxLength(6);
            pitchField.setValue(entry.pitch > 0f ? String.valueOf(entry.pitch) : "");
            pitchField.setResponder(s -> {
                try { entry.pitch = s.isBlank() ? 0f : Float.parseFloat(s); } catch (Exception ignored) { }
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
            int pitchX = rx - 25 - 4 - numW;
            int volX = pitchX - 4 - numW;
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
            pitchField.setX(pitchX + 4); pitchField.setY(by + 6); pitchField.setWidth(numW - 8); pitchField.setHeight(12);
            importBtn.setX(impX); importBtn.setY(by); importBtn.setWidth(btnW); importBtn.setHeight(20);
            drawBox(g, itemX, by, itemW, 20, itemField, mx, my);
            drawBox(g, fileX, by, fileW, 20, fileField, mx, my);
            drawBox(g, volX, by, numW, 20, volumeField, mx, my);
            drawBox(g, pitchX, by, numW, 20, pitchField, mx, my);
            itemField.extractRenderState(g, mx, my, dt);
            fileField.extractRenderState(g, mx, my, dt);
            volumeField.extractRenderState(g, mx, my, dt);
            pitchField.extractRenderState(g, mx, my, dt);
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
            if (pitchField.isMouseOver(mx, my)) return Component.translatable("hint.damage-engine.hitSoundPitch");
            return null;
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return Arrays.asList(itemField, fileField, volumeField, pitchField, importBtn, delBtn);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return Arrays.asList(itemField, fileField, volumeField, pitchField, importBtn, delBtn);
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

    private static class GlobalEntityRuleEntry extends OptionEntry {
        private final DamageEngineConfig.GlobalEntityRule rule;
        private final EditBox nameField, distField;
        private final PlainTextButton delBtn;

        public GlobalEntityRuleEntry(DamageEngineConfig.GlobalEntityRule rule, Runnable onDelete) {
            this.rule = rule;
            this.nameField = new EditBox(Minecraft.getInstance().font, 0, 0, 110, 20, Component.empty());
            this.nameField.setBordered(false);
            this.nameField.setMaxLength(64);
            this.nameField.setValue(rule.registryName != null ? rule.registryName : "");
            this.nameField.setResponder(s -> rule.registryName = s);
            this.distField = new EditBox(Minecraft.getInstance().font, 0, 0, 45, 20, Component.empty());
            this.distField.setBordered(false);
            this.distField.setMaxLength(7);
            this.distField.setValue(String.format("%.0f", rule.distance));
            this.distField.setResponder(s -> {
                String filtered = s.replaceAll("[^0-9.]", "");
                if (!filtered.equals(s)) {
                    this.distField.setValue(filtered);
                    return;
                }
                try {
                    rule.distance = Float.parseFloat(s);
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
            int bh = 20, by = y + (eh - bh) / 2;
            int nbw = 110, dbw = 45;
            int nameLblW = Minecraft.getInstance().font.width(Component.translatable("text.damage-engine.registry_name"));
            int distLblW = Minecraft.getInstance().font.width(Component.translatable("text.damage-engine.distance"));
            int nx = x + 10 + nameLblW + 4;
            int dlx = nx + nbw + 12;
            int dbx = dlx + distLblW + 4;
            g.text(Minecraft.getInstance().font, Component.translatable("text.damage-engine.registry_name"), x + 10, y + 8, 0xFFFFFFFF);
            nameField.setX(nx + 4);
            nameField.setY(by + 6);
            nameField.setWidth(nbw - 8);
            nameField.setHeight(12);
            g.text(Minecraft.getInstance().font, Component.translatable("text.damage-engine.distance"), dlx, y + 8, 0xFFFFFFFF);
            distField.setX(dbx + 4);
            distField.setY(by + 6);
            distField.setWidth(dbw - 8);
            distField.setHeight(12);
            drawBox(g, nx, by, nbw, bh, nameField, mx, my);
            drawBox(g, dbx, by, dbw, bh, distField, mx, my);
            nameField.extractRenderState(g, mx, my, dt);
            distField.extractRenderState(g, mx, my, dt);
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
            if (nameField.isMouseOver(mx, my)) {
                return Component.translatable("hint.damage-engine.entity_registry_name");
            }
            if (distField.isMouseOver(mx, my)) {
                return Component.translatable("hint.damage-engine.globalIndicatorMaxDistance");
            }
            return null;
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return Arrays.asList(nameField, distField, delBtn);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return Arrays.asList(nameField, distField, delBtn);
        }
    }

}
