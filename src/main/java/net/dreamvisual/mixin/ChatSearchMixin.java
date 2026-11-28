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

import net.dreamvisual.helper.ChatSearch;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ctrl+F in the chat: the search over the input line (see {@link ChatSearch}). */
@Mixin({ChatScreen.class})
public abstract class ChatSearchMixin {
    @Shadow
    protected EditBox input;

    @Inject(require = 0, method = "init", at = @At("TAIL"))
    private void dreamvisual$opened(CallbackInfo ci) {
        ChatSearch.opened();
    }

    @Inject(require = 0, method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void dreamvisual$searchKey(KeyEvent e, CallbackInfoReturnable<Boolean> cir) {
        try {
            if (this.input != null && ChatSearch.key(this.input, e)) cir.setReturnValue(true);
        } catch (RuntimeException ignored) {
            // the chat works as before
        }
    }

    @Inject(require = 0, method = "render", at = @At("TAIL"))
    private void dreamvisual$searchResults(GuiGraphics g, int mx, int my, float dt, CallbackInfo ci) {
        try {
            if (this.input != null) {
                ChatScreen self = (ChatScreen) (Object) this;
                ChatSearch.render(g, this.input, self.width, self.height);
            }
        } catch (RuntimeException ignored) {
            // nothing drawn this frame
        }
    }
}
