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
            case 5 -> initKeybindsTab();
            case 6 -> initOtherTab();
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

    private Component fontButtonText() {
        String f = config.indicatorFont == null ? "" : config.indicatorFont.trim();
        return f.isEmpty() ? Component.translatable("option.damage-engine.indicator_font.default") : Component.literal(f);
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
        addOption(new ButtonActionEntry("option.damage-engine.indicator_font", fontButtonText(),
            () -> this.minecraft.setScreen(new FontSelectScreen(this, config.indicatorFont, v -> {
                config.indicatorFont = v;
                markChanged();
            }))));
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
