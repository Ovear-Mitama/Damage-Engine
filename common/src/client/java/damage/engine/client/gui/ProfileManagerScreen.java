package damage.engine.client.gui;

import damage.engine.DamageEngineConfig;
import mitama.configlib.client.gui.ConfigTooltips;
import mitama.configlib.client.gui.OptionEntry;
import mitama.configlib.client.gui.OptionListWidget;
import mitama.configlib.client.gui.StyledButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public class ProfileManagerScreen extends Screen {
    private static final int ROW_HEIGHT = 24;
    private static final int TOP_BAR_HEIGHT = 22;

    private final Screen parent;
    private String selectedProfile;
    private final List<String> profiles = new ArrayList<>();
    private OptionListWidget optionList;

    public ProfileManagerScreen(Screen parent) {
        super(Component.translatable("title.damage-engine.profile_manager"));
        this.parent = parent;
        this.selectedProfile = DamageEngineConfig.getCurrentProfile();
    }

    @Override
    protected void init() {
        this.clearWidgets();
        profiles.clear();
        profiles.addAll(DamageEngineConfig.getProfileNames());
        if (!profiles.contains(selectedProfile)) {
            selectedProfile = profiles.isEmpty() ? null : profiles.get(0);
        }

        int topY = TOP_BAR_HEIGHT + 4;
        int footerY = this.height - 35;
        optionList = new OptionListWidget(this.minecraft, this.width, footerY - topY, topY, ROW_HEIGHT);
        this.addWidget(optionList);
        buildEntries();

        int buttonWidth = 90;
        this.addRenderableWidget(new StyledButton(this.width - buttonWidth - 10, footerY + 5, buttonWidth, 20,
            Component.translatable("gui.done").withColor(0xFFB5F0C6), this::applyAndClose));
        this.addRenderableWidget(new StyledButton(this.width - buttonWidth * 2 - 20, footerY + 5, buttonWidth, 20,
            Component.translatable("button.damage-engine.open_config_folder"), () -> {
            File profileDir = DamageEngineConfig.getProfileDir(
                selectedProfile != null ? selectedProfile : DamageEngineConfig.getCurrentProfile()).toFile();
            if (!profileDir.exists()) {
                profileDir.mkdirs();
            }
            com.mojang.blaze3d.Blaze3D.openPath(profileDir.toPath());
        }));
    }

    private void buildEntries() {
        optionList.clearEntriesPublic();
        String current = DamageEngineConfig.getCurrentProfile();
        for (String name : profiles) {
            boolean isSelected = name.equals(selectedProfile);
            boolean isCurrent = name.equals(current);
            optionList.addEntryPublic(new ProfileEntry(name, isSelected, isCurrent, () -> {
                selectedProfile = name;
                minecraft.getSoundManager().play(
                    net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F, 0.25F));
                buildEntries();
            }));
        }
    }

    private void applyAndClose() {
        if (selectedProfile != null) {
            String current = DamageEngineConfig.getCurrentProfile();
            if (!selectedProfile.equals(current)) {
                DamageEngineConfig.getInstance().save();
                DamageEngineConfig.getInstance().load(selectedProfile);
            } else {
                DamageEngineConfig.getInstance().save();
            }
        }
        this.minecraft.gui.setScreen(parent);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(parent);
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        if (paths == null || paths.isEmpty()) return;
        for (Path path : paths) {
            try {
                if (path == null || !Files.isRegularFile(path)) continue;
                String fileName = path.getFileName().toString();
                if (!fileName.toLowerCase().endsWith(".json")) continue;
                String base = fileName.substring(0, fileName.length() - 5).trim();
                if (base.isEmpty()) base = "imported";
                String name = base;
                int counter = 1;
                while (Files.exists(DamageEngineConfig.getConfigFile(name))) {
                    name = base + "_" + (counter++);
                }
                Files.createDirectories(DamageEngineConfig.getProfileDir(name));
                Files.copy(path, DamageEngineConfig.getConfigFile(name), StandardCopyOption.REPLACE_EXISTING);
                profiles.add(name);
                selectedProfile = name;
            } catch (Exception ignored) {
            }
        }
        if (optionList != null) buildEntries();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics) {
        int mouseX = guiGraphics.mouseX();
        int mouseY = guiGraphics.mouseY();
        float delta = guiGraphics.partialTicks();
        if (this.minecraft != null && this.minecraft.level == null) {
            this.extractPanorama(guiGraphics);
        }
        guiGraphics.text(this.font, this.title, 10, 7, 0xFFFFFFFF, false);
        guiGraphics.fill(0, TOP_BAR_HEIGHT, this.width, TOP_BAR_HEIGHT + 1, 0xFF555555);

        if (optionList != null) {
            optionList.extractWidgetRenderState(guiGraphics);
            optionList.updateSmoothScroll(delta);
            Component tip = optionList.getTooltipAt(mouseX, mouseY);
            if (tip != null) {
                ConfigTooltips.draw(guiGraphics, this.font, tip, mouseX, mouseY, this.width, this.height);
            }
        }

        int footerY = this.height - 35;
        guiGraphics.fill(0, footerY - 1, this.width, footerY, 0xFF555555);
        guiGraphics.text(this.font, Component.translatable("text.damage-engine.profile_drag_hint"),
            10, footerY + 11, 0xFF808080, false);
        for (GuiEventListener child : this.children()) {
            if (child != optionList && child instanceof net.minecraft.client.gui.components.AbstractWidget widget) {
                widget.extractRenderState(guiGraphics);
            }
        }
    }

    private static class ProfileEntry extends OptionEntry {
        private final String profileName;
        private final boolean selected;
        private final boolean current;
        private final Runnable onSelect;

        ProfileEntry(String profileName, boolean selected, boolean current, Runnable onSelect) {
            this.profileName = profileName;
            this.selected = selected;
            this.current = current;
            this.onSelect = onSelect;
            setLabel(Component.literal(profileName));
        }

        @Override
        public void renderContent(GuiGraphicsExtractor g, int idx, int y, int x, int ew, int eh,
                                  int mx, int my, boolean hovered, float dt) {
            int color = selected ? 0xFFB5F0C6 : 0xFFFFFFFF;
            g.text(Minecraft.getInstance().font, Component.literal(profileName), x, y + 8, color);
            if (current) {
                String tag = Component.translatable("text.damage-engine.profile_current").getString();
                int tw = Minecraft.getInstance().font.width(tag);
                g.text(Minecraft.getInstance().font, Component.literal(tag), x + ew - 120 - tw, y + 8, 0xFFA0A0A0);
            }
            if (selected) {
                g.text(Minecraft.getInstance().font, Component.literal("\u2713"), x + ew - 110, y + 8, 0xFFB5F0C6);
            }
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean bl) {
            if (isMouseOverRow(event.x(), event.y())) {
                onSelect.run();
                return true;
            }
            return false;
        }
    }
}
