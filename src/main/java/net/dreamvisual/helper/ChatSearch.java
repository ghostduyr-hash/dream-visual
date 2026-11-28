/*
 * This file is part of Dream Visual, a fork of Arcanic Visuals (https://github.com/arcanic-su/arcanic)
 *
 * Copyright (c) 2026 Arcanic
 *
 * Dream Visual is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Dream Visual is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Dream Visual. If not, see <https://www.gnu.org/licenses/>.
 */
package net.dreamvisual.helper;

import java.time.LocalTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import net.dreamvisual.core.Lang;
import net.dreamvisual.core.Modules;
import net.dreamvisual.core.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Search in the chat: Ctrl+F in the open chat turns the input line into a search, the messages with what is typed
 * show over it (the newest first), Enter copies the top one, Esc goes back to writing.
 */
public final class ChatSearch {
    private ChatSearch() {}

    private record Line(String time, String text) {}

    private static final ArrayDeque<Line> LOG = new ArrayDeque<>();
    private static final int KEEP = 1500, SHOWN = 12;
    private static boolean on;
    private static String draft = "";

    static void add(String text) {
        if (text == null || text.isBlank()) return;
        LocalTime t = LocalTime.now();
        LOG.addFirst(new Line(String.format(Locale.ROOT, "%02d:%02d", t.getHour(), t.getMinute()), text));
        while (LOG.size() > KEEP) LOG.removeLast();
    }

    public static boolean active() {
        return on;
    }

    /** A new chat screen starts in writing mode. */
    public static void opened() {
        on = false;
    }

    private static boolean allowed() {
        ChatTools.Helper h = Modules.CHAT_HELPER;
        return h != null && h.enabled() && h.search.on();
    }

    private static List<Line> found(String query) {
        List<Line> out = new ArrayList<>();
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return out;
        for (Iterator<Line> it = LOG.iterator(); it.hasNext() && out.size() < SHOWN; ) {
            Line l = it.next();
            if (l.text().toLowerCase(Locale.ROOT).contains(q)) out.add(l);
        }
        return out;
    }

    /** A key in the chat screen; true when search took it. */
    public static boolean key(EditBox input, KeyEvent e) {
        boolean ctrl = (e.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0;
        if (ctrl && e.key() == GLFW.GLFW_KEY_F && allowed()) {
            on = !on;
            if (on) {
                draft = input.getValue();
                input.setValue("");
            } else input.setValue(draft);
            return true;
        }
        if (!on) return false;
        if (e.key() == GLFW.GLFW_KEY_ESCAPE) {
            on = false;
            input.setValue(draft);
            return true;
        }
        if (e.key() == GLFW.GLFW_KEY_ENTER || e.key() == GLFW.GLFW_KEY_KP_ENTER) {
            List<Line> hits = found(input.getValue());
            if (!hits.isEmpty()) {
                Minecraft.getInstance().keyboardHandler.setClipboard(hits.get(0).text());
                net.dreamvisual.hud.DynamicIsland.notice(Lang.tr("Сообщение скопировано"), true);
            }
            return true; // never sent: this line is a search now
        }
        return false;
    }

    /** The results over the input line. */
    public static void render(GuiGraphics g, EditBox input, int width, int height) {
        if (!on) return;
        Font font = Minecraft.getInstance().font;
        String q = input.getValue();
        List<Line> hits = found(q);
        int rowH = 11, pad = 4;
        int rows = Math.max(1, hits.size());
        int bottom = height - 16, top = bottom - rows * rowH - pad * 2 - 12;
        int right = Math.min(width - 2, 2 + 330);
        g.fill(2, top, right, bottom, 0xD0101014);
        int accent = Theme.accent() | 0xFF000000;
        g.fill(2, top, right, top + 1, accent);
        String head = Lang.tr("Поиск по чату") + (q.isBlank() ? "" : " · " + hits.size()) + "   Enter — "
                + Lang.tr("копировать") + " · Esc — " + Lang.tr("назад");
        g.drawString(font, head, 2 + pad, top + pad, 0xFFB8B8C4, false);
        int y = top + pad + 12;
        if (hits.isEmpty()) {
            g.drawString(
                    font,
                    Lang.tr(q.isBlank() ? "Напиши, что найти" : "Ничего не нашлось"),
                    2 + pad,
                    y,
                    0xFF7C7C88,
                    false);
            return;
        }
        String low = q.trim().toLowerCase(Locale.ROOT);
        for (Line l : hits) {
            int x = 2 + pad;
            g.drawString(font, l.time(), x, y, 0xFF7C7C88, false);
            x += font.width(l.time() + " ");
            String text = font.plainSubstrByWidth(l.text(), right - x - pad);
            int at = text.toLowerCase(Locale.ROOT).indexOf(low);
            if (at >= 0 && !low.isEmpty()) {
                String before = text.substring(0, at),
                        hit = text.substring(at, Math.min(text.length(), at + low.length()));
                g.drawString(font, before, x, y, 0xFFE6E6EA, false);
                int hx = x + font.width(before);
                g.fill(hx - 1, y - 1, hx + font.width(hit) + 1, y + 9, (accent & 0xFFFFFF) | 0x66000000);
                g.drawString(font, hit, hx, y, 0xFFFFFFFF, false);
                g.drawString(font, text.substring(at + hit.length()), hx + font.width(hit), y, 0xFFE6E6EA, false);
            } else g.drawString(font, text, x, y, 0xFFE6E6EA, false);
            y += rowH;
        }
    }
}
