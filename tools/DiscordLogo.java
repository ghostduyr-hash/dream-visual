/*
 * This file is part of Dream Visual, a fork of Arcanic Visuals (https://github.com/arcanic-su/arcanic)
 *
 * Dream Visual is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;

/**
 * Renders the spinning 3D Dream Visual logo shown in the Discord status, one animated GIF per colour.
 *
 * The logo's white mask (textures/gui/dream_mark.png) is extruded into a slab, turned round its vertical axis and
 * ray-cast frame by frame: the faces take the mask tinted in the colour (plus the white glint layer for the bulbs),
 * the edge is the same colour darker, all lit by one light. Run from the repository root:
 *
 *   java tools/DiscordLogo.java
 *
 * It writes discord/logo-<colour>.gif; Discord loads them from the repository by URL.
 */
public final class DiscordLogo {
    static final int SIZE = 256;
    static final int FRAMES = 48;
    static final int DELAY_CS = 6; // 1/100 s per frame: a turn every 2.9 s

    /** The colours offered in the game, as {file id, RGB}. "rainbow" turns through the hues as it spins. */
    static final Object[][] COLOURS = {
        {"violet", 0x9B6BFF}, {"blue", 0x3D7BFF}, {"cyan", 0x3EC8FF}, {"teal", 0x2EE6C5},
        {"green", 0x3BFF6A}, {"yellow", 0xFFD23F}, {"orange", 0xFF8A1E}, {"red", 0xFF3B4A},
        {"pink", 0xFF5BD6}, {"white", 0xF2F4F8}, {"gold", 0xE8B43A}, {"rainbow", -1},
    };

    public static void main(String[] args) throws IOException {
        BufferedImage mark = ImageIO.read(new File("src/main/resources/assets/dreamvisual/textures/gui/dream_mark.png"));
        BufferedImage glint =
                ImageIO.read(new File("src/main/resources/assets/dreamvisual/textures/gui/dream_mark_glint.png"));
        new File("discord").mkdirs();
        for (Object[] c : COLOURS) {
            String id = (String) c[0];
            int rgb = (Integer) c[1];
            BufferedImage[] frames = new BufferedImage[FRAMES];
            for (int f = 0; f < FRAMES; f++) {
                int tint = rgb >= 0 ? rgb : hsv((float) f / FRAMES);
                frames[f] = frame(mark, glint, (float) (f * Math.PI * 2 / FRAMES), tint, f);
            }
            File out = new File("discord/logo-" + id + ".gif");
            writeGif(frames, out);
            System.out.println(out + " " + out.length() / 1024 + " KB");
        }
    }

    static int hsv(float h) {
        java.awt.Color c = java.awt.Color.getHSBColor(h, 0.65F, 1.0F);
        return c.getRGB() & 0xFFFFFF;
    }

    /** The mask's brightness (0..1) at a point of the logo plane, (-1..1) across; 0 outside. */
    static float sample(BufferedImage img, float x, float y) {
        int w = img.getWidth(), h = img.getHeight();
        float fx = (x * 0.5F + 0.5F) * (w - 1), fy = (0.5F - y * 0.5F) * (h - 1);
        if (fx < 0 || fy < 0 || fx >= w - 1 || fy >= h - 1) return 0;
        int ix = (int) fx, iy = (int) fy;
        float tx = fx - ix, ty = fy - iy;
        float a = alpha(img, ix, iy), b = alpha(img, ix + 1, iy), c = alpha(img, ix, iy + 1), d = alpha(img, ix + 1, iy + 1);
        return (a + (b - a) * tx) * (1 - ty) + (c + (d - c) * tx) * ty;
    }

    static float alpha(BufferedImage img, int x, int y) {
        int p = img.getRGB(x, y);
        float al = (p >>> 24) / 255.0F;
        float br = Math.max(p >> 16 & 255, Math.max(p >> 8 & 255, p & 255)) / 255.0F;
        return al * br;
    }

    static int shade(int rgb, float f) {
        int r = Math.min(255, Math.max(0, Math.round((rgb >> 16 & 255) * f)));
        int g = Math.min(255, Math.max(0, Math.round((rgb >> 8 & 255) * f)));
        int b = Math.min(255, Math.max(0, Math.round((rgb & 255) * f)));
        return r << 16 | g << 8 | b;
    }

    static int mix(int x, int y, float t) {
        t = Math.max(0, Math.min(1, t));
        int r = Math.round((x >> 16 & 255) + ((y >> 16 & 255) - (x >> 16 & 255)) * t);
        int g = Math.round((x >> 8 & 255) + ((y >> 8 & 255) - (x >> 8 & 255)) * t);
        int b = Math.round((x & 255) + ((y & 255) - (x & 255)) * t);
        return r << 16 | g << 8 | b;
    }

    static float hash(int x, int y) {
        int n = x * 374761393 + y * 668265263;
        n = (n ^ (n >>> 13)) * 1274126177;
        return ((n ^ (n >>> 16)) & 0xFFFF) / 65535.0F;
    }

