package damage.engine.client.gui;

import damage.engine.DamageEngineConfig;
import damage.engine.hud.DamageHud;
import mitama.configlib.client.gui.ConfigCursors;
import mitama.configlib.client.gui.ResizeHandles;
import mitama.configlib.client.gui.StyledButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;

public class InfoConfigScreen extends Screen {
    private static final int TOP_BAR_HEIGHT = 22;
    private static final int MENU_ROW_H = 12;
    private static final int MENU_PAD = 2;
    private static final int MENU_BTN_W = 12;
    private static final int EDITOR_WIDTH = 200;
    private static final int EDITOR_HEIGHT = 16;
    private static final String[] ANCHORS = {
        "TOP_LEFT", "TOP", "TOP_RIGHT", "LEFT", "CENTER", "RIGHT",
        "BOTTOM_LEFT", "BOTTOM", "BOTTOM_RIGHT"
    };

    private final Screen parent;
    private final DamageEngineConfig config;
    private final DamageHud previewHud = new DamageHud();

    private ElemRef selectedElement = null;
    private ElemRef draggingElement = null;
    private float dragStartOffsetX;
    private float dragStartOffsetY;
    private double dragMouseStartX;
    private double dragMouseStartY;

    private boolean resizing = false;
    private ResizeHandles.Handle resizeHandle = null;
    private float resizeStartWidth;
    private float resizeStartHeight;
    private double resizeMouseStartX;
    private double resizeMouseStartY;
    private boolean backgroundSelected = false;
    private int bgResizeStartWidth;
    private int bgResizeStartHeight;

    private boolean contextMenuOpen = false;
    private long contextMenuOpenNanos = 0L;
    private static final float MENU_POP_MS = 140f;
    private static final float SUBMENU_POP_MS = 160f;
    private static final float ARROW_SPIN_MS = 260f;
    private long subMenuOpenNanos = 0L;
    private int menuX, menuY;
    private final List<MenuRow> menuRows = new ArrayList<>();
    private int menuBoxX, menuBoxY, menuBoxW, menuBoxH;
    private int[] menuRowYs;
    private int menuMinusX, menuPlusX;
    private List<MenuRow> subMenuRows = null;
    private int[] subMenuRowYs = null;
    private int subMenuBoxX, subMenuBoxY, subMenuBoxW, subMenuBoxH;
    private int subMenuOwner = -1;

    private static final int LAYER_WIN_W = 110;
    private static final int LAYER_WIN_HEAD = 14;
    private static final int LAYER_WIN_ROW_H = 12;
    private static final int LAYER_WIN_PAD = 3;
    private int layerWinX = 8;
    private int layerWinY = TOP_BAR_HEIGHT + 8;
    private boolean layerWinDragging = false;
    private double layerWinGrabDX, layerWinGrabDY;
    private int[] layerWinRowYs = new int[0];
    private int layerWinMinusX, layerWinPlusX;
    private final List<LayerField> layerWinFields = new ArrayList<>();

    private EditBox inlineEditor = null;
    private float previewZoom = 1.0f;
    private float previewZoomTarget = 1.0f;

    private final Deque<Runnable> undoStack = new ArrayDeque<>();
    private final Deque<Runnable> redoStack = new ArrayDeque<>();

    public InfoConfigScreen(Screen parent, DamageEngineConfig config) {
        super(Component.translatable("title.damage-engine.info_customize"));
        this.parent = parent;
        this.config = config;
    }

    @Override
    protected void init() {
        this.clearWidgets();
        int footerY = this.height - 35;
        this.addRenderableWidget(new StyledButton(10, footerY + 5, 55, 20,
            Component.literal("-5 血").withColor(0xFFF9867D),
            () -> DamageHud.infoPreviewHealth = Math.max(1f, DamageHud.infoPreviewHealth - 5f)));
        this.addRenderableWidget(new StyledButton(70, footerY + 5, 55, 20,
            Component.literal("+5 血").withColor(0xFFB5F0C6),
            () -> DamageHud.infoPreviewHealth = Math.min(20f, DamageHud.infoPreviewHealth + 5f)));
        this.addRenderableWidget(new StyledButton(this.width - 90, footerY + 5, 80, 20,
            Component.translatable("gui.done").withColor(0xFFB7F3C8), this::close));
        this.addRenderableWidget(new ConfirmResetButton(130, footerY + 5, 55, 20, this::resetInfoLayout));
    }

    private void resetInfoLayout() {
        saveStateForUndo();
        config.infoName = new DamageEngineConfig.InfoElement("TOP_LEFT", 0f, -12f);
        config.infoAvatar = new DamageEngineConfig.InfoElement("TOP_LEFT", -29f, -9f);
        config.infoBar = new DamageEngineConfig.InfoElement("TOP_LEFT", 0f, 0f);
        config.infoHealth = new DamageEngineConfig.InfoElement("BOTTOM_LEFT", 0f, 3f);
        config.infoArmor = new DamageEngineConfig.InfoElement("BOTTOM_LEFT", 46f, 3f);
        config.infoArmorAuto = true;
        config.infoTextElements.clear();
        config.showInfoBackground = true;
        config.infoBackgroundWidth = 0;
        config.infoBackgroundHeight = 0;
        config.infoBackgroundLayer = 0;
        config.infoBarWidth = 80;
        config.infoCustomLayoutEnabled = false;
        selectedElement = null;
        draggingElement = null;
        backgroundSelected = false;
    }

    private static Component anchorText(String anchor) {
        return Component.translatable("option.damage-engine.anchor." + anchor);
    }

    private static Component onOff(boolean v) {
        return Component.translatable(v ? "options.on" : "options.off");
    }

    private DamageEngineConfig.InfoElement elementData(ElemRef r) {
        if (r.builtinOrdinal >= 0) {
            return switch (r.builtinOrdinal) {
                case 0 -> config.infoName;
                case 1 -> config.infoAvatar;
                case 2 -> config.infoBar;
                case 3 -> config.infoHealth;
                case 4 -> config.infoArmor;
                default -> config.infoEntity;
            };
        }
        return config.infoTextElements.get(r.textIndex);
    }

    private boolean isValid(ElemRef r) {
        if (r == null) return false;
        if (r.builtinOrdinal >= 0) return true;
        return r.textIndex >= 0 && r.textIndex < config.infoTextElements.size()
            && config.infoTextElements.get(r.textIndex) != null;
    }

