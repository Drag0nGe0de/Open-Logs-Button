package com.dragongeode.openlogsbutton.mixin;

import com.dragongeode.openlogsbutton.gui.ClickModsTracker;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerClickModsMixin {

    @Inject(method = "onButton(JLnet/minecraft/client/input/MouseButtonInfo;I)V",
            at = @At("HEAD"))
    private void abyssal$ui$captureClickMods(long window, MouseButtonInfo info,
            int action, CallbackInfo ci) {
        try {
            if (action == InputConstants.PRESS) {
                ClickModsTracker.lastClickModifiers = info.modifiers();
                ClickModsTracker.lastClickAt = System.currentTimeMillis();
            }
        } catch (Throwable ignored) {
        }
    }
}
