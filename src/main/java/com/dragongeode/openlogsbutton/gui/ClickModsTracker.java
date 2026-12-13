package com.dragongeode.openlogsbutton.gui;

import com.mojang.blaze3d.platform.InputConstants;

public final class ClickModsTracker {

    public static volatile int lastClickModifiers = 0;
    public static volatile long lastClickAt = 0L;

    private ClickModsTracker() { }

    public static boolean isShiftClick() {
        return (lastClickModifiers & InputConstants.MOD_SHIFT) != 0
                && System.currentTimeMillis() - lastClickAt < 100L;
    }
}
