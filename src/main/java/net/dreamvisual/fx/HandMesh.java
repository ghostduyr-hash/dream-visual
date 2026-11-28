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
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A realistic open hand for the title screen: one smooth skin surface (palm pads, knuckles, jointed fingers, thumb,
 * wrist and forearm blended into each other), built once from a distance field and lit per vertex like skin: warm
 * light from above, a cool fill from below, a rim of light at the edges, a soft sheen, reddish shadows where light
 * passes under the skin, and the creases of the palm.
 */
final class HandMesh {
    /** Hand space: x across the palm (thumb at +x), y out of the palm, z towards the fingertips. */
    private record Cone(float ax, float ay, float az, float bx, float by, float bz, float ra, float rb, int part) {}

    private static final List<Cone> FINGERS = new ArrayList<>();
    private static final List<Cone> ARM = new ArrayList<>();
    private static volatile float[] pos, nor, tone;
    private static volatile int[] tris;
    private static boolean started;

    private HandMesh() {}

    static boolean ready() {
        if (!started) {
            started = true;
            Thread t = new Thread(HandMesh::build, "dream hand mesh");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            t.start();
        }
        return tris != null;
    }

    // ---------------------------------------------------------------- shape

    private static void bones() {
        // forearm and wrist: wider than thick
        ARM.add(new Cone(0, -0.05F, -0.02F, 0, -1.25F, -2.3F, 0.235F, 0.32F, 0));
        ARM.add(new Cone(0, -1.25F, -2.3F, 0, -2.05F, -3.75F, 0.32F, 0.34F, 0));
        // four fingers: knuckle, then three bones each bending up a little more (an open, relaxed hand)
        float[][] f = {
            {0.30F, 0.97F, 7, 0.43F, 0.27F, 0.21F, 0.097F, 12, 20, 16},
            {0.10F, 1.02F, 1, 0.48F, 0.31F, 0.23F, 0.101F, 10, 22, 16},
            {-0.10F, 0.99F, -5, 0.45F, 0.29F, 0.21F, 0.097F, 12, 24, 18},
            {-0.29F, 0.91F, -12, 0.34F, 0.22F, 0.18F, 0.083F, 14, 26, 18}
        };
        for (float[] g : f) {
            float x = g[0], y = 0.0F, z = g[1];
            float yaw = (float) Math.toRadians(g[2]), pitch = 0;
            float r = g[6];
            for (int i = 0; i < 3; i++) {
                pitch += (float) Math.toRadians(g[7 + i]);
                float len = g[3 + i];
                float nx = x + (float) (Math.sin(yaw) * Math.cos(pitch)) * len,
                        ny = y + (float) Math.sin(pitch) * len,
                        nz = z + (float) (Math.cos(yaw) * Math.cos(pitch)) * len;
                float r0 = r * (1.0F - 0.11F * i), r1 = r * (1.0F - 0.11F * (i + 1)) * (i == 2 ? 0.92F : 1.0F);
                FINGERS.add(new Cone(x, y, z, nx, ny, nz, r0, r1, 1 + i));
                x = nx;
                y = ny;
                z = nz;
            }
        }
        // the thumb: out to the side and up
        float x = 0.3F, y = -0.02F, z = 0.16F;
        float[][] b = {{55, 10, 0.44F, 0.135F, 0.12F}, {40, 26, 0.33F, 0.118F, 0.105F}, {28, 38, 0.27F, 0.103F, 0.09F}};
        for (int i = 0; i < 3; i++) {
            double yaw = Math.toRadians(b[i][0]), pitch = Math.toRadians(b[i][1]);
            float nx = x + (float) (Math.sin(yaw) * Math.cos(pitch)) * b[i][2],
                    ny = y + (float) Math.sin(pitch) * b[i][2],
                    nz = z + (float) (Math.cos(yaw) * Math.cos(pitch)) * b[i][2];
            FINGERS.add(new Cone(x, y, z, nx, ny, nz, b[i][3], b[i][4], 1 + i));
            x = nx;
            y = ny;
            z = nz;
        }
        int n = FINGERS.size();
        DIR = new float[n][3];
        PAL = new float[n][3];
        LEN = new float[n];
        for (int i = 0; i < n; i++) {
            Cone c = FINGERS.get(i);
            float dx = c.bx() - c.ax(), dy = c.by() - c.ay(), dz = c.bz() - c.az();
            float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            LEN[i] = l;
            DIR[i] = new float[] {dx / l, dy / l, dz / l};
            // the side that faces the palm: "up" for the fingers, in towards the fingers for the thumb
            float ux = i >= n - 3 ? -0.55F : 0.0F, uy = i >= n - 3 ? 0.83F : 1.0F, uz = 0.0F;
            float k = ux * DIR[i][0] + uy * DIR[i][1] + uz * DIR[i][2];
            float px = ux - DIR[i][0] * k, py = uy - DIR[i][1] * k, pz = uz - DIR[i][2] * k;
            float pl = (float) Math.sqrt(px * px + py * py + pz * pz);
            PAL[i] = new float[] {px / pl, py / pl, pz / pl};
        }
    }

