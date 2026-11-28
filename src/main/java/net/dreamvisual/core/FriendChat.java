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
package net.dreamvisual.core;

import net.minecraft.client.Minecraft;

/**
 * The friends chat as a module: switched on, the chat works - its window opens from the button here or its key, new
 * messages show in the game's chat, and "@@ text" there answers. Premium only (the server decides).
 */
public final class FriendChat extends Module {
    public final Setting.Key key = this.add(new Setting.Key("key", "Клавиша чата"));
    public final Setting.Bool inGame = this.add(new Setting.Bool("game", "Сообщения в игровом чате", true));

    public FriendChat() {
        super(
                "friend_chat",
                "Чат друзей",
                "Личные сообщения и группы с друзьями через Dream Visual — мут на сервере не мешает. Premium. В игре: @@ текст",
                Category.UTILITY,
                false);
        this.key.set(-1);
        this.add(new Setting.Action("open", "Окно чата", "Открыть чат", FriendChat::openWindow));
    }

    public static void openWindow() {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> mc.setScreen(new net.dreamvisual.gui.ArcChatScreen(mc.screen)));
    }

    @Override
    protected void onEnable() {
        ArcChat.open();
    }

    /** From the key handler: the chat's key opens the window. */
    public void pressed(int code) {
        if (this.enabled() && this.key.bound() && code == this.key.code()) openWindow();
    }
}
