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

import net.dreamvisual.core.Lang;
import net.dreamvisual.core.Modules;
import net.dreamvisual.core.Theme;
import net.dreamvisual.hud.DynamicIsland;
import net.dreamvisual.hud.HudModule;
import net.dreamvisual.render.Px;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LevelLoadingScreen;

public final class FrontEndLoading {
    public static final float LEAVE_MS = 1500.0F;
    private static final float LAND_MS = 880.0F;
    private static long splashLeaving = -1L;
    private static long worldLeaving = -1L;
    private static boolean worldPending;
    private static float shownBar;
    private static long lastBar = -1L;

    private FrontEndLoading() {}

    public static void draw(GuiGraphics g, float progress, float opacity, String message, boolean ready) {
        draw(g, progress, opacity, message, ready, false);
    }

    public static void draw(
            GuiGraphics g, float progress, float opacity, String message, boolean ready, boolean resourceLoading) {
        scene(g, progress, opacity, message, ready, resourceLoading, -1.0F);
    }

    private static float smooth(float a, float b, float t) {
        float x = Math.max(0.0F, Math.min(1.0F, (t - a) / (b - a)));
        return x * x * (3.0F - 2.0F * x);
    }

    private static float since(long start) {
        return start < 0L ? -1.0F : (float) (System.nanoTime() - start) / 1000000.0F;
    }

    private static DynamicIsland island() {
        for (HudModule h : Modules.HUD) {
            if (h instanceof DynamicIsland d) {
                if (d.enabled()) {
                    return d;
                }
            }
        }

        return null;
    }

    public static void splashLeaving() {
        if (splashLeaving < 0L) {
            splashLeaving = System.nanoTime();
            DynamicIsland d = island();
            if (d != null && Minecraft.getInstance().level == null) {
                d.joined();
            }
        }
    }

    public static void splashGone() {
        splashLeaving = -1L;
    }

    public static float splashMs() {
        return Theme.animations ? since(splashLeaving) : -1.0F;
    }

    public static boolean splashReleased() {
        Minecraft mc = Minecraft.getInstance();
        return mc.getOverlay() == null || splashMs() >= 880.0F;
    }

    public static void world() {
        worldPending = true;
        worldLeaving = -1L;
    }

    public static boolean holdsIsland() {
        if (!Theme.animations) {
            return false;
        } else if (worldPending) {
            return worldLeaving < 0L || since(worldLeaving) < 880.0F;
        } else {
            return splashLeaving >= 0L && since(splashLeaving) < 880.0F;
        }
    }

