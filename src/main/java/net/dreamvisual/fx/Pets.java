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
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A little voxel companion floating at your shoulder: built from lit solids, it follows you with a soft lag, bobs,
 * turns where you turn, wags its tail or beats its wings, and throws a shadow on the ground.
 */
public final class Pets extends Module {
    public final Setting.Mode kind = this.add(new Setting.Mode(
            "kind", "Питомец", "Котик", "Котик", "Лиса", "Слайм", "Пчёлка", "Призрак", "Дракончик", "Кристалл"));
    public final Setting.Num size = this.add(new Setting.Num("size", "Размер", 1.0, 0.5, 2.0, 0.05, "×"));
    public final Setting.Bool side = this.add(new Setting.Bool("left", "Слева", false));
    public final Setting.Bool firstPerson = this.add(new Setting.Bool("fp", "Видно от 1-го лица", true));

    private Vec3 pos;
    private float yaw;
    private long last;

    public Pets() {
        super(
                "pets",
                "Питомцы",
                "Объёмный питомец у плеча: котик, лиса, слайм, пчёлка, призрак, дракончик или кристалл",
                Category.EFFECTS,
                false);
    }

    protected void onDisable() {
        this.pos = null;
    }

    private static float sin(float v) {
        return (float) Math.sin(v);
    }

    private static Solid.Look m(int c) {
        return Solid.Look.matte(c);
    }

    private static Solid.Look s(int c) {
        return Solid.Look.shiny(c);
    }

    /** One part: a box at a local offset (x right, y up, z forward), turned with the pet and then by its own turn. */
    private static void part(
            Solid sd,
            Vector3f at,
            Quaternionf q,
            float x,
            float y,
            float z,
            float hx,
            float hy,
            float hz,
            Quaternionf own,
            Solid.Look look) {
        Vector3f c = new Quaternionf(q).transform(new Vector3f(x, y, z)).add(at);
        sd.box(c, hx, hy, hz, own == null ? q : new Quaternionf(q).mul(own), look);
    }

    void render(PoseStack ps, float pt) {
        if (!this.enabled()) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) return;
        boolean first = mc.options.getCameraType().isFirstPerson();
        if (first && !this.firstPerson.on()) return;
        long now = System.nanoTime();
        float dt = this.last == 0 ? 0.016F : Math.min(0.1F, (now - this.last) / 1.0E9F);
        this.last = now;
        float t = (System.currentTimeMillis() % 3_600_000L) / 1000.0F;
        float k = this.size.f();

        double px = p.xo + (p.getX() - p.xo) * pt,
                py = p.yo + (p.getY() - p.yo) * pt,
                pz = p.zo + (p.getZ() - p.zo) * pt;
        float body = (float) Math.toRadians(p.getViewYRot(pt));
        float sideSign = this.side.on() ? -1.0F : 1.0F;
        // at the shoulder; in first person a little ahead so you can see it
        double ox = (first ? 1.0 : 0.75) * sideSign, oz = first ? 1.6 : -0.25;
        double rx = -Math.cos(body) * ox - Math.sin(body) * oz;
        double rz = -Math.sin(body) * ox + Math.cos(body) * oz;
        Vec3 want = new Vec3(px + rx, py + p.getBbHeight() * (first ? 0.62 : 0.95) + 0.08 * sin(t * 2.2F), pz + rz);
        if (this.pos == null || this.pos.distanceToSqr(want) > 64.0) this.pos = want;
        // a soft spring: it catches up quickly but never snaps
        double f = 1.0 - Math.exp(-dt * 7.0);
        Vec3 before = this.pos;
        this.pos = this.pos.add(want.subtract(this.pos).scale(f));
        float speed = (float) (this.pos.distanceTo(before) / Math.max(dt, 1.0E-3F));
        float targetYaw = -body;
        float d = targetYaw - this.yaw;
        while (d > Math.PI) d -= (float) (Math.PI * 2);
        while (d < -Math.PI) d += (float) (Math.PI * 2);
        this.yaw += d * (float) (1.0 - Math.exp(-dt * 6.0));

