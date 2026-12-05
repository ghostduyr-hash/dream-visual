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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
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
import net.dreamvisual.gui.BlockPickerScreen;
import net.dreamvisual.render.BrandLogo;
import net.dreamvisual.render.Px;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/**
 * Dream Control, the click GUI: sections and search on top, the modules as a grid of live cards, and a drawer on the
 * right with every setting of the chosen module, each kind with its own control.
 */
public final class DreamPanel extends DreamScreen {
    private static final Category[] SECTIONS = {Category.VISUALS, Category.UTILITY, Category.HUD};
    private static Category section = Category.VISUALS;
    /** 0..2 the module sections, 3 wardrobe, 4 effect studio, 5 themes, 6 configs, 7 lua. */
    private static int page = 0;

    private static int ward = 0;

    /** Opens the wardrobe on this tab next time (the main menu opens it on Models). */
    public static void wardTab(int tab) {
        ward = tab;
    }

    private static final String[] TAB_LABELS = {null, null, null, "Гардероб", "Темы"};
    private static final String[] TAB_ICONS = {null, null, null, "shirt", "palette"};
    private static final String[] WARD = {
        "Плащи", "Ножи", "Оружие", "Головные уборы", "Рюкзаки", "Крылья", "Перчатки", "Модели"
    };
    /** Which kind of glove the gloves tab shows (1..5, the index in Gloves.KINDS). */
    private static int gloveKind = 1;

    private static Category filter;

    private String search = "";
    private boolean searchFocused;
    private Module open;
    private Module shown;
    private float drawer;
    private float scroll, scrollTo, dScroll, dScrollTo;
    private int winX, winY, winS;
    private float navY = -1;
    private int stageX, stageY, stageW, stageH;
    private int listX, listY, listW, listH;
    private float eScroll, eScrollTo;
    private boolean docked, camDrag, naming;
    private String cfgName = "";
    private String confirmDelete;
    private long confirmAt;
    private final Map<String, Float> lit = new HashMap<>();

    private Setting.Num dragging;
    private int dragX, dragW;
    private Object capture; // a Module (its bind) or a Setting.Key waiting for a key
    private Setting.Text editing;
    private final List<Slider> sliders = new ArrayList<>();
    private final List<Card> cards = new ArrayList<>();
    private int drawerX, drawerY, drawerW, drawerH;

    // where you were when the menu last closed: it opens there again
    private static String keptSearch = "";
    private static Module keptOpen;
    private static float keptScroll, keptDScroll, keptEScroll;

    public DreamPanel(Screen parent) {
        super("Dream Visual", parent);
        this.search = keptSearch;
        this.open = keptOpen;
        this.shown = keptOpen;
        this.drawer = keptOpen != null ? 1.0F : 0.0F;
        this.scroll = this.scrollTo = keptScroll;
        this.dScroll = this.dScrollTo = keptDScroll;
        this.eScroll = this.eScrollTo = keptEScroll;
    }

