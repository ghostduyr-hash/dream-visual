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
import net.dreamvisual.core.Theme;
import net.dreamvisual.render.Px;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** While a block is being mined: how far along it is, as a short bar and a percent under the crosshair. */
public final class BreakProgress extends Module {
    private float shown, value;

    public BreakProgress() {
        super(
                "break_progress",
                "Прогресс ломания",
                "Полоска и процент под прицелом, пока ломаешь блок",
                Category.UTILITY,
                false);
    }

    public void hud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameMode == null || mc.player == null || mc.options.hideGui) return;
        boolean mining = mc.gameMode.isDestroying();
        int stage = mc.gameMode.getDestroyStage(); // -1 before the first crack, then 0..9
        float want = mining ? Math.max(0.0F, Math.min(1.0F, (stage + 1) / 10.0F)) : 0.0F;
        this.value += (want - this.value) * (want < this.value ? 1.0F : 0.25F);
        this.shown += ((mining ? 1.0F : 0.0F) - this.shown) * 0.25F;
        if (this.shown < 0.03F) return;
        int w = 56, h = 4;
        int x = (Px.width() - w) / 2, y = Px.height() / 2 + 22;
        float old = Px.fade;
        Px.fade = old * this.shown;
        Px.round(g, x - 1, y - 1, w + 2, h + 2, 3, 0x99101014);
        int fill = Math.round(w * this.value);
        if (fill > 0) Px.round(g, x, y, fill, h, 2, (Theme.accent() | 0xFF000000));
        Px.textCenter(
                g, Math.round(this.value * 100.0F) + "%", Px.width() / 2, y + 9, Px.Weight.SEMIBOLD, 11, 0xFFF2F2F7);
        Px.fade = old;
    }
}
