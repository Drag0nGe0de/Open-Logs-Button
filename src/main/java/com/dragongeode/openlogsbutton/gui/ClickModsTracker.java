package com.dragongeode.openlogsbutton.gui;

import org.lwjgl.glfw.GLFW;

public final class ClickModsTracker {

    public static volatile int lastClickModifiers = 0;
    public static volatile long lastClickAt = 0L;

    private ClickModsTracker() { }

    public static boolean isShiftClick() {
        return (lastClickModifiers & GLFW.GLFW_MOD_SHIFT) != 0
                && System.currentTimeMillis() - lastClickAt < 100L;
    }
}
