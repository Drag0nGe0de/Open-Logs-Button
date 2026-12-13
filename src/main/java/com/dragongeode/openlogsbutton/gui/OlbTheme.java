package com.dragongeode.openlogsbutton.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

final class OlbTheme {
    static int BG_DARK        = 0xFF181825;
    static int BG_PANEL       = 0xFF1E1E2E;
    static int BORDER         = 0xFF45475A;
    static int ROW_HOVER      = 0xFF2A2A3E;
    static int ACCENT         = 0xFF89B4FA;
    static int ACCENT_SUCCESS = 0xFFA6E3A1;
    static int ACCENT_WARNING = 0xFFFAB387;
    static int TEXT_PRIMARY   = 0xFFCDD6F4;
    static int TEXT_DIM       = 0xFFA6ADC8;
    static int TEXT_BRIGHT    = 0xFFFFFFFF;

    private OlbTheme() { }

    static void drawPanel(GuiGraphicsExtractor gg, int x, int y, int w, int h) {
        gg.fill(x, y, x + w, y + h, BG_PANEL);
        drawBorder(gg, x, y, w, h, BORDER);
    }

    static void drawBorder(GuiGraphicsExtractor gg, int x, int y, int w, int h, int color) {
        gg.fill(x, y, x + w, y + 1, color);
        gg.fill(x, y + h - 1, x + w, y + h, color);
        gg.fill(x, y, x + 1, y + h, color);
        gg.fill(x + w - 1, y, x + w, y + h, color);
    }
}
