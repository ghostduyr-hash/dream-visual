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
package net.dreamvisual.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/**
 * How a dying body goes instead of the game's tip-over: it flies off spinning, shrinks away, sinks into the ground,
 * floats up like a ghost, is squashed flat or is thrown back.
 */
public final class DeathAnimation extends Module {
    public final Setting.Mode style = this.add(new Setting.Mode(
            "style",
            "Анимация",
            "Исчезнуть",
            "Исчезнуть",
            "Улёт",
            "Сжатие",
            "Провал",
            "Призрак",
            "Раздавить",
            "Отброс"));
    final Setting.Bool players = this.add(new Setting.Bool("players", "Только игроки", false));

    public DeathAnimation() {
        super(
                "death_animation",
                "Анимация смерти",
                "Как уходит убитый: просто исчезает, улетает с вращением, сжимается, проваливается, всплывает призраком, сплющивается или отлетает",
                Category.COMBAT,
                true);
    }

    /** Called before the game turns a dying body; returns true when the game's own tip-over must be skipped. */
    public boolean apply(LivingEntityRenderState s, PoseStack ps) {
        if (!this.enabled() || s.deathTime <= 0.0F) return false;
        if (this.players.on() && !(s instanceof AvatarRenderState)) return false;
        float t = Math.min(1.0F, s.deathTime / 20.0F);
        float e = t * t * (3.0F - 2.0F * t);
        float h = s.boundingBoxHeight;
        switch (this.style.get()) {
            case "Исчезнуть" -> {
                // no falling over: the body is simply gone the moment it dies
                ps.scale(0.0F, 0.0F, 0.0F);
            }
            case "Сжатие" -> {
                float k = (1.0F - e) * (1.0F - e) + 0.001F;
                ps.mulPose(Axis.YP.rotationDegrees(e * 540.0F));
                ps.translate(0.0F, h * 0.5F * (1.0F - k), 0.0F);
                ps.scale(k, k, k);
            }
            case "Провал" -> ps.translate(0.0F, -h * 1.1F * e, 0.0F);
            case "Призрак" -> {
                ps.translate((float) Math.sin(t * 9.0F) * 0.15F, e * 2.2F, 0.0F);
                ps.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(t * 7.0F) * 8.0F));
                float k = 1.0F - 0.4F * e;
                ps.scale(k, k, k);
            }
            case "Раздавить" -> {
                float sy = Math.max(0.04F, 1.0F - e);
                ps.scale(1.0F + 0.6F * e, sy, 1.0F + 0.6F * e);
            }
            case "Отброс" -> {
                // thrown back along its own facing, in an arc, tumbling over backwards
                ps.translate(0.0F, 1.6F * t * (1.0F - t) * 2.0F, -2.2F * e);
                ps.mulPose(Axis.XP.rotationDegrees(-200.0F * e));
            }
            default -> { // Улёт: up and away, spinning faster and shrinking
                ps.translate(0.0F, e * 3.0F, 0.0F);
                ps.mulPose(Axis.YP.rotationDegrees(e * e * 900.0F));
                float k = 1.0F - 0.85F * e;
                ps.scale(k, k, k);
            }
        }
        return true;
    }
}
