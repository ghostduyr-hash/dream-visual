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

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Which edition this jar was built as: {@code ./gradlew build -Pedition=lite} writes "lite" into
 * dreamvisual-edition.txt, {@code -Pedition=lunar} writes "lunar", the regular build writes "full". The lite edition
 * has no Utilities section: those modules are hidden and never run. The Lunar Client one has every function but carries
 * no performance mods of its own (Lunar brings them).
 */
public final class Edition {
    private Edition() {}

    private static final String NAME = read();
    public static final boolean LITE = "lite".equals(NAME);
    public static final boolean LUNAR = "lunar".equals(NAME);

    public static String name() {
        return LITE ? "lite" : LUNAR ? "lunar" : "full";
    }

    private static String read() {
        try (InputStream in = Edition.class.getResourceAsStream("/dreamvisual-edition.txt")) {
            return in == null ? "full" : new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
        } catch (Exception e) {
            return "full";
        }
    }
}
