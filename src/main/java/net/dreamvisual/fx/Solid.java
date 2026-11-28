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

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.util.ArrayList;
import java.util.List;
import net.dreamvisual.fx.impact.ImpactDraw;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Small lit meshes for the kill effects: gems, spheres, coins, cubes, rings, stars and hearts made of real triangles,
 * each face shaded by a fixed sun (diffuse plus a specular highlight toward the camera), so they read as solid objects
 * from every side. Positions are camera-relative, like everything else in {@link Show}.
 */
final class Solid {
    private static final Vector3f SUN = new Vector3f(0.45F, 0.85F, 0.3F).normalize();
    private final List<float[]> tris = new ArrayList<>();
    private final List<Integer> colours = new ArrayList<>();

    /** A face's base colour and how it takes light: gloss raises the highlight, glass keeps the rim bright. */
    record Look(int colour, float gloss, float glass) {
        static Look matte(int c) {
            return new Look(c, 0.15F, 0.0F);
        }

        static Look shiny(int c) {
            return new Look(c, 0.8F, 0.0F);
        }

        static Look glassy(int c) {
            return new Look(c, 1.0F, 1.0F);
        }
    }

    boolean isEmpty() {
        return this.tris.isEmpty();
    }

    /** One triangle, lit by its normal; centre is a point inside the solid so the normal can face outward. */
    /** Where the light comes from; the sun overhead unless a scene sets its own. */
    Vector3f light = SUN;
    /** For a scene seen from outside (a menu): the direction towards the viewer, instead of the origin. */
    Vector3f eye;
    /** The darkest a face away from the light gets. */
    float ambient = 0.38F;

