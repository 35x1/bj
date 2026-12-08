package com.bjhelper;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * Settings menu: tabs, draggable window (drag the top bar), draggable HUD,
 * accent colour slider. Drawn by hand; mouse is polled from GLFW.
 */
public class BJScreen extends Screen {

    private static final String[] VALUES = {"A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "X"};
    private static final String[] TABS = {"GENERAL", "LOOK", "TEACH"};
    private static final int W = 360, H = 184, TITLE_H = 20, COLW = 165, BAR_W = 200;
    private static final int WHITE = 0xFFFFFFFF, GRAY = 0xFFAAAAAA, GREEN = 0xFF55FF55;
    private static final String CREDIT = "Made By o20";

    private static int tab = 0;

    private final String frameHash, heldHash;
    private boolean useHeld;
    private TextFieldWidget field;
    private boolean wasDown = true, click;
    private int listening = 0; // 0 none, 1 menu key, 2 table key
    private int dragMode = 0;  // 0 none, 1 menu window, 2 HUD, 3 colour bar
    private int lastMx, lastMy;
    private String flash = "";
    private long flashUntil;

    public BJScreen() {
        super(Text.literal("BJ Helper"));
        frameHash = BJHelper.frameHash();
        heldHash = BJHelper.heldHash();
        useHeld = frameHash == null && heldHash != null;
    }

    @Override
    protected void init() {
        field = new TextFieldWidget(textRenderer, 0, 0, 96, 16, Text.literal(""));
        field.setMaxLength(3);
        field.setPlaceholder(Text.literal("type: 10"));
        addDrawableChild(field);
    }

    // ------------------------------------------------------------ geometry
    private int baseY() { return Math.max(2, Math.min(66, height - H - 2)); }

    private int menuX() { return (width - W) / 2 + BJHelper.menuOX; }

    private int menuY() { return baseY() + BJHelper.menuOY; }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private int barX() { return menuX() + 70; }

    private int barY() { return menuY() + 48 + 42 + 3; }

    @Override
    public void renderBackground(DrawContext c, int mx, int my, float d) {
        // intentionally empty: no blur, no dark overlay -> see-through menu
    }

    @Override
    public boolean shouldPause() { return false; }

    // -------------------------------------------------------------- helpers
    private String target() { return useHeld ? heldHash : frameHash; }

    private void say(String s) { flash = s; flashUntil = System.currentTimeMillis() + 2500; }

    private void teach(String v) {
        String t = target();
        if (t == null) { say("No map targeted"); return; }
        BJHelper.CARDS.put(t, v);
        BJHelper.save();
        say("Saved: " + (v.equals("X") ? "Skip" : v));
    }

    private boolean btn(DrawContext c, int mx, int my, int x, int y, int w, int h, String label, int color) {
        boolean hover = in(mx, my, x, y, w, h);
        BJHelper.box(c, x, y, w, h, hover ? 0xD0303030 : 0xC0101010,
                hover ? BJHelper.accent() : 0x55FFFFFF);
        c.drawCenteredTextWithShadow(textRenderer, Text.literal(label), x + w / 2, y + (h - 8) / 2 + 1, color);
        return hover && click;
    }

    private boolean toggle(DrawContext c, int mx, int my, int x, int y, String label, boolean on) {
        boolean hover = in(mx, my, x, y, COLW, 18);
        BJHelper.box(c, x, y, COLW, 18, hover ? 0xD0303030 : 0xC0101010,
                hover ? BJHelper.accent() : 0x55FFFFFF);
        c.drawTextWithShadow(textRenderer, label, x + 6, y + 5, WHITE);
        String st = on ? "ON" : "OFF";
        c.drawTextWithShadow(textRenderer, st, x + COLW - 6 - textRenderer.getWidth(st), y + 5,
                on ? BJHelper.accent() : GRAY);
        return hover && click;
    }

    /** returns -1 / 0 / +1 */
    private int stepper(DrawContext c, int mx, int my, int x, int y, String label, String value) {
        c.drawTextWithShadow(textRenderer, label, x + 2, y + 5, GRAY);
        int r = 0;
        if (btn(c, mx, my, x + 78, y, 18, 18, "-", WHITE)) r = -1;
        BJHelper.box(c, x + 98, y, 36, 18, 0xC0101010, 0x55FFFFFF);
        c.drawCenteredTextWithShadow(textRenderer, Text.literal(value), x + 116, y + 5, WHITE);
        if (btn(c, mx, my, x + 136, y, 18, 18, "+", WHITE)) r = 1;
        return r;
    }

    // --------------------------------------------------------------- render
    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        long handle = client.getWindow().getHandle();
        boolean down = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        click = down && !wasDown;
        wasDown = down;

        // key capture for rebinding
        if (listening != 0) {
            field.setFocused(false);
            for (int k = 32; k <= 348; k++) {
                if (GLFW.glfwGetKey(handle, k) == GLFW.GLFW_PRESS) {
                    if (k != GLFW.GLFW_KEY_ESCAPE) {
                        if (listening == 1) BJHelper.keyOpen = k; else BJHelper.keyTable = k;
                        BJHelper.save();
                    }
                    listening = 0;
                    break;
                }
            }
        }

        // ---- dragging (menu window / HUD / colour bar)
        if (click) {
            int ox0 = menuX(), oy0 = menuY();
            if (in(mx, my, ox0, oy0, W, TITLE_H)) dragMode = 1;
            else if (tab == 1 && in(mx, my, barX(), barY() - 2, BAR_W, 16)) dragMode = 3;
            else if (!in(mx, my, ox0, oy0, W, H) && BJHelper.hudX1 > BJHelper.hudX0
                    && in(mx, my, BJHelper.hudX0 - 4, BJHelper.hudY0 - 4,
                    BJHelper.hudX1 - BJHelper.hudX0 + 8, BJHelper.hudY1 - BJHelper.hudY0 + 8)) dragMode = 2;
            if (dragMode != 0) click = false; // the drag consumed this click
        }
        if (!down && dragMode != 0) { dragMode = 0; BJHelper.save(); }
        int dx = mx - lastMx, dy = my - lastMy;
        lastMx = mx; lastMy = my;
        if (dragMode == 1) {
            BJHelper.menuOX += dx;
            BJHelper.menuOY += dy;
            int lo = -(W - 60) - (width - W) / 2, hi = width - 60 - (width - W) / 2;
            BJHelper.menuOX = Math.max(lo, Math.min(hi, BJHelper.menuOX));
            BJHelper.menuOY = Math.max(-baseY(), Math.min(height - 24 - baseY(), BJHelper.menuOY));
        } else if (dragMode == 2) {
            BJHelper.hudDX = Math.max(-width / 2, Math.min(width / 2, BJHelper.hudDX + dx));
            BJHelper.topOffset = Math.max(0, Math.min(height - 30, BJHelper.topOffset + dy));
        } else if (dragMode == 3) {
            float f = (mx - barX()) / (float) BAR_W;
            BJHelper.accentHue = Math.max(0, Math.min(359, (int) (f * 360f)));
        }

        int ox = menuX(), oy = menuY();
        int acc = BJHelper.accent();
        int x1 = ox + 10, x2 = ox + 20 + COLW;

        // ---- window + title bar
        BJHelper.box(c, ox, oy, W, H, BJHelper.bgColor(Math.min(100, Math.max(BJHelper.opacity, 55) + 10)),
                BJHelper.withAlpha(acc, 0xD0));
        c.fill(ox + 1, oy + 1, ox + W - 1, oy + TITLE_H, 0x70000000);
        c.fill(ox + 1, oy + TITLE_H, ox + W - 1, oy + TITLE_H + 1, BJHelper.withAlpha(acc, 0xB0));
        c.drawTextWithShadow(textRenderer, "BJ HELPER", ox + 8, oy + 6, acc);
        c.drawTextWithShadow(textRenderer, CREDIT, ox + W - 8 - textRenderer.getWidth(CREDIT), oy + 6, acc);

        // ---- tabs
        int tw = (W - 20 - 8) / 3;
        for (int i = 0; i < TABS.length; i++) {
            int tx = ox + 10 + i * (tw + 4);
            boolean sel = i == tab, hover = in(mx, my, tx, oy + 25, tw, 16);
            BJHelper.box(c, tx, oy + 25, tw, 16, sel ? 0xE0202020 : hover ? 0xD0303030 : 0xC0101010,
                    sel ? acc : hover ? BJHelper.withAlpha(acc, 0x99) : 0x55FFFFFF);
            c.drawCenteredTextWithShadow(textRenderer, Text.literal(TABS[i]), tx + tw / 2, oy + 29, sel ? acc : GRAY);
            if (hover && click) tab = i;
        }

        int y0 = oy + 48;

        // text field only exists on the TEACH tab
        field.visible = tab == 2;
        if (tab != 2) field.setFocused(false);
        field.setX(ox + 10);
        field.setY(y0 + 28);

        if (tab == 0) {
            // ------------------------------------------------ GENERAL
            int y = y0;
            if (toggle(c, mx, my, x1, y, "Counter", BJHelper.enabled)) { BJHelper.enabled = !BJHelper.enabled; BJHelper.save(); }
            if (toggle(c, mx, my, x2, y, "Split YOU / HOST", BJHelper.split)) { BJHelper.split = !BJHelper.split; BJHelper.save(); }
            y += 21;
            if (btn(c, mx, my, x1, y, COLW, 18, "Host is on my: " + (BJHelper.hostRight ? "RIGHT" : "LEFT"), WHITE)) {
                BJHelper.hostRight = !BJHelper.hostRight; BJHelper.save();
            }
            if (toggle(c, mx, my, x2, y, "Held maps = mine", BJHelper.useHand)) { BJHelper.useHand = !BJHelper.useHand; BJHelper.save(); }
            y += 21;
            if (toggle(c, mx, my, x1, y, "Show card list", BJHelper.showCards)) { BJHelper.showCards = !BJHelper.showCards; BJHelper.save(); }
            if (toggle(c, mx, my, x2, y, "Win / Lose text", BJHelper.verdict)) { BJHelper.verdict = !BJHelper.verdict; BJHelper.save(); }
            y += 21;
            String k1 = listening == 1 ? "press a key..." : BJHelper.keyName(BJHelper.keyOpen);
            String k2 = listening == 2 ? "press a key..." : BJHelper.keyName(BJHelper.keyTable);
            if (btn(c, mx, my, x1, y, COLW, 18, "Menu key: " + k1, listening == 1 ? 0xFFFFFF55 : WHITE)) listening = 1;
            if (btn(c, mx, my, x2, y, COLW, 18, "Table key: " + k2, listening == 2 ? 0xFFFFFF55 : WHITE)) listening = 2;
            y += 21;
            if (btn(c, mx, my, x1, y, W - 20, 18, "Set table here  (look at the lever first)", WHITE)) {
                BJHelper.setTable(client);
                say("Table saved");
            }
            y += 21;
            int r = stepper(c, mx, my, x1, y, "Range", String.valueOf(BJHelper.radius));
            if (r != 0) { BJHelper.radius = Math.max(3, Math.min(24, BJHelper.radius + r)); BJHelper.save(); }

        } else if (tab == 1) {
            // ------------------------------------------------ LOOK
            int y = y0;
            int r = stepper(c, mx, my, x1, y, "Size", String.format("%.2f", BJHelper.uiScale));
            if (r != 0) { BJHelper.uiScale = Math.max(0.5f, Math.min(2f, BJHelper.uiScale + r * 0.25f)); BJHelper.save(); }
            r = stepper(c, mx, my, x2, y, "Opacity", BJHelper.opacity + "%");
            if (r != 0) { BJHelper.opacity = Math.max(10, Math.min(100, BJHelper.opacity + r * 10)); BJHelper.save(); }
            y += 21;
            String bgName = BJHelper.BG_NAME[Math.floorMod(BJHelper.bgPreset, BJHelper.BG_NAME.length)];
            if (btn(c, mx, my, x1, y, COLW, 18, "Background: " + bgName, WHITE)) {
                BJHelper.bgPreset = (BJHelper.bgPreset + 1) % BJHelper.BG_RGB.length; BJHelper.save();
            }
            if (btn(c, mx, my, x2, y, COLW, 18, "Reset positions", WHITE)) {
                BJHelper.hudDX = 0; BJHelper.topOffset = 6; BJHelper.menuOX = 0; BJHelper.menuOY = 0;
                BJHelper.save(); say("Positions reset");
            }
            y += 21;
            // accent colour bar
            c.drawTextWithShadow(textRenderer, "Accent", x1 + 2, y + 5, GRAY);
            int bx = barX(), by = barY();
            for (int i = 0; i < BAR_W; i += 2)
                c.fill(bx + i, by, bx + i + 2, by + 12, BJHelper.hsv(i * 360f / BAR_W, 0.6f, 1f));
            int mk = bx + (int) (BJHelper.accentHue / 360f * BAR_W);
            c.fill(mk - 1, by - 2, mk + 1, by + 14, WHITE);
            BJHelper.box(c, bx + BAR_W + 8, y, ox + W - 10 - (bx + BAR_W + 8), 18, acc, 0xAAFFFFFF);
            y += 28;
            c.drawTextWithShadow(textRenderer, "Drag the number panels to move them.", x1 + 2, y, GRAY);
            c.drawTextWithShadow(textRenderer, "Drag the top bar of this menu to move it.", x1 + 2, y + 12, GRAY);

        } else {
            // ------------------------------------------------ TEACH
            c.drawTextWithShadow(textRenderer, "Hold the map, or look at its frame, then open this menu.", x1, y0, GRAY);
            String t = target();
            String status;
            if (t == null) status = "No map found - hold one or look at a card frame";
            else {
                String known = BJHelper.CARDS.get(t);
                status = (useHeld ? "Held map" : "Framed map") + ": "
                        + (known == null ? "NOT learned" : known.equals("X") ? "Skip" : "= " + known);
            }
            c.drawTextWithShadow(textRenderer, status, x1, y0 + 13, t == null ? 0xFFFFAA00 : WHITE);

            int fy = y0 + 28;
            if (btn(c, mx, my, ox + 110, fy, 40, 16, "Save", GREEN)) {
                String v = BJHelper.norm(field.getText());
                if (v == null) say("Type A 2-10 J Q K"); else { teach(v); field.setText(""); }
            }
            if (btn(c, mx, my, ox + 154, fy, 86, 16, "Source: " + (useHeld ? "Held" : "Frame"), WHITE)) useHeld = !useHeld;
            if (btn(c, mx, my, ox + 244, fy, 40, 16, "Forget", WHITE)) {
                if (t != null && BJHelper.CARDS.remove(t) != null) { BJHelper.save(); say("Forgotten"); }
            }
            if (btn(c, mx, my, ox + 288, fy, 62, 16, "Reset all", 0xFFFF5555)) {
                BJHelper.CARDS.clear(); BJHelper.save(); say("All cards reset");
            }
            for (int i = 0; i < VALUES.length; i++) {
                String v = VALUES[i];
                int bx = ox + 10 + (i % 7) * 49, by = y0 + 52 + (i / 7) * 20;
                if (btn(c, mx, my, bx, by, 45, 16, v.equals("X") ? "Skip" : v, WHITE)) teach(v);
            }
        }

        // feedback line at the bottom of the window
        if (System.currentTimeMillis() < flashUntil)
            c.drawTextWithShadow(textRenderer, flash, ox + 10, oy + H - 14, acc);

        super.render(c, mx, my, delta); // draws the text field on top
    }
}
