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
package net.dreamvisual.hud;

import net.dreamvisual.core.Lang;
import net.dreamvisual.core.Modules;
import net.dreamvisual.core.Setting;
import net.dreamvisual.helper.Waypoints;
import net.dreamvisual.render.Px;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;

/** The compass strip across the top of the screen, as shooters draw it: the sides of the world, degrees and marks. */
public final class Compass extends HudModule {
    private static final float WIDTH = 150.0F,
            HEIGHT = 17.0F,
            SPAN = 80.0F; // units; degrees from the middle to an edge
    private static final String[] RU = {"С", "СВ", "В", "ЮВ", "Ю", "ЮЗ", "З", "СЗ"};
    private static final String[] EN = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

    final Setting.Bool degrees = this.add(new Setting.Bool("degrees", "Градусы", true));
    final Setting.Bool marks = this.add(new Setting.Bool("marks", "Метки", true));

    public Compass() {
        super(
                "compass",
                "Компас",
                "Полоса со сторонами света, градусами и твоими метками сверху экрана",
                false,
                0.42,
                0.072);
    }

    /** The bearing, 0 at north and 90 at east, of where you look. */
    private static float bearing(LocalPlayer p, float pt) {
        return (float) (((p.getViewYRot(pt) + 180.0) % 360.0 + 360.0) % 360.0);
    }

    private static float diff(float a, float b) {
        float d = (a - b) % 360.0F;
        if (d > 180.0F) d -= 360.0F;
        if (d < -180.0F) d += 360.0F;
        return d;
    }

    @Override
    public void render(GuiGraphics g, boolean editing) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        this.w = Math.round(this.u(WIDTH));
        this.h = Math.round(this.u(HEIGHT));
        this.panel(g, 0.0F, 0.0F, WIDTH, HEIGHT, HEIGHT / 2.0F);
        if (p == null) return;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float b = bearing(p, pt);
        float mid = WIDTH / 2.0F, perDeg = (WIDTH / 2.0F - 8.0F) / SPAN;
        String[] names = Lang.english() ? EN : RU;
        g.enableScissor(0, 0, this.w, this.h);
        for (int a = 0; a < 360; a += 15) {
            float d = diff(a, b);
            if (Math.abs(d) > SPAN) continue;
            float x = mid + d * perDeg;
            float fade = 1.0F - Math.max(0.0F, (Math.abs(d) - SPAN * 0.6F) / (SPAN * 0.4F)); // softer at the ends
            if (a % 45 == 0) {
                boolean main = a % 90 == 0;
                String n = names[a / 45];
                float size = main ? 7.0F : 5.6F;
                int colour = a == 0 ? accentInk() : main ? PANEL_TEXT : PANEL_MUTED;
                this.cText(
                        g,
                        FACE_BOLD,
                        n,
                        x - tWidth(FACE_BOLD, n, size) / 2.0F,
                        HEIGHT / 2.0F,
                        size,
                        Px.am(colour, fade));
            } else {
                this.wRect(g, x - 0.35F, HEIGHT / 2.0F - 1.6F, 0.7F, 3.2F, Px.am(0x66FFFFFF, fade));
            }
        }
        // the marks: a dot on the strip, pinned to its edge when it is behind you
        if (this.marks.on() && Modules.MARKS != null) {
            for (Waypoints.Point m : Modules.MARKS.points()) {
                float to = (float) Math.toDegrees(Math.atan2(m.x() - p.getX(), -(m.z() - p.getZ())));
                float d = Math.max(-SPAN, Math.min(SPAN, diff((to + 360.0F) % 360.0F, b)));
                float x = mid + d * perDeg;
                this.rRound(g, x - 1.6F, 1.2F, 3.2F, 3.2F, 1.6F, m.colour());
            }
        }
        g.disableScissor();
        // the middle: where you look, and the exact bearing under it
        this.rRound(g, mid - 0.5F, 0.8F, 1.0F, 2.6F, 0.5F, accentInk());
        if (this.degrees.on()) {
            String deg = Math.round(b) % 360 + "°";
            float tw = tWidth(FACE_SEMI, deg, 5.0F) + 6.0F;
            this.rRound(g, mid - tw / 2.0F, HEIGHT + 1.5F, tw, 8.0F, 4.0F, panelFill());
            this.cText(g, FACE_SEMI, deg, mid - tw / 2.0F + 3.0F, HEIGHT + 5.5F, 5.0F, PANEL_TEXT);
            this.h = Math.round(this.u(HEIGHT + 10.0F));
        }
        this.glare(g, 0.0F, 0.0F, WIDTH, HEIGHT, HEIGHT / 2.0F);
    }
}
