package damage.engine.client.gui;

import mitama.configlib.client.gui.StyledButton;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.function.Consumer;

public class FontSelectScreen extends Screen {
    private static final int LIST_W = 240;
    private static final int ROW_H = 18;
    private static final int ROW_GAP = 2;
    private static final int TOP = 28;
    private static final String PACK_NAME = "damage-engine-fonts";
    private static final String PACK_NS = "damageengine_fonts";

    private final Screen parent;
    private final String current;
    private final Consumer<String> onPick;
    private final List<String> options = new ArrayList<>();
    private int scroll;
    private String status = "";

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
        this.addRenderableWidget(new StyledButton(this.width / 2 - 84, this.height - 26, 80, 18,
            Component.translatable("gui.cancel"), () -> this.minecraft.setScreen(parent)));
        this.addRenderableWidget(new StyledButton(this.width / 2 + 4, this.height - 26, 80, 18,
            Component.translatable("option.damage-engine.font_import"), this::openFontImport));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, this.width, this.height, 0xC0101010);
        g.text(this.font, this.title, (this.width - this.font.width(this.title)) / 2, 10, 0xFFFFFFFF);
        if (!status.isEmpty()) {
            g.text(this.font, Component.literal(status), (this.width - this.font.width(status)) / 2, this.height - 42, 0xFFFFD080);
        }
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

    private void openFontImport() {
        Thread thread = new Thread(() -> {
            File picked = null;
            try {
                picked = showFontDialog();
            } catch (Throwable t) {
                damage.engine.DamageEngineClient.LOGGER.warn("[DE picker] font dialog unavailable: {}", t.toString());
            }
            final File chosen = picked;
            this.minecraft.execute(() -> {
                if (chosen != null) importFont(chosen);
            });
        }, "DE-FontPicker");
        thread.setDaemon(true);
        thread.start();
    }

    private static File showFontDialog() throws Exception {
        if (java.awt.GraphicsEnvironment.isHeadless()) throw new IllegalStateException("headless");
        boolean windows = System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows");
        if (windows) {
            try {
                return showAwtFontDialog();
            } catch (Throwable t) {
                return showPowerShellFontDialog();
            }
        }
        return showAwtFontDialog();
    }

    private static File showAwtFontDialog() throws Exception {
        final File[] result = new File[1];
        java.awt.EventQueue.invokeAndWait(() -> {
            java.awt.Frame frame = new java.awt.Frame();
            java.awt.FileDialog dialog = new java.awt.FileDialog(frame, "Choose Font", java.awt.FileDialog.LOAD);
            dialog.setFile("*.ttf;*.otf");
            dialog.setMultipleMode(false);
            dialog.setAlwaysOnTop(true);
            dialog.setVisible(true);
            String file = dialog.getFile();
            String dir = dialog.getDirectory();
            if (file != null && dir != null) result[0] = new File(dir, file);
            dialog.dispose();
            frame.dispose();
        });
        return result[0];
    }

    private static File showPowerShellFontDialog() throws Exception {
        String script =
            "$dlg = New-Object System.Windows.Forms.OpenFileDialog;" +
            "$dlg.Filter = 'Fonts (*.ttf;*.otf)|*.ttf;*.otf|All Files (*.*)|*.*';" +
            "$dlg.Title = 'Choose Font';" +
            "$dlg.ShowDialog() | Out-Null;" +
            "'DE_PATH:' + $dlg.FileName";
        String encoded = java.util.Base64.getEncoder().encodeToString(
            script.getBytes(StandardCharsets.UTF_16LE));
        ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-EncodedCommand", encoded);
        pb.redirectErrorStream(true);
        Process process = pb.start();
        java.io.BufferedReader reader = new java.io.BufferedReader(
            new java.io.InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
        String selected = null;
        String line;
        while ((line = reader.readLine()) != null) {
            line = line.trim();
            if (line.startsWith("DE_PATH:")) selected = line.substring("DE_PATH:".length()).trim();
        }
        process.waitFor();
        return selected == null || selected.isEmpty() ? null : new File(selected);
    }

    private void importFont(File file) {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        String ext = dot >= 0 ? name.substring(dot).toLowerCase(Locale.ROOT) : "";
        if (!ext.equals(".ttf") && !ext.equals(".otf")) {
            status = Component.translatable("message.damage-engine.font_import_bad_type").getString();
            return;
        }
        String base = (dot >= 0 ? name.substring(0, dot) : name).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]+", "_");
        base = base.replaceAll("^_+|_+$", "");
        if (base.isEmpty()) base = "font";
        try {
            Path packDir = this.minecraft.getResourcePackDirectory().resolve(PACK_NAME);
            Path fontDir = packDir.resolve("assets").resolve(PACK_NS).resolve("font");
            Files.createDirectories(fontDir);
            Files.copy(file.toPath(), fontDir.resolve(base + ext), StandardCopyOption.REPLACE_EXISTING);
            String def = "{\"providers\":[{\"type\":\"ttf\",\"file\":\"" + PACK_NS + ":font/" + base + ext
                + "\",\"size\":11.0,\"oversample\":2.0,\"shift\":[0,0],\"skip\":\"\"}]}";
            Files.writeString(fontDir.resolve(base + ".json"), def, StandardCharsets.UTF_8);
            String meta = "{\"pack\":{\"description\":\"Damage Engine imported fonts\",\"min_format\":["
                + SharedConstants.RESOURCE_PACK_FORMAT_MAJOR + "," + SharedConstants.RESOURCE_PACK_FORMAT_MINOR
                + "],\"max_format\":[" + SharedConstants.RESOURCE_PACK_FORMAT_MAJOR + ","
                + SharedConstants.RESOURCE_PACK_FORMAT_MINOR + "]}}";
            Files.writeString(packDir.resolve("pack.mcmeta"), meta, StandardCharsets.UTF_8);
            enableFontPack();
            String id = PACK_NS + ":" + base;
            var reload = this.minecraft.reloadResourcePacks();
            reload.whenComplete((v, error) -> this.minecraft.execute(() -> {
                options.clear();
                collectFonts();
                this.init();
                onPick.accept(id);
                this.minecraft.setScreen(parent);
            }));
        } catch (Throwable t) {
            status = Component.translatable("message.damage-engine.font_import_failed").getString();
            damage.engine.DamageEngineClient.LOGGER.warn("[DE] font import failed: {}", t.toString());
        }
    }

    private void enableFontPack() {
        PackRepository repo = this.minecraft.getResourcePackRepository();
        repo.reload();
        for (Pack pack : repo.getAvailablePacks()) {
            if (pack.getId().endsWith("/" + PACK_NAME)) {
                if (!repo.getSelectedIds().contains(pack.getId())) repo.addPack(pack.getId());
                break;
            }
        }
        this.minecraft.options.updateResourcePacks(repo);
    }
}
