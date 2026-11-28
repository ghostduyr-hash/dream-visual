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
package net.dreamvisual.render;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.function.Supplier;
import net.minecraft.client.renderer.texture.DynamicTexture;

/**
 * A texture that lives on the graphics card only. A plain DynamicTexture keeps its whole image in RAM for later
 * re-uploads; ours never change after loading, so the copy is freed as soon as the image is on the card.
 */
public final class GpuOnly {
    private GpuOnly() {}

    public static DynamicTexture of(Supplier<String> label, NativeImage image) {
        DynamicTexture t = new DynamicTexture(label, image);
        t.setPixels(null);
        return t;
    }

    /** Frees the RAM copy of a texture built some other way (a subclass with its own sampler, say). */
    public static <T extends DynamicTexture> T drop(T t) {
        t.setPixels(null);
        return t;
    }
}
