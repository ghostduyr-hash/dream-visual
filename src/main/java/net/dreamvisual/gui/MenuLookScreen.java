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

import java.nio.file.Files;
import java.util.function.BooleanSupplier;
import net.dreamvisual.core.Config;
import net.dreamvisual.core.Lang;
import net.dreamvisual.core.MenuPrefs;
import net.dreamvisual.core.Modules;
import net.dreamvisual.core.Setting;
import net.dreamvisual.core.Theme;
import net.dreamvisual.core.UiSound;
import net.dreamvisual.render.Anim;
import net.dreamvisual.render.Px;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Util;

/**
 * The main menu's look, drawn as the account screen is: its motion, the background following the cursor and an own
 * picture behind it. The background itself is live behind the panel, so every change shows at once.
 */
public final class MenuLookScreen extends Screen {
    private final Screen parent;
    private final Anim anim = new Anim();
    private final long openedAt = System.nanoTime();
    private float u;
    private int cx, top, panelX, panelY, panelW, panelH;
    private double mouseX, mouseY;

    public MenuLookScreen(Screen parent) {
        super(Component.literal(Lang.tr("Оформление меню")));
        this.parent = parent;
        this.anim.set("open", 0.0F);
    }

    private int s(float v) {
        return Math.max(1, Math.round(v * this.u));
    }

    private int logical(int px) {
        return Math.round((float) px / (float) Px.guiScale());
    }

    private static float ease(float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
    }

    private float enter(float delay) {
        return Theme.animations ? ease(((System.nanoTime() - this.openedAt) / 1.0E9F - delay) / 0.4F) : 1.0F;
    }

    @Override
    protected void init() {
        this.clearWidgets();
        MenuPrefs p = Modules.PREFS;
        this.u = Math.max(0.45F, Math.min(1.35F, Math.min((float) Px.height() / 760.0F, (float) Px.width() / 980.0F)));
        int rowH = this.s(52.0F), pad = this.s(10.0F);
        this.panelW = this.s(440.0F);
        this.panelH = pad * 2 + rowH * 3;
        int buttonsH = this.s(46.0F);
        int block = this.s(30.0F) + this.s(36.0F) + this.panelH + this.s(22.0F) + buttonsH;
        this.cx = Px.width() / 2;
        this.top = (Px.height() - block) / 2;
        this.panelX = this.cx - this.panelW / 2;
        this.panelY = this.top + this.s(30.0F) + this.s(36.0F);
        int ry = this.panelY + pad;
        new Row(
                        "Анимации главного меню",
                        "Плавное открытие и появление пунктов",
                        p.frontAnimations,
                        () -> true,
                        ry,
                        0.08F)
                .addTo(this);
        ry += rowH;
        new Row("Фон движется за курсором", "Картинка чуть следует за мышью", p.frontParallax, () -> true, ry, 0.12F)
                .addTo(this);
        ry += rowH;
        new Row(
                        "Свой фон",
                        Files.isRegularFile(Wallpaper.CUSTOM)
                                ? "Твоя картинка вместо стандартной"
                                : "Сначала выбери картинку ниже",
                        p.customWallpaper,
                        () -> Files.isRegularFile(Wallpaper.CUSTOM),
                        ry,
                        0.16F)
                .addTo(this);
        int by = this.panelY + this.panelH + this.s(22.0F);
        int gap = this.s(12.0F), bw = (this.panelW - gap) / 2;
        new Action("Выбрать картинку…", "w.swatch", this.panelX, by, bw, buttonsH, Wallpaper::pick).addTo(this);
        new Action("Папка с фоном", "w.folder", this.panelX + bw + gap, by, bw, buttonsH, () -> Util.getPlatform()
                        .openFile(Wallpaper.CUSTOM.getParent().toFile()))
                .addTo(this);
        new Back(this.s(26.0F), this.s(22.0F), this::onClose).addTo(this);
    }

    /** A picture chosen in the system dialog switches the own background on: the rows follow by themselves. */
    @Override
    public void tick() {
        boolean file = Files.isRegularFile(Wallpaper.CUSTOM);
        if (file != this.hadFile) {
            this.hadFile = file;
            this.init();
        }
    }

