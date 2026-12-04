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

import net.dreamvisual.gui.dream.DreamServers;
import net.dreamvisual.gui.dream.DreamTitle;
import net.dreamvisual.gui.dream.DreamWorlds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The title screen, the world list and the server list are Dream screens: whoever opens them gets ours. */
@Mixin(Minecraft.class)
public abstract class ScreenSwapMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen dreamvisual$swap(Screen screen) {
        // in Lunar Client its own menus stay: they carry its accounts, servers and settings
        if (net.dreamvisual.core.Lunar.RUNNING) return screen;
        if (screen instanceof TitleScreen) return new DreamTitle();
        if (screen instanceof SelectWorldScreen) return new DreamWorlds(dreamvisual$home());
        if (screen instanceof JoinMultiplayerScreen) return new DreamServers(dreamvisual$home());
        return screen;
    }

    private static Screen dreamvisual$home() {
        Screen now = Minecraft.getInstance().screen;
        return now instanceof DreamTitle ? now : new DreamTitle();
    }
}
