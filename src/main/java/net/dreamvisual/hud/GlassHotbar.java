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

import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.dreamvisual.core.Theme;
import net.dreamvisual.render.Px;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * The hotbar redrawn: one rounded glass panel the size of the game's own (so hearts and the XP bar stay where they
 * are), a pill of the accent colour sliding smoothly to the chosen slot, and the off-hand in its own rounded square.
 */
public final class GlassHotbar extends Module {
    final Setting.Bool glow = this.add(new Setting.Bool("glow", "Свечение выбора", true));
    final Setting.Bool numbers = this.add(new Setting.Bool("numbers", "Номера слотов", false));
    private float shown = -1.0F;
    private long last;

    public GlassHotbar() {
        super(
                "glass_hotbar",
                "Хотбар",
                "Хотбар в стиле Dream Visual: стеклянная панель и плавный выбор слота",
                Category.HUD,
                false);
    }

    /** Draws instead of the game's hotbar; false when the game should draw its own. */
    public boolean render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (!this.enabled() || p == null || mc.options.hideGui || p.isSpectator()) return false;
        int selected = p.getInventory().getSelectedSlot();
        long now = System.nanoTime();
        float dt = this.last == 0 ? 0.016F : Math.min(0.1F, (now - this.last) / 1.0E9F);
        this.last = now;
        if (this.shown < 0.0F) this.shown = selected;
        this.shown += (selected - this.shown) * (float) (1.0 - Math.exp(-dt * 18.0));

        Px.begin(g);
        try {
            double gs = mc.getWindow().getGuiScale();
            int slot = (int) Math.round(20 * gs), pad = (int) Math.round(gs);
            int w = slot * 9 + pad * 2, h = slot + pad * 2;
            int x0 = (Px.width() - w) / 2, y0 = Px.height() - h - (int) Math.round(gs);
            int r = (int) Math.round(6 * gs);
            int accent = Theme.accent() | 0xFF000000;
            Px.shadow(g, x0, y0, w, h, (int) Math.round(10 * gs), 0x90000000);
            Px.round(g, x0, y0, w, h, r, 0xD80A0D16);
            Px.outline(g, x0, y0, w, h, r, 0x30FFFFFF);
            int sx = x0 + pad + Math.round(this.shown * slot);
            if (this.glow.on()) Px.glow(g, sx - slot / 2, y0 - slot / 2, slot * 2, h + slot, Px.a(accent, 70));
            Px.round(g, sx, y0 + pad, slot, slot, (int) Math.round(5 * gs), Px.a(accent, 80));
            Px.outline(g, sx, y0 + pad, slot, slot, (int) Math.round(5 * gs), Px.a(accent, 230));
            for (int i = 0; i < 9; i++) {
                this.item(g, mc, p.getInventory().getItem(i), x0 + pad + i * slot, y0 + pad, slot, gs);
                if (this.numbers.on()) {
                    Px.text(
                            g,
                            String.valueOf(i + 1),
                            x0 + pad + i * slot + (int) Math.round(2 * gs),
                            y0 + pad + (int) Math.round(gs),
                            Px.Weight.SEMIBOLD,
                            (int) Math.round(5 * gs),
                            i == selected ? 0xFFFFFFFF : 0x80FFFFFF);
                }
            }
            ItemStack off = p.getOffhandItem();
            if (!off.isEmpty()) {
                int ox = x0 - slot - pad * 2 - (int) Math.round(6 * gs);
                Px.shadow(g, ox, y0, slot + pad * 2, h, (int) Math.round(8 * gs), 0x80000000);
                Px.round(g, ox, y0, slot + pad * 2, h, r, 0xD80A0D16);
                Px.outline(g, ox, y0, slot + pad * 2, h, r, 0x30FFFFFF);
                this.item(g, mc, off, ox + pad, y0 + pad, slot, gs);
            }
        } finally {
            Px.end(g);
        }
        return true;
    }

    private void item(GuiGraphics g, Minecraft mc, ItemStack st, int x, int y, int slot, double gs) {
        if (st.isEmpty()) return;
        float size = (float) (16 * gs);
        g.pose().pushMatrix();
        g.pose().translate(x + (slot - size) / 2.0F, y + (slot - size) / 2.0F);
        g.pose().scale((float) gs, (float) gs);
        g.renderItem(st, 0, 0);
        g.renderItemDecorations(mc.font, st, 0, 0);
        g.pose().popMatrix();
    }
}
