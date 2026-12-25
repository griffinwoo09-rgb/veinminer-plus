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
    private static final Logger LOGGER = LoggerFactory.getLogger("veinminer_plus");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static VeinminerPlusConfig instance;

    public boolean alwaysTrees = true;
    public boolean alwaysOres = true;
    public boolean requireCrouch = false;
    public boolean hideCrosshairIcon = true;
    public boolean showToastNotifications = true;
    public String activePresetId = "vmp_2x2";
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

        public PresetEntry() {}

        public PresetEntry(String id, String name, boolean enabled, PatternType type,
                           int width, int height, int depth, boolean stairsUp, BlockFilterMode filter) {
            this.id = id;
            this.name = name;
            this.enabled = enabled;
            this.type = type;
            this.width = width;
            this.height = height;
            this.depth = depth;
            this.stairsUp = stairsUp;
            this.filter = filter;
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
        list.add(new PresetEntry("vmp_2x2", "2x2 Wall", false, PatternType.TUNNEL, 2, 2, 1, false, BlockFilterMode.EVERYTHING));
        list.add(new PresetEntry("vmp_3x3_tunnel", "3x3 Tunnel", false, PatternType.TUNNEL, 3, 3, 1, false, BlockFilterMode.STONE_AND_NETHER));
        list.add(new PresetEntry("vmp_1x2_strip", "1x2 Strip Mine", false, PatternType.TUNNEL, 1, 2, 4, false, BlockFilterMode.STONE_AND_NETHER));
        list.add(new PresetEntry("vmp_stairs_down", "Staircase Down", false, PatternType.STAIRS, 2, 2, 3, false, BlockFilterMode.STONE_AND_NETHER));
        list.add(new PresetEntry("vmp_stairs_up", "Staircase Up", false, PatternType.STAIRS, 2, 2, 3, true, BlockFilterMode.STONE_AND_NETHER));
        list.add(new PresetEntry("vmp_flatten", "Flatten 3x3", false, PatternType.FLAT, 3, 3, 1, false, BlockFilterMode.DIRT_AND_SAND));
        list.add(new PresetEntry("vmp_same_block", "Same-Block Vein", false, PatternType.NORMAL, 1, 1, 1, false, BlockFilterMode.EVERYTHING));
        return list;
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
                        if (p.width < 1) p.width = 1;
                        if (p.height < 1) p.height = 1;
                    }
                    return loaded;
                }
            } catch (Exception e) {
                // Keep the user's broken file intact on disk instead of overwriting it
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

    /**
     * Pushes our presets into veinminer-client's ClientPatternConfig and syncs them to the server.
     */
    public void syncToVeinminerClient() {
        AlwaysOnController.reset();
        try {
            ClientPatternSettings vmSettings = ClientPatternConfig.INSTANCE.getSettings();
            List<PatternConfig> patterns = vmSettings.getPatterns();
            Map<String, String> names = vmSettings.getNames();

            patterns.clear();
            names.clear();

            PresetEntry selected = findPreset(activePresetId);
            if (selected == null || !selected.enabled) {
                selected = firstEnabledPreset();
                activePresetId = selected != null ? selected.id : "";
            }

            for (PresetEntry p : presets) {
                patterns.add(p.toPatternConfig());
                names.put(p.id, p.name);
            }

            if (selected != null) {
                PatternConfig selCfg = selected.toPatternConfig();
                vmSettings.setSelectedPatternId(selected.id);
                vmSettings.setSelectedDepth(selected.depth);
                NetworkManager.INSTANCE.setSelectedPattern(selCfg);
                NetworkManager.INSTANCE.setSelectedDepth(selected.depth);
                ShapeRouletteOverlay.INSTANCE.syncTo(selCfg, selected.depth);
            } else if (!patterns.isEmpty()) {
                // Keep NetworkManager.selectedPattern initialized (it is a Kotlin lateinit var)
                PatternConfig fallback = patterns.getFirst();
                vmSettings.setSelectedPatternId(fallback.getId());
                vmSettings.setSelectedDepth(1);
                NetworkManager.INSTANCE.setSelectedPattern(fallback);
                NetworkManager.INSTANCE.setSelectedDepth(1);
            }

            ClientPatternConfig.INSTANCE.save();
            NetworkManager.INSTANCE.sendPatternConfig();
        } catch (Exception e) {
            LOGGER.error("Failed to sync presets to Veinminer Client", e);
        }
    }
}
