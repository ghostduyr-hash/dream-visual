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

import com.mojang.blaze3d.platform.Window;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;

/**
 * A window without a frame over the whole screen: looks like fullscreen, but Alt+Tab is instant and other windows can
 * sit over the game. Switched off, the window comes back where and as big as it was.
 */
public final class Borderless extends Module {
    private boolean applied;
    private final int[] was = new int[4];

    public Borderless() {
        super(
                "borderless",
                "Окно без рамки",
                "Игра на весь экран без рамки окна: мгновенный Alt+Tab и окна поверх игры",
                Category.UTILITY,
                false);
    }

    @Override
    public void tick() {
        if (!this.applied) this.apply();
    }

    private void apply() {
        Window w = Minecraft.getInstance().getWindow();
        long h = w.handle();
        if (h == 0L) return;
        if (w.isFullscreen()) w.toggleFullScreen(); // the game's own fullscreen off first
        int[] x = new int[1], y = new int[1], ww = new int[1], hh = new int[1];
        GLFW.glfwGetWindowPos(h, x, y);
        GLFW.glfwGetWindowSize(h, ww, hh);
        this.was[0] = x[0];
        this.was[1] = y[0];
        this.was[2] = ww[0];
        this.was[3] = hh[0];
        long monitor = this.monitorOf(h, x[0] + ww[0] / 2, y[0] + hh[0] / 2);
        GLFWVidMode mode = monitor == 0L ? null : GLFW.glfwGetVideoMode(monitor);
        if (mode == null) return;
        int[] mx = new int[1], my = new int[1];
        GLFW.glfwGetMonitorPos(monitor, mx, my);
        GLFW.glfwSetWindowAttrib(h, GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
        GLFW.glfwSetWindowPos(h, mx[0], my[0]);
        GLFW.glfwSetWindowSize(h, mode.width(), mode.height());
        this.applied = true;
    }

    /** The monitor the middle of the window is on (the main one when it cannot tell). */
    private long monitorOf(long h, int cx, int cy) {
        var all = GLFW.glfwGetMonitors();
        if (all != null) {
            for (int i = 0; i < all.limit(); i++) {
                long m = all.get(i);
                GLFWVidMode mode = GLFW.glfwGetVideoMode(m);
                int[] mx = new int[1], my = new int[1];
                GLFW.glfwGetMonitorPos(m, mx, my);
                if (mode != null
                        && cx >= mx[0]
                        && cx < mx[0] + mode.width()
                        && cy >= my[0]
                        && cy < my[0] + mode.height()) return m;
            }
        }
        return GLFW.glfwGetPrimaryMonitor();
    }

    @Override
    protected void onDisable() {
        if (!this.applied) return;
        this.applied = false;
        long h = Minecraft.getInstance().getWindow().handle();
        GLFW.glfwSetWindowAttrib(h, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
        int w = this.was[2] > 0 ? this.was[2] : 1280, hh = this.was[3] > 0 ? this.was[3] : 720;
        GLFW.glfwSetWindowSize(h, Math.min(w, 1920), Math.min(hh, 1080));
        GLFW.glfwSetWindowPos(h, Math.max(this.was[0], 40), Math.max(this.was[1], 40));
    }
}
