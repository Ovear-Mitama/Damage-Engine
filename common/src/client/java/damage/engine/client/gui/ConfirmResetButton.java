package damage.engine.client.gui;

import mitama.configlib.client.gui.StyledButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class ConfirmResetButton extends StyledButton {
    private static final int RESET_COLOR = 0xFFFC887E;
    private static final int DONE_COLOR = 0xFFB5F0C6;
    private static final long CONFIRM_TIMEOUT_MS = 5000L;
    private static final long DONE_TIMEOUT_MS = 3000L;

    private final Component resetText;
    private final Component confirmText;
    private final Component doneText;
    private final Runnable onReset;
    private int state = 0;
    private long actionTime = 0L;

    public ConfirmResetButton(int x, int y, int width, int height, Runnable onReset) {
        super(x, y, width, height, Component.translatable("gui.reset").withColor(RESET_COLOR), () -> {
        });
        this.resetText = Component.translatable("gui.reset");
        this.confirmText = Component.translatable("gui.confirm");
        this.doneText = Component.translatable("text.damage-engine.reset_done");
        this.onReset = onReset;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean bl) {
        if (this.active && this.visible && event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && this.isMouseOver(event.x(), event.y())) {
            this.playDownSound(Minecraft.getInstance().getSoundManager());
            handleClick();
            return true;
        }
        return false;
    }

    private void handleClick() {
        if (state == 0) {
            state = 1;
            actionTime = System.currentTimeMillis();
            setMessage(confirmText.copy().withColor(RESET_COLOR));
        } else if (state == 1) {
            state = 2;
            actionTime = System.currentTimeMillis();
            onReset.run();
            setMessage(doneText.copy().withColor(DONE_COLOR));
        }
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float d) {
        long now = System.currentTimeMillis();
        if ((state == 1 && now - actionTime > CONFIRM_TIMEOUT_MS)
            || (state == 2 && now - actionTime > DONE_TIMEOUT_MS)) {
            state = 0;
            setMessage(resetText.copy().withColor(RESET_COLOR));
        }
        super.extractWidgetRenderState(g, mx, my, d);
    }
}
