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
package net.dreamvisual.gui.dream;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Config;
import net.dreamvisual.core.Keys;
import net.dreamvisual.core.Lang;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Modules;
import net.dreamvisual.core.Setting;
import net.dreamvisual.core.UiSound;
import net.dreamvisual.render.BrandLogo;
import net.dreamvisual.render.Px;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.lwjgl.glfw.GLFW;

/**
 * The minimal click menu, as one window: a title bar to drag it by (with the search in it), the categories down the
 * left, the functions of the chosen one in two columns on the right. Left click switches a function, right click opens
 * its settings right under it. Quiet colours, one accent, thin lines; every change eases.
 */
public final class ClickGui extends DreamScreen {
    // where the window stands (as a share of the screen, so it survives a resize), the chosen category and which
    // functions are open: kept in the config
    private static float winX = -1.0F, winY = -1.0F;
    private static Category chosen = Category.COMBAT;
    private static final Set<String> OPEN = new HashSet<>();

    private final Map<String, Float> scroll = new HashMap<>();
    private final Map<String, Float> scrollTo = new HashMap<>();
    private final Map<String, Float> anim = new HashMap<>();
    private final List<RowHit> rows = new ArrayList<>();
    private final List<Slider> sliders = new ArrayList<>();

    private String search = "";
    private boolean dragging;
    private int dragDX, dragDY;
    private Slider sliding;
    private Setting.Colour palette;
    private Object capture;
    private Setting.Text editing;
    // this frame's window, title bar and content area
    private int wx, wy, ww, wh, barH, cx0, cy0, cw0, ch0;
    private String view = "";
    // Wardrobe (3) or Effect Studio (4), shown in the content area instead of the functions; null = functions
    private DreamPanel page;
    private int pageId;
    private int px0, py0, pw0, ph0;

    public ClickGui(Screen parent) {
        super("Dream Visual", parent);
    }

    // ------------------------------------------------------------------ sizes

    private static int u(double n) {
        return DreamUi.u(n);
    }

    private static final int WINDOW = 0xF50B0C10;
    private static final int BAR = 0xFF101117;
    private static final int SIDE = 0xFF0E0F14;
    private static final int LINE = 0x14FFFFFF;

