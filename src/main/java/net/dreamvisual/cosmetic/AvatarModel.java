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
package net.dreamvisual.cosmetic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A Blockbench model (.bbmodel) for {@link Avatars}: its bones, cubes, first texture and animations, posed in model
 * pixels (16 to a block, y up, the front towards -Z as Blockbench draws it). Animations named like "idle" and "walk"
 * play by themselves; without them the arms, legs and head are moved by their names (head, body, left_arm ...).
 */
public final class AvatarModel {
    /** What drives a pose: time, walking, looking, crouching, swinging. */
    public record Drive(
            float seconds,
            float walkPos,
            float walkSpeed,
            float headYaw,
            float headPitch,
            boolean crouch,
            boolean air,
            float swing) {}

    static final class Bone {
        String name, uuid;
        float[] pivot = new float[3];
        float[] rot = new float[3];
        Bone parent;
        final List<Bone> children = new ArrayList<>();
        final List<Cube> cubes = new ArrayList<>();
        Role role = Role.NONE;
    }

    enum Role {
        NONE,
        HEAD,
        BODY,
        LEFT_ARM,
        RIGHT_ARM,
        LEFT_LEG,
        RIGHT_LEG
    }

    static final class Cube {
        float[] quads; // 8 floats per corner, 4 corners per quad: x y z u v nx ny nz, in the bone's space
        int count;
    }

    record Key(float time, float[] value, String interp) {}

    record Channel(Key[] keys) {}

    static final class Anim {
        String name;
        float length;
        boolean loop;
        final Map<Bone, Channel[]> bones = new HashMap<>(); // rotation, position, scale
    }

    final List<Bone> roots = new ArrayList<>();
    final List<Bone> all = new ArrayList<>();
    final List<Anim> anims = new ArrayList<>();
    byte[] texturePng;
    int quadCount;
    float[] bounds = {0, 0, 0, 0, 0, 0}; // min x y z, max x y z at rest
    private Anim idle, walk;

    // ------------------------------------------------------------------ reading

    public static AvatarModel parse(String json) {
        JsonObject o = JsonParser.parseString(json).getAsJsonObject();
        AvatarModel m = new AvatarModel();
        float tw = 16, th = 16;
        if (o.has("resolution")) {
            tw = o.getAsJsonObject("resolution").get("width").getAsFloat();
            th = o.getAsJsonObject("resolution").get("height").getAsFloat();
        }
        if (o.has("textures") && !o.getAsJsonArray("textures").isEmpty()) {
            JsonObject t = o.getAsJsonArray("textures").get(0).getAsJsonObject();
            String src = t.has("source") ? t.get("source").getAsString() : "";
            int comma = src.indexOf(',');
            if (src.startsWith("data:") && comma > 0)
                m.texturePng = Base64.getDecoder().decode(src.substring(comma + 1));
            if (t.has("uv_width")) tw = t.get("uv_width").getAsFloat();
            if (t.has("uv_height")) th = t.get("uv_height").getAsFloat();
        }

        // cubes by uuid
        Map<String, JsonObject> cubes = new HashMap<>();
        for (JsonElement e : o.getAsJsonArray("elements")) {
            JsonObject c = e.getAsJsonObject();
            String type = c.has("type") ? c.get("type").getAsString() : "cube";
            if (type.equals("cube") && c.has("from")) cubes.put(c.get("uuid").getAsString(), c);
        }
        // Blockbench 5 keeps the groups apart from the outliner
        Map<String, JsonObject> groups = new HashMap<>();
        if (o.has("groups"))
            for (JsonElement e : o.getAsJsonArray("groups"))
                groups.put(e.getAsJsonObject().get("uuid").getAsString(), e.getAsJsonObject());

        Bone loose = new Bone();
        loose.name = "root";
        loose.uuid = "";
        for (JsonElement e : o.getAsJsonArray("outliner")) {
            if (e.isJsonPrimitive()) {
                JsonObject c = cubes.get(e.getAsString());
                if (c != null) loose.cubes.add(cube(c, loose, tw, th));
            } else m.roots.add(m.bone(e.getAsJsonObject(), null, groups, cubes, tw, th));
        }
        if (!loose.cubes.isEmpty()) {
            m.roots.add(loose);
            m.all.add(loose);
        }
        for (Bone b : m.all)
            m.quadCount += b.cubes.stream().mapToInt(c -> c.count).sum();
        m.roles();

        if (o.has("animations")) {
            Map<String, Bone> byUuid = new HashMap<>();
            for (Bone b : m.all) byUuid.put(b.uuid, b);
            for (JsonElement e : o.getAsJsonArray("animations")) m.anims.add(m.anim(e.getAsJsonObject(), byUuid));
        }
        for (Anim a : m.anims) {
            String n = a.name.toLowerCase(Locale.ROOT);
            if (m.idle == null && n.contains("idle")) m.idle = a;
            if (m.walk == null && (n.contains("walk") || n.contains("run") || n.contains("move"))) m.walk = a;
        }
        m.measure();
        return m;
    }