    private void buildElementMenu(ElemRef r) {
        DamageEngineConfig.InfoElement el = elementData(r);
        String anchorLabel = Component.translatable("option.damage-engine.info_anchor").getString();
        String offXLabel = Component.translatable("option.damage-engine.info_offset_x").getString();
        String offYLabel = Component.translatable("option.damage-engine.info_offset_y").getString();
        String widthLabel = Component.translatable("option.damage-engine.info_width").getString();
        String heightLabel = Component.translatable("option.damage-engine.info_height").getString();
        String resetPos = Component.translatable("option.damage-engine.info_reset_pos").getString();
        String resetSize = Component.translatable("option.damage-engine.info_reset_size").getString();
        String deleteLabel = Component.translatable("text.damage-engine.delete_element").getString();
        String exprLabel = Component.translatable("option.damage-engine.info_text_element").getString();
        String colorLabel = Component.translatable("option.damage-engine.info_text_color").getString();
        String pickImageLabel = Component.translatable("text.damage-engine.pick_image").getString();
        String clearImageLabel = Component.translatable("text.damage-engine.clear_image").getString();
        String ringLabel = Component.translatable("option.damage-engine.info_bar_ring").getString();
        String ringRadiusLabel = Component.translatable("option.damage-engine.info_bar_ring_radius").getString();
        String ringInnerLabel = Component.translatable("option.damage-engine.info_bar_ring_inner").getString();
        String entityTypeLabel = Component.translatable("option.damage-engine.info_entity_type").getString();
        String smoothLabel = Component.translatable("option.damage-engine.info_bar_smooth").getString();
        String tailLabel = Component.translatable("option.damage-engine.info_bar_damage_tail").getString();
        String healLabel = Component.translatable("option.damage-engine.info_bar_heal").getString();
        menuRows.clear();
        if (r.builtinOrdinal == 2) {
            menuRows.add(MenuRow.action(() -> pickImageLabel, () -> {
                contextMenuOpen = false;
                AppearanceScreen.pickImageFile("info_bar", ok -> {
                    if (ok) {
                        config.infoBarTexture = "info_bar";
                        config.infoBarTextureEnabled = true;
                        DamageHud.clearInfoBarTextureCache();
                    }
                });
            }));
            menuRows.add(MenuRow.action(() -> clearImageLabel, () -> {
                config.infoBarTexture = "";
                config.infoBarTextureEnabled = false;
                DamageHud.clearInfoBarTextureCache();
            }));
            menuRows.add(MenuRow.action(
                () -> ringLabel + ": " + onOff(config.infoBarRingEnabled).getString(),
                () -> config.infoBarRingEnabled = !config.infoBarRingEnabled));
            menuRows.add(MenuRow.step(
                () -> ringRadiusLabel,
                () -> String.valueOf(Math.round(config.infoBarRingRadius)),
                () -> config.infoBarRingRadius = Math.max(4f, config.infoBarRingRadius - 1f),
                () -> config.infoBarRingRadius = Math.min(80f, config.infoBarRingRadius + 1f)));
            menuRows.add(MenuRow.step(
                () -> ringInnerLabel,
                () -> String.valueOf(Math.round(config.infoBarRingInnerRadius)),
                () -> config.infoBarRingInnerRadius = Math.max(1f, config.infoBarRingInnerRadius - 1f),
                () -> config.infoBarRingInnerRadius = Math.min(60f, config.infoBarRingInnerRadius + 1f)));
            menuRows.add(MenuRow.action(
                () -> smoothLabel + ": " + onOff(config.infoBarSmoothEnabled).getString(),
                () -> config.infoBarSmoothEnabled = !config.infoBarSmoothEnabled));
            menuRows.add(MenuRow.action(
                () -> tailLabel + ": " + onOff(config.infoBarDamageTailEnabled).getString(),
                () -> config.infoBarDamageTailEnabled = !config.infoBarDamageTailEnabled));
            menuRows.add(MenuRow.action(
                () -> healLabel + ": " + onOff(config.infoBarHealEnabled).getString(),
                () -> config.infoBarHealEnabled = !config.infoBarHealEnabled));
        }
        if (r.builtinOrdinal == 5) {
            menuRows.add(MenuRow.action(
                () -> entityTypeLabel + ": " + config.infoEntityType,
                () -> openInlineEditor(2, -1, menuX, menuY)));
        }
        if (r.builtinOrdinal < 0) {
            DamageEngineConfig.TextElement te = (DamageEngineConfig.TextElement) el;
            int idx = r.textIndex;
            menuRows.add(MenuRow.action(
                () -> exprLabel + ": " + te.expression,
                () -> openInlineEditor(0, idx, menuX, menuY)));
            menuRows.add(MenuRow.action(
                () -> colorLabel + ": #" + String.format("%06X", te.color & 0xFFFFFF),
                () -> openInlineEditor(3, idx, menuX, menuY)));
        }
        menuRows.add(MenuRow.action(
            () -> anchorLabel + ": " + anchorText(el.anchor).getString(),
            () -> cycleAnchor(el)));
        menuRows.add(MenuRow.step(
            () -> offXLabel,
            () -> String.valueOf(Math.round(el.offsetX)),
            () -> el.offsetX -= 1f,
            () -> el.offsetX += 1f));
        menuRows.add(MenuRow.step(
            () -> offYLabel,
            () -> String.valueOf(Math.round(el.offsetY)),
            () -> el.offsetY -= 1f,
            () -> el.offsetY += 1f));
        if (r.builtinOrdinal != 2) {
            menuRows.add(MenuRow.step(
                () -> widthLabel,
                () -> String.format("%.1f", el.width),
                () -> el.width = Math.max(0.05f, el.width - 0.1f),
                () -> el.width = Math.min(5f, el.width + 0.1f)));
        }
        menuRows.add(MenuRow.step(
            () -> heightLabel,
            () -> String.format("%.1f", el.height),
            () -> el.height = Math.max(0.05f, el.height - 0.1f),
            () -> el.height = Math.min(5f, el.height + 0.1f)));
        menuRows.add(MenuRow.action(() -> resetPos, () -> { el.offsetX = 0f; el.offsetY = 0f; }));
        menuRows.add(MenuRow.action(() -> resetSize, () -> { el.width = 1f; el.height = 1f; }));
        menuRows.add(MenuRow.action(() -> deleteLabel, () -> deleteElement(r)));
    }

    private void deleteElement(ElemRef r) {
        if (r.builtinOrdinal >= 0) {
            elementData(r).enabled = false;
        } else {
            config.infoTextElements.remove(r.textIndex);
        }
        selectedElement = null;
        draggingElement = null;
        contextMenuOpen = false;
    }

    private void buildBackgroundMenu() {
        String bgLabel = Component.translatable("option.damage-engine.info_background").getString();
        String bgWLabel = Component.translatable("option.damage-engine.info_background_width").getString();
        String bgHLabel = Component.translatable("option.damage-engine.info_background_height").getString();
        String resetBg = Component.translatable("text.damage-engine.reset_background").getString();
        String addLabel = Component.translatable("text.damage-engine.add_element").getString();

        menuRows.clear();
        menuRows.add(MenuRow.action(
            () -> bgLabel + ": " + onOff(config.showInfoBackground).getString(),
            () -> config.showInfoBackground = !config.showInfoBackground));
        menuRows.add(MenuRow.step(
            () -> bgWLabel,
            () -> String.valueOf(backgroundWidthValue()),
            () -> config.infoBackgroundWidth = Math.max(0, backgroundWidthValue() - 5),
            () -> config.infoBackgroundWidth = backgroundWidthValue() + 5));
        menuRows.add(MenuRow.step(
            () -> bgHLabel,
            () -> String.valueOf(backgroundHeightValue()),
            () -> config.infoBackgroundHeight = Math.max(0, backgroundHeightValue() - 5),
            () -> config.infoBackgroundHeight = backgroundHeightValue() + 5));
        menuRows.add(MenuRow.action(() -> resetBg, () -> {
            config.infoBackgroundWidth = 0;
            config.infoBackgroundHeight = 0;
            config.infoBackgroundLayer = 0;
        }));
        menuRows.add(MenuRow.submenu(() -> addLabel, this::addMenuRows));
    }

    private int backgroundWidthValue() {
        if (config.infoBackgroundWidth > 0) return config.infoBackgroundWidth;
        float[] b = DamageHud.getLastInfoBounds();
        return b != null && b[2] > 0 ? Math.max(1, Math.round(b[2]) - 4) : 0;
    }

