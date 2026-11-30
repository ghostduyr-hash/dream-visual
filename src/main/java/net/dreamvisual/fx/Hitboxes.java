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
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Health;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.dreamvisual.core.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Hitboxes extends Module {
    /** What the frame is built of. */
    enum Shape {
        FULL,
        CORNERS,
        PILLARS,
        DASHED,
        DOUBLE,
        RINGS,
        CAPSULE,
        FRAME_2D,
        BRACKETS_2D,
        BASE
    }

    /** Where the colours come from. */
    enum Tint {
        THEME,
        FIXED,
        RAINBOW,
        HEALTH
    }

    /** How it moves. */
    enum Motion {
        NONE,
        PULSE,
        BREATHE,
        SPIN,
        SCAN,
        FLICKER
    }

    record Preset(
            String name,
            Shape shape,
            Tint tint,
            int c0,
            int c1,
            boolean diamond,
            boolean glow,
            boolean strong,
            boolean fill,
            boolean flow,
            Motion motion) {}

    private static Preset p(
            String n, Shape s, Tint t, int c0, int c1, boolean glow, boolean strong, boolean fill, Motion m) {
        return new Preset(n, s, t, c0, c1, false, glow, strong, fill, false, m);
    }

    static final String CUSTOM = "Свой (настройки ниже)";
    static final Preset[] PRESETS = {
        p("Неон", Shape.FULL, Tint.FIXED, 0xFF2AF5FF, 0xFFFF2FD1, true, true, false, Motion.NONE),
        p("Золотые углы", Shape.CORNERS, Tint.FIXED, 0xFFFFF1A8, 0xFFFFB000, true, false, false, Motion.NONE),
        p("Кольца", Shape.RINGS, Tint.THEME, 0, 0, true, false, false, Motion.NONE),
        p("Капсула", Shape.CAPSULE, Tint.FIXED, 0xFFB794FF, 0xFF5B8CFF, true, false, false, Motion.NONE),
        p("Сканер", Shape.FULL, Tint.FIXED, 0xFF7CFFB2, 0xFF00C2FF, true, false, false, Motion.SCAN),
        p("Пульс", Shape.FULL, Tint.THEME, 0, 0, true, false, false, Motion.PULSE),
        p("Вращение", Shape.FULL, Tint.FIXED, 0xFFFF9EC4, 0xFFB57BFF, true, false, false, Motion.SPIN),
        new Preset(
                "Ромб", Shape.FULL, Tint.FIXED, 0xFFFFE27A, 0xFFFF6A00, true, true, false, false, false, Motion.NONE),
        p("Пунктир", Shape.DASHED, Tint.THEME, 0, 0, false, false, false, Motion.NONE),
        p("Двойная", Shape.DOUBLE, Tint.FIXED, 0xFFFFFFFF, 0xFF9AC8FF, true, false, false, Motion.NONE),
        p("Колонны", Shape.PILLARS, Tint.FIXED, 0xFF3EE6FF, 0xFF5B3BFF, true, false, false, Motion.NONE),
        p("Рамка 2D", Shape.FRAME_2D, Tint.THEME, 0, 0, true, false, false, Motion.NONE),
        p("Скобки 2D", Shape.BRACKETS_2D, Tint.FIXED, 0xFFFFFFFF, 0xFFFF4D6D, true, false, false, Motion.NONE),
        new Preset("Основание", Shape.BASE, Tint.THEME, 0, 0, false, true, false, true, true, Motion.PULSE),
        new Preset(
                "Голограмма",
                Shape.FULL,
                Tint.FIXED,
                0xFF8BF0FF,
                0xFF1F7BFF,
                false,
                true,
                false,
                true,
                true,
                Motion.FLICKER),
        p("Огонь", Shape.FULL, Tint.FIXED, 0xFFFF3A0A, 0xFFFFE08A, true, true, false, Motion.FLICKER),
        p("Лёд", Shape.CORNERS, Tint.FIXED, 0xFFFFFFFF, 0xFF5BC8FF, true, true, false, Motion.NONE),
        p("Радуга", Shape.FULL, Tint.RAINBOW, 0, 0, true, false, false, Motion.NONE),
        new Preset("Здоровье", Shape.FULL, Tint.HEALTH, 0, 0, false, true, false, true, false, Motion.NONE),
        p("Токсин", Shape.DOUBLE, Tint.FIXED, 0xFFE8FF7A, 0xFF27C93F, true, false, false, Motion.PULSE),
        p("Кровь", Shape.CORNERS, Tint.FIXED, 0xFFFF6A5A, 0xFF8A0A12, true, true, false, Motion.PULSE),
        p("Дыхание", Shape.FULL, Tint.THEME, 0, 0, true, false, false, Motion.BREATHE),
    };

    private static String[] presetNames() {
        String[] out = new String[PRESETS.length + 1];
        out[0] = CUSTOM;
        for (int i = 0; i < PRESETS.length; i++) out[i + 1] = PRESETS[i].name();
        return out;
    }

    public final Setting.Mode preset = this.add(new Setting.Mode("preset", "Режим", CUSTOM, presetNames()));
    public final Setting.Bool players = this.add(new Setting.Bool("players", "Игроки", true));
    public final Setting.Bool mobs = this.add(new Setting.Bool("mobs", "Враждебные мобы", true));
    public final Setting.Bool animals = this.add(new Setting.Bool("animals", "Животные", false));
    public final Setting.Bool items = this.add(new Setting.Bool("items", "Предметы", false));
    public final Setting.Num range = this.add(new Setting.Num("range", "Дальность", 48.0, 8.0, 128.0, 4.0, " бл"));
    public final Setting.Bool outline = this.add(new Setting.Bool("outline", "Обводка", true));
    public final Setting.Mode style;
    public final Setting.Num corner;
    public final Setting.Num width;
    public final Setting.Mode colourMode;
    public final Setting.Colour colourA;
    public final Setting.Bool gradient;
    public final Setting.Colour colourB;
    public final Setting.Bool hover;
    public final Setting.Colour hoverColour;
    public final Setting.Bool flash;
    public final Setting.Colour flashColour;
    public final Setting.Bool glow;
    public final Setting.Mode glowMode;
    public final Setting.Bool fill;
    public final Setting.Mode fillType;
    public final Setting.Num fillAlpha;
    private static final int[][] EDGES =
            new int[][] {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}
            };

    public Hitboxes() {
        super(
                "hitboxes",
                "Хитбоксы",
                "Рамки сущностей: 22 режима — неон, кольца, капсула, 2D-рамка, сканер, вращение, голограмма — или свой вид",
                Category.PLAYERS,
                false);
        Setting.Mode mode = this.add(new Setting.Mode("style", "Вид обводки", "Полная", "Полная", "Углы"));
        this.style = (Setting.Mode) mode.showIf(() -> this.outline.on() && this.custom());
        this.corner = (this.add(new Setting.Num("corner", "Длина углов", 0.25, 0.05, 0.45, 0.05, "")))
                .showIf(() -> this.outline.on()
                        && (this.custom()
                                ? this.style.is("Углы")
                                : this.shape() == Shape.CORNERS || this.shape() == Shape.BRACKETS_2D));
        this.width = this.add(new Setting.Num("width2", "Толщина", 2.0, 0.5, 5.0, 0.5, " px"))
                .showIf(this.outline::on);
        this.colourMode = this.add(
                        new Setting.Mode("colour_mode", "Окраска", "Тема", "Тема", "Свой", "Здоровье", "Радуга"))
                .showIf(this::custom);
        this.colourA = (this.add(new Setting.Colour("colour_a", "Цвет", false, 0xFFC084FC)))
                .showIf(() -> this.custom() && this.colourMode.is("Свой"));
        this.gradient = (this.add(new Setting.Bool("gradient", "Градиент", true)))
                .showIf(() -> this.custom() && !this.colourMode.is("Здоровье"));
        this.colourB = (this.add(new Setting.Colour("colour_b", "Цвет градиента", false, 0xFF22D3EE)))
                .showIf(() -> this.custom() && this.gradient.on() && this.colourMode.is("Свой"));
        this.hover = this.add(new Setting.Bool("hover", "Цвет при наведении", true));
        this.hoverColour = this.add(new Setting.Colour("hover_colour", "Цвет наведения", false, -50354))
                .showIf(this.hover::on);
        this.flash = this.add(new Setting.Bool("flash", "Вспышка при ударе", true));
        this.flashColour = this.add(new Setting.Colour("flash_colour", "Цвет вспышки", false, -1))
                .showIf(this.flash::on);
        this.glow = this.add(new Setting.Bool("glow", "Свечение", true)).showIf(this::custom);
        Setting.Mode mode2 = this.add(new Setting.Mode("glow_mode", "Сила свечения", "Обычное", "Обычное", "Сильное"));
        this.glowMode = (Setting.Mode) mode2.showIf(() -> this.custom() && this.glow.on());
        this.fill = this.add(new Setting.Bool("fill", "Заливка", false)).showIf(this::custom);
        mode2 = this.add(new Setting.Mode("fill_type", "Тип заливки", "Прозрачная", "Прозрачная", "Переливание"));
        this.fillType = (Setting.Mode) mode2.showIf(() -> this.custom() && this.fill.on());
        this.fillAlpha = this.add(new Setting.Num("fill_alpha", "Плотность заливки", 22.0, 5.0, 70.0, 1.0, "%"))
                .showIf(this::fillOn);
        this.speed = this.add(new Setting.Num("speed", "Скорость анимации", 1.0, 0.2, 3.0, 0.1, "×"))
                .showIf(() -> !this.custom());
    }

    public final Setting.Num speed;

    private boolean custom() {
        return this.preset.is(CUSTOM);
    }

    /** The chosen preset, or null for the hand-made frame. */
    private Preset presetChosen() {
        int i = this.preset.index();
        return i <= 0 ? null : PRESETS[i - 1];
    }

    private Shape shape() {
        Preset p = this.presetChosen();
        return p != null ? p.shape() : (this.style.is("Углы") ? Shape.CORNERS : Shape.FULL);
    }

    private boolean glowOn() {
        Preset p = this.presetChosen();
        return p != null ? p.glow() : this.glow.on();
    }

    private boolean strongGlow() {
        Preset p = this.presetChosen();
        return p != null ? p.strong() : this.glowMode.is("Сильное");
    }

    private boolean fillOn() {
        Preset p = this.presetChosen();
        return p != null ? p.fill() : this.fill.on();
    }

    private boolean flowFill() {
        Preset p = this.presetChosen();
        return p != null ? p.flow() : this.fillType.is("Переливание");
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private boolean wants(Entity e) {
        if (e != mc().player && !e.isRemoved() && (!e.isInvisible() || e instanceof ItemEntity)) {
            if (!(e instanceof Avatar)) {
                if (e instanceof ItemEntity) {
                    return this.items.on();
                } else if (!(e instanceof LivingEntity)) {
                    return false;
                } else {
                    return e instanceof Enemy ? this.mobs.on() : this.animals.on();
                }
            } else {
                return this.players.on() && !e.isSpectator();
            }
        } else {
            return false;
        }
    }

    private int colour(Entity e, float t, float time, int index) {
        int c;
        Preset pr = this.presetChosen();
        String mode = this.colourMode.get();
        if (pr != null) {
            mode = switch (pr.tint()) {
                case THEME -> "Тема";
                case RAINBOW -> "Радуга";
                case HEALTH -> "Здоровье";
                case FIXED -> "preset";
            };
        }
        switch (mode) {
            case "preset":
                c = Paint.lerp(pr.c0() | 0xFF000000, pr.c1() | 0xFF000000, t);
                break;
            case "Свой":
                c = this.gradient.on()
                        ? Paint.lerp(this.colourA.argb() | 0xFF000000, this.colourB.argb() | 0xFF000000, t)
                        : this.colourA.argb() | 0xFF000000;
                break;
            case "Радуга":
                c = Paint.hsv(
                        Paint.frac((float) index * 0.13F
                                + time * 0.12F
                                + (pr != null || this.gradient.on() ? t * 0.35F : 0.0F)),
                        0.65F,
                        1.0F);
                break;
            case "Здоровье":
                float f2;
                if (e instanceof LivingEntity l) {
                    f2 = Health.of(l).fraction();
                } else {
                    f2 = 1.0F;
                }

                float hp = f2;
                c = hp > 0.5F
                        ? Paint.lerp(0xFFFACC15, 0xFF4ADE80, (hp - 0.5F) * 2.0F)
                        : Paint.lerp(0xFFF43F5E, 0xFFFACC15, hp * 2.0F);
                break;
            default:
                c = pr != null || this.gradient.on()
                        ? Paint.lerp(Theme.accent() | 0xFF000000, Theme.accent2() | 0xFF000000, t)
                        : Theme.accent() | 0xFF000000;
        }

        if (this.hover.on() && e == mc().crosshairPickEntity) {
            c = Paint.lerp(c, this.hoverColour.argb() | 0xFF000000, 0.85F);
        }

        if (this.flash.on() && e instanceof LivingEntity l) {
            if (l.hurtTime > 0) {
                c = Paint.lerp(c, this.flashColour.argb() | 0xFF000000, (float) l.hurtTime / 10.0F);
            }
        }

        // the preset's motion that shows in the colour: pulsing or flickering brightness
        if (pr != null && pr.motion() == Motion.PULSE) {
            c = Px(c, 0.45F + 0.55F * (float) (0.5 + 0.5 * Math.sin(time * 4.0)));
        } else if (pr != null && pr.motion() == Motion.FLICKER) {
            float f = (float) (Math.sin(time * 23.0 + index) * Math.sin(time * 9.0 + index * 2.0));
            c = Px(c, 0.65F + 0.35F * f);
        }

        return c;
    }

    public void render(WorldRenderContext ctx, Vec3 cam, float pt) {
        if (mc().level != null && mc().player != null) {
            double r2 = this.range.get() * this.range.get();
            List<Box> boxes = new ArrayList<>();
            this.frameLines.clear();
            int index = 0;

            for (Entity e : mc().level.entitiesForRendering()) {
                if (this.wants(e) && !(e.distanceToSqr((Entity) mc().player) > r2)) {
                    double x = e.xo + (e.getX() - e.xo) * (double) pt;
                    double y = e.yo + (e.getY() - e.yo) * (double) pt;
                    double z = e.zo + (e.getZ() - e.zo) * (double) pt;
                    AABB bb = e.getBoundingBox().move(x - e.getX(), y - e.getY(), z - e.getZ());
                    Preset pr = this.presetChosen();
                    if (pr != null && pr.motion() == Motion.BREATHE) {
                        bb = bb.inflate(0.04 + 0.04 * Math.sin(System.nanoTime() / 1.0E9 * 3.0 * this.speed.f()));
                    }
                    boxes.add(new Box(e, bb, index++));
                }
            }

            if (!boxes.isEmpty()) {
                PoseStack.Pose pose = ctx.matrices().last();
                float time = Theme.animations
                        ? (float) (System.nanoTime() % 1000000000000L)
                                / 1.0E9F
                                * (this.custom() ? 1.0F : this.speed.f())
                        : 0.0F;
                double fov =
                        Math.toRadians((double) (Integer) mc().options.fov().get());
                float perPx = (float) (2.0
                        * Math.tan(fov / 2.0)
                        / (double) Math.max(1, mc().getWindow().getHeight()));
                VertexConsumer solid = ctx.consumers().getBuffer(Fx.solid(false));

                for (Box b : boxes) {
                    if (this.fillOn()) {
                        this.fill(solid, pose, cam, b, time);
                    }

                    if (this.outline.on()) {
                        this.edges(solid, pose, cam, b, time, perPx, this.width.f(), 1.0F, false);
                    }
                }

                if (this.glowOn() && this.outline.on()) {
                    VertexConsumer g = ctx.consumers().getBuffer(Fx.type(Fx.Tex.LINE_GLOW, true));
                    boolean strong = this.strongGlow();

                    for (Box b : boxes) {
                        double dist = b.b.getCenter().distanceTo(cam);
                        float near = 1.0F - (float) Math.max(0.0, Math.min(1.0, (dist - 14.0) / 18.0));
                        if (!(near <= 0.01F)) {
                            this.edges(
                                    g,
                                    pose,
                                    cam,
                                    b,
                                    time,
                                    perPx,
                                    this.width.f() * (strong ? 7.0F : 4.5F) + 4.0F,
                                    (strong ? 0.6F : 0.28F) * near,
                                    true);
                            if (strong) {
                                this.edges(
                                        g, pose, cam, b, time, perPx, this.width.f() * 14.0F + 8.0F, 0.3F * near, true);
                            }
                        }
                    }
                }
            }
        }
    }

    private static Vec3[] corners(AABB b) {
        return new Vec3[] {
            new Vec3(b.minX, b.minY, b.minZ),
            new Vec3(b.maxX, b.minY, b.minZ),
            new Vec3(b.maxX, b.minY, b.maxZ),
            new Vec3(b.minX, b.minY, b.maxZ),
            new Vec3(b.minX, b.maxY, b.minZ),
            new Vec3(b.maxX, b.maxY, b.minZ),
            new Vec3(b.maxX, b.maxY, b.maxZ),
            new Vec3(b.minX, b.maxY, b.maxZ)
        };
    }

    private void edges(
            VertexConsumer vc,
            PoseStack.Pose pose,
            Vec3 cam,
            Box box,
            float time,
            float perPx,
            float px,
            float strength,
            boolean glowPass) {
        double h = Math.max(0.001, box.b.maxY - box.b.minY);
        // the frame is the same for the solid pass and the glow passes: built once a frame
        for (Vec3[] seg : this.frameLines.computeIfAbsent(box, bx -> this.lines(bx, cam, time))) {
            this.segment(vc, pose, cam, box, seg[0], seg[1], h, time, perPx, px, strength, glowPass);
        }
    }

    /** The box's 8 corners, turned round its vertical axis by {@code turn} radians. */
    private static Vec3[] corners(AABB b, double turn) {
        Vec3[] p = corners(b);
        if (turn == 0.0) return p;
        Vec3 c = b.getCenter();
        double cos = Math.cos(turn), sin = Math.sin(turn);
        for (int i = 0; i < p.length; i++) {
            double dx = p[i].x - c.x, dz = p[i].z - c.z;
            p[i] = new Vec3(c.x + dx * cos - dz * sin, p[i].y, c.z + dx * sin + dz * cos);
        }
        return p;
    }

    /** A horizontal circle round the box at height y, as segments. */
    private static void ring(List<Vec3[]> out, AABB b, double y, double r, int n) {
        Vec3 c = b.getCenter();
        for (int i = 0; i < n; i++) {
            double a0 = Math.PI * 2 * i / n, a1 = Math.PI * 2 * (i + 1) / n;
            out.add(new Vec3[] {
                new Vec3(c.x + Math.cos(a0) * r, y, c.z + Math.sin(a0) * r),
                new Vec3(c.x + Math.cos(a1) * r, y, c.z + Math.sin(a1) * r)
            });
        }
    }

    /** Every line of the frame, in world space. */
    private List<Vec3[]> lines(Box box, Vec3 cam, float time) {
        List<Vec3[]> out = new ArrayList<>();
        Preset pr = this.presetChosen();
        Shape shape = this.shape();
        AABB b = box.b;
        double turn = 0.0;
        if (pr != null && pr.diamond()) turn = Math.PI / 4;
        if (pr != null && pr.motion() == Motion.SPIN) turn = time * 1.6;
        double r = Math.max(b.getXsize(), b.getZsize()) * 0.62;
        switch (shape) {
            case RINGS -> {
                ring(out, b, b.minY + 0.02, r, 28);
                ring(out, b, b.maxY, r, 28);
            }
            case CAPSULE -> {
                ring(out, b, b.minY + 0.02, r, 28);
                ring(out, b, b.maxY, r, 28);
                Vec3 c = b.getCenter();
                for (int i = 0; i < 4; i++) {
                    double a = Math.PI / 2 * i + turn;
                    double x = c.x + Math.cos(a) * r, z = c.z + Math.sin(a) * r;
                    out.add(new Vec3[] {new Vec3(x, b.minY + 0.02, z), new Vec3(x, b.maxY, z)});
                }
            }
            case BASE -> {
                Vec3[] p = corners(b, turn);
                for (int i = 0; i < 4; i++) out.add(new Vec3[] {p[i], p[(i + 1) % 4]});
            }
            case FRAME_2D, BRACKETS_2D -> {
                // a flat frame turned to the camera, as wide as the box seen from here
                Vec3 c = b.getCenter();
                Vec3 view = c.subtract(cam);
                Vec3 right = new Vec3(-view.z, 0.0, view.x);
                right = right.lengthSqr() < 1.0E-8 ? new Vec3(1, 0, 0) : right.normalize();
                double half = Math.max(b.getXsize(), b.getZsize()) * 0.6;
                Vec3 foot = new Vec3(c.x, b.minY, c.z);
                Vec3 bl = foot.subtract(right.scale(half));
                Vec3 br = foot.add(right.scale(half));
                Vec3 tl = new Vec3(bl.x, b.maxY, bl.z);
                Vec3 tr = new Vec3(br.x, b.maxY, br.z);
                Vec3[][] sides = {{bl, br}, {br, tr}, {tr, tl}, {tl, bl}};
                double k = this.corner.get();
                for (Vec3[] s : sides) {
                    if (shape == Shape.FRAME_2D) {
                        out.add(s);
                    } else {
                        out.add(new Vec3[] {s[0], s[0].lerp(s[1], k)});
                        out.add(new Vec3[] {s[1].lerp(s[0], k), s[1]});
                    }
                }
            }
            default -> {
                Vec3[] p = corners(b, turn);
                for (int[] edge : EDGES) {
                    Vec3 a = p[edge[0]];
                    Vec3 e = p[edge[1]];
                    boolean vertical = edge[0] < 4 && edge[1] >= 4;
                    switch (shape) {
                        case CORNERS -> {
                            double k = this.corner.get();
                            out.add(new Vec3[] {a, a.lerp(e, k)});
                            out.add(new Vec3[] {e.lerp(a, k), e});
                        }
                        case PILLARS -> {
                            if (vertical) out.add(new Vec3[] {a, e});
                        }
                        case DASHED -> {
                            int n = 7;
                            for (int i = 0; i < n; i += 2) {
                                out.add(new Vec3[] {a.lerp(e, (double) i / n), a.lerp(e, (i + 1.0) / n)});
                            }
                        }
                        default -> out.add(new Vec3[] {a, e});
                    }
                }
                if (shape == Shape.DOUBLE) {
                    Vec3[] q = corners(b.deflate(Math.min(b.getXsize(), b.getYsize()) * 0.12), turn);
                    for (int[] edge : EDGES) out.add(new Vec3[] {q[edge[0]], q[edge[1]]});
                }
            }
        }
        if (pr != null && pr.motion() == Motion.SCAN) {
            // a ring of light running up the body and starting over
            double f = time * 0.6 - Math.floor(time * 0.6);
            double y = b.minY + f * (b.maxY - b.minY);
            Vec3[] p = corners(new AABB(b.minX, y, b.minZ, b.maxX, y, b.maxZ), turn);
            for (int i = 0; i < 4; i++) out.add(new Vec3[] {p[i], p[(i + 1) % 4]});
        }
        return out;
    }

    private void segment(
            VertexConsumer vc,
            PoseStack.Pose pose,
            Vec3 cam,
            Box box,
            Vec3 a,
            Vec3 b,
            double h,
            float time,
            float perPx,
            float px,
            float strength,
            boolean glowPass) {
        Vec3 ra = a.subtract(cam);
        Vec3 rb = b.subtract(cam);
        Vec3 dir = rb.subtract(ra);
        Vec3 mid = ra.add(rb).scale(0.5);
        Vec3 side = dir.cross(mid);
        if (!(side.lengthSqr() < 1.0E-12)) {
            double cap = Math.min(box.b.getXsize(), box.b.getYsize()) * (glowPass ? 0.12 : 0.035);
            double halfA = Math.min(cap, Math.max(0.002, ra.length() * (double) perPx * (double) px / 2.0));
            double halfB = Math.min(cap, Math.max(0.002, rb.length() * (double) perPx * (double) px / 2.0));
            side = side.normalize();
            int ca = this.colour(box.e, (float) ((a.y - box.b.minY) / h), time, box.index);
            int cb = this.colour(box.e, (float) ((b.y - box.b.minY) / h), time, box.index);
            if (glowPass) {
                ca = Fx.pm(Px(ca, strength));
                cb = Fx.pm(Px(cb, strength));
            }

            Vec3 ext = dir.normalize();
            Vec3 a0 = ra.subtract(ext.scale(glowPass ? 0.0 : halfA));
            Vec3 b0 = rb.add(ext.scale(glowPass ? 0.0 : halfB));
            Vec3 sa = side.scale(halfA);
            Vec3 sb = side.scale(halfB);
            Fx.v(vc, pose, (float) (a0.x + sa.x), (float) (a0.y + sa.y), (float) (a0.z + sa.z), 0.0F, 0.0F, ca);
            Fx.v(vc, pose, (float) (a0.x - sa.x), (float) (a0.y - sa.y), (float) (a0.z - sa.z), 0.0F, 1.0F, ca);
            Fx.v(vc, pose, (float) (b0.x - sb.x), (float) (b0.y - sb.y), (float) (b0.z - sb.z), 1.0F, 1.0F, cb);
            Fx.v(vc, pose, (float) (b0.x + sb.x), (float) (b0.y + sb.y), (float) (b0.z + sb.z), 1.0F, 0.0F, cb);
        }
    }

    private static int Px(int c, float a) {
        return Math.round(Math.max(0.0F, Math.min(1.0F, a)) * 255.0F) << 24 | c & 0xFFFFFF;
    }

    private void fill(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Box box, float time) {
        Vec3[] p = corners(box.b);
        double h = Math.max(0.001, box.b.maxY - box.b.minY);
        float alpha = this.fillAlpha.f() / 100.0F;
        boolean flow = this.flowFill();
        int bands = flow ? 10 : 1;
        int[][] sides = new int[][] {{0, 1, 5, 4}, {1, 2, 6, 5}, {2, 3, 7, 6}, {3, 0, 4, 7}};

        for (int[] f : sides) {
            for (int i = 0; i < bands; i++) {
                float t0 = (float) i / (float) bands;
                float t1 = (float) (i + 1) / (float) bands;
                Vec3 a = p[f[0]].lerp(p[f[3]], (double) t0);
                Vec3 b = p[f[1]].lerp(p[f[2]], (double) t0);
                Vec3 c = p[f[1]].lerp(p[f[2]], (double) t1);
                Vec3 d = p[f[0]].lerp(p[f[3]], (double) t1);
                int c0 = this.fillColour(box, t0, time, alpha, flow);
                int c1 = this.fillColour(box, t1, time, alpha, flow);
                quad(vc, pose, cam, a, b, c, d, c0, c0, c1, c1);
            }
        }

        int cTop = this.fillColour(box, 1.0F, time, alpha, flow);
        int cBot = this.fillColour(box, 0.0F, time, alpha, flow);
        quad(vc, pose, cam, p[4], p[5], p[6], p[7], cTop, cTop, cTop, cTop);
        quad(vc, pose, cam, p[0], p[1], p[2], p[3], cBot, cBot, cBot, cBot);
    }

    private int fillColour(Box box, float t, float time, float alpha, boolean flow) {
        float a = alpha;
        if (flow) {
            a = alpha
                    * (0.45F
                            + 0.55F
                                    * (float)
                                            (0.5 + 0.5 * Math.sin(((double) t * 2.2 - (double) time * 1.6) * Math.PI)));
        }

        return Px(this.colour(box.e, t, time, box.index), a);
    }

    private static void quad(
            VertexConsumer vc,
            PoseStack.Pose pose,
            Vec3 cam,
            Vec3 a,
            Vec3 b,
            Vec3 c,
            Vec3 d,
            int ca,
            int cb,
            int cc,
            int cd) {
        Vec3[] q = {a, b, c, d};
        int[] col = {ca, cb, cc, cd};

        for (int i = 0; i < 4; i++) {
            Vec3 r = q[i].subtract(cam);
            Fx.v(
                    vc,
                    pose,
                    (float) r.x,
                    (float) r.y,
                    (float) r.z,
                    i != 0 && i != 3 ? 1.0F : 0.0F,
                    i < 2 ? 0.0F : 1.0F,
                    col[i]);
        }
    }

    /** Each box's lines for this frame. */
    private final java.util.Map<Box, List<Vec3[]>> frameLines = new java.util.IdentityHashMap<>();

    private static record Box(Entity e, AABB b, int index) {}
}
