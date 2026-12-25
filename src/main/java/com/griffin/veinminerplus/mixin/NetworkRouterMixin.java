package com.griffin.veinminerplus.mixin;

import de.miraculixx.veinminer.network.NetworkRouter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = NetworkRouter.class, remap = false)
public class NetworkRouterMixin {
    /** Allow depth 1 on the server/singleplayer instead of Veinminer's hardcoded minimum of 2. */
    @ModifyArg(
            method = "init$lambda$2",
            at = @At(value = "INVOKE", target = "Lkotlin/ranges/IntRange;<init>(II)V"),
            index = 0,
            require = 0
    )
    private static int vmp$allowDepthOne(int minDepth) {
        return 1;
    }
}