    private int backgroundHeightValue() {
        if (config.infoBackgroundHeight > 0) return config.infoBackgroundHeight;
        float[] b = DamageHud.getLastInfoBounds();
        return b != null && b[3] > 0 ? Math.max(1, Math.round(b[3]) - 4) : 30;
    }

    private List<MenuRow> addMenuRows() {
        String name = Component.translatable("option.damage-engine.info_name").getString();
        String avatar = Component.translatable("option.damage-engine.info_avatar").getString();
        String bar = Component.translatable("option.damage-engine.info_bar").getString();
        String health = Component.translatable("option.damage-engine.info_health").getString();
        String armor = Component.translatable("option.damage-engine.info_armor").getString();
        String entity = Component.translatable("option.damage-engine.info_entity").getString();
        String textEl = Component.translatable("option.damage-engine.info_text_element").getString();
        List<MenuRow> rows = new ArrayList<>();
        if (!config.infoName.enabled) rows.add(MenuRow.action(() -> name, () -> config.infoName.enabled = true));
        if (!config.infoAvatar.enabled) rows.add(MenuRow.action(() -> avatar, () -> config.infoAvatar.enabled = true));
        if (!config.infoBar.enabled) rows.add(MenuRow.action(() -> bar, () -> config.infoBar.enabled = true));
        if (!config.infoHealth.enabled) rows.add(MenuRow.action(() -> health, () -> config.infoHealth.enabled = true));
        if (!config.infoArmor.enabled) rows.add(MenuRow.action(() -> armor, () -> config.infoArmor.enabled = true));
        if (!config.infoEntity.enabled) rows.add(MenuRow.action(() -> entity, () -> config.infoEntity.enabled = true));
        rows.add(MenuRow.action(() -> textEl, () -> config.infoTextElements.add(new DamageEngineConfig.TextElement("{health}"))));
        return rows;
    }

