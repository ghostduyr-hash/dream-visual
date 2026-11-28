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
package net.dreamvisual.mixin;

import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The held items and how far each is raised, swapped for a moment by the knife studio's picture. */
@Mixin(ItemInHandRenderer.class)
public interface ItemInHandRendererAccess {
    @Accessor("mainHandItem")
    ItemStack dreamvisual$mainHandItem();

    @Accessor("mainHandItem")
    void dreamvisual$setMainHandItem(ItemStack stack);

    @Accessor("offHandItem")
    ItemStack dreamvisual$offHandItem();

    @Accessor("offHandItem")
    void dreamvisual$setOffHandItem(ItemStack stack);

    @Accessor("mainHandHeight")
    float dreamvisual$mainHandHeight();

    @Accessor("mainHandHeight")
    void dreamvisual$setMainHandHeight(float height);

    @Accessor("oMainHandHeight")
    float dreamvisual$oMainHandHeight();

    @Accessor("oMainHandHeight")
    void dreamvisual$setOMainHandHeight(float height);

    @Accessor("offHandHeight")
    float dreamvisual$offHandHeight();

    @Accessor("offHandHeight")
    void dreamvisual$setOffHandHeight(float height);

    @Accessor("oOffHandHeight")
    float dreamvisual$oOffHandHeight();

    @Accessor("oOffHandHeight")
    void dreamvisual$setOOffHandHeight(float height);
}
