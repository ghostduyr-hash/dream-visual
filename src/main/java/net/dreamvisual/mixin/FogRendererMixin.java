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

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.nio.ByteBuffer;
import net.dreamvisual.core.Modules;
import net.dreamvisual.fx.CustomFog;
import net.dreamvisual.fx.NoRender;
import net.dreamvisual.fx.SeasonFog;
import net.dreamvisual.fx.ShaderSky;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({FogRenderer.class})
public abstract class FogRendererMixin {
    @Unique
    private static final Vector4f dreamvisual$noFogColour = new Vector4f(0.0F);

    @Inject(
            method = {"computeFogColor"},
            at = {@At("RETURN")},
            require = 0)
    private void dreamvisual$tintFog(
            Camera camera,
            float partialTick,
            ClientLevel level,
            int renderDistance,
            float darken,
            CallbackInfoReturnable<Vector4f> cir) {
        Vector4f v = (Vector4f) cir.getReturnValue();
        if (v != null && Modules.CUSTOM_FOG.active()) {
            Modules.CUSTOM_FOG.tint(v);
        } else if (v != null) {
            SeasonFog.distance(1.0F, v); // the season's edge fog also tints the sky's horizon
        }
        if (v != null) net.dreamvisual.fx.WeatherFx.fog(1.0F, v); // weather wins over both
    }

    @WrapOperation(
            method = {"setupFog"},
            at = {
                @At(
                        value = "INVOKE",
                        target =
                                "Lnet/minecraft/client/renderer/fog/FogRenderer;updateBuffer(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V")
            })
    private void dreamvisual$fogDistance(
            FogRenderer self,
            ByteBuffer buffer,
            int offset,
            Vector4f colour,
            float envStart,
            float envEnd,
            float renderStart,
            float renderEnd,
            float skyEnd,
            float cloudEnd,
            Operation<Void> op) {
        CustomFog fog = Modules.CUSTOM_FOG;
        if (NoRender.hides(Modules.NO_RENDER.fog)) {
            envStart = renderStart = envEnd = renderEnd = Float.MAX_VALUE;
        } else if (fog.active()) {
            colour = new Vector4f(colour);
            fog.tint(colour);
            if (fog.customRange.on()) {
                renderStart = 0.0F;
                envStart = 0.0F;
                envEnd = renderEnd = skyEnd = cloudEnd = fog.fogEnd.f();
            }
        } else {
            Vector4f tinted = new Vector4f(colour);
            float[] season = SeasonFog.distance(renderEnd, tinted);
            if (season != null) {
                colour = tinted;
                envStart = renderStart = season[0];
                envEnd = renderEnd = season[1];
            }
        }

        if (!NoRender.hides(Modules.NO_RENDER.fog)) {
            // weather closes in over the season's fog and over a custom fog alike
            Vector4f wc = new Vector4f(colour);
            float[] weather = net.dreamvisual.fx.WeatherFx.fog(renderEnd, wc);
            if (weather != null) {
                colour = wc;
                envEnd = renderEnd = Math.min(renderEnd, weather[1]);
                envStart = renderStart = Math.min(renderStart, weather[0]);
                // the sky and clouds sink into the same murk
                skyEnd = Math.min(skyEnd, weather[1] * 1.6F);
                cloudEnd = Math.min(cloudEnd, weather[1] * 2.0F);
            }
        }

        ShaderSky.captureFog(envStart, envEnd, skyEnd, colour);
        dreamvisual$sodium(self, colour, envStart, envEnd, renderStart, renderEnd);
        op.call(new Object[] {self, buffer, offset, colour, envStart, envEnd, renderStart, renderEnd, skyEnd, cloudEnd
        });
    }

    @Unique
    private static java.lang.reflect.Field dreamvisual$sodiumField;

    @Unique
    private static java.lang.reflect.Constructor<?> dreamvisual$sodiumParams;

    @Unique
    private static boolean dreamvisual$sodiumLooked;

    /**
     * Sodium draws the terrain with fog values it copies before this call, so without this our fog (custom, season,
     * weather) would only reach the sky and entities. Hand it the same values.
     */
    @Unique
    private static void dreamvisual$sodium(Object self, Vector4f c, float es, float ee, float rs, float re) {
        try {
            if (!dreamvisual$sodiumLooked) {
                dreamvisual$sodiumLooked = true;
                Class<?> p = Class.forName("net.caffeinemc.mods.sodium.client.util.FogParameters");
                for (java.lang.reflect.Field fd : FogRenderer.class.getDeclaredFields()) {
                    if (fd.getType() == p) {
                        fd.setAccessible(true);
                        dreamvisual$sodiumField = fd;
                    }
                }
                Class<?> f = float.class;
                dreamvisual$sodiumParams = p.getConstructor(f, f, f, f, f, f, f, f);
            }
            if (dreamvisual$sodiumField != null && dreamvisual$sodiumParams != null) {
                dreamvisual$sodiumField.set(
                        self, dreamvisual$sodiumParams.newInstance(c.x, c.y, c.z, c.w, es, ee, rs, re));
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            dreamvisual$sodiumField = null;
        }
    }
}
