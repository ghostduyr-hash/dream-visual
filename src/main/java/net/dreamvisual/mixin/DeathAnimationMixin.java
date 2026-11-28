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

import com.mojang.blaze3d.vertex.PoseStack;
import net.dreamvisual.core.Modules;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Анимация смерти: our own way to die instead of the game's tip-over. */
@Mixin(LivingEntityRenderer.class)
public abstract class DeathAnimationMixin {
    @Inject(require = 0, method = "setupRotations", at = @At("HEAD"))
    private void dreamvisual$deathAnimation(
            LivingEntityRenderState state, PoseStack pose, float bodyRot, float scale, CallbackInfo ci) {
        if (Modules.DEATH_ANIM.apply(state, pose)) {
            state.deathTime = 0.0F; // the game's own tip-over is skipped for this frame
        }
    }
}
