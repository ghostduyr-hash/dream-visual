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

import net.dreamvisual.core.Theme;
import net.dreamvisual.render.Px;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * The Dream design system: one night-sky look for every Dream screen. Deep ink background with slow aurora light in
 * the theme colours, frosted glass surfaces with a hairline edge, accent gradients for the one main action, and
 * Inter type. Everything is in window pixels and scales with the window ({@link #u}).
 */
public final class DreamUi {
    public static final int INK = 0xFF050507;
    public static final int INK_2 = 0xFF0B0C10;
    public static final int TEXT = 0xFFF3F5FF;
    public static final int MUTED = 0xFF9C9EA8;
    public static final int FAINT = 0xFF5F616B;
    public static final int GLASS = 0x0FFFFFFF;
    public static final int GLASS_HI = 0x1CFFFFFF;
    public static final int EDGE = 0x17FFFFFF;
    public static final int DANGER = 0xFFFF5C7A;
    public static final int GOOD = 0xFF4CE0A0;
    public static final int WARN = 0xFFFFC857;

    private static final Identifier SPARK =
            Identifier.fromNamespaceAndPath("dreamvisual", "textures/season/flake_soft.png");
    private static final long START = System.currentTimeMillis();

    private DreamUi() {}

    /** One design unit: 1 at 1080p, smaller or larger with the window. */
    public static float scale() {
        float s = Math.min(Px.width() / 1920.0F, Px.height() / 1080.0F);
        return Math.max(0.55F, s);
    }

    public static int u(double n) {
        return Math.max(1, Math.round((float) n * scale()));
    }

    public static float time() {
        return (System.currentTimeMillis() - START) / 1000.0F;
    }

    public static int accent() {
        return 0xFF000000 | Theme.accent();
    }

    public static int accent2() {
        return 0xFF000000 | Theme.accent2();
    }

    /** Accent made lighter, for text on the dark ink. */
    public static int accentText() {
        return Px.mix(accent(), 0xFFFFFFFF, 0.35F);
    }

    public static float approach(float now, float target, float speed) {
        return now + (target - now) * Math.min(1.0F, speed);
    }

    public static float ease(float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
    }

    // ------------------------------------------------------------------ background

    /** Deep space: near-black, a scatter of quiet stars, one faint light in the middle, darker edges. */
    public static void backdrop(GuiGraphics g, float intensity) {
        // the backdrop never fades with a screen change: only what is on it does
        float fade = Px.fade;
        Px.fade = 1.0F;
        try {
            backdropFull(g, intensity);
        } finally {
            Px.fade = fade;
        }
    }

    private static void backdropFull(GuiGraphics g, float intensity) {
        if (net.dreamvisual.fx.Christmas.menuOn()) {
            net.dreamvisual.gui.XmasDecor.backdrop(g, intensity);
            return;
        }
        int w = Px.width(), h = Px.height();
        Px.rect(g, 0, 0, w, h, 0xFF030407);
        Px.vgrad(g, 0, 0, w, h, 0xFF06080E, 0xFF020306);
        Px.glow(g, w / 4, -h / 4, w / 2, h, Px.a(accent(), Math.round(22 * intensity)));
        stars(g, w, h, time(), intensity);
        planet(g, intensity);
        int edge = u(220);
        Px.vgrad(g, 0, h - edge, w, edge, 0x00000000, 0x90000000);
    }

    /** The lit edge of a planet, curving low across the bottom of the screen. */
    public static void planet(GuiGraphics g, float in) {
        int w = Px.width(), h = Px.height(), cx = w / 2;
        int pr = Math.round(w * 0.9F), pcy = h + Math.round(pr * 0.91F);
        Px.glow(g, -w / 6, Math.round(h * 0.62F), Math.round(w * 1.33F), h, Px.a(0x2D6BFF, Math.round(50 * in)));
        float px0 = 0, py0 = 0;
        for (int i = 0; i <= 120; i++) {
            double ang = Math.toRadians(-90 - 50 + i * (100.0 / 120));
            float x = cx + (float) Math.cos(ang) * pr, y = pcy + (float) Math.sin(ang) * pr;
            if (i > 0) {
                Px.seg(g, px0, py0, x, y, u(10), Px.a(0x4F8DFF, Math.round(36 * in)));
                Px.seg(g, px0, py0, x, y, Math.max(2, u(2)), Px.a(0xA8CCFF, Math.round(150 * in)));
            }
            px0 = x;
            py0 = y;
        }
    }

    /** "DREAM" in big letters seen through a fine dot grid, centred on cx. */
    public static void wordmark(GuiGraphics g, int cx, int top, int fs, float in, int behind) {
        String word = "DREAM";
        int sp = u(10), tw = -sp;
        for (int i = 0; i < word.length(); i++) tw += Px.textWidth(word.substring(i, i + 1), Px.Weight.BOLD, fs) + sp;
        int lx = cx - tw / 2, wx = lx;
        for (int i = 0; i < word.length(); i++) {
            String ch = word.substring(i, i + 1);
            Px.text(g, ch, lx, top, Px.Weight.BOLD, fs, Px.a(0xEDEDF2, Math.round(255 * in)));
            lx += Px.textWidth(ch, Px.Weight.BOLD, fs) + sp;
        }
        int step = Math.max(3, u(4));
        for (int x = wx - 2; x < lx + 2; x += step) Px.rect(g, x, top - 2, 1, fs + 6, behind);
        for (int y = top - 2; y < top + fs + 4; y += step) Px.rect(g, wx - 2, y, lx - wx + 4, 1, behind);
    }

    /** The turning 3D logo in a square of the given size (window pixels), drawn behind what follows. */
    public static void logo3d(GuiGraphics g, int x, int y, int size) {
        com.mojang.blaze3d.platform.Window win =
                net.minecraft.client.Minecraft.getInstance().getWindow();
        double kk = (double) win.getGuiScaledWidth() / (double) Math.max(1, win.getWidth());
        int gx0 = (int) Math.floor(x * kk), gy0 = (int) Math.floor(y * kk);
        int gx1 = (int) Math.ceil((x + size) * kk), gy1 = (int) Math.ceil((y + size) * kk);
        if (gx1 > gx0 && gy1 > gy0) {
            ((net.dreamvisual.mixin.GuiGraphicsAccess) g)
                    .dreamvisual$state()
                    .submitPicturesInPictureState(
                            new net.dreamvisual.fx.TitleScene.Picture(gx0, gy0, gx1, gy1, (gy1 - gy0) / 3.0F));
        }
        g.nextStratum();
    }

    /** Fixed stars, each twinkling slowly on its own. */
    public static void stars(GuiGraphics g, int w, int h, float t, float intensity) {
        java.util.Random r = new java.util.Random(11);
        for (int i = 0; i < 170; i++) {
            int x = r.nextInt(Math.max(1, w)), y = r.nextInt(Math.max(1, h));
            float tw = 0.55F + 0.45F * Mth.sin(t * (0.6F + r.nextFloat()) + i);
            int a = Math.round((35 + r.nextInt(130)) * tw * intensity);
            int s = r.nextInt(9) == 0 ? 2 : 1;
            Px.rect(g, x, y, s, s, Px.a(0xFFFFFF, a));
        }
    }

    private static float frac(float v) {
        return v - (float) Math.floor(v);
    }

    // ------------------------------------------------------------------ surfaces

    /** A flat dark panel with a hairline edge, softly rounded (the new menu's look). */
    public static void glass(GuiGraphics g, int x, int y, int w, int h, int r, float lift) {
        r = Math.min(r, u(12));
        if (lift > 0.0F) Px.shadow(g, x, y + u(6), w, h, u(22), Px.a(0x000000, Math.round(90 * lift)));
        Px.round(g, x, y, w, h, r, 0xF00E0F13);
        Px.outline(g, x, y, w, h, r, 0x1CFFFFFF);
    }

    /** A selectable card: glass that wakes up in the accent on hover and stays lit while selected. */
    public static void card(GuiGraphics g, int x, int y, int w, int h, int r, float hover, boolean selected) {
        r = Math.min(r, u(10));
        Px.round(g, x, y, w, h, r, Px.mix(0xFF111216, 0xFF191A20, hover));
        Px.outline(g, x, y, w, h, r, selected ? Px.a(accent(), 170) : Px.a(0xFFFFFF, Math.round(24 + 24 * hover)));
        if (selected) Px.round(g, x, y + u(10), Math.max(2, u(3)), h - u(20), u(2), accent());
    }

    /** The one main action: an accent gradient pill. */
    public static void primary(
            GuiGraphics g, int x, int y, int w, int h, String label, String icon, float hover, boolean on) {
        int r = u(8);
        int fill = on ? Px.mix(0xFFE9EAF0, 0xFFFFFFFF, hover) : 0xFF1A1B21;
        Px.round(g, x, y, w, h, r, fill);
        Px.outline(g, x, y, w, h, r, on ? 0x00FFFFFF : 0x1CFFFFFF);
        label(g, x, y, w, h, label, icon, on ? 0xFF0B0C10 : MUTED, true);
    }

    /** A quiet action: glass pill, accent edge on hover. */
    public static void secondary(
            GuiGraphics g,
            int x,
            int y,
            int w,
            int h,
            String label,
            String icon,
            float hover,
            boolean on,
            boolean danger) {
        int tint = danger ? DANGER : accent();
        int r = u(8);
        Px.round(g, x, y, w, h, r, Px.mix(0xFF121318, 0xFF1E2029, hover));
        Px.outline(g, x, y, w, h, r, Px.mix(0x1CFFFFFF, Px.a(tint, 150), hover));
        int c = !on ? FAINT : danger ? Px.mix(0xFFFFB3C1, DANGER, hover) : Px.mix(TEXT, accentText(), hover);
        label(g, x, y, w, h, label, icon, c, false);
    }

    private static void label(
            GuiGraphics g, int x, int y, int w, int h, String label, String icon, int c, boolean bold) {
        int fs = Math.round(h * 0.36F);
        Px.Weight wt = bold ? Px.Weight.BOLD : Px.Weight.SEMIBOLD;
        int tw = Px.textWidth(label, wt, fs);
        int is = icon == null ? 0 : Math.round(h * 0.42F);
        int gap = icon == null ? 0 : u(10);
        int sx = x + (w - tw - is - gap) / 2;
        if (icon != null) Px.icon(g, icon, sx, y + (h - is) / 2, is, c);
        Px.text(g, label, sx + is + gap, y + (h - fs) / 2, wt, fs, c);
    }

    /** A small rounded tag, like "Хардкор" or "1.21.11". */
    public static int chip(GuiGraphics g, int x, int y, String text, int c) {
        int fs = u(13), h = u(24), w = Px.textWidth(text, Px.Weight.SEMIBOLD, fs) + u(18);
        Px.round(g, x, y, w, h, u(6), Px.a(c, 30));
        Px.outline(g, x, y, w, h, u(6), Px.a(c, 60));
        Px.text(g, text, x + u(9), y + (h - fs) / 2, Px.Weight.SEMIBOLD, fs, Px.mix(c, 0xFFFFFFFF, 0.45F));
        return w;
    }

    /** Big screen title with a small accent kicker above it. */
    public static void heading(GuiGraphics g, int x, int y, String kicker, String title) {
        int ks = u(14);
        Px.round(g, x, y + u(4), u(18), u(4), u(2), accent());
        Px.text(g, kicker.toUpperCase(), x + u(28), y, Px.Weight.BOLD, ks, accentText());
        Px.text(g, title, x, y + u(28), Px.Weight.BOLD, u(44), TEXT);
    }
}
