package com.griffin.veinminerplus.mixin;

import com.griffin.veinminerplus.AlwaysOnController;
import com.griffin.veinminerplus.ProtectedBlocks;
import com.griffin.veinminerplus.VeinminerPlusConfig;
import com.griffin.veinminerplus.VeinminerPlusConfig.PresetEntry;
import com.griffin.veinminerplus.gui.VeinminerPlusScreen;
import de.miraculixx.veinminer.pattern.PatternConfig;
import de.miraculixx.veinminer.pattern.PatternType;
import de.miraculixx.veinminer.pattern.Surface;
import de.miraculixx.veinminerClient.KeyBindManager;
import de.miraculixx.veinminerClient.config.ClientPatternConfig;
import de.miraculixx.veinminerClient.constants.KeyBindings;
import de.miraculixx.veinminerClient.network.NetworkManager;
import de.miraculixx.veinminerClient.render.ShapeRouletteOverlay;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = KeyBindManager.class, remap = false)
public abstract class KeyBindManagerMixin {
    @Shadow private static BlockPos lastTarget;
    @Shadow private static Surface lastFace;
    @Shadow private static boolean isPressed;

    @Shadow private void setPressed(boolean pressed) { throw new AssertionError(); }
    @Shadow public abstract void checkBlockTarget();
    @Shadow public abstract void scrollPattern();
    @Shadow private void resetTarget(boolean clearHighlight) { throw new AssertionError(); }

    @Unique private static String vmp$lastSentPatternId = null;
    @Unique private static int vmp$lastSentDepth = -1;
    @Unique private static Surface vmp$lastSentFace = null;

