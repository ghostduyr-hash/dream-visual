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

import com.mojang.blaze3d.systems.RenderSystem;
import net.dreamvisual.fx.FrameSync;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The game only waits between frames when its limit is under 260 (260 means "unlimited"); Frame Sync holds 280-360 Hz
 * monitors too, so with it on the wait happens at any limit, and it is Frame Sync's precise wait.
 */
@Mixin(Minecraft.class)
public abstract class FrameSyncLoopMixin {
    @ModifyConstant(method = "runTick", constant = @Constant(intValue = 260), require = 0)
    private int dreamvisual$anyLimit(int unlimited) {
        return FrameSync.on() ? Integer.MAX_VALUE : unlimited;
    }

    @Redirect(
            method = "runTick",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;limitDisplayFPS(I)V"),
            require = 0)
    private void dreamvisual$wait(int fps) {
        if (FrameSync.on()) FrameSync.waitFrame(fps);
        else RenderSystem.limitDisplayFPS(fps);
    }
}
