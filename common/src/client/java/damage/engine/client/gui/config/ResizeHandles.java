package damage.engine.client.gui.config;

import net.minecraft.client.gui.GuiGraphics;

public final class ResizeHandles {
    public static final int SIZE = 4;

    public enum Handle {
        TOP_LEFT, TOP, TOP_RIGHT, LEFT, RIGHT, BOTTOM_LEFT, BOTTOM, BOTTOM_RIGHT
    }

    public record Rect(float x, float y, float width, float height) {
    }

    private ResizeHandles() {
    }

    private static float[] handleCenter(Rect r, Handle h) {
        float left = r.x();
        float top = r.y();
        float right = r.x() + r.width();
        float bottom = r.y() + r.height();
        float cx = left + r.width() / 2f;
        float cy = top + r.height() / 2f;
        return switch (h) {
            case TOP_LEFT -> new float[]{left, top};
            case TOP -> new float[]{cx, top};
            case TOP_RIGHT -> new float[]{right, top};
            case LEFT -> new float[]{left, cy};
            case RIGHT -> new float[]{right, cy};
            case BOTTOM_LEFT -> new float[]{left, bottom};
            case BOTTOM -> new float[]{cx, bottom};
            case BOTTOM_RIGHT -> new float[]{right, bottom};
        };
    }

    public static Handle hitTest(Rect r, double mx, double my) {
        if (r == null) return null;
        for (Handle h : Handle.values()) {
            float[] c = handleCenter(r, h);
            if (mx >= c[0] - SIZE && mx <= c[0] + SIZE && my >= c[1] - SIZE && my <= c[1] + SIZE) {
                return h;
            }
        }
        return null;
    }

    public static void render(GuiGraphics g, Rect r, int color) {
        if (r == null) return;
        for (Handle h : Handle.values()) {
            float[] c = handleCenter(r, h);
            int x = Math.round(c[0]) - SIZE / 2;
            int y = Math.round(c[1]) - SIZE / 2;
            g.fill(x, y, x + SIZE, y + SIZE, color);
        }
    }
}
