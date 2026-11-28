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

import java.util.Locale;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Lang;
import net.dreamvisual.core.Module;
import net.dreamvisual.render.Px;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * While gliding on an elytra: speed, height above the ground, how much of the elytra is left and how many rockets -
 * one strip over the hotbar, red where it is about to hurt (the elytra nearly broken, the ground close and fast).
 */
public final class ElytraHud extends Module {
    private double speed; // blocks per second, smoothed
    private float shown;

    public ElytraHud() {
        super(
                "elytra_hud",
                "Elytra HUD",
                "На элитрах: скорость, высота над землёй, прочность элитр и запас ракет",
                Category.UTILITY,
                false);
    }

    @Override
    public void tick() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        double now = p.position().distanceTo(new net.minecraft.world.phys.Vec3(p.xo, p.yo, p.zo)) * 20.0;
        this.speed += (now - this.speed) * 0.3;
    }

    public void hud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.options.hideGui) return;
        boolean flying = p.isFallFlying();
        this.shown += ((flying ? 1.0F : 0.0F) - this.shown) * 0.2F;
        if (this.shown < 0.02F) return;
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        int left =
                chest.isDamageableItem() ? 100 - chest.getDamageValue() * 100 / Math.max(1, chest.getMaxDamage()) : 100;
        int rockets = p.getInventory().countItem(Items.FIREWORK_ROCKET);
        int ground = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ());
        int height = Math.max(0, (int) Math.floor(p.getY()) - ground);
        boolean lowElytra = left <= 10;
        boolean crash = height < 12 && p.getDeltaMovement().y < -0.6;

        String[] labels = {Lang.tr("Скорость"), Lang.tr("Высота"), Lang.tr("Элитры"), Lang.tr("Ракеты")};
        String[] values = {
            String.format(Locale.ROOT, "%.0f", this.speed) + " " + Lang.tr("бл/с"),
            height + " " + Lang.tr("м"),
            left + "%",
            String.valueOf(rockets)
        };
        int[] colours = {
            0xFFF2F2F7,
            crash ? 0xFFFF5A5A : 0xFFF2F2F7,
            lowElytra ? 0xFFFF5A5A : 0xFFF2F2F7,
            rockets == 0 ? 0xFFFFB347 : 0xFFF2F2F7
        };
        int cell = 96, h = 44, w = cell * labels.length;
        int x = (Px.width() - w) / 2;
        int y = Px.height() - 190 - Math.round((1.0F - this.shown) * 12.0F);
        float old = Px.fade;
        Px.fade = old * this.shown;
        Px.round(g, x, y, w, h, 14, 0xCC121218);
        Px.outline(g, x, y, w, h, 14, lowElytra || crash ? 0xAAFF5A5A : 0x33FFFFFF);
        for (int i = 0; i < labels.length; i++) {
            int cx = x + cell * i + cell / 2;
            Px.textCenter(g, labels[i], cx, y + 7, Px.Weight.MEDIUM, 10, 0xFF9A9AA6);
            Px.textCenter(g, values[i], cx, y + 21, Px.Weight.SEMIBOLD, 14, colours[i]);
            if (i > 0) Px.round(g, x + cell * i, y + 10, 1, h - 20, 0, 0x22FFFFFF);
        }
        Px.fade = old;
    }
}
