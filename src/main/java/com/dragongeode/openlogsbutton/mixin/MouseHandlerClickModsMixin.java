package com.dragongeode.openlogsbutton.mixin;

import com.dragongeode.openlogsbutton.gui.ClickModsTracker;
import net.minecraft.client.MouseHandler;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerClickModsMixin {

    @Inject(method = "onPress(JIII)V", at = @At("HEAD"))
    private void abyssal$ui$captureClickMods(long window, int button, int action,
            int mods, CallbackInfo ci) {
        try {
            if (action == GLFW.GLFW_PRESS) {
                ClickModsTracker.lastClickModifiers = mods;
                ClickModsTracker.lastClickAt = System.currentTimeMillis();
            }
        } catch (Throwable ignored) {
        }
    }
}
