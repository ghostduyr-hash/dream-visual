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
package net.dreamvisual.render;

import net.dreamvisual.core.Theme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * The Dream Visual "D" logo. The texture is a white mask (alpha = brightness of the original photo), so it is tinted
 * with the current theme accent when drawn; a second white "glint" layer keeps the bulb cores bright on any colour.
 */
public final class BrandLogo {
    private static final Identifier MARK =
            Identifier.fromNamespaceAndPath("dreamvisual", "textures/gui/dream_mark.png");
    private static final Identifier GLINT =
            Identifier.fromNamespaceAndPath("dreamvisual", "textures/gui/dream_mark_glint.png");
    /** The Merry Christmas logo: the glass D in a Santa hat, wrapped in green lights, on its snowy night. */
    private static final Identifier XMAS = Identifier.fromNamespaceAndPath("dreamvisual", "textures/xmas/logo.png");

    private static final int TEX = 256;
    private static final long STARTED = System.nanoTime();

    private BrandLogo() {}

    public static void idle(GuiGraphics g, int x, int y, int targetSize) {
        mark(g, x, y, targetSize, Px.fade);
    }

    public static void mark(GuiGraphics g, int x, int y, int targetSize, float opacity) {
        if (opacity <= 0.0F) return;
        int alpha = Math.round(Math.min(1.0F, opacity) * 255.0F);
        if (net.dreamvisual.fx.Christmas.on()) {
            blit(g, XMAS, x, y, targetSize, Px.a(0xFFFFFF, alpha));
            return;
        }
        blit(g, MARK, x, y, targetSize, Px.a(Theme.accent(), alpha));
        blit(g, GLINT, x, y, targetSize, Px.a(0xFFFFFF, Math.round(alpha * 0.85F)));
    }

    /** Kept for callers of the old animated logo: draws the themed mark with a gentle glow pulse. */
    public static void draw(GuiGraphics g, int x, int y, int targetSize, float opacity) {
        drawFrom(g, x, y, targetSize, opacity, -1L);
    }

    public static void drawFrom(GuiGraphics g, int x, int y, int targetSize, float opacity, long since) {
        if (opacity <= 0.0F) return;
        float pulse = 1.0F;
        if (Theme.animations) {
            double t = (System.nanoTime() - (since < 0L ? STARTED : since)) / 1.0E9;
            pulse = 0.88F + 0.12F * (float) (0.5 + 0.5 * Math.sin(t * 2.2));
        }
        mark(g, x, y, targetSize, opacity * pulse);
    }

    public static long started() {
        return STARTED;
    }

    private static void blit(GuiGraphics g, Identifier tex, int x, int y, int size, int color) {
        g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0F, 0.0F, size, size, TEX, TEX, TEX, TEX, color);
    }
}
