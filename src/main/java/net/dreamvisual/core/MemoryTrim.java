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
package net.dreamvisual.core;

import com.sun.management.HotSpotDiagnosticMXBean;
import java.lang.management.ManagementFactory;

/**
 * Makes Java hand unused memory back to Windows. By default the JVM keeps every megabyte it ever took (with a large
 * -Xmx that can be gigabytes the game no longer uses), so the game looks far heavier in the Task Manager than it is.
 * These flags can be changed while the game runs: an idle GC every 30 s, after which the heap shrinks to what is in use
 * plus a modest margin. Nothing changes on JVMs that don't have the flags.
 */
public final class MemoryTrim {
    private MemoryTrim() {}

    public static void apply() {
        try {
            HotSpotDiagnosticMXBean vm = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
            if (vm == null) return;
            set(vm, "MinHeapFreeRatio", "10");
            set(vm, "MaxHeapFreeRatio", "25");
            set(vm, "G1PeriodicGCInterval", "30000");
        } catch (Throwable ignored) {
            // not HotSpot, or the management module is missing: nothing to do
        }
    }

    private static void set(HotSpotDiagnosticMXBean vm, String flag, String value) {
        try {
            if (vm.getVMOption(flag).isWriteable()) vm.setVMOption(flag, value);
        } catch (RuntimeException ignored) {
            // this JVM doesn't know the flag, or won't change it at runtime
        }
    }
}
