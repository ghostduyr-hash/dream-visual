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

import net.minecraft.world.entity.Entity;

public final class Ducks {
    private Ducks() {}

    public static Entity entityOf(Object state) {
        Entity entity2;
        if (state instanceof EntityLink l) {
            entity2 = l.dreamvisual$entity();
        } else {
            entity2 = null;
        }

        return entity2;
    }

    public interface EntityLink {
        Entity dreamvisual$entity();

        void dreamvisual$setEntity(Entity entity);
    }
}
