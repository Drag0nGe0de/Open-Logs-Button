package com.dragongeode.openlogsbutton.modmenu;

import com.dragongeode.openlogsbutton.gui.OpenLogsConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

public final class OpenLogsModMenuApi implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return OpenLogsConfigScreen::new;
    }
}
