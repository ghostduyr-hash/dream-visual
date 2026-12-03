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
import java.util.Random;
import net.dreamvisual.core.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.SpecialGuiElementRegistry;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.gui.render.state.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The title screen's scene: an open hand, palm up, and above it the Dream logo in 3D: a glass "D" wrapped in a string
 * of glowing bulbs, turning slowly and floating, its light falling on the palm, with motes of light drifting up.
 */
public final class TitleScene {
    private static final long START = System.nanoTime();

    private TitleScene() {}

    public static void register() {
        SpecialGuiElementRegistry.register(ctx -> new Renderer(ctx.vertexConsumers()));
    }

    public static record Picture(int x0, int y0, int x1, int y1, float scale) implements PictureInPictureRenderState {
        public ScreenRectangle scissorArea() {
            return null;
        }

        public ScreenRectangle bounds() {
            return PictureInPictureRenderState.getBounds(this.x0, this.y0, this.x1, this.y1, (ScreenRectangle) null);
        }
    }

    private static final class Renderer extends PictureInPictureRenderer<Picture> {
        Renderer(MultiBufferSource.BufferSource buffers) {
            super(buffers);
        }

        public Class<Picture> getRenderStateClass() {
            return Picture.class;
        }

        protected float getTranslateY(int height, int guiScale) {
            return height / 2.0F;
        }

        protected boolean textureIsReadyToBlit(Picture state) {
            return false;
        }

        protected String getTextureLabel() {
            return "dream title scene";
        }

        protected void renderToTexture(Picture state, PoseStack ps) {
            float t = (System.nanoTime() - START) / 1.0E9F;
            Quaternionf turn = new Quaternionf()
                    .rotateX((float) Math.toRadians(10 + Math.sin(t * 0.2) * 1.5))
                    .rotateY((float) Math.toRadians(Math.sin(t * 0.13) * 3));
            ps.mulPose(Axis.ZP.rotation((float) Math.PI));
            ps.mulPose(turn);
            Quaternionf back = new Quaternionf(turn).conjugate();
            Vector3f left = back.transform(new Vector3f(1, 0, 0));
            Vector3f up = back.transform(new Vector3f(0, 1, 0));
            Vector3f forward = back.transform(new Vector3f(0, 0, 1));
            Show.View v = new Show.View(ps, ps.last().pose(), Vec3.ZERO, left, up, forward);
            scene(v, t);
            this.bufferSource.endBatch();
        }
    }

    // ---------------------------------------------------------------- the hand

    private static final int SKIN = 0xFFF3C7AA;

    /** Hand space: x across the palm (thumb at +x), y out of the palm, z towards the fingertips. */
    private static Matrix4f handFrame(float t) {
        return new Matrix4f()
                .translate(-0.35F, -1.05F + (float) Math.sin(t * 0.9) * 0.02F, 0.2F)
                .rotateY((float) Math.toRadians(-62))
                .rotateX((float) Math.toRadians(-8))
                .rotateZ((float) Math.toRadians(46));
    }

    private static Vector3f at(Matrix4f m, Vector3f p) {
        return m.transformPosition(new Vector3f(p));
    }

    private static Vector3f at(Matrix4f m, float x, float y, float z) {
        return m.transformPosition(new Vector3f(x, y, z));
    }

    /** A rounded limb: spheres strung from a to b, their size easing from ra to rb, so the solid reads smooth. */
    private static void capsule(Solid s, Vector3f a, Vector3f b, float ra, float rb, Solid.Look look) {
        float len = a.distance(b);
        int n = Math.max(2, (int) Math.ceil(len / (Math.min(ra, rb) * 0.14F)));
        Quaternionf q = new Quaternionf();
        for (int i = 0; i <= n; i++) {
            float f = i / (float) n;
            Vector3f c = new Vector3f(a).lerp(b, f);
            s.sphere(c, ra + (rb - ra) * f, 8, 14, q, look);
        }
    }