    void tri(Vector3f a, Vector3f b, Vector3f c, Vector3f centre, Look look) {
        Vector3f n = new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a));
        if (n.lengthSquared() < 1.0E-12F) return;
        n.normalize();
        Vector3f mid = new Vector3f(a).add(b).add(c).div(3.0F);
        if (n.dot(new Vector3f(mid).sub(centre)) < 0.0F) n.negate();
        Vector3f toEye = this.eye != null ? new Vector3f(this.eye) : new Vector3f(mid).negate();
        float dist = toEye.length();
        if (dist > 1.0E-5F) toEye.div(dist);
        float diffuse = Math.max(0.0F, n.dot(this.light));
        float facing = Math.abs(n.dot(toEye));
        Vector3f half = new Vector3f(this.light).add(toEye).normalize();
        float spec = (float) Math.pow(Math.max(0.0F, n.dot(half)), 6.0 + 40.0 * look.gloss()) * look.gloss();
        float shade = this.ambient + (1.1F - this.ambient) * diffuse;
        int base = look.colour();
        int r = Math.min(255, Math.round((base >> 16 & 255) * shade + 255 * spec));
        int g = Math.min(255, Math.round((base >> 8 & 255) * shade + 255 * spec));
        int bl = Math.min(255, Math.round((base & 255) * shade + 255 * spec));
        float alpha = (base >>> 24) / 255.0F;
        if (look.glass() > 0.0F) {
            // glass: clear where it faces you, bright at the rim (a cheap Fresnel)
            float rim = 1.0F - facing;
            alpha *= Math.min(1.0F, 0.18F + 0.9F * rim * rim + spec);
        }
        int argb = Math.round(Math.max(0.0F, Math.min(1.0F, alpha)) * 255.0F) << 24 | r << 16 | g << 8 | bl;
        this.tris.add(new float[] {a.x, a.y, a.z, b.x, b.y, b.z, c.x, c.y, c.z});
        this.colours.add(argb);
    }

    private void quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, Vector3f centre, Look look) {
        this.tri(a, b, c, centre, look);
        this.tri(a, c, d, centre, look);
    }

    private static Vector3f at(Vector3f centre, Quaternionf rot, float x, float y, float z) {
        return rot.transform(new Vector3f(x, y, z)).add(centre);
    }

    /** A six-sided bipyramid crystal, long along its local y. */
    void gem(Vector3f c, float w, float h, Quaternionf rot, Look look) {
        Vector3f top = at(c, rot, 0, h, 0), bottom = at(c, rot, 0, -h * 0.75F, 0);
        for (int i = 0; i < 6; i++) {
            float a0 = i * (float) Math.PI / 3.0F, a1 = (i + 1) * (float) Math.PI / 3.0F;
            Vector3f e0 = at(c, rot, (float) Math.cos(a0) * w, h * 0.1F, (float) Math.sin(a0) * w);
            Vector3f e1 = at(c, rot, (float) Math.cos(a1) * w, h * 0.1F, (float) Math.sin(a1) * w);
            this.tri(top, e0, e1, c, look);
            this.tri(bottom, e1, e0, c, look);
        }
    }

    /** A sphere; lat x lon facets. */
    void sphere(Vector3f c, float r, int lat, int lon, Quaternionf rot, Look look) {
        for (int i = 0; i < lat; i++) {
            float t0 = (float) Math.PI * i / lat - (float) Math.PI / 2,
                    t1 = (float) Math.PI * (i + 1) / lat - (float) Math.PI / 2;
            for (int j = 0; j < lon; j++) {
                float p0 = (float) Math.PI * 2 * j / lon, p1 = (float) Math.PI * 2 * (j + 1) / lon;
                Vector3f a = at(c, rot, cos(t0) * cos(p0) * r, sin(t0) * r, cos(t0) * sin(p0) * r);
                Vector3f b = at(c, rot, cos(t0) * cos(p1) * r, sin(t0) * r, cos(t0) * sin(p1) * r);
                Vector3f d = at(c, rot, cos(t1) * cos(p1) * r, sin(t1) * r, cos(t1) * sin(p1) * r);
                Vector3f e = at(c, rot, cos(t1) * cos(p0) * r, sin(t1) * r, cos(t1) * sin(p0) * r);
                this.quad(a, b, d, e, c, look);
            }
        }
    }

    /** A flat cylinder (a coin), its faces along local y. */
    void coin(Vector3f c, float r, float thick, Quaternionf rot, Look face, Look edge) {
        int n = 14;
        Vector3f up = at(c, rot, 0, thick, 0), down = at(c, rot, 0, -thick, 0);
        for (int i = 0; i < n; i++) {
            float a0 = (float) Math.PI * 2 * i / n, a1 = (float) Math.PI * 2 * (i + 1) / n;
            Vector3f t0 = at(c, rot, cos(a0) * r, thick, sin(a0) * r), t1 = at(c, rot, cos(a1) * r, thick, sin(a1) * r);
            Vector3f b0 = at(c, rot, cos(a0) * r, -thick, sin(a0) * r),
                    b1 = at(c, rot, cos(a1) * r, -thick, sin(a1) * r);
            this.tri(up, t0, t1, c, face);
            this.tri(down, b1, b0, c, face);
            this.quad(t0, t1, b1, b0, c, edge);
        }
    }

    /** A box with half sizes hx, hy, hz. */
    void box(Vector3f c, float hx, float hy, float hz, Quaternionf rot, Look look) {
        Vector3f[] p = new Vector3f[8];
        for (int i = 0; i < 8; i++) {
            p[i] = at(c, rot, (i & 1) == 0 ? -hx : hx, (i & 2) == 0 ? -hy : hy, (i & 4) == 0 ? -hz : hz);
        }
        this.quad(p[0], p[1], p[3], p[2], c, look);
        this.quad(p[4], p[5], p[7], p[6], c, look);
        this.quad(p[0], p[1], p[5], p[4], c, look);
        this.quad(p[2], p[3], p[7], p[6], c, look);
        this.quad(p[0], p[2], p[6], p[4], c, look);
        this.quad(p[1], p[3], p[7], p[5], c, look);
    }

    /** A torus lying in the local xz plane: big radius R, tube radius r. */
    void torus(Vector3f c, float big, float r, Quaternionf rot, Look look) {
        int n = 28, m = 8;
        for (int i = 0; i < n; i++) {
            float a0 = (float) Math.PI * 2 * i / n, a1 = (float) Math.PI * 2 * (i + 1) / n;
            Vector3f k0 = at(c, rot, cos(a0) * big, 0, sin(a0) * big), k1 = at(c, rot, cos(a1) * big, 0, sin(a1) * big);
            for (int j = 0; j < m; j++) {
                float b0 = (float) Math.PI * 2 * j / m, b1 = (float) Math.PI * 2 * (j + 1) / m;
                Vector3f p = ring(c, rot, a0, b0, big, r), q = ring(c, rot, a1, b0, big, r);
                Vector3f s = ring(c, rot, a1, b1, big, r), u = ring(c, rot, a0, b1, big, r);
                Vector3f mid = new Vector3f(k0).add(k1).mul(0.5F);
                this.quad(p, q, s, u, mid, look);
            }
        }
    }

    private static Vector3f ring(Vector3f c, Quaternionf rot, float a, float b, float big, float r) {
        float rr = big + cos(b) * r;
        return at(c, rot, cos(a) * rr, sin(b) * r, sin(a) * rr);
    }

    /** A five-pointed star with depth: points in the local xy plane, bulging along z. */
    void star(Vector3f c, float r, float depth, Quaternionf rot, Look look) {
        Vector3f front = at(c, rot, 0, 0, depth), back = at(c, rot, 0, 0, -depth);
        for (int i = 0; i < 10; i++) {
            float a0 = (float) Math.PI * 2 * i / 10 + (float) Math.PI / 2,
                    a1 = (float) Math.PI * 2 * (i + 1) / 10 + (float) Math.PI / 2;
            float r0 = i % 2 == 0 ? r : r * 0.45F, r1 = i % 2 == 0 ? r * 0.45F : r;
            Vector3f p = at(c, rot, cos(a0) * r0, sin(a0) * r0, 0), q = at(c, rot, cos(a1) * r1, sin(a1) * r1, 0);
            this.tri(front, p, q, c, look);
            this.tri(back, q, p, c, look);
        }
    }

    /** A puffy heart: two lobes and a point, with depth along local z. */
    void heart(Vector3f c, float r, float depth, Quaternionf rot, Look look) {
        int n = 24;
        Vector3f front = at(c, rot, 0, 0, depth), back = at(c, rot, 0, 0, -depth);
        Vector3f prev = null, first = null;
        for (int i = 0; i <= n; i++) {
            float t = (float) Math.PI * 2 * i / n;
            // the classic heart curve, scaled to about [-1, 1]
            float hx = 16 * (float) Math.pow(sin(t), 3) / 17.0F;
            float hy = (13 * cos(t) - 5 * cos(2 * t) - 2 * cos(3 * t) - cos(4 * t)) / 17.0F + 0.1F;
            Vector3f p = at(c, rot, hx * r, hy * r, 0);
            if (prev != null) {
                this.tri(front, prev, p, c, look);
                this.tri(back, p, prev, c, look);
            } else first = p;
            prev = p;
        }
    }

    /** A feather: a thin curved vane in the local xy plane, bent along x. */
    void feather(Vector3f c, float len, float width, Quaternionf rot, Look look) {
        int n = 6;
        Vector3f centre = at(c, rot, 0, 0, -width);
        for (int i = 0; i < n; i++) {
            float y0 = -len + 2 * len * i / n, y1 = -len + 2 * len * (i + 1) / n;
            float w0 = width * sin((float) Math.PI * i / n), w1 = width * sin((float) Math.PI * (i + 1) / n);
            float b0 = 0.25F * width * (y0 / len) * (y0 / len), b1 = 0.25F * width * (y1 / len) * (y1 / len);
            Vector3f s0 = at(c, rot, 0, y0, b0), s1 = at(c, rot, 0, y1, b1);
            this.quad(at(c, rot, -w0, y0, b0 + w0 * 0.3F), s0, s1, at(c, rot, -w1, y1, b1 + w1 * 0.3F), centre, look);
            this.quad(s0, at(c, rot, w0, y0, b0 + w0 * 0.3F), at(c, rot, w1, y1, b1 + w1 * 0.3F), s1, centre, look);
        }
    }

    /** Draws everything gathered: opaque faces write depth so the solid hides its own back. */
    void draw(Show.View v, boolean opaque) {
        if (this.tris.isEmpty()) return;
        BufferBuilder b = Tesselator.getInstance().begin(Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < this.tris.size(); i++) {
            float[] t = this.tris.get(i);
            int c = this.colours.get(i);
            b.addVertex(v.pose(), t[0], t[1], t[2]).setColor(c);
            b.addVertex(v.pose(), t[3], t[4], t[5]).setColor(c);
            b.addVertex(v.pose(), t[6], t[7], t[8]).setColor(c);
        }
        ImpactDraw.draw(ImpactDraw.type(Mode.TRIANGLES, true, opaque, false), b);
    }

    /** A soft round shadow on the ground under a floating object (darker and smaller the lower it is). */
    static void shadow(Show.View v, float x, float ground, float z, float r, float height, float a) {
        float lift = Math.max(0.0F, height);
        float k = a / (1.0F + lift * 0.9F);
        if (k <= 0.01F) return;
        Show.flat(
                v,
                Fx.Tex.GLOW.id,
                x,
                ground + 0.02F,
                z,
                r * (1.0F + lift * 0.35F),
                0.0F,
                Show.alpha(0xFF000000, Math.min(1.0F, k)),
                1.0F,
                0.0F);
    }

    private static float sin(float v) {
        return (float) Math.sin(v);
    }

    private static float cos(float v) {
        return (float) Math.cos(v);
    }
}
