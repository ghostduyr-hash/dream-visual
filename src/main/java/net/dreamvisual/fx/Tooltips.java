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
import net.dreamvisual.core.Lang;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Modules;
import net.dreamvisual.core.Setting;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

/** Item tooltips: a frame in the colour of the item's rarity, and how worn it is under its name. */
public final class Tooltips extends Module {
    final Setting.Bool frame = this.add(new Setting.Bool("frame", "Рамка по редкости", true));
    final Setting.Bool durability = this.add(new Setting.Bool("durability", "Прочность", true));

    private static int pendingColour;
    private static long pendingFrame = -1L;

    public Tooltips() {
        super(
                "tooltips",
                "Подсказки предметов",
                "Рамка подсказки по редкости предмета и его прочность",
                Category.UTILITY,
                true);
    }

    public static void register() {
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            Tooltips t = Modules.TOOLTIPS;
            if (t == null || !t.enabled() || stack.isEmpty()) return;
            if (t.durability.on() && stack.isDamageableItem() && !flag.isAdvanced()) {
                int max = stack.getMaxDamage(), left = max - stack.getDamageValue();
                float k = max <= 0 ? 1.0F : (float) left / max;
                ChatFormatting c =
                        k > 0.5F ? ChatFormatting.GREEN : k > 0.2F ? ChatFormatting.GOLD : ChatFormatting.RED;
                lines.add(
                        Math.min(1, lines.size()),
                        Component.literal(Lang.tr("Прочность") + ": ")
                                .withStyle(ChatFormatting.GRAY)
                                .append(Component.literal(left + " / " + max).withStyle(c)));
            }
            if (t.frame.on()) {
                pendingColour = colour(stack);
                pendingFrame = frame();
            }
        });
    }

    private static long frame() {
        return System.nanoTime();
    }

    private static int colour(ItemStack stack) {
        Rarity r = stack.getRarity();
        Integer rgb = r.color().getColor();
        if (r == Rarity.COMMON && !stack.isEnchanted()) return 0;
        if (r == Rarity.COMMON) rgb = 0x9F7BFF; // enchanted: the glint's purple
        return rgb == null ? 0 : 0xFF000000 | rgb;
    }

    /** Over the tooltip's own background: the frame, when an item's tooltip is the one being drawn this frame. */
    public static void frame(GuiGraphics g, int x, int y, int w, int h) {
        if (pendingColour == 0 || frame() - pendingFrame > 60_000_000L) return; // the lines were made for this frame
        int c = pendingColour, soft = (c & 0xFFFFFF) | 0x50000000;
        int x0 = x - 3, y0 = y - 3, x1 = x + w + 3, y1 = y + h + 3;
        g.fill(x0 + 1, y0, x1 - 1, y0 + 1, c);
        g.fill(x0 + 1, y1 - 1, x1 - 1, y1, (c & 0xFFFFFF) | 0xA0000000);
        g.fill(x0, y0 + 1, x0 + 1, y1 - 1, soft);
        g.fill(x1 - 1, y0 + 1, x1, y1 - 1, soft);
        pendingFrame = -1L;
    }
}
