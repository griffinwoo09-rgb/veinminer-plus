package com.griffin.veinminerplus.mixin;

import com.griffin.veinminerplus.VeinminerPlusConfig;
import de.miraculixx.veinminerClient.render.HUDRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = HUDRenderer.class, remap = false)
public class HUDRendererMixin {
    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void vmp$hideCrosshairIcon(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (VeinminerPlusConfig.get().hideCrosshairIcon) {
            ci.cancel();
        }
    }
}
