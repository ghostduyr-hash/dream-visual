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

import net.dreamvisual.fx.Glint;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Enchant Glint: how fast the glint scrolls and how big its pattern is. */
@Mixin(TextureTransform.class)
public abstract class GlintMixin {
    @Redirect(
            method = "setupGlintTexturing",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"))
    private static Object dreamvisual$speed(OptionInstance<?> option) {
        Object v = option.get();
        if (v instanceof Double d) return d * Glint.speedFactor();
        return v;
    }

    @ModifyArg(
            method = "setupGlintTexturing",
            at = @At(value = "INVOKE", target = "Lorg/joml/Matrix4f;scale(F)Lorg/joml/Matrix4f;"),
            index = 0)
    private static float dreamvisual$scale(float scale) {
        return scale * Glint.scaleFactor();
    }
}
