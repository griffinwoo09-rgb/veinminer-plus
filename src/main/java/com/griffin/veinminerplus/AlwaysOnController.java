package com.griffin.veinminerplus;

import com.griffin.veinminerplus.VeinminerPlusConfig.BlockFilterMode;
import com.griffin.veinminerplus.VeinminerPlusConfig.PresetEntry;
import de.miraculixx.veinminer.data.TriState;
import de.miraculixx.veinminer.data.VeinminerSettings;
import de.miraculixx.veinminer.pattern.PatternConfig;
import de.miraculixx.veinminer.pattern.PatternType;
import de.miraculixx.veinminer.pattern.Surface;
import de.miraculixx.veinminerClient.config.ClientPatternConfig;
import de.miraculixx.veinminerClient.network.NetworkManager;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class AlwaysOnController {
    public static final String ALWAYS_TREES_ID = "vmp_always_trees";
    public static final String ALWAYS_MUSHROOMS_ID = "vmp_always_mushrooms";
    public static final String ALWAYS_ORES_ID = "vmp_always_ores";

    public static final PatternConfig ALWAYS_TREES_PATTERN = new PatternConfig(
            ALWAYS_TREES_ID, true, PatternType.NORMAL, 0x44CC66,
            1, 1, false, List.of("#minecraft:logs"), false
    );

    public static final PatternConfig ALWAYS_MUSHROOMS_PATTERN = new PatternConfig(
            ALWAYS_MUSHROOMS_ID, true, PatternType.NORMAL, 0xCC5555,
            1, 1, false, List.of(
                    "minecraft:mushroom_stem",
                    "minecraft:red_mushroom_block",
                    "minecraft:brown_mushroom_block"
            ), true
    );

    public static final PatternConfig ALWAYS_ORES_PATTERN = new PatternConfig(
            ALWAYS_ORES_ID, true, PatternType.NORMAL, 0x44DDFF,
            1, 1, false, BlockFilterMode.ORES.whitelist, false
    );

    private static final TagKey<Block> COMMON_ORES = TagKey.create(
            Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "ores")
    );

    private static final SystemToast.SystemToastId TOAST_ID = new SystemToast.SystemToastId(2200L);

    private static PatternConfig savedUserPattern;
    private static int savedUserDepth = 1;
    private static boolean usingAlwaysOn = false;
    private static String activeAlwaysOnId = null;

    private AlwaysOnController() {}

    public static boolean isAlwaysOnPattern(PatternConfig pattern) {
        if (pattern == null) return false;
        String id = pattern.getId();
        return ALWAYS_TREES_ID.equals(id) || ALWAYS_MUSHROOMS_ID.equals(id) || ALWAYS_ORES_ID.equals(id);
    }

    /** Natural bark logs/stems only; excludes stripped logs and 6-sided wood/hyphae used in builds. */
    static boolean isNaturalLogPath(String path) {
        return !path.startsWith("stripped_") && !path.endsWith("_wood") && !path.endsWith("_hyphae");
    }

    public static boolean matchesAlwaysTrees(BlockState state) {
        if (!state.is(BlockTags.LOGS)) return false;
        return isNaturalLogPath(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath());
    }

    public static boolean matchesAlwaysMushrooms(BlockState state) {
        return state.is(Blocks.MUSHROOM_STEM)
                || state.is(Blocks.RED_MUSHROOM_BLOCK)
                || state.is(Blocks.BROWN_MUSHROOM_BLOCK);
    }

    public static boolean matchesAlwaysOres(BlockState state) {
        return state.is(COMMON_ORES) || state.is(Blocks.ANCIENT_DEBRIS);
    }

    public static PatternConfig matchAlwaysOn(BlockState state) {
        VeinminerPlusConfig cfg = VeinminerPlusConfig.get();
        if (cfg.alwaysTrees) {
            if (matchesAlwaysMushrooms(state)) return ALWAYS_MUSHROOMS_PATTERN;
            if (matchesAlwaysTrees(state)) return ALWAYS_TREES_PATTERN;
        }
        if (cfg.alwaysOres && matchesAlwaysOres(state)) {
            return ALWAYS_ORES_PATTERN;
        }
        return null;
    }

    public static boolean isCrouchSatisfied(LocalPlayer player) {
        if (player == null) return false;
        boolean crouching = player.isCrouching();
        if (VeinminerPlusConfig.get().requireCrouch && !crouching) {
            return false;
        }
        VeinminerSettings server = NetworkManager.INSTANCE.getSettings();
        if (server != null) {
            TriState mustSneak = server.getMustSneak();
            if (!mustSneak.allows(crouching)) return false;
        }
        return true;
    }

    /** Full BFS depth for Normal veinmining (trees, giant mushrooms, ores) so it breaks the whole vein up to maxChain. */
    public static int fullVeinDepth() {
        VeinminerSettings server = NetworkManager.INSTANCE.getSettings();
        int maxChain = server != null ? server.getMaxChain() : 100;
        return Math.max(100, maxChain);
    }

    public static void enterAlwaysOn(PatternConfig alwaysPattern) {
        if (!usingAlwaysOn) {
            try {
                PatternConfig current = NetworkManager.INSTANCE.getSelectedPattern();
                if (!isAlwaysOnPattern(current)) {
                    savedUserPattern = current;
                    savedUserDepth = NetworkManager.INSTANCE.getSelectedDepth();
                }
            } catch (Exception ignored) {
            }
            usingAlwaysOn = true;
        }
        if (!alwaysPattern.getId().equals(activeAlwaysOnId)) {
            activeAlwaysOnId = alwaysPattern.getId();
            NetworkManager.INSTANCE.setSelectedPattern(alwaysPattern);
            NetworkManager.INSTANCE.setSelectedDepth(fullVeinDepth());
        }
    }

    public static boolean exitAlwaysOn() {
        if (!usingAlwaysOn) return false;
        usingAlwaysOn = false;
        activeAlwaysOnId = null;
        if (savedUserPattern != null) {
            NetworkManager.INSTANCE.setSelectedPattern(savedUserPattern);
            NetworkManager.INSTANCE.setSelectedDepth(savedUserDepth);
        }
        return true;
    }

    public static boolean isUsingAlwaysOn() {
        return usingAlwaysOn;
    }

    public static void reset() {
        usingAlwaysOn = false;
        activeAlwaysOnId = null;
        savedUserPattern = null;
    }

    public static Surface toSurface(Direction dir) {
        return switch (dir) {
            case NORTH -> Surface.NORTH;
            case SOUTH -> Surface.SOUTH;
            case EAST -> Surface.EAST;
            case WEST -> Surface.WEST;
            case UP -> Surface.UP;
            case DOWN -> Surface.DOWN;
        };
    }

    public static String activePresetLabel() {
        PatternConfig sel = usingAlwaysOn ? savedUserPattern : safeSelectedPattern();
        int depth = usingAlwaysOn ? savedUserDepth : NetworkManager.INSTANCE.getSelectedDepth();
        if (sel != null && !isAlwaysOnPattern(sel)) {
            String name = ClientPatternConfig.INSTANCE.displayName(sel);
            if (sel.getType() == PatternType.TUNNEL || sel.getType() == PatternType.STAIRS) {
                return name + " (Depth " + depth + ")";
            }
            return name;
        }
        PresetEntry fallback = VeinminerPlusConfig.get().findPreset(VeinminerPlusConfig.get().activePresetId);
        if (fallback != null && fallback.enabled) {
            return fallback.type == PatternType.TUNNEL || fallback.type == PatternType.STAIRS
                    ? fallback.name + " (Depth " + fallback.depth + ")"
                    : fallback.name;
        }
        return "None";
    }

    private static PatternConfig safeSelectedPattern() {
        try {
            return NetworkManager.INSTANCE.getSelectedPattern();
        } catch (Exception ignored) {
            return null;
        }
    }

    public static void showToast(String title, String subtitle) {
        if (!VeinminerPlusConfig.get().showToastNotifications) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gui == null) return;
        SystemToast.addOrUpdate(
                mc.gui.toastManager(),
                TOAST_ID,
                Component.literal(title),
                subtitle != null && !subtitle.isEmpty() ? Component.literal(subtitle) : null
        );
    }

    public static void sendServerCommand(String commandWithoutSlash) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.connection != null) {
            mc.player.connection.sendCommand(commandWithoutSlash);
        }
    }
}