    private Bone bone(
            JsonObject g,
            Bone parent,
            Map<String, JsonObject> groups,
            Map<String, JsonObject> cubes,
            float tw,
            float th) {
        JsonObject data = groups.getOrDefault(g.get("uuid").getAsString(), g);
        Bone b = new Bone();
        b.parent = parent;
        b.uuid = g.get("uuid").getAsString();
        b.name = data.has("name") ? data.get("name").getAsString() : "bone";
        b.pivot = vec(data, "origin");
        b.rot = vec(data, "rotation");
        this.all.add(b);
        if (g.has("children"))
            for (JsonElement e : g.getAsJsonArray("children")) {
                if (e.isJsonPrimitive()) {
                    JsonObject c = cubes.get(e.getAsString());
                    if (c != null) b.cubes.add(cube(c, b, tw, th));
                } else b.children.add(this.bone(e.getAsJsonObject(), b, groups, cubes, tw, th));
            }
        return b;
    }

    private static float[] vec(JsonObject o, String key) {
        if (!o.has(key) || !o.get(key).isJsonArray()) return new float[3];
        JsonArray a = o.getAsJsonArray(key);
        return new float[] {
            a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()
        };
    }

    private static final String[] FACES = {"north", "south", "east", "west", "up", "down"};

    /** A cube's six faces as quads, its own rotation already applied (about its origin). */
    private static Cube cube(JsonObject c, Bone b, float tw, float th) {
        float[] from = vec(c, "from"), to = vec(c, "to");
        float inf = c.has("inflate") ? c.get("inflate").getAsFloat() : 0.0F;
        float x1 = Math.min(from[0], to[0]) - inf,
                y1 = Math.min(from[1], to[1]) - inf,
                z1 = Math.min(from[2], to[2]) - inf;
        float x2 = Math.max(from[0], to[0]) + inf,
                y2 = Math.max(from[1], to[1]) + inf,
                z2 = Math.max(from[2], to[2]) + inf;
        float[] origin = vec(c, "origin"), rot = vec(c, "rotation");
        Matrix4f r = new Matrix4f()
                .translate(origin[0], origin[1], origin[2])
                .rotateZ((float) Math.toRadians(rot[2]))
                .rotateY((float) Math.toRadians(rot[1]))
                .rotateX((float) Math.toRadians(rot[0]))
                .translate(-origin[0], -origin[1], -origin[2]);
        JsonObject faces = c.has("faces") ? c.getAsJsonObject("faces") : new JsonObject();
        List<float[]> out = new ArrayList<>();
        for (String f : FACES) {
            if (!faces.has(f)) continue;
            JsonObject face = faces.getAsJsonObject(f);
            if (face.has("texture") && face.get("texture").isJsonNull()) continue; // a face left blank
            if (!face.has("uv")) continue;
            JsonArray uv = face.getAsJsonArray("uv");
            float u1 = uv.get(0).getAsFloat() / tw, v1 = uv.get(1).getAsFloat() / th;
            float u2 = uv.get(2).getAsFloat() / tw, v2 = uv.get(3).getAsFloat() / th;
            float[][] p = corners(f, x1, y1, z1, x2, y2, z2); // top-left, top-right, bottom-right, bottom-left
            float[][] t = {{u1, v1}, {u2, v1}, {u2, v2}, {u1, v2}};
            int turn = face.has("rotation") ? Math.floorMod(face.get("rotation").getAsInt() / 90, 4) : 0;
            float[] n = normal(f);
            Vector3f nn = r.transformDirection(new Vector3f(n[0], n[1], n[2]));
            float[] q = new float[32];
            for (int i = 0; i < 4; i++) {
                Vector3f v = r.transformPosition(new Vector3f(p[i][0], p[i][1], p[i][2]));
                float[] tt = t[Math.floorMod(i - turn, 4)];
                q[i * 8] = v.x;
                q[i * 8 + 1] = v.y;
                q[i * 8 + 2] = v.z;
                q[i * 8 + 3] = tt[0];
                q[i * 8 + 4] = tt[1];
                q[i * 8 + 5] = nn.x;
                q[i * 8 + 6] = nn.y;
                q[i * 8 + 7] = nn.z;
            }
            out.add(q);
        }
        Cube cube = new Cube();
        cube.count = out.size();
        cube.quads = new float[out.size() * 32];
        for (int i = 0; i < out.size(); i++) System.arraycopy(out.get(i), 0, cube.quads, i * 32, 32);
        return cube;
    }