    // ------------------------------------------------------------------ drawing

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        if (this.minecraft.level != null) this.renderBlurredBackground(g);
        super.render(g, mouseX, mouseY, delta);
        if (this.page != null) {
            this.page.frame(this.px0, this.py0, this.pw0, this.ph0);
            this.page.render(g, mouseX, mouseY, delta);
        }
    }

    private void openPage(int to) {
        if (this.page != null && this.pageId == to) return;
        this.closePage();
        this.page = DreamPanel.inside(this, to);
        this.page.init(this.width, this.height);
        this.pageId = to;
        this.search = "";
        UiSound.play("tab");
    }

    private void closePage() {
        if (this.page == null) return;
        this.page.leave();
        this.page = null;
        this.pageId = 0;
    }

    private boolean inPage(int x, int y) {
        return this.page != null
                && x >= this.px0
                && y >= this.py0
                && x < this.px0 + this.pw0
                && y < this.py0 + this.ph0;
    }

    @Override
    protected void draw(GuiGraphics g, float dt) {
        int w = Px.width(), h = Px.height();
        if (this.minecraft.level == null) DreamUi.backdrop(g, 1.0F);
        Px.rect(g, 0, 0, w, h, Px.a(0xFF000000, Math.round(90 * this.opened)));
        this.rows.clear();
        this.sliders.clear();

        // the window: centred the first time, then wherever it was dragged
        this.ww = Math.min(u(860), w - u(40));
        this.wh = Math.min(u(580), h - u(80));
        if (winX < 0.0F) {
            winX = (float) (w - this.ww) / 2.0F / w;
            winY = (float) (h - this.wh) / 2.0F / h;
        }
        this.wx = Math.max(0, Math.min(w - this.ww, Math.round(winX * w)));
        this.wy = Math.max(0, Math.min(h - this.wh, Math.round(winY * h)));
        float in = this.opened;
        int lift = Math.round((1.0F - in) * u(16));
        this.wy += lift;
        if (net.dreamvisual.fx.Christmas.guiOn()) net.dreamvisual.gui.XmasDecor.snow(g, w, h, DreamUi.time(), in, 0.6F);
        Px.fade = in;
        int x = this.wx, y = this.wy, ww = this.ww, wh = this.wh, r = u(14);
        Px.shadow(g, x, y, ww, wh, u(32), 0x80000000);
        Px.round(g, x, y, ww, wh, r, WINDOW);

        // the side bar
        int sideW = u(190);
        this.barH = u(60);
        Px.round(g, x, y, sideW, wh, r, SIDE);
        Px.rect(g, x + sideW - r, y, r, wh, SIDE);
        Px.rect(g, x + sideW, y, 1, wh, LINE);
        // a soft wash of the accent under the title bar
        Px.vgrad(g, x + sideW + 1, y + this.barH, ww - sideW - 1, u(150), Px.a(DreamUi.accent(), 26), 0x00000000);
        this.titleBar(g, x, y, ww, sideW);
        this.sideBar(g, x, y + this.barH, sideW, wh - this.barH, dt);

        // the content
        this.cx0 = x + sideW + u(18);
        this.cy0 = y + this.barH + u(8);
        this.cw0 = ww - sideW - u(36);
        this.ch0 = wh - this.barH - u(8) - u(34);
        this.content(g, dt);

        // the status line at the bottom
        String hint = this.page != null
                ? ""
                : this.capture != null
                        ? tr("Нажми клавишу · Esc — убрать")
                        : tr("ЛКМ — включить   ·   ПКМ — настройки   ·   тяни за заголовок");
        Px.text(g, hint, this.cx0, y + wh - u(24), Px.Weight.MEDIUM, u(10.5), Px.a(DreamUi.MUTED, 150));
        Px.outline(g, x, y, ww, wh, r, LINE);
        if (net.dreamvisual.fx.Christmas.guiOn()) {
            // snow on the window's top edge, a string of lights hanging under it
            net.dreamvisual.gui.XmasDecor.cap(g, x + r / 2, y, ww - r, u(20), in);
            net.dreamvisual.gui.XmasDecor.edgeLights(g, x + r, y + wh - u(2), ww - 2 * r, in);
        }
        Px.fade = 1.0F;
    }

    private void titleBar(GuiGraphics g, int x, int y, int ww, int sideW) {
        int bh = this.barH;
        // the logo and the name, over the side bar
        int ls = u(30);
        BrandLogo.mark(g, x + u(16), y + (bh - ls) / 2, ls, this.opened);
        Px.text(g, "Dream Visual", x + u(16) + ls + u(10), y + bh / 2 - u(15), Px.Weight.BOLD, u(15), DreamUi.TEXT);
        Px.text(g, "Click GUI", x + u(16) + ls + u(10), y + bh / 2 + u(3), Px.Weight.MEDIUM, u(10.5), DreamUi.MUTED);
        Px.rect(g, x + u(14), y + bh - 1, sideW - u(28), 1, LINE);
        // the line under the bar, right of the side bar
        Px.rect(g, x + sideW, y + bh - 1, ww - sideW, 1, LINE);
        // close, far right
        int cs = u(32), csx = x + ww - u(14) - cs, csy = y + (bh - cs) / 2;
        float ch = this.hover("click:close");
        Px.round(g, csx, csy, cs, cs, u(9), Px.mix(0x10FFFFFF, Px.a(DreamUi.DANGER, 60), ch));
        Px.icon(
                g,
                "a.x",
                csx + (cs - u(14)) / 2,
                csy + (cs - u(14)) / 2,
                u(14),
                Px.mix(DreamUi.MUTED, DreamUi.TEXT, ch));
        this.hit("click:close", csx, csy, cs, cs, this::onClose);
        ww -= cs + u(10);
        // the search
        int sh = u(32), sw = Math.min(u(360), ww - sideW - u(60));
        int sx = x + sideW + u(18), sy = y + (bh - sh) / 2;
        boolean focus = !this.search.isEmpty();
        Px.round(g, sx, sy, sw, sh, sh / 2, focus ? 0xFF1A1B24 : 0xFF14151B);
        Px.outline(g, sx, sy, sw, sh, sh / 2, focus ? Px.a(DreamUi.accent(), 130) : LINE);
        Px.icon(g, "a.search", sx + u(12), sy + (sh - u(13)) / 2, u(13), DreamUi.MUTED);
        String shown = this.search.isEmpty() ? tr("Поиск функций") : this.search;
        Px.text(
                g,
                shown,
                sx + u(32),
                sy + (sh - u(12.5)) / 2,
                Px.Weight.MEDIUM,
                u(12.5),
                this.search.isEmpty() ? DreamUi.FAINT : DreamUi.TEXT);
        if (!this.search.isEmpty() && (System.currentTimeMillis() / 500L & 1L) == 0L) {
            int cx = sx + u(32) + Px.textWidth(this.search, Px.Weight.MEDIUM, u(12.5)) + u(2);
            Px.rect(g, cx, sy + u(8), Math.max(1, u(1.5)), sh - u(16), DreamUi.accent());
        }
    }

    private void sideBar(GuiGraphics g, int x, int y, int w, int h, float dt) {
        Px.text(g, tr("Модули").toUpperCase(Locale.ROOT), x + u(22), y + u(14), Px.Weight.BOLD, u(10), DreamUi.FAINT);
        // the rows shrink a little when the window is short, so the categories and the seven style pages all fit
        int cats = 0;
        for (Category c : Category.values()) if (!this.modules(c, "").isEmpty()) cats++;
        int room = h - u(32) - u(30) - u(36);
        int ry = y + u(32), rh = Math.max(u(20), Math.min(u(28), room / (cats + 7) - u(2)));
        int total = 0;
        for (Module m : Modules.everything()) if (m != Modules.PREFS && m.enabled()) total++;
        // foot: how much is on
        int fy = y + h - u(30);
        Px.round(g, x + u(22), fy + u(4), u(7), u(7), u(4), DreamUi.GOOD);
        Px.text(g, tr("Включено") + ": " + total, x + u(36), fy + u(1), Px.Weight.SEMIBOLD, u(11.5), DreamUi.MUTED);
        for (Category c : Category.values()) {
            List<Module> ms = this.modules(c, "");
            if (ms.isEmpty()) continue;
            int on = 0;
            for (Module m : ms) if (m.enabled()) on++;
            String key = "cat:" + c;
            boolean sel = c == chosen && this.search.isEmpty() && this.page == null;
            float s = this.approach(key + ":sel", sel ? 1.0F : 0.0F, dt * 12.0F);
            float hv = this.hover(key);
            int bx = x + u(10), bw = w - u(20);
            if (s > 0.01F) {
                Px.round(g, bx, ry, bw, rh, u(8), Px.a(0xFFFFFFFF, Math.round(22 * s)));
                Px.round(g, bx, ry, bw, rh, u(8), Px.a(DreamUi.accent(), Math.round(18 * s)));
                Px.outline(g, bx, ry, bw, rh, u(8), Px.a(0xFFFFFFFF, Math.round(20 * s)));
                Px.round(
                        g,
                        bx + u(1),
                        ry + u(9),
                        Math.max(2, u(3)),
                        rh - u(18),
                        u(2),
                        Px.a(DreamUi.accent(), Math.round(255 * s)));
            } else if (hv > 0.01F) Px.round(g, bx, ry, bw, rh, u(8), Px.a(0xFFFFFFFF, Math.round(12 * hv)));
            int tc = Px.mix(Px.mix(DreamUi.MUTED, DreamUi.TEXT, hv * 0.7F), DreamUi.TEXT, s);
            int tx = bx + u(14);
            if (Px.hasIcon(c.icon)) {
                Px.icon(
                        g,
                        c.icon,
                        tx,
                        ry + (rh - u(14)) / 2,
                        u(14),
                        Px.mix(Px.mix(DreamUi.MUTED, DreamUi.TEXT, hv), DreamUi.accentText(), s));
                tx += u(24);
            }
            Px.text(
                    g,
                    Px.ellipsize(tr(c.title), Px.Weight.SEMIBOLD, u(13), bw - u(76)),
                    tx,
                    ry + (rh - u(13)) / 2,
                    Px.Weight.SEMIBOLD,
                    u(13),
                    tc);
            if (on > 0) {
                // the count of what is on, as a badge: lit in the accent while chosen
                String n = String.valueOf(on);
                int fs = u(10), bh = u(18);
                int bw2 = Math.max(u(22), Px.textWidth(n, Px.Weight.BOLD, fs) + u(12));
                int bx2 = bx + bw - u(8) - bw2, by2 = ry + (rh - bh) / 2;
                Px.round(g, bx2, by2, bw2, bh, bh / 2, Px.mix(0x1AFFFFFF, DreamUi.accent(), s));
                Px.textCenter(
                        g,
                        n,
                        bx2 + bw2 / 2,
                        by2 + (bh - fs) / 2,
                        Px.Weight.BOLD,
                        fs,
                        Px.mix(DreamUi.MUTED, 0xFFFFFFFF, s));
            }
            this.hit(key, bx, ry, bw, rh, () -> {
                chosen = c;
                this.closePage();
                this.search = "";
                Config.dirty();
            });
            ry += rh + u(2);
        }

        // Style: the wardrobe, the effect studio and the configs, shown right here in place of the functions
        ry += u(8);
        Px.text(g, tr("Стиль").toUpperCase(Locale.ROOT), x + u(22), ry + u(4), Px.Weight.BOLD, u(10), DreamUi.FAINT);
        ry += u(20);
        String[][] pages = {
            {"a.cosmetics", "Гардероб", "3"},
            {"palette", "Темы", "5"},
            {"a.sparkle", "Effect Studio", "4"},
            {"a.presets", "Конфиги", "6"},
            {"command", "Lua", "7"},
            {"download", "Каталог", "8"},
            {"users", "Discord", "9"}
        };
        for (String[] p : pages) {
            String key = "page:" + p[2];
            int to = Integer.parseInt(p[2]);
            float hv = this.hover(key);
            float s = this.approach(key + ":sel", this.pageId == to && this.search.isEmpty() ? 1.0F : 0.0F, dt * 12.0F);
            int bx = x + u(10), bw = w - u(20);
            if (s > 0.01F) {
                Px.round(g, bx, ry, bw, rh, u(8), Px.a(0xFFFFFFFF, Math.round(22 * s)));
                Px.round(g, bx, ry, bw, rh, u(8), Px.a(DreamUi.accent(), Math.round(18 * s)));
                Px.outline(g, bx, ry, bw, rh, u(8), Px.a(0xFFFFFFFF, Math.round(20 * s)));
                Px.round(
                        g,
                        bx + u(1),
                        ry + u(9),
                        Math.max(2, u(3)),
                        rh - u(18),
                        u(2),
                        Px.a(DreamUi.accent(), Math.round(255 * s)));
            } else if (hv > 0.01F) Px.round(g, bx, ry, bw, rh, u(8), Px.a(0xFFFFFFFF, Math.round(12 * hv)));
            int col = Px.mix(Px.mix(Px.mix(DreamUi.MUTED, DreamUi.TEXT, 0.7F), DreamUi.TEXT, hv), DreamUi.TEXT, s);
            Px.icon(
                    g,
                    Px.hasIcon("a." + p[0]) ? "a." + p[0] : p[0],
                    bx + u(14),
                    ry + (rh - u(14)) / 2,
                    u(14),
                    Px.mix(Px.mix(DreamUi.MUTED, DreamUi.TEXT, hv), DreamUi.accentText(), s));
            Px.text(g, tr(p[1]), bx + u(38), ry + (rh - u(13)) / 2, Px.Weight.SEMIBOLD, u(13), col);
            this.hit(key, bx, ry, bw, rh, () -> this.openPage(to));
            ry += rh + u(2);
        }
    }

    /** The chosen category's functions (or the search results) in two columns, scrolled together. */
    private void content(GuiGraphics g, float dt) {
        int x = this.cx0, y = this.cy0, w = this.cw0, h = this.ch0;
        if (!this.search.isEmpty()) this.closePage();
        if (this.page != null) {
            String[] head =
                    switch (this.pageId) {
                        case 4 -> new String[] {"Effect Studio", "Смотри эффект в деле и настраивай его"};
                        case 5 -> new String[] {"Темы", "Палитра и акцент интерфейса"};
                        case 6 -> new String[] {"Конфиги", "Сохраняй свои настройки и переключайся между ними"};
                        case 7 -> new String[] {"Lua", "Свои скрипты: функции, которые пишешь сам"};
                        case 8 -> new String[] {"Каталог", "Ресурспаки, шейдеры и моды с Modrinth прямо в игре"};
                        case 9 -> new String[] {"Discord", "Личные сообщения друзьям, не выходя из игры"};
                        default -> new String[] {"Гардероб", "Плащи, ножи, оружие и аксессуары"};
                    };
            Px.text(g, tr(head[0]), x, y + u(4), Px.Weight.BOLD, u(21), DreamUi.TEXT);
            Px.text(g, tr(head[1]), x, y + u(29), Px.Weight.MEDIUM, u(11), DreamUi.FAINT);
            this.px0 = x;
            this.py0 = y + u(50);
            this.pw0 = w + u(10);
            this.ph0 = h - u(50) + u(26);
            return;
        }
        List<Module> ms = this.search.isEmpty() ? this.modules(chosen, "") : this.found();
        String heading = this.search.isEmpty() ? tr(chosen.title) : tr("Найдено") + ": " + ms.size();
        Px.text(g, heading, x, y + u(4), Px.Weight.BOLD, u(21), DreamUi.TEXT);
        int lit = 0;
        for (Module m : ms) if (m.enabled()) lit++;
        String sub = this.search.isEmpty()
                ? ms.size() + " " + tr("функций") + " · " + lit + " " + tr("вкл") + "   " + Lang.tr(chosen.subtitle)
                : "";
        if (!sub.isEmpty())
            Px.text(
                    g,
                    Px.ellipsize(sub, Px.Weight.MEDIUM, u(11), w),
                    x,
                    y + u(29),
                    Px.Weight.MEDIUM,
                    u(11),
                    DreamUi.FAINT);
        int top = y + u(50), bottom = y + h;
        this.view = this.search.isEmpty() ? chosen.name() : "search";
        // two lanes; each function stays in its lane, so opening one does not shuffle the rest
        int gap = u(14), laneW = (w - gap) / 2;
        List<Module> left = new ArrayList<>(), right = new ArrayList<>();
        for (int i = 0; i < ms.size(); i++) (i % 2 == 0 ? left : right).add(ms.get(i));
        int hl = this.laneHeight(left, laneW, dt), hr = this.laneHeight(right, laneW, dt);
        int content = Math.max(hl, hr);
        float max = Math.max(0, content - (bottom - top));
        float to = Math.max(0, Math.min(max, this.scrollTo.getOrDefault(this.view, 0.0F)));
        this.scrollTo.put(this.view, to);
        float now = DreamUi.approach(this.scroll.getOrDefault(this.view, 0.0F), to, dt * 14.0F);
        this.scroll.put(this.view, now);
        if (ms.isEmpty()) {
            Px.text(g, tr("Ничего не нашлось"), x, top + u(6), Px.Weight.MEDIUM, u(12.5), DreamUi.FAINT);
            return;
        }
        g.enableScissor(x - u(4), top, x + w + u(4), bottom);
        this.lane(g, left, x, top - Math.round(now), laneW, top, bottom, dt);
        this.lane(g, right, x + laneW + gap, top - Math.round(now), laneW, top, bottom, dt);
        g.disableScissor();
        if (max > 0) {
            int span = bottom - top;
            int bh = Math.max(u(24), Math.round(span * (float) span / content));
            int by = top + Math.round((span - bh) * (now / max));
            Px.round(g, x + w + u(8), by, u(3), bh, u(1), 0x30FFFFFF);
        }
    }

    private int laneHeight(List<Module> ms, int w, float dt) {
        int hgt = 0;
        for (Module m : ms) hgt += u(CARD) + u(8) + Math.round(this.openAmount(m, dt) * this.settingsHeight(m, w));
        return hgt;
    }

    /** A function's card head: its name, one line of what it does, the switch. */
    private static final int CARD = 56;

    private void lane(GuiGraphics g, List<Module> ms, int x, int y, int w, int top, int bottom, float dt) {
        for (Module m : ms) y = this.moduleRow(g, m, x, y, w, top, bottom, dt) + u(8);
    }

    private List<Module> modules(Category c, String q) {
        List<Module> out = new ArrayList<>();
        for (Module m : Modules.everything()) {
            if (m.category != c || m == Modules.PREFS) continue;
            out.add(m);
        }
        return out;
    }

    private List<Module> found() {
        String q = this.search.toLowerCase(Locale.ROOT);
        List<Module> out = new ArrayList<>();
        for (Module m : Modules.everything()) {
            if (m == Modules.PREFS) continue;
            if (m.title().toLowerCase(Locale.ROOT).contains(q)
                    || m.name.toLowerCase(Locale.ROOT).contains(q)
                    || m.id.contains(q)) out.add(m);
        }
        return out;
    }

    private int moduleRow(GuiGraphics g, Module m, int x, int y, int w, int top, int bottom, float dt) {
        int rh = u(CARD);
        String key = "mod:" + m.id;
        boolean visible = y + rh > top && y < bottom;
        float lit = this.approach("lit:" + m.id, m.enabled() ? 1.0F : 0.0F, dt * 12.0F);
        float openNow = this.openAmount(m, 0.0F);
        int cardH = rh + Math.round(openNow * this.settingsHeight(m, w));
        if (y + cardH > top && y < bottom) {
            // the card behind the function and its open settings: glass that lights up in the accent when on
            float hv0 = this.hover(key);
            Px.round(g, x, y, w, cardH, u(10), Px.mix(0xFF111216, 0xFF191A20, hv0));
            if (lit > 0.01F) {
                Px.round(g, x, y, w, cardH, u(10), Px.a(DreamUi.accent(), Math.round(24 * lit)));
                Px.vgrad(
                        g,
                        x + u(4),
                        y + u(1),
                        w - u(8),
                        Math.min(cardH, rh) / 2,
                        Px.a(DreamUi.accent(), Math.round(22 * lit)),
                        0x00000000);
            }
            Px.outline(
                    g,
                    x,
                    y,
                    w,
                    cardH,
                    u(10),
                    Px.mix(Px.a(0xFFFFFF, Math.round(22 + 22 * hv0)), Px.a(DreamUi.accent(), 150), lit));
            // the accent bar on the left edge of a lit function
            if (lit > 0.01F) {
                int bh = Math.round((rh - u(24)) * lit);
                Px.round(g, x + u(1), y + (rh - bh) / 2, Math.max(2, u(3)), bh, u(2), DreamUi.accent());
            }
        }
        if (visible) {
            float hv = this.hover(key);
            int col = Px.mix(Px.mix(DreamUi.MUTED, DreamUi.TEXT, 0.75F), DreamUi.TEXT, Math.max(lit, hv));
            String name = Px.ellipsize(m.title(), Px.Weight.SEMIBOLD, u(14), w - u(110));
            Px.text(g, name, x + u(16), y + u(11), Px.Weight.SEMIBOLD, u(14), col);
            String about = Px.ellipsize(Lang.tr(m.description), Px.Weight.MEDIUM, u(10.5), w - u(32));
            Px.text(g, about, x + u(16), y + u(33), Px.Weight.MEDIUM, u(10.5), Px.a(DreamUi.MUTED, 210));
            int lh = u(36); // the controls sit on the name's line
            // the switch, right
            int sw = u(32), sh = u(18), sx = x + w - u(14) - sw, sy = y + u(9);
            Px.round(g, sx, sy, sw, sh, sh / 2, Px.mix(0xFF23252F, DreamUi.accent(), lit));
            int ks = sh - u(4);
            Px.round(
                    g,
                    sx + u(2) + Math.round((sw - u(4) - ks) * lit),
                    sy + u(2),
                    ks,
                    ks,
                    ks / 2,
                    Px.mix(0xFF8A8D99, 0xFFFFFFFF, lit));
            float open = openNow;
            if (hasSettings(m)) {
                // three dots that turn into a dash when open
                int dx = sx - u(16), dy = y + lh / 2;
                int dc = Px.a(DreamUi.MUTED, Math.round(110 + 100 * hv));
                if (open < 0.5F) {
                    for (int k = -1; k <= 1; k++) Px.circle(g, dx + k * u(4), dy, Math.max(1, u(1.3)), dc);
                } else {
                    Px.round(g, dx - u(5), dy - u(1), u(10), Math.max(2, u(2)), u(1), Px.a(DreamUi.accent(), 220));
                }
            }
            if (m.bind >= 0) {
                String b = Keys.label(m.bind);
                int bw = Px.textWidth(b, Px.Weight.MEDIUM, u(9.5)) + u(8);
                int bx = x + w - u(78) - bw;
                Px.round(g, bx, y + u(10), bw, lh - u(20), u(4), 0x14FFFFFF);
                Px.text(g, b, bx + u(4), y + (lh - u(9.5)) / 2, Px.Weight.MEDIUM, u(9.5), DreamUi.FAINT);
            }
            if (y >= top - u(2) && y + rh <= bottom + u(2)) {
                this.hit(
                        key, x, Math.max(y, top), w, Math.min(y + rh, bottom) - Math.max(y, top), () -> this.toggle(m));
                this.rows.add(new RowHit(m, x, y, w, rh));
            }
        }
        y += rh;
        float open = this.openAmount(m, dt);
        if (open > 0.001F) {
            int full = this.settingsHeight(m, w);
            int sh = Math.round(full * open);
            int clipTop = Math.max(top, y), clipBottom = Math.min(bottom, y + sh);
            if (clipBottom > clipTop) {
                g.enableScissor(x, clipTop, x + w, clipBottom);
                Px.rect(g, x + u(12), y, w - u(24), 1, LINE);
                int sy = y + u(4);
                for (Setting<?> s : settings(m)) {
                    int hh = this.rowHeight(s);
                    if (sy + hh > clipTop && sy < clipBottom)
                        this.settingRow(g, m, s, x + u(14), sy, w - u(28), hh, clipTop, clipBottom);
                    sy += hh;
                }
                this.bindRow(g, m, x + u(14), sy, w - u(28), u(24), clipTop, clipBottom);
                g.disableScissor();
            }
            y += sh;
        }
        return y;
    }

    private float openAmount(Module m, float dt) {
        String k = "open:" + m.id;
        float target = OPEN.contains(m.id) ? 1.0F : 0.0F;
        if (dt <= 0.0F) return this.anim.getOrDefault(k, target);
        return this.approach(k, target, dt * 9.0F);
    }

    private float approach(String key, float target, float speed) {
        float v = this.anim.getOrDefault(key, target);
        v = DreamUi.approach(v, target, speed);
        this.anim.put(key, v);
        return DreamUi.ease(v);
    }

    private static boolean hasSettings(Module m) {
        return true; // every function has at least its key bind
    }

    private static List<Setting<?>> settings(Module m) {
        List<Setting<?>> out = new ArrayList<>();
        // sizes are chosen where they are used (the enchant picker, the hand sizes), not in a list
        for (Setting<?> s : m.settings) if (s.visible() && !(s instanceof Setting.Sizes)) out.add(s);
        return out;
    }

    private int settingsHeight(Module m, int w) {
        int hgt = u(8) + u(24);
        for (Setting<?> s : settings(m)) hgt += this.rowHeight(s);
        return hgt;
    }

    private int rowHeight(Setting<?> s) {
        if (s instanceof Setting.Num) return u(34);
        if (s instanceof Setting.Colour c && c == this.palette) return u(24) + u(52);
        if (s instanceof Setting.Action) return u(30);
        if (s instanceof Setting.Items it) return u(24) * (1 + it.entries.size());
        return u(24);
    }

    // ------------------------------------------------------------------ settings rows

    private void settingRow(GuiGraphics g, Module m, Setting<?> s, int x, int y, int w, int h, int top, int bottom) {
        String key = "set:" + m.id + ":" + s.key;
        String name = Lang.tr(s.name);
        int fs = u(11.5);
        boolean clickable = y >= top - u(2) && y + Math.min(h, u(24)) <= bottom + u(2);
        float hv = this.hover(key);
        int label = Px.mix(DreamUi.MUTED, DreamUi.TEXT, hv);
        if (s instanceof Setting.Bool b) {
            Px.text(
                    g,
                    Px.ellipsize(name, Px.Weight.MEDIUM, fs, w - u(40)),
                    x,
                    y + (h - fs) / 2,
                    Px.Weight.MEDIUM,
                    fs,
                    label);
            float on = this.approach(key + ":on", b.get() ? 1.0F : 0.0F, 0.25F);
            int sw = u(24), sh = u(13);
            int sx = x + w - sw, sy = y + (h - sh) / 2;
            Px.round(g, sx, sy, sw, sh, sh / 2, Px.mix(0xFF23252F, DreamUi.accent(), on));
            int ks = sh - u(4);
            Px.round(
                    g,
                    sx + u(2) + Math.round((sw - u(4) - ks) * on),
                    sy + u(2),
                    ks,
                    ks,
                    ks / 2,
                    Px.mix(0xFF8A8D99, 0xFFFFFFFF, on));
            if (clickable)
                this.hit(key, x, y, w, h, () -> {
                    b.set(!b.get());
                    UiSound.play(b.get() ? "toggle_on" : "toggle_off");
                    Config.dirty();
                });
        } else if (s instanceof Setting.Num n) {
            Px.text(g, Px.ellipsize(name, Px.Weight.MEDIUM, fs, w - u(60)), x, y + u(5), Px.Weight.MEDIUM, fs, label);
            Px.textRight(g, n.text(), x + w, y + u(5), Px.Weight.SEMIBOLD, fs, DreamUi.accentText());
            int ty = y + u(24), th = Math.max(2, u(3));
            Px.round(g, x, ty, w, th, th / 2, 0x22FFFFFF);
            float f = (float) Math.max(0.0, Math.min(1.0, n.fraction()));
            float shown = this.approach(key + ":f", f, 0.35F);
            int fw = Math.max(th, Math.round(w * shown));
            Px.round(g, x, ty, fw, th, th / 2, DreamUi.accent());
            int kr = this.sliding != null && this.sliding.n == n ? u(6) : u(4) + Math.round(hv * u(1.5));
            Px.circle(g, x + fw, ty + th / 2, kr, 0xFFFFFFFF);
            if (clickable) {
                this.hit(key, x - u(4), y, w + u(8), h, () -> {});
                this.sliders.add(new Slider(n, x, y, w, h));
            }
        } else if (s instanceof Setting.Mode md) {
            Px.text(
                    g,
                    Px.ellipsize(name, Px.Weight.MEDIUM, fs, w / 2),
                    x,
                    y + (h - fs) / 2,
                    Px.Weight.MEDIUM,
                    fs,
                    label);
            String v = Px.ellipsize(Lang.tr(md.get()), Px.Weight.SEMIBOLD, fs, w / 2 - u(4));
            int vw = Px.textWidth(v, Px.Weight.SEMIBOLD, fs);
            Px.text(g, v, x + w - vw - u(10), y + (h - fs) / 2, Px.Weight.SEMIBOLD, fs, DreamUi.accentText());
            Px.text(g, "›", x + w - u(6), y + (h - fs) / 2 - u(1), Px.Weight.SEMIBOLD, fs, Px.a(DreamUi.MUTED, 160));
            if (clickable)
                this.hit(key, x, y, w, h, () -> {
                    md.cycle(1);
                    Config.dirty();
                });
            this.rows.add(new RowHit(null, x, y, w, h, () -> {
                md.cycle(-1);
                Config.dirty();
            }));
        } else if (s instanceof Setting.Colour c) {
            Px.text(
                    g,
                    Px.ellipsize(name, Px.Weight.MEDIUM, fs, w - u(40)),
                    x,
                    y + (u(24) - fs) / 2,
                    Px.Weight.MEDIUM,
                    fs,
                    label);
            int r = u(7);
            Px.circle(g, x + w - r, y + u(12), r, c.argb() | 0xFF000000);
            Px.ring(g, x + w - r, y + u(12), r, 0x40FFFFFF);
            if (c.followsTheme())
                Px.textRight(
                        g,
                        tr("тема"),
                        x + w - r * 2 - u(6),
                        y + (u(24) - u(10)) / 2,
                        Px.Weight.MEDIUM,
                        u(10),
                        DreamUi.FAINT);
            if (clickable) this.hit(key, x, y, w, u(24), () -> this.palette = this.palette == c ? null : c);
            if (this.palette == c) {
                int[] pal = Setting.Colour.PALETTE;
                int per = 7, d = u(18), gapX = (w - per * d) / Math.max(1, per - 1);
                for (int i = 0; i <= pal.length; i++) {
                    int cx = x + (i % per) * (d + gapX), cy = y + u(26) + (i / per) * (d + u(6));
                    boolean theme = i == pal.length;
                    int col = theme ? DreamUi.accent() : pal[i];
                    boolean sel = theme
                            ? c.followsTheme()
                            : !c.followsTheme() && (c.get() | 0xFF000000) == (col | 0xFF000000);
                    String sk = key + ":p" + i;
                    float sh = this.hover(sk);
                    Px.circle(g, cx + d / 2, cy + d / 2, d / 2 - u(1) + Math.round(sh * u(1)), col);
                    if (theme)
                        Px.textCenter(g, "T", cx + d / 2, cy + (d - u(10)) / 2, Px.Weight.BOLD, u(10), 0xFF0C0D11);
                    if (sel) Px.ring(g, cx + d / 2, cy + d / 2, d / 2 + u(2), 0xE0FFFFFF);
                    if (y + u(26) >= top)
                        this.hit(sk, cx, cy, d, d, () -> {
                            if (theme) c.setTheme(true);
                            else {
                                c.setTheme(false);
                                c.set(col);
                            }
                            Config.dirty();
                        });
                }
            }
        } else if (s instanceof Setting.Key k) {
            Px.text(
                    g,
                    Px.ellipsize(name, Px.Weight.MEDIUM, fs, w - u(70)),
                    x,
                    y + (h - fs) / 2,
                    Px.Weight.MEDIUM,
                    fs,
                    label);
            String v = this.capture == k ? "..." : k.bound() ? Keys.label(k.code()) : tr("нет");
            this.keyChip(g, v, x + w, y, h, this.capture == k);
            if (clickable) this.hit(key, x, y, w, h, () -> this.capture = k);
        } else if (s instanceof Setting.Text t) {
            Px.text(
                    g,
                    Px.ellipsize(name, Px.Weight.MEDIUM, fs, w / 2),
                    x,
                    y + (h - fs) / 2,
                    Px.Weight.MEDIUM,
                    fs,
                    label);
            String v = t.get() == null || t.get().isEmpty() ? tr("пусто") : t.get();
            if (this.editing == t && (System.currentTimeMillis() / 500L & 1L) == 0L)
                v = (t.get() == null ? "" : t.get()) + "|";
            Px.textRight(
                    g,
                    Px.ellipsize(v, Px.Weight.MEDIUM, fs, w / 2),
                    x + w,
                    y + (h - fs) / 2,
                    Px.Weight.MEDIUM,
                    fs,
                    this.editing == t ? DreamUi.TEXT : DreamUi.accentText());
            if (clickable) this.hit(key, x, y, w, h, () -> this.editing = this.editing == t ? null : t);
        } else if (s instanceof Setting.Action a) {
            int bh = u(22), by = y + (h - bh) / 2;
            Px.round(g, x, by, w, bh, u(6), Px.mix(0x16FFFFFF, Px.a(DreamUi.accent(), 70), hv));
            Px.textCenter(
                    g,
                    Px.ellipsize(Lang.tr(a.label()), Px.Weight.MEDIUM, fs, w - u(12)),
                    x + w / 2,
                    by + (bh - fs) / 2,
                    Px.Weight.MEDIUM,
                    fs,
                    DreamUi.TEXT);
            if (clickable) this.hit(key, x, by, w, bh, () -> a.run.run());
        } else if (s instanceof Setting.Blocks bl) {
            // a set of blocks: its own picker, back here when done
            Px.text(
                    g,
                    Px.ellipsize(name, Px.Weight.MEDIUM, fs, w - u(90)),
                    x,
                    y + (h - fs) / 2,
                    Px.Weight.MEDIUM,
                    fs,
                    label);
            Px.textRight(
                    g,
                    bl.get().size() + "  ·  " + tr("выбрать ›"),
                    x + w,
                    y + (h - fs) / 2,
                    Px.Weight.MEDIUM,
                    fs,
                    DreamUi.accentText());
            if (clickable)
                this.hit(
                        key,
                        x,
                        y,
                        w,
                        h,
                        () -> this.minecraft.setScreen(new net.dreamvisual.gui.BlockPickerScreen(this, name, bl)));
        } else if (s instanceof Setting.Items it) {
            // a list to pick from: its name and count, then one switch per entry
            int lh = u(24);
            Px.text(
                    g,
                    Px.ellipsize(name, Px.Weight.MEDIUM, fs, w - u(60)),
                    x,
                    y + (lh - fs) / 2,
                    Px.Weight.MEDIUM,
                    fs,
                    label);
            Px.textRight(
                    g,
                    it.count() + " / " + it.entries.size(),
                    x + w,
                    y + (lh - fs) / 2,
                    Px.Weight.SEMIBOLD,
                    fs,
                    DreamUi.FAINT);
            int ey = y + lh;
            for (Setting.Items.Entry e : it.entries) {
                String ek = key + ":" + e.key();
                boolean sel = it.on(e.key());
                float ehv = this.hover(ek);
                Px.text(
                        g,
                        Px.ellipsize(Lang.tr(e.name()), Px.Weight.MEDIUM, fs, w - u(56)),
                        x + u(12),
                        ey + (lh - fs) / 2,
                        Px.Weight.MEDIUM,
                        fs,
                        Px.mix(DreamUi.MUTED, DreamUi.TEXT, ehv));
                float on = this.approach(ek + ":on", sel ? 1.0F : 0.0F, 0.25F);
                int sw = u(24), sh = u(13);
                int sx = x + w - sw, sy = ey + (lh - sh) / 2;
                Px.round(g, sx, sy, sw, sh, sh / 2, Px.mix(0xFF23252F, DreamUi.accent(), on));
                int ks = sh - u(4);
                Px.round(
                        g,
                        sx + u(2) + Math.round((sw - u(4) - ks) * on),
                        sy + u(2),
                        ks,
                        ks,
                        ks / 2,
                        Px.mix(0xFF8A8D99, 0xFFFFFFFF, on));
                if (ey >= top - u(2) && ey + lh <= bottom + u(2))
                    this.hit(ek, x, ey, w, lh, () -> {
                        it.toggle(e.key());
                        UiSound.play(it.on(e.key()) ? "toggle_on" : "toggle_off");
                        Config.dirty();
                    });
                ey += lh;
            }
        }
    }

    private void keyChip(GuiGraphics g, String v, int right, int y, int h, boolean active) {
        int fs = u(10.5);
        int cw = Px.textWidth(v, Px.Weight.MEDIUM, fs) + u(12);
        int ch = u(17);
        Px.round(g, right - cw, y + (h - ch) / 2, cw, ch, u(4), active ? Px.a(DreamUi.accent(), 90) : 0x18FFFFFF);
        Px.text(g, v, right - cw + u(6), y + (h - fs) / 2, Px.Weight.MEDIUM, fs, active ? DreamUi.TEXT : DreamUi.MUTED);
    }

    private void bindRow(GuiGraphics g, Module m, int x, int y, int w, int h, int top, int bottom) {
        if (y + h <= top || y >= bottom) return;
        String key = "bind:" + m.id;
        float hv = this.hover(key);
        int fs = u(11.5);
        Px.text(g, tr("Клавиша"), x, y + (h - fs) / 2, Px.Weight.MEDIUM, fs, Px.mix(DreamUi.FAINT, DreamUi.MUTED, hv));
        String v = this.capture == m ? "..." : m.bind >= 0 ? Keys.label(m.bind) : tr("нет");
        this.keyChip(g, v, x + w, y, h, this.capture == m);
        if (y >= top - u(2) && y + h <= bottom + u(2)) this.hit(key, x, y, w, h, () -> this.capture = m);
    }

    // ------------------------------------------------------------------ actions

    private void toggle(Module m) {
        m.toggle();
        m.knob = m.enabled() ? 1.0F : 0.0F;
        UiSound.play(m.enabled() ? "toggle_on" : "toggle_off");
        Config.dirty();
    }

    private void expand(Module m) {
        if (!OPEN.remove(m.id)) OPEN.add(m.id);
        UiSound.play("open", 1.0F, 0.6F);
        Config.dirty();
    }

    private void slide(Slider s, double px) {
        double f = (px - s.x) / Math.max(1.0, s.w);
        double v = s.n.min + Math.max(0.0, Math.min(1.0, f)) * (s.n.max - s.n.min);
        double before = s.n.get();
        s.n.set(v);
        if (before != s.n.get()) UiSound.play("tick", 1.0F, 0.4F);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        int x = (int) Math.round(Px.px(e.x())), y = (int) Math.round(Px.px(e.y()));
        if (this.inPage(x, y)) return this.page.mouseClicked(e, doubleClick);
        this.editing = null;
        if (this.capture != null) {
            // a mouse button as a bind (except the left one, which cancels)
            if (e.button() != 0) {
                this.bind(Keys.MOUSE + e.button());
                return true;
            }
            this.capture = null;
        }
        if (e.button() == 0) {
            for (Slider s : this.sliders) {
                if (x >= s.x - u(4) && x < s.x + s.w + u(4) && y >= s.y && y < s.y + s.h) {
                    this.sliding = s;
                    this.slide(s, x);
                    return true;
                }
            }
        }
        if (e.button() == 1) {
            for (int i = this.rows.size() - 1; i >= 0; i--) {
                RowHit r = this.rows.get(i);
                if (x >= r.x && x < r.x + r.w && y >= r.y && y < r.y + r.h) {
                    UiSound.play("click");
                    if (r.m != null) this.expand(r.m);
                    else if (r.alt != null) r.alt.run();
                    return true;
                }
            }
        }
        if (super.mouseClicked(e, doubleClick)) return true;
        // the title bar drags the window
        if (e.button() == 0 && x >= this.wx && x < this.wx + this.ww && y >= this.wy && y < this.wy + this.barH) {
            this.dragging = true;
            this.dragDX = x - this.wx;
            this.dragDY = y - this.wy;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        int x = (int) Math.round(Px.px(e.x())), y = (int) Math.round(Px.px(e.y()));
        if (this.dragging) {
            int w = Px.width(), h = Px.height();
            winX = (float) Math.max(0, Math.min(w - this.ww, x - this.dragDX)) / w;
            winY = (float) Math.max(0, Math.min(h - this.wh, y - this.dragDY)) / h;
            return true;
        }
        if (this.sliding != null) {
            this.slide(this.sliding, x);
            return true;
        }
        if (this.page != null && this.page.mouseDragged(e, dx, dy)) return true;
        return super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        if (this.dragging) {
            this.dragging = false;
            Config.dirty();
            return true;
        }
        if (this.sliding != null) {
            this.sliding = null;
            Config.dirty();
            return true;
        }
        if (this.page != null && this.page.mouseReleased(e)) return true;
        return super.mouseReleased(e);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        int x = (int) Math.round(Px.px(mx)), y = (int) Math.round(Px.px(my));
        if (this.inPage(x, y)) return this.page.mouseScrolled(mx, my, sx, sy);
        if (x >= this.cx0 - u(10) && x < this.cx0 + this.cw0 + u(20) && y >= this.cy0 && y < this.cy0 + this.ch0) {
            this.scrollTo.put(this.view, this.scrollTo.getOrDefault(this.view, 0.0F) - (float) sy * u(70));
        }
        return true;
    }

    private void bind(int code) {
        if (this.capture instanceof Module m) m.bind = code;
        else if (this.capture instanceof Setting.Key k) k.set(code);
        this.capture = null;
        Config.dirty();
        UiSound.play("select");
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        int k = e.key();
        if (this.page != null && this.page.wantsKeys()) return this.page.keyPressed(e);
        if (this.capture != null) {
            this.bind(k == GLFW.GLFW_KEY_ESCAPE || k == GLFW.GLFW_KEY_BACKSPACE || k == GLFW.GLFW_KEY_DELETE ? -1 : k);
            return true;
        }
        if (this.editing != null) {
            String v = this.editing.get() == null ? "" : this.editing.get();
            if (k == GLFW.GLFW_KEY_BACKSPACE && !v.isEmpty()) {
                this.editing.set(v.substring(0, v.offsetByCodePoints(v.length(), -1)));
                Config.dirty();
            } else if (k == GLFW.GLFW_KEY_ENTER || k == GLFW.GLFW_KEY_KP_ENTER || k == GLFW.GLFW_KEY_ESCAPE) {
                this.editing = null;
            }
            return true;
        }
        if (k == GLFW.GLFW_KEY_BACKSPACE && !this.search.isEmpty()) {
            this.search = this.search.substring(0, this.search.offsetByCodePoints(this.search.length(), -1));
            return true;
        }
        if (k == GLFW.GLFW_KEY_ESCAPE && !this.search.isEmpty()) {
            this.search = "";
            return true;
        }
        if (k == GLFW.GLFW_KEY_ESCAPE && this.palette != null) {
            this.palette = null;
            return true;
        }
        return super.keyPressed(e);
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        String s = e.codepointAsString();
        if (s.isEmpty() || s.codePointAt(0) < 32) return false;
        if (this.page != null && this.page.wantsKeys()) return this.page.charTyped(e);
        if (this.editing != null) {
            String v = this.editing.get() == null ? "" : this.editing.get();
            if (v.length() < this.editing.max) {
                this.editing.set(v + s);
                Config.dirty();
            }
            return true;
        }
        if (this.capture != null) return true;
        if (this.search.isEmpty() && s.equals(" ")) return false;
        if (this.search.length() < 40) this.search += s;
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        this.closePage();
        Config.dirty();
        super.onClose();
    }

    // ------------------------------------------------------------------ saving

    public static JsonObject save() {
        JsonObject o = new JsonObject();
        JsonArray pos = new JsonArray();
        pos.add(winX);
        pos.add(winY);
        o.add("window", pos);
        o.addProperty("category", chosen.name());
        JsonArray open = new JsonArray();
        for (String id : OPEN) open.add(id);
        o.add("open", open);
        return o;
    }

    public static void load(JsonObject o) {
        try {
            OPEN.clear();
            if (o.has("window")) {
                JsonArray a = o.getAsJsonArray("window");
                winX = a.get(0).getAsFloat();
                winY = a.get(1).getAsFloat();
            }
            if (o.has("category")) chosen = Category.valueOf(o.get("category").getAsString());
            if (o.has("open")) for (JsonElement e : o.getAsJsonArray("open")) OPEN.add(e.getAsString());
        } catch (RuntimeException ignored) {
            // an old or hand-edited config: start from the default
            winX = winY = -1.0F;
            chosen = Category.COMBAT;
        }
    }

    /** Puts the window back in the middle. */
    public static void resetLayout() {
        winX = winY = -1.0F;
    }

    /** Development only (the self-test): opens the settings of a function and shows its category. */
    public ClickGui showing(int to) {
        this.pendingPage = to;
        return this;
    }

    private int pendingPage;

    /**
     * Development only (the self-test): a real left click, through this window, on the open page's area with this key,
     * {@code fx} of the way across. False when the page has no such area.
     */
    public boolean devPageClick(String key, double fx) {
        if (this.page == null) return false;
        double[] p = this.page.devPoint(key, fx);
        if (p == null) return false;
        double k = Px.px(1.0);
        this.mouseClicked(
                new MouseButtonEvent(p[0] / k, p[1] / k, new net.minecraft.client.input.MouseButtonInfo(0, 0)), false);
        return true;
    }

    @Override
    protected void init() {
        super.init();
        if (this.pendingPage != 0) {
            this.openPage(this.pendingPage);
            this.pendingPage = 0;
        }
    }

    public ClickGui opening(Module m) {
        OPEN.add(m.id);
        chosen = m.category;
        return this;
    }

    private record Slider(Setting.Num n, int x, int y, int w, int h) {}

    private record RowHit(Module m, int x, int y, int w, int h, Runnable alt) {
        RowHit(Module m, int x, int y, int w, int h) {
            this(m, x, y, w, h, null);
        }
    }
}