    /** A finger from its knuckle: three bones, each bent up a little more, curling the open hand into a cup. */
    private static Vector3f finger(
            Solid s, Matrix4f m, float x, float z, float spread, float[] len, float[] curl, float r, Solid.Look look) {
        Vector3f p = new Vector3f(x, 0.02F, z);
        float pitch = 0;
        float yaw = (float) Math.toRadians(spread);
        for (int i = 0; i < 3; i++) {
            pitch += (float) Math.toRadians(curl[i]);
            Vector3f d = new Vector3f((float) (Math.sin(yaw) * Math.cos(pitch)), (float) Math.sin(pitch), (float)
                    (Math.cos(yaw) * Math.cos(pitch)));
            Vector3f q = new Vector3f(p).add(d.mul(len[i]));
            float r0 = r * (1.0F - 0.1F * i), r1 = r * (1.0F - 0.1F * (i + 1)) * (i == 2 ? 0.9F : 1.0F);
            capsule(s, at(m, p.x, p.y, p.z), at(m, q.x, q.y, q.z), r0, r1, look);
            p = q;
        }
        return p;
    }

    private static void hand(Solid s, Matrix4f m) {
        Solid.Look skin = new Solid.Look(SKIN, 0.35F, 0.0F);
        Solid.Look deep = new Solid.Look(0xFFE8B596, 0.3F, 0.0F);
        // the forearm, coming in from below the frame
        capsule(s, at(m, 0, -0.06F, -0.05F), at(m, 0, -1.25F, -2.3F), 0.27F, 0.34F, deep);
        // the palm: a cupped pad, its edges higher than its middle
        for (int i = 0; i < 6; i++) {
            for (int j = 0; j < 6; j++) {
                float x = -0.34F + 0.68F * i / 5.0F, z = 0.05F + 0.9F * j / 5.0F;
                float y = 0.16F * (x / 0.36F) * (x / 0.36F) - 0.05F + 0.04F * (float) Math.sin(z * 3);
                float r = 0.19F - 0.03F * Math.abs(x) / 0.34F;
                s.sphere(at(m, x, y - 0.06F, z), r, 8, 14, new Quaternionf(), skin);
            }
        }
        // the heel of the thumb, a soft mound
        s.sphere(at(m, 0.26F, 0.02F, 0.22F), 0.24F, 7, 12, new Quaternionf(), skin);
        s.sphere(at(m, -0.24F, 0.0F, 0.18F), 0.2F, 7, 12, new Quaternionf(), skin);
        // four fingers
        finger(s, m, 0.29F, 0.98F, 7, new float[] {0.42F, 0.26F, 0.2F}, new float[] {14, 22, 18}, 0.105F, skin);
        finger(s, m, 0.1F, 1.03F, 1, new float[] {0.47F, 0.3F, 0.22F}, new float[] {12, 24, 18}, 0.11F, skin);
        finger(s, m, -0.1F, 1.0F, -5, new float[] {0.44F, 0.28F, 0.2F}, new float[] {14, 26, 20}, 0.105F, skin);
        finger(s, m, -0.28F, 0.92F, -12, new float[] {0.33F, 0.22F, 0.17F}, new float[] {16, 28, 20}, 0.09F, skin);
        // the thumb: out to the side and up
        Vector3f p = new Vector3f(0.36F, 0.0F, 0.2F);
        float[][] bones = {{52, 14, 0.42F, 0.14F}, {38, 30, 0.32F, 0.125F}, {26, 42, 0.26F, 0.11F}};
        for (float[] b : bones) {
            double yaw = Math.toRadians(b[0]), pitch = Math.toRadians(b[1]);
            Vector3f q = new Vector3f(p)
                    .add((float) (Math.sin(yaw) * Math.cos(pitch)) * b[2], (float) Math.sin(pitch) * b[2], (float)
                            (Math.cos(yaw) * Math.cos(pitch) * b[2]));
            capsule(s, at(m, p.x, p.y, p.z), at(m, q.x, q.y, q.z), b[3], b[3] * 0.9F, skin);
            p = q;
        }
    }

    // ---------------------------------------------------------------- the logo

