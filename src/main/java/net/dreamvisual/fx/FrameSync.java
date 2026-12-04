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
import net.minecraft.client.Minecraft;

/**
 * Frame Sync: no more frames than the monitor can show. Frames above its refresh rate are never seen, they only heat
 * the graphics card and the processor and take time from the rest of the game, so the frame rate is held at the
 * monitor's own rate (found by itself, from the monitor the window is on) or at a number of the player's. The game's
 * own lower limits (its FPS setting, menus, a minimised window) still win. Unlike the vanilla limit, it also works above
 * 260 FPS, for 280-360 Hz monitors.
 */
public final class FrameSync extends Module {
    public static final String MONITOR = "Как у монитора";
    public static final String OWN = "Своя";

    public final Setting.Mode source = this.add(new Setting.Mode("source", "Частота", MONITOR, MONITOR, OWN));
    public final Setting.Num fps = this.add(new Setting.Num("fps", "Свой предел", 144.0, 30.0, 360.0, 5.0, " FPS"));

    private static FrameSync instance;

    public FrameSync() {
        super(
                "frame_sync",
                "Frame Sync",
                "Держит FPS на частоте монитора: кадры сверх неё не видны, а только греют видеокарту и"
                        + " процессор. Частота определяется сама, работает и выше 260 Гц.",
                Category.VISUALS,
                false);
        instance = this;
    }

    public static boolean on() {
        return instance != null && instance.enabled();
    }

    /** The frame rate to hold now: the monitor's, or the player's own number. */
    public static int target() {
        if (OWN.equals(instance.source.get())) return (int) Math.round(instance.fps.get());
        Minecraft mc = Minecraft.getInstance();
        int hz = mc.getWindow() == null ? 0 : mc.getWindow().getRefreshRate();
        return hz < 30 ? 60 : hz;
    }

    /** When the next frame is due, in GLFW seconds (0: not started). */
    private static double due;

    /**
     * Waits for the next frame at fps frames a second, precisely: the game's own wait lets a frame go only after its
     * time is over, by however late Windows wakes it (1-2 ms), and counts the next one from there, so 300 asked gave
     * about 260. Here the frames keep to a fixed schedule; the wait sleeps (taking in input) until a millisecond before
     * and spins the rest.
     */
    public static void waitFrame(int fps) {
        double period = 1.0 / Math.max(1, fps);
        double now = org.lwjgl.glfw.GLFW.glfwGetTime();
        // first frame, or far behind (a loading screen, a hitch): start the schedule again from now
        if (due == 0.0 || now - due > period * 2.0) due = now;
        due += period;
        double left;
        while ((left = due - org.lwjgl.glfw.GLFW.glfwGetTime()) > 0.0012) {
            org.lwjgl.glfw.GLFW.glfwWaitEventsTimeout(left - 0.001);
        }
        while (org.lwjgl.glfw.GLFW.glfwGetTime() < due) Thread.onSpinWait();
    }

    /** The game's own limit (260 = unlimited), capped at the target. */
    public static int limit(int game) {
        if (!on()) return game;
        int t = target();
        return game >= 260 ? t : Math.min(game, t);
    }
}
