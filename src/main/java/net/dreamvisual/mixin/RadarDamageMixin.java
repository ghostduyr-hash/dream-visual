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
import net.dreamvisual.fx.CheatRadar;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hands the cheat radar every damage event: who was hurt and who the server says did it. */
@Mixin(ClientPacketListener.class)
public abstract class RadarDamageMixin {
    /** The server's clock, once a second: while it comes, the server is alive. */
    @Inject(method = "handleSetTime", at = @At("HEAD"), require = 0)
    private void dreamvisual$alive(
            net.minecraft.network.protocol.game.ClientboundSetTimePacket packet, CallbackInfo ci) {
        Modules.LAG_ALERT.heard();
    }

    @Inject(method = "handleDamageEvent", at = @At("TAIL"), require = 0)
    private void dreamvisual$radar(ClientboundDamageEventPacket packet, CallbackInfo ci) {
        try {
            var level = net.minecraft.client.Minecraft.getInstance().level;
            if (level != null && packet.sourceCauseId() >= 0)
                net.dreamvisual.lua.Scripts.hit(
                        level.getEntity(packet.sourceCauseId()), level.getEntity(packet.entityId()));
            var me = net.minecraft.client.Minecraft.getInstance().player;
            if (level != null && me != null && packet.entityId() == me.getId()) {
                var by = packet.sourceCauseId() >= 0 ? level.getEntity(packet.sourceCauseId()) : null;
                Modules.DEATH_RECAP.hurt(
                        packet.sourceType()
                                .unwrapKey()
                                .map(k -> k.identifier().getPath())
                                .orElse(""),
                        by == null ? null : by.getName().getString());
            }
            if (Modules.CHEAT_RADAR.enabled())
                Modules.CHEAT_RADAR.damaged(
                        packet.entityId(),
                        packet.sourceCauseId(),
                        packet.sourceDirectId(),
                        CheatRadar.melee(packet.sourceType()));
        } catch (RuntimeException ignored) {
            // the radar never breaks the game's own handling
        }
    }
}
