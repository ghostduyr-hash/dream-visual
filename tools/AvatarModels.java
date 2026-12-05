import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;
import javax.imageio.ImageIO;

/**
 * Builds the three built-in Custom Model models of Dream Visual (src/main/resources/assets/dreamvisual/models) as
 * Blockbench files. Every face of every cube gets its own painted piece of one texture: the material's colour with
 * light from above, soft darker edges, the grain of the material (cloth weave, skin, brushed metal, rubber), and drawn
 * details (eyes, buttons, seams, rivets, lights). Bones are named so the mod moves them; each has a gentle idle.
 *
 * java tools/AvatarModels.java src/main/resources/assets/dreamvisual/models
 */
public class AvatarModels {
    static final int PX = 4; // texture pixels per model unit

    enum Mat {
        CLOTH,
        SKIN,
        METAL,
        RUBBER,
        PLASTIC,
        GLASS,
        HAIR,
        DENIM,
        PLAID,
        GLOW,
        LEATHER
    }

    /** Draws on one face after the material: g is set so (0,0)-(w,h) is the face, in texture pixels. */
    interface Decal {
        void paint(Graphics2D g, int w, int h);
    }

    static final class Cube {
        String name, uuid = UUID.randomUUID().toString();
        float[] from, to;
        int rgb;
        Mat mat;
        java.util.Map<String, Decal> decals = new java.util.HashMap<>();
        java.util.Map<String, int[]> uv = new java.util.HashMap<>(); // face -> x, y, w, h in the atlas
    }

    static final class Bone {
        final String name, uuid = UUID.randomUUID().toString();
        final float[] pivot;
        final List<Cube> cubes = new ArrayList<>();
        final List<Bone> children = new ArrayList<>();

        Bone(String name, float... pivot) {
            this.name = name;
            this.pivot = pivot;
        }

        Cube cube(String name, Mat mat, int rgb, float x1, float y1, float z1, float x2, float y2, float z2) {
            Cube c = new Cube();
            c.name = name;
            c.mat = mat;
            c.rgb = rgb;
            c.from = new float[] {x1, y1, z1};
            c.to = new float[] {x2, y2, z2};
            this.cubes.add(c);
            return c;
        }

        /** A box with bevelled edges: a core and two slimmer boxes around it, so it reads round. */
        Bone round(String name, Mat mat, int rgb, float x1, float y1, float z1, float x2, float y2, float z2, float r) {
            this.cube(name, mat, rgb, x1 + r, y1, z1 + r, x2 - r, y2, z2 - r);
            this.cube(name + "_x", mat, rgb, x1, y1 + r, z1 + r, x2, y2 - r, z2 - r);
            this.cube(name + "_z", mat, rgb, x1 + r, y1 + r, z1, x2 - r, y2 - r, z2);
            return this;
        }

        Bone add(Cube c) {
            return this;
        }

        Bone child(Bone b) {
            this.children.add(b);
            return this;
        }

        Cube last() {
            return this.cubes.get(this.cubes.size() - 1);
        }

        /** The cube made last gets a decal on a face. */
        Bone on(String face, Decal d) {
            this.last().decals.put(face, d);
            return this;
        }
    }

    static Bone c(Bone b, String name, Mat mat, int rgb, float x1, float y1, float z1, float x2, float y2, float z2) {
        b.cube(name, mat, rgb, x1, y1, z1, x2, y2, z2);
        return b;
    }

    // ------------------------------------------------------------------ texture

    static final String[] FACES = {"north", "east", "south", "west", "up", "down"};

    /** The face's size in texture pixels. */
    static int[] faceSize(Cube c, String f) {
        float dx = Math.abs(c.to[0] - c.from[0]), dy = Math.abs(c.to[1] - c.from[1]), dz = Math.abs(c.to[2] - c.from[2]);
        float w, h;
        switch (f) {
            case "north", "south" -> {
                w = dx;
                h = dy;
            }
            case "east", "west" -> {
                w = dz;
                h = dy;
            }
            default -> {
                w = dx;
                h = dz;
            }
        }
        return new int[] {Math.max(1, Math.round(w * PX)), Math.max(1, Math.round(h * PX))};
    }

    /** Packs every face into rows of an atlas; returns its size. */
    static int pack(List<Cube> cubes) {
        for (int size = 128; ; size *= 2) {
            int x = 0, y = 0, row = 0;
            boolean fits = true;
            for (Cube c : cubes) {
                for (String f : FACES) {
                    int[] s = faceSize(c, f);
                    int w = s[0] + 2, h = s[1] + 2; // a pixel of bleed around each
                    if (x + w > size) {
                        x = 0;
                        y += row;
                        row = 0;
                    }
                    if (y + h > size) fits = false;
                    c.uv.put(f, new int[] {x + 1, y + 1, s[0], s[1]});
                    x += w;
                    row = Math.max(row, h);
                }
            }
            if (fits) return size;
        }
    }

    static Color col(int rgb) {
        return new Color(rgb);
    }

