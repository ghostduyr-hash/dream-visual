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

import net.dreamvisual.DreamVisual;
import net.dreamvisual.gui.AccountManagerScreen;
import net.dreamvisual.render.Px;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.options.OptionsScreen;

/** The Dream title screen: the logo, five big doors, the time, and who is playing. */
public final class DreamTitle extends DreamScreen {
    private static final String[][] NAV = {
        {"play", "a.world", "Одиночная игра", "Твои миры"},
        {"online", "a.server-s", "Сетевая игра", "Твои серверы"},
        {"dream", "a.sparkle", "Dream меню", "Модули, темы и гардероб"},
        {"options", "a.settings", "Настройки", "Графика, звук и управление"},
        {"quit", "a.power", "Выход", "До встречи"},
    };
    private static String version;

    public DreamTitle() {
        super("Dream Visual", null);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    private static String version() {
        if (version == null) {
            version = FabricLoader.getInstance()
                    .getModContainer(DreamVisual.ID)
                    .map(c -> c.getMetadata().getVersion().getFriendlyString())
                    .orElse("");
        }
        return version;
    }

    private void go(String id) {
        switch (id) {
            case "play" -> this.minecraft.setScreen(new DreamWorlds(this));
            case "online" -> this.minecraft.setScreen(new DreamServers(this));
            case "dream" -> this.minecraft.setScreen(new DreamPanel(this));
            case "options" -> this.minecraft.setScreen(new OptionsScreen(this, this.minecraft.options));
            default -> this.minecraft.stop();
        }
    }

    @Override
    protected void draw(GuiGraphics g, float dt) {
        int w = Px.width(), h = Px.height();
        float in = this.opened;
        int cx = w / 2;

        // deep space with the lit edge of a planet low across the bottom
        DreamUi.backdrop(g, in);

        // the logo in 3D, turning in the middle
        int size = Math.round(h * 0.44F);
        int lx0 = cx - size / 2, ly0 = Math.round(h * 0.07F);
        com.mojang.blaze3d.platform.Window win = this.minecraft.getWindow();
        double kk = (double) win.getGuiScaledWidth() / (double) Math.max(1, win.getWidth());
        int gx0 = (int) Math.floor(lx0 * kk), gy0 = (int) Math.floor(ly0 * kk);
        int gx1 = (int) Math.ceil((lx0 + size) * kk), gy1 = (int) Math.ceil((ly0 + size) * kk);
        if (gx1 > gx0 && gy1 > gy0) {
            ((net.dreamvisual.mixin.GuiGraphicsAccess) g)
                    .dreamvisual$state()
                    .submitPicturesInPictureState(
                            new net.dreamvisual.fx.TitleScene.Picture(gx0, gy0, gx1, gy1, (gy1 - gy0) / 3.0F));
        }
        g.nextStratum();

        // the wordmark, in dots
        int top = ly0 + size + DreamUi.u(4) + Math.round((1 - in) * DreamUi.u(20));
        int fs = DreamUi.u(66);
        String word = "DREAM";
        int tw = 0;
        for (int i = 0; i < word.length(); i++)
            tw += Px.textWidth(word.substring(i, i + 1), Px.Weight.BOLD, fs) + DreamUi.u(10);
        tw -= DreamUi.u(10);
        int lx = cx - tw / 2;
        int wx = lx;
        boolean xmas = net.dreamvisual.fx.Christmas.menuOn();
        for (int i = 0; i < word.length(); i++) {
            String ch = word.substring(i, i + 1);
            Px.text(g, ch, lx, top, Px.Weight.BOLD, fs, Px.a(0xEDEDF2, Math.round(255 * in)));
            lx += Px.textWidth(ch, Px.Weight.BOLD, fs) + DreamUi.u(10);
        }
        int step = Math.max(3, DreamUi.u(4));
        for (int x = wx - 2; x < lx + 2; x += step) Px.rect(g, x, top - 2, 1, fs + 6, 0xFF04050A);
        for (int y = top - 2; y < top + fs + 4; y += step) Px.rect(g, wx - 2, y, lx - wx + 4, 1, 0xFF04050A);
        if (xmas) { // snow lying on each letter, over the dot grid
            for (int i = 0, sx = wx; i < word.length(); i++) {
                int cw = Px.textWidth(word.substring(i, i + 1), Px.Weight.BOLD, fs);
                net.dreamvisual.gui.XmasDecor.cap(g, sx, top + Math.round(fs * 0.12F), cw, DreamUi.u(18), in);
                sx += cw + DreamUi.u(10);
            }
        }
        Px.textCenter(
                g,
                (net.dreamvisual.fx.Christmas.menuOn() ? tr("С Новым годом и Рождеством!") : tr("визуальный клиент"))
                        + " · 1.21.11",
                cx,
                top + fs + DreamUi.u(10),
                Px.Weight.MEDIUM,
                DreamUi.u(14),
                Px.a(DreamUi.FAINT, Math.round(255 * in)));

        // the buttons
        int bw = DreamUi.u(380), bh = DreamUi.u(42), gap = DreamUi.u(8);
        int bx = cx - bw / 2;
        int by = top + fs + DreamUi.u(46);
        String[][] rows = {{"play", "Одиночная игра"}, {"online", "Сетевая игра"}, {"dream", "Dream меню"}};
        for (int i = 0; i < rows.length; i++) {
            float app = DreamUi.ease(in * 1.6F - i * 0.12F);
            this.flat(g, rows[i][0], rows[i][1], bx, by + i * (bh + gap), bw, bh, app);
        }
        int y3 = by + rows.length * (bh + gap);
        int half = (bw - gap) / 2;
        float app = DreamUi.ease(in * 1.6F - 0.36F);
        this.flat(g, "options", "Настройки", bx, y3, half, bh, app);
        this.flat(g, "quit", "Выйти из игры", bx + half + gap, y3, bw - half - gap, bh, app);
        // who is playing: a click opens the account switcher
        String name = this.minecraft.getUser().getName();
        float ah = this.hover("account");
        int afs = DreamUi.u(14);
        String line = tr("Текущий аккаунт") + ": " + name + "  ·  " + tr("сменить");
        int aw = Px.textWidth(line, Px.Weight.MEDIUM, afs) + DreamUi.u(28);
        int ahh = afs + DreamUi.u(14);
        int ax = cx - aw / 2, ay = y3 + bh + DreamUi.u(9);
        if (ah > 0.01F) {
            Px.round(g, ax, ay, aw, ahh, ahh / 2, Px.a(0x1E2029, Math.round(200 * ah * in)));
        }
        Px.textCenter(
                g,
                line,
                cx,
                ay + (ahh - afs) / 2,
                Px.Weight.MEDIUM,
                afs,
                Px.a(Px.mix(DreamUi.MUTED, 0xFFFFFF, ah), Math.round(255 * in)));
        this.hit("account", ax, ay, aw, ahh, () -> this.minecraft.setScreen(new AccountManagerScreen(this)));
        Px.text(
                g,
                "Dream Visual " + version() + " · " + tr("на базе") + " Arcanic Visuals · GPL-3.0",
                DreamUi.u(24),
                h - DreamUi.u(34),
                Px.Weight.MEDIUM,
                DreamUi.u(12),
                DreamUi.FAINT);
    }

    /** One flat dark button: lifts a shade and gets an accent edge under the mouse. */
    private void flat(GuiGraphics g, String id, String label, int x, int y, int w, int h, float app) {
        float hv = this.hover(id);
        boolean quit = id.equals("quit");
        int r = DreamUi.u(8);
        Px.round(g, x, y, w, h, r, Px.a(Px.mix(0x121318, 0x1E2029, hv), Math.round(255 * app)));
        Px.outline(
                g,
                x,
                y,
                w,
                h,
                r,
                Px.a(Px.mix(0xFFFFFF, quit ? DreamUi.DANGER : DreamUi.accent(), hv), Math.round((28 + 70 * hv) * app)));
        int fs = DreamUi.u(16);
        Px.textCenter(
                g,
                tr(label),
                x + w / 2,
                y + (h - fs) / 2,
                Px.Weight.MEDIUM,
                fs,
                Px.a(Px.mix(0xC9CAD2, 0xFFFFFF, hv), Math.round(255 * app)));
        if (net.dreamvisual.fx.Christmas.menuOn())
            net.dreamvisual.gui.XmasDecor.cap(g, x + r / 2, y, w - r, DreamUi.u(14), app);
        this.hit(id, x, y, w, h, () -> this.go(id));
    }
}
