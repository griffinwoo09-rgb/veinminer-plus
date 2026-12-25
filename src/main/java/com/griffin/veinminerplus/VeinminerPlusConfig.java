package com.griffin.veinminerplus;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import de.miraculixx.veinminer.pattern.PatternConfig;
import de.miraculixx.veinminer.pattern.PatternType;
import de.miraculixx.veinminerClient.config.ClientPatternConfig;
import de.miraculixx.veinminerClient.config.ClientPatternSettings;
import de.miraculixx.veinminerClient.network.NetworkManager;
import de.miraculixx.veinminerClient.render.ShapeRouletteOverlay;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class VeinminerPlusConfig {
    public static final String OFF_PRESET_ID = "vmp_off";
    public static final PatternConfig OFF_PATTERN = new PatternConfig(
            OFF_PRESET_ID, true, PatternType.NORMAL, 0xFF5555, 1, 1, false, List.of(), false
    );

    private static final Logger LOGGER = LoggerFactory.getLogger("veinminer_plus");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static VeinminerPlusConfig instance;

    public boolean alwaysTrees = true;
    public boolean alwaysOres = true;
    public boolean requireCrouch = false;
    public boolean hideCrosshairIcon = true;
    public boolean showToastNotifications = true;
    public String activePresetId = OFF_PRESET_ID;
    public String lastNonOffPresetId = "vmp_2x2";
    public List<PresetEntry> presets = defaultPresets();

    public enum BlockFilterMode {
        EVERYTHING("Everything", List.of()),
        STONE_AND_NETHER("Stone & Netherrack", List.of(
                "#c:stones", "#minecraft:base_stone_overworld", "#minecraft:base_stone_nether",
                "minecraft:netherrack", "minecraft:blackstone", "minecraft:basalt",
                "minecraft:sandstone", "minecraft:red_sandstone", "minecraft:end_stone"
        )),
        DIRT_AND_SAND("Dirt, Sand & Gravel", List.of(
                "#minecraft:dirt", "#minecraft:sand", "minecraft:gravel",
                "minecraft:clay", "minecraft:soul_sand", "minecraft:soul_soil",
                "minecraft:snow_block", "minecraft:mud"
        )),
        ORES("All Ores", List.of("#c:ores", "minecraft:ancient_debris")),
        TREES_AND_MUSHROOMS("Trees & Mushrooms", List.of(
                "#minecraft:logs", "minecraft:mushroom_stem",
                "minecraft:red_mushroom_block", "minecraft:brown_mushroom_block"
        ));

        public final String label;
        public final List<String> whitelist;

        BlockFilterMode(String label, List<String> whitelist) {
            this.label = label;
            this.whitelist = whitelist;
        }

        public BlockFilterMode next() {
            BlockFilterMode[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }
    }

    public static final class PresetEntry {
        public String id;
        public String name;
        public boolean enabled;
        public PatternType type;
        public int width;
        public int height;
        public int depth;
        public boolean stairsUp;
        public BlockFilterMode filter;
        public String icon;

        public PresetEntry() {}

        public PresetEntry(String id, String name, boolean enabled, PatternType type,
                           int width, int height, int depth, boolean stairsUp,
                           BlockFilterMode filter, String icon) {
            this.id = id;
            this.name = name;
            this.enabled = enabled;
            this.type = type;
            this.width = width;
            this.height = height;
            this.depth = depth;
            this.stairsUp = stairsUp;
            this.filter = filter;
            this.icon = icon;
        }

        public PatternConfig toPatternConfig() {
            List<String> wl = filter == null ? List.of() : new ArrayList<>(filter.whitelist);
            boolean combine = type != PatternType.NORMAL || wl.isEmpty();
            return new PatternConfig(id, enabled, type, 0x55FF88, width, height, stairsUp, wl, combine);
        }

        public String summary() {
            return switch (type) {
                case NORMAL -> "Vein | " + filter.label;
                case TUNNEL -> width + "x" + height + " (D" + depth + ") | " + filter.label;
                case FLAT -> width + "x" + height + " Flat | " + filter.label;
                case STAIRS -> width + "x" + height + (stairsUp ? " Up" : " Dn") + " (D" + depth + ") | " + filter.label;
            };
        }
    }

    public static List<PresetEntry> defaultPresets() {
        List<PresetEntry> list = new ArrayList<>();
        list.add(new PresetEntry("vmp_2x2", "2x2 Wall", true, PatternType.TUNNEL, 2, 2, 1, false, BlockFilterMode.EVERYTHING, "minecraft:iron_pickaxe"));
        list.add(new PresetEntry("vmp_3x3_tunnel", "3x3 Slice", true, PatternType.FLAT, 3, 3, 2, false, BlockFilterMode.EVERYTHING, "minecraft:diamond_pickaxe"));
        list.add(new PresetEntry("vmp_1x2_strip", "1x2 Strip Mine", false, PatternType.TUNNEL, 1, 2, 8, false, BlockFilterMode.STONE_AND_NETHER, "minecraft:deepslate"));
        list.add(new PresetEntry("vmp_stairs_down", "Staircase Down", false, PatternType.STAIRS, 2, 2, 8, false, BlockFilterMode.STONE_AND_NETHER, "minecraft:cobblestone_stairs"));
        list.add(new PresetEntry("vmp_stairs_up", "Staircase Up", false, PatternType.STAIRS, 2, 2, 8, true, BlockFilterMode.STONE_AND_NETHER, "minecraft:oak_stairs"));
        list.add(new PresetEntry("vmp_flatten", "Flatten 3x3", false, PatternType.FLAT, 3, 3, 1, false, BlockFilterMode.DIRT_AND_SAND, "minecraft:iron_shovel"));
        list.add(new PresetEntry("vmp_same_block", "Same-Block Vein", false, PatternType.NORMAL, 1, 1, 100, false, BlockFilterMode.EVERYTHING, "minecraft:glowstone"));
        return list;
    }

    private static String defaultIconFor(String id) {
        return switch (id != null ? id : "") {
            case "vmp_2x2" -> "minecraft:iron_pickaxe";
            case "vmp_3x3_tunnel" -> "minecraft:diamond_pickaxe";
            case "vmp_1x2_strip" -> "minecraft:deepslate";
            case "vmp_stairs_down" -> "minecraft:cobblestone_stairs";
            case "vmp_stairs_up" -> "minecraft:oak_stairs";
            case "vmp_flatten" -> "minecraft:iron_shovel";
            case "vmp_same_block" -> "minecraft:glowstone";
            default -> "minecraft:iron_pickaxe";
        };
    }

    private static Path defaultPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("veinminer_plus.json");
    }

    public static VeinminerPlusConfig get() {
        if (instance == null) {
            load();
        }
        return instance;
    }

    public static void load() {
        instance = loadFrom(defaultPath());
    }

    static VeinminerPlusConfig loadFrom(Path path) {
        if (Files.exists(path)) {
            try {
                VeinminerPlusConfig loaded = GSON.fromJson(Files.readString(path), VeinminerPlusConfig.class);
                if (loaded != null) {
                    if (loaded.presets == null || loaded.presets.isEmpty()) {
                        loaded.presets = defaultPresets();
                    }
                    for (PresetEntry p : loaded.presets) {
                        if (p.filter == null) p.filter = BlockFilterMode.EVERYTHING;
                        if (p.type == null) p.type = PatternType.TUNNEL;
                        if (p.depth < 1) p.depth = 1;
                        if (p.type != PatternType.NORMAL && p.depth > 16) p.depth = 1;
                        if (p.width < 1) p.width = 1;
                        if (p.height < 1) p.height = 1;
                        if (p.icon == null || p.icon.isEmpty()) p.icon = defaultIconFor(p.id);
                    }
                    if (loaded.activePresetId == null || loaded.activePresetId.isEmpty()) {
                        loaded.activePresetId = OFF_PRESET_ID;
                    }
                    return loaded;
                }
            } catch (Exception e) {
                LOGGER.error("Failed to read {}; using defaults in memory", path, e);
                return new VeinminerPlusConfig();
            }
        }
        VeinminerPlusConfig fresh = new VeinminerPlusConfig();
        saveTo(fresh, path);
        return fresh;
    }

    public static void save() {
        if (instance == null) return;
        saveTo(instance, defaultPath());
    }

    static void saveTo(VeinminerPlusConfig cfg, Path path) {
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(cfg));
        } catch (IOException e) {
            LOGGER.error("Failed to save {}", path, e);
        }
    }

    public boolean isOffSelected() {
        return OFF_PRESET_ID.equals(activePresetId) || findEnabledPreset(activePresetId) == null;
    }

    public boolean hasEnabledPreset() {
        for (PresetEntry p : presets) {
            if (p.enabled) return true;
        }
        return false;
    }

    public PresetEntry firstEnabledPreset() {
        for (PresetEntry p : presets) {
            if (p.enabled) return p;
        }
        return null;
    }

    public PresetEntry findPreset(String id) {
        if (id == null) return null;
        for (PresetEntry p : presets) {
            if (id.equals(p.id)) return p;
        }
        return null;
    }

    public PresetEntry findEnabledPreset(String id) {
        PresetEntry p = findPreset(id);
        return (p != null && p.enabled) ? p : null;
    }

    /**
     * Pushes Off (barrier icon) + all user presets with icons into veinminer-client and syncs to server.
     */
    public void syncToVeinminerClient() {
        AlwaysOnController.reset();
        try {
            ClientPatternSettings vmSettings = ClientPatternConfig.INSTANCE.getSettings();
            vmSettings.setShowShortcutHint(false);

            List<PatternConfig> patterns = vmSettings.getPatterns();
            Map<String, String> names = vmSettings.getNames();
            Map<String, String> icons = vmSettings.getIcons();

            patterns.clear();
            names.clear();
            icons.clear();

            // Pinned "Off" slot at index 0 with Barrier icon
            patterns.add(OFF_PATTERN);
            names.put(OFF_PRESET_ID, "Off");
            icons.put(OFF_PRESET_ID, "minecraft:barrier");

            for (PresetEntry p : presets) {
                patterns.add(p.toPatternConfig());
                names.put(p.id, p.name);
                icons.put(p.id, p.icon != null && !p.icon.isEmpty() ? p.icon : defaultIconFor(p.id));
            }

            PresetEntry selected = OFF_PRESET_ID.equals(activePresetId) ? null : findEnabledPreset(activePresetId);
            if (selected != null) {
                int effectiveDepth = selected.type == PatternType.NORMAL
                        ? AlwaysOnController.fullVeinDepth()
                        : selected.depth;
                PatternConfig selCfg = selected.toPatternConfig();
                vmSettings.setSelectedPatternId(selected.id);
                vmSettings.setSelectedDepth(effectiveDepth);
                NetworkManager.INSTANCE.setSelectedPattern(selCfg);
                NetworkManager.INSTANCE.setSelectedDepth(effectiveDepth);
                ShapeRouletteOverlay.INSTANCE.syncTo(selCfg, effectiveDepth);
            } else {
                activePresetId = OFF_PRESET_ID;
                vmSettings.setSelectedPatternId(OFF_PRESET_ID);
                vmSettings.setSelectedDepth(1);
                NetworkManager.INSTANCE.setSelectedPattern(OFF_PATTERN);
                NetworkManager.INSTANCE.setSelectedDepth(1);
                ShapeRouletteOverlay.INSTANCE.syncTo(OFF_PATTERN, 1);
            }

            ClientPatternConfig.INSTANCE.save();
            NetworkManager.INSTANCE.sendPatternConfig();
        } catch (Exception e) {
            LOGGER.error("Failed to sync presets to Veinminer Client", e);
        }
    }
}