    /** The glass "D": a stem, a top and bottom bar and the round bowl, as bars of glass. */
    private static void letter(Solid s, Matrix4f m, Solid.Look glass) {
        float th = 0.085F;
        box(s, m, -0.34F, 0, 0, th, 0.5F, th, 0, glass);
        box(s, m, -0.2F, 0.5F - th, 0, 0.16F, th, th, 0, glass);
        box(s, m, -0.2F, -0.5F + th, 0, 0.16F, th, th, 0, glass);
        int n = 30;
        float cx = -0.05F, rx = 0.38F, ry = 0.5F - th;
        for (int i = 0; i < n; i++) {
            double a0 = Math.PI / 2 - Math.PI * i / n, a1 = Math.PI / 2 - Math.PI * (i + 1) / n;
            float x0 = cx + (float) Math.cos(a0) * rx, y0 = (float) Math.sin(a0) * ry;
            float x1 = cx + (float) Math.cos(a1) * rx, y1 = (float) Math.sin(a1) * ry;
            float len = (float) Math.hypot(x1 - x0, y1 - y0) * 0.5F + 0.012F;
            float ang = (float) Math.atan2(y1 - y0, x1 - x0);
            box(s, m, (x0 + x1) / 2, (y0 + y1) / 2, 0, len, th, th, ang, glass);
        }
    }

    private static void box(
            Solid s, Matrix4f m, float x, float y, float z, float hx, float hy, float hz, float rotZ, Solid.Look l) {
        Quaternionf q = m.getUnnormalizedRotation(new Quaternionf()).rotateZ(rotZ);
        float k = m.getScale(new Vector3f()).x;
        s.box(at(m, x, y, z), hx * k, hy * k, hz * k, q, l);
    }

    /** The string of bulbs round the letter: a spiral of points, top to bottom, behind and in front of it. */
    private static Vector3f bulb(float f) {
        double a = f * Math.PI * 2 * 2.6 + 0.6;
        return new Vector3f(
                (float) Math.cos(a) * 0.62F - 0.04F,
                -0.62F + 1.24F * f + (float) Math.sin(a * 2.0) * 0.04F,
                (float) Math.sin(a) * 0.42F);
    }

    /**
     * Merry Christmas: a Santa hat sitting on the top left of the letter, its tip falling to the left with a white
     * pompom, and snow lying along the top of the letter's bowl.
     */
    private static void hat(Solid s, Matrix4f m) {
        Solid.Look red = new Solid.Look(0xFFC8141E, 0.35F, 0.0F);
        Solid.Look fur = new Solid.Look(0xFFF6F6F2, 0.05F, 0.0F);
        Solid.Look snow = new Solid.Look(0xFFFFFFFF, 0.25F, 0.0F);
        Quaternionf q = new Quaternionf();
        float k = m.getScale(new Vector3f()).x;
        // the cap: up from the brim, then flopping over to the left
        Vector3f b = new Vector3f(-0.2F, 0.6F, 0), c = new Vector3f(-0.12F, 1.02F, 0);
        Vector3f tip = new Vector3f(-0.58F, 0.78F, 0.02F);
        int n = 40;
        for (int i = 0; i <= n; i++) {
            float f = i / (float) n;
            Vector3f p = new Vector3f(b)
                    .mul((1 - f) * (1 - f))
                    .add(new Vector3f(c).mul(2 * (1 - f) * f))
                    .add(new Vector3f(tip).mul(f * f));
            float r = 0.21F * (1 - f) + 0.035F * f;
            s.sphere(at(m, p), r * k, 8, 14, q, red);
        }
        // the white fur brim round its base
        for (int i = 0; i < 26; i++) {
            double a = Math.PI * 2 * i / 26;
            Vector3f p = new Vector3f(
                    -0.2F + (float) Math.cos(a) * 0.23F,
                    0.54F + (float) Math.cos(a) * 0.04F,
                    (float) Math.sin(a) * 0.2F);
            s.sphere(at(m, p), 0.075F * k, 6, 10, q, fur);
        }
        s.sphere(at(m, tip.x - 0.03F, tip.y - 0.05F, tip.z), 0.1F * k, 8, 14, q, fur);
        // snow along the top of the bowl
        Random r = new Random(3);
        for (int i = 0; i < 16; i++) {
            float x = 0.02F + r.nextFloat() * 0.3F;
            double a = Math.acos(Math.max(-1, Math.min(1, (x + 0.05F) / 0.38F)));
            float y = (float) Math.sin(a) * (0.5F - 0.085F) + 0.07F;
            s.sphere(at(m, x, y, (r.nextFloat() - 0.5F) * 0.1F), (0.04F + r.nextFloat() * 0.03F) * k, 5, 8, q, snow);
        }
    }

