package com.dragongeode.openlogsbutton.gui;

import com.dragongeode.openlogsbutton.util.LogsOpener;
import com.dragongeode.openlogsbutton.util.LogsSettings;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class LogsFolderButton {

    public static final ResourceLocation ICON =
            ResourceLocation.fromNamespaceAndPath("open-logs-button", "icon/logs_folder");

    private LogsFolderButton() { }

    public static SpriteIconButton create(int x, int y) {
        SpriteIconButton button = SpriteIconButton
                .builder(Component.literal(LogsSettings.getHoverText()), btn -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (LogsSettings.isShiftClickOpen()
                            && ClickModsTracker.isShiftClick()
                            && (mc.screen instanceof PauseScreen
                                || mc.screen instanceof TitleScreen)) {
                        mc.setScreen(new LogsFolderPickerScreen(mc.screen, x, y));
                    } else {
                        LogsOpener.openDefaultFolder();
                    }
                }, true)
                .width(20)
                .sprite(ICON, 16, 16)
                .build();
        button.setTooltip(Tooltip.create(Component.literal(LogsSettings.getHoverText())));
        button.setX(x);
        button.setY(y);
        return button;
    }
}
