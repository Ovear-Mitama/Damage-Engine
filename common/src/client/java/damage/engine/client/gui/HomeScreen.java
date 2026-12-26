package damage.engine.client.gui;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import damage.engine.DamageEngineMeta;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class HomeScreen extends Screen {
    private final Screen parent;
    private int buttonsLeftX;

    private enum UpdateState { IDLE, CHECKING, LATEST, OUTDATED, ERROR }

    private UpdateState updateState = UpdateState.IDLE;
    private String updateFoundVersion = "";
    private boolean updateChecked = false;

    /** 按当前运行的 MC 版本与加载器拼查询串，避免升版本时漏改导致检查失败。 */
    private static String updateUrl() {
        return "https://api.modrinth.com/v2/project/damage-engine/version?game_versions=%5B%22"
            + DamageEngineMeta.mcVersion() + "%22%5D&loaders=%5B%22" + DamageEngineMeta.PLATFORM + "%22%5D";
    }
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .build();

    public HomeScreen(Screen parent) {
        super(Component.translatable("title.damage-engine.home"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.clearWidgets();

        int centerX = this.width / 2;
        int buttonWidth = 100;
        int buttonHeight = 22;
        int buttonSpacing = 8;
        int totalButtonsWidth = buttonWidth * 3 + buttonSpacing * 2;

        // Buttons placed lower on screen
        int buttonY = this.height / 2 + 30;

        // Left edge of the centered button row; the title above is aligned to it
        this.buttonsLeftX = centerX - totalButtonsWidth / 2;

        this.addRenderableWidget(new StyledButton(
            this.buttonsLeftX, buttonY,
            buttonWidth, buttonHeight,
            Component.translatable("button.damage-engine.settings"),
            () -> this.minecraft.gui.setScreen(new DamageConfigScreen(this))
        ));

        this.addRenderableWidget(new StyledButton(
            this.buttonsLeftX + buttonWidth + buttonSpacing, buttonY,
            buttonWidth, buttonHeight,
            Component.translatable("button.damage-engine.appearance"),
            () -> this.minecraft.gui.setScreen(new AppearanceScreen(this))
        ));

        this.addRenderableWidget(new StyledButton(
            this.buttonsLeftX + (buttonWidth + buttonSpacing) * 2, buttonY,
            buttonWidth, buttonHeight,
            Component.translatable("button.damage-engine.config_management"),
            () -> this.minecraft.gui.setScreen(new ProfileManagerScreen(this))
        ));

        // Auto-check for updates once on entering the home screen
        // (init() re-runs on window resize; guard so we don't re-request every time)
        if (!updateChecked) {
            updateChecked = true;
            this.checkForUpdates();
        }
    }

    private void checkForUpdates() {
        if (updateState == UpdateState.CHECKING) return;
        updateState = UpdateState.CHECKING;

        Thread thread = new Thread(() -> {
            String latest = null;
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(updateUrl()))
                    .timeout(Duration.ofSeconds(10))
                    .header("User-Agent", "damage-engine/" + DamageEngineMeta.VERSION)
                    .GET()
                    .build();
                HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 200) {
                    JsonArray array = JsonParser.parseString(response.body()).getAsJsonArray();
                    if (!array.isEmpty()) {
                        // Only consider versions for the current loader platform (Fabric/NeoForge
                        // releases share the same project on Modrinth). The URL already filters by
                        // loaders; this is a defensive second check.
                        for (int i = 0; i < array.size(); i++) {
                            JsonObject entry = array.get(i).getAsJsonObject();
                            if (!hasLoader(entry, DamageEngineMeta.PLATFORM)) continue;
                            if (!hasGameVersion(entry, DamageEngineMeta.mcVersion())) continue;
                            if (entry.has("version_number") && !entry.get("version_number").isJsonNull()) {
                                String v = entry.get("version_number").getAsString();
                                if (latest == null || compareVersions(v, latest) > 0) {
                                    latest = v;
                                }
                            }
                        }
                    }
                }
            } catch (Exception ignored) {
                // network / parse failure -> error state
            }

            String found = latest;
            Minecraft.getInstance().execute(() -> {
                if (found == null || found.isEmpty()) {
                    updateState = UpdateState.ERROR;
                } else if (compareVersions(found, DamageEngineMeta.VERSION) > 0) {
                    updateFoundVersion = found;
                    updateState = UpdateState.OUTDATED;
                } else {
                    updateState = UpdateState.LATEST;
                }
            });
        });
        thread.setDaemon(true);
        thread.start();
    }

    private static boolean hasLoader(JsonObject entry, String platform) {
        if (!entry.has("loaders") || entry.get("loaders").isJsonNull()) {
            return true; // No loader info: accept defensively
        }
        JsonArray loaders = entry.get("loaders").getAsJsonArray();
        for (int i = 0; i < loaders.size(); i++) {
            var el = loaders.get(i);
            if (el.isJsonPrimitive() && platform.equals(el.getAsString())) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasGameVersion(JsonObject entry, String gameVersion) {
        if (!entry.has("game_versions") || entry.get("game_versions").isJsonNull()) {
            return true;
        }
        JsonArray versions = entry.getAsJsonArray("game_versions");
        for (int i = 0; i < versions.size(); i++) {
            var el = versions.get(i);
            if (el.isJsonPrimitive() && gameVersion.equals(el.getAsString())) {
                return true;
            }
        }
        return false;
    }

    private static int compareVersions(String a, String b) {
        if (a == null) a = "";
        if (b == null) b = "";
        String[] pa = stripSuffix(a).split("\\.");
        String[] pb = stripSuffix(b).split("\\.");
        int n = Math.max(pa.length, pb.length);
        for (int i = 0; i < n; i++) {
            String sa = i < pa.length ? pa[i] : "";
            String sb = i < pb.length ? pb[i] : "";
            Integer na = sa.isEmpty() ? 0 : parseNumOrNull(sa);
            Integer nb = sb.isEmpty() ? 0 : parseNumOrNull(sb);
            if (na != null && nb != null) {
                if (!na.equals(nb)) return Integer.compare(na, nb);
            } else {
                int cmp = sa.compareTo(sb);
                if (cmp != 0) return cmp;
            }
        }
        return 0;
    }

    private static String stripSuffix(String s) {
        String value = s.trim();
        if (value.startsWith("v") || value.startsWith("V")) {
            value = value.substring(1);
        }
        int dash = value.indexOf('-');
        int plus = value.indexOf('+');
        int idx;
        if (dash < 0) idx = plus;
        else if (plus < 0) idx = dash;
        else idx = Math.min(dash, plus);
        return idx < 0 ? value : value.substring(0, idx);
    }

    private static Integer parseNumOrNull(String s) {
        if (s.isEmpty()) return null;
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics) {
        int mouseX = guiGraphics.mouseX();
        int mouseY = guiGraphics.mouseY();
        float delta = guiGraphics.partialTicks();
        // 1.21.11: in-game background blur is applied once by the render pipeline;
        // calling renderBackground() here would blur twice and crash.
        // On the main menu (no world) draw the panorama background without blur.
        if (this.minecraft != null && this.minecraft.level == null) {
            this.extractPanorama(guiGraphics);
        }

        int centerX = this.width / 2;
        int titleY = this.height / 4;
        // Title left-aligned to the left edge of the centered button row below
        int titleLeftX = this.buttonsLeftX;

        // Bigger "Damage Engine" title with a moving highlight sweep (Jade-style logo sheen)
        guiGraphics.pose().pushMatrix();
        float titleScale = 2.0f;
        guiGraphics.pose().scale(titleScale, titleScale);
        String titleText = Component.translatable("title.damage-engine.home").getString();
        float titleXf = titleLeftX / titleScale;
        float titleYf = titleY / titleScale;
        long now = System.currentTimeMillis();
        float cycle = (now % 3000L) / 3000f;
        float sweep = cycle * (titleText.length() + 8f) - 4f;
        float cursor = 0f;
        for (int i = 0; i < titleText.length(); i++) {
            String ch = String.valueOf(titleText.charAt(i));
            float d = Math.abs(i + 0.5f - sweep);
            float glow = Math.max(0f, 1f - d / 2.6f);
            glow *= glow;
            int r = Math.round(212 + 43 * glow);
            int g = Math.round(235 + 20 * glow);
            int b = Math.round(219 + 36 * glow);
            int col = 0xFF000000 | (r << 16) | (g << 8) | b;
            guiGraphics.text(this.font, ch, Math.round(titleXf + cursor), Math.round(titleYf), col);
            cursor += this.font.width(ch);
        }
        guiGraphics.pose().popMatrix();

        // "Developed by mitama" - left aligned below title
        String devText = Component.translatable("text.damage-engine.developed_by").getString();
        int greenColor = 0xFFB5F0C6;
        int devY = titleY + (int)(this.font.lineHeight * titleScale) + 6;
        guiGraphics.text(this.font, devText, titleLeftX, devY, greenColor);

        java.time.LocalDate today = java.time.LocalDate.now();
        if (today.getMonthValue() == 1 && today.getDayOfMonth() == 1) {
            String newYearText = Component.translatable("text.damage-engine.new_year").getString();
            guiGraphics.text(this.font, newYearText, titleLeftX, devY + 11, 0xFFFFD166);
        }

        // Update status text at the bottom of the screen
        if (updateState != UpdateState.IDLE) {
            String statusText = "";
            int statusColor = 0xFFA0A0A0; // grey
            switch (updateState) {
                case CHECKING -> {
                    statusText = Component.translatable("text.damage-engine.checking_update").getString();
                    statusColor = 0xFFA0A0A0; // grey
                }
                case LATEST -> {
                    statusText = Component.translatable("text.damage-engine.update_latest", DamageEngineMeta.VERSION).getString();
                    statusColor = greenColor; // green
                }
                case OUTDATED -> {
                    statusText = Component.translatable("text.damage-engine.update_available", updateFoundVersion, DamageEngineMeta.VERSION).getString();
                    statusColor = 0xFFFFB74D; // orange
                }
                case ERROR -> {
                    statusText = Component.translatable("text.damage-engine.update_check_failed").getString();
                    statusColor = 0xFFFF7E7E; // red
                }
            }
            guiGraphics.centeredText(this.font, statusText, centerX, this.height - 30, statusColor);
        }

        // Render widgets + tooltips manually (avoid super.render() blur)
        for (var child : this.children()) {
            if (child instanceof AbstractWidget w) {
                w.extractRenderState(guiGraphics);
                // Tooltip is rendered automatically by the widget system in 1.21.11
            }
        }
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(parent);
    }

    private static class StyledButton extends AbstractWidget {
        private final Runnable onPress;

        public StyledButton(int x, int y, int width, int height, Component message, Runnable onPress) {
            super(x, y, width, height, message);
            this.onPress = onPress;
        }

        @Override
        public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean bl) {
            if (this.active && this.visible && event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
                if (this.isMouseOver(event.x(), event.y())) {
                    this.playDownSound(Minecraft.getInstance().getSoundManager());
                    this.onPress.run();
                    return true;
                }
            }
            return false;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor guiGraphics) {
            if (this.active && isHovered()) guiGraphics.requestCursor(mitama.configlib.client.gui.ConfigCursors.HAND);
            int bgColor = this.active ? 0x20000000 : 0x10000000;
            guiGraphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), bgColor);

            int borderColor;
            if (!this.active) {
                borderColor = 0xFF404040;
            } else if (isHovered()) {
                borderColor = 0xFFFFFFFF;
            } else {
                borderColor = 0xFFA0A0A0;
            }
            int x = getX(); int y = getY(); int w = getWidth(); int h = getHeight();
            guiGraphics.fill(x, y, x + w, y + 1, borderColor);
            guiGraphics.fill(x, y + h - 1, x + w, y + h, borderColor);
            guiGraphics.fill(x, y, x + 1, y + h, borderColor);
            guiGraphics.fill(x + w - 1, y, x + w, y + h, borderColor);

            int textColor = this.active ? 0xFFFFFFFF : 0xFF808080;
            guiGraphics.centeredText(Minecraft.getInstance().font, getMessage(), getX() + getWidth() / 2, getY() + (getHeight() - 8) / 2, textColor);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput builder) {
            this.defaultButtonNarrationText(builder);
        }
    }
}
