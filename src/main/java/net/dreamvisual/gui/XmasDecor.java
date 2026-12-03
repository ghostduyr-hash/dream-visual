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
package net.dreamvisual.gui;

import java.util.Random;
import net.dreamvisual.fx.Christmas;
import net.dreamvisual.gui.dream.DreamUi;
import net.dreamvisual.render.Px;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * The Merry Christmas look of the Dream screens ({@link Christmas}): a snowy night with fir trees hung with lights and a
 * star, presents under them, banks of snow, a string of bulbs and tinsel across the top and snow falling; snow lying on
 * the edges of panels. All in window pixels, like the rest of {@link DreamUi}.
 */
public final class XmasDecor {
    private static final Identifier TREE = tex("tree");
    private static final Identifier STAR = tex("star");
    private static final Identifier BULB = tex("bulb");
    private static final Identifier BANK = tex("bank");
    private static final Identifier CAP = tex("cap");
    private static final Identifier[] GIFTS = {tex("gift_red"), tex("gift_green"), tex("gift_blue")};
    private static final Identifier FLAKE =
            Identifier.fromNamespaceAndPath("dreamvisual", "textures/season/flake_soft.png");
    private static final Identifier FLAKE_SHARP =
            Identifier.fromNamespaceAndPath("dreamvisual", "textures/season/flake_ball.png");

