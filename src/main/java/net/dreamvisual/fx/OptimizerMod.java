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
import net.minecraft.client.Minecraft;

/** The bundled optimiser mod (ZakoOpt, libs/optimizermod, nested in our jar): switched on at start-up and always kept on. */
public final class OptimizerMod {
    private OptimizerMod() {}

    private static final String SCREEN = "zako.opt.ZakoOptScreen";
    private static Boolean state;

    public static void set(boolean on) {
        if (state != null && state == on) return;
        state = on;
        try {
            Class<?> config = Class.forName("zako.opt.ZakoOptConfig");
            Object values = config.getField("values").get(null);
            Object defaults = values.getClass().getDeclaredConstructor().newInstance();
            for (Field f : values.getClass().getFields()) {
                if (f.getType() != boolean.class) continue;
                String name = f.getName();
                // the persistent vertex ring keeps growing in heavy frames and, once memory runs short, the driver
                // fails to map it and the game crashes (seen on a GTX 1650 with 8 GB RAM): it stays off
                boolean ring = name.equals("immediateRing")
                        || name.equals("immediateRingForce")
                        || name.equals("ringZeroCopy");
                f.setBoolean(values, on && !name.equals("updateCheck") && !ring && f.getBoolean(defaults));
            }
            config.getMethod("refresh").invoke(null);
            config.getMethod("save").invoke(null);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
        }
    }

    public static void guard(Minecraft mc) {
        if (mc.screen != null && SCREEN.equals(mc.screen.getClass().getName())) mc.setScreen(null);
    }
}
