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

import net.dreamvisual.core.Category;
import net.dreamvisual.core.Config;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The third-person camera: how far back it sits, over which shoulder, how high, and whether it follows the player
 * smoothly instead of being nailed to them. It never goes through blocks: like the game's own camera it stops in front
 * of them. {@code ThirdPersonMixin} hands it the camera's place each frame.
 */
public final class ThirdPerson extends Module {
    public static final String[] SHOULDERS = {"Справа", "По центру", "Слева"};

    public final Setting.Num distance = this.add(new Setting.Num("distance", "Дистанция", 4, 1, 16, 0.1, " бл."));
    public final Setting.Mode shoulder = this.add(new Setting.Mode("shoulder", "Плечо", "Справа", SHOULDERS));
    public final Setting.Num offset = this.add(new Setting.Num("offset", "Смещение плеча", 0.9, 0, 3, 0.05, " бл."))
            .showIf(() -> this.shoulder.index() != 1);
    public final Setting.Num height = this.add(new Setting.Num("height", "Высота", 0.2, -1, 2, 0.05, " бл."));
    public final Setting.Bool smooth = this.add(new Setting.Bool("smooth", "Плавное следование", true));
    public final Setting.Num smoothness = this.add(new Setting.Num("smoothness", "Плавность", 0.5, 0.05, 1, 0.05, ""))
            .showIf(this.smooth::on);
    public final Setting.Bool aimZoom = this.add(new Setting.Bool("aim_zoom", "Ближе при натяжении лука", true));
    public final Setting.Bool front = this.add(new Setting.Bool("front", "И при виде спереди", false));
    public final Setting.Key swap = this.add(new Setting.Key("swap_key", "Клавиша смены плеча"));

    private Vec3 smoothed;
    private long last;
    private float side = 1.0F;
    private float aim;

    public ThirdPerson() {
        super(
                "third_person",
                "Камера от 3-го лица",
                "Дистанция, плечо, высота и плавное следование камеры",
                Category.VISUALS,
                false);
    }

    /** Whether the camera is ours this frame. */
    public boolean active() {
        Minecraft mc = Minecraft.getInstance();
        if (!this.enabled() || mc.player == null) return false;
        CameraType t = mc.options.getCameraType();
        return t == CameraType.THIRD_PERSON_BACK || t == CameraType.THIRD_PERSON_FRONT && this.front.on();
    }

    public void pressed(int code) {
        if (!this.enabled() || !this.swap.bound() || code != this.swap.code()) return;
        int i = this.shoulder.index();
        this.shoulder.set(SHOULDERS[i == 0 ? 2 : 0]);
        Config.dirty();
    }

    /**
     * Where the camera goes: behind the eye along the view, over the shoulder, up a little, eased towards that point
     * when smoothing is on, and pulled in front of any block in the way.
     */
    public Vec3 place(Level level, Entity entity, Vec3 eye, Vector3f fw, Vector3f up, Vector3f left) {
        long now = System.nanoTime();
        float dt = this.last == 0L ? 0.0F : Math.min(0.1F, (now - this.last) / 1.0E9F);
        this.last = now;
        float scale = entity instanceof LivingEntity le ? le.getScale() : 1.0F;
        // the side eases across when the shoulder changes
        float wantSide =
                switch (this.shoulder.index()) {
                    case 0 -> 1.0F;
                    case 2 -> -1.0F;
                    default -> 0.0F;
                };
        this.side += (wantSide - this.side) * (1.0F - (float) Math.exp(-dt * 9.0F));
        boolean aiming = this.aimZoom.on()
                && entity instanceof LivingEntity le
                && le.isUsingItem()
                && (le.getUseItem().getItem() instanceof BowItem
                        || le.getUseItem().getItem() instanceof CrossbowItem
                        || le.getUseItem().getItem() instanceof TridentItem);
        this.aim += ((aiming ? 1.0F : 0.0F) - this.aim) * (1.0F - (float) Math.exp(-dt * 8.0F));
        double back = this.distance.get() * scale * (1.0 - 0.45 * this.aim);
        double right = this.offset.get() * this.side * scale;
        double lift = this.height.get() * scale;
        Vec3 target = eye.add(
                -fw.x() * back - left.x() * right + up.x() * lift,
                -fw.y() * back - left.y() * right + up.y() * lift,
                -fw.z() * back - left.z() * right + up.z() * lift);
        Vec3 at = target;
        if (this.smooth.on() && dt > 0.0F) {
            if (this.smoothed == null || this.smoothed.distanceToSqr(target) > 64.0) this.smoothed = target;
            // smoothness 1 = slow and floaty, 0.05 = nearly rigid
            float rate = 4.0F + 36.0F * (1.0F - this.smoothness.f());
            float k = 1.0F - (float) Math.exp(-dt * rate);
            this.smoothed = this.smoothed.add(target.subtract(this.smoothed).scale(k));
            at = this.smoothed;
        } else {
            this.smoothed = target;
        }
        return clip(level, entity, eye, at);
    }

    /** The point on the way from the eye to {@code to} that is clear of blocks, as the game's camera does it. */
    private static Vec3 clip(Level level, Entity entity, Vec3 eye, Vec3 to) {
        Vec3 dir = to.subtract(eye);
        double len = dir.length();
        if (len < 1.0E-4) return to;
        double best = len;
        for (int i = 0; i < 8; i++) {
            double ox = ((i & 1) * 2 - 1) * 0.1, oy = ((i >> 1 & 1) * 2 - 1) * 0.1, oz = ((i >> 2 & 1) * 2 - 1) * 0.1;
            Vec3 from = eye.add(ox, oy, oz);
            Vec3 end = to.add(ox, oy, oz);
            HitResult hit =
                    level.clip(new ClipContext(from, end, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
            if (hit.getType() != HitResult.Type.MISS) {
                double d = hit.getLocation().distanceTo(from);
                if (d < best) best = d;
            }
        }
        return best >= len ? to : eye.add(dir.scale(Math.max(0.0, best - 0.05) / len));
    }

    @Override
    protected void onDisable() {
        this.smoothed = null;
        this.last = 0L;
    }
}