    private XmasDecor() {}

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath("dreamvisual", "textures/xmas/" + name + ".png");
    }

    /** A whole texture stretched over x, y, w, h. */
    private static void pic(GuiGraphics g, Identifier t, int x, int y, int w, int h, int tw, int th, int c) {
        if (w <= 0 || h <= 0 || c >>> 24 == 0) return;
        g.blit(RenderPipelines.GUI_TEXTURED, t, x, y, 0.0F, 0.0F, w, h, tw, th, tw, th, c);
    }

    private static int white(float a) {
        return Px.a(0xFFFFFF, Math.round(255 * Mth.clamp(a, 0.0F, 1.0F) * Px.fade));
    }

    private static int shade(int rgb, float a) {
        return Px.a(rgb, Math.round(255 * Mth.clamp(a, 0.0F, 1.0F) * Px.fade));
    }

    // ------------------------------------------------------------------ the menu's night

    /** The whole Christmas backdrop of the Dream screens. */
    public static void backdrop(GuiGraphics g, float in) {
        int w = Px.width(), h = Px.height();
        float t = DreamUi.time();
        // a deep winter night, a little green low down where the lights are
        Px.vgrad(g, 0, 0, w, h, 0xFF030812, 0xFF06130F);
        Px.glow(g, -w / 4, h / 3, w * 3 / 2, h, Px.a(0x1E7A3C, Math.round(40 * in)));
        DreamUi.stars(g, w, Math.round(h * 0.7F), t, in * 0.8F);
        // far off: a row of small dark trees and the far bank of snow
        int fh = Math.round(h * 0.2F);
        Random r = new Random(21);
        for (int i = 0; i < 14; i++) {
            float k = 0.5F + r.nextFloat() * 0.6F;
            int th = Math.round(fh * k), tw = Math.round(th * 0.64F);
            int x = Math.round(w * (i / 13.0F)) - tw / 2 + r.nextInt(Math.max(1, w / 30));
            pic(g, TREE, x, h - Math.round(h * 0.22F) - th, tw, th, 512, 800, shade(0x31485E, 0.75F * in));
        }
        bank(g, h - Math.round(h * 0.25F), Math.round(h * 0.11F), 0.3F, shade(0x4E5D74, in));
        // the two big trees, one on each side, and their presents
        int th = Math.round(h * 0.7F), tw = Math.round(th * 0.64F);
        int ground = h - Math.round(h * 0.075F);
        tree(g, Math.round(-tw * 0.18F), ground - th, tw, th, t, in, 0);
        tree(g, w - Math.round(tw * 0.82F), ground - th, tw, th, t, in, 7);
        int gs = Math.round(h * 0.11F);
        pic(g, GIFTS[0], Math.round(tw * 0.42F), ground - gs + gs / 9, gs, gs, 256, 256, white(in));
        pic(
                g,
                GIFTS[2],
                Math.round(tw * 0.42F) + gs * 3 / 4,
                ground - gs * 3 / 4 + gs / 9,
                gs * 3 / 4,
                gs * 3 / 4,
                256,
                256,
                white(in));
        pic(g, GIFTS[1], w - Math.round(tw * 0.42F) - gs, ground - gs + gs / 9, gs, gs, 256, 256, white(in));
        // the near bank of snow
        bank(g, ground - Math.round(h * 0.035F), Math.round(h * 0.13F), 0.0F, shade(0xB4C2D6, in));
        snow(g, w, h, t, in, 1.0F);
        garland(g, w, t, in);
        // darker edges keep the middle where the menu is
        Px.vgrad(g, 0, 0, w, Math.round(h * 0.25F), 0x60000000, 0x00000000);
    }

    /** A bank of snow along the screen, tiled; shift moves the tiling so two banks do not match. */
    private static void bank(GuiGraphics g, int y, int bh, float shift, int c) {
        int w = Px.width();
        int tw = Math.round(bh * 1024 / 220.0F);
        int x = -Math.round(tw * shift);
        Px.rect(g, 0, y + bh - 2, w, Px.height() - y - bh + 2, times(0xA9BBD2, c));
        for (; x < w; x += tw - 1) pic(g, BANK, x, y, tw, bh, 1024, 220, c);
    }

    /** rgb multiplied by the colour c, with c's alpha. */
    private static int times(int rgb, int c) {
        int r = (rgb >> 16 & 255) * (c >> 16 & 255) / 255,
                gr = (rgb >> 8 & 255) * (c >> 8 & 255) / 255,
                b = (rgb & 255) * (c & 255) / 255;
        return c & 0xFF000000 | r << 16 | gr << 8 | b;
    }

    /** One fir tree, its spiral of lights twinkling and the star on top glowing. */
    private static void tree(GuiGraphics g, int x, int y, int w, int h, float t, float in, int seed) {
        pic(g, TREE, x, y, w, h, 512, 800, white(in));
        // the lights: a spiral from the top down, the ones on the far side dimmer
        int n = 46;
        float cx = x + w * 0.5F;
        float px = 0, py = 0;
        for (int i = 0; i < n; i++) {
            float f = (i + 0.5F) / n;
            float hw = w * (0.05F + 0.37F * f);
            double ang = f * Math.PI * 2 * 5.2 + seed;
            float front = (float) Math.cos(ang);
            float lx = cx + (float) Math.sin(ang) * hw * 0.92F, ly = y + h * (0.07F + 0.74F * f);
            if (i > 0 && front > -0.3F)
                Px.seg(g, px, py, lx, ly, Math.max(1, DreamUi.u(1.5)), shade(0x0C1A10, 0.8F * in));
            px = lx;
            py = ly;
            if (front < -0.3F) continue;
            float tw = 0.55F + 0.45F * Mth.sin(t * (1.7F + (i % 5) * 0.4F) + i * 2.3F);
            int col = Christmas.bulb(i + seed);
            float k = (0.5F + 0.5F * front) * in;
            int gr = Math.round(w * 0.07F * (0.7F + 0.3F * tw));
            Px.glow(g, Math.round(lx) - gr, Math.round(ly) - gr, gr * 2, gr * 2, Px.a(col, Math.round(150 * tw * k)));
            int s = Math.max(2, Math.round(w * 0.012F));
            Px.circle(
                    g,
                    Math.round(lx),
                    Math.round(ly),
                    s,
                    Px.a(Px.mix(col, 0xFFFFFFFF, 0.55F * tw), Math.round(255 * k)));
        }
        // the star
        float pulse = 0.8F + 0.2F * Mth.sin(t * 1.6F + seed);
        int ss = Math.round(w * 0.2F);
        int sx = Math.round(cx) - ss / 2, sy = y - ss / 2 + Math.round(h * 0.02F);
        int gl = Math.round(ss * 2.4F * pulse);
        Px.glow(g, sx + ss / 2 - gl / 2, sy + ss / 2 - gl / 2, gl, gl, Px.a(0xFFC94A, Math.round(150 * in)));
        pic(g, STAR, sx, sy, ss, ss, 128, 128, white(in));
    }

    /** A string of bulbs swagging across the top of the screen, and tinsel just under it. */
    private static void garland(GuiGraphics g, int w, float t, float in) {
        int swags = Math.max(3, Math.round(w / (float) DreamUi.u(460)));
        float span = w / (float) swags;
        int sag = DreamUi.u(54), top = -DreamUi.u(6);
        // tinsel first, so the bulbs hang over it
        Random r = new Random(4);
        int step = Math.max(2, DreamUi.u(3));
        for (int x = -step; x < w + step; x += step) {
            float u = (x % span) / span;
            float y = top + DreamUi.u(14) + sag * 0.8F * (1 - (2 * u - 1) * (2 * u - 1));
            for (int k = 0; k < 7; k++) {
                float a = r.nextFloat() * 6.28F, len = DreamUi.u(6 + r.nextInt(12));
                int c =
                        switch (r.nextInt(4)) {
                            case 0 -> 0xFFFFD54A;
                            case 1 -> 0xFFE8EEF8;
                            case 2 -> 0xFFE0303A;
                            default -> 0xFFFFE9A6;
                        };
                float sh = 0.55F + 0.45F * Math.max(0.0F, Mth.sin(t * 2.6F + x * 0.05F + k * 1.9F));
                Px.seg(
                        g,
                        x,
                        y,
                        x + Mth.cos(a) * len,
                        y + Mth.sin(a) * len * 0.8F,
                        Math.max(1, DreamUi.u(1.4)),
                        Px.a(c, Math.round(255 * sh * in)));
            }
        }
        // the wire
        float px = 0, py = 0;
        for (int x = 0; x <= w; x += Math.max(4, DreamUi.u(8))) {
            float u = (x % span) / span;
            float y = top + sag * (1 - (2 * u - 1) * (2 * u - 1));
            if (x > 0) Px.seg(g, px, py, x, y, Math.max(2, DreamUi.u(2.5)), shade(0x0E2414, in));
            px = x;
            py = y;
        }
        // the bulbs: a slow chase of brightness along the string
        int bw = DreamUi.u(13), bh = bw * 2, gap = DreamUi.u(52);
        int i = 0;
        for (int x = gap / 2; x < w; x += gap, i++) {
            float u = (x % span) / span;
            float y = top + sag * (1 - (2 * u - 1) * (2 * u - 1));
            int col = Christmas.bulb(i);
            float lit = 0.6F + 0.4F * Mth.sin(t * 2.0F - i * 0.7F);
            int gr = DreamUi.u(34);
            Px.glow(g, x - gr, Math.round(y) + bh / 2 - gr, gr * 2, gr * 2, Px.a(col, Math.round(170 * lit * in)));
            pic(
                    g,
                    BULB,
                    x - bw / 2,
                    Math.round(y) - DreamUi.u(2),
                    bw,
                    bh,
                    32,
                    64,
                    Px.a(Px.mix(col, 0xFFFFFFFF, 0.25F * lit), Math.round(255 * in)));
        }
    }

    /** Snow falling over the whole screen in three depths; amount scales how much. */
    public static void snow(GuiGraphics g, int w, int h, float t, float in, float amount) {
        Random r = new Random(77);
        int[] count = {110, 70, 30};
        for (int layer = 0; layer < 3; layer++) {
            int n = Math.round(count[layer] * amount);
            float size = DreamUi.u(3 + layer * 3.5);
            float speed = h * (0.05F + 0.05F * layer);
            for (int i = 0; i < n; i++) {
                float sx = r.nextFloat(),
                        sy = r.nextFloat(),
                        ph = r.nextFloat() * 6.28F,
                        sp = 0.7F + 0.6F * r.nextFloat();
                float y = (sy * (h + 40) + t * speed * sp) % (h + 40) - 20;
                float x = (sx * w + Mth.sin(t * 0.6F * sp + ph) * DreamUi.u(26) + t * DreamUi.u(6) * (layer + 1)) % w;
                int s = Math.round(size * (0.7F + 0.6F * r.nextFloat()));
                float a = (0.45F + 0.2F * layer) * in;
                pic(
                        g,
                        layer == 2 ? FLAKE_SHARP : FLAKE,
                        Math.round(x) - s / 2,
                        Math.round(y) - s / 2,
                        s,
                        s,
                        64,
                        64,
                        white(a));
            }
        }
    }

    // ------------------------------------------------------------------ panels

    /** Snow lying along the top edge of a panel (x, y is its top-left corner), hanging over a little. */
    public static void cap(GuiGraphics g, int x, int y, int w, int ch, float in) {
        if (w <= 0) return;
        int tw = Math.round(ch * 256 / 40.0F);
        int cy = y - Math.round(ch * 0.3F);
        g.enableScissor(x, cy, x + w, cy + ch);
        for (int xx = x; xx < x + w; xx += tw - 1) pic(g, CAP, xx, cy, tw, ch, 256, 40, white(in));
        g.disableScissor();
    }

    /** Bulbs hanging in swags from a panel's top edge. */
    public static void edgeLights(GuiGraphics g, int x, int y, int w, float in) {
        float t = DreamUi.time();
        int swags = Math.max(2, Math.round(w / (float) DreamUi.u(220)));
        float span = w / (float) swags;
        int sag = DreamUi.u(14);
        float px = x, py = y;
        for (int xx = x; xx <= x + w; xx += Math.max(3, DreamUi.u(6))) {
            float u = ((xx - x) % span) / span;
            float yy = y + sag * (1 - (2 * u - 1) * (2 * u - 1));
            if (xx > x) Px.seg(g, px, py, xx, yy, Math.max(1, DreamUi.u(1.6)), shade(0x0E2414, in));
            px = xx;
            py = yy;
        }
        int bw = DreamUi.u(8), bh = bw * 2, gap = DreamUi.u(34), i = 0;
        for (int xx = x + gap / 2; xx < x + w - gap / 4; xx += gap, i++) {
            float u = ((xx - x) % span) / span;
            float yy = y + sag * (1 - (2 * u - 1) * (2 * u - 1));
            int col = Christmas.bulb(i);
            float lit = 0.6F + 0.4F * Mth.sin(t * 2.0F - i * 0.8F);
            int gr = DreamUi.u(18);
            Px.glow(g, xx - gr, Math.round(yy) + bh / 2 - gr, gr * 2, gr * 2, Px.a(col, Math.round(140 * lit * in)));
            pic(
                    g,
                    BULB,
                    xx - bw / 2,
                    Math.round(yy) - DreamUi.u(1),
                    bw,
                    bh,
                    32,
                    64,
                    Px.a(Px.mix(col, 0xFFFFFFFF, 0.25F * lit), Math.round(255 * in)));
        }
    }
}
