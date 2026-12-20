package damage.engine.client.gui;

import anima.api.AnimaApi;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import damage.engine.DamageEngineConfig;
import damage.engine.hud.indicator.DamageIndicator;
import mitama.configlib.client.gui.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;

public class AppearanceScreen extends DamageConfigScreen {
    private static final String[] TAB_KEYS = {
        "tab.damage-engine.appearance_display",
        "tab.damage-engine.appearance_indicator",
        "tab.damage-engine.appearance_entity",
        "tab.damage-engine.appearance_rating"
    };

    public AppearanceScreen(Screen parent) {
        super(parent, Component.translatable("title.damage-engine.appearance"));
    }

    @Override
    protected String[] tabKeys() {
        return TAB_KEYS;
    }

    @Override
    protected void buildTab(int tab) {
        switch (tab) {
            case 0 -> initDisplayTab();
            case 1 -> initIndicatorTab();
            case 2 -> initEntityTab();
            case 3 -> initRatingTab();
        }
    }

    private float indicatorTextScale() {
        try {
            String raw = config.indicatorTextProps;
            if (raw == null || raw.isBlank()) return 1f;
            JsonElement el = JsonParser.parseString(raw);
            if (el.isJsonObject()) {
                JsonObject o = el.getAsJsonObject();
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
        JsonObject o;
        try {
            String raw = config.indicatorTextProps;
            o = (raw == null || raw.isBlank())
                ? new JsonObject()
                : JsonParser.parseString(raw).getAsJsonObject();
        } catch (Exception e) {
            o = new JsonObject();
        }
        o.addProperty("scale", value);
        config.indicatorTextProps = o.toString();
    }

    private void initDisplayTab() {
        addOption(colorEntry("option.damage-engine.normalColor", config.normalColor, v -> { config.normalColor = v; markChanged(); }));
        addOption(colorEntry("option.damage-engine.critColor", config.critColor, v -> { config.critColor = v; markChanged(); }));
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
        addOption(colorEntry("option.damage-engine.progressBarColor", config.progressBarColor, v -> { config.progressBarColor = v; markChanged(); }));
        addOption(colorEntry("option.damage-engine.comboColor", config.comboColor, v -> { config.comboColor = v; markChanged(); }));
    }

    private void initIndicatorTab() {
        addOption(new ModeSelectorEntry("option.damage-engine.indicatorMode", config.indicatorMode,
            new String[]{"enhanced", "cloud"},
            Component.translatable("hint.damage-engine.indicatorMode"),
            v -> { config.indicatorMode = v; markChanged(); }, DamageConfigScreen::modeText));

        addOption(new ButtonActionEntry("option.damage-engine.animationEditor", "button.damage-engine.open", () -> {
            playClickSound();
            Minecraft mc = Minecraft.getInstance();
            if (!AnimaApi.isConfigWorld() && mc.level == null) {
                mc.setScreen(new ConfigWorldNeededScreen(this));
                return;
            }
            AnimaApi.openClipEditor(this, DamageIndicator.charClipsJson(), DamageIndicator.textPropsJson(),
                DamageIndicator.PREVIEW_TEXT, result -> {
                    config.indicatorCharClips = result.clips().toString();
                    config.indicatorTextProps = result.textProps().toString();
                    markChanged();
                });
        }));

        addOption(new NumericEntry("option.damage-engine.indicator_text_scale", indicatorTextScale(),
            v -> { setIndicatorTextScale(v); markChanged(); },
            Component.translatable("hint.damage-engine.indicator_text_scale")));

        addOption(colorEntry("option.damage-engine.damageIndicatorNormalColor", config.damageIndicatorNormalColor, v -> { config.damageIndicatorNormalColor = v; markChanged(); }));
        addOption(colorEntry("option.damage-engine.damageIndicatorCritColor", config.damageIndicatorCritColor, v -> { config.damageIndicatorCritColor = v; markChanged(); }));
        addOption(new BooleanOptionEntry("option.damage-engine.indicatorBold", config.indicatorBold, v -> { config.indicatorBold = v; markChanged(); }));
        addOption(colorEntry("option.damage-engine.healIndicatorColor", config.healIndicatorColor, v -> { config.healIndicatorColor = v; markChanged(); }));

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
        addOption(new ModeSelectorEntry("option.damage-engine.entity_render_rotation", config.entityRenderRotation,
            new String[]{"follow", "custom"}, Component.translatable("hint.damage-engine.entity_render_rotation"),
            v -> { config.entityRenderRotation = v; markChanged(); refreshOptions(); }, DamageConfigScreen::modeText));
        if ("custom".equals(config.entityRenderRotation)) {
            addOption(new IntegerSliderEntry("option.damage-engine.entity_render_rotation_angle", config.entityRenderRotationAngle,
                0, 360, v -> { config.entityRenderRotationAngle = v; markChanged(); }, true));
        }
        addOption(new ExpandableHeaderEntry("option.damage-engine.entity_render_block", "entity_render_block",
            v -> refreshOptions(), Component.translatable("hint.damage-engine.entity_registry_name")));
        if (isExpanded("entity_render_block")) {
            addOption(new BooleanOptionEntry("option.damage-engine.entity_render_block_mode", config.entityRenderBlockMode,
                v -> { config.entityRenderBlockMode = v; markChanged(); },
                Component.translatable("hint.damage-engine.entity_registry_name")));
            if (config.entityRenderRules == null) config.entityRenderRules = new ArrayList<>();
            for (DamageEngineConfig.GlobalEntityRule r : new ArrayList<>(config.entityRenderRules)) {
                if (r == null) continue;
                addOption(new EntityRenderRuleEntry(r, () -> {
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
        addOption(colorEntry("option.damage-engine.infoBackgroundColor", config.infoBackgroundColor, v -> { config.infoBackgroundColor = v; markChanged(); }));
        addOption(new IntegerSliderEntry("option.damage-engine.infoBackgroundOpacity", config.infoBackgroundOpacity, 0, 100, v -> { config.infoBackgroundOpacity = v; markChanged(); }, true));
        addOption(colorEntry("option.damage-engine.infoBarColor", config.infoBarColor, v -> { config.infoBarColor = v; markChanged(); }));
        addOption(colorEntry("option.damage-engine.infoBarHealColor", config.infoBarHealColor, v -> { config.infoBarHealColor = v; markChanged(); }));
        addOption(colorEntry("option.damage-engine.infoBarDamageColor", config.infoBarDamageColor, v -> { config.infoBarDamageColor = v; markChanged(); }));
        addOption(new ButtonActionEntry("option.damage-engine.info_customize", Component.literal(">"), () -> {
            playClickSound();
            this.minecraft.setScreen(new InfoConfigScreen(this, config));
        }));
    }

    private void initRatingTab() {
        addOption(colorEntry("option.damage-engine.ratingScoreColor", config.ratingScoreColor, v -> { config.ratingScoreColor = v; markChanged(); }));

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
}