    private static float[][] corners(String f, float x1, float y1, float z1, float x2, float y2, float z2) {
        return switch (f) {
            case "north" -> new float[][] {{x2, y2, z1}, {x1, y2, z1}, {x1, y1, z1}, {x2, y1, z1}};
            case "south" -> new float[][] {{x1, y2, z2}, {x2, y2, z2}, {x2, y1, z2}, {x1, y1, z2}};
            case "east" -> new float[][] {{x2, y2, z2}, {x2, y2, z1}, {x2, y1, z1}, {x2, y1, z2}};
            case "west" -> new float[][] {{x1, y2, z1}, {x1, y2, z2}, {x1, y1, z2}, {x1, y1, z1}};
            case "up" -> new float[][] {{x1, y2, z1}, {x2, y2, z1}, {x2, y2, z2}, {x1, y2, z2}};
            default -> new float[][] {{x1, y1, z2}, {x2, y1, z2}, {x2, y1, z1}, {x1, y1, z1}};
        };
    }

    private static float[] normal(String f) {
        return switch (f) {
            case "north" -> new float[] {0, 0, -1};
            case "south" -> new float[] {0, 0, 1};
            case "east" -> new float[] {1, 0, 0};
            case "west" -> new float[] {-1, 0, 0};
            case "up" -> new float[] {0, 1, 0};
            default -> new float[] {0, -1, 0};
        };
    }

    /** Which bone is the head, the body, an arm or a leg, by its name. */
    private void roles() {
        for (Bone b : this.all) {
            String n = b.name.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
            boolean left = n.contains("left") || n.endsWith("l") && n.length() <= 5;
            boolean right = n.contains("right") || n.endsWith("r") && n.length() <= 5 && !n.contains("ear");
            if (n.equals("head") || n.startsWith("head")) b.role = Role.HEAD;
            else if (n.equals("body") || n.equals("torso") || n.equals("chest")) b.role = Role.BODY;
            else if (n.contains("arm") || n.contains("hand"))
                b.role = left ? Role.LEFT_ARM : right ? Role.RIGHT_ARM : Role.NONE;
            else if (n.contains("leg") || n.contains("foot"))
                b.role = left ? Role.LEFT_LEG : right ? Role.RIGHT_LEG : Role.NONE;
        }
        // a lower part of a limb inside another limb bone keeps still: the outer one carries it
        for (Bone b : this.all)
            for (Bone p = b.parent; p != null; p = p.parent)
                if (p.role != Role.NONE && p.role == b.role) {
                    b.role = Role.NONE;
                    break;
                }
    }

    private Anim anim(JsonObject a, Map<String, Bone> byUuid) {
        Anim an = new Anim();
        an.name = a.has("name") ? a.get("name").getAsString() : "";
        an.length = a.has("length") ? a.get("length").getAsFloat() : 1.0F;
        an.loop = !a.has("loop") || a.get("loop").getAsString().equals("loop");
        if (!a.has("animators")) return an;
        for (Map.Entry<String, JsonElement> e : a.getAsJsonObject("animators").entrySet()) {
            Bone b = byUuid.get(e.getKey());
            JsonObject anr = e.getValue().getAsJsonObject();
            if (b == null && anr.has("name"))
                for (Bone x : this.all) if (x.name.equals(anr.get("name").getAsString())) b = x;
            if (b == null || !anr.has("keyframes")) continue;
            Map<String, List<Key>> byChannel = new HashMap<>();
            for (JsonElement k : anr.getAsJsonArray("keyframes")) {
                JsonObject kf = k.getAsJsonObject();
                String ch = kf.get("channel").getAsString();
                JsonObject dp = kf.getAsJsonArray("data_points").get(0).getAsJsonObject();
                float def = ch.equals("scale") ? 1.0F : 0.0F;
                float[] v = {num(dp, "x", def), num(dp, "y", def), num(dp, "z", def)};
                String interp =
                        kf.has("interpolation") ? kf.get("interpolation").getAsString() : "linear";
                byChannel
                        .computeIfAbsent(ch, x -> new ArrayList<>())
                        .add(new Key(kf.get("time").getAsFloat(), v, interp));
            }
            Channel[] chans = new Channel[3];
            String[] names = {"rotation", "position", "scale"};
            for (int i = 0; i < 3; i++) {
                List<Key> ks = byChannel.get(names[i]);
                if (ks == null) continue;
                ks.sort((p, q) -> Float.compare(p.time(), q.time()));
                chans[i] = new Channel(ks.toArray(new Key[0]));
            }
            an.bones.put(b, chans);
        }
        return an;
    }

