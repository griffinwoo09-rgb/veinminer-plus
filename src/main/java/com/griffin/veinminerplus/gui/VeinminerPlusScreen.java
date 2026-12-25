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
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class VeinminerPlusScreen extends Screen {
    private enum Tab {
        GENERAL("General"),
        PRESETS("Presets"),
        SERVER("Server (OP)");

        final String label;
        Tab(String label) { this.label = label; }
    }

    private static final int MAX_PANEL_W = 440;
    private static final int BG_CARD = 0xD8111317;
    private static final int BG_ROW = 0xCC1B1F26;
    private static final int ACCENT_GREEN = 0xFF4ADE80;
    private static final int TEXT_PRIMARY = 0xFFF4F4F5;
    private static final int TEXT_MUTED = 0xFFA1A1AA;

    private final Screen parent;
    private Tab currentTab = Tab.GENERAL;
    private PresetEntry editingPreset = null;
    private EditBox nameBox = null;
    private int listPage = 0;

    private boolean srvLoaded = false;
    private int srvMaxChain = 100;
    private int srvCooldown = 20;
    private boolean srvNeedTool = true;
    private boolean srvMergeDrops = false;
    private boolean srvDurability = true;
    private TriState srvSneak = TriState.OFF;
    private boolean srvAllBlocks = false;

    public VeinminerPlusScreen(Screen parent) {
        super(Component.literal("Veinminer Plus"));
        this.parent = parent;
    }

    private int panelWidth() {
        return Math.min(MAX_PANEL_W, this.width - 20);
    }

    private int panelLeft() {
        return (this.width - panelWidth()) / 2;
    }

    private void loadServerSnapshot() {
        if (srvLoaded) return;
        srvLoaded = true;
        VeinminerSettings s = NetworkManager.INSTANCE.getSettings();
        if (s != null) {
            srvMaxChain = s.getMaxChain();
            srvCooldown = s.getCooldown();
            srvNeedTool = s.getNeedCorrectTool();
            srvMergeDrops = s.getMergeItemDrops();
            srvDurability = s.getDecreaseDurability();
            srvSneak = s.getMustSneak();
            srvAllBlocks = s.getClient().getAllBlocks();
        }
    }

    private int rowsPerPage(int top, int rowHeight, int totalRows) {
        int usable = (this.height - 36) - top;
        int fitAll = usable / rowHeight;
        if (fitAll >= totalRows) return totalRows;
        return Math.max(1, (usable - 24) / rowHeight);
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
                        listPage = 0;
                        init();
                    }).bounds(left + i * (tabW + tabGap), 30, tabW, 20).build();
            btn.active = !selected;
            addRenderableWidget(btn);
        }

        int contentTop = 58;
        switch (currentTab) {
            case GENERAL -> buildGeneralTab(left, pw, contentTop);
            case PRESETS -> buildPresetsTab(left, pw, contentTop);
            case SERVER -> buildServerTab(left, pw, contentTop);
        }

        int footerY = this.height - 26;
        addRenderableWidget(Button.builder(Component.literal("Original UI"), b -> {
            saveAndSync();
            Minecraft.getInstance().gui.setScreen(new PatternConfigScreen(this));
        }).bounds(left, footerY, 82, 20).build());

        if (currentTab == Tab.PRESETS && editingPreset == null) {
            addRenderableWidget(Button.builder(Component.literal("+ New").withStyle(ChatFormatting.GREEN), b -> {
                VeinminerPlusConfig cfg = VeinminerPlusConfig.get();
                String id = "vmp_custom_" + System.currentTimeMillis();
                PresetEntry created = new PresetEntry(
                        id, "Custom " + (cfg.presets.size() + 1), true,
                        PatternType.TUNNEL, 2, 2, 1, false,
                        VeinminerPlusConfig.BlockFilterMode.EVERYTHING, "minecraft:iron_pickaxe"
                );
                cfg.presets.add(created);
                editingPreset = created;
                saveAndSync();
                init();
            }).bounds(left + 88, footerY, 64, 20).build());

            addRenderableWidget(Button.builder(Component.literal("Reset"), b -> {
                VeinminerPlusConfig cfg = VeinminerPlusConfig.get();
                cfg.presets = VeinminerPlusConfig.defaultPresets();
                cfg.activePresetId = VeinminerPlusConfig.OFF_PRESET_ID;
                listPage = 0;
                saveAndSync();
                AlwaysOnController.showToast("Presets Reset", "Restored default presets");
                init();
            }).bounds(left + 158, footerY, 56, 20).build());
        }

        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(left + pw - 80, footerY, 80, 20).build());
    }

    private void buildGeneralTab(int left, int pw, int top) {
        VeinminerPlusConfig cfg = VeinminerPlusConfig.get();
        int rowH = 38;
        int perPage = rowsPerPage(top, rowH, 5);
        int maxPage = Math.max(0, (5 - 1) / perPage);
        if (listPage > maxPage) listPage = maxPage;

        int start = listPage * perPage;
        int end = Math.min(5, start + perPage);
        int btnX = left + pw - 74;

        for (int i = start; i < end; i++) {
            int y = top + (i - start) * rowH + 7;
            switch (i) {
                case 0 -> addRenderableWidget(Button.builder(onOff(cfg.alwaysTrees), b -> {
                    cfg.alwaysTrees = !cfg.alwaysTrees;
                    saveAndSync();
                    init();
                }).bounds(btnX, y, 66, 20).build());
                case 1 -> addRenderableWidget(Button.builder(onOff(cfg.alwaysOres), b -> {
                    cfg.alwaysOres = !cfg.alwaysOres;
                    saveAndSync();
                    init();
                }).bounds(btnX, y, 66, 20).build());
                case 2 -> addRenderableWidget(Button.builder(onOff(cfg.requireCrouch), b -> {
                    cfg.requireCrouch = !cfg.requireCrouch;
                    saveAndSync();
                    init();
                }).bounds(btnX, y, 66, 20).build());
                case 3 -> addRenderableWidget(Button.builder(
                        Component.literal(cfg.hideCrosshairIcon ? "Hidden" : "Shown")
                                .withStyle(cfg.hideCrosshairIcon ? ChatFormatting.GREEN : ChatFormatting.YELLOW),
                        b -> {
                            cfg.hideCrosshairIcon = !cfg.hideCrosshairIcon;
                            saveAndSync();
                            init();
                        }).bounds(btnX, y, 66, 20).build());
                case 4 -> addRenderableWidget(Button.builder(onOff(cfg.showToastNotifications), b -> {
                    cfg.showToastNotifications = !cfg.showToastNotifications;
                    saveAndSync();
                    init();
                }).bounds(btnX, y, 66, 20).build());
            }
        }
        addPageNavIfNeeded(left, pw, top + perPage * rowH + 2, maxPage);
    }

    private void buildPresetsTab(int left, int pw, int top) {
        VeinminerPlusConfig cfg = VeinminerPlusConfig.get();
        if (editingPreset != null) {
            buildPresetEditor(left, pw, top, editingPreset);
            return;
        }

        List<PresetEntry> presets = cfg.presets;
        int rowH = 34;
        int perPage = rowsPerPage(top, rowH, presets.size());
        int maxPage = Math.max(0, (presets.size() - 1) / perPage);
        if (listPage > maxPage) listPage = maxPage;

        int start = listPage * perPage;
        int end = Math.min(presets.size(), start + perPage);

        for (int i = start; i < end; i++) {
            PresetEntry p = presets.get(i);
            int y = top + (i - start) * rowH + 5;

            addRenderableWidget(Button.builder(Component.literal("Edit"), b -> {
                editingPreset = p;
                init();
            }).bounds(left + pw - 102, y, 44, 20).build());

            addRenderableWidget(Button.builder(onOff(p.enabled), b -> {
                p.enabled = !p.enabled;
                if (p.enabled && (cfg.activePresetId == null || cfg.activePresetId.isEmpty())) {
                    cfg.activePresetId = p.id;
                }
                saveAndSync();
                init();
            }).bounds(left + pw - 54, y, 46, 20).build());
        }
        addPageNavIfNeeded(left, pw, top + perPage * rowH + 2, maxPage);
    }

    private void buildPresetEditor(int left, int pw, int top, PresetEntry p) {
        VeinminerPlusConfig cfg = VeinminerPlusConfig.get();
        int ctrlX = left + pw - 134;
        int y = top + 28;

        // Name input box
        nameBox = new EditBox(this.font, ctrlX - 26, y, 152, 18, Component.literal("Name"));
        nameBox.setMaxLength(24);
        nameBox.setValue(p.name != null ? p.name : "");
        nameBox.setResponder(val -> {
            String trimmed = val.trim();
            if (!trimmed.isEmpty()) {
                p.name = trimmed;
            }
        });
        addRenderableWidget(nameBox);
        y += 24;

        // Shape type + Enabled side by side
        addRenderableWidget(Button.builder(Component.literal(p.type.name()), b -> {
            PatternType[] types = PatternType.values();
            p.type = types[(p.type.ordinal() + 1) % types.length];
            saveAndSync();
            init();
        }).bounds(ctrlX - 26, y, 86, 20).build());

        addRenderableWidget(Button.builder(onOff(p.enabled), b -> {
            p.enabled = !p.enabled;
            saveAndSync();
            init();
        }).bounds(ctrlX + 64, y, 62, 20).build());
        y += 24;

        // Block filter
        addRenderableWidget(Button.builder(Component.literal(p.filter.label), b -> {
            p.filter = p.filter.next();
            saveAndSync();
            init();
        }).bounds(ctrlX - 26, y, 152, 20).build());
        y += 24;

        // Icon from held item
        addRenderableWidget(Button.builder(Component.literal("Use Held Item"), b -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                ItemStack held = mc.player.getMainHandItem();
                if (!held.isEmpty()) {
                    p.icon = BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
                    saveAndSync();
                    AlwaysOnController.showToast("Icon Updated", p.name + " -> " + held.getHoverName().getString());
                    init();
                } else {
                    AlwaysOnController.showToast("Hold an Item", "Hold any item in your hand first");
                }
            }
        }).bounds(ctrlX - 26, y, 152, 20).build());
        y += 24;

        if (p.type != PatternType.NORMAL) {
            addStepper(ctrlX, y, () -> p.width = Math.max(1, p.width - 1), () -> p.width = Math.min(5, p.width + 1));
            y += 24;
            addStepper(ctrlX, y, () -> p.height = Math.max(1, p.height - 1), () -> p.height = Math.min(5, p.height + 1));
            y += 24;
        }

        if (p.type == PatternType.TUNNEL || p.type == PatternType.STAIRS || p.type == PatternType.FLAT) {
            addStepper(ctrlX, y, () -> p.depth = Math.max(1, p.depth - 1), () -> p.depth = Math.min(16, p.depth + 1));
            y += 24;
        }

        if (p.type == PatternType.STAIRS) {
            addRenderableWidget(Button.builder(Component.literal(p.stairsUp ? "Up" : "Down"), b -> {
                p.stairsUp = !p.stairsUp;
                saveAndSync();
                init();
            }).bounds(ctrlX, y, 126, 20).build());
            y += 24;
        }

        int actionY = Math.min(this.height - 52, y + 4);
        addRenderableWidget(Button.builder(Component.literal("< Back"), b -> {
            editingPreset = null;
            saveAndSync();
            init();
        }).bounds(left + 8, actionY, 74, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Delete").withStyle(ChatFormatting.RED), b -> {
            cfg.presets.remove(p);
            if (p.id.equals(cfg.activePresetId)) {
                cfg.activePresetId = VeinminerPlusConfig.OFF_PRESET_ID;
            }
            editingPreset = null;
            saveAndSync();
            init();
        }).bounds(left + 88, actionY, 64, 20).build());

        Button selectBtn = Button.builder(Component.literal("Set Active"), b -> {
            p.enabled = true;
            cfg.activePresetId = p.id;
            cfg.lastNonOffPresetId = p.id;
            saveAndSync();
            AlwaysOnController.showToast("Active Preset", p.name);
            init();
        }).bounds(left + pw - 96, actionY, 88, 20).build();
        selectBtn.active = !p.id.equals(cfg.activePresetId) || !p.enabled;
        addRenderableWidget(selectBtn);
    }

    private void buildServerTab(int left, int pw, int top) {
        int rowH = 36;
        int totalRows = 7;
        int perPage = rowsPerPage(top, rowH, totalRows);
        int maxPage = Math.max(0, (totalRows - 1) / perPage);
        if (listPage > maxPage) listPage = maxPage;

        int start = listPage * perPage;
        int end = Math.min(totalRows, start + perPage);
        int btnX = left + pw - 86;

        for (int i = start; i < end; i++) {
            int y = top + (i - start) * rowH + 6;
            switch (i) {
                case 0 -> addRenderableWidget(Button.builder(
                        Component.literal(srvAllBlocks && srvCooldown == 0 ? "Ready" : "Apply")
                                .withStyle(srvAllBlocks && srvCooldown == 0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW),
                        b -> {
                            AlwaysOnController.sendServerCommand("veinminer settings client allBlocks true");
                            AlwaysOnController.sendServerCommand("veinminer settings client allowClientGroups true");
                            AlwaysOnController.sendServerCommand("veinminer settings cooldown 0");
                            srvAllBlocks = true;
                            srvCooldown = 0;
                            AlwaysOnController.showToast("Server Synced", "All blocks enabled & cooldown set to 0");
                            init();
                        }).bounds(btnX, y, 78, 20).build());
                case 1 -> addRenderableWidget(Button.builder(Component.literal(srvCooldown + " ticks"), b -> {
                    srvCooldown = switch (srvCooldown) {
                        case 0 -> 5;
                        case 5 -> 10;
                        case 10 -> 20;
                        default -> 0;
                    };
                    AlwaysOnController.sendServerCommand("veinminer settings cooldown " + srvCooldown);
                    AlwaysOnController.showToast("Server Setting", "Cooldown -> " + srvCooldown + " ticks");
                    init();
                }).bounds(btnX, y, 78, 20).build());
                case 2 -> addRenderableWidget(Button.builder(Component.literal(String.valueOf(srvMaxChain)), b -> {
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
                }).bounds(btnX, y, 78, 20).build());
                case 3 -> addRenderableWidget(Button.builder(onOff(srvNeedTool), b -> {
                    srvNeedTool = !srvNeedTool;
                    AlwaysOnController.sendServerCommand("veinminer settings needCorrectTool " + srvNeedTool);
                    AlwaysOnController.showToast("Server Setting", "Require Tool -> " + (srvNeedTool ? "ON" : "OFF"));
                    init();
                }).bounds(btnX, y, 78, 20).build());
                case 4 -> addRenderableWidget(Button.builder(onOff(srvMergeDrops), b -> {
                    srvMergeDrops = !srvMergeDrops;
                    AlwaysOnController.sendServerCommand("veinminer settings mergeItemDrops " + srvMergeDrops);
                    AlwaysOnController.showToast("Server Setting", "Merge Drops -> " + (srvMergeDrops ? "ON" : "OFF"));
                    init();
                }).bounds(btnX, y, 78, 20).build());
                case 5 -> addRenderableWidget(Button.builder(onOff(srvDurability), b -> {
                    srvDurability = !srvDurability;
                    AlwaysOnController.sendServerCommand("veinminer settings decreaseDurability " + srvDurability);
                    AlwaysOnController.showToast("Server Setting", "Durability -> " + (srvDurability ? "ON" : "OFF"));
                    init();
                }).bounds(btnX, y, 78, 20).build());
                case 6 -> addRenderableWidget(Button.builder(Component.literal(srvSneak.name()), b -> {
                    srvSneak = switch (srvSneak) {
                        case OFF -> TriState.ON;
                        case ON -> TriState.INVERTED;
                        case INVERTED -> TriState.OFF;
                    };
                    AlwaysOnController.sendServerCommand("veinminer settings mustSneak " + srvSneak.name().toLowerCase());
                    AlwaysOnController.showToast("Server Setting", "Server Sneak -> " + srvSneak.name());
                    init();
                }).bounds(btnX, y, 78, 20).build());
            }
        }
        addPageNavIfNeeded(left, pw, top + perPage * rowH + 2, maxPage);
    }

    private void addPageNavIfNeeded(int left, int pw, int y, int maxPage) {
        if (maxPage <= 0) return;
        Button prev = Button.builder(Component.literal("< Prev"), b -> {
            listPage--;
            init();
        }).bounds(left, y, 60, 18).build();
        prev.active = listPage > 0;
        addRenderableWidget(prev);

        Button next = Button.builder(Component.literal("Next >"), b -> {
            listPage++;
            init();
        }).bounds(left + pw - 60, y, 60, 18).build();
        next.active = listPage < maxPage;
        addRenderableWidget(next);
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
        }).bounds(ctrlX + 102, y, 24, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int left = panelLeft();
        int pw = panelWidth();

        graphics.fill(left - 8, 8, left + pw + 8, this.height - 4, BG_CARD);
        graphics.fill(left - 8, 8, left + pw + 8, 10, ACCENT_GREEN);

        graphics.text(this.font, Component.literal("Veinminer Plus").withStyle(ChatFormatting.BOLD), left, 15, TEXT_PRIMARY);
        boolean connected = NetworkManager.INSTANCE.isVeinminerActive();
        Component status = Component.literal(connected ? "Connected" : "No Server Mod");
        graphics.text(this.font, status, left + pw - this.font.width(status), 15, connected ? ACCENT_GREEN : 0xFFF87171);

        int contentTop = 58;
        switch (currentTab) {
            case GENERAL -> renderGeneralContent(graphics, left, pw, contentTop);
            case PRESETS -> renderPresetsContent(graphics, left, pw, contentTop);
            case SERVER -> renderServerContent(graphics, left, pw, contentTop);
        }

        super.extractRenderState(graphics);
    }

    private void renderGeneralContent(GuiGraphicsExtractor g, int left, int pw, int top) {
        String[][] rows = {
                {"Always-On Trees & Mushrooms", "Natural logs, nether stems & whole mushrooms. Replant mod handles leaves."},
                {"Always-On All Ores", "Mines every ore + Ancient Debris automatically. Keeps Fortune & Silk Touch."},
                {"Require Crouch (You Only)", "Only veinmine while sneaking. Applies to Always-On and all presets."},
                {"Crosshair Icon", "Hides Veinminer's small tool icon next to your crosshair."},
                {"Top-Right Toast Popups", "Shows a brief popup when you toggle Veinminer or switch presets."}
        };
        int rowH = 38;
        int perPage = rowsPerPage(top, rowH, rows.length);
        int start = listPage * perPage;
        int end = Math.min(rows.length, start + perPage);
        int maxTextW = pw - 92;

        for (int i = start; i < end; i++) {
            int y = top + (i - start) * rowH;
            drawRow(g, left, y, pw, 34, false, rows[i][0], rows[i][1], maxTextW);
        }
    }

    private void renderPresetsContent(GuiGraphicsExtractor g, int left, int pw, int top) {
        VeinminerPlusConfig cfg = VeinminerPlusConfig.get();
        if (editingPreset != null) {
            renderPresetEditorContent(g, left, pw, top, editingPreset);
            return;
        }

        List<PresetEntry> presets = cfg.presets;
        int rowH = 34;
        int perPage = rowsPerPage(top, rowH, presets.size());
        int start = listPage * perPage;
        int end = Math.min(presets.size(), start + perPage);
        int maxTextW = pw - 118;

        for (int i = start; i < end; i++) {
            PresetEntry p = presets.get(i);
            int y = top + (i - start) * rowH;
            boolean active = p.enabled && p.id.equals(cfg.activePresetId);
            drawRow(g, left, y, pw, 30, active, p.name, p.summary(), maxTextW);
        }
    }

    private void renderPresetEditorContent(GuiGraphicsExtractor g, int left, int pw, int top, PresetEntry p) {
        g.fill(left, top, left + pw, top + 22, BG_ROW);
        g.fill(left, top, left + 3, top + 22, ACCENT_GREEN);
        g.text(this.font, Component.literal("Editing: " + p.name).withStyle(ChatFormatting.BOLD), left + 10, top + 7, TEXT_PRIMARY);

        int ctrlX = left + pw - 134;
        int y = top + 28;

        g.text(this.font, Component.literal("Preset Name"), left + 10, y + 5, TEXT_PRIMARY);
        y += 24;
        g.text(this.font, Component.literal("Shape & Enabled"), left + 10, y + 6, TEXT_PRIMARY);
        y += 24;
        g.text(this.font, Component.literal("Allowed Blocks"), left + 10, y + 6, TEXT_PRIMARY);
        y += 24;
        g.text(this.font, Component.literal("Wheel Icon"), left + 10, y + 6, TEXT_PRIMARY);
        y += 24;

        if (p.type != PatternType.NORMAL) {
            drawCenteredValue(g, "Width (blocks wide)", p.width, left + 10, ctrlX, y + 6);
            y += 24;
            drawCenteredValue(g, "Height (blocks tall)", p.height, left + 10, ctrlX, y + 6);
            y += 24;
        }

        if (p.type == PatternType.TUNNEL || p.type == PatternType.STAIRS || p.type == PatternType.FLAT) {
            drawCenteredValue(g, "Depth / Size", p.depth, left + 10, ctrlX, y + 6);
            y += 24;
        }

        if (p.type == PatternType.STAIRS) {
            g.text(this.font, Component.literal("Staircase Direction"), left + 10, y + 6, TEXT_PRIMARY);
        }
    }

    private void renderServerContent(GuiGraphicsExtractor g, int left, int pw, int top) {
        String[][] rows = {
                {"One-Click Server Setup", "Enables allBlocks, client presets, and sets cooldown to 0 so 2x2 never skips."},
                {"Mining Cooldown", "Delay between veinmines (0 ticks = instant, 20 ticks = 1 second)."},
                {"Max Blocks per Vein", "Maximum blocks broken in one swing (higher = breaks huge 2x2 spruce/jungle trees)."},
                {"Require Correct Tool", "Only veinmine when holding the right tool (protects chests & wood builds)."},
                {"Merge Item Drops", "Spawns all broken drops in one neat stack at the block you mined."},
                {"Use Tool Durability", "Uses tool durability for each extra block broken in the vein."},
                {"Server Must Sneak", "Forces all players on the server to crouch (ON), stand (INVERTED), or neither (OFF)."}
        };
        int rowH = 36;
        int perPage = rowsPerPage(top, rowH, rows.length);
        int start = listPage * perPage;
        int end = Math.min(rows.length, start + perPage);
        int maxTextW = pw - 102;

        for (int i = start; i < end; i++) {
            int y = top + (i - start) * rowH;
            drawRow(g, left, y, pw, 32, false, rows[i][0], rows[i][1], maxTextW);
        }
    }

    private void drawRow(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean highlight,
                         String title, String subtitle, int maxTextW) {
        g.fill(x, y, x + w, y + h, BG_ROW);
        if (highlight) {
            g.fill(x, y, x + 3, y + h, ACCENT_GREEN);
        }
        String clippedTitle = clip(title, maxTextW);
        String clippedSub = clip(subtitle, maxTextW);
        g.text(this.font, Component.literal(clippedTitle), x + 8, y + 5, TEXT_PRIMARY);
        g.text(this.font, Component.literal(clippedSub), x + 8, y + 17, TEXT_MUTED);
    }

    private String clip(String text, int maxWidth) {
        if (this.font.width(text) <= maxWidth) return text;
        String ellipsis = "...";
        int target = Math.max(0, maxWidth - this.font.width(ellipsis));
        return this.font.plainSubstrByWidth(text, target) + ellipsis;
    }

    private void drawCenteredValue(GuiGraphicsExtractor g, String label, int val, int labelX, int ctrlX, int y) {
        g.text(this.font, Component.literal(label), labelX, y, TEXT_PRIMARY);
        Component v = Component.literal(String.valueOf(val));
        g.text(this.font, v, ctrlX + 63 - this.font.width(v) / 2, y, TEXT_PRIMARY);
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
