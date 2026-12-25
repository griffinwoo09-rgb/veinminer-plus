package com.griffin.veinminerplus.mixin;

import de.miraculixx.veinminerClient.constants.KeyBindings;
import de.miraculixx.veinminerClient.render.ShapeRouletteOverlay;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ShapeRouletteOverlay.class, remap = false)
public class ShapeRouletteOverlayMixin {
    @Shadow @Final @Mutable private static List<Integer> DEPTH_VALUES;
    @Shadow private static volatile int depthIndex;
    @Shadow private static volatile long lastInteractionMs;

    /** Include depth 1 so 1-block-deep 2x2/3x3 slices work instead of falling back to infinite depth. */
    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void vmp$includeDepthOne(CallbackInfo ci) {
        DEPTH_VALUES = List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, Integer.MAX_VALUE);
        depthIndex = 0;
    }

    /** Never draw the "O » Open pattern menu / Scroll » ..." shortcut hint box. */
    @Inject(method = "drawHint", at = @At("HEAD"), cancellable = true)
    private void vmp$hideShortcutHint(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        ci.cancel();
    }

    /** Show the preset scroll wheel ONLY while the Hold key (e.g. Left Alt) is held; hide immediately on release. */
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void vmp$showWheelOnlyWhileHeld(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        KeyMapping hold = KeyBindings.INSTANCE.getHold();
        if (hold != null && hold.isDown()) {
            lastInteractionMs = System.currentTimeMillis();
        } else {
            ci.cancel();
        }
    }
}