    /** A keyframe value: a number, or a Molang expression we do not run (then the default). */
    private static float num(JsonObject o, String k, float def) {
        if (!o.has(k)) return def;
        try {
            return Float.parseFloat(o.get(k).getAsString().trim());
        } catch (Exception e) {
            return def;
        }
    }

    private void measure() {
        float[] q = new float[this.quadCount * 32];
        this.pose(new Drive(0, 0, 0, 0, 0, false, false, 0), q, false);
        float[] b = {
            Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE
        };
        for (int i = 0; i < q.length; i += 8)
            for (int a = 0; a < 3; a++) {
                b[a] = Math.min(b[a], q[i + a]);
                b[a + 3] = Math.max(b[a + 3], q[i + a]);
            }
        if (this.quadCount > 0) this.bounds = b;
    }

    public boolean hasOwnAnimations() {
        return this.idle != null || this.walk != null;
    }

    // ------------------------------------------------------------------ posing

    /** Every quad posed for this moment into {@code out} (32 floats a quad), in model pixels. */
    public void pose(Drive d, float[] out) {
        this.pose(d, out, true);
    }

    private int written;

    private void pose(Drive d, float[] out, boolean animate) {
        this.written = 0;
        Matrix4f m = new Matrix4f();
        for (Bone b : this.roots) this.poseBone(b, m, d, out, animate);
    }

    private void poseBone(Bone b, Matrix4f parent, Drive d, float[] out, boolean animate) {
        float[] rot = b.rot.clone();
        float[] pos = new float[3];
        float[] scl = {1, 1, 1};
        if (animate) {
            this.animated(b, d, rot, pos, scl);
            this.procedural(b, d, rot);
        }
        Matrix4f m = new Matrix4f(parent)
                .translate(pos[0], pos[1], pos[2])
                .translate(b.pivot[0], b.pivot[1], b.pivot[2])
                .rotateZ((float) Math.toRadians(rot[2]))
                .rotateY((float) Math.toRadians(rot[1]))
                .rotateX((float) Math.toRadians(rot[0]))
                .scale(scl[0], scl[1], scl[2])
                .translate(-b.pivot[0], -b.pivot[1], -b.pivot[2]);
        Vector3f v = new Vector3f();
        for (Cube c : b.cubes) {
            for (int i = 0; i < c.count * 32; i += 8) {
                int o = this.written;
                m.transformPosition(c.quads[i], c.quads[i + 1], c.quads[i + 2], v);
                out[o] = v.x;
                out[o + 1] = v.y;
                out[o + 2] = v.z;
                out[o + 3] = c.quads[i + 3];
                out[o + 4] = c.quads[i + 4];
                m.transformDirection(c.quads[i + 5], c.quads[i + 6], c.quads[i + 7], v);
                v.normalize();
                out[o + 5] = v.x;
                out[o + 6] = v.y;
                out[o + 7] = v.z;
                this.written += 8;
            }
        }
        for (Bone c : b.children) this.poseBone(c, m, d, out, animate);
    }

    /** The model's own idle and walk animations, blended by how fast the player walks. */
    private void animated(Bone b, Drive d, float[] rot, float[] pos, float[] scl) {
        float w = Math.min(1.0F, d.walkSpeed() * 1.6F);
        if (this.walk == null) w = 0.0F;
        if (this.idle == null && this.walk != null) w = 1.0F;
        if (this.idle != null && w < 1.0F) this.add(this.idle, b, d.seconds(), 1.0F - w, rot, pos, scl);
        if (this.walk != null && w > 0.0F) {
            // the walk keeps step with the feet: one cycle of it is about two steps
            float t = this.walk.length > 0 ? d.walkPos() * 0.6662F / (float) (2 * Math.PI) * this.walk.length : 0;
            this.add(this.walk, b, t, w, rot, pos, scl);
        }
    }

