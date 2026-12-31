package damage.engine.client.gui;

import mitama.configlib.client.gui.StyledButton;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.function.Consumer;

public class FontSelectScreen extends Screen {
    private static final int LIST_W = 240;
    private static final int ROW_H = 18;
    private static final int ROW_GAP = 2;
    private static final int TOP = 28;

    private final Screen parent;
    private final String current;
    private final Consumer<String> onPick;
    private final List<String> options = new ArrayList<>();
    private int scroll;

    public FontSelectScreen(Screen parent, String current, Consumer<String> onPick) {
        super(Component.translatable("title.damage-engine.font_select"));
        this.parent = parent;
        this.current = current == null ? "" : current.trim();
        this.onPick = onPick;
    }

    private void collectFonts() {
        options.clear();
        options.add("");
        TreeSet<String> ids = new TreeSet<>();
        var resources = this.minecraft.getResourceManager().listResources("font", id -> id.getPath().endsWith(".json"));
        for (Identifier id : resources.keySet()) {
            String path = id.getPath();
            if (!path.startsWith("font/") || !path.endsWith(".json")) continue;
            path = path.substring(5, path.length() - 5);
            if (!path.isEmpty()) ids.add(Identifier.fromNamespaceAndPath(id.getNamespace(), path).toString());
        }
        options.addAll(ids);
    }

    private int visibleRows() {
        return Math.max(1, (this.height - TOP - 30 + ROW_GAP) / (ROW_H + ROW_GAP));
    }

    @Override
    protected void init() {
        if (options.isEmpty()) collectFonts();
        this.clearWidgets();
        int rows = visibleRows();
        scroll = Math.max(0, Math.min(scroll, Math.max(0, options.size() - rows)));
        int x = (this.width - LIST_W) / 2;
        for (int i = 0; i < rows && scroll + i < options.size(); i++) {
            String id = options.get(scroll + i);
            String label = id.isEmpty() ? Component.translatable("option.damage-engine.indicator_font.default").getString() : id;
            if (id.equals(current)) label = "> " + label;
            final String chosen = id;
            this.addRenderableWidget(new StyledButton(x, TOP + i * (ROW_H + ROW_GAP), LIST_W, ROW_H,
                Component.literal(label), () -> {
                    onPick.accept(chosen);
                    this.minecraft.setScreen(parent);
                }));
        }
        this.addRenderableWidget(new StyledButton((this.width - 80) / 2, this.height - 26, 80, 18,
            Component.translatable("gui.cancel"), () -> this.minecraft.setScreen(parent)));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, this.width, this.height, 0xC0101010);
        g.text(this.font, this.title, (this.width - this.font.width(this.title)) / 2, 10, 0xFFFFFFFF);
        for (var child : this.children()) {
            if (child instanceof Renderable r) {
                r.extractRenderState(g, mouseX, mouseY, delta);
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int before = scroll;
        scroll = Math.max(0, scroll - (int) Math.signum(scrollY));
        if (scroll != before) { this.init(); return true; }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }
}