    private boolean hadFile = Files.isRegularFile(Wallpaper.CUSTOM);

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float dt) {}

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        this.anim.frame();
        float opacity = this.anim.to("open", 1.0F, 9.0F);
        this.mouseX = Px.px((double) mx);
        this.mouseY = Px.px((double) my);
        Px.begin(g);
        float old = Px.fade;
        try {
            MenuBackdrop.draw(g);
            g.nextStratum();
            Px.rect(g, 0, 0, Px.width(), Px.height(), Px.a(328458, (int) (80.0F * opacity)));
            float e = this.enter(0.0F);
            Px.fade = opacity * e;
            Px.textCenter(
                    g,
                    Lang.tr("Оформление меню"),
                    this.cx,
                    this.top + Math.round((float) this.s(8.0F) * (1.0F - e)),
                    Px.Weight.SEMIBOLD,
                    this.s(24.0F),
                    0xFFF4F1F8);
            float pk = this.enter(0.05F);
            Px.fade = opacity * pk;
            int py = this.panelY + Math.round((float) this.s(10.0F) * (1.0F - pk));
            int r = this.s(14.0F);
            Px.shadow(g, this.panelX, py + this.s(4.0F), this.panelW, this.panelH, this.s(24.0F), 0x50000000);
            Px.round(g, this.panelX, py, this.panelW, this.panelH, r, 0xB8141220);
            Px.outline(g, this.panelX, py, this.panelW, this.panelH, r, 0x26FFFFFF);
            for (int i = 1; i < 3; i++) {
                int ly = py + this.s(10.0F) + i * this.s(52.0F);
                Px.rect(
                        g,
                        this.panelX + this.s(18.0F),
                        ly,
                        this.panelW - this.s(36.0F),
                        Math.max(1, this.s(1.0F)),
                        0x14FFFFFF);
            }
        } finally {
            Px.fade = old;
            Px.end(g);
        }
        super.render(g, mx, my, delta);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == 256) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        UiSound.play("click");
        Minecraft.getInstance().setScreen(this.parent);
    }

    // ------------------------------------------------------------------ the pieces, as on the account screen

    private abstract class Styled extends Button {
        final Anim hover = new Anim();
        final int px, py, pw, ph;

        Styled(String label, int px, int py, int pw, int ph, Runnable action) {
            super(
                    MenuLookScreen.this.logical(px),
                    MenuLookScreen.this.logical(py),
                    MenuLookScreen.this.logical(pw),
                    MenuLookScreen.this.logical(ph),
                    Component.literal(label),
                    b -> action.run(),
                    sup -> (MutableComponent) sup.get());
            this.px = px;
            this.py = py;
            this.pw = pw;
            this.ph = ph;
            this.hover.set("h", 0.0F);
        }

        void addTo(MenuLookScreen screen) {
            screen.addRenderableWidget(this);
        }

        float delay() {
            return 0.12F;
        }

        @Override
        protected void renderContents(GuiGraphics g, int mx, int my, float delta) {
            this.hover.frame();
            float v = this.hover.to("h", this.active && this.isHoveredOrFocused() ? 1.0F : 0.0F, 14.0F);
            Px.begin(g);
            float old = Px.fade;
            float k = MenuLookScreen.this.enter(this.delay());
            Px.fade = MenuLookScreen.this.anim.to("open", 1.0F, 9.0F) * (this.active ? 1.0F : 0.45F) * k;
            g.pose().pushMatrix();
            g.pose().translate(0.0F, (float) Math.round((float) MenuLookScreen.this.s(10.0F) * (1.0F - k)));
            try {
                this.draw(g, v);
            } finally {
                g.pose().popMatrix();
                Px.fade = old;
                Px.end(g);
            }
        }

        abstract void draw(GuiGraphics g, float v);
    }

    /** A row of the panel: the name, a softer line under it, and a switch at the right. */
    private final class Row extends Styled {
        final String hint;
        final Setting.Bool setting;
        final float delay;

        Row(String name, String hint, Setting.Bool setting, BooleanSupplier can, int y, float delay) {
            super(
                    Lang.tr(name),
                    MenuLookScreen.this.panelX + MenuLookScreen.this.s(8.0F),
                    y,
                    MenuLookScreen.this.panelW - MenuLookScreen.this.s(16.0F),
                    MenuLookScreen.this.s(52.0F),
                    () -> {
                        setting.toggle();
                        Config.dirty();
                        UiSound.play(setting.on() ? "toggle_on" : "toggle_off");
                    });
            this.hint = Lang.tr(hint);
            this.setting = setting;
            this.delay = delay;
            this.active = can.getAsBoolean();
        }

        @Override
        float delay() {
            return this.delay;
        }

        @Override
        void draw(GuiGraphics g, float v) {
            MenuLookScreen sc = MenuLookScreen.this;
            int a1 = Theme.accent() | 0xFF000000;
            if (v > 0.01F)
                Px.round(
                        g,
                        this.px,
                        this.py + sc.s(3.0F),
                        this.pw,
                        this.ph - sc.s(6.0F),
                        sc.s(10.0F),
                        Px.a(0xFFFFFF, (int) (12.0F * v)));
            int tx = this.px + sc.s(12.0F);
            Px.text(
                    g,
                    this.getMessage().getString(),
                    tx,
                    this.py + sc.s(10.0F),
                    Px.Weight.SEMIBOLD,
                    sc.s(14.0F),
                    0xFFF4F1F8);
            Px.text(g, this.hint, tx, this.py + sc.s(29.0F), Px.Weight.MEDIUM, sc.s(11.5F), 0xFF8F889C);
            // the switch: a capsule in the accent when on, the knob sliding across
            boolean on = this.setting.on() && this.active;
            float k = sc.anim.to("sw:" + this.setting.key, on ? 1.0F : 0.0F, 14.0F);
            int sw = sc.s(40.0F), sh = sc.s(22.0F);
            int sx = this.px + this.pw - sc.s(12.0F) - sw, sy = this.py + (this.ph - sh) / 2;
            Px.round(g, sx, sy, sw, sh, sh / 2, Px.mix(0x33FFFFFF, a1, k));
            int kn = sh - sc.s(6.0F);
            int kx = sx + sc.s(3.0F) + Math.round((sw - sc.s(6.0F) - kn) * k);
            Px.round(g, kx, sy + sc.s(3.0F), kn, kn, kn / 2, 0xFFF4F1F8);
        }
    }

    /** A wide button with an icon, as the account screen's "Add offline". */
    private final class Action extends Styled {
        final String icon;

        Action(String label, String icon, int x, int y, int w, int h, Runnable action) {
            super(Lang.tr(label), x, y, w, h, () -> {
                UiSound.play("click");
                action.run();
            });
            this.icon = icon;
        }

        @Override
        float delay() {
            return 0.2F;
        }

        @Override
        void draw(GuiGraphics g, float v) {
            MenuLookScreen sc = MenuLookScreen.this;
            int a2 = Theme.accent2() | 0xFF000000;
            Px.round(g, this.px, this.py, this.pw, this.ph, sc.s(10.0F), Px.mix(0xA6141220, 0xCC1E1B2C, v));
            Px.outline(g, this.px, this.py, this.pw, this.ph, sc.s(10.0F), Px.mix(318767103, 654311423, v));
            String t = this.getMessage().getString();
            int fs = sc.s(14.0F), is = sc.s(16.0F), gap = sc.s(10.0F);
            int tw = Px.textWidth(t, Px.Weight.MEDIUM, fs);
            int x0 = this.px + (this.pw - (is + gap + tw)) / 2, cy = this.py + this.ph / 2;
            Px.icon(g, this.icon, x0, cy - is / 2, is, Px.mix(0xFF8F889C, a2, v));
            Px.text(g, t, x0 + is + gap, cy - fs / 2, Px.Weight.MEDIUM, fs, Px.mix(0xFFCFC9D9, -1, v));
        }
    }

    /** "Back" at the top left, as on the account screen. */
    private final class Back extends Styled {
        Back(int x, int y, Runnable action) {
            super(Lang.tr("Назад"), x, y, MenuLookScreen.this.s(90.0F), MenuLookScreen.this.s(24.0F), action);
        }

        @Override
        float delay() {
            return 0.0F;
        }

        @Override
        void draw(GuiGraphics g, float v) {
            MenuLookScreen sc = MenuLookScreen.this;
            int fs = sc.s(14.0F), is = sc.s(12.0F);
            int c = Px.mix(0xFF8F889C, 0xFFF4F1F8, v);
            Px.icon(g, "w.chev-left", this.px, this.py + (this.ph - is) / 2, is, c);
            Px.text(
                    g,
                    this.getMessage().getString(),
                    this.px + is + sc.s(6.0F),
                    this.py + (this.ph - fs) / 2,
                    Px.Weight.MEDIUM,
                    fs,
                    c);
        }
    }
}