    private void add(Anim a, Bone b, float t, float weight, float[] rot, float[] pos, float[] scl) {
        Channel[] ch = a.bones.get(b);
        if (ch == null) return;
        float time = a.length <= 0 ? 0 : a.loop ? t % a.length : Math.min(t, a.length);
        if (ch[0] != null) {
            float[] v = sample(ch[0], time);
            // Blockbench shows bone rotation keyframes with x and y the other way from the model's own rotation
            rot[0] -= v[0] * weight;
            rot[1] -= v[1] * weight;
            rot[2] += v[2] * weight;
        }
        if (ch[1] != null) {
            float[] v = sample(ch[1], time);
            pos[0] -= v[0] * weight;
            pos[1] += v[1] * weight;
            pos[2] += v[2] * weight;
        }
        if (ch[2] != null) {
            float[] v = sample(ch[2], time);
            for (int i = 0; i < 3; i++) scl[i] *= 1.0F + (v[i] - 1.0F) * weight;
        }
    }

    private static float[] sample(Channel c, float t) {
        Key[] k = c.keys();
        if (k.length == 1 || t <= k[0].time()) return k[0].value();
        if (t >= k[k.length - 1].time()) return k[k.length - 1].value();
        int i = 0;
        while (i < k.length - 2 && t > k[i + 1].time()) i++;
        Key a = k[i], b = k[i + 1];
        float f = (t - a.time()) / Math.max(1e-4F, b.time() - a.time());
        if (a.interp().equals("step")) return a.value();
        float[] out = new float[3];
        if (a.interp().equals("catmullrom") || b.interp().equals("catmullrom")) {
            float[] p0 = k[Math.max(0, i - 1)].value(), p3 = k[Math.min(k.length - 1, i + 2)].value();
            for (int j = 0; j < 3; j++) out[j] = catmull(p0[j], a.value()[j], b.value()[j], p3[j], f);
        } else {
            for (int j = 0; j < 3; j++) out[j] = a.value()[j] + (b.value()[j] - a.value()[j]) * f;
        }
        return out;
    }

    private static float catmull(float p0, float p1, float p2, float p3, float t) {
        float t2 = t * t, t3 = t2 * t;
        return 0.5F
                * (2 * p1 + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t2 + (-p0 + 3 * p1 - 3 * p2 + p3) * t3);
    }

    /**
     * Movement by bone names, smooth and on top of any animation: the legs and arms swing with the steps, the arms
     * breathe a little when standing, the head looks where the player looks, the body leans when crouching.
     */
    private void procedural(Bone b, Drive d, float[] rot) {
        if (b.role == Role.NONE) return;
        float step = d.walkPos() * 0.6662F;
        float speed = Math.min(1.0F, d.walkSpeed());
        float breathe = (float) Math.sin(d.seconds() * 1.9);
        boolean own = this.walk != null; // the model walks by itself: only add looking and breathing
        float swingDeg = (float) Math.toDegrees(Math.cos(step) * 1.1F * speed);
        switch (b.role) {
            case HEAD -> {
                rot[0] -= d.headPitch();
                rot[1] -= d.headYaw();
            }
            case BODY -> {
                if (d.crouch()) rot[0] -= 24.0F;
            }
            case LEFT_ARM, RIGHT_ARM -> {
                boolean left = b.role == Role.LEFT_ARM;
                if (!own) rot[0] += (left ? swingDeg : -swingDeg) * 0.8F;
                rot[2] += (left ? -1 : 1) * (3.0F + 2.5F * breathe) * (1.0F - speed);
                if (d.air()) rot[2] += (left ? -1 : 1) * 14.0F;
                if (!left && d.swing() > 0) rot[0] += (float) Math.sin(d.swing() * Math.PI) * 80.0F;
            }
            case LEFT_LEG, RIGHT_LEG -> {
                boolean left = b.role == Role.LEFT_LEG;
                if (!own) rot[0] += left ? -swingDeg : swingDeg;
                if (d.air()) rot[0] += left ? 12.0F : -12.0F;
            }
            default -> {}
        }
    }
}
