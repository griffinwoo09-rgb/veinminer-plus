package com.griffin.veinminerplus.mixin;

import com.griffin.veinminerplus.AlwaysOnController;
import com.griffin.veinminerplus.VeinminerPlusConfig;
import com.griffin.veinminerplus.VeinminerPlusConfig.PresetEntry;
import com.griffin.veinminerplus.gui.VeinminerPlusScreen;
import de.miraculixx.veinminer.pattern.PatternConfig;
import de.miraculixx.veinminer.pattern.Surface;
import de.miraculixx.veinminerClient.KeyBindManager;
import de.miraculixx.veinminerClient.constants.KeyBindings;
import de.miraculixx.veinminerClient.network.NetworkManager;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = KeyBindManager.class, remap = false)
public abstract class KeyBindManagerMixin {
    @Shadow private static BlockPos lastTarget;
    @Shadow private static Surface lastFace;
    @Shadow private static boolean isPressed;
    @Shadow private static boolean isToggled;
    @Shadow private static boolean notifiedOnce;

    @Shadow private void setPressed(boolean pressed) { throw new AssertionError(); }
    @Shadow public abstract void checkBlockTarget();
    @Shadow public abstract void scrollPattern();
    @Shadow private void resetTarget(boolean clearHighlight) { throw new AssertionError(); }

    @Unique private static String vmp$lastSentPatternId = null;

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
        boolean hasEnabledPresets = cfg.hasEnabledPreset();

        if (toggle.consumeClick()) {
            isToggled = !isToggled;
            if (isToggled) {
                AlwaysOnController.showToast("Veinminer: ON",
                        hasEnabledPresets ? AlwaysOnController.activePresetLabel() : "No presets enabled (open settings)");
            } else {
                AlwaysOnController.showToast("Veinminer: OFF", "Always-On trees & ores stay active");
            }
        }

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;

        boolean userWantsActive = (isToggled || hold.isDown()) && hasEnabledPresets;

        PatternConfig alwaysMatch = null;
        Surface hitSurface = lastFace != null ? lastFace : Surface.NORTH;
        if (player != null && level != null && mc.hitResult instanceof BlockHitResult bhr
                && bhr.getType() == HitResult.Type.BLOCK) {
            BlockState state = level.getBlockState(bhr.getBlockPos());
            alwaysMatch = AlwaysOnController.matchAlwaysOn(state);
            hitSurface = AlwaysOnController.toSurface(bhr.getDirection());
        }

        boolean shouldBeActive = AlwaysOnController.isCrouchSatisfied(player)
                && (alwaysMatch != null || userWantsActive);

        if (!shouldBeActive) {
            AlwaysOnController.exitAlwaysOn();
            if (isPressed) {
                setPressed(false);
            }
            vmp$lastSentPatternId = null;
            resetTarget(true);
            lastTarget = null;
            return;
        }

        if (!NetworkManager.INSTANCE.isVeinminerActive()) {
            if (!notifiedOnce && userWantsActive) {
                notifiedOnce = true;
                SystemToast.add(
                        mc.gui.toastManager(),
                        SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                        Component.translatable("veinminer.disabled.title"),
                        Component.translatable("veinminer.disabled.subtitle")
                );
            }
            return;
        }

        boolean patternSwitched = false;
        if (alwaysMatch != null) {
            AlwaysOnController.enterAlwaysOn(alwaysMatch);
            if (!alwaysMatch.getId().equals(vmp$lastSentPatternId)) {
                patternSwitched = true;
            }
        } else if (AlwaysOnController.exitAlwaysOn()) {
            patternSwitched = true;
        }

        String currentId = NetworkManager.INSTANCE.getSelectedPattern().getId();
        if (!isPressed || patternSwitched || !currentId.equals(vmp$lastSentPatternId)) {
            lastFace = hitSurface;
            setPressed(true);
            vmp$lastSentPatternId = currentId;
            lastTarget = null;
        }

        checkBlockTarget();

        if (!AlwaysOnController.isUsingAlwaysOn() && userWantsActive) {
            String beforeId = NetworkManager.INSTANCE.getSelectedPattern().getId();
            int beforeDepth = NetworkManager.INSTANCE.getSelectedDepth();
            scrollPattern();
            String afterId = NetworkManager.INSTANCE.getSelectedPattern().getId();
            int afterDepth = NetworkManager.INSTANCE.getSelectedDepth();
            if (!afterId.equals(beforeId) || afterDepth != beforeDepth) {
                cfg.activePresetId = afterId;
                PresetEntry preset = cfg.findPreset(afterId);
                if (preset != null) {
                    preset.depth = afterDepth;
                }
                VeinminerPlusConfig.save();
                AlwaysOnController.showToast("Preset Changed", AlwaysOnController.activePresetLabel());
            }
        }
    }

    @Inject(method = "onDisconnect", at = @At("HEAD"))
    private void vmp$onDisconnect(CallbackInfo ci) {
        AlwaysOnController.reset();
        vmp$lastSentPatternId = null;
    }
}