    static BufferedImage frame(BufferedImage mark, BufferedImage glint, float turn, int tint, int frameNo) {
        BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB);
        float cos = (float) Math.cos(turn), sin = (float) Math.sin(turn);
        float depth = 0.09F; // half the thickness of the slab, in logo units
        float scale = 0.76F; // the logo fills most of the square, clear of the rounded corners Discord cuts
        // light from the front, up and to the left
        float lx = -0.45F, ly = 0.55F, lz = 0.7F;
        float ll = (float) Math.sqrt(lx * lx + ly * ly + lz * lz);
        lx /= ll;
        ly /= ll;
        lz /= ll;
        int steps = 96;
        for (int py = 0; py < SIZE; py++) {
            for (int px = 0; px < SIZE; px++) {
                float x = ((px + 0.5F) / SIZE * 2 - 1) / scale;
                float y = (1 - (py + 0.5F) / SIZE * 2) / scale;
                // the background: deep space, a soft glow of the colour behind the logo, a few faint stars
                float rr = (float) Math.sqrt(x * x * scale * scale + y * y * scale * scale);
                int bg = mix(0x07080F, shade(tint, 0.35F), Math.max(0, 0.55F - rr) * 1.3F);
                if (hash(px, py) > 0.9965F) bg = mix(bg, 0xFFFFFF, 0.5F + 0.5F * hash(py, px));
                int col = bg;
                // march along the view ray (towards -z) through the turned slab
                float reach = 1.2F;
                for (int s = 0; s <= steps; s++) {
                    float z = reach - 2 * reach * s / steps;
                    // view point -> logo space (turn round y by -turn)
                    float ox = x * cos - z * sin;
                    float oz = x * sin + z * cos;
                    if (Math.abs(oz) > depth) continue;
                    float m = sample(mark, ox, y);
                    if (m < 0.22F) continue;
                    // which surface: a face if the step before was outside the slab in depth, else the edge
                    float zPrev = reach - 2 * reach * (s - 1) / steps;
                    float pox = x * cos - zPrev * sin, poz = x * sin + zPrev * cos;
                    boolean face = s == 0 || Math.abs(poz) > depth || sample(mark, pox, y) < 0.22F && Math.abs(poz) > depth * 0.85F;
                    float nx, ny, nz;
                    if (face && Math.abs(poz) > depth) {
                        // front (oz = +depth) or back face, turned back to view space
                        float fz = oz > 0 ? 1 : -1;
                        nx = fz * sin;
                        ny = 0;
                        nz = fz * cos;
                        float lit = 0.35F + 0.75F * Math.max(0, nx * lx + ny * ly + nz * lz);
                        float fx = oz > 0 ? ox : ox; // the back shows the same picture, mirrored by the turn
                        float g = sample(glint, fx, y);
                        int base = shade(tint, (0.2F + 1.0F * m) * lit);
                        col = mix(base, 0xFFFFFF, g * 0.55F);
                        // a specular sheen when the face looks at the light
                        float spec = (float) Math.pow(Math.max(0, nz * 0.6F + nx * -0.3F + 0.4F), 12) * 0.35F;
                        col = mix(col, 0xFFFFFF, spec);
                    } else {
                        // the edge: the slab's side, normal from the mask's slope
                        float e = 0.01F;
                        float gx = sample(mark, ox + e, y) - sample(mark, ox - e, y);
                        float gy = sample(mark, ox, y + e) - sample(mark, ox, y - e);
                        float gl = (float) Math.sqrt(gx * gx + gy * gy) + 1e-5F;
                        float onx = -gx / gl, ony = -gy / gl;
                        nx = onx * cos;
                        ny = ony;
                        nz = -onx * sin;
                        float lit = 0.3F + 0.7F * Math.max(0, nx * lx + ny * ly + nz * lz);
                        col = shade(tint, 0.55F * lit + 0.12F);
                    }
                    break;
                }
                img.setRGB(px, py, col);
            }
        }
        return img;
    }

    static void writeGif(BufferedImage[] frames, File out) throws IOException {
        out.delete();
        ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(ios);
            writer.prepareWriteSequence(null);
            for (BufferedImage frame : frames) {
                ImageWriteParam param = writer.getDefaultWriteParam();
                IIOMetadata meta =
                        writer.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(frame), param);
                String fmt = meta.getNativeMetadataFormatName();
                IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree(fmt);
                IIOMetadataNode gce = child(root, "GraphicControlExtension");
                gce.setAttribute("disposalMethod", "none");
                gce.setAttribute("userInputFlag", "FALSE");
                gce.setAttribute("transparentColorFlag", "FALSE");
                gce.setAttribute("delayTime", Integer.toString(DELAY_CS));
                gce.setAttribute("transparentColorIndex", "0");
                IIOMetadataNode apps = child(root, "ApplicationExtensions");
                IIOMetadataNode app = new IIOMetadataNode("ApplicationExtension");
                app.setAttribute("applicationID", "NETSCAPE");
                app.setAttribute("authenticationCode", "2.0");
                app.setUserObject(new byte[] {1, 0, 0}); // loop forever
                apps.appendChild(app);
                meta.setFromTree(fmt, root);
                writer.writeToSequence(new IIOImage(frame, null, meta), param);
            }
            writer.endWriteSequence();
        }
        writer.dispose();
    }

    static IIOMetadataNode child(IIOMetadataNode root, String name) {
        for (int i = 0; i < root.getLength(); i++) {
            if (root.item(i).getNodeName().equalsIgnoreCase(name)) return (IIOMetadataNode) root.item(i);
        }
        IIOMetadataNode n = new IIOMetadataNode(name);
        root.appendChild(n);
        return n;
    }
}