    /** Remembers the page, search, open module and scroll, however the menu is closed. */
    @Override
    public void removed() {
        if (this.inside) {
            super.removed();
            return;
        }
        keptSearch = this.search;
        keptOpen = this.open;
        keptScroll = this.scrollTo;
        keptDScroll = this.dScrollTo;
        keptEScroll = this.eScrollTo;
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static String icon(String name) {
        return Px.hasIcon("a." + name) ? "a." + name : name;
    }

    // ------------------------------------------------------------------ data

    private List<Module> modules() {
        String q = this.search.toLowerCase(Locale.ROOT);
        List<Module> pool = q.isEmpty() ? Modules.of(section) : Modules.everything();
        List<Module> out = new ArrayList<>();
        for (Module m : pool) {
            if (m == Modules.PREFS) continue;
            if (q.isEmpty() && filter != null && m.category != filter) continue;
            if (!q.isEmpty()
                    && !(Lang.matches(m.title(), q) || Lang.matches(m.name, q) || Lang.matches(m.description, q)))
                continue;
            out.add(m);
        }
        return out;
    }

    private List<Category> filters() {
        Set<Category> set = new LinkedHashSet<>();
        for (Module m : Modules.of(section)) if (m != Modules.PREFS) set.add(m.category);
        return set.size() > 1 ? new ArrayList<>(set) : List.of();
    }

    private static List<Setting<?>> visible(Module m) {
        List<Setting<?>> out = new ArrayList<>();
        for (Setting<?> s : m.settings) if (s.visible() && !(s instanceof Setting.Sizes)) out.add(s);
        return out;
    }

    private void toggle(Module m) {
        m.toggle();
        UiSound.play(m.enabled() ? "toggle_on" : "toggle_off");
        Config.dirty();
    }

    /** Opens on a page (0..2 modules, 3 wardrobe, 4 studio, 5 themes, 6 configs, 7 lua) and wardrobe tab (used by the dev tour). */
    /** Development only (the screenshot tour): scrolls the settings panel down, as the mouse wheel over it would. */
    void devScroll() {
        this.dScrollTo += DreamUi.u(180);
    }

    public DreamPanel at(int page, int ward) {
        this.scroll = this.scrollTo = this.dScroll = this.dScrollTo = 0;
        DreamPanel.page = page;
        DreamPanel.ward = ward;
        if (page < SECTIONS.length) section = SECTIONS[page];
        return this;
    }

    /** Opens the settings of {@code m} at once (used by the dev tour). */
    public DreamPanel showing(Module m) {
        this.open = m;
        this.shown = m;
        return this;
    }

    private void openDrawer(Module m) {
        if (this.open == m) {
            this.open = null;
            return;
        }
        this.open = m;
        this.shown = m;
        this.dScroll = this.dScrollTo = 0;
        UiSound.play("open", 1.0F, 0.6F);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        if (this.minecraft.level != null && !this.inside) this.renderBlurredBackground(g);
        super.render(g, mouseX, mouseY, delta);
    }

    @Override
    protected void draw(GuiGraphics g, float dt) {
        if (this.inside) {
            this.sliders.clear();
            this.cards.clear();
            float k = Px.fade;
            Px.fade = k * DreamUi.ease(this.opened);
            if (page == 4) this.studio(g, this.fx, this.fy, this.fw, this.fy + this.fh, dt);
            else if (page == 6) this.configs(g, this.fx, this.fy, this.fw, this.fy + this.fh, dt);
            else if (page == 5) this.themes(g, this.fx, this.fy, this.fw, this.fy + this.fh, dt);
            else if (page == 7) this.lua(g, this.fx, this.fy, this.fw, this.fy + this.fh, dt);
            else if (page == 8) this.catalog(g, this.fx, this.fy, this.fw, this.fy + this.fh, dt);
            else if (page == 9) this.discord(g, this.fx, this.fy, this.fw, this.fy + this.fh, dt);
            else this.wardrobe(g, this.fx, this.fy, this.fw, this.fy + this.fh, dt);
            Px.fade = k;
            return;
        }
        int w = Px.width(), h = Px.height();
        if (this.minecraft.level == null) {
            DreamUi.backdrop(g, 0.9F);
        } else {
            Px.rect(g, 0, 0, w, h, 0x7A04050A);
        }
        this.sliders.clear();
        this.cards.clear();
        float in = DreamUi.ease(this.opened);

        // the window: one wide rounded panel in the middle of the screen (a square looked cramped on wide screens)
        int ww = Math.min(w - DreamUi.u(200), DreamUi.u(1240));
        int wh = Math.min(h - DreamUi.u(160), DreamUi.u(760));
        int side = ww;
        int wx = (w - ww) / 2;
        int wy = (h - wh) / 2 + Math.round((1.0F - in) * DreamUi.u(26));
        this.winX = wx;
        this.winY = wy;
        this.winS = side;
        // flat and dark like the main menu: one panel, a hairline edge, no glow
        int r = DreamUi.u(14);
        float k = Px.fade;
        Px.fade = k * in;
        Px.shadow(g, wx, wy + DreamUi.u(14), ww, wh, DreamUi.u(50), 0xA0000000);
        Px.round(g, wx, wy, ww, wh, r, 0xFA0B0B0E);
        Px.outline(g, wx, wy, ww, wh, r, 0x1FFFFFFF);

        // the sections rail on the left
        int m = DreamUi.u(12);
        int sw = DreamUi.u(236);
        this.sidebar(g, wx + m, wy + m, sw, wh - m * 2, r - m, in);

        // the page on the right
        int x0 = wx + m + sw + DreamUi.u(28);
        int cw = wx + side - DreamUi.u(30) - x0;
        int top = wy + DreamUi.u(30);
        int bottom = wy + wh - DreamUi.u(28);
        boolean modules = page <= 2 || !this.search.isEmpty();
        this.header(g, x0, top, cw, modules);
        int y = top + DreamUi.u(74);
        if (!modules) this.open = null;
        if (page == 4 && this.search.isEmpty()) {
            this.studio(g, x0, y, cw, bottom, dt);
        } else if (page == 3 && this.search.isEmpty()) {
            this.wardrobe(g, x0, y, cw, bottom, dt);
        } else if (page == 5 && this.search.isEmpty()) {
            this.themes(g, x0, y, cw, bottom, dt);
        } else if (page == 6 && this.search.isEmpty()) {
            this.configs(g, x0, y, cw, bottom, dt);
        } else if (page == 7 && this.search.isEmpty()) {
            this.lua(g, x0, y, cw, bottom, dt);
        } else if (page == 8 && this.search.isEmpty()) {
            this.catalog(g, x0, y, cw, bottom, dt);
        } else if (page == 9 && this.search.isEmpty()) {
            this.discord(g, x0, y, cw, bottom, dt);
        } else {
            this.modulesPage(g, x0, y, cw, bottom, dt);
        }
        if (net.dreamvisual.fx.Christmas.guiOn()) {
            // Merry Christmas: snow on the window's top edge, a string of lights hanging under it
            net.dreamvisual.gui.XmasDecor.cap(g, wx + r / 2, wy, ww - r, DreamUi.u(24), 1.0F);
            net.dreamvisual.gui.XmasDecor.edgeLights(g, wx + r, wy + wh - DreamUi.u(2), ww - 2 * r, 1.0F);
        }
        Px.fade = k;
    }

    private void modulesPage(GuiGraphics g, int x0, int y, int cw, int bottom, float dt) {
        int top = y;
        List<Category> fs = this.search.isEmpty() ? this.filters() : List.of();
        if (!fs.isEmpty()) {
            int fx = x0;
            int fy = y;
            List<Category> all = new ArrayList<>();
            all.add(null);
            all.addAll(fs);
            for (Category c : all) {
                int fw = this.filterWidth(c);
                if (fx + fw > x0 + cw) {
                    fx = x0;
                    fy += DreamUi.u(44);
                }
                fx += this.filterChip(g, fx, fy, c) + DreamUi.u(8);
            }
            y = fy + DreamUi.u(52);
        } else if (!this.search.isEmpty()) {
            Px.text(
                    g,
                    tr("Поиск") + ": «" + this.search + "»",
                    x0,
                    y + DreamUi.u(6),
                    Px.Weight.SEMIBOLD,
                    DreamUi.u(16),
                    DreamUi.MUTED);
            y += DreamUi.u(40);
        }
        // the settings drawer slides over the right part of the page; the grid gives it room
        this.drawer = DreamUi.approach(this.drawer, this.open != null ? 1.0F : 0.0F, dt * 10.0F);
        if (this.drawer < 0.01F && this.open == null) this.shown = null;
        int dw = Math.min(DreamUi.u(440), cw - DreamUi.u(120));
        int gridW = cw - Math.round((dw + DreamUi.u(18)) * DreamUi.ease(this.drawer));
        this.grid(g, x0, y, gridW, bottom, dt);
        if (this.shown != null && this.drawer > 0.01F) {
            float e = DreamUi.ease(this.drawer);
            int dx = x0 + cw - dw + Math.round((1 - e) * DreamUi.u(60));
            float k = Px.fade;
            Px.fade = k * e;
            this.drawer(g, this.shown, dx, top - DreamUi.u(4), dw, bottom - top + DreamUi.u(4), dt);
            Px.fade = k;
        }
    }

    // ------------------------------------------------------------------ sidebar and header

    private record Nav(int page, String icon, String label, String group) {}

    private static final Nav[] NAV = java.util.Arrays.stream(new Nav[] {
                new Nav(0, null, null, "Модули"),
                new Nav(1, null, null, "Модули"),
                new Nav(2, null, null, "Модули"),
                new Nav(3, "a.cosmetics", "Гардероб", "Стиль"),
                new Nav(5, "palette", "Темы", "Стиль"),
                new Nav(4, "a.sparkle", "Effect Studio", "Студия"),
                new Nav(6, "a.presets", "Конфиги", "Система"),
                new Nav(7, "command", "Lua", "Система"),
            })
            // the lite edition has no Utilities page
            .filter(n -> !(net.dreamvisual.core.Edition.LITE && n.page() == 1))
            .toArray(Nav[]::new);

    private static String navLabel(Nav n) {
        return n.label == null ? Lang.tr(SECTIONS[n.page].title) : tr(n.label);
    }

    private static String navIcon(Nav n) {
        return icon(n.icon == null ? SECTIONS[n.page].icon : n.icon);
    }

    /** The full menu opened straight on one page (3 = Wardrobe, 4 = Effect Studio). */
    public static DreamPanel at(Screen parent, int to) {
        if (page == 4 || to == 4) net.dreamvisual.fx.Studio.reset();
        page = to;
        return new DreamPanel(parent);
    }

    // set when the page is shown inside the window menu: only the page is drawn, into this area
    private int fx, fy, fw, fh;
    private boolean inside;

    /** Wardrobe (3), Effect Studio (4) or Configs (6) on its own, to be drawn inside another screen with {@link #frame}. */
    public static DreamPanel inside(Screen owner, int to) {
        if (page == 4 || to == 4) net.dreamvisual.fx.Studio.reset();
        page = to;
        DreamPanel p = new DreamPanel(owner);
        p.inside = true;
        p.search = "";
        p.open = p.shown = null;
        p.drawer = 0.0F;
        p.scroll = p.scrollTo = p.dScroll = p.dScrollTo = p.eScroll = p.eScrollTo = 0.0F;
        return p;
    }

    /** Where the page goes this frame (window pixels). */
    public void frame(int x, int y, int w, int h) {
        this.fx = x;
        this.fy = y;
        this.fw = w;
        this.fh = h;
    }

    /** True while the page waits for a key or text (a key bind, a text field): keys should go to it. */
    public boolean wantsKeys() {
        return this.capture != null || this.editing != null || this.naming || this.catTyping || this.dcTyping;
    }

    /** Leaves the page: the studio puts its stage away. */
    public void leave() {
        if (page == 4) net.dreamvisual.fx.Studio.reset();
    }

    private void goTo(int to) {
        if (to == page && this.search.isEmpty()) return;
        if (page == 4 || to == 4) net.dreamvisual.fx.Studio.reset();
        page = to;
        if (to < SECTIONS.length) section = SECTIONS[to];
        filter = null;
        this.search = "";
        this.searchFocused = false;
        this.open = null;
        this.naming = false;
        this.scroll = this.scrollTo = 0;
        UiSound.play("tab");
    }

    private void sidebar(GuiGraphics g, int x, int y, int w, int h, int r, float in) {
        // the rail: one shade lighter, divided from the page by a hairline
        Px.round(g, x, y, w, h, Math.max(1, r), 0xFF0F1014);
        Px.rect(g, x + w, y + DreamUi.u(10), 1, h - DreamUi.u(20), 0x14FFFFFF);
        int pad = DreamUi.u(18);
        int ls = DreamUi.u(38);
        BrandLogo.mark(g, x + pad, y + pad, ls, in);
        Px.text(
                g,
                "Dream Visual",
                x + pad + ls + DreamUi.u(12),
                y + pad + DreamUi.u(1),
                Px.Weight.BOLD,
                DreamUi.u(19),
                DreamUi.TEXT);
        Px.text(
                g,
                "Click GUI",
                x + pad + ls + DreamUi.u(12),
                y + pad + DreamUi.u(24),
                Px.Weight.MEDIUM,
                DreamUi.u(12),
                DreamUi.MUTED);

        int iy = y + pad + ls + DreamUi.u(26);
        int ih = DreamUi.u(44);
        String group = null;
        int selY = -1;
        for (Nav n : NAV) {
            if (!n.group.equals(group)) {
                group = n.group;
                iy += DreamUi.u(group.equals("Модули") ? 0 : 12);
                Px.text(
                        g,
                        tr(group).toUpperCase(Locale.ROOT),
                        x + pad + DreamUi.u(4),
                        iy,
                        Px.Weight.BOLD,
                        DreamUi.u(11),
                        DreamUi.FAINT);
                iy += DreamUi.u(22);
            }
            if (n.page == page && this.search.isEmpty()) selY = iy;
            iy += ih + DreamUi.u(4);
        }
        // the lit pill glides to the chosen section
        int ix = x + DreamUi.u(10), iw = w - DreamUi.u(20);
        if (selY >= 0) {
            if (this.navY < 0) this.navY = selY;
            this.navY = DreamUi.approach(this.navY, selY, 0.25F);
            int py = Math.round(this.navY);
            Px.round(g, ix, py, iw, ih, DreamUi.u(8), 0x16FFFFFF);
            Px.outline(g, ix, py, iw, ih, DreamUi.u(8), 0x14FFFFFF);
            Px.round(
                    g,
                    ix + DreamUi.u(1),
                    py + DreamUi.u(12),
                    Math.max(2, DreamUi.u(4)),
                    ih - DreamUi.u(24),
                    DreamUi.u(2),
                    DreamUi.accent());
        }
        iy = y + pad + ls + DreamUi.u(26);
        group = null;
        for (Nav n : NAV) {
            if (!n.group.equals(group)) {
                group = n.group;
                iy += DreamUi.u(group.equals("Модули") ? 0 : 12) + DreamUi.u(22);
            }
            boolean on = n.page == page && this.search.isEmpty();
            String key = "nav:" + n.page;
            float hv = this.hover(key);
            if (!on && hv > 0.01F) Px.round(g, ix, iy, iw, ih, DreamUi.u(8), Px.a(0xFFFFFF, Math.round(12 * hv)));
            int col = on ? DreamUi.TEXT : Px.mix(DreamUi.MUTED, DreamUi.TEXT, hv);
            int is = DreamUi.u(18);
            Px.icon(g, navIcon(n), ix + DreamUi.u(16), iy + (ih - is) / 2, is, on ? DreamUi.accentText() : col);
            Px.text(
                    g,
                    navLabel(n),
                    ix + DreamUi.u(46),
                    iy + (ih - DreamUi.u(15)) / 2,
                    Px.Weight.SEMIBOLD,
                    DreamUi.u(15),
                    col);
            if (n.page <= 2) {
                int count = 0;
                for (Module mod : Modules.of(SECTIONS[n.page])) if (mod != Modules.PREFS && mod.enabled()) count++;
                if (count > 0) {
                    String c = String.valueOf(count);
                    int fs = DreamUi.u(11);
                    int bw = Math.max(DreamUi.u(24), Px.textWidth(c, Px.Weight.BOLD, fs) + DreamUi.u(16));
                    int bh = DreamUi.u(20);
                    int bx = ix + iw - DreamUi.u(12) - bw, by = iy + (ih - bh) / 2;
                    Px.round(g, bx, by, bw, bh, bh / 2, on ? DreamUi.accent() : 0x1AFFFFFF);
                    Px.textCenter(
                            g, c, bx + bw / 2, by + (bh - fs) / 2, Px.Weight.BOLD, fs, on ? 0xFFFFFFFF : DreamUi.MUTED);
                }
            }
            int to = n.page;
            this.hit(key, ix, iy, iw, ih, () -> this.goTo(to));
            iy += ih + DreamUi.u(4);
        }

        // foot: how much is on, and a close button
        int fh = DreamUi.u(40);
        int fy = y + h - pad - fh;
        int on = 0;
        for (Module mod : Modules.ALL) if (mod != Modules.PREFS && mod.enabled()) on++;
        Px.round(g, x + pad, fy + (fh - DreamUi.u(8)) / 2, DreamUi.u(8), DreamUi.u(8), DreamUi.u(4), DreamUi.GOOD);
        Px.text(
                g,
                tr("Включено") + ": " + on,
                x + pad + DreamUi.u(16),
                fy + (fh - DreamUi.u(13)) / 2,
                Px.Weight.SEMIBOLD,
                DreamUi.u(13),
                DreamUi.MUTED);
        float ch = this.hover("close");
        int cs = fh;
        int cx = x + w - pad - cs;
        Px.round(g, cx, fy, cs, cs, DreamUi.u(12), Px.a(0xFFFFFF, Math.round(10 + 22 * ch)));
        Px.icon(
                g,
                "a.x",
                cx + (cs - DreamUi.u(16)) / 2,
                fy + (cs - DreamUi.u(16)) / 2,
                DreamUi.u(16),
                Px.mix(DreamUi.MUTED, DreamUi.DANGER, ch));
        this.hit("close", cx, fy, cs, cs, this::onClose);
    }

    private static final String[][] TITLES = {
        null,
        null,
        null,
        {"Гардероб", "Плащи, ножи, оружие и аксессуары"},
        {"Effect Studio", "Посмотри эффект в деле и настрой его"},
        {"Темы", "Палитра и акцент интерфейса"},
        {"Конфиги", "Наборы настроек: сохраняй и переключай"},
        {"Lua", "Свои скрипты и виджеты"},
    };

    private void header(GuiGraphics g, int x, int y, int w, boolean modules) {
        String title, sub;
        if (!this.search.isEmpty()) {
            title = tr("Поиск");
            sub = tr("По всем разделам");
        } else if (modules) {
            title = Lang.tr(section.title);
            int n = 0, on = 0;
            for (Module m : Modules.of(section)) {
                if (m == Modules.PREFS) continue;
                n++;
                if (m.enabled()) on++;
            }
            sub = n + " " + tr("модулей") + " · " + on + " " + tr("включено");
        } else {
            title = tr(TITLES[page][0]);
            sub = tr(TITLES[page][1]);
        }
        Px.text(g, title, x, y, Px.Weight.BOLD, DreamUi.u(30), DreamUi.TEXT);
        Px.text(g, sub, x, y + DreamUi.u(40), Px.Weight.MEDIUM, DreamUi.u(14), DreamUi.MUTED);
        this.searchBox(g, x + w, y + DreamUi.u(4));
    }

    // ------------------------------------------------------------------ effect studio

    private void studio(GuiGraphics g, int x, int top, int w, int bottom, float dt) {
        List<Module> effects = net.dreamvisual.fx.Studio.effects();
        if (net.dreamvisual.fx.Studio.selected == null && !effects.isEmpty())
            net.dreamvisual.fx.Studio.selected = effects.get(0);
        Module sel = net.dreamvisual.fx.Studio.selected;
        if (sel == null) return;
        net.dreamvisual.fx.Studio.frame();
        // the stage takes 40%: the settings under it need room for long style lists
        // inside the window menu there is less height: a lower stage leaves the settings their room
        int ph = Math.round((bottom - top) * (this.inside ? 0.3F : 0.4F));
        int r = DreamUi.u(24);

        // the stage
        Px.round(g, x, top, w, ph, r, 0xFF05060C);
        g.enableScissor(x, top, x + w, top + ph);
        Px.glow(g, x + w / 8, top - ph / 6, w * 3 / 4, ph, Px.a(DreamUi.accent(), 46));
        g.disableScissor();
        com.mojang.blaze3d.platform.Window win = this.minecraft.getWindow();
        double kk = (double) win.getGuiScaledWidth() / (double) Math.max(1, win.getWidth());
        int inset = DreamUi.u(4);
        int gx0 = (int) Math.ceil((x + inset) * kk);
        int gy0 = (int) Math.ceil((top + inset) * kk);
        int gx1 = (int) Math.floor((x + w - inset) * kk);
        int gy1 = (int) Math.floor((top + ph - inset) * kk);
        float scale = (float) Math.min((gy1 - gy0) / 3.6, (gx1 - gx0) / 6.2);
        if (gx1 > gx0 && gy1 > gy0) {
            ((net.dreamvisual.mixin.GuiGraphicsAccess) g)
                    .dreamvisual$state()
                    .submitPicturesInPictureState(new net.dreamvisual.fx.Studio.Picture(gx0, gy0, gx1, gy1, scale));
        }
        g.nextStratum();
        if (this.minecraft.level == null) {
            Px.icon(
                    g,
                    "a.sparkle",
                    x + w / 2 - DreamUi.u(14),
                    top + ph / 2 - DreamUi.u(46),
                    DreamUi.u(28),
                    DreamUi.accentText());
            Px.textCenter(
                    g,
                    tr("Студия оживает в мире"),
                    x + w / 2,
                    top + ph / 2 - DreamUi.u(6),
                    Px.Weight.BOLD,
                    DreamUi.u(20),
                    DreamUi.TEXT);
            Px.textCenter(
                    g,
                    tr("Зайди в одиночную игру или на сервер, и эффекты появятся здесь"),
                    x + w / 2,
                    top + ph / 2 + DreamUi.u(24),
                    Px.Weight.MEDIUM,
                    DreamUi.u(14),
                    DreamUi.MUTED);
        }
        int dim = net.dreamvisual.fx.Studio.dimOverlay();
        int flash = net.dreamvisual.fx.Studio.flashOverlay();
        if (dim != 0) Px.round(g, x, top, w, ph, r, dim);
        if (flash != 0) Px.round(g, x, top, w, ph, r, flash);
        Px.outline(g, x, top, w, ph, r, 0x22FFFFFF);
        this.stageX = x;
        this.stageY = top;
        this.stageW = w;
        this.stageH = ph;

        // stage picker (top left) and pause / speed (top right)
        int sx = x + DreamUi.u(14), sy = top + DreamUi.u(14);
        String[] stages = net.dreamvisual.fx.Studio.STAGES;
        for (int i = 0; i < stages.length; i++) {
            int fi = i;
            sx += this.miniChip(g, sx, sy, "stage:" + i, tr(stages[i]), net.dreamvisual.fx.Studio.stage == i, () -> {
                        net.dreamvisual.fx.Studio.stage = fi;
                        UiSound.play("click");
                    })
                    + DreamUi.u(6);
        }
        String[] speeds = {"¼×", "½×", "1×"};
        float sp = net.dreamvisual.fx.Studio.speed;
        int chosen = sp < 0.3F ? 0 : sp < 0.7F ? 1 : 2;
        int rx = x + w - DreamUi.u(14);
        for (int i = speeds.length - 1; i >= 0; i--) {
            int fi = i;
            int cw = this.chipWidth(speeds[i]);
            rx -= cw;
            this.miniChip(g, rx, sy, "speed:" + i, speeds[i], chosen == i, () -> {
                net.dreamvisual.fx.Studio.speed = fi == 0 ? 0.25F : fi == 1 ? 0.5F : 1.0F;
                UiSound.play("click");
            });
            rx -= DreamUi.u(6);
        }
        boolean paused = net.dreamvisual.fx.Studio.paused;
        String pl = paused ? tr("Пуск") : tr("Пауза");
        rx -= this.chipWidth(pl) + DreamUi.u(6);
        this.miniChip(g, rx, sy, "pause", pl, paused, () -> {
            net.dreamvisual.fx.Studio.paused = !net.dreamvisual.fx.Studio.paused;
            UiSound.play("click");
        });

        // what is shown, and a hint
        String what = Lang.tr(net.dreamvisual.fx.Studio.caption(sel));
        int cfs = DreamUi.u(13), cph = DreamUi.u(30);
        int cpw = Px.textWidth(what, Px.Weight.SEMIBOLD, cfs) + DreamUi.u(28);
        int cpy = top + ph - DreamUi.u(14) - cph;
        Px.round(g, x + DreamUi.u(14), cpy, cpw, cph, cph / 2, 0xC00A0C16);
        Px.text(g, what, x + DreamUi.u(28), cpy + (cph - cfs) / 2, Px.Weight.SEMIBOLD, cfs, DreamUi.TEXT);
        Px.textRight(
                g,
                tr("Тяни мышью — поворот"),
                x + w - DreamUi.u(18),
                cpy + (cph - DreamUi.u(12)) / 2,
                Px.Weight.MEDIUM,
                DreamUi.u(12),
                DreamUi.FAINT);

        // effects on the left, the chosen one's settings on the right
        int ly = top + ph + DreamUi.u(16);
        int lw = Math.min(DreamUi.u(250), w / 3);
        this.effectList(g, effects, sel, x, ly, lw, bottom, dt);
        this.docked = true;
        this.drawer(g, sel, x + lw + DreamUi.u(14), ly, w - lw - DreamUi.u(14), bottom - ly, dt);
        this.docked = false;
    }

    private void effectList(
            GuiGraphics g, List<Module> effects, Module sel, int x, int top, int w, int bottom, float dt) {
        this.listX = x;
        this.listY = top;
        this.listW = w;
        this.listH = bottom - top;
        DreamUi.glass(g, x, top, w, bottom - top, DreamUi.u(22), 0.0F);
        int ih = DreamUi.u(38);
        int pad = DreamUi.u(8);
        int total = 0;
        String heading = null;
        for (Module m : effects) {
            String gr = net.dreamvisual.fx.Studio.group(m);
            if (!gr.equals(heading)) {
                heading = gr;
                total += DreamUi.u(28);
            }
            total += ih + DreamUi.u(2);
        }
        float max = Math.max(0, total + pad * 2 - (bottom - top));
        this.eScrollTo = Mth.clamp(this.eScrollTo, 0, max);
        this.eScroll = DreamUi.approach(this.eScroll, this.eScrollTo, dt * 14.0F);
        g.enableScissor(x, top + DreamUi.u(2), x + w, bottom - DreamUi.u(2));
        int y = top + pad - Math.round(this.eScroll);
        heading = null;
        for (Module m : effects) {
            String gr = net.dreamvisual.fx.Studio.group(m);
            if (!gr.equals(heading)) {
                heading = gr;
                Px.text(
                        g,
                        Lang.tr(gr).toUpperCase(Locale.ROOT),
                        x + DreamUi.u(18),
                        y + DreamUi.u(10),
                        Px.Weight.BOLD,
                        DreamUi.u(11),
                        DreamUi.FAINT);
                y += DreamUi.u(28);
            }
            boolean on = m == sel;
            String key = "fx:" + m.id;
            float hv = this.hover(key);
            int ix = x + pad, iw = w - pad * 2;
            if (on) {
                Px.round(g, ix, y, iw, ih, DreamUi.u(12), Px.a(DreamUi.accent(), 44));
                Px.outline(g, ix, y, iw, ih, DreamUi.u(12), Px.a(DreamUi.accent(), 130));
            } else if (hv > 0.01F) {
                Px.round(g, ix, y, iw, ih, DreamUi.u(12), Px.a(0xFFFFFF, Math.round(14 * hv)));
            }
            Px.text(
                    g,
                    Px.ellipsize(m.title(), Px.Weight.SEMIBOLD, DreamUi.u(14), iw - DreamUi.u(44)),
                    ix + DreamUi.u(12),
                    y + (ih - DreamUi.u(14)) / 2,
                    Px.Weight.SEMIBOLD,
                    DreamUi.u(14),
                    on ? DreamUi.TEXT : Px.mix(DreamUi.MUTED, DreamUi.TEXT, hv));
            int d = DreamUi.u(8);
            Px.round(
                    g,
                    ix + iw - DreamUi.u(14) - d,
                    y + (ih - d) / 2,
                    d,
                    d,
                    d / 2,
                    m.enabled() ? DreamUi.accent() : 0x30FFFFFF);
            if (y + ih > top && y < bottom) {
                int vy = Math.max(y, top), vh = Math.min(y + ih, bottom) - vy;
                this.hit(key, ix, vy, iw, vh, () -> {
                    if (net.dreamvisual.fx.Studio.selected != m) {
                        net.dreamvisual.fx.Studio.selected = m;
                        net.dreamvisual.fx.Studio.reset();
                        this.dScroll = this.dScrollTo = 0;
                        UiSound.play("click");
                    }
                });
            }
            y += ih + DreamUi.u(2);
        }
        g.disableScissor();
    }

    private int chipWidth(String label) {
        return Px.textWidth(label, Px.Weight.SEMIBOLD, DreamUi.u(12)) + DreamUi.u(24);
    }

    /** A small dark chip that sits on top of the stage. */
    private int miniChip(GuiGraphics g, int x, int y, String key, String label, boolean on, Runnable run) {
        int h = DreamUi.u(28), w = this.chipWidth(label), fs = DreamUi.u(12);
        float hv = this.hover(key);
        if (on) Px.pill(g, x, y, w, h, DreamUi.accent(), DreamUi.accent2());
        else Px.round(g, x, y, w, h, h / 2, Px.mix(0xC00A0C16, 0xE01A1E2E, hv));
        Px.textCenter(
                g,
                label,
                x + w / 2,
                y + (h - fs) / 2,
                Px.Weight.SEMIBOLD,
                fs,
                on ? 0xFFFFFFFF : Px.mix(DreamUi.MUTED, DreamUi.TEXT, hv));
        this.hit(key, x, y, w, h, run);
        return w;
    }

    // ------------------------------------------------------------------ configs

    private void configs(GuiGraphics g, int x, int top, int w, int bottom, float dt) {
        int bh = DreamUi.u(44);
        int folderW = DreamUi.u(130), saveW = DreamUi.u(170);
        int fw = w - folderW - saveW - DreamUi.u(20);
        // the name of a new config
        float nhv = this.hover("cfg:name");
        Px.round(g, x, top, fw, bh, bh / 2, Px.a(0xFFFFFF, Math.round(12 + 10 * nhv)));
        Px.outline(
                g,
                x,
                top,
                fw,
                bh,
                bh / 2,
                this.naming ? Px.a(DreamUi.accent(), 200) : Px.mix(DreamUi.EDGE, 0x40FFFFFF, nhv));
        int fs = DreamUi.u(15);
        boolean empty = this.cfgName.isEmpty();
        Px.text(
                g,
                empty && !this.naming ? tr("Имя нового конфига") : this.cfgName,
                x + DreamUi.u(20),
                top + (bh - fs) / 2,
                Px.Weight.MEDIUM,
                fs,
                empty && !this.naming ? DreamUi.FAINT : DreamUi.TEXT);
        if (this.naming && (System.currentTimeMillis() / 500) % 2 == 0) {
            int cx = x + DreamUi.u(20) + Px.textWidth(this.cfgName, Px.Weight.MEDIUM, fs) + DreamUi.u(2);
            Px.rect(g, cx, top + DreamUi.u(12), Math.max(1, DreamUi.u(2)), bh - DreamUi.u(24), DreamUi.accentText());
        }
        this.hit("cfg:name", x, top, fw, bh, () -> {
            this.naming = true;
            this.searchFocused = false;
        });
        int sx = x + fw + DreamUi.u(10);
        DreamUi.primary(g, sx, top, saveW, bh, tr("Сохранить"), "a.save", this.hover("cfg:save"), true);
        this.hit("cfg:save", sx, top, saveW, bh, this::saveConfig);
        sx += saveW + DreamUi.u(10);
        DreamUi.secondary(g, sx, top, folderW, bh, tr("Папка"), null, this.hover("cfg:folder"), true, false);
        this.hit("cfg:folder", sx, top, folderW, bh, () -> {
            try {
                net.minecraft.util.Util.getPlatform().openPath(Config.presetsFolder());
            } catch (java.io.IOException ignored) {
            }
        });

        // the saved ones
        int ly = top + bh + DreamUi.u(22);
        List<Config.Preset> list = Config.presets();
        if (list.isEmpty()) {
            this.emptyNote(g, x, ly, w, tr("Конфигов пока нет"), tr("Введи имя и нажми «Сохранить»"));
            return;
        }
        int rh = DreamUi.u(74), gap = DreamUi.u(10);
        float max = Math.max(0, list.size() * (rh + gap) - gap - (bottom - ly));
        this.scrollTo = Mth.clamp(this.scrollTo, 0, max);
        this.scroll = DreamUi.approach(this.scroll, this.scrollTo, dt * 14.0F);
        String active = Config.activePreset();
        java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm");
        g.enableScissor(x - DreamUi.u(30), ly - DreamUi.u(4), x + w + DreamUi.u(30), bottom);
        int y = ly - Math.round(this.scroll);
        for (Config.Preset p : list) {
            if (y + rh >= ly && y <= bottom) {
                boolean on = p.name().equals(active);
                String key = "cfg:" + p.name();
                DreamUi.card(g, x, y, w, rh, DreamUi.u(20), this.hover(key), on);
                // the whole card applies the config; registered before its buttons, which lie on top of it and win
                this.hit(key, x, Math.max(y, ly), w, Math.min(rh, bottom - Math.max(y, ly)), () -> {
                    if (!on) this.applyConfig(p.name());
                });
                int pad = DreamUi.u(22);
                Px.text(
                        g,
                        Px.ellipsize(p.name(), Px.Weight.BOLD, DreamUi.u(18), w / 2),
                        x + pad,
                        y + DreamUi.u(16),
                        Px.Weight.BOLD,
                        DreamUi.u(18),
                        DreamUi.TEXT);
                String info = fmt.format(new java.util.Date(p.saved()))
                        + (p.server() == null || p.server().isEmpty() ? "" : " · " + p.server());
                Px.text(g, info, x + pad, y + DreamUi.u(44), Px.Weight.MEDIUM, DreamUi.u(13), DreamUi.MUTED);
                // actions, right to left
                int abh = DreamUi.u(36), ay = y + (rh - abh) / 2;
                int ax = x + w - pad;
                boolean asking =
                        p.name().equals(this.confirmDelete) && System.currentTimeMillis() - this.confirmAt < 3000L;
                int dw = asking ? DreamUi.u(110) : abh;
                ax -= dw;
                float dh = this.hover(key + ":del");
                Px.round(g, ax, ay, dw, abh, abh / 2, Px.a(DreamUi.DANGER, Math.round(asking ? 60 : 14 + 30 * dh)));
                if (asking) {
                    Px.textCenter(
                            g,
                            tr("Удалить?"),
                            ax + dw / 2,
                            ay + (abh - DreamUi.u(13)) / 2,
                            Px.Weight.BOLD,
                            DreamUi.u(13),
                            0xFFFFFFFF);
                } else {
                    Px.icon(
                            g,
                            "a.trash",
                            ax + (abh - DreamUi.u(16)) / 2,
                            ay + (abh - DreamUi.u(16)) / 2,
                            DreamUi.u(16),
                            Px.mix(DreamUi.MUTED, DreamUi.DANGER, dh));
                }
                this.hit(key + ":del", ax, Math.max(ay, ly), dw, abh, () -> {
                    if (asking) {
                        Config.deletePreset(p.name());
                        this.confirmDelete = null;
                        UiSound.play("reset");
                    } else {
                        this.confirmDelete = p.name();
                        this.confirmAt = System.currentTimeMillis();
                    }
                });
                int ow = DreamUi.u(150);
                ax -= ow + DreamUi.u(8);
                DreamUi.secondary(g, ax, ay, ow, abh, tr("Перезаписать"), null, this.hover(key + ":save"), true, false);
                this.hit(key + ":save", ax, Math.max(ay, ly), ow, abh, () -> {
                    boolean saved = Config.overwritePreset(p.name());
                    net.dreamvisual.hud.Toasts.setting(
                            Lang.tr(saved ? "Конфиг сохранён" : "Не удалось сохранить конфиг") + ": " + p.name(),
                            saved);
                });
                int pw = DreamUi.u(140);
                ax -= pw + DreamUi.u(8);
                if (on) {
                    DreamUi.secondary(g, ax, ay, pw, abh, tr("Активен"), "a.check", 1.0F, true, false);
                } else {
                    DreamUi.primary(g, ax, ay, pw, abh, tr("Применить"), null, this.hover(key + ":load"), true);
                    this.hit(key + ":load", ax, Math.max(ay, ly), pw, abh, () -> this.applyConfig(p.name()));
                }
            }
            y += rh + gap;
        }
        g.disableScissor();
    }

    private void applyConfig(String name) {
        boolean ok = Config.loadPreset(name);
        UiSound.play(ok ? "select" : "drain");
        net.dreamvisual.hud.Toasts.setting(
                Lang.tr(ok ? "Конфиг применён" : "Не удалось загрузить конфиг") + ": " + name, ok);
    }

    private void saveConfig() {
        String name = this.cfgName.trim();
        if (name.isEmpty()) name = tr("Конфиг") + " " + (Config.presets().size() + 1);
        String kept = Config.savePreset(name, "");
        if (kept == null) {
            net.dreamvisual.hud.Toasts.setting(Lang.tr("Не удалось создать конфиг"), false);
            UiSound.play("drain");
        } else {
            net.dreamvisual.hud.Toasts.setting(Lang.tr("Конфиг создан") + ": " + kept, true);
            UiSound.play("select");
            this.cfgName = "";
            this.naming = false;
        }
    }

    // ------------------------------------------------------------------ catalog

    private static net.dreamvisual.helper.Catalog.Kind catKind = net.dreamvisual.helper.Catalog.Kind.RESOURCEPACK;
    private String catQuery = "";
    private boolean catTyping;
    private String catAsked;
    private long catEdited;

    /** Resource packs, shaders and mods from Modrinth: searched, downloaded and switched on while the game runs. */
    private void catalog(GuiGraphics g, int x, int top, int w, int bottom, float dt) {
        net.dreamvisual.helper.Catalog.Kind[] kinds = net.dreamvisual.helper.Catalog.Kind.values();
        int bh = DreamUi.u(44), gap = DreamUi.u(10);
        // the three shelves, then the search field
        int tx = x;
        for (net.dreamvisual.helper.Catalog.Kind k : kinds) {
            String label = tr(k.title);
            int tw = Px.textWidth(label, Px.Weight.SEMIBOLD, DreamUi.u(14)) + DreamUi.u(36);
            String key = "cat:kind:" + k.name();
            boolean sel = k == catKind;
            float hv = this.hover(key);
            Px.round(
                    g,
                    tx,
                    top,
                    tw,
                    bh,
                    bh / 2,
                    sel ? Px.a(DreamUi.accent(), 60) : Px.a(0xFFFFFF, Math.round(10 + 12 * hv)));
            Px.outline(g, tx, top, tw, bh, bh / 2, sel ? Px.a(DreamUi.accent(), 190) : DreamUi.EDGE);
            Px.textCenter(
                    g,
                    label,
                    tx + tw / 2,
                    top + (bh - DreamUi.u(14)) / 2,
                    Px.Weight.SEMIBOLD,
                    DreamUi.u(14),
                    sel ? DreamUi.TEXT : Px.mix(DreamUi.MUTED, DreamUi.TEXT, hv));
            this.hit(key, tx, top, tw, bh, () -> {
                catKind = k;
                this.scroll = this.scrollTo = 0;
            });
            tx += tw + gap;
        }
        int fw = x + w - tx;
        float shv = this.hover("cat:field");
        Px.round(g, tx, top, fw, bh, bh / 2, Px.a(0xFFFFFF, Math.round(12 + 10 * shv)));
        Px.outline(
                g,
                tx,
                top,
                fw,
                bh,
                bh / 2,
                this.catTyping ? Px.a(DreamUi.accent(), 200) : Px.mix(DreamUi.EDGE, 0x40FFFFFF, shv));
        int fs = DreamUi.u(14);
        Px.icon(g, "a.search", tx + DreamUi.u(16), top + (bh - DreamUi.u(14)) / 2, DreamUi.u(14), DreamUi.FAINT);
        boolean empty = this.catQuery.isEmpty();
        String shown = empty && !this.catTyping ? tr("Поиск на Modrinth") : this.catQuery;
        Px.text(
                g,
                Px.ellipsize(shown, Px.Weight.MEDIUM, fs, fw - DreamUi.u(56)),
                tx + DreamUi.u(40),
                top + (bh - fs) / 2,
                Px.Weight.MEDIUM,
                fs,
                empty && !this.catTyping ? DreamUi.FAINT : DreamUi.TEXT);
        if (this.catTyping && (System.currentTimeMillis() / 500) % 2 == 0) {
            int cx = tx + DreamUi.u(40) + Px.textWidth(this.catQuery, Px.Weight.MEDIUM, fs) + DreamUi.u(2);
            Px.rect(g, cx, top + DreamUi.u(12), Math.max(1, DreamUi.u(2)), bh - DreamUi.u(24), DreamUi.accentText());
        }
        this.hit("cat:field", tx, top, fw, bh, () -> {
            this.catTyping = true;
            this.searchFocused = false;
        });

        // a new search once typing pauses
        String ask = catKind.name() + "|" + this.catQuery.trim();
        if (!ask.equals(this.catAsked) && System.currentTimeMillis() - this.catEdited > 400L) {
            this.catAsked = ask;
            this.scroll = this.scrollTo = 0;
            net.dreamvisual.helper.Catalog.search(catKind, this.catQuery);
        }

        int ly = top + bh + DreamUi.u(16);
        // mods wait for a restart: one button starts the game again
        if (net.dreamvisual.helper.Catalog.restartNeeded()) {
            int rh = DreamUi.u(52);
            DreamUi.card(g, x, ly, w, rh, DreamUi.u(14), 0.0F, true);
            Px.text(
                    g,
                    Px.ellipsize(
                            tr("Новые моды заработают после перезапуска игры"),
                            Px.Weight.SEMIBOLD,
                            DreamUi.u(14),
                            w - DreamUi.u(260)),
                    x + DreamUi.u(20),
                    ly + (rh - DreamUi.u(14)) / 2,
                    Px.Weight.SEMIBOLD,
                    DreamUi.u(14),
                    DreamUi.TEXT);
            int bw = DreamUi.u(210);
            DreamUi.primary(
                    g,
                    x + w - bw - DreamUi.u(8),
                    ly + DreamUi.u(6),
                    bw,
                    rh - DreamUi.u(12),
                    tr("Перезапустить"),
                    "rotate-ccw",
                    this.hover("cat:restart"),
                    true);
            this.hit("cat:restart", x + w - bw - DreamUi.u(8), ly + DreamUi.u(6), bw, rh - DreamUi.u(12), () -> {
                if (!net.dreamvisual.helper.Catalog.restart())
                    net.dreamvisual.hud.Toasts.setting(Lang.tr("Перезапусти игру вручную"), true);
            });
            ly += rh + DreamUi.u(12);
        }
        if (catKind == net.dreamvisual.helper.Catalog.Kind.MOD && !net.dreamvisual.helper.Catalog.modsSupported()) {
            this.emptyNote(
                    g, x, ly, w, tr("Моды в Lunar Client"), tr("Lunar ставит моды сам: открой их в его лаунчере"));
            return;
        }

        List<net.dreamvisual.helper.Catalog.Item> list = net.dreamvisual.helper.Catalog.results();
        if (list.isEmpty()) {
            String err = net.dreamvisual.helper.Catalog.error();
            if (net.dreamvisual.helper.Catalog.loading()) this.emptyNote(g, x, ly, w, tr("Ищу..."), "Modrinth");
            else if (err != null) this.emptyNote(g, x, ly, w, err, tr("Проверь интернет и попробуй ещё раз"));
            else this.emptyNote(g, x, ly, w, tr("Ничего не нашлось"), tr("Попробуй другое название"));
            return;
        }
        int rh = DreamUi.u(76), rg = DreamUi.u(10);
        float max = Math.max(0, list.size() * (rh + rg) - rg - (bottom - ly));
        this.scrollTo = Mth.clamp(this.scrollTo, 0, max);
        this.scroll = DreamUi.approach(this.scroll, this.scrollTo, dt * 14.0F);
        g.enableScissor(x - DreamUi.u(30), ly - DreamUi.u(4), x + w + DreamUi.u(30), bottom);
        int y = ly - Math.round(this.scroll);
        for (net.dreamvisual.helper.Catalog.Item it : list) {
            if (y + rh >= ly && y <= bottom) this.catalogRow(g, it, x, y, w, rh, ly, bottom);
            y += rh + rg;
        }
        g.disableScissor();
    }

    private void catalogRow(
            GuiGraphics g,
            net.dreamvisual.helper.Catalog.Item it,
            int x,
            int y,
            int w,
            int h,
            int clipTop,
            int clipBottom) {
        net.dreamvisual.helper.Catalog.State st = net.dreamvisual.helper.Catalog.state(it.id());
        boolean on = st == net.dreamvisual.helper.Catalog.State.ON;
        DreamUi.card(g, x, y, w, h, DreamUi.u(14), this.hover("cat:row:" + it.id()), on);
        int pad = DreamUi.u(14), is = h - pad * 2;
        net.minecraft.resources.Identifier icon = net.dreamvisual.helper.Catalog.icon(it);
        if (icon != null) {
            g.blit(
                    net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,
                    icon,
                    x + pad,
                    y + pad,
                    0,
                    0,
                    is,
                    is,
                    is,
                    is,
                    is,
                    is);
        } else {
            Px.round(g, x + pad, y + pad, is, is, DreamUi.u(10), Px.a(DreamUi.accent(), 50));
            String letter =
                    it.title().isEmpty() ? "?" : it.title().substring(0, 1).toUpperCase(Locale.ROOT);
            Px.textCenter(
                    g,
                    letter,
                    x + pad + is / 2,
                    y + pad + (is - DreamUi.u(20)) / 2,
                    Px.Weight.BOLD,
                    DreamUi.u(20),
                    DreamUi.accentText());
        }
        int bw = DreamUi.u(150), bhh = DreamUi.u(38);
        int bx = x + w - bw - pad, by = y + (h - bhh) / 2;
        int tx = x + pad * 2 + is;
        int textW = bx - tx - DreamUi.u(14);
        Px.text(
                g,
                Px.ellipsize(it.title(), Px.Weight.BOLD, DreamUi.u(16), textW),
                tx,
                y + DreamUi.u(12),
                Px.Weight.BOLD,
                DreamUi.u(16),
                DreamUi.TEXT);
        String meta = it.author() + " · " + downloads(it.downloads());
        Px.text(
                g,
                Px.ellipsize(meta, Px.Weight.MEDIUM, DreamUi.u(11), textW),
                tx,
                y + DreamUi.u(33),
                Px.Weight.MEDIUM,
                DreamUi.u(11),
                DreamUi.FAINT);
        Px.text(
                g,
                Px.ellipsize(it.description(), Px.Weight.MEDIUM, DreamUi.u(12), textW),
                tx,
                y + DreamUi.u(51),
                Px.Weight.MEDIUM,
                DreamUi.u(12),
                DreamUi.MUTED);

        String key = "cat:act:" + it.id();
        boolean visible = by >= clipTop && by + bhh <= clipBottom;
        net.dreamvisual.helper.Catalog.Kind kind = catKind;
        switch (st) {
            case BUSY -> {
                float p = net.dreamvisual.helper.Catalog.progress(it.id());
                Px.round(g, bx, by, bw, bhh, DreamUi.u(8), 0xFF121318);
                Px.round(
                        g,
                        bx,
                        by,
                        Math.max(DreamUi.u(8), Math.round(bw * p)),
                        bhh,
                        DreamUi.u(8),
                        Px.a(DreamUi.accent(), 120));
                Px.textCenter(
                        g,
                        Math.round(p * 100) + "%",
                        bx + bw / 2,
                        by + (bhh - DreamUi.u(13)) / 2,
                        Px.Weight.BOLD,
                        DreamUi.u(13),
                        DreamUi.TEXT);
            }
            case INGAME ->
                Px.textCenter(
                        g,
                        tr("Уже в игре"),
                        bx + bw / 2,
                        by + (bhh - DreamUi.u(12)) / 2,
                        Px.Weight.SEMIBOLD,
                        DreamUi.u(12),
                        DreamUi.FAINT);
            case RESTART ->
                Px.textCenter(
                        g,
                        tr("После перезапуска"),
                        bx + bw / 2,
                        by + (bhh - DreamUi.u(12)) / 2,
                        Px.Weight.SEMIBOLD,
                        DreamUi.u(12),
                        DreamUi.accentText());
            case ON -> {
                boolean mod = kind == net.dreamvisual.helper.Catalog.Kind.MOD;
                DreamUi.secondary(
                        g, bx, by, bw, bhh, tr(mod ? "Удалить" : "Выключить"), null, this.hover(key), true, mod);
                if (visible) this.hit(key, bx, by, bw, bhh, () -> net.dreamvisual.helper.Catalog.disable(kind, it));
            }
            case OFF -> {
                DreamUi.primary(g, bx, by, bw, bhh, tr("Включить"), "check", this.hover(key), true);
                if (visible) this.hit(key, bx, by, bw, bhh, () -> net.dreamvisual.helper.Catalog.enable(kind, it));
            }
            default -> {
                String label = st == net.dreamvisual.helper.Catalog.State.FAILED ? tr("Повторить") : tr("Скачать");
                DreamUi.primary(g, bx, by, bw, bhh, label, "download", this.hover(key), true);
                if (visible) this.hit(key, bx, by, bw, bhh, () -> net.dreamvisual.helper.Catalog.install(kind, it));
            }
        }
        if (y >= clipTop && y + h <= clipBottom) this.hit("cat:row:" + it.id(), x, y, w, h, () -> {});
    }

    private static String downloads(long n) {
        if (n >= 1_000_000) return String.format(Locale.ROOT, "%.1fM", n / 1_000_000.0);
        if (n >= 1_000) return String.format(Locale.ROOT, "%.1fK", n / 1_000.0);
        return Long.toString(n);
    }

    // ------------------------------------------------------------------ discord

    private String dcDraft = "";
    private boolean dcTyping;
    private float dcFriends, dcFriendsTo, dcChat, dcChatTo;
    private int dcListX, dcListY, dcListW, dcListH;

    /** Discord direct messages: sign in once, then friends on the left and the chat on the right. */
    private void discord(GuiGraphics g, int x, int top, int w, int bottom, float dt) {
        net.dreamvisual.discord.DiscordChat.Phase ph = net.dreamvisual.discord.DiscordChat.phase();
        if (ph != net.dreamvisual.discord.DiscordChat.Phase.READY) {
            this.discordGate(g, x, top, w, ph);
            return;
        }
        List<net.dreamvisual.discord.DiscordChat.Friend> fr = net.dreamvisual.discord.DiscordChat.friends();
        int lw = Math.min(DreamUi.u(250), Math.round(w * 0.38F));
        int online = 0;
        for (var f : fr) if (f.online()) online++;
        Px.text(
                g,
                tr("Друзья") + " · " + online + " " + tr("в сети"),
                x + DreamUi.u(4),
                top + DreamUi.u(2),
                Px.Weight.BOLD,
                DreamUi.u(12),
                DreamUi.MUTED);
        // friends
        int ly = top + DreamUi.u(24), rh = DreamUi.u(46);
        this.dcListX = x;
        this.dcListY = ly;
        this.dcListW = lw;
        this.dcListH = bottom - ly;
        float max = Math.max(0, fr.size() * rh - (bottom - ly));
        this.dcFriendsTo = Mth.clamp(this.dcFriendsTo, 0, max);
        this.dcFriends = DreamUi.approach(this.dcFriends, this.dcFriendsTo, dt * 14.0F);
        long open = net.dreamvisual.discord.DiscordChat.opened();
        g.enableScissor(x, ly, x + lw, bottom);
        int y = ly - Math.round(this.dcFriends);
        for (var f : fr) {
            if (y + rh >= ly && y <= bottom) {
                String key = "dc:f:" + f.id();
                float hv = this.hover(key);
                boolean sel = f.id() == open;
                if (sel || hv > 0.01F)
                    Px.round(
                            g,
                            x,
                            y + DreamUi.u(2),
                            lw,
                            rh - DreamUi.u(4),
                            DreamUi.u(8),
                            sel ? Px.a(DreamUi.accent(), 40) : Px.a(0xFFFFFF, Math.round(12 * hv)));
                int av = DreamUi.u(30);
                this.avatar(g, f, x + DreamUi.u(8), y + (rh - av) / 2, av);
                // status dot on the avatar
                int dot =
                        switch (f.status()) {
                            case 0, 6 -> DreamUi.GOOD;
                            case 3 -> 0xFFF0B232;
                            case 4 -> DreamUi.DANGER;
                            default -> 0xFF60636D;
                        };
                Px.circle(
                        g,
                        x + DreamUi.u(8) + av - DreamUi.u(3),
                        y + (rh + av) / 2 - DreamUi.u(3),
                        DreamUi.u(5),
                        0xFF0E0F13);
                Px.circle(g, x + DreamUi.u(8) + av - DreamUi.u(3), y + (rh + av) / 2 - DreamUi.u(3), DreamUi.u(3), dot);
                int unread = net.dreamvisual.discord.DiscordChat.unread(f.id());
                int nameW = lw - DreamUi.u(56) - (unread > 0 ? DreamUi.u(28) : 0);
                Px.text(
                        g,
                        Px.ellipsize(f.name(), Px.Weight.SEMIBOLD, DreamUi.u(13), nameW),
                        x + DreamUi.u(48),
                        y + (rh - DreamUi.u(13)) / 2,
                        Px.Weight.SEMIBOLD,
                        DreamUi.u(13),
                        f.online() || sel ? DreamUi.TEXT : DreamUi.FAINT);
                if (unread > 0) {
                    String n = unread > 99 ? "99+" : Integer.toString(unread);
                    int bw = Math.max(DreamUi.u(20), Px.textWidth(n, Px.Weight.BOLD, DreamUi.u(11)) + DreamUi.u(10));
                    int bx = x + lw - bw - DreamUi.u(8);
                    Px.round(g, bx, y + (rh - DreamUi.u(18)) / 2, bw, DreamUi.u(18), DreamUi.u(9), DreamUi.DANGER);
                    Px.textCenter(
                            g, n, bx + bw / 2, y + (rh - DreamUi.u(11)) / 2, Px.Weight.BOLD, DreamUi.u(11), 0xFFFFFFFF);
                }
                if (y >= ly && y + rh <= bottom)
                    this.hit(key, x, y, lw, rh, () -> {
                        net.dreamvisual.discord.DiscordChat.open(f.id());
                        this.dcChat = this.dcChatTo = 0;
                        this.dcTyping = true;
                    });
            }
            y += rh;
        }
        g.disableScissor();
        if (fr.isEmpty())
            Px.text(
                    g,
                    tr("Друзей пока нет"),
                    x + DreamUi.u(8),
                    ly + DreamUi.u(10),
                    Px.Weight.MEDIUM,
                    DreamUi.u(12),
                    DreamUi.FAINT);

        // the chat
        int cx = x + lw + DreamUi.u(14), cw = x + w - cx;
        Px.round(g, cx, top, cw, bottom - top, DreamUi.u(12), 0x33000000);
        Px.outline(g, cx, top, cw, bottom - top, DreamUi.u(12), DreamUi.EDGE);
        int ow = DreamUi.u(130), oh = DreamUi.u(28);
        DreamUi.secondary(
                g,
                cx + cw - ow - DreamUi.u(10),
                top + DreamUi.u(10),
                ow,
                oh,
                tr("Выйти из Discord"),
                null,
                this.hover("dc:out"),
                true,
                true);
        this.hit(
                "dc:out",
                cx + cw - ow - DreamUi.u(10),
                top + DreamUi.u(10),
                ow,
                oh,
                net.dreamvisual.discord.DiscordChat::signOut);
        var friend = net.dreamvisual.discord.DiscordChat.friend(open);
        if (friend == null) {
            this.emptyNote(g, cx, top + DreamUi.u(40), cw, tr("Выбери друга"), tr("Сообщения уходят в личку Discord"));
            return;
        }
        Px.text(
                g,
                Px.ellipsize(friend.name(), Px.Weight.BOLD, DreamUi.u(16), cw - ow - DreamUi.u(40)),
                cx + DreamUi.u(16),
                top + DreamUi.u(14),
                Px.Weight.BOLD,
                DreamUi.u(16),
                DreamUi.TEXT);
        // the field and the send button
        int fh = DreamUi.u(42), pad = DreamUi.u(10);
        int fy = bottom - fh - pad;
        int sw = DreamUi.u(42);
        int fw = cw - pad * 3 - sw;
        float fhv = this.hover("dc:field");
        Px.round(g, cx + pad, fy, fw, fh, fh / 2, Px.a(0xFFFFFF, Math.round(12 + 10 * fhv)));
        Px.outline(g, cx + pad, fy, fw, fh, fh / 2, this.dcTyping ? Px.a(DreamUi.accent(), 200) : DreamUi.EDGE);
        int fs = DreamUi.u(13);
        boolean empty = this.dcDraft.isEmpty();
        String shown = empty ? tr("Написать") + " " + friend.name() : this.dcDraft;
        // long drafts show their end, where the cursor is
        String visible = shown;
        int room = fw - DreamUi.u(36);
        while (!empty && visible.length() > 1 && Px.textWidth(visible, Px.Weight.MEDIUM, fs) > room)
            visible = visible.substring(1);
        if (empty) visible = Px.ellipsize(shown, Px.Weight.MEDIUM, fs, room);
        Px.text(
                g,
                visible,
                cx + pad + DreamUi.u(18),
                fy + (fh - fs) / 2,
                Px.Weight.MEDIUM,
                fs,
                empty ? DreamUi.FAINT : DreamUi.TEXT);
        if (this.dcTyping && (System.currentTimeMillis() / 500) % 2 == 0) {
            int tx =
                    cx + pad + DreamUi.u(18) + (empty ? 0 : Px.textWidth(visible, Px.Weight.MEDIUM, fs)) + DreamUi.u(1);
            Px.rect(g, tx, fy + DreamUi.u(11), Math.max(1, DreamUi.u(2)), fh - DreamUi.u(22), DreamUi.accentText());
        }
        this.hit("dc:field", cx + pad, fy, fw, fh, () -> {
            this.dcTyping = true;
            this.searchFocused = false;
        });
        int sx = cx + pad * 2 + fw;
        float shv = this.hover("dc:send");
        Px.round(g, sx, fy, sw, fh, fh / 2, empty ? 0xFF1A1B21 : Px.mix(DreamUi.accent(), 0xFFFFFFFF, shv * 0.2F));
        Px.icon(
                g,
                "chevron-right",
                sx + (sw - DreamUi.u(16)) / 2,
                fy + (fh - DreamUi.u(16)) / 2,
                DreamUi.u(16),
                empty ? DreamUi.FAINT : 0xFF0B0C10);
        this.hit("dc:send", sx, fy, sw, fh, this::discordSend);

        // the messages, newest at the bottom
        int mTop = top + DreamUi.u(48), mBottom = fy - DreamUi.u(8);
        int bubbleMax = Math.round(cw * 0.72F);
        int ms = DreamUi.u(13), lh = DreamUi.u(17);
        List<net.dreamvisual.discord.DiscordChat.Message> msgs = net.dreamvisual.discord.DiscordChat.chat(friend.id());
        List<List<String>> lines = new ArrayList<>();
        int total = 0;
        for (var m : msgs) {
            List<String> l = wrap(m.text(), Px.Weight.MEDIUM, ms, bubbleMax - DreamUi.u(24));
            lines.add(l);
            total += l.size() * lh + DreamUi.u(16) + DreamUi.u(6);
        }
        float cmax = Math.max(0, total - (mBottom - mTop));
        this.dcChatTo = Mth.clamp(this.dcChatTo, 0, cmax);
        this.dcChat = DreamUi.approach(this.dcChat, this.dcChatTo, dt * 14.0F);
        g.enableScissor(cx, mTop, cx + cw, mBottom);
        int by = mBottom + Math.round(this.dcChat);
        long me = net.dreamvisual.discord.DiscordChat.me();
        for (int i = msgs.size() - 1; i >= 0 && by > mTop; i--) {
            var m = msgs.get(i);
            List<String> l = lines.get(i);
            int bh = l.size() * lh + DreamUi.u(16);
            int bw = 0;
            for (String s : l) bw = Math.max(bw, Px.textWidth(s, Px.Weight.MEDIUM, ms));
            bw += DreamUi.u(24);
            by -= bh;
            boolean mine = m.author() == me;
            int bx = mine ? cx + cw - pad - bw : cx + pad;
            int fill = mine ? Px.a(DreamUi.accent(), m.pending() ? 60 : 110) : 0xFF1C1D24;
            Px.round(g, bx, by, bw, bh, DreamUi.u(12), fill);
            int ty = by + DreamUi.u(8);
            for (String s : l) {
                Px.text(g, s, bx + DreamUi.u(12), ty, Px.Weight.MEDIUM, ms, DreamUi.TEXT);
                ty += lh;
            }
            by -= DreamUi.u(6);
        }
        g.disableScissor();
        if (msgs.isEmpty())
            Px.textCenter(
                    g,
                    tr("Сообщений пока нет"),
                    cx + cw / 2,
                    (mTop + mBottom) / 2,
                    Px.Weight.MEDIUM,
                    DreamUi.u(13),
                    DreamUi.FAINT);
    }

    private void discordGate(GuiGraphics g, int x, int top, int w, net.dreamvisual.discord.DiscordChat.Phase ph) {
        String head, line, button = null;
        Runnable act = null;
        switch (ph) {
            case UNAVAILABLE -> {
                head = tr("Discord-чат недоступен");
                line = tr("Он есть в Windows-версии визуала из лаунчера");
            }
            case WAITING -> {
                head = tr("Подтверди вход в Discord");
                line = tr("В Discord открылось окно: нажми «Авторизовать»");
                button = tr("Отмена");
                act = net.dreamvisual.discord.DiscordChat::signOut;
            }
            case CONNECTING -> {
                head = tr("Подключаюсь к Discord...");
                line = tr("Загружаю друзей и сообщения");
            }
            case FAILED -> {
                head = tr("Не получилось подключиться");
                String p = net.dreamvisual.discord.DiscordChat.problem();
                line = p == null ? tr("Проверь, что Discord запущен") : p;
                button = tr("Повторить");
                act = net.dreamvisual.discord.DiscordChat::signIn;
            }
            default -> {
                head = tr("Личные сообщения Discord в игре");
                String p = net.dreamvisual.discord.DiscordChat.problem();
                line = p != null ? p : tr("Открой Discord на компьютере и войди: друзья и чаты появятся здесь");
                button = tr("Войти через Discord");
                act = net.dreamvisual.discord.DiscordChat::signIn;
            }
        }
        this.emptyNote(
                g,
                x,
                top + DreamUi.u(40),
                w,
                head,
                Px.ellipsize(line, Px.Weight.MEDIUM, DreamUi.u(14), w - DreamUi.u(20)));
        if (button != null) {
            int bw = DreamUi.u(240), bh = DreamUi.u(46);
            int bx = x + (w - bw) / 2, by = top + DreamUi.u(180);
            DreamUi.primary(g, bx, by, bw, bh, button, null, this.hover("dc:gate"), true);
            this.hit("dc:gate", bx, by, bw, bh, act);
        }
    }

    private void discordSend() {
        long to = net.dreamvisual.discord.DiscordChat.opened();
        if (to == 0L || this.dcDraft.isBlank()) return;
        net.dreamvisual.discord.DiscordChat.send(to, this.dcDraft);
        this.dcDraft = "";
        this.dcChat = this.dcChatTo = 0;
        UiSound.play("select");
    }

    private void avatar(GuiGraphics g, net.dreamvisual.discord.DiscordChat.Friend f, int x, int y, int s) {
        net.minecraft.resources.Identifier tex = net.dreamvisual.discord.DiscordChat.avatar(f);
        if (tex != null) {
            g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, tex, x, y, 0, 0, s, s, s, s, s, s);
        } else {
            Px.round(g, x, y, s, s, s / 2, Px.a(DreamUi.accent(), 60));
            String l = f.name().isEmpty() ? "?" : f.name().substring(0, 1).toUpperCase(Locale.ROOT);
            Px.textCenter(g, l, x + s / 2, y + (s - DreamUi.u(13)) / 2, Px.Weight.BOLD, DreamUi.u(13), DreamUi.TEXT);
        }
    }

