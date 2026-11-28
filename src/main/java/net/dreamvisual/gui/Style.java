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

import java.util.HashMap;
import java.util.Map;
import net.dreamvisual.core.Modules;
import net.dreamvisual.core.Theme;
import net.dreamvisual.core.ThemeStudio;
import net.dreamvisual.render.Anim;
import net.dreamvisual.render.Px;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** Shared colours and small helpers for the client's dialogs and pickers (the old menu's palette). */
public final class Style {
    private static final Map<String, ItemStack> ICONS = new HashMap<>();

    private Style() {}

    static Theme.Palette T() {
        return Theme.p();
    }

    static boolean light() {
        return Theme.p().light();
    }

    static int acc() {
        return Theme.accent() | 0xFF000000;
    }

    static int accText() {
        return acc();
    }

    static float ease(float t) {
        return Anim.easeOutCubic(Math.max(0.0F, Math.min(1.0F, t)));
    }

    static boolean leftHeld() {
        return GLFW.glfwGetMouseButton(Minecraft.getInstance().getWindow().handle(), 0) == 1;
    }

    static void glyph(GuiGraphics g, String name, int x, int y, int size, int line) {
        Px.icon(g, Px.hasIcon("a." + name) ? "a." + name : name, x, y, size, line);
    }

    /** The theme studio's colours, while the player's own theme is on; null otherwise. */
    private static ThemeStudio own() {
        return Theme.studio() ? Modules.THEMES : null;
    }

    static int panelBg() {
        ThemeStudio o = own();
        if (o != null) return o.panelBg();
        return light() ? 0xFFF4F4F6 : 0xF20A0C15;
    }

    static int cardBg() {
        ThemeStudio o = own();
        if (o != null) return o.cardBg();
        return light() ? -1 : 0xFF111422;
    }

    static int cardHi() {
        ThemeStudio o = own();
        if (o != null) return o.cardHi();
        return light() ? 0xFFECECEF : 0xFF181C2D;
    }

    static int field() {
        ThemeStudio o = own();
        if (o != null) return o.fieldBg();
        return light() ? 0xFFE6E6EA : 0xFF151829;
    }

    static int label() {
        ThemeStudio o = own();
        if (o != null) return o.label();
        return light() ? 0xFF2A2A31 : 0xFFEDF0FB;
    }

    static int sub() {
        ThemeStudio o = own();
        if (o != null) return o.sub();
        return light() ? 0xFF6A6A74 : 0xFF9AA1BE;
    }

    static int faint() {
        ThemeStudio o = own();
        if (o != null) return o.faint();
        return light() ? 0xFF9C9CA6 : 0xFF5E6483;
    }

    static int edgeSmall() {
        ThemeStudio o = own();
        if (o != null) return o.edge(0.07F);
        return light() ? 0xFFE0E0E5 : 0xFF1B1F31;
    }

    static int edgeMedium() {
        ThemeStudio o = own();
        if (o != null) return o.edge(0.1F);
        return light() ? 0xFFD6D6DC : 0xFF242A40;
    }

    static int hairline(int alpha) {
        return light() ? Px.a(0, alpha + 8) : Px.a(0xFFFFFF, alpha);
    }

    static ItemStack icon(String id) {
        return ICONS.computeIfAbsent(id, k -> new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(k))));
    }
}
