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

import java.util.concurrent.CompletableFuture;
import net.dreamvisual.hud.Notify;

/** Two Premium functions that live on the server side: being invisible for friends, and the settings in the cloud. */
public final class PremiumTools {
    private PremiumTools() {}

    /** Friends see you as offline while this is on; you still see them. The server applies it for Premium only. */
    public static final class Invisible extends Module {
        private int ticks;

        public Invisible() {
            super(
                    "invisible_mode",
                    "Невидимка",
                    "Друзья видят тебя не в сети, а ты их видишь. Premium",
                    Category.UTILITY,
                    false);
        }

        @Override
        protected void onEnable() {
            Sync.hidden(true);
        }

        @Override
        protected void onDisable() {
            Sync.hidden(false);
        }

        @Override
        public void tick() {
            if (++this.ticks % 200 == 0) Sync.hidden(true); // again after a reconnect
        }
    }

    /** One copy of all the mod's settings kept for your account: save on one PC, load on another. */
    public static final class Cloud extends Module {
        private boolean busy;

        public Cloud() {
            super(
                    "cloud_config",
                    "Облако настроек",
                    "Все настройки мода хранятся в аккаунте: сохрани на одном компьютере, загрузи на другом. Premium",
                    Category.UTILITY,
                    false);
            this.add(new Setting.Action("save", "Сохранить настройки", "В облако", () -> this.run(CloudConfig.save())));
            this.add(
                    new Setting.Action("load", "Загрузить настройки", "Из облака", () -> this.run(CloudConfig.load())));
        }

        private void run(CompletableFuture<String> job) {
            if (this.busy) return;
            this.busy = true;
            job.whenComplete((text, err) -> {
                this.busy = false;
                String line = err != null || text == null ? "Не получилось связаться с облаком" : text;
                net.minecraft.client.Minecraft.getInstance()
                        .execute(() -> Notify.text(line, err == null && text != null && !text.startsWith("Не")));
            });
        }
    }
}
