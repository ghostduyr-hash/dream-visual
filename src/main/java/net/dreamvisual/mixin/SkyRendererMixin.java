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

import net.dreamvisual.core.Modules;
import net.dreamvisual.fx.ShaderSky;
import net.dreamvisual.fx.ThemeSky;
import net.minecraft.client.renderer.SkyRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({SkyRenderer.class})
public abstract class SkyRendererMixin {
    /** Sun and moon fade behind storm cloud, snow, dust or ash. */
    @ModifyVariable(
            method = {"renderSun"},
            at = {@At("HEAD")},
            argsOnly = true,
            require = 0)
    private float dreamvisual$sunUnderCloud(float alpha) {
        return alpha * (1.0F - net.dreamvisual.fx.WeatherFx.overcast());
    }

    @ModifyVariable(
            method = {"renderMoon"},
            at = {@At("HEAD")},
            argsOnly = true,
            require = 0)
    private float dreamvisual$moonUnderCloud(float alpha) {
        return alpha * (1.0F - net.dreamvisual.fx.WeatherFx.overcast());
    }

    @ModifyVariable(
            method = {"renderSkyDisc"},
            at = {@At("HEAD")},
            argsOnly = true)
    private int dreamvisual$ambienceSky(int colour) {
        return Modules.AMBIENCE.sky(colour);
    }

    @Redirect(
            method = {"renderStars"},
            at = {@At(value = "NEW", target = "(FFFF)Lorg/joml/Vector4f;")})
    private Vector4f dreamvisual$ambienceStars(float r, float g, float b, float a) {
        return Modules.AMBIENCE.stars(r, g, b, a);
    }

    @Inject(
            method = {"renderSkyDisc"},
            at = {@At("HEAD")},
            cancellable = true)
    private void dreamvisual$sky(int colour, CallbackInfo ci) {
        if (Modules.SKY_SHADER.replaces()) {
            ShaderSky.render(Modules.SKY_SHADER);
            ci.cancel();
        } else if (Modules.CUSTOM_FOG.hidesSky()) {
            ci.cancel();
        }
    }

    @Inject(
            method = {"renderSkyDisc"},
            at = {@At("RETURN")})
    private void dreamvisual$themeSky(int colour, CallbackInfo ci) {
        if (Modules.SKY_SHADER.overlays()) {
            ThemeSky.render(Modules.SKY_SHADER);
        }
    }

    @Inject(
            method = {"renderSunriseAndSunset"},
            at = {@At("HEAD")},
            cancellable = true)
    private void dreamvisual$sunrise(CallbackInfo ci) {
        if (hidden()) {
            ci.cancel();
        }
    }

    @Inject(
            method = {"renderDarkDisc"},
            at = {@At("HEAD")},
            cancellable = true)
    private void dreamvisual$dark(CallbackInfo ci) {
        if (hidden()) {
            ci.cancel();
        }
    }

    @Inject(
            method = {"renderSunMoonAndStars"},
            at = {@At("HEAD")},
            cancellable = true)
    private void dreamvisual$sun(CallbackInfo ci) {
        if (hidden()) {
            ci.cancel();
        }
    }

    private static boolean hidden() {
        return Modules.SKY_SHADER.replaces() || Modules.CUSTOM_FOG.hidesSky();
    }
}
