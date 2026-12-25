package com.griffin.veinminerplus.mixin;

import com.griffin.veinminerplus.AlwaysOnController;
import de.miraculixx.veinminer.pattern.PatternConfig;
import de.miraculixx.veinminerClient.network.NetworkManager;
import java.util.ArrayList;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = NetworkManager.class, remap = false)
public class NetworkManagerMixin {
    @ModifyArg(
            method = "sendPatternConfig",
            at = @At(
                    value = "INVOKE",
                    target = "Lde/miraculixx/veinminer/network/ClientPatternSync;<init>(Ljava/util/List;)V"
            ),
            index = 0
    )
    private List<PatternConfig> vmp$includeAlwaysOnPatterns(List<PatternConfig> patterns) {
        List<PatternConfig> merged = new ArrayList<>(patterns);
        merged.add(AlwaysOnController.ALWAYS_TREES_PATTERN);
        merged.add(AlwaysOnController.ALWAYS_MUSHROOMS_PATTERN);
        merged.add(AlwaysOnController.ALWAYS_ORES_PATTERN);
        return merged;
    }
}