    private void openInlineEditor(int kind, int textIndex, int atX, int atY) {
        closeInlineEditor();
        String initial;
        if (kind == 0) {
            initial = config.infoTextElements.get(textIndex).expression;
        } else if (kind == 2) {
            initial = config.infoEntityType;
        } else if (kind == 3) {
            initial = String.format("%06X", config.infoTextElements.get(textIndex).color & 0xFFFFFF);
        } else {
            initial = config.infoBarTexture;
        }
        int x = Math.min(atX, this.width - EDITOR_WIDTH - 8);
        int y = Math.min(atY, this.height - EDITOR_HEIGHT - 8);
        EditBox box = new EditBox(this.font, x, y, EDITOR_WIDTH, EDITOR_HEIGHT, Component.empty());
        box.setMaxLength(256);
        box.setValue(initial == null ? "" : initial);
        box.setResponder(s -> {
            if (kind == 0 && textIndex >= 0 && textIndex < config.infoTextElements.size()) {
                DamageEngineConfig.TextElement te = config.infoTextElements.get(textIndex);
                if (te != null) te.expression = s;
            } else if (kind == 1) {
                config.infoBarTexture = s;
            } else if (kind == 2) {
                config.infoEntityType = s;
            } else if (kind == 3 && textIndex >= 0 && textIndex < config.infoTextElements.size()) {
                String hex = s.trim();
                if (hex.startsWith("#")) hex = hex.substring(1);
                if (hex.matches("[0-9a-fA-F]{6}")) {
                    config.infoTextElements.get(textIndex).color = Integer.parseInt(hex, 16);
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
    }

    private void cycleAnchor(DamageEngineConfig.InfoElement el) {
        int cur = 0;
        for (int i = 0; i < ANCHORS.length; i++) {
            if (ANCHORS[i].equals(el.anchor)) { cur = i; break; }
        }
        String next = ANCHORS[(cur + 1) % ANCHORS.length];
        float bw = barW();
        float bx = -bw / 2f;
        float by = -3f;
        float bh = 5f;
        float[] oldAp = anchorPoint(el.anchor, bx, by, bw, bh);
        float[] newAp = anchorPoint(next, bx, by, bw, bh);
        el.offsetX += oldAp[0] - newAp[0];
        el.offsetY += oldAp[1] - newAp[1];
        el.anchor = next;
    }

    private void saveStateForUndo() {
        final InfoSnapshot snapshot = InfoSnapshot.capture(config);
        undoStack.push(() -> restoreState(snapshot));
        redoStack.clear();
    }

    private void restoreState(InfoSnapshot toRestore) {
        final InfoSnapshot current = InfoSnapshot.capture(config);
        redoStack.push(() -> restoreState(current));
        toRestore.apply(config);
        selectedElement = null;
        draggingElement = null;
    }

    private void undo() {
        if (undoStack.isEmpty()) return;
        undoStack.pop().run();
    }

    private void redo() {
        if (redoStack.isEmpty()) return;
        redoStack.pop().run();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (inlineEditor != null && this.getFocused() == inlineEditor) {
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER
                || event.key() == GLFW.GLFW_KEY_ESCAPE) {
                closeInlineEditor();
                return true;
            }
            return super.keyPressed(event);
        }
        if (super.keyPressed(event)) return true;
        if (event.key() == GLFW.GLFW_KEY_Z && (event.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) {
            undo();
            return true;
        }
        if (event.key() == GLFW.GLFW_KEY_Y && (event.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) {
            redo();
            return true;
        }
        return false;
    }

    private int menuRowAt(double my) {
        if (menuRowYs == null) return -1;
        for (int i = 0; i < menuRowYs.length; i++) {
            if (my >= menuRowYs[i] && my < menuRowYs[i] + MENU_ROW_H) return i;
        }
        return -1;
    }

    private void renderContextMenu(GuiGraphicsExtractor g, int mx, int my) {
        if (menuRows.isEmpty()) return;
        int w = 0;
        for (MenuRow r : menuRows) {
            int tw = this.font.width(r.text.get());
            if (r.step) tw += this.font.width(": " + r.value.get()) + 36;
            if (r.subMenu != null) tw += 4 + this.font.width(">");
            w = Math.max(w, tw);
        }
        w += MENU_PAD * 2;
        int h = menuRows.size() * MENU_ROW_H + 2;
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

        float pop = Math.min(1f, Math.max(0f, (System.nanoTime() - contextMenuOpenNanos) / (MENU_POP_MS * 1000000f)));
        pop = 1f - (1f - pop) * (1f - pop);
        g.pose().pushMatrix();
        g.pose().translate(0f, (1f - pop) * 5f);
        g.fill(x, y, x + w, y + h, 0x99121212);
        g.fill(x, y, x + w, y + 1, 0xFF555555);
        g.fill(x, y + h - 1, x + w, y + h, 0xFF555555);
        g.fill(x, y, x + 1, y + h, 0xFF555555);
        g.fill(x + w - 1, y, x + w, y + h, 0xFF555555);

        menuPlusX = x + w - MENU_PAD - MENU_BTN_W;
        menuMinusX = menuPlusX - 2 - MENU_BTN_W;
        menuRowYs = new int[menuRows.size()];
        subMenuRows = null;
        subMenuRowYs = null;
        int newOwner = -1;
        for (int i = 0; i < menuRows.size(); i++) {
            MenuRow r = menuRows.get(i);
            int ry = y + 1 + i * MENU_ROW_H;
            menuRowYs[i] = ry;
            boolean hov = mx >= x && mx <= x + w && my >= ry && my < ry + MENU_ROW_H;
            if (r.subMenu != null && (hov || subMenuOwner == i)) {
                List<MenuRow> items = r.subMenu.get();
                int sw = 0;
                for (MenuRow sr : items) sw = Math.max(sw, this.font.width(sr.text.get()));
                sw += MENU_PAD * 2 + 8;
                int sh = items.size() * MENU_ROW_H + 2;
                int sx = x + w;
                if (sx + sw > this.width) sx = x - sw;
                if (sx < 0) sx = 0;
                int sy = ry - 1;
                if (sy + sh > this.height) sy = this.height - sh;
                if (sy < 0) sy = 0;
                if (subMenuOwner != i) subMenuOpenNanos = System.nanoTime();
                float subIn = Math.min(1f, Math.max(0f, (System.nanoTime() - subMenuOpenNanos) / (SUBMENU_POP_MS * 1000000f)));
                subIn = 1f - (1f - subIn) * (1f - subIn);
                float slide = (1f - subIn) * (sx >= x ? -6f : 6f);
                boolean inSub = mx >= sx && mx <= sx + sw && my >= sy && my <= sy + sh;
                if (hov || inSub) {
                    newOwner = i;
                    subMenuBoxX = sx;
                    subMenuBoxY = sy;
                    subMenuBoxW = sw;
                    subMenuBoxH = sh;
                    subMenuRows = items;
                    subMenuRowYs = new int[items.size()];
                    g.pose().pushMatrix();
                    g.pose().translate(slide, 0f);
                    g.fill(sx, sy, sx + sw, sy + sh, 0x99121212);
                    g.fill(sx, sy, sx + sw, sy + 1, 0xFF555555);
                    g.fill(sx, sy + sh - 1, sx + sw, sy + sh, 0xFF555555);
                    g.fill(sx, sy, sx + 1, sy + sh, 0xFF555555);
                    g.fill(sx + sw - 1, sy, sx + sw, sy + sh, 0xFF555555);
                    for (int j = 0; j < items.size(); j++) {
                        int sry = sy + 1 + j * MENU_ROW_H;
                        subMenuRowYs[j] = sry;
                        boolean sHov = mx >= sx && mx <= sx + sw && my >= sry && my < sry + MENU_ROW_H;
                        if (sHov) g.fill(sx + 1, sry, sx + sw - 1, sry + MENU_ROW_H, 0x30FFFFFF);
                        g.text(this.font, items.get(j).text.get(), sx + MENU_PAD, sry + 2, sHov ? 0xFFB5F0C6 : 0xFFFFFFFF, false);
                    }
                    g.pose().popMatrix();
                    hov = hov || inSub;
                }
            }
            if (hov) g.fill(x + 1, ry, x + w - 1, ry + MENU_ROW_H, 0x30FFFFFF);
            if (r.subMenu != null) {
                int aw = this.font.width(">");
                float spin = newOwner == i
                    ? Math.min(1f, Math.max(0f, (System.nanoTime() - subMenuOpenNanos) / (ARROW_SPIN_MS * 1000000f)))
                    : 0f;
                int acx = x + w - MENU_PAD - aw + aw / 2;
                int acy = ry + 2 + this.font.lineHeight / 2;
                g.pose().pushMatrix();
                g.pose().translate(acx, acy);
                g.pose().rotate(spin * (float) (Math.PI * 2));
                g.text(this.font, ">", -aw / 2, -this.font.lineHeight / 2, hov ? 0xFFB5F0C6 : 0xFFFFFFFF, false);
                g.pose().popMatrix();
            }
            if (r.step) {
                g.text(this.font, r.text.get() + ": " + r.value.get(), x + MENU_PAD, ry + 2, 0xFFFFFFFF, false);
                boolean minusHov = mx >= menuMinusX && mx <= menuMinusX + MENU_BTN_W && my >= ry + 1 && my <= ry + 11;
                boolean plusHov = mx >= menuPlusX && mx <= menuPlusX + MENU_BTN_W && my >= ry + 1 && my <= ry + 11;
                drawMenuBtn(g, menuMinusX, ry + 1, "-", minusHov);
                drawMenuBtn(g, menuPlusX, ry + 1, "+", plusHov);
            } else {
                g.text(this.font, r.text.get(), x + MENU_PAD, ry + 2, hov ? 0xFFB5F0C6 : 0xFFFFFFFF, false);
            }
        }
        subMenuOwner = newOwner;
        g.pose().popMatrix();
    }

    private void drawMenuBtn(GuiGraphicsExtractor g, int bx, int by, String s, boolean hov) {
        int color = hov ? 0xFFB5F0C6 : 0xFFFFFFFF;
        g.text(this.font, s, bx + (MENU_BTN_W - this.font.width(s)) / 2, by + 1, color, false);
    }

    /** 悬浮层级窗口中的一行：当前显示的启用元素/背景。 */
    private static class LayerField {
        final String label;
        final java.util.function.IntSupplier getter;
        final java.util.function.IntConsumer setter;

        LayerField(String label, java.util.function.IntSupplier getter, java.util.function.IntConsumer setter) {
            this.label = label;
            this.getter = getter;
            this.setter = setter;
        }
    }

    private List<LayerField> layerFields() {
        List<LayerField> list = new ArrayList<>();
        if (config.showInfoBackground) {
            list.add(new LayerField(Component.translatable("option.damage-engine.info_background").getString(),
                () -> config.infoBackgroundLayer, v -> config.infoBackgroundLayer = v));
        }
        if (config.infoName.enabled) {
            list.add(new LayerField(Component.translatable("option.damage-engine.info_name").getString(),
                () -> config.infoName.layer, v -> config.infoName.layer = v));
        }
        if (config.infoAvatar.enabled) {
            list.add(new LayerField(Component.translatable("option.damage-engine.info_avatar").getString(),
                () -> config.infoAvatar.layer, v -> config.infoAvatar.layer = v));
        }
        if (config.infoBar.enabled) {
            list.add(new LayerField(Component.translatable("option.damage-engine.info_bar").getString(),
                () -> config.infoBar.layer, v -> config.infoBar.layer = v));
        }
        if (config.infoHealth.enabled) {
            list.add(new LayerField(Component.translatable("option.damage-engine.info_health").getString(),
                () -> config.infoHealth.layer, v -> config.infoHealth.layer = v));
        }
        if (config.infoArmor.enabled) {
            list.add(new LayerField(Component.translatable("option.damage-engine.info_armor").getString(),
                () -> config.infoArmor.layer, v -> config.infoArmor.layer = v));
        }
        if (config.infoEntity.enabled) {
            list.add(new LayerField(Component.translatable("option.damage-engine.info_entity").getString(),
                () -> config.infoEntity.layer, v -> config.infoEntity.layer = v));
        }
        String textLabel = Component.translatable("option.damage-engine.info_text_element").getString();
        for (int i = 0; i < config.infoTextElements.size(); i++) {
            final int idx = i;
            if (config.infoTextElements.get(i) == null) continue;
            list.add(new LayerField(textLabel + " " + (i + 1),
                () -> config.infoTextElements.get(idx).layer,
                v -> config.infoTextElements.get(idx).layer = v));
        }
        return list;
    }

    private int layerWinHeight() {
        return LAYER_WIN_HEAD + layerWinRowYs.length * LAYER_WIN_ROW_H + LAYER_WIN_PAD;
    }

    private void renderLayerWindow(GuiGraphicsExtractor g, int mx, int my) {
        layerWinFields.clear();
        layerWinFields.addAll(layerFields());
        int rows = layerWinFields.size();
        int h = LAYER_WIN_HEAD + rows * LAYER_WIN_ROW_H + LAYER_WIN_PAD;
        layerWinX = Math.max(0, Math.min(layerWinX, Math.max(0, this.width - LAYER_WIN_W)));
        layerWinY = Math.max(0, Math.min(layerWinY, Math.max(0, this.height - h)));
        g.fill(layerWinX, layerWinY, layerWinX + LAYER_WIN_W, layerWinY + h, 0xE0121212);
        g.fill(layerWinX, layerWinY, layerWinX + LAYER_WIN_W, layerWinY + 1, 0xFF555555);
        g.fill(layerWinX, layerWinY + h - 1, layerWinX + LAYER_WIN_W, layerWinY + h, 0xFF555555);
        g.fill(layerWinX, layerWinY, layerWinX + 1, layerWinY + h, 0xFF555555);
        g.fill(layerWinX + LAYER_WIN_W - 1, layerWinY, layerWinX + LAYER_WIN_W, layerWinY + h, 0xFF555555);

        boolean headHov = mx >= layerWinX && mx <= layerWinX + LAYER_WIN_W
            && my >= layerWinY && my < layerWinY + LAYER_WIN_HEAD;
        if (headHov || layerWinDragging) {
            g.fill(layerWinX + 1, layerWinY + 1, layerWinX + LAYER_WIN_W - 1, layerWinY + LAYER_WIN_HEAD, 0x30FFFFFF);
        }
        g.text(this.font, Component.translatable("option.damage-engine.info_layer"),
            layerWinX + LAYER_WIN_PAD, layerWinY + 3, 0xFF9E9E9E, false);

        layerWinPlusX = layerWinX + LAYER_WIN_W - LAYER_WIN_PAD - MENU_BTN_W;
        layerWinMinusX = layerWinPlusX - 2 - MENU_BTN_W;
        layerWinRowYs = new int[rows];
        for (int i = 0; i < rows; i++) {
            LayerField f = layerWinFields.get(i);
            int ry = layerWinY + LAYER_WIN_HEAD + i * LAYER_WIN_ROW_H;
            layerWinRowYs[i] = ry;
            boolean hov = mx >= layerWinX && mx <= layerWinX + LAYER_WIN_W && my >= ry && my < ry + LAYER_WIN_ROW_H;
            if (hov) g.fill(layerWinX + 1, ry, layerWinX + LAYER_WIN_W - 1, ry + LAYER_WIN_ROW_H, 0x30FFFFFF);
            g.text(this.font, f.label + ": " + f.getter.getAsInt(),
                layerWinX + LAYER_WIN_PAD, ry + 2, 0xFFFFFFFF, false);
            boolean minusHov = mx >= layerWinMinusX && mx <= layerWinMinusX + MENU_BTN_W && my >= ry + 1 && my <= ry + 11;
            boolean plusHov = mx >= layerWinPlusX && mx <= layerWinPlusX + MENU_BTN_W && my >= ry + 1 && my <= ry + 11;
            drawMenuBtn(g, layerWinMinusX, ry + 1, "-", minusHov);
            drawMenuBtn(g, layerWinPlusX, ry + 1, "+", plusHov);
        }
    }

    private boolean clickLayerWindow(MouseButtonEvent event) {
        double mx = event.x(), my = event.y();
        if (mx < layerWinX || mx > layerWinX + LAYER_WIN_W) return false;
        if (my < layerWinY || my > layerWinY + layerWinHeight()) return false;
        if (event.button() == 0) {
            if (my < layerWinY + LAYER_WIN_HEAD) {
                layerWinDragging = true;
                layerWinGrabDX = mx - layerWinX;
                layerWinGrabDY = my - layerWinY;
                return true;
            }
            for (int i = 0; i < layerWinRowYs.length; i++) {
                int ry = layerWinRowYs[i];
                if (my >= ry && my < ry + LAYER_WIN_ROW_H && i < layerWinFields.size()) {
                    LayerField f = layerWinFields.get(i);
                    if (mx >= layerWinMinusX && mx < layerWinMinusX + MENU_BTN_W) {
                        f.setter.accept(Math.max(-10, f.getter.getAsInt() - 1));
                    } else if (mx >= layerWinPlusX && mx < layerWinPlusX + MENU_BTN_W) {
                        f.setter.accept(Math.min(10, f.getter.getAsInt() + 1));
                    }
                    return true;
                }
            }
        }
        return true;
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

    private int barW() {
        return Math.max(20, config.infoBarWidth);
    }

    private int[] previewCenter() {
        int top = TOP_BAR_HEIGHT + 4;
        int bottom = this.height - 35;
        return new int[]{this.width / 2, (top + bottom) / 2};
    }

    private float[] elementGripScreen(ElemRef r) {
        int bw = barW();
        float bx = -bw / 2f;
        float by = -3f;
        float bh = 5f;
        DamageEngineConfig.InfoElement el = elementData(r);
        float[] ap = anchorPoint(el.anchor, bx, by, bw, bh);
        float lx = ap[0] + el.offsetX;
        float ly = ap[1] + el.offsetY;
        int[] pc = previewCenter();
        return new float[]{pc[0] + lx * previewZoom, pc[1] + ly * previewZoom};
    }

    private float[] naturalSize(ElemRef r) {
        float[] base;
        if (r.builtinOrdinal >= 0) {
            base = switch (r.builtinOrdinal) {
                case 0 -> new float[]{this.font.width("Player"), this.font.lineHeight};
                case 1 -> new float[]{24, 24};
                case 2 -> config.infoBarRingEnabled
                    ? new float[]{config.infoBarRingRadius * 2f, config.infoBarRingRadius * 2f}
                    : new float[]{barW(), 5};
                case 3 -> new float[]{9 + 10 + this.font.width("20/20"), 9};
                case 4 -> new float[]{9 + 10 + this.font.width("0"), 9};
                default -> new float[]{24, 24};
            };
        } else {
            DamageEngineConfig.TextElement te = (DamageEngineConfig.TextElement) elementData(r);
            base = new float[]{this.font.width(DamageHud.previewText(te.expression, this.minecraft)), this.font.lineHeight};
        }
        return new float[]{base[0] * previewZoom, base[1] * previewZoom};
    }

    private float[] elementScreenRect(ElemRef r) {
        float[] g = elementGripScreen(r);
        DamageEngineConfig.InfoElement el = elementData(r);
        float[] n = naturalSize(r);
        return new float[]{g[0], g[1], n[0] * el.width, n[1] * el.height};
    }

    private ResizeHandles.Rect rectOf(ElemRef r) {
        float[] rect = elementScreenRect(r);
        return new ResizeHandles.Rect(rect[0], rect[1], rect[2], rect[3]);
    }

    private float[] backgroundScreenRect() {
        float[] b = DamageHud.getLastInfoBounds();
        if (b == null || b[2] <= 0 || b[3] <= 0) return null;
        int[] pc = previewCenter();
        return new float[]{pc[0] + b[0] * previewZoom, pc[1] + b[1] * previewZoom,
            b[2] * previewZoom, b[3] * previewZoom};
    }

    private ResizeHandles.Rect backgroundRect(float[] bg) {
        return new ResizeHandles.Rect(bg[0], bg[1], bg[2], bg[3]);
    }

    private ElemRef hitTestElement(double mx, double my) {
        for (ElemRef r : allElements()) {
            float[] rect = elementScreenRect(r);
            if (mx >= rect[0] && mx <= rect[0] + rect[2] && my >= rect[1] && my <= rect[1] + rect[3]) {
                return r;
            }
        }
        return null;
    }

    private List<ElemRef> allElements() {
        List<ElemRef> list = new ArrayList<>();
        if (config.infoName.enabled) list.add(new ElemRef(0, -1));
        if (config.infoAvatar.enabled) list.add(new ElemRef(1, -1));
        if (config.infoBar.enabled) list.add(new ElemRef(2, -1));
        if (config.infoHealth.enabled) list.add(new ElemRef(3, -1));
        if (config.infoArmor.enabled) list.add(new ElemRef(4, -1));
        if (config.infoEntity.enabled) list.add(new ElemRef(5, -1));
        for (int i = 0; i < config.infoTextElements.size(); i++) {
            if (config.infoTextElements.get(i) != null && config.infoTextElements.get(i).enabled) {
                list.add(new ElemRef(-1, i));
            }
        }
        return list;
    }

    private boolean sameElement(ElemRef a, ElemRef b) {
        if (a == null || b == null) return false;
        return a.builtinOrdinal == b.builtinOrdinal && a.textIndex == b.textIndex;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean bl) {
        if (clickLayerWindow(event)) return true;
        if (inlineEditor != null) {
            boolean inside = event.x() >= inlineEditor.getX() && event.x() <= inlineEditor.getX() + inlineEditor.getWidth()
                && event.y() >= inlineEditor.getY() && event.y() <= inlineEditor.getY() + inlineEditor.getHeight();
            if (!inside) closeInlineEditor();
        }
        if (super.mouseClicked(event, bl)) return true;
        if (contextMenuOpen) {
            boolean insideMenu = event.x() >= menuBoxX && event.x() <= menuBoxX + menuBoxW
                && event.y() >= menuBoxY && event.y() <= menuBoxY + menuBoxH;
            boolean insideSub = subMenuRows != null && event.x() >= subMenuBoxX && event.x() <= subMenuBoxX + subMenuBoxW
                && event.y() >= subMenuBoxY && event.y() <= subMenuBoxY + subMenuBoxH;
            if (!insideMenu && !insideSub) {
                contextMenuOpen = false;
                subMenuRows = null;
                subMenuOwner = -1;
                return true;
            }
            if (insideSub) {
                int srow = -1;
                if (subMenuRowYs != null) {
                    for (int i = 0; i < subMenuRowYs.length; i++) {
                        if (event.y() >= subMenuRowYs[i] && event.y() < subMenuRowYs[i] + MENU_ROW_H) { srow = i; break; }
                    }
                }
                if (srow >= 0 && srow < subMenuRows.size()) {
                    MenuRow sr = subMenuRows.get(srow);
                    playClickSound();
                    config.infoCustomLayoutEnabled = true;
                    if (sr.onAction != null) sr.onAction.run();
                    // 子菜单项由 addMenuRows() 按当前配置动态生成，加入元素后要重新取一次列表
                    subMenuRows = null;
                    subMenuRowYs = null;
                }
                return true;
            }
            int row = menuRowAt(event.y());
            if (row >= 0 && row < menuRows.size()) {
                MenuRow r = menuRows.get(row);
                playClickSound();
                config.infoCustomLayoutEnabled = true;
                if (r.subMenu != null) return true;
                if (r.step) {
                    if (event.x() >= menuMinusX && event.x() <= menuMinusX + MENU_BTN_W) {
                        r.onMinus.run();
                        return true;
                    }
                    if (event.x() >= menuPlusX && event.x() <= menuPlusX + MENU_BTN_W) {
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
        if (event.button() == 0) {
            if (selectedElement != null && isValid(selectedElement) && elementData(selectedElement).enabled) {
                ResizeHandles.Handle h = ResizeHandles.hitTest(rectOf(selectedElement), event.x(), event.y());
                if (h != null) {
                    saveStateForUndo();
                    resizing = true;
                    resizeHandle = h;
                    DamageEngineConfig.InfoElement el = elementData(selectedElement);
                    resizeStartWidth = el.width;
                    resizeStartHeight = el.height;
                    resizeMouseStartX = event.x();
                    resizeMouseStartY = event.y();
                    return true;
                }
            }
            if (backgroundSelected) {
                float[] bg = backgroundScreenRect();
                ResizeHandles.Handle bgHandle = bg == null ? null : ResizeHandles.hitTest(backgroundRect(bg), event.x(), event.y());
                if (bgHandle != null) {
                    saveStateForUndo();
                    resizing = true;
                    resizeHandle = bgHandle;
                    bgResizeStartWidth = backgroundWidthValue();
                    bgResizeStartHeight = backgroundHeightValue();
                    resizeMouseStartX = event.x();
                    resizeMouseStartY = event.y();
                    return true;
                }
            }
            ElemRef hit = hitTestElement(event.x(), event.y());
            if (hit != null) {
                selectedElement = hit;
                backgroundSelected = false;
                saveStateForUndo();
                draggingElement = hit;
                DamageEngineConfig.InfoElement el = elementData(hit);
                if (hit.builtinOrdinal == 4 && config.infoArmorAuto) {
                    el.offsetX = DamageHud.lastAutoArmorOffsetX;
                    el.offsetY = DamageHud.lastAutoArmorOffsetY;
                    config.infoArmorAuto = false;
                }
                dragStartOffsetX = el.offsetX;
                dragStartOffsetY = el.offsetY;
                dragMouseStartX = event.x();
                dragMouseStartY = event.y();
                return true;
            }
            float[] bg = backgroundScreenRect();
            if (config.showInfoBackground && bg != null && event.x() >= bg[0] && event.x() <= bg[0] + bg[2]
                && event.y() >= bg[1] && event.y() <= bg[1] + bg[3]) {
                selectedElement = null;
                backgroundSelected = true;
                return true;
            }
            selectedElement = null;
            backgroundSelected = false;
            return true;
        } else if (event.button() == 1) {
            ElemRef hit = hitTestElement(event.x(), event.y());
            if (hit != null) {
                backgroundSelected = false;
                saveStateForUndo();
                buildElementMenu(hit);
                menuX = (int) event.x();
                menuY = (int) event.y();
                contextMenuOpen = true;
                contextMenuOpenNanos = System.nanoTime();
                return true;
            }
            float[] bg = backgroundScreenRect();
            if (bg != null && event.x() >= bg[0] && event.x() <= bg[0] + bg[2]
                && event.y() >= bg[1] && event.y() <= bg[1] + bg[3]) {
                selectedElement = null;
                backgroundSelected = true;
                saveStateForUndo();
                buildBackgroundMenu();
                menuX = (int) event.x();
                menuY = (int) event.y();
                contextMenuOpen = true;
                contextMenuOpenNanos = System.nanoTime();
                return true;
            }
            saveStateForUndo();
            selectedElement = null;
            backgroundSelected = true;
            buildBackgroundMenu();
            menuX = (int) event.x();
            menuY = (int) event.y();
            contextMenuOpen = true;
            contextMenuOpenNanos = System.nanoTime();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (layerWinDragging) {
            layerWinX = Math.max(0, Math.min((int)(event.x() - layerWinGrabDX), Math.max(0, this.width - LAYER_WIN_W)));
            layerWinY = Math.max(0, Math.min((int)(event.y() - layerWinGrabDY), Math.max(0, this.height - layerWinHeight())));
            return true;
        }
        if (resizing && backgroundSelected && resizeHandle != null) {
            float zoom = Math.max(0.05f, previewZoom);
            float dx = (float)((event.x() - resizeMouseStartX) / zoom);
            float dy = (float)((event.y() - resizeMouseStartY) / zoom);
            boolean left = resizeHandle == ResizeHandles.Handle.TOP_LEFT
                || resizeHandle == ResizeHandles.Handle.LEFT
                || resizeHandle == ResizeHandles.Handle.BOTTOM_LEFT;
            boolean right = resizeHandle == ResizeHandles.Handle.TOP_RIGHT
                || resizeHandle == ResizeHandles.Handle.RIGHT
                || resizeHandle == ResizeHandles.Handle.BOTTOM_RIGHT;
            boolean top = resizeHandle == ResizeHandles.Handle.TOP_LEFT
                || resizeHandle == ResizeHandles.Handle.TOP
                || resizeHandle == ResizeHandles.Handle.TOP_RIGHT;
            boolean bottom = resizeHandle == ResizeHandles.Handle.BOTTOM_LEFT
                || resizeHandle == ResizeHandles.Handle.BOTTOM
                || resizeHandle == ResizeHandles.Handle.BOTTOM_RIGHT;
            int w = bgResizeStartWidth;
            int h = bgResizeStartHeight;
            // 背景以中心为锚点缩放，边缘位移是宽度变化量的一半
            if (right) w = Math.round(bgResizeStartWidth + dx * 2f);
            if (left) w = Math.round(bgResizeStartWidth - dx * 2f);
            if (bottom) h = Math.round(bgResizeStartHeight + dy * 2f);
            if (top) h = Math.round(bgResizeStartHeight - dy * 2f);
            config.infoBackgroundWidth = Math.max(4, Math.min(4000, w));
            config.infoBackgroundHeight = Math.max(4, Math.min(4000, h));
            config.infoCustomLayoutEnabled = true;
            return true;
        }
        if (resizing && selectedElement != null && isValid(selectedElement) && resizeHandle != null) {
            DamageEngineConfig.InfoElement el = elementData(selectedElement);
            float[] natural = naturalSize(selectedElement);
            float nw = Math.max(1f, natural[0]);
            float nh = Math.max(1f, natural[1]);
            float dx = (float)(event.x() - resizeMouseStartX);
            float dy = (float)(event.y() - resizeMouseStartY);
            boolean left = resizeHandle == ResizeHandles.Handle.TOP_LEFT
                || resizeHandle == ResizeHandles.Handle.LEFT
                || resizeHandle == ResizeHandles.Handle.BOTTOM_LEFT;
            boolean right = resizeHandle == ResizeHandles.Handle.TOP_RIGHT
                || resizeHandle == ResizeHandles.Handle.RIGHT
                || resizeHandle == ResizeHandles.Handle.BOTTOM_RIGHT;
            boolean top = resizeHandle == ResizeHandles.Handle.TOP_LEFT
                || resizeHandle == ResizeHandles.Handle.TOP
                || resizeHandle == ResizeHandles.Handle.TOP_RIGHT;
            boolean bottom = resizeHandle == ResizeHandles.Handle.BOTTOM_LEFT
                || resizeHandle == ResizeHandles.Handle.BOTTOM
                || resizeHandle == ResizeHandles.Handle.BOTTOM_RIGHT;
            float w = resizeStartWidth;
            float h = resizeStartHeight;
            if (right) w = resizeStartWidth + dx / nw;
            if (left) w = resizeStartWidth - dx / nw;
            if (bottom) h = resizeStartHeight + dy / nh;
            if (top) h = resizeStartHeight - dy / nh;
            el.width = Math.max(0.05f, Math.min(5f, w));
            el.height = Math.max(0.05f, Math.min(5f, h));
            config.infoCustomLayoutEnabled = true;
            return true;
        }
        if (draggingElement != null && isValid(draggingElement)) {
            DamageEngineConfig.InfoElement el = elementData(draggingElement);
            float zoom = Math.max(0.05f, previewZoom);
            el.offsetX = dragStartOffsetX + (float)((event.x() - dragMouseStartX) / zoom);
            el.offsetY = dragStartOffsetY + (float)((event.y() - dragMouseStartY) / zoom);
            config.infoCustomLayoutEnabled = true;
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (isControlDown()) {
            previewZoomTarget = Math.max(0.25f, Math.min(3.0f, previewZoomTarget + (float) scrollY * 0.1f));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private boolean isControlDown() {
        try {
            com.mojang.blaze3d.platform.Window window = Minecraft.getInstance().getWindow();
            return com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_CONTROL)
                || com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_CONTROL);
        } catch (Exception ignored) {
            return false;
        }
    }

    private void playClickSound() {
        try {
            this.minecraft.getSoundManager().play(
                net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 1.0F));
        } catch (Exception ignored) {
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (layerWinDragging) {
            layerWinDragging = false;
            return true;
        }
        if (draggingElement != null || resizing) {
            draggingElement = null;
            resizing = false;
            resizeHandle = null;
            return true;
        }
        return super.mouseReleased(event);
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
    public void resize(int width, int height) {
        this.draggingElement = null;
        this.resizing = false;
        this.resizeHandle = null;
        this.contextMenuOpen = false;
        this.menuRows.clear();
        this.inlineEditor = null;
        this.backgroundSelected = false;
        super.resize(width, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float delta) {
        float zoomSmooth = 1f - (float) Math.exp(-20f * Math.max(0.001f, delta));
        previewZoom += (previewZoomTarget - previewZoom) * zoomSmooth;
        if (Math.abs(previewZoomTarget - previewZoom) < 0.001f) previewZoom = previewZoomTarget;

        drawScreenContent(guiGraphics, mouseX, mouseY, delta);
        renderLayerWindow(guiGraphics, mouseX, mouseY);

        if (contextMenuOpen) {
            renderContextMenu(guiGraphics, mouseX, mouseY);
        }
    }

    private void drawScreenContent(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float delta) {
        drawFullscreenPreview(guiGraphics, mouseX, mouseY);

        if (selectedElement != null && isValid(selectedElement) && elementData(selectedElement).enabled) {
            ResizeHandles.Handle hov = ResizeHandles.hitTest(rectOf(selectedElement), mouseX, mouseY);
            if (hov != null) {
                guiGraphics.requestCursor(ResizeHandles.cursor(hov));
            } else if (sameElement(hitTestElement(mouseX, mouseY), selectedElement)) {
                guiGraphics.requestCursor(ConfigCursors.MOVE);
            }
        }
        if (backgroundSelected) {
            float[] bg = backgroundScreenRect();
            if (bg != null) {
                ResizeHandles.Handle hov = ResizeHandles.hitTest(backgroundRect(bg), mouseX, mouseY);
                if (hov != null) guiGraphics.requestCursor(ResizeHandles.cursor(hov));
            }
        }

        guiGraphics.text(this.font, this.title, 10, 7, 0xFFFFFFFF, false);
        guiGraphics.fill(0, TOP_BAR_HEIGHT, this.width, TOP_BAR_HEIGHT + 1, 0xFF555555);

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
            if (child instanceof AbstractWidget widget) {
                widget.extractRenderState(guiGraphics, mouseX, mouseY, delta);
            }
        }
    }

    private void drawFullscreenPreview(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        int[] pc = previewCenter();
        int previewCenterX = pc[0];
        int previewCenterY = pc[1];
        DamageHud.infoPreviewEntity = DamageHud.INSTANCE.getTrackedEntity();
        previewHud.setModuleScreenPos(previewCenterX, previewCenterY);
        previewHud.setModuleScreenScale(previewZoom, previewZoom);
        guiGraphics.pose().pushMatrix();
        guiGraphics.pose().translate(previewCenterX, previewCenterY);
        guiGraphics.pose().scale(previewZoom, previewZoom);
        previewHud.renderInfo(guiGraphics, null, true, 1.0f, this.minecraft);
        guiGraphics.pose().popMatrix();

        int crossColor = 0xFFB1EAC2;
        guiGraphics.fill(previewCenterX - 4, previewCenterY, previewCenterX + 5, previewCenterY + 1, crossColor);
        guiGraphics.fill(previewCenterX, previewCenterY - 4, previewCenterX + 1, previewCenterY + 5, crossColor);

        String zoomText = Math.round(previewZoom * 100) + "%";
        guiGraphics.text(this.font, Component.literal(zoomText),
            this.width - 12 - this.font.width(zoomText), this.height - 45, 0xFFA0A0A0, false);

        ElemRef hover = hitTestElement(mouseX, mouseY);
        if (hover != null && !sameElement(hover, selectedElement)) {
            drawBorder(guiGraphics, elementScreenRect(hover), 0xFFB5F0C6);
        }

        if (selectedElement != null && isValid(selectedElement) && elementData(selectedElement).enabled) {
            drawBorder(guiGraphics, elementScreenRect(selectedElement), 0xFFB5F0C6);
            ResizeHandles.render(guiGraphics, rectOf(selectedElement), 0xFFB5F0C6);
        }
        if (backgroundSelected) {
            float[] bg = backgroundScreenRect();
            if (bg != null) {
                drawBorder(guiGraphics, bg, 0xFFB5F0C6);
                ResizeHandles.render(guiGraphics, backgroundRect(bg), 0xFFB5F0C6);
            }
        } else if (hover == null && config.showInfoBackground) {
            float[] bg = backgroundScreenRect();
            if (bg != null && mouseX >= bg[0] && mouseX <= bg[0] + bg[2] && mouseY >= bg[1] && mouseY <= bg[1] + bg[3]) {
                drawBorder(guiGraphics, bg, 0xFFB5F0C6);
            }
        }
    }

    private void drawBorder(GuiGraphicsExtractor guiGraphics, float[] r, int color) {
        int x = Math.round(r[0]);
        int y = Math.round(r[1]);
        int w = Math.round(r[2]);
        int h = Math.round(r[3]);
        guiGraphics.fill(x, y, x + w + 1, y + 1, color);
        guiGraphics.fill(x, y + h, x + w + 1, y + h + 1, color);
        guiGraphics.fill(x, y, x + 1, y + h + 1, color);
        guiGraphics.fill(x + w, y, x + w + 1, y + h + 1, color);
    }

    private static class ElemRef {
        final int builtinOrdinal;
        final int textIndex;

        ElemRef(int builtinOrdinal, int textIndex) {
            this.builtinOrdinal = builtinOrdinal;
            this.textIndex = textIndex;
        }
    }

    private static class MenuRow {
        final Supplier<String> text;
        final boolean step;
        final Supplier<String> value;
        final Runnable onAction;
        final Runnable onMinus;
        final Runnable onPlus;
        final boolean stayOpen;
        final Supplier<List<MenuRow>> subMenu;

        private MenuRow(Supplier<String> text, boolean step, Supplier<String> value,
                        Runnable onAction, Runnable onMinus, Runnable onPlus, boolean stayOpen) {
            this(text, step, value, onAction, onMinus, onPlus, stayOpen, null);
        }

        private MenuRow(Supplier<String> text, boolean step, Supplier<String> value,
                        Runnable onAction, Runnable onMinus, Runnable onPlus, boolean stayOpen,
                        Supplier<List<MenuRow>> subMenu) {
            this.text = text;
            this.step = step;
            this.value = value;
            this.onAction = onAction;
            this.onMinus = onMinus;
            this.onPlus = onPlus;
            this.stayOpen = stayOpen;
            this.subMenu = subMenu;
        }

        static MenuRow action(Supplier<String> text, Runnable onAction) {
            return new MenuRow(text, false, null, onAction, null, null, false);
        }

        static MenuRow actionKeepOpen(Supplier<String> text, Runnable onAction) {
            return new MenuRow(text, false, null, onAction, null, null, true);
        }

        static MenuRow step(Supplier<String> text, Supplier<String> value, Runnable onMinus, Runnable onPlus) {
            return new MenuRow(text, true, value, null, onMinus, onPlus, false);
        }

        static MenuRow submenu(Supplier<String> text, Supplier<List<MenuRow>> subMenu) {
            return new MenuRow(text, false, null, null, null, null, false, subMenu);
        }
    }

    private record InfoSnapshot(
        DamageEngineConfig.InfoElement name,
        DamageEngineConfig.InfoElement avatar,
        DamageEngineConfig.InfoElement bar,
        DamageEngineConfig.InfoElement health,
        DamageEngineConfig.InfoElement armor,
        List<DamageEngineConfig.TextElement> textElements,
        int backgroundWidth,
        int backgroundHeight,
        int backgroundLayer,
        int barWidth,
        boolean showBackground,
        boolean customLayout,
        DamageEngineConfig.InfoElement entity,
        boolean ringEnabled,
        float ringRadius,
        float ringInner,
        String entityType
    ) {
        static InfoSnapshot capture(DamageEngineConfig c) {
            List<DamageEngineConfig.TextElement> texts = new ArrayList<>();
            for (DamageEngineConfig.TextElement te : c.infoTextElements) {
                texts.add(copyText(te));
            }
            return new InfoSnapshot(
                copy(c.infoName), copy(c.infoAvatar), copy(c.infoBar), copy(c.infoHealth), copy(c.infoArmor),
                texts, c.infoBackgroundWidth, c.infoBackgroundHeight, c.infoBackgroundLayer, c.infoBarWidth, c.showInfoBackground,
                c.infoCustomLayoutEnabled, copy(c.infoEntity), c.infoBarRingEnabled, c.infoBarRingRadius,
                c.infoBarRingInnerRadius, c.infoEntityType);
        }

        void apply(DamageEngineConfig c) {
            c.infoName = name;
            c.infoAvatar = avatar;
            c.infoBar = bar;
            c.infoHealth = health;
            c.infoArmor = armor;
            c.infoTextElements = textElements;
            c.infoBackgroundWidth = backgroundWidth;
            c.infoBackgroundHeight = backgroundHeight;
            c.infoBackgroundLayer = backgroundLayer;
            c.infoBarWidth = barWidth;
            c.showInfoBackground = showBackground;
            c.infoCustomLayoutEnabled = customLayout;
            c.infoEntity = entity;
            c.infoBarRingEnabled = ringEnabled;
            c.infoBarRingRadius = ringRadius;
            c.infoBarRingInnerRadius = ringInner;
            c.infoEntityType = entityType;
        }

        private static DamageEngineConfig.InfoElement copy(DamageEngineConfig.InfoElement e) {
            DamageEngineConfig.InfoElement n = new DamageEngineConfig.InfoElement(e.anchor, e.offsetX, e.offsetY);
            n.enabled = e.enabled;
            n.width = e.width;
            n.height = e.height;
            n.layer = e.layer;
            return n;
        }

        private static DamageEngineConfig.TextElement copyText(DamageEngineConfig.TextElement e) {
            DamageEngineConfig.TextElement n = new DamageEngineConfig.TextElement(e.expression);
            n.enabled = e.enabled;
            n.anchor = e.anchor;
            n.offsetX = e.offsetX;
            n.offsetY = e.offsetY;
            n.width = e.width;
            n.height = e.height;
            n.layer = e.layer;
            n.color = e.color;
            return n;
        }
    }
}
