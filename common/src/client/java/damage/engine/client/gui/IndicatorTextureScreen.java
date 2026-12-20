package damage.engine.client.gui;

import damage.engine.DamageEngineConfig;
import damage.engine.hud.indicator.IndicatorTextureRenderer;
import mitama.configlib.client.gui.StyledButton;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class IndicatorTextureScreen extends Screen {
    private static final int TOP_BAR_HEIGHT = 22;
    private static final int MENU_ROW_H = 12;
    private static final int MENU_PAD = 2;
    private static final int MENU_BTN_W = 12;
    private static final int EDITOR_WIDTH = 140;
    private static final int EDITOR_HEIGHT = 16;
    private static final String[] PREVIEW_LINES = {
        "12345678.90", "+12,345,678.90", "-12,345,678.90"
    };
    private static final String FIXED_CHARS = "0123456789.-+,";

    private static final int PANEL_W = 132;
    private static final int PANEL_ROW_H = 14;
    private static final int PANEL_PAD = 3;
    private static final int PANEL_BTN_W = 12;

    private final Screen parent;
    private final DamageEngineConfig config;
    private final List<Integer> selectedEntries = new ArrayList<>();
    private List<Integer> inlineTargets = new ArrayList<>();
    private boolean fitPending = true;
    private boolean manualZoom = false;

    private boolean contextMenuOpen = false;
    private int menuX, menuY;
    private final List<MenuRow> menuRows = new ArrayList<>();
    private int menuBoxX, menuBoxY, menuBoxW, menuBoxH;
    private int[] menuRowYs;
    private int menuMinusX, menuPlusX;

    private EditBox inlineEditor = null;
    private float previewZoom = 2.0f;
    private float previewZoomTarget = 2.0f;
    private float previewLineGap = 24f;

    private int panelX, panelY;
    private int panelMinusX, panelPlusX;
    private int[] panelRowYs = new int[0];

    private List<float[]> previewBoxes = new ArrayList<>();

    public IndicatorTextureScreen(Screen parent, DamageEngineConfig config) {
        super(Component.translatable("title.damage-engine.indicator_texture"));
        this.parent = parent;
        this.config = config;
    }

    @Override
    protected void init() {
        this.clearWidgets();
        int footerY = this.height - 35;
        this.addRenderableWidget(new StyledButton(this.width - 90, footerY + 5, 80, 20,
            Component.translatable("gui.done").withColor(0xFFB7F3C8), this::close));
        this.addRenderableWidget(new ConfirmResetButton(10, footerY + 5, 55, 20, this::resetTextures));
        entries();
        fitPending = true;
    }

    private void resetTextures() {
        config.indicatorCharacterTextures = DamageEngineConfig.defaultCharacterTextures();
        config.indicatorTextureSpacing = 0f;
        config.indicatorTextureScale = 1f;
        selectedEntries.clear();
        closeInlineEditor();
        contextMenuOpen = false;
        fitPending = true;
    }

    private List<DamageEngineConfig.CharacterTexture> entries() {
        if (config.indicatorCharacterTextures == null) {
            config.indicatorCharacterTextures = new ArrayList<>();
        }
        List<DamageEngineConfig.CharacterTexture> list = config.indicatorCharacterTextures;
        for (char c : FIXED_CHARS.toCharArray()) {
            boolean found = false;
            for (DamageEngineConfig.CharacterTexture ct : list) {
                if (ct != null && ct.character != null && !ct.character.isEmpty() && ct.character.charAt(0) == c) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                list.add(new DamageEngineConfig.CharacterTexture(String.valueOf(c), ""));
            }
        }
        return list;
    }

    private static float charScaleOf(DamageEngineConfig.CharacterTexture entry) {
        return entry.scale > 0f ? entry.scale : 1f;
    }

    private float globalTextureScale() {
        return config.indicatorTextureScale > 0f ? config.indicatorTextureScale : 1f;
    }

    private float previewTextScale() {
        return previewZoom * globalTextureScale();
    }

    private float previewLineGap() {
        return previewLineGap * previewTextScale() / 2f;
    }

    private void fitPreviewZoom() {
        float base = globalTextureScale();
        float availW = this.width * 0.86f;
        float availH = (this.height - 35 - (TOP_BAR_HEIGHT + 8)) * 0.8f;
        float widthAtOne = 0f;
        float heightAtOne = 0f;
        for (String line : PREVIEW_LINES) {
            widthAtOne = Math.max(widthAtOne, IndicatorTextureRenderer.measureWidth(line, base));
            heightAtOne += IndicatorTextureRenderer.measureHeight(line, base);
        }
        heightAtOne += (PREVIEW_LINES.length - 1) * previewLineGap * base / 2f;
        float zoom = 2f;
        if (widthAtOne > 0f) zoom = Math.min(zoom, availW / widthAtOne);
        if (heightAtOne > 0f) zoom = Math.min(zoom, availH / heightAtOne);
        previewZoom = previewZoomTarget = Math.max(0.1f, Math.min(2f, zoom));
        damage.engine.DamageEngineClient.LOGGER.info("[DE fit] width={} height={} zoom={}",
            Math.round(widthAtOne), Math.round(heightAtOne), previewZoom);
    }

    private int previewCenterX() {
        return this.width / 2;
    }

    private int previewCenterY() {
        return (TOP_BAR_HEIGHT + 8 + this.height - 35) / 2;
    }

    private float previewLineY(int index) {
        return previewCenterY() + (index - (PREVIEW_LINES.length - 1) / 2f) * previewLineGap();
    }

    private float[] boxAt(double mx, double my) {
        for (float[] b : previewBoxes) {
            if (mx >= b[0] && mx <= b[0] + b[2] && my >= b[1] && my <= b[1] + b[3]) return b;
        }
        return null;
    }

    private char charOfBox(float[] box) {
        int line = Math.round(box[5]);
        int idx = Math.round(box[4]);
        if (line < 0 || line >= PREVIEW_LINES.length) return 0;
        String text = PREVIEW_LINES[line];
        if (idx < 0 || idx >= text.length()) return 0;
        return text.charAt(idx);
    }

    private int indexOfChar(char ch) {
        List<DamageEngineConfig.CharacterTexture> list = entries();
        for (int i = 0; i < list.size(); i++) {
            DamageEngineConfig.CharacterTexture ct = list.get(i);
            if (ct != null && ct.character != null && !ct.character.isEmpty() && ct.character.charAt(0) == ch) {
                return i;
            }
        }
        return -1;
    }

    private void buildCharMenu(int index) {
        if (index < 0 || index >= entries().size()) return;
        DamageEngineConfig.CharacterTexture entry = entries().get(index);
        String charLabel = Component.translatable("text.damage-engine.character").getString();
        String imageLabel = Component.translatable("option.damage-engine.info_bar_texture_name").getString();
        String pickLabel = Component.translatable("option.damage-engine.select_image").getString();
        String clearLabel = Component.translatable("text.damage-engine.clear_image").getString();
        String spacingLabel = Component.translatable("option.damage-engine.indicator_texture_char_spacing").getString();
        String scaleLabel = Component.translatable("option.damage-engine.indicator_texture_char_scale").getString();
        String offsetLabel = Component.translatable("option.damage-engine.indicator_texture_char_offset").getString();

        menuRows.clear();
        if (selectedEntries.size() > 1) {
            List<Integer> targets = new ArrayList<>(selectedEntries);
            menuRows.add(MenuRow.step(
                () -> spacingLabel,
                () -> String.valueOf(Math.round(entry.spacing)),
                () -> adjustSpacing(targets, -1f),
                () -> adjustSpacing(targets, 1f)));
            menuRows.add(MenuRow.action(
                () -> scaleLabel + ": " + Math.round(charScaleOf(entry) * 100f) + "%",
                () -> openScaleEditor(targets, menuX, menuY)));
            menuRows.add(MenuRow.action(
                () -> offsetLabel + ": " + Math.round(entry.offsetY),
                () -> openOffsetEditor(targets, menuX, menuY)));
            return;
        }
        menuRows.add(MenuRow.action(
            () -> charLabel + ": " + (entry.character == null || entry.character.isEmpty() ? "-" : entry.character),
            () -> openInlineEditor(0, index, menuX, menuY)));
        menuRows.add(MenuRow.step(
            () -> spacingLabel,
            () -> String.valueOf(Math.round(entry.spacing)),
            () -> entry.spacing = Math.max(-30f, entry.spacing - 1f),
            () -> entry.spacing = Math.min(60f, entry.spacing + 1f)));
        menuRows.add(MenuRow.action(
            () -> scaleLabel + ": " + Math.round(charScaleOf(entry) * 100f) + "%",
            () -> openScaleEditor(List.of(index), menuX, menuY)));
        menuRows.add(MenuRow.action(
            () -> offsetLabel + ": " + Math.round(entry.offsetY),
            () -> openOffsetEditor(List.of(index), menuX, menuY)));
        menuRows.add(MenuRow.action(
            () -> imageLabel + ": " + (entry.imageFile == null || entry.imageFile.isEmpty() ? "-" : entry.imageFile),
            () -> openInlineEditor(2, index, menuX, menuY)));
        menuRows.add(MenuRow.action(() -> pickLabel, () -> pickImage(entry)));
        menuRows.add(MenuRow.action(() -> clearLabel, () -> {
            entry.imageFile = "";
            fitPending = true;
        }));
    }

    private void adjustSpacing(List<Integer> targets, float delta) {
        for (int i : targets) {
            if (i < 0 || i >= entries().size()) continue;
            DamageEngineConfig.CharacterTexture ct = entries().get(i);
            ct.spacing = Math.max(-30f, Math.min(60f, ct.spacing + delta));
        }
    }

    private void openScaleEditor(List<Integer> targets, int atX, int atY) {
        closeInlineEditor();
        inlineTargets = new ArrayList<>(targets);
        float base = 1f;
        if (!inlineTargets.isEmpty()) {
            int first = inlineTargets.get(0);
            if (first >= 0 && first < entries().size()) base = charScaleOf(entries().get(first));
        }
        String initial = String.valueOf(Math.round(base * 100f));
        int x = Math.min(atX, this.width - EDITOR_WIDTH - 8);
        int y = Math.min(atY, this.height - EDITOR_HEIGHT - 8);
        EditBox box = new EditBox(this.font, x, y, EDITOR_WIDTH, EDITOR_HEIGHT, Component.empty());
        box.setMaxLength(3);
        box.setValue(initial);
        box.setResponder(s -> {
            String digits = s == null ? "" : s.replaceAll("[^0-9]", "");
            if (digits.isEmpty()) return;
            try {
                int percent = Math.max(10, Math.min(400, Integer.parseInt(digits)));
                for (int i : inlineTargets) {
                    if (i < 0 || i >= entries().size()) continue;
                    entries().get(i).scale = percent / 100f;
                }
                fitPending = true;
            } catch (Exception ignored) {
            }
        });
        this.addRenderableWidget(box);
        this.setFocused(box);
        box.setFocused(true);
        inlineEditor = box;
        contextMenuOpen = false;
    }

    private void openOffsetEditor(List<Integer> targets, int atX, int atY) {
        closeInlineEditor();
        inlineTargets = new ArrayList<>(targets);
        float base = 0f;
        if (!inlineTargets.isEmpty()) {
            int first = inlineTargets.get(0);
            if (first >= 0 && first < entries().size()) base = entries().get(first).offsetY;
        }
        String initial = String.valueOf(Math.round(base));
        int x = Math.min(atX, this.width - EDITOR_WIDTH - 8);
        int y = Math.min(atY, this.height - EDITOR_HEIGHT - 8);
        EditBox box = new EditBox(this.font, x, y, EDITOR_WIDTH, EDITOR_HEIGHT, Component.empty());
        box.setMaxLength(4);
        box.setValue(initial);
        box.setResponder(s -> {
            String digits = s == null ? "" : s.replaceAll("[^0-9-]", "");
            if (digits.isEmpty() || "-".equals(digits)) return;
            try {
                int value = Math.max(-100, Math.min(100, Integer.parseInt(digits)));
                for (int i : inlineTargets) {
                    if (i < 0 || i >= entries().size()) continue;
                    entries().get(i).offsetY = value;
                }
                fitPending = true;
            } catch (Exception ignored) {
            }
        });
        this.addRenderableWidget(box);
        this.setFocused(box);
        box.setFocused(true);
        inlineEditor = box;
        contextMenuOpen = false;
    }

    private void buildGlobalMenu() {
        String enabledLabel = Component.translatable("option.damage-engine.indicator_texture_enabled").getString();
        String gradientLabel = Component.translatable("option.damage-engine.indicator_texture_gradient").getString();
        String gradientColorLabel = Component.translatable("option.damage-engine.indicator_texture_gradient_color").getString();

        menuRows.clear();
        menuRows.add(MenuRow.action(
            () -> enabledLabel + ": " + onOff(config.indicatorTextureEnabled),
            () -> config.indicatorTextureEnabled = !config.indicatorTextureEnabled));
        menuRows.add(MenuRow.action(
            () -> gradientLabel + ": " + onOff(config.indicatorTextureGradient),
            () -> config.indicatorTextureGradient = !config.indicatorTextureGradient));
        menuRows.add(MenuRow.action(
            () -> gradientColorLabel + ": " + String.format("%06X", config.indicatorTextureGradientColor & 0xFFFFFF),
            () -> openInlineEditor(1, -1, menuX, menuY)));
    }

    private static String onOff(boolean value) {
        return Component.translatable(value ? "options.on" : "options.off").getString();
    }

    private void pickImage(DamageEngineConfig.CharacterTexture entry) {
        String ch = entry.character == null ? "" : entry.character.trim();
        String mapped = ch.equals(",") ? "comma" : ch.replaceAll("[^a-zA-Z0-9_.-]", "_");
        String destName = "indicator_" + (mapped.isEmpty() ? "char" : mapped);
        pickImageFile(destName, ok -> {
            if (ok) {
                entry.imageFile = destName;
                config.indicatorTextureEnabled = true;
                fitPending = true;
                playClickSound();
                try {
                    this.minecraft.gui.setOverlayMessage(
                        Component.translatable("text.damage-engine.image_imported", destName), false);
                } catch (Exception ignored) {
                }
            } else {
                try {
                    this.minecraft.gui.setOverlayMessage(
                        Component.literal("图片导入失败，详见日志"), false);
                } catch (Exception ignored) {
                }
            }
        });
    }

    private void playClickSound() {
        try {
            this.minecraft.getSoundManager().play(
                net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 1.0F));
        } catch (Exception ignored) {
        }
    }

    private static void pickImageFile(String destName, Consumer<Boolean> onDone) {
        Thread thread = new Thread(() -> {
            boolean ok = pickImageFileBlocking(destName);
            net.minecraft.client.Minecraft.getInstance().execute(() -> onDone.accept(ok));
        }, "DE-ImagePicker");
        thread.setDaemon(true);
        thread.start();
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
            dialog.setFile("*.png;*.gif");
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
            "$dlg.Filter = 'Images (*.png;*.gif)|*.png;*.gif|All Files (*.*)|*.*';" +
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
            String ext = lower.endsWith(".gif") ? ".gif" : ".png";
            String otherExt = ext.equals(".gif") ? ".png" : ".gif";
            java.io.File destFile = new java.io.File(imagesDir, destName + ext);
            java.nio.file.Files.copy(selectedFile.toPath(), destFile.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            java.nio.file.Files.deleteIfExists(new java.io.File(imagesDir, destName + otherExt).toPath());
            damage.engine.DamageEngineClient.LOGGER.info("[DE] image imported: {} -> {}", selectedFile, destFile);
            return true;
        } catch (Exception e) {
            damage.engine.DamageEngineClient.LOGGER.error("[DE] image import failed: {}", e.toString());
            return false;
        }
    }

    private static boolean pickImageFileBlocking(String destName) {
        java.io.File imagesDir = new java.io.File(net.minecraft.client.Minecraft.getInstance().gameDirectory,
            DamageEngineConfig.getImagesDir().toString());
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

    private void openInlineEditor(int kind, int index, int atX, int atY) {
        closeInlineEditor();
        String initial;
        if (kind == 0) {
            initial = index >= 0 && index < entries().size() && entries().get(index).character != null
                ? entries().get(index).character : "";
        } else if (kind == 2) {
            initial = index >= 0 && index < entries().size() && entries().get(index).imageFile != null
                ? entries().get(index).imageFile : "";
        } else {
            initial = String.format("%06X", config.indicatorTextureGradientColor & 0xFFFFFF);
        }
        int x = Math.min(atX, this.width - EDITOR_WIDTH - 8);
        int y = Math.min(atY, this.height - EDITOR_HEIGHT - 8);
        EditBox box = new EditBox(this.font, x, y, EDITOR_WIDTH, EDITOR_HEIGHT, Component.empty());
        box.setMaxLength(kind == 0 ? 1 : (kind == 2 ? 64 : 6));
        box.setValue(initial);
        box.setResponder(s -> {
            if (kind == 0) {
                if (index >= 0 && index < entries().size()) {
                    entries().get(index).character = s == null ? "" : s;
                }
            } else if (kind == 2) {
                if (index >= 0 && index < entries().size()) {
                    entries().get(index).imageFile = s == null ? "" : s.trim();
                    fitPending = true;
                }
            } else {
                String filtered = s == null ? "" : s.replaceAll("[^0-9a-fA-F]", "");
                if (filtered.length() == 6) {
                    try {
                        config.indicatorTextureGradientColor = (int) Long.parseLong(filtered, 16) | 0xFF000000;
                    } catch (Exception ignored) {
                    }
                }
            }
        });
        this.addRenderableWidget(box);
        this.setFocused(box);
        box.setFocused(true);
        inlineEditor = box;
        contextMenuOpen = false;
    }

    private void closeInlineEditor() {
        if (inlineEditor != null) {
            this.removeWidget(inlineEditor);
            inlineEditor = null;
            this.setFocused(null);
        }
        inlineTargets = new ArrayList<>();
    }

    private boolean isControlDown() {
        try {
            com.mojang.blaze3d.platform.Window window = net.minecraft.client.Minecraft.getInstance().getWindow();
            return com.mojang.blaze3d.platform.InputConstants.isKeyDown(window.getWindow(), GLFW.GLFW_KEY_LEFT_CONTROL)
                || com.mojang.blaze3d.platform.InputConstants.isKeyDown(window.getWindow(), GLFW.GLFW_KEY_RIGHT_CONTROL);
        } catch (Exception ignored) {
            return false;
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (isControlDown()) {
            manualZoom = true;
            previewZoomTarget = Math.max(0.1f, Math.min(4.0f, previewZoomTarget + (float) scrollY * 0.1f));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (inlineEditor != null && this.getFocused() == inlineEditor) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER
                || keyCode == GLFW.GLFW_KEY_ESCAPE) {
                closeInlineEditor();
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && contextMenuOpen) {
            contextMenuOpen = false;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private int menuRowAt(double my) {
        if (menuRowYs == null) return -1;
        for (int i = 0; i < menuRowYs.length; i++) {
            if (my >= menuRowYs[i] && my < menuRowYs[i] + MENU_ROW_H) return i;
        }
        return -1;
    }

    private void renderContextMenu(GuiGraphics g, int mx, int my) {
        if (menuRows.isEmpty()) return;
        int w = 0;
        for (MenuRow r : menuRows) {
            int tw = this.font.width(r.text.get());
            if (r.step) tw += this.font.width(": " + r.value.get()) + 36;
            w = Math.max(w, tw);
        }
        w += MENU_PAD * 2;
        int h = menuRows.size() * MENU_ROW_H + MENU_PAD * 2;
        int x = menuX;
        int y = menuY;
        if (x + w > this.width) x = this.width - w;
        if (y + h > this.height) y = this.height - h;
        if (x < 0) x = 0;
        if (y < 0) y = 0;
        menuBoxX = x;
        menuBoxY = y;
        menuBoxW = w;
        menuBoxH = h;

        g.fill(x, y, x + w, y + h, 0xF0121212);
        g.fill(x, y, x + w, y + 1, 0xFF555555);
        g.fill(x, y + h - 1, x + w, y + h, 0xFF555555);
        g.fill(x, y, x + 1, y + h, 0xFF555555);
        g.fill(x + w - 1, y, x + w, y + h, 0xFF555555);

        menuPlusX = x + w - MENU_PAD - MENU_BTN_W;
        menuMinusX = menuPlusX - 2 - MENU_BTN_W;
        menuRowYs = new int[menuRows.size()];
        for (int i = 0; i < menuRows.size(); i++) {
            MenuRow r = menuRows.get(i);
            int ry = y + MENU_PAD + i * MENU_ROW_H;
            menuRowYs[i] = ry;
            boolean hov = mx >= x && mx <= x + w && my >= ry && my < ry + MENU_ROW_H;
            if (hov) g.fill(x + 1, ry, x + w - 1, ry + MENU_ROW_H, 0x30FFFFFF);
            if (r.step) {
                g.drawString(this.font, r.text.get() + ": " + r.value.get(), x + MENU_PAD, ry + 2, 0xFFFFFFFF, false);
                boolean minusHov = mx >= menuMinusX && mx <= menuMinusX + MENU_BTN_W && my >= ry + 1 && my <= ry + 11;
                boolean plusHov = mx >= menuPlusX && mx <= menuPlusX + MENU_BTN_W && my >= ry + 1 && my <= ry + 11;
                drawMenuBtn(g, menuMinusX, ry + 1, "-", minusHov);
                drawMenuBtn(g, menuPlusX, ry + 1, "+", plusHov);
            } else {
                g.drawString(this.font, r.text.get(), x + MENU_PAD, ry + 2, hov ? 0xFFB5F0C6 : 0xFFFFFFFF, false);
            }
        }
    }

    private void drawMenuBtn(GuiGraphics g, int bx, int by, String s, boolean hov) {
        int color = hov ? 0xFFB5F0C6 : 0xFFFFFFFF;
        g.drawString(this.font, s, bx + (MENU_BTN_W - this.font.width(s)) / 2, by + 1, color, false);
    }

    private void drawLeftPanel(GuiGraphics g, int mx, int my) {
        panelX = 8;
        panelY = TOP_BAR_HEIGHT + 8;
        int h = 4 * PANEL_ROW_H + PANEL_PAD * 2;
        g.fill(panelX, panelY, panelX + PANEL_W, panelY + h, 0xE0121212);
        g.fill(panelX, panelY, panelX + PANEL_W, panelY + 1, 0xFF555555);
        g.fill(panelX, panelY + h - 1, panelX + PANEL_W, panelY + h, 0xFF555555);
        g.fill(panelX, panelY, panelX + 1, panelY + h, 0xFF555555);
        g.fill(panelX + PANEL_W - 1, panelY, panelX + PANEL_W, panelY + h, 0xFF555555);

        panelPlusX = panelX + PANEL_W - PANEL_PAD - PANEL_BTN_W;
        panelMinusX = panelPlusX - 2 - PANEL_BTN_W;
        panelRowYs = new int[4];
        drawPanelRow(g, 0, Component.translatable("text.damage-engine.preview_line_gap").getString(),
            String.valueOf(Math.round(previewLineGap)), mx, my);
        drawPanelRow(g, 1, Component.translatable("option.damage-engine.indicator_texture_spacing").getString(),
            String.valueOf(Math.round(config.indicatorTextureSpacing)), mx, my);
        drawPanelRow(g, 2, Component.translatable("option.damage-engine.indicator_texture_scale").getString(),
            Math.round(globalTextureScale() * 100f) + "%", mx, my);
        drawPanelToggleRow(g, 3, Component.translatable("option.damage-engine.indicator_texture_enabled").getString(),
            onOff(config.indicatorTextureEnabled), mx, my);
    }

    private void drawPanelToggleRow(GuiGraphics g, int row, String label, String value, int mx, int my) {
        int ry = panelY + PANEL_PAD + row * PANEL_ROW_H;
        panelRowYs[row] = ry;
        boolean hov = mx >= panelX && mx <= panelX + PANEL_W && my >= ry && my < ry + PANEL_ROW_H;
        if (hov) g.fill(panelX + 1, ry, panelX + PANEL_W - 1, ry + PANEL_ROW_H, 0x30FFFFFF);
        g.drawString(this.font, label + ": " + value, panelX + PANEL_PAD, ry + 3, 0xFFFFFFFF, false);
    }

    private void drawPanelRow(GuiGraphics g, int row, String label, String value, int mx, int my) {
        int ry = panelY + PANEL_PAD + row * PANEL_ROW_H;
        panelRowYs[row] = ry;
        boolean hov = mx >= panelX && mx <= panelX + PANEL_W && my >= ry && my < ry + PANEL_ROW_H;
        if (hov) g.fill(panelX + 1, ry, panelX + PANEL_W - 1, ry + PANEL_ROW_H, 0x30FFFFFF);
        g.drawString(this.font, label + ": " + value, panelX + PANEL_PAD, ry + 3, 0xFFFFFFFF, false);
        boolean minusHov = mx >= panelMinusX && mx <= panelMinusX + PANEL_BTN_W && my >= ry + 1 && my <= ry + 13;
        boolean plusHov = mx >= panelPlusX && mx <= panelPlusX + PANEL_BTN_W && my >= ry + 1 && my <= ry + 13;
        drawMenuBtn(g, panelMinusX, ry + 1, "-", minusHov);
        drawMenuBtn(g, panelPlusX, ry + 1, "+", plusHov);
    }

    private int panelRowAt(double mx, double my) {
        if (mx < panelX || mx > panelX + PANEL_W) return -1;
        for (int i = 0; i < panelRowYs.length; i++) {
            if (my >= panelRowYs[i] && my < panelRowYs[i] + PANEL_ROW_H) return i;
        }
        return -1;
    }

    private void adjustPanelRow(int row, boolean plus) {
        if (row == 0) {
            previewLineGap = Math.max(6f, Math.min(60f, previewLineGap + (plus ? 2f : -2f)));
        } else if (row == 1) {
            config.indicatorTextureSpacing = Math.max(-20f, Math.min(40f,
                config.indicatorTextureSpacing + (plus ? 1f : -1f)));
        } else if (row == 2) {
            float next = globalTextureScale() + (plus ? 0.05f : -0.05f);
            config.indicatorTextureScale = Math.max(0.25f, Math.min(3f, Math.round(next * 100f) / 100f));
            fitPending = true;
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (inlineEditor != null) {
            boolean inside = mouseX >= inlineEditor.getX() && mouseX <= inlineEditor.getX() + inlineEditor.getWidth()
                && mouseY >= inlineEditor.getY() && mouseY <= inlineEditor.getY() + inlineEditor.getHeight();
            if (!inside) closeInlineEditor();
        }
        if (super.mouseClicked(mouseX, mouseY, button)) return true;

        int panelRow = panelRowAt(mouseX, mouseY);
        if (panelRow >= 0) {
            playClickSound();
            if (panelRow == 3) {
                config.indicatorTextureEnabled = !config.indicatorTextureEnabled;
                return true;
            }
            if (mouseX >= panelMinusX && mouseX <= panelMinusX + PANEL_BTN_W) {
                adjustPanelRow(panelRow, false);
                return true;
            }
            if (mouseX >= panelPlusX && mouseX <= panelPlusX + PANEL_BTN_W) {
                adjustPanelRow(panelRow, true);
                return true;
            }
            return true;
        }

        if (contextMenuOpen) {
            boolean insideMenu = mouseX >= menuBoxX && mouseX <= menuBoxX + menuBoxW
                && mouseY >= menuBoxY && mouseY <= menuBoxY + menuBoxH;
            if (!insideMenu) {
                contextMenuOpen = false;
                return true;
            }
            int row = menuRowAt(mouseY);
            if (row >= 0 && row < menuRows.size()) {
                MenuRow r = menuRows.get(row);
                playClickSound();
                if (r.step) {
                    if (mouseX >= menuMinusX && mouseX <= menuMinusX + MENU_BTN_W) {
                        r.onMinus.run();
                        return true;
                    }
                    if (mouseX >= menuPlusX && mouseX <= menuPlusX + MENU_BTN_W) {
                        r.onPlus.run();
                        return true;
                    }
                    return true;
                }
                r.onAction.run();
                return true;
            }
            contextMenuOpen = false;
            return true;
        }

        float[] box = boxAt(mouseX, mouseY);
        if (box != null) {
            int index = indexOfChar(charOfBox(box));
            if (button == 0) {
                if (index < 0) return true;
                if (isControlDown()) {
                    if (selectedEntries.contains(index)) {
                        selectedEntries.remove(Integer.valueOf(index));
                    } else {
                        selectedEntries.add(index);
                    }
                } else {
                    selectedEntries.clear();
                    selectedEntries.add(index);
                }
                return true;
            }
            if (button == 1 && index >= 0) {
                if (!selectedEntries.contains(index)) {
                    selectedEntries.clear();
                    selectedEntries.add(index);
                }
                menuX = (int) mouseX;
                menuY = (int) mouseY;
                buildCharMenu(index);
                contextMenuOpen = true;
                return true;
            }
            return true;
        }
        selectedEntries.clear();

        if (button == 1) {
            menuX = (int) mouseX;
            menuY = (int) mouseY;
            buildGlobalMenu();
            contextMenuOpen = true;
            return true;
        }
        return false;
    }

    private void close() {
        if (parent != null) {
            this.minecraft.setScreen(parent);
        } else {
            this.minecraft.setScreen(null);
        }
    }

    @Override
    public void onClose() {
        close();
    }

    @Override
    public void resize(net.minecraft.client.Minecraft minecraft, int width, int height) {
        this.contextMenuOpen = false;
        this.menuRows.clear();
        this.inlineEditor = null;
        super.resize(minecraft, width, height);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
        this.renderBackground(guiGraphics, mouseX, mouseY, delta);
        if (fitPending) {
            fitPending = false;
            if (!manualZoom) fitPreviewZoom();
        }
        float zoomSmooth = 1f - (float) Math.exp(-20f * Math.max(0.001f, delta));
        previewZoom += (previewZoomTarget - previewZoom) * zoomSmooth;
        if (Math.abs(previewZoomTarget - previewZoom) < 0.001f) previewZoom = previewZoomTarget;

        drawPreview(guiGraphics, mouseX, mouseY);

        guiGraphics.drawString(this.font, this.title, 10, 7, 0xFFFFFFFF, false);
        guiGraphics.fill(0, TOP_BAR_HEIGHT, this.width, TOP_BAR_HEIGHT + 1, 0xFF555555);

        drawLeftPanel(guiGraphics, mouseX, mouseY);

        if (inlineEditor != null) {
            int ex = inlineEditor.getX();
            int ey = inlineEditor.getY();
            int ew = inlineEditor.getWidth();
            int eh = inlineEditor.getHeight();
            guiGraphics.fill(ex - 3, ey - 3, ex + ew + 3, ey + eh + 3, 0xE0121212);
            guiGraphics.fill(ex - 3, ey - 3, ex + ew + 3, ey - 2, 0xFFB5F0C6);
            guiGraphics.fill(ex - 3, ey + eh + 2, ex + ew + 3, ey + eh + 3, 0xFFB5F0C6);
            guiGraphics.fill(ex - 3, ey - 3, ex - 2, ey + eh + 3, 0xFFB5F0C6);
            guiGraphics.fill(ex + ew + 2, ey - 3, ex + ew + 3, ey + eh + 3, 0xFFB5F0C6);
        }

        int footerY = this.height - 35;
        guiGraphics.fill(0, footerY - 1, this.width, footerY, 0xFF555555);
        for (GuiEventListener child : this.children()) {
            if (child instanceof net.minecraft.client.gui.components.AbstractWidget widget) {
                widget.render(guiGraphics, mouseX, mouseY, delta);
            }
        }

        if (contextMenuOpen) {
            renderContextMenu(guiGraphics, mouseX, mouseY);
        }
    }

    private void drawPreview(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        float scale = previewTextScale();
        long now = System.currentTimeMillis();
        List<float[]> boxes = new ArrayList<>();
        for (int i = 0; i < PREVIEW_LINES.length; i++) {
            for (float[] b : IndicatorTextureRenderer.drawEditorPreview(guiGraphics, PREVIEW_LINES[i],
                previewCenterX(), previewLineY(i), 0xFFFFFFFF, 1.0f, scale, now)) {
                boxes.add(new float[]{b[0], b[1], b[2], b[3], b[4], i});
            }
        }
        previewBoxes = boxes;

        String zoomText = Math.round(previewZoom * 100) + "%";
        guiGraphics.drawString(this.font, Component.literal(zoomText),
            this.width - 12 - this.font.width(zoomText), this.height - 45, 0xFFA0A0A0, false);

        float[] hover = boxAt(mouseX, mouseY);
        if (hover != null) {
            drawBoxBorder(guiGraphics, hover, 0xFFFFFFFF);
        }
        if (!selectedEntries.isEmpty()) {
            for (int idx : selectedEntries) {
                if (idx < 0 || idx >= entries().size()) continue;
                DamageEngineConfig.CharacterTexture ct = entries().get(idx);
                if (ct == null || ct.character == null || ct.character.isEmpty()) continue;
                char selected = ct.character.charAt(0);
                for (float[] b : previewBoxes) {
                    if (charOfBox(b) == selected) drawBoxBorder(guiGraphics, b, 0xFFB1EAC2);
                }
            }
        }
    }

    private void drawBoxBorder(GuiGraphics g, float[] b, int color) {
        int x = Math.round(b[0]) - 1;
        int y = Math.round(b[1]) - 1;
        int w = Math.round(b[2]) + 2;
        int h = Math.round(b[3]) + 2;
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static class MenuRow {
        final Supplier<String> text;
        final boolean step;
        final Supplier<String> value;
        final Runnable onAction;
        final Runnable onMinus;
        final Runnable onPlus;

        private MenuRow(Supplier<String> text, boolean step, Supplier<String> value,
                        Runnable onAction, Runnable onMinus, Runnable onPlus) {
            this.text = text;
            this.step = step;
            this.value = value;
            this.onAction = onAction;
            this.onMinus = onMinus;
            this.onPlus = onPlus;
        }

        static MenuRow action(Supplier<String> text, Runnable onAction) {
            return new MenuRow(text, false, null, onAction, null, null);
        }

        static MenuRow step(Supplier<String> text, Supplier<String> value, Runnable onMinus, Runnable onPlus) {
            return new MenuRow(text, true, value, null, onMinus, onPlus);
        }
    }
}
