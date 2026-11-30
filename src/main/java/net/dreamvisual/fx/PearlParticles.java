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

import java.util.HashMap;
import java.util.Map;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.phys.Vec3;

/** Pearl Particles: a thrown ender pearl leaves a trail of particles in one of 24 looks. */
public final class PearlParticles extends Module {
    public final Setting.Mode style = this.add(new Setting.Mode("style", "Режим", "Искры", FxStyles.names()));
    private final Setting.Mode whose =
            this.add(new Setting.Mode("whose", "Чьи жемчуги", "Только мои", "Только мои", "Все"));
    private final Setting.Num density =
            this.add(new Setting.Num("density", "Плотность", 100.0, 20.0, 300.0, 10.0, "%"));
    private final Setting.Num size = this.add(new Setting.Num("size", "Размер", 1.0, 0.4, 2.5, 0.05, "×"));
    private final Setting.Num life = this.add(new Setting.Num("life", "Время жизни", 1.0, 0.3, 3.0, 0.1, "×"));
    private final Setting.Bool ownColour = this.add(new Setting.Bool("own_color", "Свой цвет", false));
    private final Setting.Colour colour =
            this.add(new Setting.Colour("color", "Цвет", false)).showIf(this.ownColour::on);
    private final Setting.Bool landing = this.add(new Setting.Bool("landing", "Вспышка при приземлении", true));

    /** Where each pearl was last tick, so the particles fill the whole path and not just one point a tick. */
    private final Map<Integer, Vec3> last = new HashMap<>();

    public PearlParticles() {
        super(
                "pearl_particles",
                "Pearl Particles",
                "За брошенным эндер-жемчугом тянется след из частиц: 24 режима, свой цвет и вспышка при приземлении",
                Category.EFFECTS,
                false);
        this.colour.set(0xFFB57BFF);
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer me = mc.player;
        if (level == null || me == null) {
            this.last.clear();
            return;
        }
        FxStyles.Style st = FxStyles.byName(this.style.get());
        if (st == null) st = FxStyles.STYLES[0];
        int custom = this.ownColour.on() ? this.colour.argb() : 0;
        float scale = this.size.f();
        float lifeK = this.life.f();
        Map<Integer, Vec3> seen = new HashMap<>();
        for (Entity e : level.entitiesForRendering()) {
            if (!(e instanceof ThrownEnderpearl pearl)) continue;
            if (pearl.distanceToSqr(me) > 128 * 128) continue;
            if (this.whose.is("Только мои") && pearl.getOwner() != me) continue;
            Vec3 now = pearl.position();
            Vec3 before = this.last.getOrDefault(pearl.getId(), now);
            seen.put(pearl.getId(), now);
            Vec3 step = now.subtract(before);
            double len = step.length();
            Vec3 dir = len > 1.0E-4 ? step.scale(1.0 / len) : Vec3.ZERO;
            // about four puffs a block, scaled by the density slider
            int puffs = Math.max(1, (int) Math.round(Math.max(1.0, len * 4.0) * this.density.f() / 100.0));
            for (int i = 0; i < puffs; i++) {
                Vec3 at = before.add(step.scale((i + 1.0) / puffs));
                FxStyles.emit(st, at, dir, 1, scale, lifeK, custom);
            }
        }
        if (this.landing.on()) {
            // pearls that were here last tick and are gone now have landed (or hit someone): a burst where they were
            for (Map.Entry<Integer, Vec3> e : this.last.entrySet()) {
                if (seen.containsKey(e.getKey())) continue;
                FxStyles.emit(
                        st,
                        e.getValue(),
                        Vec3.ZERO,
                        Math.round(14 * this.density.f() / 100.0F),
                        scale * 1.3F,
                        lifeK,
                        custom);
            }
        }
        this.last.clear();
        this.last.putAll(seen);
    }

    @Override
    protected void onDisable() {
        this.last.clear();
    }
}
