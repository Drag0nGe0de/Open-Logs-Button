package com.dragongeode.openlogsbutton;

import com.dragongeode.openlogsbutton.util.LogsSettings;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class OpenLogsButtonClient implements ClientModInitializer {

    private static final Logger LOGGER =
            LoggerFactory.getLogger("OpenLogsButton");

    @Override
    public void onInitializeClient() {
        LogsSettings.getDefaultFolder();
        LogsSettings.getHoverText();
        LOGGER.info("Open Logs Button ready (default folder '{}', shift-click "
                + "picker {})", LogsSettings.getDefaultFolder(),
                LogsSettings.isShiftClickOpen() ? "on" : "off");
    }
}
