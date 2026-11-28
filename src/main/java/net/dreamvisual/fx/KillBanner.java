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
package net.dreamvisual.fx;

import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.dreamvisual.core.Theme;
import net.dreamvisual.render.Px;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * A banner for a kill, as shooters show a streak: KILL, DOUBLE KILL, TRIPLE KILL... with the name of who fell. It pops
 * in, holds for two seconds and fades; a line under it runs out with the time. A few rectangles and two lines of text,
 * so it costs nothing to draw.
 */
public final class KillBanner extends Module {
    private static final long SHOWN = 2400L;
    private static final String[] WORDS = {"KILL", "DOUBLE KILL", "TRIPLE KILL", "QUADRA KILL", "PENTA KILL"};
    private final Setting.Bool victim = this.add(new Setting.Bool("victim", "Показывать ник", true));

    private String title = "", name = "";
    private long at;
    private int streak;

    public KillBanner() {
        super(
                "kill_banner",
                "Баннер убийств",
                "Надпись при убийстве, как в шутерах: KILL, DOUBLE KILL, TRIPLE KILL… и ник побеждённого",
                Category.COMBAT,
                false);
    }

    /** From the session's kill count: the streak so far and who fell. */
    public void kill(int streakNow, String who) {
        if (!this.enabled()) return;
        this.streak = streakNow;
        this.title = streakNow <= WORDS.length ? WORDS[Math.max(1, streakNow) - 1] : "RAMPAGE ×" + streakNow;
        this.name = who == null ? "" : who;
        this.at = System.currentTimeMillis();
    }

    public void hud(GuiGraphics g) {
        long age = System.currentTimeMillis() - this.at;
        if (age < 0 || age > SHOWN || this.title.isEmpty() || Minecraft.getInstance().options.hideGui) return;
        float t = age / (float) SHOWN;
        float in = Math.min(1.0F, age / 160.0F);
        float pop = 1.0F + 0.35F * (1.0F - in) * (1.0F - in); // lands from a little larger
        float alpha = t > 0.8F ? (1.0F - t) / 0.2F : in;
        int acc = this.streak >= 3 ? 0xFFFFB347 : (Theme.accent() | 0xFF000000);
        int cx = Px.width() / 2, cy = Math.round(Px.height() * 0.24F);
        int fs = 30;
        float old = Px.fade;
        Px.fade = old * alpha;
        g.pose().pushMatrix();
        g.pose().translate((float) cx, (float) cy);
        g.pose().scale(pop, pop);
        g.pose().translate((float) -cx, (float) -cy);
        int w = Math.max(Px.textWidth(this.title, Px.Weight.SEMIBOLD, fs), 120) + 56;
        Px.hgrad(g, cx - w / 2, cy - 26, w / 2, 52, 0x00000000, 0x99101014);
        Px.hgrad(g, cx, cy - 26, w / 2, 52, 0x99101014, 0x00000000);
        Px.textCenter(g, this.title, cx + 1, cy - 19, Px.Weight.SEMIBOLD, fs, 0x66000000);
        Px.textCenter(g, this.title, cx, cy - 20, Px.Weight.SEMIBOLD, fs, 0xFFFFFFFF);
        int line = Math.round((w - 80) * (1.0F - t));
        Px.round(g, cx - line / 2, cy + 18, line, 3, 1, acc);
        if (this.victim.on() && !this.name.isEmpty())
            Px.textCenter(g, this.name, cx, cy + 28, Px.Weight.MEDIUM, 13, (acc & 0x00FFFFFF) | 0xFF000000);
        g.pose().popMatrix();
        Px.fade = old;
    }
}