    public static void worldOutro(GuiGraphics g) {
        if (worldPending) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.player != null) {
                if (mc.screen != null) {
                    if (!(mc.screen instanceof LevelLoadingScreen)) {
                        worldPending = false;
                    }

                } else {
                    if (worldLeaving < 0L) {
                        worldLeaving = System.nanoTime();
                    }

                    float ms = since(worldLeaving);
                    if (!(ms >= 1500.0F) && Theme.animations) {
                        g.nextStratum();
                        Px.end(g);

                        try {
                            scene(g, 1.0F, 1.0F, "Подготовка мира", true, false, ms);
                        } finally {
                            Px.begin(g);
                        }

                    } else {
                        worldPending = false;
                        worldLeaving = -1L;
                    }
                }
            } else {
                worldPending = false;
            }
        }
    }

    public static void scene(
            GuiGraphics g,
            float progress,
            float opacity,
            String message,
            boolean ready,
            boolean resourceLoading,
            float leaving) {
        if (!(opacity <= 0.0F)) {
            progress = Math.max(0.0F, Math.min(1.0F, progress));
            g.nextStratum();
            Px.begin(g);
            float old = Px.fade;
            if (leaving >= 0.0F) {
                shownBar = Math.max(shownBar, progress);
            }

            boolean out = leaving >= 0.0F;
            float ui = out ? 1.0F - smooth(0.0F, 320.0F, leaving) : 1.0F;
            float bg = out ? 1.0F - smooth(250.0F, 1050.0F, leaving) : 1.0F;
            if (out) {
                progress = Math.max(progress, Math.min(1.0F, progress + leaving / 300.0F));
            }

            try {
                // Dream loading, in the main menu's look: space, the planet's edge, the logo, DREAM in dots, a thin bar
                Px.fade = opacity * bg;
                net.dreamvisual.gui.dream.DreamUi.backdrop(g, opacity * bg);
                int w = Px.width();
                int h = Px.height();
                int cx = w / 2;
                float t = (System.nanoTime() / 1_000_000L % 3_600_000L) / 1000.0F;
                int acc = Theme.accent() | 0xFF000000;
                int ls = Math.round(h * 0.36F);
                int ly = Math.round(h * 0.1F);
                g.nextStratum();
                if (resourceLoading) {
                    // the game's textures are still loading: the flat logo, breathing
                    float breathe = 0.5F + 0.5F * (float) Math.sin(t * 2.0);
                    int gl = Math.round(ls * (1.5F + 0.15F * breathe));
                    Px.glow(g, cx - gl / 2, ly + ls / 2 - gl / 2, gl, gl, Px.a(acc, Math.round(60 + 40 * breathe)));
                    int m = Math.round(ls * 0.6F);
                    g.nextStratum();
                    net.dreamvisual.render.BrandLogo.mark(g, cx - m / 2, ly + (ls - m) / 2, m, Px.fade);
                } else {
                    net.dreamvisual.gui.dream.DreamUi.logo3d(g, cx - ls / 2, ly, ls);
                }
                g.nextStratum();
                Px.fade = opacity * ui;
                int ws = net.dreamvisual.gui.dream.DreamUi.u(58);
                int wy = ly + ls + net.dreamvisual.gui.dream.DreamUi.u(6);
                net.dreamvisual.gui.dream.DreamUi.wordmark(g, cx, wy, ws, 1.0F, 0xFF04050A);
                int bw = Math.min(net.dreamvisual.gui.dream.DreamUi.u(420), w * 2 / 3);
                int bh = Math.max(2, net.dreamvisual.gui.dream.DreamUi.u(3));
                int by = wy + ws + net.dreamvisual.gui.dream.DreamUi.u(70);
                int fs = net.dreamvisual.gui.dream.DreamUi.u(14);
                if (ui > 0.0F) {
                    long now = System.nanoTime();
                    float dt = lastBar < 0L ? 0.0F : Math.min(0.1F, (float) (now - lastBar) / 1.0E9F);
                    lastBar = now;
                    if (progress < shownBar - 0.25F) {
                        shownBar = 0.0F;
                    }
                    shownBar = Theme.animations
                            ? shownBar
                                    + (Math.max(shownBar, progress) - shownBar)
                                            * (1.0F - (float) Math.exp((double) (-dt * 5.0F)))
                            : progress;
                    if (ready) {
                        Px.text(
                                g,
                                Lang.tr(message),
                                cx - bw / 2,
                                by - net.dreamvisual.gui.dream.DreamUi.u(26),
                                Px.Weight.MEDIUM,
                                fs,
                                0xFF9C9EA8);
                    }
                    Px.textRight(
                            g,
                            Math.round(shownBar * 100) + "%",
                            cx + bw / 2,
                            by - net.dreamvisual.gui.dream.DreamUi.u(26),
                            Px.Weight.SEMIBOLD,
                            fs,
                            0xFFEDEDF2);
                    Px.round(g, cx - bw / 2, by, bw, bh, bh / 2, 0x1FFFFFFF);
                    int fw = Math.max(bh, Math.round((float) bw * shownBar));
                    Px.round(g, cx - bw / 2, by, fw, bh, bh / 2, 0xFFEDEDF2);
                    Px.glow(g, cx - bw / 2 + fw - bh * 6, by - bh * 5, bh * 12, bh * 11, Px.a(0xFFFFFF, 90));
                    // a tip, changing every few seconds
                    String[] tips = {
                        "Клавиша меню открывает Dream Control",
                        "Правый клик по модулю — его настройки",
                        "Ctrl F в меню — поиск модулей",
                        "Зима и сакура: Ambience, пункт «Сезон»",
                        "Цвет логотипа и меню берётся из темы"
                    };
                    String tip = Lang.tr(tips[(int) (t / 4.0F) % tips.length]);
                    Px.textCenter(
                            g,
                            tip,
                            cx,
                            h - net.dreamvisual.gui.dream.DreamUi.u(70),
                            Px.Weight.MEDIUM,
                            net.dreamvisual.gui.dream.DreamUi.u(14),
                            0xFF5F616B);
                }
            } finally {
                Px.fade = old;
                Px.end(g);
            }
        }
    }
}