    private static float[][] DIR, PAL;
    private static float[] LEN;
    /** The forearm's axis near the wrist, and its palm side. */
    private static final float[] ARM_DIR = {0.0F, -0.466F, -0.885F}, ARM_UP = {0.0F, 0.885F, -0.466F};

    private static float bell(float v, float w) {
        float q = v / w;
        return (float) Math.exp(-q * q);
    }

    /** Along the forearm from the wrist (s), across it (u, + towards the thumb) and how much this spot faces the palm side. */
    private static float[] wrist(float x, float y, float z) {
        float px = x, py = y + 0.05F, pz = z + 0.02F;
        float sAlong = px * ARM_DIR[0] + py * ARM_DIR[1] + pz * ARM_DIR[2];
        float rx = px - ARM_DIR[0] * sAlong, ry = py - ARM_DIR[1] * sAlong, rz = pz - ARM_DIR[2] * sAlong;
        float rl = (float) Math.sqrt(rx * rx + ry * ry + rz * rz) + 1e-6F;
        float up = (rx * ARM_UP[0] + ry * ARM_UP[1] + rz * ARM_UP[2]) / rl;
        return new float[] {sAlong, x, up};
    }

    /**
     * The fine relief of the skin, as a change to the distance: positive cuts a groove in, negative raises a ridge.
     * Joint creases on the palm side of the fingers, the lines of the palm, the wrist creases, the tendons and veins of
     * the inner wrist.
     */
    private static float relief(float x, float y, float z) {
        float r = 0.0F;
        // creases across each finger joint, on its palm side only
        for (int i = 0; i < FINGERS.size(); i++) {
            Cone c = FINGERS.get(i);
            float ax = x - c.ax(), ay = y - c.ay(), az = z - c.az();
            float sAlong = ax * DIR[i][0] + ay * DIR[i][1] + az * DIR[i][2];
            if (Math.abs(sAlong) > 0.05F) continue;
            float rx = ax - DIR[i][0] * sAlong, ry = ay - DIR[i][1] * sAlong, rz = az - DIR[i][2] * sAlong;
            float rl = (float) Math.sqrt(rx * rx + ry * ry + rz * rz) + 1e-6F;
            if (rl > c.ra() * 1.7F) continue;
            float palmSide = Math.max(0.0F, (rx * PAL[i][0] + ry * PAL[i][1] + rz * PAL[i][2]) / rl);
            float depth = c.part() == 1 ? 0.009F : 0.013F;
            r += depth * bell(sAlong, 0.011F) * palmSide;
        }
        // the lines of the palm
        float top = 0.07F + 0.11F * Math.min(1.0F, (x / 0.38F) * (x / 0.38F));
        if (z > 0.0F && z < 1.0F && y > top && Math.abs(x) < 0.34F)
            r += 0.01F * palmLines(x, z) * Math.min(1.0F, (y - top) / 0.03F);
        // the wrist: two creases across, two tendons and a vein along, all on the inner side
        float[] w = wrist(x, y, z);
        float inner = Math.max(0.0F, w[2]);
        if (inner > 0.0F && w[0] > -0.1F && w[0] < 1.3F) {
            r += 0.007F * (bell(w[0] - 0.07F, 0.015F) + 0.8F * bell(w[0] - 0.15F, 0.015F)) * inner * inner;
            float tendon = (bell(w[1] - 0.045F, 0.022F) + bell(w[1] + 0.03F, 0.02F)) * bell(w[0] - 0.45F, 0.35F);
            r -= 0.011F * tendon * inner * inner;
            float veinX = 0.11F + 0.025F * (float) Math.sin(w[0] * 7.0F);
            r -= 0.006F * bell(w[1] - veinX, 0.013F) * bell(w[0] - 0.6F, 0.45F) * inner;
        }
        return r;
    }

