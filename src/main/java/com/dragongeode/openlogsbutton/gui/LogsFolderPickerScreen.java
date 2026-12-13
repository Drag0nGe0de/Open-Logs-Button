package com.dragongeode.openlogsbutton.gui;

import com.dragongeode.openlogsbutton.util.LogsOpener;
import com.dragongeode.openlogsbutton.util.LogsSettings;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public final class LogsFolderPickerScreen extends Screen {

    private static final int PANEL_W = 180;
    private static final int PAD = 5;
    private static final int HEADER_H = 14;
    private static final int ROW_H = 16;
    private static final int MAX_VISIBLE_ROWS = 7;
    private static final int SCROLLBAR_W = 3;
    private static final int ICON_SIZE = 7;
    private static final int ICON_GAP = 4;
    private static final float HOVER_EASE = 0.28f;

    private static final class Row {
        final String name;
        final Path folder;
        final boolean exists;
        final boolean upLevel;

        Row(String name, Path folder, boolean exists, boolean upLevel) {
            this.name = name;
            this.folder = folder;
            this.exists = exists;
            this.upLevel = upLevel;
        }
    }

    private final Screen parent;
    private final int anchorX;
    private final int anchorY;

    private final List<Row> rows = new ArrayList<>();
    private float[] hover = new float[0];

    private int panelX, panelY, panelH;
    private int listTop, listBottom;
    private int maxScroll;
    private int scroll;

    private int selected = -1;

    private boolean draggingThumb = false;
    private int dragOffset = 0;

    private String defaultName = LogsSettings.getDefaultFolder();

    private String statusMessage;
    private long statusUntil;

    public LogsFolderPickerScreen(Screen parent, int anchorX, int anchorY) {
        super(Component.literal("Open Folder"));
        this.parent = parent;
        this.anchorX = anchorX;
        this.anchorY = anchorY;
    }

    @Override
    protected void init() {
        rows.clear();
        Path gameDir = LogsOpener.gameDir();
        Path parentDir = gameDir == null ? null : gameDir.getParent();
        if (parentDir != null && Files.isDirectory(parentDir)) {
            rows.add(new Row(".. " + parentDir.getFileName().toString(),
                    parentDir, true, true));
        }
        LinkedHashSet<String> names = new LinkedHashSet<>();
        if (gameDir != null && Files.isDirectory(gameDir)) {
            try (var stream = Files.list(gameDir)) {
                for (Path p : stream.toList()) {
                    try {
                        if (Files.isDirectory(p)) {
                            names.add(p.getFileName().toString());
                        }
                    } catch (Exception entry) {
                        org.slf4j.LoggerFactory.getLogger("OpenLogsButton/LogsFolderPicker")
                                .debug("skipping unreadable entry {}", p, entry);
                    }
                }
            } catch (IOException e) {
                org.slf4j.LoggerFactory.getLogger("OpenLogsButton/LogsFolderPicker")
                        .warn("Could not list the game directory", e);
            }
        }
        for (String name : names.stream().sorted(String.CASE_INSENSITIVE_ORDER).toList()) {
            Path folder = gameDir.resolve(name);
            rows.add(new Row(name, folder, Files.isDirectory(folder), false));
        }
        hover = new float[rows.size()];
        applyFrame();
    }

    private void applyFrame() {
        panelX = anchorX - 4 - PANEL_W;
        if (panelX < 4) {
            panelX = anchorX + 24;
        }
        panelX = Math.clamp(panelX, 4, Math.max(4, this.width - PANEL_W - 4));

        int listH = Math.min(rows.size(), MAX_VISIBLE_ROWS) * ROW_H;
        panelH = HEADER_H + listH + PAD * 2;
        panelH = Math.min(panelH, this.height - 8);

        panelY = anchorY + 10 - panelH / 2;
        panelY = Math.clamp(panelY, 4, Math.max(4, this.height - panelH - 4));

        listTop = panelY + HEADER_H + PAD;
        listBottom = panelY + panelH - PAD;
        int visible = (listBottom - listTop) / ROW_H;
        maxScroll = Math.max(0, (rows.size() - visible) * ROW_H);
        scroll = Math.clamp(scroll, 0, maxScroll);
    }


    @Override
    public void extractRenderState(GuiGraphicsExtractor gg) {
        int mouseX = gg.mouseX();
        int mouseY = gg.mouseY();
        if (parent != null) {
            parent.extractRenderState(gg);
        }

        gg.fill(panelX, panelY, panelX + PANEL_W, panelY + panelH, OlbTheme.BG_DARK);
        OlbTheme.drawPanel(gg, panelX, panelY, PANEL_W, panelH);
        gg.fill(panelX, panelY, panelX + PANEL_W, panelY + HEADER_H, OlbTheme.ACCENT);
        gg.text(this.font, "Open Folder",
                panelX + PAD, panelY + (HEADER_H - this.font.lineHeight) / 2 + 1,
                OlbTheme.BG_DARK, false);
        boolean statusLive = statusMessage != null
                && System.currentTimeMillis() < statusUntil;
        String right = statusLive
                ? statusMessage
                : rows.size() + (rows.size() == 1 ? " folder" : " folders");
        right = trimToWidth(right, PANEL_W / 2);
        gg.text(this.font, right,
                panelX + PANEL_W - PAD - this.font.width(right),
                panelY + (HEADER_H - this.font.lineHeight) / 2 + 1,
                statusLive ? OlbTheme.ACCENT_SUCCESS : OlbTheme.BG_DARK, false);

        int contentLeft = panelX + PAD + (maxScroll > 0 ? SCROLLBAR_W + 3 : 0);
        int contentRight = panelX + PANEL_W - PAD;
        if (maxScroll > 0) {
            contentRight = Math.min(contentRight,
                    panelX + PANEL_W - PAD - SCROLLBAR_W - 2);
        }

        gg.enableScissor(panelX, listTop, panelX + PANEL_W, listBottom);
        int firstVisible = Math.max(0, scroll / ROW_H);
        int lastVisible = Math.min(rows.size() - 1,
                (listBottom - listTop + scroll) / ROW_H);
        for (int i = firstVisible; i <= lastVisible; i++) {
            Row r = rows.get(i);
            int ry = listTop + i * ROW_H - scroll;
            boolean hoverNow = mouseY >= ry && mouseY < ry + ROW_H
                    && mouseX >= panelX && mouseX < panelX + PANEL_W
                    && !overScrollbar(mouseX, mouseY);
            boolean sel = i == selected;
            float target = (hoverNow || sel) ? 1f : 0f;
            hover[i] = hover[i] + (target - hover[i]) * HOVER_EASE;
            if (hover[i] < 0.01f) hover[i] = 0f;
            float amt = hover[i];

            if (amt > 0f) {
                gg.fill(contentLeft, ry, contentRight, ry + ROW_H,
                        blend(OlbTheme.BG_PANEL, OlbTheme.ROW_HOVER, amt));
                int barW = Math.round(2f * amt);
                if (barW > 0) {
                    gg.fill(contentLeft, ry + 1, contentLeft + barW,
                            ry + ROW_H - 1, blend(OlbTheme.BG_PANEL, OlbTheme.ACCENT, amt));
                }
            }
            if (r.name.equals(defaultName)) {
                gg.fill(contentLeft, ry + 2, contentLeft + 2, ry + ROW_H - 2,
                        OlbTheme.ACCENT);
            }

            int iconX = contentLeft + 4;
            int textX = iconX + ICON_SIZE + ICON_GAP;
            int textW = contentRight - textX - 4;
            String label = trimToWidth(r.name, textW);
            int textBase = r.exists ? OlbTheme.TEXT_PRIMARY : OlbTheme.TEXT_DIM;
            if (r.name.equals(defaultName)) textBase = OlbTheme.ACCENT;
            int textColor = blend(textBase,
                    sel || amt > 0.5f ? OlbTheme.TEXT_BRIGHT : textBase, amt);
            gg.text(this.font, label, textX,
                    ry + (ROW_H - this.font.lineHeight) / 2 + 1,
                    textColor, false);
            drawRowIcon(gg, r, iconX, ry + (ROW_H - ICON_SIZE) / 2, amt);
        }
        gg.disableScissor();

        if (maxScroll > 0) {
            BarGeom bar = scrollbar();
            gg.fill(bar.barX(), listTop, bar.barX() + SCROLLBAR_W, listBottom,
                    OlbTheme.BG_PANEL);
            gg.fill(bar.barX(), bar.thumbY(), bar.barX() + SCROLLBAR_W,
                    bar.thumbY() + bar.thumbH(), OlbTheme.ACCENT);
        }

    }

    private record BarGeom(int barX, int thumbY, int thumbH, int trackH) { }

    private BarGeom scrollbar() {
        int barX = panelX + PANEL_W - PAD - SCROLLBAR_W;
        int track = listBottom - listTop;
        int thumb = Math.max(12, (int) (track * Math.max(0.25f,
                (float) track / (float) (track + maxScroll))));
        int ty = listTop + (int) ((track - thumb)
                * ((float) scroll / maxScroll));
        return new BarGeom(barX, ty, thumb, track);
    }

    private boolean overScrollbar(double mx, double my) {
        if (maxScroll <= 0) return false;
        BarGeom bar = scrollbar();
        return mx >= bar.barX() - 2 && mx < bar.barX() + SCROLLBAR_W + 2
                && my >= listTop && my < listBottom;
    }

    private void drawRowIcon(GuiGraphicsExtractor gg, Row r, int x, int y, float amt) {
        int body = r.exists
                ? (r.name.equals(defaultName) ? OlbTheme.ACCENT : OlbTheme.ACCENT_WARNING)
                : OlbTheme.TEXT_DIM;
        body = blend(body, OlbTheme.TEXT_BRIGHT, amt * 0.5f);
        if (r.upLevel) {
            gg.fill(x + 3, y, x + 4, y + 1, body);
            gg.fill(x + 2, y + 1, x + 5, y + 2, body);
            gg.fill(x + 3, y + 2, x + 4, y + ICON_SIZE, body);
        } else {
            gg.fill(x, y, x + 3, y + 1, body);
            gg.fill(x, y + 1, x + ICON_SIZE, y + ICON_SIZE, body);
            gg.fill(x + 1, y + 2, x + ICON_SIZE - 1, y + ICON_SIZE - 1,
                    blend(body, OlbTheme.BG_PANEL, 0.45f));
        }
    }

    private static int blend(int from, int to, float t) {
        t = Math.clamp(t, 0f, 1f);
        int a = (int) Mth.lerp(t, (from >>> 24) & 0xFF, (to >>> 24) & 0xFF);
        int r = (int) Mth.lerp(t, (from >>> 16) & 0xFF, (to >>> 16) & 0xFF);
        int g = (int) Mth.lerp(t, (from >>> 8) & 0xFF, (to >>> 8) & 0xFF);
        int b = (int) Mth.lerp(t, from & 0xFF, to & 0xFF);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private String trimToWidth(String text, int availW) {
        if (this.font.width(text) <= availW) return text;
        String trimmed = text;
        while (trimmed.length() > 1
                && this.font.width("\u2026" + trimmed) > availW) {
            trimmed = trimmed.substring(1);
        }
        return "\u2026" + trimmed;
    }


    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int mx = (int) event.x();
        int my = (int) event.y();
        int btn = event.button();

        if (mx < panelX || mx >= panelX + PANEL_W
                || my < panelY || my >= panelY + panelH) {
            close();
            return true;
        }

        if (btn == 0 && overScrollbar(mx, my)) {
            BarGeom bar = scrollbar();
            if (my >= bar.thumbY() && my < bar.thumbY() + bar.thumbH()) {
                draggingThumb = true;
                dragOffset = my - bar.thumbY();
            } else {
                draggingThumb = true;
                dragOffset = bar.thumbH() / 2;
                dragThumbTo(my);
            }
            return true;
        }

        if (my >= listTop && my < listBottom) {
            int index = (my - listTop + scroll) / ROW_H;
            int firstVisible = Math.max(0, scroll / ROW_H);
            int lastVisible = Math.min(rows.size() - 1,
                    (listBottom - listTop + scroll) / ROW_H);
            if (index >= firstVisible && index <= lastVisible) {
                Row hit = rows.get(index);
                selected = index;
                if (btn == 0) {
                    LogsOpener.openFolder(hit.folder);
                    close();
                    return true;
                }
                if (btn == 1) {
                    makeDefault(hit);
                    return true;
                }
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingThumb) {
            dragThumbTo((int) event.y());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingThumb = false;
        return super.mouseReleased(event);
    }

    private void dragThumbTo(int my) {
        BarGeom bar = scrollbar();
        int grabY = my - dragOffset - listTop;
        int usable = Math.max(1, bar.trackH() - bar.thumbH());
        int target = Math.round(grabY * (float) maxScroll / usable);
        scroll = Math.clamp(target, 0, maxScroll);
    }

    private void makeDefault(Row row) {
        String name = row.name.startsWith(".. ")
                ? row.name.substring(3) : row.name;
        LogsSettings.setDefaultFolder(name);
        if (!LogsSettings.getDefaultFolder().equals(name)) {
            statusMessage = "could not set default: " + name;
            statusUntil = System.currentTimeMillis() + 2500;
            return;
        }
        defaultName = name;
        statusMessage = "default folder set: " + name;
        statusUntil = System.currentTimeMillis() + 2500;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY,
                                 double scrollX, double scrollY) {
        if (maxScroll > 0
                && mouseX >= panelX && mouseX < panelX + PANEL_W
                && mouseY >= panelY && mouseY < panelY + panelH) {
            scroll = Math.clamp(scroll - (int) Math.signum(scrollY) * ROW_H,
                    0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == InputConstants.KEY_ESCAPE) {
            close();
            return true;
        }
        if (key == InputConstants.KEY_DOWN || key == InputConstants.KEY_UP) {
            if (!rows.isEmpty()) {
                int step = key == InputConstants.KEY_DOWN ? 1 : -1;
                selected = Math.clamp(selected + step, 0, rows.size() - 1);
                scrollToSelection();
            }
            return true;
        }
        if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
            if (selected >= 0 && selected < rows.size()) {
                LogsOpener.openFolder(rows.get(selected).folder);
                close();
                return true;
            }
        }
        return super.keyPressed(event);
    }

    private void scrollToSelection() {
        if (selected < 0) return;
        int rowTop = selected * ROW_H;
        if (rowTop < scroll) {
            scroll = rowTop;
        } else if (rowTop + ROW_H > scroll + (listBottom - listTop)) {
            scroll = Math.min(maxScroll, rowTop + ROW_H - (listBottom - listTop));
        }
    }

    private void close() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
