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

import net.dreamvisual.fx.Ambience;
import net.dreamvisual.fx.WorldPlus;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({LightTexture.class})
public abstract class LightTextureMixin {
    // LightmapInfo is written in this order (1.21.11): putFloat AmbientLightFactor (0), SkyFactor (1), BlockFactor (2),
    // NightVisionFactor (3), DarknessScale (4), DarkenWorldFactor (5), BrightnessFactor (6); putVec3 SkyLightColor (0),
    // AmbientColor (1). AmbientLightFactor comes first, so Fullbright eases its strength there, once per update.

    /** Полная яркость: a white ambient light, as in the Nether and the End. */
    @ModifyArg(
            require = 0,
            method = {"updateLightTexture"},
            at = {
                @At(
                        value = "INVOKE",
                        target =
                                "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;",
                        ordinal = 0)
            })
    private float dreamvisual$fullbrightAmbient(float ambient) {
        return WorldPlus.Fullbright.ambientFactor(ambient);
    }

    @ModifyArg(
            require = 0,
            method = {"updateLightTexture"},
            at = {
                @At(
                        value = "INVOKE",
                        target =
                                "Lcom/mojang/blaze3d/buffers/Std140Builder;putVec3(Lorg/joml/Vector3fc;)Lcom/mojang/blaze3d/buffers/Std140Builder;",
                        ordinal = 1)
            })
    private Vector3fc dreamvisual$fullbrightColor(Vector3fc color) {
        return WorldPlus.Fullbright.ambientColor(color);
    }

    @ModifyArg(
            require = 0,
            method = {"updateLightTexture"},
            at = {
                @At(
                        value = "INVOKE",
                        target =
                                "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;",
                        ordinal = 3)
            })
    private float dreamvisual$fullbright(float nightVision) {
        return WorldPlus.Fullbright.nightVision(nightVision);
    }

    @Inject(
            method = {"updateLightTexture"},
            at = {@At("TAIL")})
    private void dreamvisual$night(float partialTick, CallbackInfo ci) {
        Ambience.tintLightmap(((LightTexture) (Object) this).getTextureView());
    }
}
