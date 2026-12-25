package com.griffin.veinminerplus.gui;

import com.griffin.veinminerplus.AlwaysOnController;
import com.griffin.veinminerplus.VeinminerPlusConfig;
import com.griffin.veinminerplus.VeinminerPlusConfig.PresetEntry;
import de.miraculixx.veinminer.data.TriState;
import de.miraculixx.veinminer.data.VeinminerSettings;
import de.miraculixx.veinminer.pattern.PatternType;
import de.miraculixx.veinminerClient.config.PatternConfigScreen;
import de.miraculixx.veinminerClient.network.NetworkManager;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class VeinminerPlusScreen extends Screen {
    private enum Tab {
        ALWAYS_ON("Always-On"),
        PRESETS("Presets"),
        SERVER_HUD("Server & HUD");

        final String label;
        Tab(String label) { this.label = label; }
    }

    private static final int PANEL_W = 420;
    private static final int BG_CARD = 0xCC121418;
    private static final int BG_ROW = 0xAA1C2026;
    private static final int BORDER_SUBTLE = 0x55FFFFFF;
    private static final int ACCENT_GREEN = 0xFF4ADE80;
    private static final int TEXT_PRIMARY = 0xFFF4F4F5;
    private static final int TEXT_MUTED = 0xFFA1A1AA;

    private final Screen parent;
    private Tab currentTab = Tab.ALWAYS_ON;
    private PresetEntry editingPreset = null;

    // Local mirror of server settings so buttons update immediately on click
    private boolean srvLoaded = false;
    private int srvMaxChain = 100;
    private boolean srvNeedTool = true;
    private boolean srvMergeDrops = false;
    private boolean srvDurability = true;
    private TriState srvSneak = TriState.OFF;
    private boolean srvAllBlocks = false;

    public VeinminerPlusScreen(Screen parent) {
        super(Component.literal("Veinminer Plus"));
        this.parent = parent;
    }

    private int panelLeft() {
        return (this.width - panelWidth()) / 2;
    }

    private int panelWidth() {
        return Math.min(PANEL_W, this.width - 24);
    }

    private void loadServerSnapshot() {
        if (srvLoaded) return;
        srvLoaded = true;
        VeinminerSettings s = NetworkManager.INSTANCE.getSettings();
        if (s != null) {
            srvMaxChain = s.getMaxChain();
            srvNeedTool = s.getNeedCorrectTool();
            srvMergeDrops = s.getMergeItemDrops();
            srvDurability = s.getDecreaseDurability();
            srvSneak = s.getMustSneak();
            srvAllBlocks = s.getClient().getAllBlocks();
        }
    }

    @Override
    protected void init() {
        this.clearWidgets();
        loadServerSnapshot();

        int left = panelLeft();
        int pw = panelWidth();
        int tabGap = 6;
        int tabW = (pw - tabGap * 2) / 3;

        Tab[] tabs = Tab.values();
        for (int i = 0; i < tabs.length; i++) {
            Tab t = tabs[i];
            boolean selected = t == currentTab;
            Button btn = Button.builder(
                    Component.literal(t.label).withStyle(selected ? ChatFormatting.GREEN : ChatFormatting.GRAY),
                    b -> {
                        currentTab = t;
                        editingPreset = null;
                        init();
                    }).bounds(left + i * (tabW + tabGap), 34, tabW, 20).build();
            btn.active = !selected;
            addRenderableWidget(btn);
        }

        int contentTop = 64;
        switch (currentTab) {
            case ALWAYS_ON -> buildAlwaysOnTab(left, pw, contentTop);
            case PRESETS -> buildPresetsTab(left, pw, contentTop);
            case SERVER_HUD -> buildServerHudTab(left, pw, contentTop);
        }

        int footerY = this.height - 28;
        addRenderableWidget(Button.builder(Component.literal("Original UI"), b -> {
            saveAndSync();
            Minecraft.getInstance().gui.setScreen(new PatternConfigScreen(this));
        }).bounds(left, footerY, 96, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(left + pw - 90, footerY, 90, 20).build());
    }

    private void buildAlwaysOnTab(int left, int pw, int top) {
        VeinminerPlusConfig cfg = VeinminerPlusConfig.get();
        int btnX = left + pw - 84;

        addRenderableWidget(Button.builder(onOff(cfg.alwaysTrees), b -> {
            cfg.alwaysTrees = !cfg.alwaysTrees;
            saveAndSync();
            init();
        }).bounds(btnX, top + 12, 74, 20).build());

        addRenderableWidget(Button.builder(onOff(cfg.alwaysOres), b -> {
            cfg.alwaysOres = !cfg.alwaysOres;
            saveAndSync();
            init();
        }).bounds(btnX, top + 64, 74, 20).build());

        addRenderableWidget(Button.builder(onOff(cfg.requireCrouch), b -> {
            cfg.requireCrouch = !cfg.requireCrouch;
            saveAndSync();
            init();
        }).bounds(btnX, top + 116, 74, 20).build());
    }

    private void buildPresetsTab(int left, int pw, int top) {
        VeinminerPlusConfig cfg = VeinminerPlusConfig.get();
        if (editingPreset != null) {
            buildPresetEditor(left, pw, top, editingPreset);
            return;
        }

        // Compact 2-column grid fits all 7 presets on one screen without pagination
        int gap = 6;
        int colW = (pw - gap) / 2;
        int rowH = 38;
        List<PresetEntry> presets = cfg.presets;

        for (int i = 0; i < presets.size(); i++) {
            PresetEntry p = presets.get(i);
            int col = i % 2;
            int row = i / 2;
            int x = left + col * (colW + gap);
            int y = top + row * rowH;

            addRenderableWidget(Button.builder(Component.literal("Edit"), b -> {
                editingPreset = p;
                init();
            }).bounds(x + colW - 76, y + 7, 34, 20).build());

            addRenderableWidget(Button.builder(onOff(p.enabled), b -> {
                p.enabled = !p.enabled;
                if (p.enabled && (cfg.activePresetId == null || cfg.activePresetId.isEmpty())) {
                    cfg.activePresetId = p.id;
                }
                saveAndSync();
                init();
            }).bounds(x + colW - 39, y + 7, 34, 20).build());
        }
    }

    private void buildPresetEditor(int left, int pw, int top, PresetEntry p) {
        VeinminerPlusConfig cfg = VeinminerPlusConfig.get();
        int ctrlX = left + pw - 130;
        int y = top + 30;

        addRenderableWidget(Button.builder(onOff(p.enabled), b -> {
            p.enabled = !p.enabled;
            saveAndSync();
            init();
        }).bounds(ctrlX, y, 120, 20).build());
        y += 26;

        addRenderableWidget(Button.builder(Component.literal(p.filter.label), b -> {
            p.filter = p.filter.next();
            saveAndSync();
            init();
        }).bounds(ctrlX - 40, y, 160, 20).build());
        y += 26;

        if (p.type != PatternType.NORMAL) {
            addStepper(ctrlX, y, () -> p.width = Math.max(1, p.width - 1), () -> p.width = Math.min(5, p.width + 1));
            y += 24;
            addStepper(ctrlX, y, () -> p.height = Math.max(1, p.height - 1), () -> p.height = Math.min(5, p.height + 1));
            y += 24;
        }

        if (p.type == PatternType.TUNNEL || p.type == PatternType.STAIRS) {
            addStepper(ctrlX, y, () -> p.depth = Math.max(1, p.depth - 1), () -> p.depth = Math.min(16, p.depth + 1));
            y += 24;
        }

        if (p.type == PatternType.STAIRS) {
            addRenderableWidget(Button.builder(Component.literal(p.stairsUp ? "Up" : "Down"), b -> {
                p.stairsUp = !p.stairsUp;
                saveAndSync();
                init();
            }).bounds(ctrlX, y, 120, 20).build());
            y += 24;
        }

        int actionY = Math.min(this.height - 56, y + 6);
        addRenderableWidget(Button.builder(Component.literal("< Back"), b -> {
            editingPreset = null;
            init();
        }).bounds(left + 8, actionY, 90, 20).build());

        Button selectBtn = Button.builder(Component.literal("Set Active"), b -> {
            p.enabled = true;
            cfg.activePresetId = p.id;
            saveAndSync();
            AlwaysOnController.showToast("Active Preset", p.name);
            init();
        }).bounds(left + pw - 108, actionY, 100, 20).build();
        selectBtn.active = !p.id.equals(cfg.activePresetId) || !p.enabled;
        addRenderableWidget(selectBtn);
    }

    private void addStepper(int ctrlX, int y, Runnable onMinus, Runnable onPlus) {
        addRenderableWidget(Button.builder(Component.literal("-"), b -> {
            onMinus.run();
            saveAndSync();
            init();
        }).bounds(ctrlX, y, 24, 20).build());
        addRenderableWidget(Button.builder(Component.literal("+"), b -> {
            onPlus.run();
            saveAndSync();
            init();
        }).bounds(ctrlX + 96, y, 24, 20).build());
    }

    private void buildServerHudTab(int left, int pw, int top) {
        VeinminerPlusConfig cfg = VeinminerPlusConfig.get();
        int halfW = (pw - 24) / 2;
        int col1 = left + 8;
        int col2 = left + 16 + halfW;

        addRenderableWidget(Button.builder(
                Component.literal("Crosshair Icon: ").append(
                        Component.literal(cfg.hideCrosshairIcon ? "Hidden" : "Shown")
                                .withStyle(cfg.hideCrosshairIcon ? ChatFormatting.GREEN : ChatFormatting.YELLOW)
                ),
                b -> {
                    cfg.hideCrosshairIcon = !cfg.hideCrosshairIcon;
                    saveAndSync();
                    init();
                }).bounds(col1, top + 16, halfW, 20).build());

        addRenderableWidget(Button.builder(
                Component.literal("Toasts: ").append(onOff(cfg.showToastNotifications)),
                b -> {
                    cfg.showToastNotifications = !cfg.showToastNotifications;
                    saveAndSync();
                    init();
                }).bounds(col2, top + 16, halfW, 20).build());

        int srvY = top + 62;
        addRenderableWidget(Button.builder(
                Component.literal("Enable All Blocks & Client Presets (One-Click)").withStyle(ChatFormatting.GREEN),
                b -> {
                    AlwaysOnController.sendServerCommand("veinminer settings client allBlocks true");
                    AlwaysOnController.sendServerCommand("veinminer settings client allowClientGroups true");
                    srvAllBlocks = true;
                    AlwaysOnController.showToast("Server Synced", "Enabled allBlocks & client presets");
                    init();
                }).bounds(col1, srvY, pw - 16, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Max Blocks: " + srvMaxChain), b -> {
            srvMaxChain = switch (srvMaxChain) {
                case 32 -> 64;
                case 64 -> 100;
                case 100 -> 128;
                case 128 -> 256;
                default -> 32;
            };
            AlwaysOnController.sendServerCommand("veinminer settings maxChain " + srvMaxChain);
            AlwaysOnController.showToast("Server Setting", "Max Blocks -> " + srvMaxChain);
            init();
        }).bounds(col1, srvY + 26, halfW, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Need Tool: ").append(onOff(srvNeedTool)), b -> {
            srvNeedTool = !srvNeedTool;
            AlwaysOnController.sendServerCommand("veinminer settings needCorrectTool " + srvNeedTool);
            AlwaysOnController.showToast("Server Setting", "Need Tool -> " + (srvNeedTool ? "ON" : "OFF"));
            init();
        }).bounds(col2, srvY + 26, halfW, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Merge Drops: ").append(onOff(srvMergeDrops)), b -> {
            srvMergeDrops = !srvMergeDrops;
            AlwaysOnController.sendServerCommand("veinminer settings mergeItemDrops " + srvMergeDrops);
            AlwaysOnController.showToast("Server Setting", "Merge Drops -> " + (srvMergeDrops ? "ON" : "OFF"));
            init();
        }).bounds(col1, srvY + 52, halfW, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Durability: ").append(onOff(srvDurability)), b -> {
            srvDurability = !srvDurability;
            AlwaysOnController.sendServerCommand("veinminer settings decreaseDurability " + srvDurability);
            AlwaysOnController.showToast("Server Setting", "Durability -> " + (srvDurability ? "ON" : "OFF"));
            init();
        }).bounds(col2, srvY + 52, halfW, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Server Must Sneak: " + srvSneak.name()), b -> {
            srvSneak = switch (srvSneak) {
                case OFF -> TriState.ON;
                case ON -> TriState.INVERTED;
                case INVERTED -> TriState.OFF;
            };
            AlwaysOnController.sendServerCommand("veinminer settings mustSneak " + srvSneak.name().toLowerCase());
            AlwaysOnController.showToast("Server Setting", "Must Sneak -> " + srvSneak.name());
            init();
        }).bounds(col1, srvY + 78, pw - 16, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int left = panelLeft();
        int pw = panelWidth();

        graphics.fill(left - 8, 10, left + pw + 8, this.height - 6, BG_CARD);
        graphics.fill(left - 8, 10, left + pw + 8, 12, ACCENT_GREEN);

        graphics.text(this.font, Component.literal("Veinminer Plus").withStyle(ChatFormatting.BOLD), left, 18, TEXT_PRIMARY);
        boolean connected = NetworkManager.INSTANCE.isVeinminerActive();
        Component statusCmp = Component.literal(connected ? "Connected" : "Offline / No Server Mod");
        graphics.text(this.font, statusCmp, left + pw - this.font.width(statusCmp), 18, connected ? ACCENT_GREEN : 0xFFF87171);

        int contentTop = 64;
        switch (currentTab) {
            case ALWAYS_ON -> renderAlwaysOnContent(graphics, left, pw, contentTop);
            case PRESETS -> renderPresetsContent(graphics, left, pw, contentTop);
            case SERVER_HUD -> renderServerHudContent(graphics, left, pw, contentTop);
        }

        super.extractRenderState(graphics);
    }

    private void renderAlwaysOnContent(GuiGraphicsExtractor g, int left, int pw, int top) {
        drawCardRow(g, left, top, pw, 44,
                "Always-On Trees & Mushrooms",
                "All logs, crimson/warped stems & giant mushrooms. No toggle needed.");
        drawCardRow(g, left, top + 52, pw, 44,
                "Always-On All Ores",
                "Every ore + Ancient Debris. Works with Fortune & Silk Touch.");
        drawCardRow(g, left, top + 104, pw, 44,
                "Require Crouch",
                "Applies to Always-On trees/ores and all toggled presets.");
    }

    private void renderPresetsContent(GuiGraphicsExtractor g, int left, int pw, int top) {
        VeinminerPlusConfig cfg = VeinminerPlusConfig.get();
        if (editingPreset != null) {
            renderPresetEditorContent(g, left, pw, top, editingPreset);
            return;
        }

        int gap = 6;
        int colW = (pw - gap) / 2;
        int rowH = 38;
        List<PresetEntry> presets = cfg.presets;

        for (int i = 0; i < presets.size(); i++) {
            PresetEntry p = presets.get(i);
            int x = left + (i % 2) * (colW + gap);
            int y = top + (i / 2) * rowH;
            g.fill(x, y, x + colW, y + 34, BG_ROW);
            if (p.enabled && p.id.equals(cfg.activePresetId)) {
                g.fill(x, y, x + 3, y + 34, ACCENT_GREEN);
            }
            g.text(this.font, Component.literal(p.name), x + 8, y + 6, p.enabled ? TEXT_PRIMARY : TEXT_MUTED);
            g.text(this.font, Component.literal(p.summary()), x + 8, y + 19, TEXT_MUTED);
        }
    }

    private void renderPresetEditorContent(GuiGraphicsExtractor g, int left, int pw, int top, PresetEntry p) {
        g.fill(left, top, left + pw, top + 24, BG_ROW);
        g.fill(left, top, left + 3, top + 24, ACCENT_GREEN);
        g.text(this.font, Component.literal("Editing: " + p.name).withStyle(ChatFormatting.BOLD), left + 10, top + 8, TEXT_PRIMARY);

        int ctrlX = left + pw - 130;
        int y = top + 30;

        g.text(this.font, Component.literal("Enabled"), left + 10, y + 6, TEXT_PRIMARY);
        y += 26;
        g.text(this.font, Component.literal("Blocks"), left + 10, y + 6, TEXT_PRIMARY);
        y += 26;

        if (p.type != PatternType.NORMAL) {
            drawCenteredValue(g, "Width", p.width, left + 10, ctrlX, y + 6);
            y += 24;
            drawCenteredValue(g, "Height", p.height, left + 10, ctrlX, y + 6);
            y += 24;
        }

        if (p.type == PatternType.TUNNEL || p.type == PatternType.STAIRS) {
            drawCenteredValue(g, "Depth", p.depth, left + 10, ctrlX, y + 6);
            y += 24;
        }

        if (p.type == PatternType.STAIRS) {
            g.text(this.font, Component.literal("Direction"), left + 10, y + 6, TEXT_PRIMARY);
        }
    }

    private void drawCenteredValue(GuiGraphicsExtractor g, String label, int val, int labelX, int ctrlX, int y) {
        g.text(this.font, Component.literal(label), labelX, y, TEXT_PRIMARY);
        Component v = Component.literal(String.valueOf(val));
        g.text(this.font, v, ctrlX + 60 - this.font.width(v) / 2, y, TEXT_PRIMARY);
    }

    private void renderServerHudContent(GuiGraphicsExtractor g, int left, int pw, int top) {
        g.text(this.font, Component.literal("HUD & Notifications").withStyle(ChatFormatting.BOLD), left + 8, top + 2, TEXT_PRIMARY);
        g.text(this.font, Component.literal("Server Settings (via /veinminer)").withStyle(ChatFormatting.BOLD), left + 8, top + 46, TEXT_PRIMARY);

        Component stateCmp = Component.literal(srvAllBlocks ? "All blocks enabled" : "Server restricts blocks");
        g.text(this.font, stateCmp, left + pw - 8 - this.font.width(stateCmp), top + 46, srvAllBlocks ? ACCENT_GREEN : 0xFFFBBF24);

        g.text(this.font, Component.literal("Server buttons run /veinminer commands (needs OP or Singleplayer)."),
                left + 8, top + 166, TEXT_MUTED);
    }

    private void drawCardRow(GuiGraphicsExtractor g, int x, int y, int w, int h, String title, String subtitle) {
        g.fill(x, y, x + w, y + h, BG_ROW);
        g.fill(x, y + h - 1, x + w, y + h, BORDER_SUBTLE);
        g.text(this.font, Component.literal(title).withStyle(ChatFormatting.BOLD), x + 10, y + 9, TEXT_PRIMARY);
        g.text(this.font, Component.literal(subtitle), x + 10, y + 23, TEXT_MUTED);
    }

    private static Component onOff(boolean on) {
        return Component.literal(on ? "ON" : "OFF")
                .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    private void saveAndSync() {
        VeinminerPlusConfig.save();
        VeinminerPlusConfig.get().syncToVeinminerClient();
    }

    @Override
    public void onClose() {
        saveAndSync();
        Minecraft.getInstance().gui.setScreen(parent);
    }
}