    /** Allow scrolling the preset wheel whenever the Hold key (e.g. Left Alt) is held. */
    @Inject(method = "isScrollAllowed", at = @At("HEAD"), cancellable = true)
    private void vmp$isScrollAllowed(CallbackInfoReturnable<Boolean> cir) {
        if (ClientPatternConfig.INSTANCE.getSettings().getLockPatternScroll()) {
            cir.setReturnValue(false);
            return;
        }
        KeyMapping hold = KeyBindings.INSTANCE.getHold();
        cir.setReturnValue(hold != null && hold.isDown());
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void vmp$tick(CallbackInfo ci) {
        ci.cancel();

        NetworkManager.INSTANCE.tickJoinCheck();

        KeyMapping toggle = KeyBindings.INSTANCE.getToggle();
        KeyMapping hold = KeyBindings.INSTANCE.getHold();
        if (toggle == null || hold == null) return;

        KeyMapping configKey = KeyBindings.INSTANCE.getConfig();
        if (configKey != null && configKey.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            mc.gui.setScreen(new VeinminerPlusScreen(mc.gui.screen()));
        }

        VeinminerPlusConfig cfg = VeinminerPlusConfig.get();

        // Toggle key jumps cleanly between Off and your last-used preset
        if (toggle.consumeClick()) {
            if (cfg.isOffSelected()) {
                PresetEntry target = cfg.findEnabledPreset(cfg.lastNonOffPresetId);
                if (target == null) target = cfg.firstEnabledPreset();
                if (target != null) {
                    cfg.activePresetId = target.id;
                    cfg.lastNonOffPresetId = target.id;
                    VeinminerPlusConfig.save();
                    cfg.syncToVeinminerClient();
                    AlwaysOnController.showToast("Preset: " + target.name, target.summary());
                } else {
                    AlwaysOnController.showToast("No Presets Enabled", "Open settings to turn on presets");
                }
            } else {
                cfg.lastNonOffPresetId = cfg.activePresetId;
                cfg.activePresetId = VeinminerPlusConfig.OFF_PRESET_ID;
                VeinminerPlusConfig.save();
                cfg.syncToVeinminerClient();
                AlwaysOnController.showToast("Presets: OFF", "Always-On trees & ores stay active");
            }
        }

        // Hold key (e.g. Left Alt) opens the scroll wheel and lets you scroll presets/depth silently (no toast spam)
        boolean holdingWheel = hold.isDown();
        if (holdingWheel) {
            AlwaysOnController.exitAlwaysOn();
            String beforeId = NetworkManager.INSTANCE.getSelectedPattern().getId();
            int beforeDepth = NetworkManager.INSTANCE.getSelectedDepth();
            scrollPattern();
            String afterId = NetworkManager.INSTANCE.getSelectedPattern().getId();
            int afterDepth = NetworkManager.INSTANCE.getSelectedDepth();
            if (!afterId.equals(beforeId)) {
                // Switched to a different preset: restore THAT preset's saved depth instead of carrying over the old one
                cfg.activePresetId = afterId;
                if (!VeinminerPlusConfig.OFF_PRESET_ID.equals(afterId)) {
                    cfg.lastNonOffPresetId = afterId;
                    PresetEntry preset = cfg.findPreset(afterId);
                    if (preset != null) {
                        int targetDepth = preset.type == PatternType.NORMAL
                                ? AlwaysOnController.fullVeinDepth()
                                : preset.depth;
                        NetworkManager.INSTANCE.setSelectedDepth(targetDepth);
                        ShapeRouletteOverlay.INSTANCE.syncTo(NetworkManager.INSTANCE.getSelectedPattern(), targetDepth);
                    }
                }
                VeinminerPlusConfig.save();
            } else if (afterDepth != beforeDepth) {
                // Shift+Scrolled depth on the current preset: save the new depth
                if (!VeinminerPlusConfig.OFF_PRESET_ID.equals(afterId)) {
                    PresetEntry preset = cfg.findPreset(afterId);
                    if (preset != null && preset.type != PatternType.NORMAL) {
                        preset.depth = Math.max(1, Math.min(16, afterDepth));
                    }
                }
                VeinminerPlusConfig.save();
            }
        }

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;

        // Presets are always active whenever not scrolled to "Off"
        boolean presetActive = !cfg.isOffSelected();

        PatternConfig alwaysMatch = null;
        boolean targetProtected = false;
        Surface hitSurface = lastFace != null ? lastFace : Surface.NORTH;
        if (player != null && level != null && mc.hitResult instanceof BlockHitResult bhr
                && bhr.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = bhr.getBlockPos();
            targetProtected = ProtectedBlocks.isProtected(level, hitPos);
            if (!targetProtected) {
                BlockState state = level.getBlockState(hitPos);
                alwaysMatch = AlwaysOnController.matchAlwaysOn(state);
            }
            hitSurface = AlwaysOnController.toSurface(bhr.getDirection());
        }

        boolean shouldBeActive = !targetProtected
                && AlwaysOnController.isCrouchSatisfied(player)
                && (alwaysMatch != null || presetActive);

        if (!shouldBeActive) {
            AlwaysOnController.exitAlwaysOn();
            if (isPressed) {
                setPressed(false);
            }
            vmp$lastSentPatternId = null;
            vmp$lastSentDepth = -1;
            vmp$lastSentFace = null;
            resetTarget(true);
            lastTarget = null;
            return;
        }

        if (!NetworkManager.INSTANCE.isVeinminerActive()) {
            return;
        }

        boolean patternSwitched = false;
        if (alwaysMatch != null && !holdingWheel) {
            AlwaysOnController.enterAlwaysOn(alwaysMatch);
            if (!alwaysMatch.getId().equals(vmp$lastSentPatternId)) {
                patternSwitched = true;
            }
        } else if (AlwaysOnController.exitAlwaysOn()) {
            patternSwitched = true;
        }

        String currentId = NetworkManager.INSTANCE.getSelectedPattern().getId();
        int currentDepth = NetworkManager.INSTANCE.getSelectedDepth();
        // Immediately sync face changes so 2x2 digging down/sideways always uses the exact aimed face
        boolean faceChanged = hitSurface != vmp$lastSentFace;

        if (!isPressed || patternSwitched || faceChanged
                || !currentId.equals(vmp$lastSentPatternId) || currentDepth != vmp$lastSentDepth) {
            lastFace = hitSurface;
            setPressed(true);
            vmp$lastSentPatternId = currentId;
            vmp$lastSentDepth = currentDepth;
            vmp$lastSentFace = hitSurface;
            if (patternSwitched) {
                lastTarget = null;
            }
        }

        checkBlockTarget();
    }

    @Inject(method = "onDisconnect", at = @At("HEAD"))
    private void vmp$onDisconnect(CallbackInfo ci) {
        AlwaysOnController.reset();
        vmp$lastSentPatternId = null;
        vmp$lastSentDepth = -1;
        vmp$lastSentFace = null;
    }
}