    static int shade(int rgb, float k) {
        int r = Math.min(255, Math.max(0, Math.round(((rgb >> 16) & 255) * k)));
        int g = Math.min(255, Math.max(0, Math.round(((rgb >> 8) & 255) * k)));
        int b = Math.min(255, Math.max(0, Math.round((rgb & 255) * k)));
        return r << 16 | g << 8 | b;
    }

    static BufferedImage paint(List<Cube> cubes, int size, long seed) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Random rnd = new Random(seed);
        for (Cube c : cubes) {
            for (String f : FACES) {
                int[] r = c.uv.get(f);
                // the material over the face plus its one-pixel bleed
                for (int yy = -1; yy <= r[3]; yy++) {
                    for (int xx = -1; xx <= r[2]; xx++) {
                        int px = Math.min(r[2] - 1, Math.max(0, xx)), py = Math.min(r[3] - 1, Math.max(0, yy));
                        int v = texel(c, f, px, py, r[2], r[3], rnd);
                        img.setRGB(r[0] + xx, r[1] + yy, 0xFF000000 | v);
                    }
                }
                Decal d = c.decals.get(f);
                if (d != null) {
                    Graphics2D g = img.createGraphics();
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setClip(r[0], r[1], r[2], r[3]);
                    g.translate(r[0], r[1]);
                    d.paint(g, r[2], r[3]);
                    g.dispose();
                }
            }
        }
        return img;
    }

    /** One texel of a material: light from above, darker rims, and the grain. */
    static int texel(Cube c, String f, int x, int y, int w, int h, Random rnd) {
        float top = f.equals("up") ? 1.08F : f.equals("down") ? 0.72F : 1.06F - 0.16F * (y / (float) Math.max(1, h - 1));
        float ex = Math.min(x, w - 1 - x) / (float) Math.max(1, PX), ey = Math.min(y, h - 1 - y) / (float) Math.max(1, PX);
        float rim = 0.86F + 0.14F * Math.min(1.0F, Math.min(ex, ey) * 1.6F);
        float n = rnd.nextFloat();
        float k = top * rim;
        int base = c.rgb;
        switch (c.mat) {
            case CLOTH -> k *= 0.95F + 0.07F * n + ((x + y) % 3 == 0 ? -0.03F : 0.0F);
            case DENIM -> k *= 0.9F + 0.12F * n + ((x + y * 2) % 4 < 2 ? 0.05F : -0.04F);
            case PLAID -> {
                boolean a = (x / 6) % 2 == 0, b = (y / 6) % 2 == 0;
                float band = a && b ? 0.7F : a || b ? 0.86F : 1.0F;
                if (x % 6 == 0 || y % 6 == 0) band *= 0.82F;
                k *= band * (0.96F + 0.06F * n);
            }
            case SKIN -> k *= 0.985F + 0.03F * n;
            case HAIR -> k *= 0.78F + 0.3F * (float) Math.abs(Math.sin(x * 1.7 + n * 0.8)) * (0.8F + 0.2F * n);
            case METAL -> k *= 0.9F + 0.1F * (float) Math.sin((x + y * 0.3) * 0.9) * 0.5F + 0.08F * n
                    + (y == h / 3 ? 0.12F : 0.0F);
            case RUBBER -> k *= 0.92F + 0.05F * n;
            case PLASTIC -> k *= 0.97F + 0.03F * n + (y < h / 5 ? 0.06F : 0.0F);
            case LEATHER -> k *= 0.9F + 0.1F * n;
            case GLASS -> {
                // a dark visor with the sky reflected in its upper part
                float t = y / (float) Math.max(1, h - 1);
                int sky = 0x6FA8E8, deep = base;
                float m = Math.max(0, 0.75F - t * 1.4F);
                base = mix(deep, sky, m);
                k = 1.0F + 0.04F * n;
            }
            case GLOW -> k = 1.0F + 0.05F * n;
        }
        return shade(base, k);
    }

    static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return r << 16 | g << 8 | bl;
    }

    // ------------------------------------------------------------------ decals

    /** An eye: white, iris with a dark pupil and a catch light, an eyelid shadow and a brow. */
    static Decal eye(int iris, int brow) {
        return (g, w, h) -> {
            float ex = w * 0.12F, ey = h * 0.38F, ew = w * 0.76F, eh = h * 0.42F;
            g.setColor(new Color(0xF4F1EA));
            g.fill(new Ellipse2D.Float(ex, ey, ew, eh));
            g.setColor(col(iris));
            float ir = eh * 0.95F;
            g.fill(new Ellipse2D.Float(ex + ew / 2 - ir / 2, ey + eh / 2 - ir / 2, ir, ir));
            g.setColor(new Color(0x111111));
            float pr = ir * 0.45F;
            g.fill(new Ellipse2D.Float(ex + ew / 2 - pr / 2, ey + eh / 2 - pr / 2, pr, pr));
            g.setColor(new Color(255, 255, 255, 230));
            g.fill(new Ellipse2D.Float(ex + ew / 2 + pr * 0.1F, ey + eh / 2 - pr * 0.6F, pr * 0.45F, pr * 0.45F));
            g.setColor(new Color(0, 0, 0, 70));
            g.fill(new java.awt.geom.Rectangle2D.Float(ex, ey, ew, eh * 0.18F));
            g.setColor(col(brow));
            g.fill(new RoundRectangle2D.Float(ex - w * 0.04F, h * 0.08F, ew + w * 0.08F, h * 0.17F, 3, 3));
        };
    }

    static Decal mouth(int lip) {
        return (g, w, h) -> {
            g.setColor(col(lip));
            g.setStroke(new BasicStroke(Math.max(1.5F, h * 0.18F), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawArc(Math.round(w * 0.36F), Math.round(h * 0.05F), Math.round(w * 0.28F), Math.round(h * 0.3F), 200, 140);
        };
    }

    static Decal buttons(int colour, int n) {
        return (g, w, h) -> {
            g.setColor(new Color(0, 0, 0, 60));
            g.fillRect(w / 2 - 1, 0, 2, h);
            for (int i = 0; i < n; i++) {
                float y = h * (i + 0.5F) / n, r = Math.max(2.5F, w * 0.05F);
                g.setColor(col(colour));
                g.fill(new Ellipse2D.Float(w / 2.0F + 2, y - r / 2, r, r));
                g.setColor(new Color(0, 0, 0, 90));
                g.fill(new Ellipse2D.Float(w / 2.0F + 2 + r * 0.3F, y - r * 0.2F, r * 0.2F, r * 0.2F));
            }
        };
    }

    static Decal seams(int dark) {
        return (g, w, h) -> {
            g.setColor(new Color(dark >> 16 & 255, dark >> 8 & 255, dark & 255, 140));
            g.setStroke(new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1, new float[] {2, 2}, 0));
            g.drawRect(2, 2, w - 5, h - 5);
        };
    }

    static Decal rivets() {
        return (g, w, h) -> {
            for (int[] p : new int[][] {{3, 3}, {w - 5, 3}, {3, h - 5}, {w - 5, h - 5}}) {
                g.setColor(new Color(0x2B3238));
                g.fillOval(p[0], p[1], 3, 3);
                g.setColor(new Color(255, 255, 255, 120));
                g.fillRect(p[0], p[1], 1, 1);
            }
            g.setColor(new Color(0, 0, 0, 70));
            g.drawLine(0, h / 2, w, h / 2);
        };
    }

    static Decal glowDot(int rgb) {
        return (g, w, h) -> {
            for (int i = 4; i >= 1; i--) {
                g.setColor(new Color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 40 + i * 10));
                float s = Math.min(w, h) * i / 4.0F;
                g.fill(new Ellipse2D.Float(w / 2.0F - s / 2, h / 2.0F - s / 2, s, s));
            }
            g.setColor(new Color(255, 255, 255, 220));
            g.fill(new Ellipse2D.Float(w / 2.0F - w * 0.12F, h / 2.0F - h * 0.12F, w * 0.24F, h * 0.24F));
        };
    }

    static Decal panel() {
        return (g, w, h) -> {
            g.setColor(new Color(0x23303F));
            g.fill(new RoundRectangle2D.Float(1, 1, w - 2, h - 2, 4, 4));
            int[] lights = {0xFF4444, 0x44FF77, 0xFFD23F, 0x3FA9FF};
            for (int i = 0; i < 4; i++) {
                g.setColor(col(lights[i]));
                g.fillOval(3 + i * (w - 6) / 4, 3, Math.max(3, w / 7), Math.max(3, w / 7));
            }
            g.setColor(new Color(0x8FA3B8));
            g.fillRect(3, h / 2, w - 6, 2);
            g.fillRect(3, h / 2 + 4, (w - 6) / 2, 2);
        };
    }

    static Decal stripes(int rgb) {
        return (g, w, h) -> {
            g.setColor(col(rgb));
            g.fillRect(0, h / 3, w, Math.max(2, h / 6));
        };
    }

    static Decal laces() {
        return (g, w, h) -> {
            g.setColor(new Color(0xDDDDDD));
            for (int y = 2; y < h - 2; y += 3) g.drawLine(w / 3, y, w * 2 / 3, y + 1);
        };
    }

    static Decal sole() {
        return (g, w, h) -> {
            g.setColor(new Color(0x1A1A1A));
            g.fillRect(0, h - Math.max(2, h / 4), w, Math.max(2, h / 4));
        };
    }

    static Decal pocket(int dark) {
        return (g, w, h) -> {
            g.setColor(new Color(dark >> 16 & 255, dark >> 8 & 255, dark & 255, 150));
            g.drawRect(w / 6, h / 5, w / 3, h / 3);
            g.drawLine(w / 6, h / 5 + 3, w / 6 + w / 3, h / 5 + 3);
        };
    }

    static Decal nose() {
        return (g, w, h) -> {
            g.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 50), 0, h, new Color(0, 0, 0, 70)));
            g.fillRect(0, 0, w, h);
            g.setColor(new Color(0, 0, 0, 90));
            g.fillOval(w / 5, h - h / 3, w / 5, h / 4);
            g.fillOval(w * 3 / 5, h - h / 3, w / 5, h / 4);
        };
    }

    static Decal fingers() {
        return (g, w, h) -> {
            g.setColor(new Color(0, 0, 0, 70));
            for (int i = 1; i < 4; i++) g.drawLine(w * i / 4, h / 2, w * i / 4, h);
        };
    }

    static Decal cheeks() {
        return (g, w, h) -> {
            g.setColor(new Color(230, 110, 100, 60));
            g.fillOval(0, h / 3, w / 3, h / 3);
            g.fillOval(w - w / 3, h / 3, w / 3, h / 3);
        };
    }

    // ------------------------------------------------------------------ Blockbench file

    static String f(float v) {
        return v == Math.rint(v) ? Integer.toString((int) v) : String.format(Locale.ROOT, "%.3f", v);
    }

    static String arr(float[] a) {
        return "[" + f(a[0]) + "," + f(a[1]) + "," + f(a[2]) + "]";
    }

    static void collect(Bone b, List<Cube> out) {
        out.addAll(b.cubes);
        for (Bone c : b.children) collect(c, out);
    }

    static void elements(Bone b, StringBuilder out) {
        for (Cube c : b.cubes) {
            StringBuilder faces = new StringBuilder();
            for (String face : FACES) {
                int[] r = c.uv.get(face);
                if (faces.length() > 0) faces.append(',');
                faces.append('"').append(face).append("\":{\"uv\":[").append(r[0]).append(',').append(r[1]).append(',')
                        .append(r[0] + r[2]).append(',').append(r[1] + r[3]).append("],\"texture\":0}");
            }
            if (out.length() > 1) out.append(',');
            out.append("{\"name\":\"").append(c.name).append("\",\"type\":\"cube\",\"box_uv\":false,\"from\":")
                    .append(arr(c.from)).append(",\"to\":").append(arr(c.to)).append(",\"origin\":").append(arr(b.pivot))
                    .append(",\"faces\":{").append(faces).append("},\"uuid\":\"").append(c.uuid).append("\"}");
        }
        for (Bone c : b.children) elements(c, out);
    }

    static String outliner(Bone b) {
        StringBuilder kids = new StringBuilder();
        for (Cube c : b.cubes) {
            if (kids.length() > 0) kids.append(',');
            kids.append('"').append(c.uuid).append('"');
        }
        for (Bone c : b.children) {
            if (kids.length() > 0) kids.append(',');
            kids.append(outliner(c));
        }
        return "{\"name\":\"" + b.name + "\",\"origin\":" + arr(b.pivot) + ",\"rotation\":[0,0,0],\"uuid\":\"" + b.uuid
                + "\",\"export\":true,\"isOpen\":true,\"visibility\":true,\"children\":[" + kids + "]}";
    }

    static Bone find(Bone b, String name) {
        if (b.name.equals(name)) return b;
        for (Bone c : b.children) {
            Bone r = find(c, name);
            if (r != null) return r;
        }
        return null;
    }

    static String keys(String channel, float[][] rows) {
        StringBuilder s = new StringBuilder();
        for (float[] r : rows) {
            if (s.length() > 0) s.append(',');
            s.append("{\"channel\":\"").append(channel).append("\",\"data_points\":[{\"x\":\"").append(f(r[1]))
                    .append("\",\"y\":\"").append(f(r[2])).append("\",\"z\":\"").append(f(r[3]))
                    .append("\"}],\"uuid\":\"").append(UUID.randomUUID()).append("\",\"time\":").append(f(r[0]))
                    .append(",\"color\":-1,\"interpolation\":\"catmullrom\"}");
        }
        return s.toString();
    }

    static String idle(Bone root, float bob, float tilt) {
        Bone body = find(root, "body"), head = find(root, "head");
        String b = "\"" + body.uuid + "\":{\"name\":\"body\",\"type\":\"bone\",\"keyframes\":["
                + keys("position", new float[][] {{0, 0, 0, 0}, {1.2F, 0, -bob, 0}, {2.4F, 0, 0, 0}}) + "]}";
        String h = "\"" + head.uuid + "\":{\"name\":\"head\",\"type\":\"bone\",\"keyframes\":["
                + keys("rotation", new float[][] {{0, 0, 0, -tilt}, {1.2F, 2, 0, tilt}, {2.4F, 0, 0, -tilt}}) + "]}";
        return "[{\"uuid\":\"" + UUID.randomUUID() + "\",\"name\":\"idle\",\"loop\":\"loop\",\"override\":false,"
                + "\"length\":2.4,\"snapping\":20,\"selected\":false,\"anim_time_update\":\"\",\"blend_weight\":\"\","
                + "\"start_delay\":\"\",\"loop_delay\":\"\",\"animators\":{" + b + "," + h + "}}]";
    }

    static void write(Path dir, String file, String title, Bone root, String anims) throws Exception {
        List<Cube> all = new ArrayList<>();
        collect(root, all);
        int size = pack(all);
        BufferedImage img = paint(all, size, file.hashCode());
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(img, "png", png);
        StringBuilder els = new StringBuilder("[");
        elements(root, els);
        els.append(']');
        StringBuilder outl = new StringBuilder();
        for (Bone b : root.children) {
            if (outl.length() > 0) outl.append(',');
            outl.append(outliner(b));
        }
        String json = "{\"meta\":{\"format_version\":\"4.10\",\"model_format\":\"free\",\"box_uv\":false},"
                + "\"name\":\"" + title + "\",\"model_identifier\":\"" + file + "\","
                + "\"resolution\":{\"width\":" + size + ",\"height\":" + size + "},\"elements\":" + els
                + ",\"outliner\":[" + outl + "],"
                + "\"textures\":[{\"name\":\"" + file + ".png\",\"folder\":\"\",\"namespace\":\"\",\"id\":\"0\","
                + "\"width\":" + size + ",\"height\":" + size + ",\"uv_width\":" + size + ",\"uv_height\":" + size
                + ",\"particle\":false,\"render_mode\":\"default\",\"uuid\":\"" + UUID.randomUUID()
                + "\",\"source\":\"data:image/png;base64," + Base64.getEncoder().encodeToString(png.toByteArray()) + "\"}],"
                + "\"animations\":" + anims + "}";
        Files.writeString(dir.resolve(file + ".bbmodel"), json);
        System.out.println(file + ": " + all.size() + " cubes, texture " + size + "x" + size);
    }

    // ------------------------------------------------------------------ the models

    public static void main(String[] a) throws Exception {
        Path dir = Path.of(a[0]);
        Files.createDirectories(dir);
        astronaut(dir);
        bigGuy(dir);
        roboBear(dir);
    }

    /** A spaceman in a padded white suit: domed helmet with a gold-tinted visor, life support pack, control panel. */
    static void astronaut(Path dir) throws Exception {
        int suit = 0xE9ECF0, pad = 0xD3D8DF, trim = 0xF07A1A, metal = 0x8D96A3, dark = 0x3A4250, visor = 0x1A2A44;
        Bone root = new Bone("root", 0, 0, 0);
        Bone body = new Bone("body", 0, 12, 0);
        body.round("torso", Mat.CLOTH, suit, -4.2F, 12, -2.6F, 4.2F, 22, 2.6F, 0.6F);
        body.last().decals.put("north", seams(0x9AA3AF));
        c(body, "collar", Mat.METAL, metal, -3.4F, 21.4F, -2.2F, 3.4F, 22.6F, 2.2F);
        c(body, "belt", Mat.CLOTH, trim, -4.4F, 12.4F, -2.8F, 4.4F, 13.8F, 2.8F).on("north", stripes(0xC85C0A));
        c(body, "panel", Mat.PLASTIC, dark, -2.6F, 15.5F, -3.1F, 2.6F, 19.5F, -2.6F).on("north", panel());
        c(body, "hose_r", Mat.RUBBER, 0x4A5160, 2.6F, 17, -3, 3.4F, 21.5F, -2.4F);
        c(body, "hose_l", Mat.RUBBER, 0x4A5160, -3.4F, 17, -3, -2.6F, 21.5F, -2.4F);
        body.round("pack", Mat.PLASTIC, pad, -3.8F, 13, 2.6F, 3.8F, 21.5F, 5.6F, 0.6F);
        body.last().decals.put("south", rivets());
        c(body, "pack_vent", Mat.METAL, metal, -2.5F, 14, 5.6F, 2.5F, 15.5F, 6);
        c(body, "pack_light", Mat.GLOW, 0xFF3B3B, -0.8F, 19.5F, 5.6F, 0.8F, 20.6F, 6).on("south", glowDot(0xFF6B6B));
        Bone head = new Bone("head", 0, 22.5F, 0);
        head.round("helmet", Mat.PLASTIC, suit, -5, 22.5F, -5, 5, 31.5F, 5, 1.2F);
        c(head, "helmet_top", Mat.PLASTIC, suit, -3.8F, 31.5F, -3.8F, 3.8F, 32.5F, 3.8F);
        c(head, "visor_frame", Mat.METAL, metal, -4.4F, 23.6F, -5.25F, 4.4F, 30, -4.9F);
        c(head, "visor", Mat.GLASS, visor, -3.9F, 24.1F, -5.45F, 3.9F, 29.5F, -5.1F).on("north", (g, w, h) -> {
            g.setColor(new Color(255, 255, 255, 170));
            g.fill(new Ellipse2D.Float(w * 0.62F, h * 0.12F, w * 0.18F, h * 0.22F));
            g.setColor(new Color(255, 214, 120, 60));
            g.fillRect(0, h * 2 / 3, w, h / 3);
        });
        c(head, "lamp_r", Mat.GLOW, 0xFFF4C2, 4.8F, 28, -3, 5.6F, 29.5F, -1.2F).on("east", glowDot(0xFFF0A0));
        c(head, "lamp_l", Mat.GLOW, 0xFFF4C2, -5.6F, 28, -3, -4.8F, 29.5F, -1.2F).on("west", glowDot(0xFFF0A0));
        c(head, "antenna", Mat.METAL, metal, -0.3F, 32.5F, 1, 0.3F, 35.5F, 1.6F);
        c(head, "antenna_tip", Mat.GLOW, 0xFF4040, -0.7F, 35.5F, 0.6F, 0.7F, 36.9F, 2).on("north", glowDot(0xFF7070));
        body.child(head);
        for (int side = -1; side <= 1; side += 2) {
            String n = side > 0 ? "right" : "left";
            float x0 = side > 0 ? 4.2F : -7.4F, x1 = side > 0 ? 7.4F : -4.2F;
            Bone arm = new Bone(n + "_arm", side * 5.6F, 21, 0);
            arm.round("arm", Mat.CLOTH, suit, x0, 13, -1.9F, x1, 22, 1.9F, 0.5F);
            c(arm, "elbow_pad", Mat.PLASTIC, pad, x0 - 0.15F, 16, -2.1F, x1 + 0.15F, 17.6F, 2.1F);
            c(arm, "cuff", Mat.CLOTH, trim, x0 - 0.2F, 12.4F, -2.2F, x1 + 0.2F, 13.6F, 2.2F);
            c(arm, "glove", Mat.RUBBER, 0xF2F2F2, x0 + 0.1F, 10, -1.8F, x1 - 0.1F, 12.4F, 1.8F).on("north", fingers());
            body.child(arm);
            Bone leg = new Bone(n + "_leg", side * 2, 12, 0);
            float l0 = side > 0 ? 0.2F : -4.2F, l1 = side > 0 ? 4.2F : -0.2F;
            leg.round("leg", Mat.CLOTH, suit, l0, 3, -2.2F, l1, 12, 2.2F, 0.5F);
            c(leg, "knee_pad", Mat.PLASTIC, pad, l0 + 0.3F, 6.2F, -2.5F, l1 - 0.3F, 8.4F, -2);
            c(leg, "boot", Mat.RUBBER, 0xBFC4CC, l0 - 0.2F, 0.6F, -3, l1 + 0.2F, 3.4F, 2.5F).on("north", stripes(0x8E949E));
            c(leg, "sole", Mat.RUBBER, 0x2B2F36, l0 - 0.3F, 0, -3.1F, l1 + 0.3F, 0.6F, 2.6F);
            root.child(leg);
        }
        root.children.add(0, body);
        write(dir, "astronaut", "Космонавт", root, idle(root, 0.3F, 2.5F));
    }

    /** A big bearded guy: cap, plaid shirt with rolled sleeves, jeans with a belt, work boots. */
    static void bigGuy(Path dir) throws Exception {
        int skin = 0xE8B48E, shirt = 0xC0392B, jeans = 0x3B5B8C, belt = 0x4A3424, boots = 0x6B4A2E, beard = 0x5A3A22,
                cap = 0x2E4E3A, lip = 0xA0524A;
        Bone root = new Bone("root", 0, 0, 0);
        Bone body = new Bone("body", 0, 10, 0);
        body.round("hips", Mat.DENIM, jeans, -6, 9, -3.8F, 6, 12.5F, 3.8F, 0.6F);
        c(body, "belt", Mat.LEATHER, belt, -6.2F, 11.6F, -4, 6.2F, 12.8F, 4).on("north", (g, w, h) -> {
            g.setColor(new Color(0xC9A646));
            g.fillRect(w / 2 - 4, 0, 8, h);
            g.setColor(new Color(0x7A6420));
            g.drawRect(w / 2 - 3, 1, 5, h - 3);
        });
        body.round("belly", Mat.PLAID, shirt, -7, 12.8F, -5.2F, 7, 21, 4.4F, 1.4F);
        body.last().decals.put("north", buttons(0xF2EAD8, 4));
        body.round("chest", Mat.PLAID, shirt, -6.6F, 21, -4.2F, 6.6F, 23.4F, 4, 0.8F);
        c(body, "collar_r", Mat.PLAID, shade(shirt, 0.85F), 0.4F, 22.4F, -4.5F, 3.2F, 23.6F, -3.8F);
        c(body, "collar_l", Mat.PLAID, shade(shirt, 0.85F), -3.2F, 22.4F, -4.5F, -0.4F, 23.6F, -3.8F);
        c(body, "pocket", Mat.PLAID, shade(shirt, 0.9F), -5.2F, 18.2F, -4.5F, -2.4F, 20.6F, -4.2F);
        Bone head = new Bone("head", 0, 23.4F, 0);
        c(head, "neck", Mat.SKIN, shade(skin, 0.9F), -2.2F, 23, -2.2F, 2.2F, 24.2F, 2.2F);
        head.round("head", Mat.SKIN, skin, -4.4F, 24, -4.4F, 4.4F, 32, 4.4F, 0.9F);
        c(head, "face", Mat.SKIN, skin, -3.5F, 26.6F, -4.6F, 3.5F, 30.4F, -4.3F).on("north", cheeks());
        c(head, "eye_r", Mat.SKIN, skin, 0.7F, 28.2F, -4.75F, 3.1F, 30.2F, -4.55F).on("north", eye(0x5B7F3A, 0x4A2E1A));
        c(head, "eye_l", Mat.SKIN, skin, -3.1F, 28.2F, -4.75F, -0.7F, 30.2F, -4.55F).on("north", eye(0x5B7F3A, 0x4A2E1A));
        c(head, "nose", Mat.SKIN, shade(skin, 0.97F), -0.9F, 26.8F, -5.6F, 0.9F, 29, -4.4F).on("north", nose());
        c(head, "ear_r", Mat.SKIN, shade(skin, 0.92F), 4.3F, 27, -0.8F, 4.9F, 29.4F, 0.8F);
        c(head, "ear_l", Mat.SKIN, shade(skin, 0.92F), -4.9F, 27, -0.8F, -4.3F, 29.4F, 0.8F);
        c(head, "moustache", Mat.HAIR, beard, -2.4F, 26.1F, -5, 2.4F, 26.9F, -4.5F);
        c(head, "beard", Mat.HAIR, beard, -4.6F, 23.4F, -4.9F, 4.6F, 26.2F, -1.5F).on("north", mouth(lip));
        c(head, "sideburns", Mat.HAIR, beard, -4.6F, 25.6F, -1.5F, 4.6F, 28.6F, 1.5F);
        c(head, "hair", Mat.HAIR, beard, -4.6F, 28.5F, 0.5F, 4.6F, 31.2F, 4.6F);
        head.round("cap", Mat.CLOTH, cap, -4.7F, 30.6F, -4.7F, 4.7F, 33.4F, 4.7F, 0.8F);
        c(head, "cap_button", Mat.CLOTH, shade(cap, 0.8F), -0.5F, 33.4F, -0.5F, 0.5F, 33.8F, 0.5F);
        c(head, "visor", Mat.CLOTH, shade(cap, 0.85F), -4.4F, 30.6F, -8.2F, 4.4F, 31.2F, -4.6F);
        c(head, "cap_patch", Mat.CLOTH, 0xE8D9B0, -1.6F, 31.4F, -4.85F, 1.6F, 32.8F, -4.65F);
        body.child(head);
        for (int side = -1; side <= 1; side += 2) {
            String n = side > 0 ? "right" : "left";
            Bone arm = new Bone(n + "_arm", side * 7.2F, 22, 0);
            float a0 = side > 0 ? 6.6F : -10.1F, a1 = side > 0 ? 10.1F : -6.6F;
            arm.round("sleeve", Mat.PLAID, shirt, a0, 17.2F, -2.4F, a1, 22.6F, 2.4F, 0.5F);
            c(arm, "roll", Mat.PLAID, shade(shirt, 0.82F), a0 - 0.2F, 16.4F, -2.6F, a1 + 0.2F, 17.6F, 2.6F);
            arm.round("forearm", Mat.SKIN, skin, a0 + 0.3F, 11.6F, -1.9F, a1 - 0.3F, 16.6F, 1.9F, 0.4F);
            c(arm, "hand", Mat.SKIN, shade(skin, 0.96F), a0 + 0.2F, 9.6F, -2, a1 - 0.2F, 11.8F, 2).on("north", fingers());
            body.child(arm);
            Bone leg = new Bone(n + "_leg", side * 2.6F, 9.5F, 0);
            float l0 = side > 0 ? 0.3F : -5.2F, l1 = side > 0 ? 5.2F : -0.3F;
            leg.round("leg", Mat.DENIM, jeans, l0, 2.6F, -2.6F, l1, 10, 2.6F, 0.4F);
            leg.last().decals.put("north", pocket(0x22385A));
            c(leg, "cuff", Mat.DENIM, shade(jeans, 0.85F), l0 - 0.15F, 2.4F, -2.75F, l1 + 0.15F, 3.4F, 2.75F);
            c(leg, "boot", Mat.LEATHER, boots, l0 - 0.1F, 0.6F, -3.6F, l1 + 0.1F, 2.8F, 2.6F).on("north", laces());
            c(leg, "sole", Mat.RUBBER, 0x231C16, l0 - 0.2F, 0, -3.7F, l1 + 0.2F, 0.6F, 2.7F);
            root.child(leg);
        }
        root.children.add(0, body);
        write(dir, "bigguy", "Здоровяк", root, idle(root, 0.45F, 2));
    }

    /** A robot bear in brushed teal metal: panel lines and rivets, glowing eyes and heart, pink headphones. */
    static void roboBear(Path dir) throws Exception {
        int metal = 0x4FA3A5, dark = 0x2C6567, plate = 0xC7E6E2, joint = 0x2A2F36, glow = 0x5CFFF0, phones = 0xFF4FA3;
        Bone root = new Bone("root", 0, 0, 0);
        Bone body = new Bone("body", 0, 8, 0);
        body.round("torso", Mat.METAL, metal, -5.6F, 8, -3.6F, 5.6F, 20, 3.6F, 1);
        body.last().decals.put("north", rivets());
        body.last().decals.put("south", rivets());
        c(body, "belly", Mat.METAL, plate, -3.6F, 9.6F, -4, 3.6F, 16.6F, -3.5F).on("north", seams(0x7FA8A4));
        c(body, "heart_ring", Mat.METAL, joint, -1.5F, 16.9F, -4, 1.5F, 19.4F, -3.6F);
        c(body, "heart", Mat.GLOW, glow, -1, 17.4F, -4.2F, 1, 18.9F, -3.9F).on("north", glowDot(0xB8FFF8));
        c(body, "vent", Mat.METAL, dark, -3, 12, 3.6F, 3, 16, 4).on("south", (g, w, h) -> {
            g.setColor(new Color(0, 0, 0, 120));
            for (int y = 2; y < h; y += 3) g.fillRect(1, y, w - 2, 1);
        });
        Bone head = new Bone("head", 0, 20, 0);
        c(head, "neck", Mat.METAL, joint, -1.6F, 20, -1.6F, 1.6F, 21.6F, 1.6F);
        head.round("head", Mat.METAL, metal, -5, 21.2F, -4.5F, 5, 30, 4.5F, 1.1F);
        head.last().decals.put("south", rivets());
        head.round("muzzle", Mat.METAL, plate, -2.6F, 22, -6.1F, 2.6F, 25.2F, -4.3F, 0.5F);
        c(head, "nose", Mat.PLASTIC, 0x15181C, -1, 24.2F, -6.35F, 1, 25.3F, -5.9F);
        c(head, "mouth", Mat.PLASTIC, 0x15181C, -1.6F, 22.6F, -6.25F, 1.6F, 23.1F, -6);
        c(head, "brow", Mat.METAL, dark, -4, 27.8F, -4.75F, 4, 28.4F, -4.4F);
        c(head, "eye_r", Mat.GLOW, glow, 1.3F, 25.8F, -4.85F, 3.5F, 27.5F, -4.45F).on("north", glowDot(0xE0FFFC));
        c(head, "eye_l", Mat.GLOW, glow, -3.5F, 25.8F, -4.85F, -1.3F, 27.5F, -4.45F).on("north", glowDot(0xE0FFFC));
        for (int side = -1; side <= 1; side += 2) {
            float e0 = side > 0 ? 2.4F : -5.1F, e1 = side > 0 ? 5.1F : -2.4F;
            head.round(side > 0 ? "ear_r" : "ear_l", Mat.METAL, dark, e0, 29.2F, -1.1F, e1, 32.8F, 1.1F, 0.5F);
            c(head, side > 0 ? "ear_in_r" : "ear_in_l", Mat.METAL, plate, e0 + 0.6F, 29.8F, -1.25F, e1 - 0.6F, 32, -1.05F);
            float p0 = side > 0 ? 4.9F : -6.4F, p1 = side > 0 ? 6.4F : -4.9F;
            head.round(side > 0 ? "cup_r" : "cup_l", Mat.PLASTIC, phones, p0, 23.6F, -2.2F, p1, 28.6F, 2.2F, 0.5F);
            c(head, side > 0 ? "pad_r" : "pad_l", Mat.LEATHER, 0x2A2A2A, side > 0 ? 4.7F : -5.1F, 24, -1.8F, side > 0 ? 5.1F : -4.7F, 28.2F, 1.8F);
        }
        c(head, "band", Mat.PLASTIC, 0x2A2A2A, -5.7F, 30, -0.7F, 5.7F, 31, 0.7F);
        c(head, "band_top", Mat.PLASTIC, 0x2A2A2A, -4.6F, 30.6F, -0.7F, 4.6F, 31.4F, 0.7F);
        body.child(head);
        for (int side = -1; side <= 1; side += 2) {
            String n = side > 0 ? "right" : "left";
            Bone arm = new Bone(n + "_arm", side * 6.2F, 19, 0);
            float a0 = side > 0 ? 5.6F : -8.8F, a1 = side > 0 ? 8.8F : -5.6F;
            c(arm, "shoulder", Mat.METAL, joint, a0 + 0.3F, 17.6F, -1.6F, a1 - 0.3F, 19.8F, 1.6F);
            arm.round("arm", Mat.METAL, metal, a0, 12, -2, a1, 18, 2, 0.5F);
            c(arm, "elbow", Mat.METAL, joint, a0 + 0.2F, 11.2F, -1.7F, a1 - 0.2F, 12.2F, 1.7F);
            arm.round("paw", Mat.METAL, dark, a0 - 0.1F, 8.4F, -2.1F, a1 + 0.1F, 11.4F, 2.1F, 0.5F);
            c(arm, "pad", Mat.PLASTIC, plate, a0 + 0.6F, 8.8F, -2.25F, a1 - 0.6F, 10.4F, -2.05F);
            body.child(arm);
            Bone leg = new Bone(n + "_leg", side * 2.6F, 8, 0);
            float l0 = side > 0 ? 0.5F : -4.7F, l1 = side > 0 ? 4.7F : -0.5F;
            leg.round("leg", Mat.METAL, metal, l0, 2.2F, -2.5F, l1, 8, 2.5F, 0.5F);
            c(leg, "knee", Mat.METAL, joint, l0 + 0.4F, 4.6F, -2.75F, l1 - 0.4F, 5.6F, -2.4F).on("north", rivets());
            leg.round("foot", Mat.METAL, dark, l0 - 0.2F, 0, -3.6F, l1 + 0.2F, 2.2F, 2.7F, 0.4F);
            c(leg, "toe_pad", Mat.PLASTIC, plate, l0 + 0.5F, 0.3F, -3.75F, l1 - 0.5F, 1.6F, -3.55F);
            root.child(leg);
        }
        root.children.add(0, body);
        write(dir, "robobear", "Робомишка", root, idle(root, 0.3F, 3.5F));
    }
}
