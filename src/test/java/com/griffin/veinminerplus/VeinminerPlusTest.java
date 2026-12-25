package com.griffin.veinminerplus;

import static org.junit.jupiter.api.Assertions.*;

import com.griffin.veinminerplus.VeinminerPlusConfig.BlockFilterMode;
import com.griffin.veinminerplus.VeinminerPlusConfig.PresetEntry;
import de.miraculixx.veinminer.pattern.PatternConfig;
import de.miraculixx.veinminer.pattern.PatternType;
import de.miraculixx.veinminer.pattern.Surface;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VeinminerPlusTest {
    @Test
    void defaultsHaveAllPresetsOffAnd2x2Configured() {
        VeinminerPlusConfig cfg = new VeinminerPlusConfig();
        assertTrue(cfg.alwaysTrees);
        assertTrue(cfg.alwaysOres);
        assertTrue(cfg.hideCrosshairIcon);
        assertTrue(cfg.showToastNotifications);
        assertFalse(cfg.hasEnabledPreset());

        PresetEntry p2x2 = cfg.findPreset("vmp_2x2");
        assertNotNull(p2x2);
        assertEquals(PatternType.TUNNEL, p2x2.type);
        assertEquals(2, p2x2.width);
        assertEquals(2, p2x2.height);
        assertEquals(1, p2x2.depth);
        assertEquals(BlockFilterMode.EVERYTHING, p2x2.filter);

        PatternConfig vmCfg = p2x2.toPatternConfig();
        assertTrue(vmCfg.getWhitelist().isEmpty());
        assertTrue(vmCfg.getCombine());
    }

    @Test
    void corruptJsonIsNotOverwrittenOnLoad(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("veinminer_plus.json");
        String broken = "{ not valid json";
        Files.writeString(file, broken);

        VeinminerPlusConfig loaded = VeinminerPlusConfig.loadFrom(file);
        assertNotNull(loaded);
        assertTrue(loaded.alwaysTrees);
        assertEquals(broken, Files.readString(file));
    }

    @Test
    void loadClampsInvalidPresetNumbers(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("veinminer_plus.json");
        VeinminerPlusConfig cfg = new VeinminerPlusConfig();
        cfg.presets.getFirst().width = 0;
        cfg.presets.getFirst().height = -2;
        cfg.presets.getFirst().depth = 0;
        cfg.presets.getFirst().enabled = true;
        VeinminerPlusConfig.saveTo(cfg, file);

        VeinminerPlusConfig loaded = VeinminerPlusConfig.loadFrom(file);
        PresetEntry first = loaded.presets.getFirst();
        assertTrue(loaded.hasEnabledPreset());
        assertEquals(1, first.width);
        assertEquals(1, first.height);
        assertEquals(1, first.depth);
    }

    @Test
    void alwaysOnPatternsAndNaturalLogFilter() {
        assertTrue(AlwaysOnController.isAlwaysOnPattern(AlwaysOnController.ALWAYS_TREES_PATTERN));
        assertTrue(AlwaysOnController.isAlwaysOnPattern(AlwaysOnController.ALWAYS_MUSHROOMS_PATTERN));
        assertTrue(AlwaysOnController.isAlwaysOnPattern(AlwaysOnController.ALWAYS_ORES_PATTERN));
        assertFalse(AlwaysOnController.ALWAYS_TREES_PATTERN.getCombine());
        assertTrue(AlwaysOnController.ALWAYS_MUSHROOMS_PATTERN.getCombine());
        assertEquals(BlockFilterMode.ORES.whitelist, AlwaysOnController.ALWAYS_ORES_PATTERN.getWhitelist());

        assertTrue(AlwaysOnController.isNaturalLogPath("oak_log"));
        assertTrue(AlwaysOnController.isNaturalLogPath("crimson_stem"));
        assertFalse(AlwaysOnController.isNaturalLogPath("stripped_oak_log"));
        assertFalse(AlwaysOnController.isNaturalLogPath("oak_wood"));
        assertFalse(AlwaysOnController.isNaturalLogPath("warped_hyphae"));

        assertEquals(Surface.UP, AlwaysOnController.toSurface(Direction.UP));
        assertEquals(Surface.NORTH, AlwaysOnController.toSurface(Direction.NORTH));
    }
}
