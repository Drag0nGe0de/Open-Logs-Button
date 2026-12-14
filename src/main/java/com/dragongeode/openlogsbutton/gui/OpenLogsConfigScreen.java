package com.dragongeode.openlogsbutton.gui;

import com.dragongeode.openlogsbutton.util.LogsOpener;
import com.dragongeode.openlogsbutton.util.LogsSettings;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class OpenLogsConfigScreen extends Screen {

    private static final int ROW_W = 264;
    private static final int CTRL_H = 20;
    private static final int HEADER_H = 12;
    private static final int DIVIDER_GAP = 8;
    private static final int SECTION_GAP = 10;
    private static final int COL_GAP = 4;
    private static final int DROP_W = 192;
    private static final int CUSTOM_W = ROW_W - DROP_W - COL_GAP;
    private static final int TOGGLE_W = 44;
    private static final int RESET_W = 20;
    private static final int DROP_ROW_H = 16;
    private static final int DROP_PAD = 4;
    private static final int MAX_DROPDOWN_ROWS = 7;
    private static final int SCROLL_STEP = 16;

    private static final org.slf4j.Logger LOGGER_UI =
            org.slf4j.LoggerFactory.getLogger("OpenLogsButton/ConfigScreen");

    private static final List<String> KNOWN_FOLDERS = List.of(
            "logs", "logs/archive", "crash-reports", "screenshots", "saves");

    private record DropEntry(String label, String value) { }

    private record DropGeom(int x, int y, int w, int h, int listTop, int rows) { }
    private record DropBar(int trackTop, int trackH, int thumbY, int thumbH) { }

    private final Screen parent;

    private Button folderDropButton;
    private Button folderCustomButton;
    private EditBox folderEditBox;
    private Button folderSaveButton;
    private EditBox hoverBox;
    private Button resetHoverButton;
    private Button shiftToggle;
    private Button doneButton;

    private boolean editMode = false;
    private boolean dropdownOpen = false;
    private int dropdownSel = -1;
    private int dropdownScroll = 0;
    private boolean dropdownDragging = false;
    private int dropdownDragOffset = 0;
    private int contentScroll = 0;
    private int maxScroll = 0;

    private int contentTop, contentBottom;
    private int headerYFolder, headerYAppear;
    private int folderRowY, hoverRowY, toggleRowY;

    private String editDraft = null;
    private List<String> gameDirFolders = List.of();

    public OpenLogsConfigScreen(Screen parent) {
        super(Component.literal("Open Logs Button settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        gameDirFolders = gameDirFolderNames();
        layout();
        int cx = this.width / 2 - ROW_W / 2;

        folderDropButton = Button.builder(
                        Component.literal(trimTail(currentFolderSafe(), DROP_W - 26)),
                        b -> openDropdown())
                .bounds(cx, folderRowY, DROP_W, CTRL_H).build();
        this.addRenderableWidget(folderDropButton);

        folderCustomButton = Button.builder(Component.literal("Custom..."),
                        b -> enterEditMode())
                .bounds(cx + DROP_W + COL_GAP, folderRowY, CUSTOM_W, CTRL_H).build();
        this.addRenderableWidget(folderCustomButton);

        folderEditBox = new EditBox(this.font, cx, folderRowY, DROP_W, CTRL_H,
                Component.literal("custom folder"));
        folderEditBox.setMaxLength(64);
        folderEditBox.setValue(editMode && editDraft != null
                ? editDraft : currentFolderSafe());
        folderEditBox.setHint(Component.literal("logs"));
        folderEditBox.setResponder(this::onFolderTyped);
        this.addRenderableWidget(folderEditBox);

        folderSaveButton = Button.builder(Component.literal("Save"),
                        b -> commitFolderEdit())
                .bounds(cx + DROP_W + COL_GAP, folderRowY, CUSTOM_W, CTRL_H).build();
        this.addRenderableWidget(folderSaveButton);

        hoverBox = new EditBox(this.font, cx, hoverRowY, ROW_W - RESET_W - COL_GAP,
                CTRL_H, Component.literal("hover text"));
        hoverBox.setMaxLength(64);
        hoverBox.setValue(LogsSettings.getHoverText());
        hoverBox.setHint(Component.literal(LogsSettings.DEFAULT_HOVER_TEXT));
        hoverBox.setResponder(v -> {
            try {
                LogsSettings.setHoverText(v);
            } catch (Throwable t) {
                LOGGER_UI.warn("hover text save failed", t);
            }
        });
        this.addRenderableWidget(hoverBox);

        resetHoverButton = Button.builder(Component.empty(), b -> resetHoverText())
                .bounds(cx + ROW_W - RESET_W, hoverRowY, RESET_W, CTRL_H).build();
        resetHoverButton.setTooltip(Tooltip.create(Component.literal("Reset to default")));
        this.addRenderableWidget(resetHoverButton);

        shiftToggle = this.addRenderableWidget(Button.builder(
                Component.literal(shiftLabel()),
                b -> {
                    try {
                        LogsSettings.setShiftClickOpen(!LogsSettings.isShiftClickOpen());
                    } catch (Throwable t) {
                        LOGGER_UI.warn("shift-click toggle save failed", t);
                    }
                    if (b != null) {
                        b.setMessage(Component.literal(shiftLabel()));
                    }
                }).bounds(cx + ROW_W - TOGGLE_W, toggleRowY, TOGGLE_W, CTRL_H).build());

        doneButton = this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE,
                        b -> onClose())
                .bounds(this.width / 2 - 100, this.height - 26, 200, 20).build());

        applyPosAll();
    }

    private void layout() {
        contentTop = Math.max(34, this.height / 2 - 76);
        int y = contentTop;
        toggleRowY = y;
        y += CTRL_H + SECTION_GAP;
        headerYFolder = y;
        y += HEADER_H + DIVIDER_GAP;
        folderRowY = y;
        y += CTRL_H + SECTION_GAP;
        headerYAppear = y;
        y += HEADER_H + DIVIDER_GAP;
        hoverRowY = y;
        y += CTRL_H;
        contentBottom = y;
        maxScroll = Math.max(0, contentBottom - bandBottom());
        contentScroll = Mth.clamp(contentScroll, 0, maxScroll);
    }

    private int bandTop() {
        return contentTop - 4;
    }

    private int bandBottom() {
        return this.height - 28;
    }


    private void applyPosAll() {
        applyPos(folderDropButton, folderRowY, !editMode);
        applyPos(folderCustomButton, folderRowY, !editMode);
        applyPos(folderEditBox, folderRowY, editMode);
        applyPos(folderSaveButton, folderRowY, editMode);
        applyPos(hoverBox, hoverRowY, true);
        applyPos(resetHoverButton, hoverRowY, true);
        applyPos(shiftToggle, toggleRowY, true);
    }

    private void applyPos(AbstractWidget w, int baseY, boolean shown) {
        if (w == null) return;
        int y = baseY - contentScroll;
        w.setY(y);
        boolean inBand = y + w.getHeight() > bandTop() && y < bandBottom();
        w.visible = shown && inBand;
        w.active = shown && inBand;
    }


    private String currentFolderSafe() {
        try {
            String v = LogsSettings.getDefaultFolder();
            return (v == null || v.isBlank()) ? "logs" : v;
        } catch (Throwable t) {
            LOGGER_UI.warn("could not read the default folder - using 'logs'", t);
            return "logs";
        }
    }

    private String shiftLabel() {
        return LogsSettings.isShiftClickOpen() ? "ON" : "OFF";
    }


    private List<DropEntry> dropdownEntries() {
        List<DropEntry> out = new ArrayList<>();
        String cur = currentFolderSafe();
        for (String k : KNOWN_FOLDERS) {
            out.add(new DropEntry(k, k));
        }
        for (String name : gameDirFolders) {
            if (out.stream().noneMatch(e -> e.value().equalsIgnoreCase(name))) {
                out.add(new DropEntry(name, name));
            }
        }
        if (cur != null && out.stream().noneMatch(e -> e.value().equalsIgnoreCase(cur))) {
            out.add(new DropEntry(cur, cur));
        }
        return out;
    }

    private int dropdownVisibleEntries() {
        return Math.min(dropdownEntries().size(), MAX_DROPDOWN_ROWS);
    }

    private int dropdownMaxScroll() {
        return Math.max(0,
                (dropdownEntries().size() - dropdownVisibleEntries()) * DROP_ROW_H);
    }

    private List<String> gameDirFolderNames() {
        List<String> out = new ArrayList<>();
        try {
            Path gameDir = LogsOpener.gameDir();
            if (gameDir != null && Files.isDirectory(gameDir)) {
                try (var stream = Files.list(gameDir)) {
                    for (Path p : stream.toList()) {
                        if (Files.isDirectory(p)) {
                            out.add(p.getFileName().toString());
                        }
                    }
                }
            }
        } catch (Throwable t) {
            LOGGER_UI.debug("could not list the game directory", t);
        }
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    private DropGeom dropGeom() {
        int cx = this.width / 2 - ROW_W / 2;
        int rows = dropdownVisibleEntries();
        int h = rows * DROP_ROW_H + DROP_PAD * 2;
        int below = folderRowY - contentScroll + CTRL_H + 2;
        int above = folderRowY - contentScroll - h - 2;
        int top;
        if (below + h <= bandBottom()) {
            top = below;
        } else if (above >= bandTop()) {
            top = above;
        } else {
            top = Mth.clamp(below, bandTop(), Math.max(bandTop(), bandBottom() - h));
        }
        return new DropGeom(cx, top, ROW_W, h, top + DROP_PAD, rows);
    }

    private DropBar dropBar() {
        DropGeom g = dropGeom();
        int trackTop = g.y() + 2;
        int trackH = g.h() - 4;
        int thumbH = Math.max(12, (int) (trackH * Math.max(0.25f,
                (float) trackH / (float) (trackH + dropdownMaxScroll()))));
        int thumbY = trackTop + (int) ((trackH - thumbH)
                * ((float) dropdownScroll / dropdownMaxScroll()));
        return new DropBar(trackTop, trackH, thumbY, thumbH);
    }

    private void openDropdown() {
        dropdownOpen = true;
        dropdownSel = -1;
        dropdownScroll = 0;
        this.setFocused(null);
    }

    private void closeDropdown() {
        dropdownOpen = false;
        dropdownSel = -1;
    }

    private void renderDropdown(GuiGraphicsExtractor gg, int mx, int my) {
        DropGeom g = dropGeom();
        List<DropEntry> entries = dropdownEntries();
        dropdownScroll = Mth.clamp(dropdownScroll, 0, dropdownMaxScroll());
        int first = dropdownScroll / DROP_ROW_H;
        String cur = currentFolderSafe();
        boolean scrolled = dropdownMaxScroll() > 0;
        int textAvailW = g.w() - (scrolled ? 20 : 12);

        gg.fill(g.x(), g.y(), g.x() + g.w(), g.y() + g.h(), OlbTheme.BG_DARK);
        OlbTheme.drawPanel(gg, g.x(), g.y(), g.w(), g.h());
        gg.enableScissor(g.x(), g.y() + 1, g.x() + g.w(), g.y() + g.h() - 1);

        for (int row = 0; row < g.rows(); row++) {
            int idx = first + row;
            if (idx >= entries.size()) break;
            DropEntry e = entries.get(idx);
            int ry = g.listTop() + row * DROP_ROW_H;
            boolean hovered = mx >= g.x() && mx < g.x() + g.w()
                    && my >= ry && my < ry + DROP_ROW_H;
            if (hovered || idx == dropdownSel) {
                gg.fill(g.x() + 2, ry, g.x() + g.w() - 2, ry + DROP_ROW_H,
                        OlbTheme.ROW_HOVER);
            }
            int textColor = OlbTheme.TEXT_PRIMARY;
            if (e.value() != null && e.value().equals(cur)) {
                gg.fill(g.x() + 2, ry + 2, g.x() + 4, ry + DROP_ROW_H - 2,
                        OlbTheme.ACCENT);
                textColor = OlbTheme.ACCENT;
            }
            gg.text(this.font, trimTail(e.label(), textAvailW), g.x() + 8,
                    ry + (DROP_ROW_H - this.font.lineHeight) / 2 + 1, textColor, false);
        }

        gg.disableScissor();

        if (scrolled) {
            int barX = g.x() + g.w() - 6;
            int trackTop = g.y() + 2;
            int trackH = g.h() - 4;
            int thumbH = Math.max(12, (int) (trackH * Math.max(0.25f,
                    (float) trackH / (float) (trackH + dropdownMaxScroll()))));
            int thumbY = trackTop + (int) ((trackH - thumbH)
                    * ((float) dropdownScroll / dropdownMaxScroll()));
            gg.fill(barX, trackTop, barX + 3, trackTop + trackH, OlbTheme.BG_PANEL);
            gg.fill(barX, thumbY, barX + 3, thumbY + thumbH, OlbTheme.ACCENT);
        }
    }

    private void pickDropdown(int idx) {
        closeDropdown();
        List<DropEntry> entries = dropdownEntries();
        try {
            if (idx < 0 || idx >= entries.size()) return;
            String value = entries.get(idx).value();
            if (value != null && !value.isBlank()) {
                LogsSettings.setDefaultFolder(value);
                refreshDropButton();
            }
        } catch (Throwable t) {
            LOGGER_UI.warn("dropdown pick failed", t);
        }
    }

    private void refreshDropButton() {
        if (folderDropButton != null) {
            folderDropButton.setMessage(
                    Component.literal(trimTail(currentFolderSafe(), DROP_W - 26)));
        }
    }


    private void enterEditMode() {
        editMode = true;
        closeDropdown();
        editDraft = currentFolderSafe();
        if (folderEditBox != null) {
            folderEditBox.setValue(editDraft);
            try {
                folderEditBox.moveCursorToEnd(false);
            } catch (Throwable ignored) {
            }
        }
        applyPosAll();
        if (folderEditBox != null) {
            this.setFocused(folderEditBox);
        }
    }

    private void exitEditMode() {
        editMode = false;
        editDraft = null;
        applyPosAll();
        this.setFocused(null);
    }

    private void onFolderTyped(String v) {
        editDraft = v;
    }

    private void commitFolderEdit() {
        if (folderEditBox == null) {
            exitEditMode();
            return;
        }
        try {
            String raw = folderEditBox.getValue();
            String clean = LogsOpener.sanitizeFolderSubpath(raw);
            if (clean == null) {
                return;
            }
            String target = clean.isEmpty() ? "logs" : clean;
            LogsSettings.setDefaultFolder(target);
            refreshDropButton();
        } catch (Throwable t) {
            LOGGER_UI.warn("folder commit failed - keeping the old value", t);
            return;
        }
        exitEditMode();
    }


    private String trimTail(String text, int availW) {
        if (text == null) return "";
        if (this.font.width(text) <= availW) return text;
        String t = text;
        while (t.length() > 1 && this.font.width(t + "\u2026") > availW) {
            t = t.substring(0, t.length() - 1);
        }
        return t + "\u2026";
    }


    @Override
    public void extractRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float delta) {
        boolean clipped = bandBottom() > bandTop();
        if (clipped) {
            gg.enableScissor(0, bandTop(), this.width, bandBottom());
        }
        super.extractRenderState(gg, mouseX, mouseY, delta);
        if (!editMode && folderDropButton != null) {
            drawChevron(gg,
                    folderDropButton.getX() + DROP_W - 12,
                    folderRowY - contentScroll + (CTRL_H - 3) / 2,
                    dropdownOpen);
        }
        if (resetHoverButton != null && resetHoverButton.visible) {
            drawResetIcon(gg,
                    resetHoverButton.getX() + (RESET_W - 15) / 2,
                    resetHoverButton.getY() + (CTRL_H - 15) / 2,
                    resetHoverButton.isHovered()
                            ? OlbTheme.TEXT_BRIGHT : OlbTheme.TEXT_PRIMARY);
        }
        if (clipped) {
            gg.disableScissor();
        }
        if (doneButton != null) {
            doneButton.extractRenderState(gg, mouseX, mouseY, delta);
        }

        int cx = this.width / 2 - ROW_W / 2;
        gg.centeredText(this.font, this.title, this.width / 2,
                contentTop - 20, OlbTheme.TEXT_BRIGHT);

        drawHeader(gg, cx, headerYFolder - contentScroll, "FOLDER");
        drawHeader(gg, cx, headerYAppear - contentScroll, "APPEARANCE");

        gg.text(this.font, "Folder Picker (shift + click)", cx,
                toggleRowY - contentScroll + (CTRL_H - this.font.lineHeight) / 2 + 1,
                OlbTheme.TEXT_DIM, false);

        if (dropdownOpen) {
            renderDropdown(gg, mouseX, mouseY);
        }
    }

    private void drawHeader(GuiGraphicsExtractor gg, int x, int y, String text) {
        gg.text(this.font, text, x, y, OlbTheme.TEXT_DIM, false);
        gg.fill(x, y + HEADER_H - 2, x + ROW_W, y + HEADER_H - 1, OlbTheme.BORDER);
    }

    private void drawChevron(GuiGraphicsExtractor gg, int x, int y, boolean up) {
        int c = OlbTheme.TEXT_DIM;
        if (!up) {
            gg.fill(x, y, x + 1, y + 1, c);
            gg.fill(x + 4, y, x + 5, y + 1, c);
            gg.fill(x + 1, y + 1, x + 2, y + 2, c);
            gg.fill(x + 3, y + 1, x + 4, y + 2, c);
            gg.fill(x + 2, y + 2, x + 3, y + 3, c);
        } else {
            gg.fill(x + 2, y, x + 3, y + 1, c);
            gg.fill(x + 1, y + 1, x + 2, y + 2, c);
            gg.fill(x + 3, y + 1, x + 4, y + 2, c);
            gg.fill(x, y + 2, x + 1, y + 3, c);
            gg.fill(x + 4, y + 2, x + 5, y + 3, c);
        }
    }

    private void drawResetIcon(GuiGraphicsExtractor gg, int x, int y, int c) {
        drawResetGlyph(gg, x + 1, y, OlbTheme.BG_DARK);
        drawResetGlyph(gg, x - 1, y, OlbTheme.BG_DARK);
        drawResetGlyph(gg, x, y + 1, OlbTheme.BG_DARK);
        drawResetGlyph(gg, x, y - 1, OlbTheme.BG_DARK);
        drawResetGlyph(gg, x, y, c);
    }

    private void drawResetGlyph(GuiGraphicsExtractor gg, int x, int y, int c) {
        gg.fill(x + 6, y + 2, x + 11, y + 3, c);
        gg.fill(x + 1, y + 3, x + 4, y + 4, c);
        gg.fill(x + 5, y + 3, x + 13, y + 4, c);
        gg.fill(x + 1, y + 4, x + 15, y + 5, c);
        gg.fill(x + 1, y + 5, x + 7, y + 6, c);
        gg.fill(x + 11, y + 5, x + 15, y + 6, c);
        gg.fill(x + 1, y + 6, x + 8, y + 7, c);
        gg.fill(x + 12, y + 6, x + 15, y + 7, c);
        gg.fill(x + 1, y + 7, x + 9, y + 8, c);
        gg.fill(x + 12, y + 7, x + 15, y + 8, c);
        gg.fill(x + 1, y + 8, x + 9, y + 9, c);
        gg.fill(x + 13, y + 8, x + 15, y + 9, c);
        gg.fill(x + 1, y + 9, x + 8, y + 10, c);
        gg.fill(x + 12, y + 9, x + 15, y + 10, c);
        gg.fill(x + 1, y + 10, x + 7, y + 11, c);
        gg.fill(x + 12, y + 10, x + 15, y + 11, c);
        gg.fill(x + 10, y + 11, x + 14, y + 12, c);
        gg.fill(x + 7, y + 12, x + 13, y + 13, c);
        gg.fill(x + 7, y + 13, x + 12, y + 14, c);
    }

    private void resetHoverText() {
        try {
            LogsSettings.setHoverText(LogsSettings.DEFAULT_HOVER_TEXT);
        } catch (Throwable t) {
            LOGGER_UI.warn("hover text reset failed", t);
        }
        if (hoverBox != null) {
            hoverBox.setValue(LogsSettings.DEFAULT_HOVER_TEXT);
        }
    }


    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int mx = (int) event.x();
        int my = (int) event.y();
        if (dropdownOpen) {
            DropGeom g = dropGeom();
            List<DropEntry> entries = dropdownEntries();
            if (mx >= g.x() && mx < g.x() + g.w() && my >= g.y() && my < g.y() + g.h()) {
                boolean overBar = dropdownMaxScroll() > 0 && mx >= g.x() + g.w() - 9;
                if (overBar && event.button() == 1) {
                    DropBar bar = dropBar();
                    if (my >= bar.thumbY() && my < bar.thumbY() + bar.thumbH()) {
                        dropdownDragging = true;
                        dropdownDragOffset = my - bar.thumbY();
                    } else {
                        dropdownDragging = true;
                        dropdownDragOffset = bar.thumbH() / 2;
                        dragDropdownTo(my);
                    }
                } else if (!overBar && my >= g.listTop()) {
                    int row = (my - g.listTop()) / DROP_ROW_H;
                    if (row >= 0 && row < g.rows()) {
                        int idx = dropdownScroll / DROP_ROW_H + row;
                        if (idx >= 0 && idx < entries.size()) {
                            pickDropdown(idx);
                        }
                    }
                }
            } else {
                closeDropdown();
            }
            return true;
        }
        EditBox clickedBox = boxUnder(mx, my);
        if (clickedBox != null) {
            if (this.getFocused() != clickedBox) {
                this.setFocused(clickedBox);
            }
        } else if (this.getFocused() instanceof EditBox) {
            this.setFocused(null);
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (dropdownDragging) {
            dragDropdownTo((int) event.y());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dropdownDragging = false;
        return super.mouseReleased(event);
    }

    private void dragDropdownTo(int my) {
        DropBar bar = dropBar();
        int grabY = my - dropdownDragOffset - bar.trackTop();
        int usable = Math.max(1, bar.trackH() - bar.thumbH());
        int target = Math.round(grabY * (float) dropdownMaxScroll() / usable);
        dropdownScroll = Mth.clamp(target, 0, dropdownMaxScroll());
    }

    private boolean overBox(EditBox box, double px, double py) {
        return box != null && box.visible
                && px >= box.getX() && px < box.getX() + box.getWidth()
                && py >= box.getY() && py < box.getY() + box.getHeight();
    }

    private EditBox boxUnder(double px, double py) {
        if (overBox(folderEditBox, px, py)) return folderEditBox;
        if (overBox(hoverBox, px, py)) return hoverBox;
        return null;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY,
                                 double scrollX, double scrollY) {
        if (dropdownOpen) {
            dropdownScroll = Mth.clamp(
                    dropdownScroll - (int) Math.signum(scrollY) * DROP_ROW_H,
                    0, dropdownMaxScroll());
            return true;
        }
        if (maxScroll > 0) {
            int before = this.contentScroll;
            this.contentScroll = Mth.clamp(
                    this.contentScroll - (int) Math.signum(scrollY) * SCROLL_STEP,
                    0, maxScroll);
            if (this.contentScroll != before) {
                applyPosAll();
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (dropdownOpen) {
            List<DropEntry> entries = dropdownEntries();
            if (key == InputConstants.KEY_ESCAPE) {
                closeDropdown();
                return true;
            }
            if (key == InputConstants.KEY_DOWN) {
                dropdownSel = Mth.clamp(dropdownSel + 1, 0, entries.size() - 1);
                scrollDropdownToSelection();
                return true;
            }
            if (key == InputConstants.KEY_UP) {
                dropdownSel = Mth.clamp(dropdownSel - 1, 0, entries.size() - 1);
                scrollDropdownToSelection();
                return true;
            }
            if ((key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER)
                    && dropdownSel >= 0) {
                pickDropdown(dropdownSel);
                return true;
            }
            return true;
        }
        if (editMode) {
            if (key == InputConstants.KEY_ESCAPE) {
                exitEditMode();
                return true;
            }
            if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
                commitFolderEdit();
                return true;
            }
        }
        return super.keyPressed(event);
    }

    private void scrollDropdownToSelection() {
        if (dropdownSel < 0 || dropdownSel >= dropdownEntries().size()) {
            return;
        }
        int rowTop = dropdownSel * DROP_ROW_H;
        int visible = dropdownVisibleEntries() * DROP_ROW_H;
        if (rowTop < dropdownScroll) {
            dropdownScroll = rowTop;
        } else if (rowTop + DROP_ROW_H > dropdownScroll + visible) {
            dropdownScroll = Math.min(dropdownMaxScroll(),
                    rowTop + DROP_ROW_H - visible);
        }
    }

    @Override
    public void onClose() {
        if (editMode) {
            try {
                commitFolderEdit();
            } catch (Throwable ignored) {
            }
        }
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(parent);
        }
    }
}
