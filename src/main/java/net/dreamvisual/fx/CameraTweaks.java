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

/** Third-person camera: how far behind you it sits, eased when it changes, and whether walls may push it in. */
public final class CameraTweaks extends Module {
    public final Setting.Num distance = this.add(new Setting.Num("distance", "Дистанция", 4.0, 1.0, 16.0, 0.5, " бл."));
    public final Setting.Bool noClip = this.add(new Setting.Bool("noclip", "Сквозь стены", true));
    private float eased = 4.0F;
    private long last;

    public CameraTweaks() {
        super(
                "camera_tweaks",
                "Камера",
                "Дистанция камеры от 3-го лица, плавная смена и камера сквозь стены",
                Category.UTILITY,
                false);
    }

    /** The distance the game asks for (4 blocks), turned into ours. */
    public float distance(float vanilla) {
        if (!this.enabled()) return vanilla;
        long now = System.nanoTime();
        float dt = this.last == 0 ? 0.016F : Math.min(0.1F, (now - this.last) / 1.0E9F);
        this.last = now;
        this.eased += (this.distance.f() - this.eased) * (float) (1.0 - Math.exp(-dt * 10.0));
        return vanilla * this.eased / 4.0F;
    }

    public boolean noClip() {
        return this.enabled() && this.noClip.on();
    }
}