        Show.View v = Show.view(ps);
        Vector3f at = new Vector3f(v.x(this.pos.x), v.y(this.pos.y), v.z(this.pos.z));
        Quaternionf q = new Quaternionf().rotateY(this.yaw).rotateX(-Math.min(0.35F, speed * 0.05F));
        Solid sd = new Solid(), glass = new Solid();
        float sc = 0.9F * k;
        Quaternionf flap = new Quaternionf();
        float wag = sin(t * 6.0F) * 0.5F;

        switch (this.kind.get()) {
            case "Лиса" -> {
                int o = 0xFFE8742A, w = 0xFFF6EDE0, b = 0xFF2A1A10;
                part(sd, at, q, 0, 0, 0, 0.11F * sc, 0.09F * sc, 0.17F * sc, null, m(o));
                part(sd, at, q, 0, -0.02F * sc, 0.05F * sc, 0.09F * sc, 0.06F * sc, 0.1F * sc, null, m(w));
                part(sd, at, q, 0, 0.09F * sc, 0.2F * sc, 0.1F * sc, 0.09F * sc, 0.09F * sc, null, m(o));
                part(sd, at, q, 0, 0.06F * sc, 0.31F * sc, 0.045F * sc, 0.035F * sc, 0.04F * sc, null, m(w));
                part(sd, at, q, 0, 0.075F * sc, 0.355F * sc, 0.015F * sc, 0.015F * sc, 0.01F * sc, null, m(b));
                for (int i = -1; i <= 1; i += 2) {
                    part(
                            sd,
                            at,
                            q,
                            i * 0.06F * sc,
                            0.2F * sc,
                            0.2F * sc,
                            0.03F * sc,
                            0.05F * sc,
                            0.015F * sc,
                            null,
                            m(o));
                    part(
                            sd,
                            at,
                            q,
                            i * 0.045F * sc,
                            0.12F * sc,
                            0.29F * sc,
                            0.015F * sc,
                            0.015F * sc,
                            0.005F * sc,
                            null,
                            m(b));
                }
                Quaternionf tail = new Quaternionf().rotateY(wag).rotateX(0.5F);
                part(sd, at, q, 0, 0.04F * sc, -0.24F * sc, 0.05F * sc, 0.05F * sc, 0.12F * sc, tail, m(o));
                part(sd, at, q, 0, 0.1F * sc, -0.33F * sc, 0.035F * sc, 0.035F * sc, 0.04F * sc, tail, m(w));
            }
            case "Слайм" -> {
                float squash = 1.0F + 0.12F * sin(t * 5.0F);
                glass.box(
                        at,
                        0.16F * sc / squash,
                        0.16F * sc * squash,
                        0.16F * sc / squash,
                        q,
                        Solid.Look.glassy(0xFF6BE06B));
                part(sd, at, q, 0, -0.02F * sc, 0, 0.08F * sc, 0.08F * sc, 0.08F * sc, null, s(0xFF3FA83F));
                for (int i = -1; i <= 1; i += 2)
                    part(
                            sd,
                            at,
                            q,
                            i * 0.06F * sc,
                            0.05F * sc,
                            0.162F * sc,
                            0.025F * sc,
                            0.03F * sc,
                            0.004F * sc,
                            null,
                            m(0xFF103010));
                part(sd, at, q, 0, -0.04F * sc, 0.162F * sc, 0.03F * sc, 0.01F * sc, 0.004F * sc, null, m(0xFF103010));
            }
            case "Пчёлка" -> {
                int y = 0xFFFFC21F, b = 0xFF1A1410;
                part(sd, at, q, 0, 0, 0, 0.1F * sc, 0.09F * sc, 0.13F * sc, null, s(y));
                part(sd, at, q, 0, 0, 0.0F, 0.102F * sc, 0.092F * sc, 0.025F * sc, null, m(b));
                part(sd, at, q, 0, 0, -0.07F * sc, 0.102F * sc, 0.092F * sc, 0.025F * sc, null, m(b));
                part(sd, at, q, 0, 0.0F, 0.17F * sc, 0.08F * sc, 0.08F * sc, 0.05F * sc, null, m(b));
                part(sd, at, q, 0, -0.02F * sc, -0.16F * sc, 0.015F * sc, 0.015F * sc, 0.04F * sc, null, m(b));
                for (int i = -1; i <= 1; i += 2) {
                    float a = sin(t * 40.0F) * 0.6F;
                    Quaternionf wq = new Quaternionf().rotateZ(i * (0.3F + a));
                    part(
                            glass,
                            at,
                            q,
                            i * 0.1F * sc,
                            0.12F * sc,
                            0.0F,
                            0.09F * sc,
                            0.005F * sc,
                            0.06F * sc,
                            wq,
                            Solid.Look.glassy(0xFFF0F8FF));
                    part(
                            sd,
                            at,
                            q,
                            i * 0.03F * sc,
                            0.06F * sc,
                            0.225F * sc,
                            0.006F * sc,
                            0.04F * sc,
                            0.006F * sc,
                            null,
                            m(b));
                }
            }
            case "Призрак" -> {
                sd.sphere(at, 0.15F * sc, 8, 12, q, m(0xFFF4F6FF));
                for (int i = 0; i < 3; i++) {
                    float a = (i - 1) * 0.09F * sc;
                    sd.sphere(
                            new Quaternionf(q)
                                    .transform(new Vector3f(a, -0.14F * sc - 0.02F * sin(t * 4 + i) * sc, 0))
                                    .add(at),
                            0.06F * sc,
                            5,
                            8,
                            q,
                            m(0xFFF4F6FF));
                }
                for (int i = -1; i <= 1; i += 2)
                    part(
                            sd,
                            at,
                            q,
                            i * 0.055F * sc,
                            0.03F * sc,
                            0.14F * sc,
                            0.025F * sc,
                            0.035F * sc,
                            0.01F * sc,
                            null,
                            m(0xFF101018));
                Show.sprite(v, Show.ORB, at.x, at.y, at.z, 0.45F * sc, 0, Show.alpha(0xFFB8D8FF, 0.35F), 0, 1);
            }
            case "Дракончик" -> {
                int pu = 0xFF7A3AD6, li = 0xFFB98CFF, ho = 0xFFF0E6D0;
                part(sd, at, q, 0, 0, 0, 0.09F * sc, 0.08F * sc, 0.16F * sc, null, s(pu));
                part(sd, at, q, 0, -0.03F * sc, 0.02F * sc, 0.07F * sc, 0.05F * sc, 0.12F * sc, null, s(li));
                part(sd, at, q, 0, 0.1F * sc, 0.2F * sc, 0.08F * sc, 0.07F * sc, 0.09F * sc, null, s(pu));
                part(sd, at, q, 0, 0.08F * sc, 0.31F * sc, 0.05F * sc, 0.035F * sc, 0.05F * sc, null, s(pu));
                for (int i = -1; i <= 1; i += 2) {
                    part(
                            sd,
                            at,
                            q,
                            i * 0.05F * sc,
                            0.2F * sc,
                            0.17F * sc,
                            0.015F * sc,
                            0.05F * sc,
                            0.015F * sc,
                            new Quaternionf().rotateX(-0.5F),
                            m(ho));
                    part(
                            sd,
                            at,
                            q,
                            i * 0.045F * sc,
                            0.13F * sc,
                            0.29F * sc,
                            0.015F * sc,
                            0.015F * sc,
                            0.005F * sc,
                            null,
                            m(0xFFFFE04A));
                    float a = sin(t * 7.0F) * 0.7F;
                    Quaternionf wq = new Quaternionf().rotateZ(i * (0.4F + a));
                    part(
                            sd,
                            at,
                            q,
                            i * 0.17F * sc,
                            0.1F * sc,
                            -0.02F * sc,
                            0.12F * sc,
                            0.008F * sc,
                            0.09F * sc,
                            wq,
                            s(li));
                }
                for (int j = 0; j < 4; j++) {
                    float z = -0.2F * sc - j * 0.07F * sc;
                    float x = sin(t * 3.0F - j * 0.8F) * 0.03F * sc * j;
                    part(
                            sd,
                            at,
                            q,
                            x,
                            -0.01F * sc - j * 0.01F * sc,
                            z,
                            0.05F * sc - j * 0.01F * sc,
                            0.04F * sc - j * 0.008F * sc,
                            0.04F * sc,
                            null,
                            s(pu));
                }
            }
            case "Кристалл" -> {
                glass.gem(
                        at, 0.08F * sc, 0.2F * sc, new Quaternionf().rotateY(t * 1.5F), Solid.Look.glassy(0xFF9BE3FF));
                for (int i = 0; i < 3; i++) {
                    float a = t * 2.0F + i * 2.094F;
                    sd.gem(
                            new Vector3f(
                                    at.x + (float) Math.cos(a) * 0.18F * sc,
                                    at.y + 0.04F * sin(t * 3 + i) * sc,
                                    at.z + (float) Math.sin(a) * 0.18F * sc),
                            0.025F * sc,
                            0.05F * sc,
                            new Quaternionf().rotateY(a),
                            s(0xFFB98CFF));
                }
                Show.sprite(v, Show.ORB, at.x, at.y, at.z, 0.5F * sc, 0, Show.alpha(0xFF7FD8FF, 0.4F), 0, 1);
            }
            default -> { // котик
                int o = 0xFFF0A040, st = 0xFFC87A2A, w = 0xFFFFF4E8, b = 0xFF1A1414;
                part(sd, at, q, 0, 0, 0, 0.1F * sc, 0.085F * sc, 0.16F * sc, null, m(o));
                part(sd, at, q, 0, 0.001F, -0.04F * sc, 0.102F * sc, 0.087F * sc, 0.02F * sc, null, m(st));
                part(sd, at, q, 0, 0.001F, 0.05F * sc, 0.102F * sc, 0.087F * sc, 0.02F * sc, null, m(st));
                part(sd, at, q, 0, 0.09F * sc, 0.19F * sc, 0.1F * sc, 0.085F * sc, 0.085F * sc, null, m(o));
                part(sd, at, q, 0, 0.06F * sc, 0.278F * sc, 0.045F * sc, 0.03F * sc, 0.01F * sc, null, m(w));
                part(sd, at, q, 0, 0.075F * sc, 0.29F * sc, 0.012F * sc, 0.01F * sc, 0.006F * sc, null, m(0xFFFF8AA8));
                for (int i = -1; i <= 1; i += 2) {
                    part(
                            sd,
                            at,
                            q,
                            i * 0.06F * sc,
                            0.19F * sc,
                            0.19F * sc,
                            0.03F * sc,
                            0.035F * sc,
                            0.015F * sc,
                            null,
                            m(o));
                    part(
                            sd,
                            at,
                            q,
                            i * 0.045F * sc,
                            0.115F * sc,
                            0.276F * sc,
                            0.018F * sc,
                            0.022F * sc,
                            0.005F * sc,
                            null,
                            m(0xFF3AE05A));
                    part(
                            sd,
                            at,
                            q,
                            i * 0.045F * sc,
                            0.115F * sc,
                            0.279F * sc,
                            0.006F * sc,
                            0.018F * sc,
                            0.004F * sc,
                            null,
                            m(b));
                    for (int j = -1; j <= 1; j += 2) {
                        float leg = speed > 0.3F ? sin(t * 12.0F + (i * j > 0 ? 0 : 3.14F)) * 0.4F : 0.0F;
                        part(
                                sd,
                                at,
                                q,
                                i * 0.065F * sc,
                                -0.1F * sc,
                                j * 0.1F * sc,
                                0.025F * sc,
                                0.04F * sc,
                                0.025F * sc,
                                new Quaternionf().rotateX(leg),
                                m(o));
                    }
                }
                Quaternionf tail = new Quaternionf().rotateY(wag * 0.8F).rotateX(-0.7F);
                part(sd, at, q, 0, 0.07F * sc, -0.2F * sc, 0.022F * sc, 0.022F * sc, 0.1F * sc, tail, m(o));
            }
        }
        sd.draw(v, true);
        glass.draw(v, false);
        Solid.shadow(v, at.x, v.y(py), at.z, 0.18F * sc, at.y - v.y(py), 0.45F);
    }
}