    private static float palmLines(float x, float z) {
        float life = Math.abs((float) Math.hypot(x - 0.32F, z - 0.15F) - 0.36F);
        float head = x < 0.3F ? Math.abs(z - (0.52F + 0.12F * x)) : 9;
        float heart = x < 0.15F ? Math.abs(z - (0.74F - 0.1F * x + 0.12F * x * x)) : 9;
        float d = Math.min(life, Math.min(head, heart));
        return bell(d, 0.012F);
    }

    private static float cone(Cone c, float px, float py, float pz) {
        float bax = c.bx() - c.ax(), bay = c.by() - c.ay(), baz = c.bz() - c.az();
        float pax = px - c.ax(), pay = py - c.ay(), paz = pz - c.az();
        float h = (pax * bax + pay * bay + paz * baz) / (bax * bax + bay * bay + baz * baz);
        h = Math.max(0.0F, Math.min(1.0F, h));
        float dx = pax - bax * h, dy = pay - bay * h, dz = paz - baz * h;
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz) - (c.ra() + (c.rb() - c.ra()) * h);
    }

    private static float smin(float a, float b, float k) {
        float h = Math.max(k - Math.abs(a - b), 0.0F) / k;
        return Math.min(a, b) - h * h * k * 0.25F;
    }

    private static float sphere(float px, float py, float pz, float x, float y, float z, float r) {
        float dx = px - x, dy = py - y, dz = pz - z;
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz) - r;
    }

    /** Signed distance to the skin: negative inside. */
    static float sdf(float x, float y, float z) {
        // the palm: a rounded slab, cupped (its sides curl up), thinner towards the fingers
        float cx = Math.max(-1, Math.min(1, x / 0.38F));
        float py = y - 0.11F * cx * cx + 0.03F;
        float qx = Math.abs(x) - 0.27F,
                qy = Math.abs(py) - (0.05F - 0.015F * Math.max(0, z - 0.5F)),
                qz = Math.abs(z - 0.5F) - 0.39F;
        float ox = Math.max(qx, 0), oy = Math.max(qy, 0), oz = Math.max(qz, 0);
        float palm =
                (float) Math.sqrt(ox * ox + oy * oy + oz * oz) + Math.min(Math.max(qx, Math.max(qy, qz)), 0) - 0.115F;
        // the pads: the heel of the thumb, the outer heel, and the row under the fingers
        palm = smin(palm, sphere(x * 1.0F, y, z * 0.85F, 0.24F, 0.0F, 0.2F, 0.17F), 0.12F);
        palm = smin(palm, sphere(x, y * 1.2F, z, -0.24F, 0.0F, 0.3F, 0.14F), 0.12F);
        for (int i = 0; i < 4; i++) palm = smin(palm, sphere(x, y, z, 0.3F - 0.2F * i, 0.03F, 0.9F, 0.1F), 0.08F);
        // the forearm, oval in section
        float arm = Float.MAX_VALUE;
        for (Cone c : ARM) arm = Math.min(arm, cone(c, x / 1.22F, y, z));
        // the flexor muscles swell the inner forearm below the elbow
        arm = smin(arm, sphere(x / 1.3F, y, z, 0.0F, -0.66F, -1.5F, 0.27F), 0.3F);
        float d = smin(palm, arm, 0.22F);
        // fingers join the palm softly but stay apart from each other; each bone has a soft pad on its palm side
        float fing = Float.MAX_VALUE;
        for (int i = 0; i < FINGERS.size(); i++) {
            Cone c = FINGERS.get(i);
            float dc = cone(c, x, y, z);
            if (dc < 0.12F) {
                float at = c.part() == 3 ? 0.56F : 0.5F, rr = (c.ra() + c.rb()) * 0.5F;
                float mx = c.ax() + DIR[i][0] * LEN[i] * at + PAL[i][0] * rr * 0.36F,
                        my = c.ay() + DIR[i][1] * LEN[i] * at + PAL[i][1] * rr * 0.36F,
                        mz = c.az() + DIR[i][2] * LEN[i] * at + PAL[i][2] * rr * 0.36F;
                dc = smin(dc, sphere(x, y, z, mx, my, mz, rr * 0.78F), 0.035F);
            }
            fing = Math.min(fing, dc);
        }
        d = smin(d, fing, 0.07F);
        return d < 0.06F ? d + relief(x, y, z) : d;
    }

    // ---------------------------------------------------------------- surface

    /** Naive surface nets over the distance field: one vertex per surface cell, quads across sign changes. */
    private static void build() {
        try {
            bones();
            float cell = 0.017F;
            float x0 = -0.6F, y0 = -2.45F, z0 = -3.9F;
            int nx = (int) ((1.0F - x0) / cell), ny = (int) ((0.95F - y0) / cell), nz = (int) ((2.15F - z0) / cell);
            float[] f = new float[nx * ny * nz];
            for (int k = 0; k < nz; k++)
                for (int j = 0; j < ny; j++)
                    for (int i = 0; i < nx; i++)
                        f[(k * ny + j) * nx + i] = sdf(x0 + i * cell, y0 + j * cell, z0 + k * cell);
            int[] idx = new int[nx * ny * nz];
            java.util.Arrays.fill(idx, -1);
            float[] p = new float[3 * 200000];
            int nv = 0;
            int[][] corner = {{0, 0, 0}, {1, 0, 0}, {0, 1, 0}, {1, 1, 0}, {0, 0, 1}, {1, 0, 1}, {0, 1, 1}, {1, 1, 1}};
            int[][] edges = {
                {0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}
            };
            float[] v = new float[8];
            for (int k = 0; k < nz - 1; k++)
                for (int j = 0; j < ny - 1; j++)
                    for (int i = 0; i < nx - 1; i++) {
                        int mask = 0;
                        for (int c = 0; c < 8; c++) {
                            v[c] = f[((k + corner[c][2]) * ny + j + corner[c][1]) * nx + i + corner[c][0]];
                            if (v[c] < 0) mask |= 1 << c;
                        }
                        if (mask == 0 || mask == 255) continue;
                        float sx = 0, sy = 0, sz = 0;
                        int n = 0;
                        for (int[] e : edges) {
                            float a = v[e[0]], b = v[e[1]];
                            if ((a < 0) == (b < 0)) continue;
                            float t = a / (a - b);
                            sx += corner[e[0]][0] + (corner[e[1]][0] - corner[e[0]][0]) * t;
                            sy += corner[e[0]][1] + (corner[e[1]][1] - corner[e[0]][1]) * t;
                            sz += corner[e[0]][2] + (corner[e[1]][2] - corner[e[0]][2]) * t;
                            n++;
                        }
                        if (nv * 3 + 3 > p.length) p = java.util.Arrays.copyOf(p, p.length * 2);
                        p[nv * 3] = x0 + (i + sx / n) * cell;
                        p[nv * 3 + 1] = y0 + (j + sy / n) * cell;
                        p[nv * 3 + 2] = z0 + (k + sz / n) * cell;
                        idx[(k * ny + j) * nx + i] = nv++;
                    }
            int[] t = new int[6 * 200000];
            int nt = 0;
            for (int k = 1; k < nz - 1; k++)
                for (int j = 1; j < ny - 1; j++)
                    for (int i = 1; i < nx - 1; i++) {
                        boolean in = f[(k * ny + j) * nx + i] < 0;
                        // an edge along each axis from this grid point, and the four cells round it
                        for (int axis = 0; axis < 3; axis++) {
                            int i2 = i + (axis == 0 ? 1 : 0),
                                    j2 = j + (axis == 1 ? 1 : 0),
                                    k2 = k + (axis == 2 ? 1 : 0);
                            if (i2 >= nx || j2 >= ny || k2 >= nz) continue;
                            boolean in2 = f[(k2 * ny + j2) * nx + i2] < 0;
                            if (in == in2) continue;
                            int a, b, c, d;
                            if (axis == 0) {
                                a = idx[((k - 1) * ny + j - 1) * nx + i];
                                b = idx[((k - 1) * ny + j) * nx + i];
                                c = idx[(k * ny + j) * nx + i];
                                d = idx[(k * ny + j - 1) * nx + i];
                            } else if (axis == 1) {
                                a = idx[((k - 1) * ny + j) * nx + i - 1];
                                b = idx[(k * ny + j) * nx + i - 1];
                                c = idx[(k * ny + j) * nx + i];
                                d = idx[((k - 1) * ny + j) * nx + i];
                            } else {
                                a = idx[(k * ny + j - 1) * nx + i - 1];
                                b = idx[(k * ny + j - 1) * nx + i];
                                c = idx[(k * ny + j) * nx + i];
                                d = idx[(k * ny + j) * nx + i - 1];
                            }
                            if (a < 0 || b < 0 || c < 0 || d < 0) continue;
                            if (nt + 6 > t.length) t = java.util.Arrays.copyOf(t, t.length * 2);
                            if (in) {
                                t[nt++] = a;
                                t[nt++] = b;
                                t[nt++] = c;
                                t[nt++] = a;
                                t[nt++] = c;
                                t[nt++] = d;
                            } else {
                                t[nt++] = a;
                                t[nt++] = c;
                                t[nt++] = b;
                                t[nt++] = a;
                                t[nt++] = d;
                                t[nt++] = c;
                            }
                        }
                    }
            // smooth normals from the field, and how each spot of skin is coloured
            float[] no = new float[nv * 3], tn = new float[nv * 4];
            float e = 0.006F;
            for (int q = 0; q < nv; q++) {
                float x = p[q * 3], y = p[q * 3 + 1], z = p[q * 3 + 2];
                float gx = sdf(x + e, y, z) - sdf(x - e, y, z),
                        gy = sdf(x, y + e, z) - sdf(x, y - e, z),
                        gz = sdf(x, y, z + e) - sdf(x, y, z - e);
                float l = (float) Math.sqrt(gx * gx + gy * gy + gz * gz) + 1e-9F;
                no[q * 3] = gx / l;
                no[q * 3 + 1] = gy / l;
                no[q * 3 + 2] = gz / l;
                tn[q * 4] = redness(x, y, z);
                tn[q * 4 + 1] = Math.min(1.0F, Math.max(0.0F, relief(x, y, z)) / 0.009F);
                tn[q * 4 + 2] = nail(x, y, z);
                tn[q * 4 + 3] = vein(x, y, z);
            }
            pos = java.util.Arrays.copyOf(p, nv * 3);
            nor = no;
            tone = tn;
            tris = java.util.Arrays.copyOf(t, nt);
        } catch (Throwable ex) {
            System.err.println("[DreamVisual] hand mesh: " + ex);
        }
    }

    /** Fingertips, knuckles and the palm's pads are pinker than the rest. */
    private static float redness(float x, float y, float z) {
        float tips = 0;
        for (Cone c : FINGERS)
            if (c.part() == 3) {
                float d = sphere(x, y, z, c.bx(), c.by(), c.bz(), 0.0F);
                tips = Math.max(tips, 1.0F - Math.min(1.0F, d / 0.16F));
            }
        float pads = y > 0.0F && z > 0.0F && z < 1.0F ? 0.35F : 0.0F;
        return Math.min(1.0F, tips * 0.8F + pads);
    }

    /** Fingernails: the back of each fingertip. */
    private static float nail(float x, float y, float z) {
        float best = 0.0F;
        for (int i = 0; i < FINGERS.size(); i++) {
            Cone c = FINGERS.get(i);
            if (c.part() != 3) continue;
            float ax = x - c.ax(), ay = y - c.ay(), az = z - c.az();
            float sAlong = (ax * DIR[i][0] + ay * DIR[i][1] + az * DIR[i][2]) / LEN[i];
            if (sAlong < 0.3F || sAlong > 1.15F) continue;
            float rx = ax - DIR[i][0] * sAlong * LEN[i],
                    ry = ay - DIR[i][1] * sAlong * LEN[i],
                    rz = az - DIR[i][2] * sAlong * LEN[i];
            float rl = (float) Math.sqrt(rx * rx + ry * ry + rz * rz) + 1e-6F;
            if (rl > c.rb() * 1.6F) continue;
            float back = -(rx * PAL[i][0] + ry * PAL[i][1] + rz * PAL[i][2]) / rl;
            best = Math.max(
                    best,
                    Math.max(0.0F, Math.min(1.0F, (back - 0.35F) / 0.3F)) * Math.min(1.0F, (sAlong - 0.3F) / 0.12F));
        }
        return best;
    }

    /** Veins showing bluish under the thin skin of the inner wrist. */
    private static float vein(float x, float y, float z) {
        float[] w = wrist(x, y, z);
        if (w[2] <= 0.0F || w[0] < 0.0F || w[0] > 1.3F) return 0.0F;
        float veinX = 0.11F + 0.025F * (float) Math.sin(w[0] * 7.0F);
        return bell(w[1] - veinX, 0.02F) * bell(w[0] - 0.6F, 0.45F) * w[2];
    }

    /** The lines of the palm: life, head and heart lines, a little darker where they run. */
    private static float crease(float x, float y, float z, float ny) {
        if (ny < 0.5F || z < 0.0F || z > 1.0F || y < -0.1F) return 0.0F;
        float life = Math.abs((float) Math.hypot(x - 0.32F, z - 0.15F) - 0.36F);
        float head = Math.abs(z - (0.52F + 0.12F * x));
        float heart = Math.abs(z - (0.74F - 0.1F * x + 0.12F * x * x));
        float d = Math.min(life, Math.min(x < 0.3F ? head : 9, x < 0.15F ? heart : 9));
        return Math.max(0.0F, 1.0F - d / 0.018F);
    }

    // ---------------------------------------------------------------- drawing

    /**
     * Draws the hand placed by {@code m}: lit by a point light at {@code light} in {@code lightColour}, seen from
     * {@code eye} (the direction towards the viewer).
     */
    static void draw(Show.View v, Matrix4f m, Vector3f light, int lightColour, Vector3f eye) {
        float[] p = pos, n = nor, tn = tone;
        int[] t = tris;
        if (t == null) return;
        int nv = p.length / 3;
        Matrix3f rot = m.normal(new Matrix3f());
        float lr = (lightColour >> 16 & 255) / 255.0F,
                lg = (lightColour >> 8 & 255) / 255.0F,
                lb = (lightColour & 255) / 255.0F;
        float[] wp = new float[nv * 3];
        int[] col = new int[nv];
        Vector3f q = new Vector3f(), nn = new Vector3f();
        Vector3f fill = new Vector3f(-0.7F, -0.6F, 0.4F).normalize();
        Vector3f key = new Vector3f(eye).mul(0.55F).add(-0.35F, 0.75F, 0.0F).normalize();
        for (int i = 0; i < nv; i++) {
            m.transformPosition(p[i * 3], p[i * 3 + 1], p[i * 3 + 2], q);
            rot.transform(n[i * 3], n[i * 3 + 1], n[i * 3 + 2], nn).normalize();
            wp[i * 3] = q.x;
            wp[i * 3 + 1] = q.y;
            wp[i * 3 + 2] = q.z;
            float dx = light.x - q.x, dy = light.y - q.y, dz = light.z - q.z;
            float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            float ndl = (nn.x * dx + nn.y * dy + nn.z * dz) / dist;
            float att = 1.9F / (1.0F + 0.6F * dist * dist);
            // light wraps round the soft edges of skin, and what passes under it comes out red
            float wrap = Math.max(0.0F, (ndl + 0.45F) / 1.45F);
            float sss = Math.max(0.0F, 0.45F - Math.abs(ndl)) * att * 0.55F;
            float ndf = Math.max(0.0F, nn.dot(fill));
            float ndv = Math.max(0.0F, nn.dot(eye));
            float rim = (float) Math.pow(1.0F - ndv, 4.0) * 0.16F;
            float nk = nn.dot(key);
            float keyL = Math.max(0.0F, (nk + 0.3F) / 1.3F) * 0.75F;
            // a soft sheen: half-vector between the light and the eye
            float hx = dx / dist + eye.x, hy = dy / dist + eye.y, hz = dz / dist + eye.z;
            float hl = (float) Math.sqrt(hx * hx + hy * hy + hz * hz);
            float spec = (float) Math.pow(Math.max(0.0F, (nn.x * hx + nn.y * hy + nn.z * hz) / hl), 28.0) * 0.22F * att;
            float red = tn[i * 4], cr = tn[i * 4 + 1], nl = tn[i * 4 + 2], vn = tn[i * 4 + 3];
            // a little unevenness, as no skin is one flat colour
            float mot = 1.0F
                    + 0.05F
                            * (float) (Math.sin(p[i * 3] * 37.0F + p[i * 3 + 2] * 23.0F)
                                    * Math.sin(p[i * 3 + 1] * 41.0F - p[i * 3 + 2] * 17.0F));
            // skin: warm beige, pinker where blood shows through, darker in the creases
            float ar = (0.9F - 0.12F * vn) * mot,
                    ag = (0.62F - 0.07F * red - 0.02F * vn) * mot,
                    ab = (0.49F - 0.06F * red + 0.1F * vn) * mot;
            // nails: paler, pinker and glossy
            ar += (0.95F - ar) * nl;
            ag += (0.8F - ag) * nl;
            ab += (0.76F - ab) * nl;
            spec *= 1.0F + 3.0F * nl;
            float dark = 1.0F - 0.3F * cr;
            float r = ar * dark * (wrap * att * lr + keyL * 1.0F + 0.06F + ndf * 0.1F * 0.6F)
                    + sss * 0.9F
                    + spec * lr
                    + rim * 0.6F;
            float g = ag * dark * (wrap * att * lg + keyL * 0.92F + 0.05F + ndf * 0.1F * 0.7F)
                    + sss * 0.25F
                    + spec * lg
                    + rim * 0.7F;
            float b = ab * dark * (wrap * att * lb + keyL * 0.82F + 0.05F + ndf * 0.1F * 1.0F)
                    + sss * 0.15F
                    + spec * lb
                    + rim * 0.95F;
            // a gentle filmic curve so highlights roll off instead of clipping
            col[i] = 0xFF000000 | tone(r) << 16 | tone(g) << 8 | tone(b);
        }
        BufferBuilder bb = Tesselator.getInstance().begin(Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < t.length; i++) {
            int k = t[i];
            bb.addVertex(v.pose(), wp[k * 3], wp[k * 3 + 1], wp[k * 3 + 2]).setColor(col[k]);
        }
        ImpactDraw.draw(ImpactDraw.type(Mode.TRIANGLES, true, true, false), bb);
    }

    private static int tone(float c) {
        float x = c * 1.15F;
        float y = x / (1.0F + x) * 1.55F;
        return Math.max(0, Math.min(255, Math.round((float) Math.pow(Math.min(1.0F, y), 0.92) * 255)));
    }
}