    private static void scene(Show.View v, float t) {
        int accent = Theme.accent() | 0xFF000000;
        // the logo alone, in the middle, floating
        Vector3f centre = new Vector3f(0, (float) Math.sin(t * 1.3) * 0.06F, 0);
        Vector3f palm = new Vector3f(centre).add(0, -1.1F, 0);

        // a soft bloom behind it
        Show.sprite(v, Fx.Tex.GLOW.id, centre.x, centre.y, centre.z, 3.4F, 0, Show.alpha(accent, 0.42F), 0, 1);
        Show.sprite(v, Fx.Tex.GLOW.id, centre.x, centre.y, centre.z, 1.7F, 0, 0x60FFF4E0, 0, 1);

        Matrix4f lm = new Matrix4f()
                .translate(centre)
                .rotateY(t * 0.7F)
                .rotateX((float) Math.sin(t * 0.7) * 0.08F)
                .scale(1.05F);
        // the wire, then the bulbs on it
        int n = 160;
        float[] xs = new float[n], ys = new float[n], zs = new float[n], ws = new float[n];
        int[] cs = new int[n];
        for (int i = 0; i < n; i++) {
            Vector3f p = at(lm, bulb(i / (float) (n - 1)));
            xs[i] = p.x;
            ys[i] = p.y;
            zs[i] = p.z;
            ws[i] = 0.025F;
            cs[i] = 0xFF22242C;
        }
        Show.line(v, Fx.Tex.LINE_CORE.id, xs, ys, zs, ws, cs, 1.0F, 0.0F);
        Solid bulbs = new Solid();
        int count = 22;
        Vector3f[] lights = new Vector3f[count];
        for (int i = 0; i < count; i++) {
            Vector3f p = at(lm, bulb((i + 0.5F) / count));
            lights[i] = p;
        }
        if (Christmas.on()) hat(bulbs, lm);
        bulbs.draw(v, true);

        Solid glass = new Solid();
        glass.eye = new Vector3f(v.forward()).normalize();
        letter(glass, lm, Solid.Look.glassy(Fx.lerp(accent, 0xFFFFFFFF, 0.55F)));
        glass.draw(v, false);

        // each bulb glows and twinkles a little on its own
        Show.twice(v.pose(), Show.ORB, 0.0F, 1.0F, e -> {
            for (int i = 0; i < count; i++) {
                float tw = 0.75F + 0.25F * (float) Math.sin(t * 3.1 + i * 1.7);
                Vector3f p = lights[i];
                int bc = Christmas.on() ? Christmas.bulb(i) : 0xFFFFE7B8;
                Show.quad(e, v, p.x, p.y, p.z, 0.2F * tw, 0, Show.alpha(bc, 0.9F * tw));
                Show.quad(e, v, p.x, p.y, p.z, 0.07F, 0, Christmas.on() ? Fx.lerp(bc, 0xFFFFFFFF, 0.6F) : 0xFFFFFFFF);
            }
            // motes of light drifting up off the palm
            Random r = new Random(7);
            for (int i = 0; i < 46; i++) {
                float sp = 0.25F + r.nextFloat() * 0.35F, ph = r.nextFloat();
                float u = (t * sp + ph) % 1.0F;
                float a = (float) Math.sin(Math.PI * u);
                double ang = r.nextFloat() * Math.PI * 2;
                float rad = 0.15F + r.nextFloat() * 0.75F;
                float x = palm.x + (float) Math.cos(ang) * rad + (float) Math.sin(t + i) * 0.05F;
                float z = palm.z + (float) Math.sin(ang) * rad;
                float y = palm.y + 0.1F + u * 2.2F;
                Show.quad(e, v, x, y, z, 0.035F + 0.02F * r.nextFloat(), 0, Show.alpha(Fx.lerp(accent, -1, 0.5F), a));
            }
        });
    }
}
