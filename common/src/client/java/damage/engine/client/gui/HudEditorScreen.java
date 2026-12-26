package damage.engine.client.gui;

import damage.engine.DamageEngineConfig;
import damage.engine.hud.DamageHud;
import mitama.configlib.client.gui.ConfigCursors;
import mitama.configlib.client.gui.ResizeHandles;
import mitama.configlib.client.gui.StyledButton;
import damage.engine.hud.session.DamageSessionManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public class HudEditorScreen extends Screen {
    private final Screen parent;
    private final DamageEngineConfig config;
    private final DamageHud damageHud;

    private EditorModule selectedModule = null;
    private boolean dragging = false;
    private boolean resizing = false;
    private float dragOffsetX, dragOffsetY;

    private ResizeHandles.Handle resizeHandle = null;
    private ResizeHandles.Rect resizeStartRect = null;
    private float resizeStartOriginX;
    private float resizeStartOriginY;
    private float resizeStartScreenScaleX;
    private float resizeStartScreenScaleY;
    private double resizeMouseStartX;
    private double resizeMouseStartY;
    private float[] resizeLocalBounds = null;

    private final List<EditorModule> modules = new ArrayList<>();

    private final Deque<Runnable> undoStack = new ArrayDeque<>();
    private final Deque<Runnable> redoStack = new ArrayDeque<>();

    private int resetButtonState = 0;
    private long resetButtonActionTime = 0;

    private long lastKeyboardAdjustTime = 0;

    private StyledButton undoBtn;
    private StyledButton redoBtn;
    private StyledButton resetBtn;


    public HudEditorScreen(Screen parent) {
        super(Component.translatable("title.damage-engine.hud_editor"));
        this.parent = parent;
        this.config = DamageEngineConfig.getInstance();
        this.damageHud = new DamageHud();

        modules.add(new EditorModule(config.totalDamageConfig, ModuleType.TOTAL));
        modules.add(new EditorModule(config.ratingConfig, ModuleType.RATING));
        modules.add(new EditorModule(config.ratingScoreConfig, ModuleType.RATING_SCORE));
        modules.add(new EditorModule(config.infoConfig, ModuleType.INFO));
    }

    public void playClickSound() {
        try {
             net.minecraft.client.resources.sounds.SimpleSoundInstance sound = net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F, 0.25F);

             Minecraft.getInstance().getSoundManager().play(sound);
        } catch (Exception e) {
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        this.config.hudLayoutBaseWidth = this.width;
        this.config.hudLayoutBaseHeight = this.height;

        int btnY = 10;
        int btnX = 10;
        int spacing = 5;

        undoBtn = new StyledButton(btnX, btnY, 40, 20, Component.translatable("hud.editor.undo"), this::undo);

        redoBtn = new StyledButton(btnX + 40 + spacing, btnY, 40, 20, Component.translatable("hud.editor.redo"), this::redo);

        resetBtn = new StyledButton(btnX + 40 + spacing + 40 + spacing, btnY, 40, 20, Component.translatable("hud.editor.reset").withColor(0xFFFC887E), this::handleResetClick);

        this.addRenderableWidget(undoBtn);
        this.addRenderableWidget(redoBtn);
        this.addRenderableWidget(resetBtn);

        updateButtons();
    }

    private void handleResetClick() {
        if (resetButtonState == 0) {
            resetButtonState = 1;
            resetBtn.setMessage(Component.translatable("gui.confirm").append("?").withColor(0xFFFC887E));
            resetButtonActionTime = System.currentTimeMillis();
        } else if (resetButtonState == 1) {
            resetButtonState = 2;
            resetButtonActionTime = System.currentTimeMillis();
            resetAllModules();
            resetBtn.setMessage(Component.translatable("text.damage-engine.reset_done").withColor(0xFFB5F0C6));
        }
    }

    private void updateButtons() {
        undoBtn.active = !undoStack.isEmpty();
        redoBtn.active = !redoStack.isEmpty();

        if (resetButtonState == 2) {
            if (System.currentTimeMillis() - resetButtonActionTime > 3000) {
                resetButtonState = 0;
                resetBtn.setMessage(Component.translatable("hud.editor.reset").withColor(0xFFFC887E));
            }
        } else if (resetButtonState == 1) {
             if (System.currentTimeMillis() - resetButtonActionTime > 5000) {
                 resetButtonState = 0;
                 resetBtn.setMessage(Component.translatable("hud.editor.reset").withColor(0xFFFC887E));
             }
        }
    }

    @Override
    public void tick() {
        super.tick();
        updateButtons();
    }

    private void saveStateForUndo() {
        final EditorState snapshot = captureState();
        undoStack.push(() -> restoreState(snapshot, true));
        redoStack.clear();
        updateButtons();
    }

    private void restoreState(EditorState stateToRestore, boolean isUndo) {
        final EditorState currentState = captureState();

        if (isUndo) {
            redoStack.push(() -> restoreState(currentState, false));
        } else {
            undoStack.push(() -> restoreState(currentState, true));
        }

        stateToRestore.apply(config, modules);
        updateButtons();
    }

    private void undo() {
        if (undoStack.isEmpty()) return;
        undoStack.pop().run();
    }

    private void redo() {
        if (redoStack.isEmpty()) return;
        redoStack.pop().run();
    }

    private EditorState captureState() {
        List<ModuleSnapshot> list = new ArrayList<>();
        for (EditorModule m : modules) list.add(new ModuleSnapshot(m.config));
        return new EditorState(list, config.infoBarWidth);
    }

    private void resetAllModules() {
        saveStateForUndo();
        config.hudLayoutBaseWidth = this.width;
        config.hudLayoutBaseHeight = this.height;
        config.totalDamageConfig.x = 0.8160156f;
        config.totalDamageConfig.y = 0.37278107f;
        config.totalDamageConfig.scale = 0.95652175f;

        config.infoConfig.x = 0.61875f;
        config.infoConfig.y = 0.59909815f;
        config.infoConfig.scale = 0.5539445f;

        config.ratingConfig.x = 0.7867187f;
        config.ratingConfig.y = 0.31508327f;
        config.ratingConfig.scale = 1.4066461f;

        config.ratingScoreConfig.x = 0.7867187f;
        config.ratingScoreConfig.y = 0.365f;
        config.ratingScoreConfig.scale = 1.0f;

        for (EditorModule m : modules) {
            m.config.widthScale = 1f;
            m.config.heightScale = 1f;
        }
        config.save();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics) {
        int mouseX = guiGraphics.mouseX();
        int mouseY = guiGraphics.mouseY();
        float delta = guiGraphics.partialTicks();
        if (this.minecraft != null && this.minecraft.level == null) {
            this.extractPanorama(guiGraphics);
        }

        if (selectedModule != null) {
            ResizeHandles.Handle hover = ResizeHandles.hitTest(getScreenRect(selectedModule), mouseX, mouseY);
            if (hover != null) {
                guiGraphics.requestCursor(ResizeHandles.cursor(hover));
            } else if (isOverModule(mouseX, mouseY, selectedModule)) {
                guiGraphics.requestCursor(ConfigCursors.MOVE);
            }
        } else {
            for (EditorModule m : modules) {
                if (isOverModule(mouseX, mouseY, m)) {
                    guiGraphics.requestCursor(ConfigCursors.HAND);
                    break;
                }
            }
        }

        for (EditorModule m : modules) {
            renderModule(guiGraphics, m);
        }

        if (selectedModule != null) {
            drawSelection(guiGraphics, selectedModule);
        }

        for (net.minecraft.client.gui.components.events.GuiEventListener element : this.children()) {
            if (element instanceof net.minecraft.client.gui.components.Renderable) {
                ((net.minecraft.client.gui.components.Renderable) element).extractRenderState(guiGraphics);
            }
        }

        guiGraphics.text(this.font, Component.translatable("hud.editor.guide").getString(), 148, 16, 0xFFA0A0A0);
    }

    private void renderModule(GuiGraphicsExtractor guiGraphics, EditorModule m) {
        damageHud.renderModule(guiGraphics, m.config, this.minecraft, 1.0f, () -> {
            switch (m.type) {
                case TOTAL:
                    int previewLimit = DamageEngineConfig.getInstance().historyLimit;
                    List<DamageSessionManager.DamageEntry> history = new ArrayList<>();
                    float previewTotal = 0;
                    for (int j = 0; j < previewLimit; j++) {
                        boolean isCrit = j >= previewLimit - 3;
                        float dmg = 1.5f + j * 0.3f;
                        previewTotal += dmg;
                        history.add(new DamageSessionManager.DamageEntry(dmg, isCrit, 0L, 0));
                    }
                    damageHud.renderTotalDamage(guiGraphics, previewTotal, 0.7f, true, 1.0f, previewLimit, this.minecraft);
                    damageHud.renderHistory(guiGraphics, history, true, 1.0f, this.minecraft);
                    break;
                case RATING:
                    damageHud.cyclePreviewGrades();
                    damageHud.renderRatingGrade(guiGraphics, true, 1.0f, this.minecraft);
                    break;
                case RATING_SCORE:
                    damageHud.renderRatingScore(guiGraphics, true, 1.0f, this.minecraft);
                    break;
                case INFO:
                    damageHud.renderInfo(guiGraphics, null, true, 1.0f, this.minecraft);
                    break;
            }
        });
    }

    private void drawSelection(GuiGraphicsExtractor guiGraphics, EditorModule m) {
        int[] b = getBounds(m);
        int greenColor = 0xFFB5F0C6;

        drawBorder(guiGraphics, b[0], b[1], b[2], b[3], greenColor);
        ResizeHandles.render(guiGraphics, getScreenRect(m), greenColor);
    }

    private void drawBorder(GuiGraphicsExtractor guiGraphics, int x, int y, int width, int height, int color) {
        guiGraphics.fill(x, y, x + width + 1, y + 1, color);
        guiGraphics.fill(x, y + height, x + width + 1, y + height + 1, color);
        guiGraphics.fill(x, y, x + 1, y + height + 1, color);
        guiGraphics.fill(x + width, y, x + width + 1, y + height + 1, color);
    }

    private float[] getLocalBounds(EditorModule m) {
        switch (m.type) {
            case TOTAL: {
                float[] tb = DamageHud.getLastTotalBounds();
                if (tb != null && tb[2] > 0) {
                    return tb;
                }
                return new float[]{-40f, -15f, 80f, 40f};
            }
            case RATING:
                float[] gradeBounds = damage.engine.hud.rating.RatingRenderer.getLastGradeBounds();
                if (gradeBounds != null && gradeBounds[2] > 0) {
                    return gradeBounds;
                }
                return new float[]{-30f, -10f, 60f, 20f};
            case RATING_SCORE:
                float[] scoreBounds = damage.engine.hud.rating.RatingRenderer.getLastScoreBounds();
                if (scoreBounds != null && scoreBounds[2] > 0) {
                    return scoreBounds;
                }
                return new float[]{-40f, -4f, 80f, 26f};
            case INFO: {
                float[] ib = DamageHud.getLastInfoBounds();
                if (ib != null && ib[2] > 0) {
                    return ib;
                }
                return new float[]{-73f, -17f, 117f, 34f};
            }
            default:
                return new float[]{-10f, -10f, 20f, 20f};
        }
    }

    private float[] getOrigin(EditorModule m) {
        int cx = config.resolveHudX(m.config, width, height);
        int cy = config.resolveHudY(m.config, height);
        return new float[]{cx, cy};
    }

    private float[] getLocalWithScale(EditorModule m) {
        float[] local = getLocalBounds(m);
        float sx = config.resolveHudScaleX(m.config, height);
        float sy = config.resolveHudScaleY(m.config, height);
        float[] origin = getOrigin(m);
        return new float[]{origin[0] + local[0] * sx, origin[1] + local[1] * sy,
            local[2] * sx, local[3] * sy};
    }

    private ResizeHandles.Rect getScreenRect(EditorModule m) {
        int[] b = getBounds(m);
        return new ResizeHandles.Rect(b[0], b[1], b[2], b[3]);
    }

    private int[] getBounds(EditorModule m) {
        float[] r = getLocalWithScale(m);
        int x0 = Math.round(r[0]);
        int y0 = Math.round(r[1]);
        int x1 = Math.round(r[0] + r[2]);
        int y1 = Math.round(r[1] + r[3]);
        return new int[]{x0, y0, x1 - x0, y1 - y0};
    }

    private boolean isOverModule(double mx, double my, EditorModule m) {
        float[] b = getLocalWithScale(m);
        return mx >= b[0] && mx <= b[0] + b[2] && my >= b[1] && my <= b[1] + b[3];
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean bl) {
        if (super.mouseClicked(event, bl)) return true;

        this.setFocused(null);

        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
            double mx = event.x();
            double my = event.y();

            if (selectedModule != null) {
                ResizeHandles.Handle handle = ResizeHandles.hitTest(getScreenRect(selectedModule), mx, my);
                if (handle != null) {
                    saveStateForUndo();
                    resizing = true;
                    dragging = false;
                    resizeHandle = handle;
                    resizeStartRect = getScreenRect(selectedModule);
                    float[] origin = getOrigin(selectedModule);
                    resizeStartOriginX = origin[0];
                    resizeStartOriginY = origin[1];
                    resizeStartScreenScaleX = config.resolveHudScaleX(selectedModule.config, height);
                    resizeStartScreenScaleY = config.resolveHudScaleY(selectedModule.config, height);
                    resizeMouseStartX = mx;
                    resizeMouseStartY = my;
                    resizeLocalBounds = getLocalBounds(selectedModule);
                    return true;
                }
            }

            for (int i = modules.size() - 1; i >= 0; i--) {
                EditorModule m = modules.get(i);
                if (isOverModule(mx, my, m)) {
                    if (selectedModule != m) {
                         selectedModule = m;
                         updateButtons();
                    }
                    saveStateForUndo();
                    dragging = true;
                    resizing = false;

                    int cx = config.resolveHudX(m.config, this.width, this.height);
                    int cy = config.resolveHudY(m.config, this.height);

                    dragOffsetX = (float)mx - cx;
                    dragOffsetY = (float)my - cy;
                    return true;
                }
            }

            if (selectedModule != null) {
                selectedModule = null;
                updateButtons();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        if (super.mouseReleased(event)) return true;

        dragging = false;
        resizing = false;
        resizeHandle = null;
        config.save();
        return false;
    }

    @Override
    public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double deltaX, double deltaY) {
        if (resizing && selectedModule != null && resizeHandle != null && resizeStartRect != null) {
            ResizeHandles.Rect dragged = ResizeHandles.drag(resizeStartRect, resizeHandle,
                event.x() - resizeMouseStartX, event.y() - resizeMouseStartY, 12f, 12f);
            applyResize(selectedModule, dragged);
            return true;
        }

        if (dragging && selectedModule != null) {
            float baseW = config.hudBaseWidth(width);
            float layoutScale = config.hudLayoutScale(height);
            float newX = ((float)event.x() - dragOffsetX) / (baseW * layoutScale);
            float newY = ((float)event.y() - dragOffsetY) / (float)height;

            selectedModule.config.x = newX;
            selectedModule.config.y = newY;

            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    private void applyResize(EditorModule m, ResizeHandles.Rect dragged) {
        if (resizeStartRect == null || resizeLocalBounds == null) return;

        boolean hasLeft = resizeHandle == ResizeHandles.Handle.TOP_LEFT
            || resizeHandle == ResizeHandles.Handle.LEFT
            || resizeHandle == ResizeHandles.Handle.BOTTOM_LEFT;
        boolean hasRight = resizeHandle == ResizeHandles.Handle.TOP_RIGHT
            || resizeHandle == ResizeHandles.Handle.RIGHT
            || resizeHandle == ResizeHandles.Handle.BOTTOM_RIGHT;
        boolean hasTop = resizeHandle == ResizeHandles.Handle.TOP_LEFT
            || resizeHandle == ResizeHandles.Handle.TOP
            || resizeHandle == ResizeHandles.Handle.TOP_RIGHT;
        boolean hasBottom = resizeHandle == ResizeHandles.Handle.BOTTOM_LEFT
            || resizeHandle == ResizeHandles.Handle.BOTTOM
            || resizeHandle == ResizeHandles.Handle.BOTTOM_RIGHT;

        float wRatio = dragged.w() / Math.max(1f, resizeStartRect.w());
        float hRatio = dragged.h() / Math.max(1f, resizeStartRect.h());
        boolean horizontalOnly = resizeHandle == ResizeHandles.Handle.LEFT
            || resizeHandle == ResizeHandles.Handle.RIGHT;
        boolean verticalOnly = resizeHandle == ResizeHandles.Handle.TOP
            || resizeHandle == ResizeHandles.Handle.BOTTOM;
        float ratio;
        if (horizontalOnly) {
            ratio = wRatio;
        } else if (verticalOnly) {
            ratio = hRatio;
        } else {
            ratio = Math.abs(wRatio - 1f) > Math.abs(hRatio - 1f) ? wRatio : hRatio;
        }

        float layoutScale = config.hudLayoutScale(height);
        float userScale = m.config.scale <= 0f ? 0.01f : m.config.scale;
        float baseX = userScale * layoutScale;

        float newScale = resizeStartScreenScaleX * ratio;
        newScale = Math.max(baseX * 0.1f, Math.min(baseX * 5f, newScale));

        float localLeft = resizeLocalBounds[0];
        float localTop = resizeLocalBounds[1];
        float localRight = localLeft + resizeLocalBounds[2];
        float localBottom = localTop + resizeLocalBounds[3];

        float newOriginX;
        if (hasLeft) {
            newOriginX = resizeStartOriginX + localRight * (resizeStartScreenScaleX - newScale);
        } else if (hasRight) {
            newOriginX = resizeStartOriginX + localLeft * (resizeStartScreenScaleX - newScale);
        } else {
            newOriginX = resizeStartOriginX;
        }

        float newOriginY;
        if (hasTop) {
            newOriginY = resizeStartOriginY + localBottom * (resizeStartScreenScaleY - newScale);
        } else if (hasBottom) {
            newOriginY = resizeStartOriginY + localTop * (resizeStartScreenScaleY - newScale);
        } else {
            newOriginY = resizeStartOriginY;
        }

        m.config.widthScale = Math.max(0.1f, Math.min(5f, newScale / baseX));
        m.config.heightScale = m.config.widthScale;

        float baseW = config.hudBaseWidth(width);
        m.config.x = newOriginX / (baseW * layoutScale);
        m.config.y = newOriginY / (float)height;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (selectedModule != null) {
            int keyCode = event.key();
            if (keyCode == com.mojang.blaze3d.platform.InputConstants.KEY_EQUALS || keyCode == com.mojang.blaze3d.platform.InputConstants.KEY_ADD) {
                adjustModuleScale(0.01f);
                return true;
            }
            if (keyCode == com.mojang.blaze3d.platform.InputConstants.KEY_MINUS || keyCode == 86 /* SDL_SCANCODE_KP_MINUS */) {
                adjustModuleScale(-0.01f);
                return true;
            }
            if (keyCode == com.mojang.blaze3d.platform.InputConstants.KEY_UP || keyCode == com.mojang.blaze3d.platform.InputConstants.KEY_DOWN
                || keyCode == com.mojang.blaze3d.platform.InputConstants.KEY_LEFT || keyCode == com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT) {
                int dx = 0, dy = 0;
                if (keyCode == com.mojang.blaze3d.platform.InputConstants.KEY_UP) dy = -1;
                else if (keyCode == com.mojang.blaze3d.platform.InputConstants.KEY_DOWN) dy = 1;
                else if (keyCode == com.mojang.blaze3d.platform.InputConstants.KEY_LEFT) dx = -1;
                else dx = 1;
                nudgeModule(dx, dy);
                return true;
            }
        }
        return super.keyPressed(event);
    }

    private void saveKeyboardUndo() {
        long now = System.currentTimeMillis();
        if (now - lastKeyboardAdjustTime > 1000) {
            saveStateForUndo();
        }
        lastKeyboardAdjustTime = now;
    }

    private void adjustModuleScale(float delta) {
        saveKeyboardUndo();
        selectedModule.config.scale += delta;
        if (selectedModule.config.scale < 0.1f) selectedModule.config.scale = 0.1f;
        if (selectedModule.config.scale > 5.0f) selectedModule.config.scale = 5.0f;
    }

    private void nudgeModule(int dx, int dy) {
        saveKeyboardUndo();
        if (selectedModule.config.x == -1.0f) selectedModule.config.x = 0.5f;
        if (selectedModule.config.y == -1.0f) selectedModule.config.y = 0.5f;
        float baseW = config.hudBaseWidth(width);
        float layoutScale = config.hudLayoutScale(height);
        selectedModule.config.x += dx / (baseW * layoutScale);
        selectedModule.config.y += dy / (float)height;

    }

    @Override
    public void onClose() {
        config.hudLayoutBaseWidth = this.width;
        config.hudLayoutBaseHeight = this.height;
        config.save();
        minecraft.gui.setScreen(parent);
    }

    private static class EditorModule {
        DamageEngineConfig.ModuleConfig config;
        ModuleType type;
        public EditorModule(DamageEngineConfig.ModuleConfig c, ModuleType t) { this.config = c; this.type = t; }
    }

    private enum ModuleType { TOTAL, RATING, RATING_SCORE, INFO }

    private record EditorState(List<ModuleSnapshot> modules, int infoBarWidth) {
        public void apply(DamageEngineConfig config, List<EditorModule> mods) {
            for (int i = 0; i < mods.size(); i++) {
                if (i < modules.size()) {
                    modules.get(i).apply(mods.get(i).config);
                }
            }
            config.infoBarWidth = infoBarWidth;
        }
    }

    private record ModuleSnapshot(float x, float y, float scale, float widthScale, float heightScale, boolean enabled) {
        public ModuleSnapshot(DamageEngineConfig.ModuleConfig c) {
            this(c.x, c.y, c.scale, c.widthScale, c.heightScale, c.enabled);
        }

        public void apply(DamageEngineConfig.ModuleConfig c) {
            c.x = x;
            c.y = y;
            c.scale = scale;
            c.widthScale = widthScale;
            c.heightScale = heightScale;
            c.enabled = enabled;
        }
    }
}
