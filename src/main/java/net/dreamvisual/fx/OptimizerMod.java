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

import java.lang.reflect.Field;

/**
 * ZakoOpt is a mod of its own in the modpack now, set up by the player in Sodium's video settings. One of its switches
 * stays off whatever is chosen: the persistent vertex ring keeps growing in heavy frames and, once memory runs short,
 * the driver fails to map it and the game crashes (seen on a GTX 1650 with 8 GB RAM).
 */
public final class OptimizerMod {
    private OptimizerMod() {}

    private static final String[] RING = {"immediateRing", "immediateRingForce", "ringZeroCopy"};

    public static void keepRingOff() {
        try {
            Class<?> config = Class.forName("zako.opt.ZakoOptConfig");
            Object values = config.getField("values").get(null);
            boolean changed = false;
            for (String name : RING) {
                try {
                    Field f = values.getClass().getField(name);
                    if (f.getType() == boolean.class && f.getBoolean(values)) {
                        f.setBoolean(values, false);
                        changed = true;
                    }
                } catch (NoSuchFieldException ignored) {
                }
            }
            if (changed) {
                config.getMethod("refresh").invoke(null);
                config.getMethod("save").invoke(null);
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
            // ZakoOpt not installed, or a version that keeps its settings elsewhere
        }
    }
}