    /** Words into lines no wider than {@code max}; a word longer than a line is cut. */
    private static List<String> wrap(String text, Px.Weight wt, int px, int max) {
        List<String> out = new ArrayList<>();
        for (String para : text.split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : para.split(" ")) {
                String tryLine = line.isEmpty() ? word : line + " " + word;
                if (Px.textWidth(tryLine, wt, px) <= max) {
                    line.setLength(0);
                    line.append(tryLine);
                    continue;
                }
                if (!line.isEmpty()) out.add(line.toString());
                line.setLength(0);
                String w = word;
                while (Px.textWidth(w, wt, px) > max && w.length() > 1) {
                    int n = w.length();
                    while (n > 1 && Px.textWidth(w.substring(0, n), wt, px) > max) n--;
                    out.add(w.substring(0, n));
                    w = w.substring(n);
                }
                line.append(w);
            }
            out.add(line.toString());
        }
        return out;
    }

    private void emptyNote(GuiGraphics g, int x, int y, int w, String head, String line) {
        Px.textCenter(g, head, x + w / 2, y + DreamUi.u(60), Px.Weight.BOLD, DreamUi.u(20), DreamUi.TEXT);
        Px.textCenter(g, line, x + w / 2, y + DreamUi.u(92), Px.Weight.MEDIUM, DreamUi.u(14), DreamUi.MUTED);
    }

    // ------------------------------------------------------------------ lua

    private void lua(GuiGraphics g, int x, int top, int w, int bottom, float dt) {
        int bh = DreamUi.u(44);
        int gap = DreamUi.u(10);
        int bw = (w - gap * 3) / 4;
        int bx = x;
        DreamUi.primary(g, bx, top, bw, bh, tr("Новый скрипт"), "a.plus", this.hover("lua:new"), true);
        this.hit("lua:new", bx, top, bw, bh, () -> {
            String made = net.dreamvisual.lua.Scripts.create();
            if (made != null) {
                net.minecraft.util.Util.getPlatform().openPath(net.dreamvisual.lua.Scripts.DIR);
                UiSound.play("select");
                net.dreamvisual.hud.Toasts.setting(Lang.tr("Создан") + " " + made, true);
            }
        });
        bx += bw + gap;
        DreamUi.secondary(g, bx, top, bw, bh, tr("Папка"), null, this.hover("lua:folder"), true, false);
        this.hit("lua:folder", bx, top, bw, bh, () -> {
            net.dreamvisual.lua.Scripts.start();
            net.minecraft.util.Util.getPlatform().openPath(net.dreamvisual.lua.Scripts.DIR);
        });
        bx += bw + gap;
        DreamUi.secondary(g, bx, top, bw, bh, tr("Документация"), null, this.hover("lua:docs"), true, false);
        this.hit("lua:docs", bx, top, bw, bh, () -> {
            net.dreamvisual.lua.Scripts.start();
            net.minecraft.util.Util.getPlatform().openPath(net.dreamvisual.lua.Scripts.DOCS);
        });
        bx += bw + gap;
        DreamUi.secondary(g, bx, top, bw, bh, tr("Перезагрузить"), "rotate-ccw", this.hover("lua:reload"), true, false);
        this.hit("lua:reload", bx, top, bw, bh, () -> {
            net.dreamvisual.lua.Scripts.reload();
            UiSound.play("select");
            net.dreamvisual.hud.Toasts.setting(Lang.tr("Скрипты перезагружены"), true);
        });

        int ly = top + bh + DreamUi.u(22);
        List<net.dreamvisual.lua.Script> list = net.dreamvisual.lua.Scripts.list();
        if (list.isEmpty()) {
            this.emptyNote(
                    g, x, ly, w, tr("Скриптов пока нет"), tr("Нажми «Новый скрипт» или положи .lua файлы в папку"));
            return;
        }
        int rh = DreamUi.u(68), rg = DreamUi.u(10);
        float max = Math.max(0, list.size() * (rh + rg) - rg - (bottom - ly));
        this.scrollTo = Mth.clamp(this.scrollTo, 0, max);
        this.scroll = DreamUi.approach(this.scroll, this.scrollTo, dt * 14.0F);
        g.enableScissor(x - DreamUi.u(30), ly - DreamUi.u(4), x + w + DreamUi.u(30), bottom);
        int y = ly - Math.round(this.scroll);
        for (net.dreamvisual.lua.Script s : list) {
            if (y + rh >= ly && y <= bottom) {
                boolean on = net.dreamvisual.lua.Scripts.enabled(s);
                String key = "lua:" + s.name();
                float hv = this.hover(key);
                DreamUi.card(g, x, y, w, rh, DreamUi.u(20), hv, on);
                int pad = DreamUi.u(22);
                Px.text(
                        g,
                        Px.ellipsize(s.name(), Px.Weight.BOLD, DreamUi.u(17), w - DreamUi.u(140)),
                        x + pad,
                        y + DreamUi.u(14),
                        Px.Weight.BOLD,
                        DreamUi.u(17),
                        DreamUi.TEXT);
                String err = s.error();
                String state = err != null ? err : s.running() ? tr("Работает") : tr("Выключен");
                int sc = err != null ? DreamUi.DANGER : s.running() ? DreamUi.GOOD : DreamUi.FAINT;
                Px.text(
                        g,
                        Px.ellipsize(state, Px.Weight.MEDIUM, DreamUi.u(13), w - DreamUi.u(140)),
                        x + pad,
                        y + DreamUi.u(40),
                        Px.Weight.MEDIUM,
                        DreamUi.u(13),
                        sc);
                int swW = DreamUi.u(52), swH = DreamUi.u(30);
                this.switchControl(g, x + w - pad - swW, y + (rh - swH) / 2, swW, swH, on ? 1.0F : 0.0F, hv);
                this.hit(key, x, Math.max(y, ly), w, rh, () -> {
                    net.dreamvisual.lua.Scripts.toggle(s);
                    UiSound.play(net.dreamvisual.lua.Scripts.enabled(s) ? "toggle_on" : "toggle_off");
                });
            }
            y += rh + rg;
        }
        g.disableScissor();
    }

    // ------------------------------------------------------------------ wardrobe

    private int chipRow(GuiGraphics g, int x, int y, String key, String label, boolean on, Runnable run) {
        int fs = DreamUi.u(14), h = DreamUi.u(36);
        int w = Px.textWidth(label, Px.Weight.SEMIBOLD, fs) + DreamUi.u(32);
        float hv = this.hover(key);
        if (on) {
            Px.round(g, x, y, w, h, h / 2, Px.a(DreamUi.accent(), 46));
            Px.outline(g, x, y, w, h, h / 2, Px.a(DreamUi.accent(), 170));
        } else {
            Px.round(g, x, y, w, h, h / 2, Px.a(0xFFFFFF, Math.round(8 + 12 * hv)));
            Px.outline(g, x, y, w, h, h / 2, DreamUi.EDGE);
        }
        Px.text(
                g,
                label,
                x + DreamUi.u(16),
                y + (h - fs) / 2,
                Px.Weight.SEMIBOLD,
                fs,
                on ? DreamUi.accentText() : Px.mix(DreamUi.MUTED, DreamUi.TEXT, hv));
        this.hit(key, x, y, w, h, run);
        return w;
    }

    /** A wardrobe card: glass, lit while worn, the name and a "worn" tag at the foot. */
    private float garment(GuiGraphics g, String key, int x, int y, int w, int h, boolean worn, String name) {
        return this.garment(g, key, x, y, w, h, worn, name, "Надето");
    }

    private float garment(
            GuiGraphics g, String key, int x, int y, int w, int h, boolean worn, String name, String tagText) {
        float hv = this.hover(key);
        float on = this.lit.getOrDefault(key, worn ? 1.0F : 0.0F);
        on = DreamUi.approach(on, worn ? 1.0F : 0.0F, 0.25F);
        this.lit.put(key, on);
        int r = DreamUi.u(20);
        if (on > 0.01F) {
            Px.glow(
                    g,
                    x - DreamUi.u(24),
                    y - DreamUi.u(20),
                    w + DreamUi.u(48),
                    h + DreamUi.u(40),
                    Px.a(DreamUi.accent(), Math.round(50 * on)));
        }
        Px.round(g, x, y, w, h, r, 0xB80C0E19);
        Px.round(g, x, y, w, h, r, Px.a(0xFFFFFF, Math.round(9 + 12 * hv)));
        if (on > 0.01F) Px.round(g, x, y, w, h, r, Px.a(DreamUi.accent(), Math.round(28 * on)));
        Px.outline(g, x, y, w, h, r, Px.mix(DreamUi.EDGE, Px.a(DreamUi.accent(), 180), Math.max(on, hv * 0.4F)));
        int fs = DreamUi.u(15);
        int ty = y + h - DreamUi.u(40);
        if (worn) {
            String tag = tr(tagText);
            int ts = DreamUi.u(11), th = DreamUi.u(22);
            int tw = Px.textWidth(tag, Px.Weight.BOLD, ts) + DreamUi.u(16);
            int tx = x + w - DreamUi.u(14) - tw;
            Px.pill(g, tx, ty + DreamUi.u(2), tw, th, DreamUi.accent(), DreamUi.accent2());
            Px.textCenter(g, tag, tx + tw / 2, ty + DreamUi.u(2) + (th - ts) / 2, Px.Weight.BOLD, ts, 0xFFFFFFFF);
            Px.text(
                    g,
                    Px.ellipsize(name, Px.Weight.SEMIBOLD, fs, w - tw - DreamUi.u(40)),
                    x + DreamUi.u(16),
                    ty + DreamUi.u(4),
                    Px.Weight.SEMIBOLD,
                    fs,
                    DreamUi.TEXT);
        } else {
            Px.text(
                    g,
                    Px.ellipsize(name, Px.Weight.SEMIBOLD, fs, w - DreamUi.u(32)),
                    x + DreamUi.u(16),
                    ty + DreamUi.u(4),
                    Px.Weight.SEMIBOLD,
                    fs,
                    Px.mix(DreamUi.MUTED, DreamUi.TEXT, Math.max(hv, on)));
        }
        return hv;
    }

    /** Wardrobe, Models: the built-in models and the files in the models folder, each turning in its card. */
    private void avatars(GuiGraphics g, int x, int top, int w, int bottom, float dt) {
        net.dreamvisual.cosmetic.Avatars mod = net.dreamvisual.cosmetic.Avatars.get();
        int bh = DreamUi.u(40), gap = DreamUi.u(10);
        int bw = (w - gap * 2) / 3;
        boolean on = mod.enabled();
        DreamUi.secondary(g, x, top, bw, bh, tr("Папка с моделями"), null, this.hover("ava:folder"), true, false);
        this.hit("ava:folder", x, top, bw, bh, () -> {
            try {
                java.nio.file.Files.createDirectories(net.dreamvisual.cosmetic.Avatars.folder());
            } catch (Exception ignored) {
                // opened anyway
            }
            net.minecraft.util.Util.getPlatform().openPath(net.dreamvisual.cosmetic.Avatars.folder());
        });
        DreamUi.secondary(
                g, x + bw + gap, top, bw, bh, tr("Обновить"), "rotate-ccw", this.hover("ava:reload"), true, false);
        this.hit("ava:reload", x + bw + gap, top, bw, bh, () -> {
            net.dreamvisual.cosmetic.Avatars.refresh();
            UiSound.play("select");
        });
        DreamUi.secondary(
                g,
                x + (bw + gap) * 2,
                top,
                bw,
                bh,
                tr(on ? "Снять модель" : "Модель снята"),
                null,
                this.hover("ava:off"),
                on,
                on);
        if (on)
            this.hit("ava:off", x + (bw + gap) * 2, top, bw, bh, () -> {
                mod.setEnabled(false);
                Config.dirty();
            });
        top += bh + DreamUi.u(10);
        Px.text(
                g,
                Px.ellipsize(
                        tr(
                                "Клади .bbmodel из Blockbench или картинки .png/.jpg в папку и нажми «Обновить». Видишь только ты."),
                        Px.Weight.MEDIUM,
                        DreamUi.u(11),
                        w),
                x,
                top,
                Px.Weight.MEDIUM,
                DreamUi.u(11),
                DreamUi.FAINT);
        top += DreamUi.u(24);

        List<net.dreamvisual.cosmetic.Avatars.Entry> list = net.dreamvisual.cosmetic.Avatars.entries();
        int cgap = DreamUi.u(14);
        int minW = DreamUi.u(180);
        int cols = Math.max(1, (w + cgap) / (minW + cgap));
        int cw = (w - (cols - 1) * cgap) / cols;
        int ch = Math.round(cw * 1.35F);
        int rows = (list.size() + cols - 1) / cols;
        float max = Math.max(0, rows * (ch + cgap) - cgap - (bottom - top));
        this.scrollTo = Mth.clamp(this.scrollTo, 0, max);
        this.scroll = DreamUi.approach(this.scroll, this.scrollTo, dt * 14.0F);
        g.enableScissor(x - DreamUi.u(30), top - DreamUi.u(6), x + w + DreamUi.u(30), bottom);
        for (int i = 0; i < list.size(); i++) {
            var e = list.get(i);
            int gx = x + (i % cols) * (cw + cgap);
            int gy = top + (i / cols) * (ch + cgap) - Math.round(this.scroll);
            if (gy + ch < top - DreamUi.u(6) || gy > bottom) continue;
            g.nextStratum();
            String key = "ava:" + e.key();
            boolean worn = on && e.key().equals(mod.file.get());
            float hv = this.garment(g, key, gx, gy, cw, ch, worn, tr(e.title()));
            float walk = this.lit.getOrDefault(key + ":walk", 0.0F);
            walk = DreamUi.approach(walk, hv > 0.5F ? 1.0F : 0.0F, dt * 4.0F);
            this.lit.put(key + ":walk", walk);
            float yaw = (float) (Math.sin(System.currentTimeMillis() / 1600.0 + i) * 30.0);
            boolean drawn = net.dreamvisual.cosmetic.AvatarPreview.draw(
                    g,
                    e.key(),
                    gx + DreamUi.u(10),
                    gy + DreamUi.u(10),
                    cw - DreamUi.u(20),
                    ch - DreamUi.u(60),
                    yaw,
                    walk,
                    top,
                    bottom);
            if (!drawn)
                Px.textCenter(
                        g,
                        tr("Не открылась"),
                        gx + cw / 2,
                        gy + ch / 2 - DreamUi.u(20),
                        Px.Weight.MEDIUM,
                        DreamUi.u(12),
                        DreamUi.FAINT);
            String kind =
                    e.key().startsWith("builtin:") ? tr("Встроенная") : e.picture() ? tr("Картинка") : "Blockbench";
            Px.text(
                    g,
                    kind,
                    gx + DreamUi.u(16),
                    gy + ch - DreamUi.u(56),
                    Px.Weight.MEDIUM,
                    DreamUi.u(10),
                    DreamUi.FAINT);
            int hy = Math.max(gy, top), hh = Math.min(gy + ch, bottom) - hy;
            if (hh > 0)
                this.hit(key, gx, hy, cw, hh, () -> {
                    if (worn) mod.setEnabled(false);
                    else {
                        mod.file.set(e.key());
                        mod.setEnabled(true);
                    }
                    Config.dirty();
                    UiSound.play("select");
                });
        }
        g.disableScissor();
    }

    private void wardrobe(GuiGraphics g, int x, int top, int w, int bottom, float dt) {
        int cx = x;
        for (int i = 0; i < WARD.length; i++) {
            int fi = i;
            int need = Px.textWidth(tr(WARD[i]), Px.Weight.SEMIBOLD, DreamUi.u(14)) + DreamUi.u(32);
            if (cx + need > x + w) {
                cx = x;
                top += DreamUi.u(44);
            }
            cx += this.chipRow(g, cx, top, "ward:" + i, tr(WARD[i]), ward == i, () -> {
                        ward = fi;
                        this.scroll = this.scrollTo = 0;
                    })
                    + DreamUi.u(8);
        }
        top += DreamUi.u(52);
        if (ward == 6) {
            this.gloves(g, x, top, w, bottom, dt);
            return;
        }
        if (ward == 7) {
            this.avatars(g, x, top, w, bottom, dt);
            return;
        }
        int gap = DreamUi.u(14);
        net.dreamvisual.arc.MeleeSlot slot =
                ward == 1 ? net.dreamvisual.arc.MeleeSlot.KNIFE : ward == 2 ? net.dreamvisual.arc.MeleeSlot.BOW : null;
        net.dreamvisual.cosmetic.Wearables master =
                switch (ward) {
                    case 3 -> Modules.HEADWEAR;
                    case 4 -> Modules.BACKPACKS;
                    case 5 -> Modules.WINGS;
                    default -> null;
                };
        int minW = ward == 0 ? DreamUi.u(190) : slot != null ? DreamUi.u(300) : DreamUi.u(220);
        int cols = Math.max(1, (w + gap) / (minW + gap));
        int cw = (w - (cols - 1) * gap) / cols;
        int ch = ward == 0 ? Math.round(cw * 1.45F) : slot != null ? DreamUi.u(230) : cw + DreamUi.u(40);
        int count = ward == 0
                ? net.dreamvisual.arc.Capes.designs().size()
                : slot != null
                        ? net.dreamvisual.arc.MeleeCatalog.of(slot).size()
                        : master.items().size();
        int rows = (count + cols - 1) / cols;
        float max = Math.max(0, rows * (ch + gap) - gap - (bottom - top));
        this.scrollTo = Mth.clamp(this.scrollTo, 0, max);
        this.scroll = DreamUi.approach(this.scroll, this.scrollTo, dt * 14.0F);
        g.enableScissor(x - DreamUi.u(30), top - DreamUi.u(6), x + w + DreamUi.u(30), bottom);
        for (int i = 0; i < count; i++) {
            int gx = x + (i % cols) * (cw + gap);
            int gy = top + (i / cols) * (ch + gap) - Math.round(this.scroll);
            if (gy + ch < top - DreamUi.u(6) || gy > bottom) continue;
            int hy = Math.max(gy, top), hh = Math.min(gy + ch, bottom) - hy;
            g.nextStratum();
            if (ward == 0) {
                String design = net.dreamvisual.arc.Capes.designs().get(i);
                boolean worn = Modules.CAPES.enabled() && Modules.CAPES.design.is(design);
                String key = "cape:" + design;
                this.garment(g, key, gx, gy, cw, ch, worn, Lang.tr(design));
                net.dreamvisual.arc.Capes.Strip strip = net.dreamvisual.arc.Capes.strip(design);
                if (strip != null) {
                    int artH = ch - DreamUi.u(76), artW = Math.round(artH * 10.0F / 16.0F);
                    g.blit(
                            net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,
                            strip.id(),
                            gx + (cw - artW) / 2,
                            gy + DreamUi.u(18),
                            0.0F,
                            (float) (strip.frame() * 256),
                            artW,
                            artH,
                            160,
                            256,
                            160,
                            256 * strip.frames(),
                            Px.a(0xFFFFFF, Math.round(Px.fade * 255)));
                }
                if (hh > 0) {
                    this.hit(key, gx, hy, cw, hh, () -> {
                        if (worn) {
                            Modules.CAPES.setEnabled(false);
                        } else {
                            Modules.CAPES.design.set(design);
                            Modules.CAPES.setEnabled(true);
                        }
                        UiSound.play(worn ? "drain" : "charge");
                        Config.dirty();
                    });
                }
            } else if (slot != null) {
                net.dreamvisual.arc.MeleeDesign skin =
                        net.dreamvisual.arc.MeleeCatalog.of(slot).get(i);
                net.dreamvisual.arc.MeleeSkins owner = net.dreamvisual.arc.MeleeSkins.of(slot);
                boolean worn = owner.enabled() && owner.skin.is(skin.getDisplayName());
                String key = "knife:" + skin.getKey();
                float hv = this.garment(g, key, gx, gy, cw, ch, worn, skin.getDisplayName());
                net.dreamvisual.arc.MeleePreview.draw(
                        g,
                        skin,
                        gx + DreamUi.u(14),
                        gy + DreamUi.u(10),
                        cw - DreamUi.u(28),
                        ch - DreamUi.u(64),
                        hv,
                        top,
                        bottom);
                if (hh > 0) {
                    this.hit(key, gx, hy, cw, hh, () -> {
                        if (worn) {
                            owner.setEnabled(false);
                        } else {
                            owner.skin.set(skin.getDisplayName());
                            owner.setEnabled(true);
                            net.dreamvisual.arc.MeleeAnimator.resetAll();
                            net.dreamvisual.arc.MeleeModels.preload(skin);
                        }
                        UiSound.play(worn ? "drain" : "charge");
                        Config.dirty();
                    });
                }
            } else {
                net.dreamvisual.cosmetic.Wearables.Item it = master.items().get(i);
                boolean worn = master.enabled() && master.design.is(it.name());
                String key = master.id + ":" + it.n();
                float hv = this.garment(g, key, gx, gy, cw, ch, worn, Lang.tr(it.name()));
                int art = ch - DreamUi.u(56);
                boolean live = net.dreamvisual.cosmetic.WearPreview.draw(
                        g, it, gx + DreamUi.u(8), gy + DreamUi.u(8), cw - DreamUi.u(16), art, hv, top, bottom);
                if (!live) {
                    net.minecraft.resources.Identifier icon = net.dreamvisual.cosmetic.Wearables.icon(it);
                    if (net.dreamvisual.render.TexWarm.ready(icon)) {
                        int size = Math.min(cw - DreamUi.u(40), art - DreamUi.u(10));
                        g.blit(
                                net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,
                                icon,
                                gx + (cw - size) / 2,
                                gy + DreamUi.u(12) + (art - size) / 2,
                                0.0F,
                                0.0F,
                                size,
                                size,
                                128,
                                128,
                                128,
                                128,
                                Px.a(0xFFFFFF, Math.round(Px.fade * 255)));
                    }
                }
                if (hh > 0) {
                    this.hit(key, gx, hy, cw, hh, () -> {
                        if (worn) {
                            master.setEnabled(false);
                        } else {
                            master.design.set(it.name());
                            master.setEnabled(true);
                        }
                        UiSound.play(worn ? "drain" : "charge");
                        Config.dirty();
                    });
                }
            }
        }
        g.disableScissor();
    }

    /**
     * The gloves tab: the kinds as chips, then a card for each colourway with the glove drawn in it. A click puts the
     * glove on (and the CS knives with it, since gloves are worn on their first-person arms); a click on the worn one
     * takes it off.
     */
    private void gloves(GuiGraphics g, int x, int top, int w, int bottom, float dt) {
        net.dreamvisual.arc.MeleeSkins knives = Modules.KNIVES;
        String[] kinds = net.dreamvisual.arc.Gloves.kinds();
        int cx = x;
        for (int k = 1; k < kinds.length; k++) {
            int fk = k;
            int need = Px.textWidth(tr(kinds[k]), Px.Weight.SEMIBOLD, DreamUi.u(14)) + DreamUi.u(32);
            if (cx + need > x + w) {
                cx = x;
                top += DreamUi.u(44);
            }
            cx += this.chipRow(g, cx, top, "gkind:" + k, tr(kinds[k]), gloveKind == k, () -> {
                        gloveKind = fk;
                        this.scroll = this.scrollTo = 0;
                    })
                    + DreamUi.u(8);
        }
        top += DreamUi.u(52);
        int gap = DreamUi.u(14);
        int minW = DreamUi.u(200);
        int cols = Math.max(1, (w + gap) / (minW + gap));
        int cw = (w - (cols - 1) * gap) / cols;
        int ch = cw + DreamUi.u(30);
        int count = net.dreamvisual.arc.Gloves.colourwayCount();
        int rows = (count + cols - 1) / cols;
        float max = Math.max(0, rows * (ch + gap) - gap - (bottom - top));
        this.scrollTo = Mth.clamp(this.scrollTo, 0, max);
        this.scroll = DreamUi.approach(this.scroll, this.scrollTo, dt * 14.0F);
        g.enableScissor(x - DreamUi.u(30), top - DreamUi.u(6), x + w + DreamUi.u(30), bottom);
        for (int i = 0; i < count; i++) {
            int gx = x + (i % cols) * (cw + gap);
            int gy = top + (i / cols) * (ch + gap) - Math.round(this.scroll);
            if (gy + ch < top - DreamUi.u(6) || gy > bottom) continue;
            int hy = Math.max(gy, top), hh = Math.min(gy + ch, bottom) - hy;
            g.nextStratum();
            int fi = i;
            boolean worn = knives.enabled() && knives.gloves.index() == gloveKind && knives.gloveColour.index() == i;
            String key = "glove:" + gloveKind + ":" + i;
            float hv = this.garment(g, key, gx, gy, cw, ch, worn, tr(net.dreamvisual.arc.Gloves.colourwayName(i)));
            int art = ch - DreamUi.u(60);
            net.dreamvisual.arc.Gloves.icon(
                    g,
                    gloveKind,
                    i,
                    gx + cw / 2,
                    gy + DreamUi.u(12) + art / 2,
                    Math.min(cw, art) * 0.42F * (1.0F + 0.04F * hv));
            if (hh > 0) {
                this.hit(key, gx, hy, cw, hh, () -> {
                    if (worn) {
                        knives.gloves.set(net.dreamvisual.arc.Gloves.NONE);
                    } else {
                        knives.gloves.set(kinds[gloveKind]);
                        knives.gloveColour.set(net.dreamvisual.arc.Gloves.colourwayName(fi));
                        if (!knives.enabled()) knives.setEnabled(true);
                    }
                    UiSound.play(worn ? "drain" : "charge");
                    Config.dirty();
                });
            }
        }
        g.disableScissor();
    }

    // ------------------------------------------------------------------ themes

    private void themes(GuiGraphics g, int x, int top, int w, int bottom, float dt) {
        // the accent and the animations on top
        Px.text(g, tr("Акцент"), x, top + DreamUi.u(8), Px.Weight.SEMIBOLD, DreamUi.u(16), DreamUi.TEXT);
        int ss = DreamUi.u(30), sx = x + DreamUi.u(90), sy = top + DreamUi.u(2);
        boolean own = net.dreamvisual.core.Theme.customA != 0;
        net.dreamvisual.core.Theme.Palette base = net.dreamvisual.core.Theme.base();
        Px.pill(g, sx, sy, ss, ss, base.a() | 0xFF000000, base.b() | 0xFF000000);
        if (!own) Px.ring(g, sx + ss / 2, sy + ss / 2, ss / 2 + DreamUi.u(4), 0xFFFFFFFF);
        this.hit("accent:palette", sx, sy, ss, ss, () -> {
            net.dreamvisual.core.Theme.setAccent(0, 0, true);
            Config.dirty();
        });
        sx += ss + DreamUi.u(16);
        int[] pal = Setting.Colour.PALETTE;
        for (int i = 0; i < pal.length; i++) {
            int col = pal[i] | 0xFF000000;
            String k = "accent:" + i;
            float hv = this.hover(k);
            Px.round(g, sx, sy, ss, ss, ss / 2, col);
            boolean sel = own && (net.dreamvisual.core.Theme.customA | 0xFF000000) == col;
            if (sel) {
                Px.ring(g, sx + ss / 2, sy + ss / 2, ss / 2 + DreamUi.u(4), 0xFFFFFFFF);
            } else if (hv > 0.01F) {
                Px.ring(g, sx + ss / 2, sy + ss / 2, ss / 2 + DreamUi.u(4), Px.a(0xFFFFFF, Math.round(120 * hv)));
            }
            this.hit(k, sx, sy, ss, ss, () -> {
                net.dreamvisual.core.Theme.setAccent(col, Px.mix(col, 0xFFFFFFFF, 0.38F), true);
                Config.dirty();
            });
            sx += ss + DreamUi.u(10);
        }
        // the animations switch on its own line under the accents, so the page fits the Click GUI's narrow window
        top += DreamUi.u(46);
        float ahv = this.hover("theme:anim");
        int swW = DreamUi.u(46), swH = DreamUi.u(26);
        Px.text(g, tr("Анимации"), x, top + DreamUi.u(4), Px.Weight.SEMIBOLD, DreamUi.u(16), DreamUi.TEXT);
        int ax = x + Px.textWidth(tr("Анимации"), Px.Weight.SEMIBOLD, DreamUi.u(16)) + DreamUi.u(16);
        this.switchControl(g, ax, top, swW, swH, net.dreamvisual.core.Theme.animations ? 1.0F : 0.0F, ahv);
        this.hit("theme:anim", x, top - DreamUi.u(4), ax + swW - x, DreamUi.u(34), () -> {
            net.dreamvisual.core.Theme.animations = !net.dreamvisual.core.Theme.animations;
            Modules.PREFS.animations.set(net.dreamvisual.core.Theme.animations);
            Config.dirty();
        });
        top += DreamUi.u(48);

        net.dreamvisual.core.Theme.Palette[] all = net.dreamvisual.core.Theme.PALETTES;
        int gap = DreamUi.u(14);
        int cols = Math.max(1, (w + gap) / (DreamUi.u(280) + gap));
        int cw = (w - (cols - 1) * gap) / cols, ch = DreamUi.u(150);
        int rows = (all.length + cols - 1) / cols;
        float max = Math.max(0, rows * (ch + gap) - gap - (bottom - top));
        this.scrollTo = Mth.clamp(this.scrollTo, 0, max);
        this.scroll = DreamUi.approach(this.scroll, this.scrollTo, dt * 14.0F);
        g.enableScissor(x - DreamUi.u(30), top - DreamUi.u(6), x + w + DreamUi.u(30), bottom);
        for (int i = 0; i < all.length; i++) {
            net.dreamvisual.core.Theme.Palette p = all[i];
            int gx = x + (i % cols) * (cw + gap);
            int gy = top + (i / cols) * (ch + gap) - Math.round(this.scroll);
            if (gy + ch < top - DreamUi.u(6) || gy > bottom) continue;
            boolean sel = net.dreamvisual.core.Theme.palette == i && !Modules.THEMES.custom.get();
            String key = "palette:" + i;
            this.garment(g, key, gx, gy, cw, ch, sel, Lang.tr(p.name()), "Выбрана");
            // a small mock of the theme: its panel, side bar, a card and the accent
            int mx = gx + DreamUi.u(14), my = gy + DreamUi.u(14), mw = cw - DreamUi.u(28), mh = ch - DreamUi.u(66);
            int r = DreamUi.u(12);
            Px.round(g, mx, my, mw, mh, r, p.bg() | 0xFF000000);
            Px.round(g, mx, my, mw / 4 + r, mh, r, p.side() | 0xFF000000);
            Px.rect(g, mx + mw / 4, my, r, mh, p.bg() | 0xFF000000);
            Px.round(
                    g,
                    mx + mw / 4 + DreamUi.u(12),
                    my + DreamUi.u(12),
                    mw * 3 / 4 - DreamUi.u(24),
                    mh - DreamUi.u(24),
                    DreamUi.u(8),
                    p.card() | 0xFF000000);
            Px.pill(
                    g,
                    mx + DreamUi.u(8),
                    my + DreamUi.u(12),
                    mw / 4 - DreamUi.u(8),
                    DreamUi.u(12),
                    p.a() | 0xFF000000,
                    p.b() | 0xFF000000);
            Px.round(
                    g,
                    mx + mw / 4 + DreamUi.u(24),
                    my + DreamUi.u(24),
                    mw / 3,
                    DreamUi.u(8),
                    DreamUi.u(4),
                    p.text() | 0xFF000000);
            Px.round(
                    g,
                    mx + mw / 4 + DreamUi.u(24),
                    my + DreamUi.u(40),
                    mw / 4,
                    DreamUi.u(6),
                    DreamUi.u(3),
                    p.muted() | 0xFF000000);
            Px.pill(
                    g,
                    mx + mw - DreamUi.u(58),
                    my + mh - DreamUi.u(30),
                    DreamUi.u(34),
                    DreamUi.u(16),
                    p.a() | 0xFF000000,
                    p.b() | 0xFF000000);
            int hy = Math.max(gy, top), hh = Math.min(gy + ch, bottom) - hy;
            int fi = i;
            if (hh > 0) {
                this.hit(key, gx, hy, cw, hh, () -> {
                    net.dreamvisual.core.Theme.fadeFrom(net.dreamvisual.core.Theme.p());
                    Modules.THEMES.custom.set(false);
                    net.dreamvisual.core.Theme.setPalette(fi);
                    Config.dirty();
                    UiSound.play("select");
                });
            }
        }
        g.disableScissor();
    }

    private void searchBox(GuiGraphics g, int right, int y) {
        int sw = DreamUi.u(250), sh = DreamUi.u(44), x = right - sw;
        float hv = this.hover("search");
        boolean on = this.searchFocused;
        Px.round(g, x, y, sw, sh, sh / 2, Px.a(0xFFFFFF, Math.round(12 + 10 * hv)));
        Px.outline(g, x, y, sw, sh, sh / 2, on ? Px.a(DreamUi.accent(), 200) : Px.mix(DreamUi.EDGE, 0x40FFFFFF, hv));
        int is = DreamUi.u(17);
        Px.icon(g, "a.search", x + DreamUi.u(16), y + (sh - is) / 2, is, on ? DreamUi.accentText() : DreamUi.MUTED);
        int fs = DreamUi.u(15);
        String text = this.search.isEmpty() && !on ? tr("Поиск модулей") : this.search;
        int col = this.search.isEmpty() && !on ? DreamUi.FAINT : DreamUi.TEXT;
        int tx = x + DreamUi.u(44);
        Px.text(
                g,
                Px.ellipsize(text, Px.Weight.MEDIUM, fs, sw - DreamUi.u(110)),
                tx,
                y + (sh - fs) / 2,
                Px.Weight.MEDIUM,
                fs,
                col);
        if (on && (System.currentTimeMillis() / 500) % 2 == 0) {
            int cx = tx + Px.textWidth(this.search, Px.Weight.MEDIUM, fs) + DreamUi.u(2);
            Px.rect(g, cx, y + DreamUi.u(12), Math.max(1, DreamUi.u(2)), sh - DreamUi.u(24), DreamUi.accentText());
        }
        if (!on && this.search.isEmpty()) {
            Px.textRight(
                    g,
                    "Ctrl F",
                    x + sw - DreamUi.u(18),
                    y + (sh - DreamUi.u(12)) / 2,
                    Px.Weight.SEMIBOLD,
                    DreamUi.u(12),
                    DreamUi.FAINT);
        }
        this.hit("search", x, y, sw, sh, () -> {
            this.searchFocused = true;
            this.editing = null;
        });
    }

    private int filterWidth(Category c) {
        String label = c == null ? tr("Все") : Lang.tr(c.title);
        int is = c == null ? 0 : DreamUi.u(15);
        return Px.textWidth(label, Px.Weight.SEMIBOLD, DreamUi.u(14))
                + DreamUi.u(32)
                + (is > 0 ? is + DreamUi.u(8) : 0);
    }

    private int filterChip(GuiGraphics g, int x, int y, Category c) {
        String label = c == null ? tr("Все") : Lang.tr(c.title);
        int fs = DreamUi.u(14), h = DreamUi.u(36);
        int is = c == null ? 0 : DreamUi.u(15);
        int w = Px.textWidth(label, Px.Weight.SEMIBOLD, fs) + DreamUi.u(32) + (is > 0 ? is + DreamUi.u(8) : 0);
        boolean on = filter == c;
        String key = "filter:" + (c == null ? "all" : c.name());
        float hv = this.hover(key);
        if (on) {
            Px.round(g, x, y, w, h, h / 2, Px.a(DreamUi.accent(), 46));
            Px.outline(g, x, y, w, h, h / 2, Px.a(DreamUi.accent(), 170));
        } else {
            Px.round(g, x, y, w, h, h / 2, Px.a(0xFFFFFF, Math.round(8 + 12 * hv)));
            Px.outline(g, x, y, w, h, h / 2, DreamUi.EDGE);
        }
        int col = on ? DreamUi.accentText() : Px.mix(DreamUi.MUTED, DreamUi.TEXT, hv);
        int tx = x + DreamUi.u(16);
        if (is > 0) {
            Px.icon(g, icon(c.icon), tx, y + (h - is) / 2, is, col);
            tx += is + DreamUi.u(8);
        }
        Px.text(g, label, tx, y + (h - fs) / 2, Px.Weight.SEMIBOLD, fs, col);
        this.hit(key, x, y, w, h, () -> {
            filter = c;
            this.scroll = this.scrollTo = 0;
        });
        return w;
    }

    private void grid(GuiGraphics g, int x, int top, int w, int bottom, float dt) {
        List<Module> list = this.modules();
        int gap = DreamUi.u(14);
        int cols = Math.max(1, (w + gap) / (DreamUi.u(320) + gap));
        int cardW = (w - (cols - 1) * gap) / cols, cardH = DreamUi.u(128);
        int rows = (list.size() + cols - 1) / cols;
        float max = Math.max(0, rows * (cardH + gap) - gap - (bottom - top));
        this.scrollTo = Mth.clamp(this.scrollTo, 0, max);
        this.scroll = DreamUi.approach(this.scroll, this.scrollTo, dt * 14.0F);
        if (list.isEmpty()) {
            Px.textCenter(
                    g,
                    tr("Ничего не найдено"),
                    x + w / 2,
                    top + DreamUi.u(80),
                    Px.Weight.SEMIBOLD,
                    DreamUi.u(22),
                    DreamUi.MUTED);
            return;
        }
        g.enableScissor(x - DreamUi.u(30), top - DreamUi.u(6), x + w + DreamUi.u(30), bottom);
        for (int i = 0; i < list.size(); i++) {
            int cx = x + (i % cols) * (cardW + gap);
            int cy = top + (i / cols) * (cardH + gap) - Math.round(this.scroll);
            if (cy + cardH < top - DreamUi.u(6) || cy > bottom) continue;
            float app = DreamUi.ease(this.opened * 2.0F - Math.min(i, 12) * 0.06F);
            this.card(
                    g, list.get(i), cx, cy + Math.round((1 - app) * DreamUi.u(16)), cardW, cardH, app, top, bottom, dt);
        }
        g.disableScissor();
        if (this.scroll > 1)
            Px.vgrad(g, x - DreamUi.u(30), top - DreamUi.u(6), w + DreamUi.u(60), DreamUi.u(24), 0x55000000, 0);
    }

    private void card(
            GuiGraphics g, Module m, int x, int y, int w, int h, float app, int clipTop, int clipBottom, float dt) {
        String key = "mod:" + m.id;
        float hv = this.hover(key);
        float on = this.lit.getOrDefault(m.id, m.enabled() ? 1.0F : 0.0F);
        on = DreamUi.approach(on, m.enabled() ? 1.0F : 0.0F, dt * 12.0F);
        this.lit.put(m.id, on);
        boolean sel = this.open == m;
        float k = Px.fade;
        Px.fade = k * app;
        int r = DreamUi.u(20);
        if (on > 0.01F)
            Px.glow(
                    g,
                    x - DreamUi.u(24),
                    y - DreamUi.u(20),
                    w + DreamUi.u(48),
                    h + DreamUi.u(40),
                    Px.a(DreamUi.accent(), Math.round(46 * on)));
        Px.round(g, x, y, w, h, r, 0xB80C0E19);
        Px.round(g, x, y, w, h, r, Px.a(0xFFFFFF, Math.round(9 + 10 * hv)));
        if (on > 0.01F) Px.round(g, x, y, w, h, r, Px.a(DreamUi.accent(), Math.round(30 * on)));
        int edge = Px.mix(DreamUi.EDGE, Px.a(DreamUi.accent(), 170), Math.max(on * 0.85F, sel ? 1.0F : hv * 0.4F));
        Px.outline(g, x, y, w, h, r, edge);
        // a lit module gets the accent bar on its left edge
        if (on > 0.01F) {
            int bh = Math.round((h - DreamUi.u(40)) * on);
            Px.round(g, x + DreamUi.u(1), y + (h - bh) / 2, DreamUi.u(4), bh, DreamUi.u(2), DreamUi.accent());
        }

        int pad = DreamUi.u(20);
        int sw = DreamUi.u(46), sh = DreamUi.u(26);
        this.switchControl(g, x + w - pad - sw, y + pad - DreamUi.u(2), sw, sh, on, hv);
        int ts = DreamUi.u(19);
        Px.text(
                g,
                Px.ellipsize(m.title(), Px.Weight.SEMIBOLD, ts, w - pad * 2 - sw - DreamUi.u(10)),
                x + pad,
                y + pad,
                Px.Weight.SEMIBOLD,
                ts,
                DreamUi.TEXT);
        List<String> lines = wrap(Lang.tr(m.description), Px.Weight.MEDIUM, DreamUi.u(13), w - pad * 2, 2);
        for (int i = 0; i < lines.size(); i++) {
            Px.text(
                    g,
                    lines.get(i),
                    x + pad,
                    y + pad + DreamUi.u(32) + i * DreamUi.u(19),
                    Px.Weight.MEDIUM,
                    DreamUi.u(13),
                    DreamUi.MUTED);
        }

        // foot: category, bind, settings
        int fy = y + h - DreamUi.u(36);
        int fs = DreamUi.u(12);
        int is = DreamUi.u(13);
        Px.icon(g, icon(m.category.icon), x + pad, fy + DreamUi.u(4), is, DreamUi.FAINT);
        Px.text(
                g,
                Lang.tr(m.category.title),
                x + pad + is + DreamUi.u(6),
                fy + DreamUi.u(4),
                Px.Weight.SEMIBOLD,
                fs,
                DreamUi.FAINT);
        int rx = x + w - pad;
        int n = visible(m).size();
        int gw = DreamUi.u(54), gh = DreamUi.u(26);
        int gx = rx - gw;
        float gh2 = this.hover(key + ":gear");
        Px.round(
                g,
                gx,
                fy - DreamUi.u(2),
                gw,
                gh,
                gh / 2,
                Px.a(sel ? DreamUi.accent() : 0xFFFFFF, sel ? 60 : Math.round(12 + 22 * gh2)));
        Px.icon(
                g,
                "a.settings-s",
                gx + DreamUi.u(10),
                fy - DreamUi.u(2) + (gh - is) / 2,
                is,
                sel ? 0xFFFFFFFF : Px.mix(DreamUi.MUTED, DreamUi.TEXT, gh2));
        Px.text(
                g,
                String.valueOf(n),
                gx + DreamUi.u(30),
                fy - DreamUi.u(2) + (gh - fs) / 2,
                Px.Weight.SEMIBOLD,
                fs,
                sel ? 0xFFFFFFFF : Px.mix(DreamUi.MUTED, DreamUi.TEXT, gh2));
        if (m.bind >= 0) {
            String kb = Keys.label(m.bind);
            int kw = Math.max(gh, Px.textWidth(kb, Px.Weight.BOLD, fs) + DreamUi.u(16));
            int kx = gx - kw - DreamUi.u(8);
            Px.round(g, kx, fy - DreamUi.u(2), kw, gh, DreamUi.u(8), 0x16FFFFFF);
            Px.outline(g, kx, fy - DreamUi.u(2), kw, gh, DreamUi.u(8), DreamUi.EDGE);
            Px.textCenter(g, kb, kx + kw / 2, fy - DreamUi.u(2) + (gh - fs) / 2, Px.Weight.BOLD, fs, DreamUi.TEXT);
        }
        Px.fade = k;

        int hy = Math.max(y, clipTop), hh = Math.min(y + h, clipBottom) - hy;
        if (hh > 0) {
            this.hit(key, x, hy, w, hh, () -> this.toggle(m));
            if (fy - DreamUi.u(2) >= hy && fy + gh <= hy + hh)
                this.hit(key + ":gear", gx, fy - DreamUi.u(2), gw, gh, () -> this.openDrawer(m));
            this.cards.add(new Card(m, x, hy, w, hh));
        }
    }

    /** A pill switch: the knob slides, the track fills with the accent gradient. */
    private void switchControl(GuiGraphics g, int x, int y, int w, int h, float on, float hv) {
        Px.round(g, x, y, w, h, h / 2, Px.mix(0xFF1E2234, 0xFF283048, hv));
        if (on > 0.01F) {
            int a = Math.round(255 * on);
            Px.pill(g, x, y, w, h, Px.a(DreamUi.accent(), a), Px.a(DreamUi.accent2(), a));
        }
        int m = DreamUi.u(3), ks = h - m * 2;
        int kx = x + m + Math.round((w - m * 2 - ks) * on);
        Px.round(g, kx, y + m, ks, ks, ks / 2, Px.mix(0xFF9AA1BE, 0xFFFFFFFF, on));
    }

    // ------------------------------------------------------------------ the drawer

    private void drawer(GuiGraphics g, Module m, int x, int y, int w, int h, float dt) {
        this.drawerX = x;
        this.drawerY = y;
        this.drawerW = w;
        this.drawerH = h;
        int r = DreamUi.u(26);
        Px.glow(
                g,
                x - DreamUi.u(40),
                y - DreamUi.u(40),
                w + DreamUi.u(80),
                h + DreamUi.u(80),
                Px.a(DreamUi.accent(), 40));
        Px.shadow(g, x, y + DreamUi.u(10), w, h, DreamUi.u(40), 0x90000000);
        Px.round(g, x, y, w, h, Math.min(r, DreamUi.u(12)), 0xF80E0F13);
        Px.outline(g, x, y, w, h, r, 0x22FFFFFF);
        Px.hgrad(
                g,
                x + r,
                y,
                (w - 2 * r) / 2,
                Math.max(1, DreamUi.u(2)),
                Px.a(DreamUi.accent(), 0),
                Px.a(DreamUi.accent(), 220));
        Px.hgrad(
                g,
                x + w / 2,
                y,
                (w - 2 * r) / 2,
                Math.max(1, DreamUi.u(2)),
                Px.a(DreamUi.accent2(), 220),
                Px.a(DreamUi.accent2(), 0));

        int pad = DreamUi.u(26);
        int cy = y + pad;
        // head
        int closeS = DreamUi.u(34);
        if (!this.docked) {
            float ch = this.hover("drawer:close");
            Px.round(g, x + w - pad - closeS, cy, closeS, closeS, closeS / 2, Px.a(0xFFFFFF, Math.round(10 + 20 * ch)));
            Px.icon(
                    g,
                    "a.x",
                    x + w - pad - closeS + DreamUi.u(9),
                    cy + DreamUi.u(9),
                    DreamUi.u(16),
                    Px.mix(DreamUi.MUTED, DreamUi.TEXT, ch));
            this.hit("drawer:close", x + w - pad - closeS, cy, closeS, closeS, () -> this.open = null);
        }
        Px.text(
                g,
                Px.ellipsize(m.title(), Px.Weight.BOLD, DreamUi.u(26), w - pad * 2 - closeS - DreamUi.u(10)),
                x + pad,
                cy,
                Px.Weight.BOLD,
                DreamUi.u(26),
                DreamUi.TEXT);
        cy += DreamUi.u(40);
        // docked under the studio stage the panel is short: one line of description and slimmer buttons
        List<String> desc =
                wrap(Lang.tr(m.description), Px.Weight.MEDIUM, DreamUi.u(14), w - pad * 2, this.docked ? 1 : 3);
        for (String line : desc) {
            Px.text(g, line, x + pad, cy, Px.Weight.MEDIUM, DreamUi.u(14), DreamUi.MUTED);
            cy += DreamUi.u(20);
        }
        cy += DreamUi.u(12);
        // on/off, bind, reset
        int bh = DreamUi.u(this.docked ? 34 : 42);
        int half = (w - pad * 2 - DreamUi.u(10)) / 2;
        boolean on = m.enabled();
        if (on) DreamUi.primary(g, x + pad, cy, half, bh, tr("Включён"), "a.check", this.hover("drawer:toggle"), true);
        else
            DreamUi.secondary(
                    g, x + pad, cy, half, bh, tr("Выключен"), "a.power", this.hover("drawer:toggle"), true, false);
        this.hit("drawer:toggle", x + pad, cy, half, bh, () -> this.toggle(m));
        boolean waiting = this.capture == m;
        String bindText = waiting ? tr("Нажми клавишу…") : tr("Клавиша") + ": " + Keys.label(m.bind);
        DreamUi.secondary(
                g,
                x + pad + half + DreamUi.u(10),
                cy,
                half,
                bh,
                bindText,
                null,
                waiting ? 1.0F : this.hover("drawer:bind"),
                true,
                false);
        this.hit(
                "drawer:bind",
                x + pad + half + DreamUi.u(10),
                cy,
                half,
                bh,
                () -> this.capture = this.capture == m ? null : m);
        cy += bh + DreamUi.u(18);
        Px.rect(g, x + pad, cy, w - pad * 2, 1, 0x14FFFFFF);
        cy += DreamUi.u(10);

        // settings
        List<Setting<?>> list = visible(m);
        int listTop = cy, listBottom = y + h - DreamUi.u(70);
        int rw = w - pad * 2;
        int total = 0;
        for (Setting<?> s : list) total += this.rowHeight(s, rw) + DreamUi.u(6);
        float max = Math.max(0, total - (listBottom - listTop));
        this.dScrollTo = Mth.clamp(this.dScrollTo, 0, max);
        this.dScroll = DreamUi.approach(this.dScroll, this.dScrollTo, dt * 14.0F);
        if (list.isEmpty()) {
            Px.text(
                    g,
                    tr("У этого модуля нет настроек"),
                    x + pad,
                    listTop + DreamUi.u(14),
                    Px.Weight.MEDIUM,
                    DreamUi.u(15),
                    DreamUi.FAINT);
        }
        g.enableScissor(x, listTop, x + w, listBottom);
        int ry = listTop - Math.round(this.dScroll);
        for (Setting<?> s : list) {
            int rh = this.rowHeight(s, rw);
            if (ry + rh >= listTop && ry <= listBottom) this.row(g, m, s, x + pad, ry, rw, rh, listTop, listBottom);
            ry += rh + DreamUi.u(6);
        }
        g.disableScissor();
        if (this.dScroll > 1) Px.vgrad(g, x + 1, listTop, w - 2, DreamUi.u(22), 0x66000000, 0);

        // foot: reset
        int fy = y + h - DreamUi.u(58);
        int rw2 = DreamUi.u(200);
        DreamUi.secondary(
                g,
                x + pad,
                fy,
                rw2,
                DreamUi.u(38),
                tr("Сбросить"),
                "rotate-ccw",
                this.hover("drawer:reset"),
                m.modified(),
                true);
        this.hit("drawer:reset", x + pad, fy, rw2, DreamUi.u(38), () -> {
            m.resetSettings();
            Config.dirty();
            UiSound.play("reset");
        });
    }

    private int rowHeight(Setting<?> s, int w) {
        if (s instanceof Setting.Num) return DreamUi.u(66);
        if (s instanceof Setting.Mode md) return DreamUi.u(34) + this.chipLines(md, w) * DreamUi.u(42);
        if (s instanceof Setting.Colour) return DreamUi.u(74);
        if (s instanceof Setting.Text) return DreamUi.u(78);
        if (s instanceof Setting.Items it) return DreamUi.u(34) + this.itemLines(it, w) * DreamUi.u(42);
        if (s instanceof Setting.Action || s instanceof Setting.Blocks) return DreamUi.u(56);
        return DreamUi.u(48);
    }

    private int chipLines(Setting.Mode md, int w) {
        int lines = 1, x = 0;
        for (String o : md.modes) {
            int cw = Px.textWidth(Lang.tr(o), Px.Weight.SEMIBOLD, DreamUi.u(13)) + DreamUi.u(28);
            if (x > 0 && x + cw > w) {
                lines++;
                x = 0;
            }
            x += cw + DreamUi.u(8);
        }
        return lines;
    }

    private int itemLines(Setting.Items it, int w) {
        int lines = 1, x = 0;
        for (Setting.Items.Entry e : it.entries) {
            int cw = Px.textWidth(Lang.tr(e.name()), Px.Weight.SEMIBOLD, DreamUi.u(13)) + DreamUi.u(28);
            if (x > 0 && x + cw > w) {
                lines++;
                x = 0;
            }
            x += cw + DreamUi.u(8);
        }
        return lines;
    }

    private void row(GuiGraphics g, Module m, Setting<?> s, int x, int y, int w, int h, int clipTop, int clipBottom) {
        String key = "set:" + m.id + ":" + s.key;
        String name = Lang.tr(s.name);
        int ls = DreamUi.u(15);
        boolean clickable = y >= clipTop - DreamUi.u(4) && y + h <= clipBottom + DreamUi.u(4);
        if (s instanceof Setting.Bool b) {
            float hv = this.hover(key);
            Px.text(
                    g,
                    Px.ellipsize(name, Px.Weight.MEDIUM, ls, w - DreamUi.u(70)),
                    x,
                    y + (h - ls) / 2,
                    Px.Weight.MEDIUM,
                    ls,
                    DreamUi.TEXT);
            float on = this.lit.getOrDefault(key, b.get() ? 1.0F : 0.0F);
            on = DreamUi.approach(on, b.get() ? 1.0F : 0.0F, 0.25F);
            this.lit.put(key, on);
            this.switchControl(
                    g, x + w - DreamUi.u(46), y + (h - DreamUi.u(26)) / 2, DreamUi.u(46), DreamUi.u(26), on, hv);
            if (clickable)
                this.hit(key, x, y, w, h, () -> {
                    b.set(!b.get());
                    UiSound.play(b.get() ? "toggle_on" : "toggle_off");
                    Config.dirty();
                });
        } else if (s instanceof Setting.Num n) {
            Px.text(
                    g,
                    Px.ellipsize(name, Px.Weight.MEDIUM, ls, w - DreamUi.u(100)),
                    x,
                    y + DreamUi.u(8),
                    Px.Weight.MEDIUM,
                    ls,
                    DreamUi.TEXT);
            Px.textRight(g, n.text(), x + w, y + DreamUi.u(8), Px.Weight.SEMIBOLD, ls, DreamUi.accentText());
            int ty = y + DreamUi.u(42), th = DreamUi.u(6);
            Px.round(g, x, ty, w, th, th / 2, 0x1FFFFFFF);
            float f = (float) Mth.clamp(n.fraction(), 0.0, 1.0);
            int fw = Math.max(th, Math.round(w * f));
            Px.pill(g, x, ty, fw, th, DreamUi.accent(), DreamUi.accent2());
            int ks = DreamUi.u(18);
            boolean active = this.dragging == n;
            float hv = active ? 1.0F : this.hover(key);
            Px.glow(
                    g,
                    x + fw - ks * 2,
                    ty - ks * 2 + th / 2,
                    ks * 4,
                    ks * 4,
                    Px.a(DreamUi.accent(), Math.round(60 + 80 * hv)));
            Px.round(g, x + fw - ks / 2, ty + th / 2 - ks / 2, ks, ks, ks / 2, 0xFFFFFFFF);
            if (clickable) {
                this.hit(key, x - DreamUi.u(6), ty - DreamUi.u(14), w + DreamUi.u(12), th + DreamUi.u(28), () -> {});
                this.sliders.add(new Slider(n, x, ty - DreamUi.u(14), w, th + DreamUi.u(28)));
            }
        } else if (s instanceof Setting.Mode md) {
            Px.text(g, name, x, y + DreamUi.u(4), Px.Weight.MEDIUM, ls, DreamUi.TEXT);
            int cx = x, cy = y + DreamUi.u(30), chh = DreamUi.u(34), fs = DreamUi.u(13);
            for (String o : md.modes) {
                String label = Lang.tr(o);
                int cw = Px.textWidth(label, Px.Weight.SEMIBOLD, fs) + DreamUi.u(28);
                if (cx > x && cx + cw > x + w) {
                    cx = x;
                    cy += DreamUi.u(42);
                }
                boolean sel = md.is(o);
                String ck = key + ":" + o;
                float hv = this.hover(ck);
                if (sel) Px.pill(g, cx, cy, cw, chh, DreamUi.accent(), DreamUi.accent2());
                else {
                    Px.round(g, cx, cy, cw, chh, chh / 2, Px.a(0xFFFFFF, Math.round(10 + 14 * hv)));
                    Px.outline(g, cx, cy, cw, chh, chh / 2, DreamUi.EDGE);
                }
                Px.textCenter(
                        g,
                        label,
                        cx + cw / 2,
                        cy + (chh - fs) / 2,
                        Px.Weight.SEMIBOLD,
                        fs,
                        sel ? 0xFFFFFFFF : Px.mix(DreamUi.MUTED, DreamUi.TEXT, hv));
                // each chip on its own: a long list of styles is taller than the panel, so the row as a whole
                // is never fully in view, but every chip that is can be clicked
                if (cy >= clipTop - DreamUi.u(4) && cy + chh <= clipBottom + DreamUi.u(4))
                    this.hit(ck, cx, cy, cw, chh, () -> {
                        md.set(o);
                        Config.dirty();
                    });
                cx += cw + DreamUi.u(8);
            }
        } else if (s instanceof Setting.Colour c) {
            Px.text(g, name, x, y + DreamUi.u(4), Px.Weight.MEDIUM, ls, DreamUi.TEXT);
            int ss = DreamUi.u(28), gap = DreamUi.u(9), sy = y + DreamUi.u(34);
            int sx = x;
            // the theme swatch: follows the theme's accent
            String tk = key + ":theme";
            float thv = this.hover(tk);
            Px.pill(g, sx, sy, ss, ss, DreamUi.accent(), DreamUi.accent2());
            if (c.followsTheme()) Px.ring(g, sx + ss / 2, sy + ss / 2, ss / 2 + DreamUi.u(4), 0xFFFFFFFF);
            else if (thv > 0.01F)
                Px.ring(g, sx + ss / 2, sy + ss / 2, ss / 2 + DreamUi.u(4), Px.a(0xFFFFFF, Math.round(120 * thv)));
            if (clickable)
                this.hit(tk, sx, sy, ss, ss, () -> {
                    c.setTheme(true);
                    Config.dirty();
                });
            sx += ss + gap + DreamUi.u(6);
            int[] pal = Setting.Colour.PALETTE;
            for (int i = 0; i < pal.length && sx + ss <= x + w; i++) {
                int col = pal[i];
                String pk = key + ":" + i;
                float hv = this.hover(pk);
                Px.round(g, sx, sy, ss, ss, ss / 2, col);
                boolean sel = !c.followsTheme() && (c.get() | 0xFF000000) == (col | 0xFF000000);
                if (sel) Px.ring(g, sx + ss / 2, sy + ss / 2, ss / 2 + DreamUi.u(4), 0xFFFFFFFF);
                else if (hv > 0.01F)
                    Px.ring(g, sx + ss / 2, sy + ss / 2, ss / 2 + DreamUi.u(4), Px.a(0xFFFFFF, Math.round(120 * hv)));
                if (clickable)
                    this.hit(pk, sx, sy, ss, ss, () -> {
                        c.setTheme(false);
                        c.set(col);
                        Config.dirty();
                    });
                sx += ss + gap;
            }
        } else if (s instanceof Setting.Text t) {
            Px.text(g, name, x, y + DreamUi.u(4), Px.Weight.MEDIUM, ls, DreamUi.TEXT);
            int fy = y + DreamUi.u(32), fh = DreamUi.u(40);
            boolean on = this.editing == t;
            float hv = this.hover(key);
            Px.round(g, x, fy, w, fh, DreamUi.u(12), Px.a(0xFFFFFF, Math.round(10 + 8 * hv)));
            Px.outline(g, x, fy, w, fh, DreamUi.u(12), on ? Px.a(DreamUi.accent(), 200) : DreamUi.EDGE);
            String v = t.get();
            boolean empty = v == null || v.isEmpty();
            int fs = DreamUi.u(14);
            String shownText = empty && !on ? Lang.tr(t.hint) : v;
            Px.text(
                    g,
                    Px.ellipsize(shownText == null ? "" : shownText, Px.Weight.MEDIUM, fs, w - DreamUi.u(30)),
                    x + DreamUi.u(14),
                    fy + (fh - fs) / 2,
                    Px.Weight.MEDIUM,
                    fs,
                    empty && !on ? DreamUi.FAINT : DreamUi.TEXT);
            if (on && (System.currentTimeMillis() / 500) % 2 == 0) {
                int cx = x + DreamUi.u(14) + Px.textWidth(v == null ? "" : v, Px.Weight.MEDIUM, fs) + DreamUi.u(2);
                Px.rect(g, cx, fy + DreamUi.u(10), Math.max(1, DreamUi.u(2)), fh - DreamUi.u(20), DreamUi.accentText());
            }
            if (clickable)
                this.hit(key, x, fy, w, fh, () -> {
                    this.editing = t;
                    this.searchFocused = false;
                });
        } else if (s instanceof Setting.Key kk) {
            Px.text(g, name, x, y + (h - ls) / 2, Px.Weight.MEDIUM, ls, DreamUi.TEXT);
            boolean waiting = this.capture == kk;
            String label = waiting ? tr("Нажми клавишу…") : Keys.label(kk.code());
            int fs = DreamUi.u(13), kh = DreamUi.u(32);
            int kw = Px.textWidth(label, Px.Weight.BOLD, fs) + DreamUi.u(26);
            float hv = waiting ? 1.0F : this.hover(key);
            int kx = x + w - kw, ky = y + (h - kh) / 2;
            Px.round(
                    g,
                    kx,
                    ky,
                    kw,
                    kh,
                    DreamUi.u(9),
                    Px.a(waiting ? DreamUi.accent() : 0xFFFFFF, waiting ? 60 : Math.round(14 + 14 * hv)));
            Px.outline(g, kx, ky, kw, kh, DreamUi.u(9), waiting ? Px.a(DreamUi.accent(), 200) : DreamUi.EDGE);
            Px.textCenter(g, label, kx + kw / 2, ky + (kh - fs) / 2, Px.Weight.BOLD, fs, DreamUi.TEXT);
            if (clickable) this.hit(key, kx, ky, kw, kh, () -> this.capture = waiting ? null : kk);
        } else if (s instanceof Setting.Action a) {
            int bh = DreamUi.u(42);
            DreamUi.secondary(g, x, y + (h - bh) / 2, w, bh, Lang.tr(a.label()), null, this.hover(key), true, false);
            if (clickable)
                this.hit(key, x, y + (h - bh) / 2, w, bh, () -> {
                    a.run.run();
                    Config.dirty();
                });
        } else if (s instanceof Setting.Blocks bl) {
            int bh = DreamUi.u(42);
            String label = name + " · " + bl.get().size();
            DreamUi.secondary(g, x, y + (h - bh) / 2, w, bh, label, "a.layers", this.hover(key), true, false);
            if (clickable)
                this.hit(
                        key,
                        x,
                        y + (h - bh) / 2,
                        w,
                        bh,
                        () -> this.minecraft.setScreen(new BlockPickerScreen(this, name, bl)));
        } else if (s instanceof Setting.Items it) {
            Px.text(g, name, x, y + DreamUi.u(4), Px.Weight.MEDIUM, ls, DreamUi.TEXT);
            Px.textRight(
                    g,
                    it.count() + " / " + it.entries.size(),
                    x + w,
                    y + DreamUi.u(5),
                    Px.Weight.SEMIBOLD,
                    DreamUi.u(13),
                    DreamUi.FAINT);
            int cx = x, cy = y + DreamUi.u(30), chh = DreamUi.u(34), fs = DreamUi.u(13);
            for (Setting.Items.Entry e : it.entries) {
                String label = Lang.tr(e.name());
                int cw = Px.textWidth(label, Px.Weight.SEMIBOLD, fs) + DreamUi.u(28);
                if (cx > x && cx + cw > x + w) {
                    cx = x;
                    cy += DreamUi.u(42);
                }
                boolean sel = it.on(e.key());
                String ck = key + ":" + e.key();
                float hv = this.hover(ck);
                if (sel) {
                    Px.round(g, cx, cy, cw, chh, chh / 2, Px.a(DreamUi.accent(), 50));
                    Px.outline(g, cx, cy, cw, chh, chh / 2, Px.a(DreamUi.accent(), 180));
                } else {
                    Px.round(g, cx, cy, cw, chh, chh / 2, Px.a(0xFFFFFF, Math.round(8 + 12 * hv)));
                    Px.outline(g, cx, cy, cw, chh, chh / 2, DreamUi.EDGE);
                }
                Px.textCenter(
                        g,
                        label,
                        cx + cw / 2,
                        cy + (chh - fs) / 2,
                        Px.Weight.SEMIBOLD,
                        fs,
                        sel ? DreamUi.accentText() : Px.mix(DreamUi.MUTED, DreamUi.TEXT, hv));
                if (cy >= clipTop - DreamUi.u(4) && cy + chh <= clipBottom + DreamUi.u(4))
                    this.hit(ck, cx, cy, cw, chh, () -> {
                        it.toggle(e.key());
                        Config.dirty();
                    });
                cx += cw + DreamUi.u(8);
            }
        }
    }

    private static List<String> wrap(String text, Px.Weight wt, int fs, int width, int maxLines) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String probe = line.isEmpty() ? word : line + " " + word;
            if (Px.textWidth(probe, wt, fs) > width && !line.isEmpty()) {
                out.add(line.toString());
                line = new StringBuilder(word);
                if (out.size() == maxLines) break;
            } else {
                line = new StringBuilder(probe);
            }
        }
        if (out.size() < maxLines && !line.isEmpty()) out.add(line.toString());
        else if (out.size() == maxLines) {
            String last = out.get(maxLines - 1);
            out.set(maxLines - 1, Px.ellipsize(last + " …", wt, fs, width));
        }
        return out;
    }

    // ------------------------------------------------------------------ input

    private void slide(Setting.Num n, double px) {
        double f = Mth.clamp((px - this.dragX) / Math.max(1, this.dragW), 0.0, 1.0);
        n.set(n.min + (n.max - n.min) * f);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        int x = (int) Math.round(Px.px(e.x())), y = (int) Math.round(Px.px(e.y()));
        if (this.capture != null && e.button() >= 1) { // a mouse button as the bind
            this.bind(Keys.MOUSE + e.button());
            return true;
        }
        this.editing = null;
        this.searchFocused = false;
        this.naming = false;
        this.catTyping = false;
        this.dcTyping = false;
        if (e.button() == 1) {
            for (Card c : this.cards) {
                if (x >= c.x && y >= c.y && x < c.x + c.w && y < c.y + c.h) {
                    this.openDrawer(c.m);
                    return true;
                }
            }
            return false;
        }
        if (e.button() == 0) {
            for (Slider s : this.sliders) {
                if (x >= s.x && y >= s.y && x < s.x + s.w && y < s.y + s.h) {
                    this.dragging = s.n;
                    this.dragX = s.x;
                    this.dragW = s.w;
                    this.slide(s.n, x);
                    UiSound.play("grab", 1.0F, 0.6F);
                    return true;
                }
            }
        }
        boolean handled = super.mouseClicked(e, doubleClick);
        if (!handled
                && e.button() == 0
                && page == 4
                && this.search.isEmpty()
                && x >= this.stageX
                && x < this.stageX + this.stageW
                && y >= this.stageY
                && y < this.stageY + this.stageH) {
            this.camDrag = true;
            return true;
        }
        // a click outside the drawer closes it
        if (!handled
                && this.open != null
                && !(x >= this.drawerX
                        && x < this.drawerX + this.drawerW
                        && y >= this.drawerY
                        && y < this.drawerY + this.drawerH)) {
            this.open = null;
        }
        return handled;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (this.camDrag) {
            net.dreamvisual.fx.Studio.dragged();
            net.dreamvisual.fx.Studio.yaw += (float) Px.px(dx) * 0.4F;
            net.dreamvisual.fx.Studio.pitch =
                    (float) Mth.clamp(net.dreamvisual.fx.Studio.pitch + Px.px(dy) * 0.3, -10.0, 60.0);
            return true;
        }
        if (this.dragging != null) {
            double before = this.dragging.get();
            this.slide(this.dragging, Px.px(e.x()));
            if (before != this.dragging.get()) UiSound.play("tick", 1.0F, 0.4F);
            return true;
        }
        return super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        this.camDrag = false;
        if (this.dragging != null) {
            this.dragging = null;
            Config.dirty();
            return true;
        }
        return super.mouseReleased(e);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sx, double sy) {
        int px = (int) Math.round(Px.px(x)), py = (int) Math.round(Px.px(y));
        if (page == 4 && this.search.isEmpty()) {
            if (px >= this.listX && px < this.listX + this.listW && py >= this.listY && py < this.listY + this.listH) {
                this.eScrollTo -= (float) sy * DreamUi.u(80);
            } else if (px >= this.drawerX
                    && px < this.drawerX + this.drawerW
                    && py >= this.drawerY
                    && py < this.drawerY + this.drawerH) {
                this.dScrollTo -= (float) sy * DreamUi.u(90);
            }
            return true;
        }
        if (page == 9 && this.search.isEmpty()) {
            if (px >= this.dcListX
                    && px < this.dcListX + this.dcListW
                    && py >= this.dcListY
                    && py < this.dcListY + this.dcListH) this.dcFriendsTo -= (float) sy * DreamUi.u(100);
            else this.dcChatTo += (float) sy * DreamUi.u(80);
            return true;
        }
        if (this.open != null
                && px >= this.drawerX
                && px < this.drawerX + this.drawerW
                && py >= this.drawerY
                && py < this.drawerY + this.drawerH) {
            this.dScrollTo -= (float) sy * DreamUi.u(90);
        } else {
            this.scrollTo -= (float) sy * DreamUi.u(120);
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
        if (this.dcTyping) {
            if (k == GLFW.GLFW_KEY_BACKSPACE && !this.dcDraft.isEmpty()) {
                this.dcDraft = this.dcDraft.substring(0, this.dcDraft.offsetByCodePoints(this.dcDraft.length(), -1));
            } else if (k == GLFW.GLFW_KEY_ENTER || k == GLFW.GLFW_KEY_KP_ENTER) {
                this.discordSend();
            } else if (k == GLFW.GLFW_KEY_V && e.hasControlDown()) {
                String clip = this.minecraft.keyboardHandler.getClipboard().replace('\r', ' ');
                this.dcDraft =
                        (this.dcDraft + clip).substring(0, Math.min(2000, this.dcDraft.length() + clip.length()));
            } else if (k == GLFW.GLFW_KEY_ESCAPE) {
                this.dcTyping = false;
            }
            return true;
        }
        if (this.catTyping) {
            if (k == GLFW.GLFW_KEY_BACKSPACE && !this.catQuery.isEmpty()) {
                this.catQuery =
                        this.catQuery.substring(0, this.catQuery.offsetByCodePoints(this.catQuery.length(), -1));
                this.catEdited = System.currentTimeMillis();
            } else if (k == GLFW.GLFW_KEY_ENTER || k == GLFW.GLFW_KEY_KP_ENTER) {
                this.catEdited = 0L; // search right away
                this.catTyping = false;
            } else if (k == GLFW.GLFW_KEY_ESCAPE) {
                this.catTyping = false;
            }
            return true;
        }
        if (this.naming) {
            if (k == GLFW.GLFW_KEY_BACKSPACE && !this.cfgName.isEmpty()) {
                this.cfgName = this.cfgName.substring(0, this.cfgName.offsetByCodePoints(this.cfgName.length(), -1));
            } else if (k == GLFW.GLFW_KEY_ENTER || k == GLFW.GLFW_KEY_KP_ENTER) {
                this.saveConfig();
            } else if (k == GLFW.GLFW_KEY_ESCAPE) {
                this.naming = false;
            }
            return true;
        }
        if (k == GLFW.GLFW_KEY_F && e.hasControlDown()) {
            this.searchFocused = true;
            return true;
        }
        if (this.searchFocused || !this.search.isEmpty()) {
            if (k == GLFW.GLFW_KEY_BACKSPACE && !this.search.isEmpty()) {
                this.search = this.search.substring(0, this.search.offsetByCodePoints(this.search.length(), -1));
                this.scroll = this.scrollTo = 0;
                return true;
            }
            if (k == GLFW.GLFW_KEY_ESCAPE) {
                this.search = "";
                this.searchFocused = false;
                return true;
            }
            if ((k == GLFW.GLFW_KEY_ENTER || k == GLFW.GLFW_KEY_KP_ENTER) && !this.search.isEmpty()) {
                List<Module> list = this.modules();
                if (!list.isEmpty()) this.openDrawer(list.get(0));
                this.searchFocused = false;
                return true;
            }
        }
        if (k == GLFW.GLFW_KEY_ESCAPE && this.open != null) {
            this.open = null;
            return true;
        }
        return super.keyPressed(e);
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        String s = e.codepointAsString();
        if (s.isEmpty() || s.codePointAt(0) < 32) return false;
        if (this.editing != null) {
            String v = this.editing.get() == null ? "" : this.editing.get();
            if (v.length() < this.editing.max) {
                this.editing.set(v + s);
                Config.dirty();
            }
            return true;
        }
        if (this.capture != null) return true;
        if (this.dcTyping) {
            if (this.dcDraft.length() < 2000) this.dcDraft += s;
            return true;
        }
        if (this.catTyping) {
            if (this.catQuery.length() < 48) {
                this.catQuery += s;
                this.catEdited = System.currentTimeMillis();
            }
            return true;
        }
        if (this.naming) {
            if (this.cfgName.length() < 32 && !"\\/:*?\"<>|".contains(s)) this.cfgName += s;
            return true;
        }
        if (!this.searchFocused && !Character.isLetterOrDigit(s.codePointAt(0))) return false;
        this.searchFocused = true;
        if (this.search.length() < 40) {
            this.search += s;
            this.scroll = this.scrollTo = 0;
        }
        return true;
    }

    @Override
    public void onClose() {
        if (page == 4) net.dreamvisual.fx.Studio.reset();
        Config.dirty();
        super.onClose();
    }

    private record Slider(Setting.Num n, int x, int y, int w, int h) {}

    private record Card(Module m, int x, int y, int w, int h) {}
}
