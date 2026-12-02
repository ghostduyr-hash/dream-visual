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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;

/**
 * The player's own sounds: .mp3, .ogg and .wav files in config/dreamvisual/sounds/&lt;kind&gt;, sorted by name (a
 * leading number orders them: "1 killing spree.mp3", "2 dominating.mp3"...). They are decoded once, off the game
 * thread, and played through Java's own audio line, at the game's master volume.
 */
public final class OwnSounds {
    private static final Pattern LEADING = Pattern.compile("^(\\d+)");

    private final Path folder;
    private volatile List<Decoded> sounds = List.of();
    private long stamp = -1L;
    private boolean loading;

    public OwnSounds(String kind) {
        this.folder = FabricLoader.getInstance()
                .getConfigDir()
                .resolve("dreamvisual")
                .resolve("sounds")
                .resolve(kind);
    }

    public Path folder() {
        try {
            Files.createDirectories(this.folder);
        } catch (IOException ignored) {
        }
        return this.folder;
    }

    /** The files found, decoded and ready, in order. */
    public List<Decoded> list() {
        return this.sounds;
    }

    /** Looks at the folder again when it changed (a file put in or taken out); cheap, call it now and then. */
    public void refresh() {
        long now;
        try {
            if (!Files.isDirectory(this.folder)) {
                if (!this.sounds.isEmpty()) this.sounds = List.of();
                return;
            }
            now = Files.getLastModifiedTime(this.folder).toMillis();
        } catch (IOException e) {
            return;
        }
        if (now == this.stamp || this.loading) return;
        this.stamp = now;
        this.loading = true;
        CompletableFuture.runAsync(() -> {
            List<Decoded> out = new ArrayList<>();
            try (Stream<Path> s = Files.list(this.folder)) {
                List<Path> files = new ArrayList<>(s.filter(OwnSounds::audio).toList());
                files.sort(OwnSounds::order);
                for (Path p : files) {
                    try {
                        Decoded d = decode(p);
                        if (d != null) out.add(d);
                    } catch (Exception | LinkageError e) {
                        System.err.println("[DreamVisual] sound " + p.getFileName() + ": " + e);
                    }
                }
            } catch (IOException ignored) {
            }
            this.sounds = List.copyOf(out);
            this.loading = false;
        });
    }

    private static boolean audio(Path p) {
        String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
        return Files.isRegularFile(p) && (n.endsWith(".mp3") || n.endsWith(".ogg") || n.endsWith(".wav"));
    }

    private static int order(Path a, Path b) {
        String x = a.getFileName().toString(), y = b.getFileName().toString();
        Matcher mx = LEADING.matcher(x), my = LEADING.matcher(y);
        if (mx.find() && my.find()) {
            int c = Long.compare(Long.parseLong(mx.group(1)), Long.parseLong(my.group(1)));
            if (c != 0) return c;
        }
        return x.compareToIgnoreCase(y);
    }

    // ------------------------------------------------------------------ decoding

    public record Decoded(String name, byte[] pcm, AudioFormat format) {}

    static Decoded decode(Path p) throws Exception {
        String file = p.getFileName().toString();
        String name = file.substring(0, file.lastIndexOf('.'));
        String low = file.toLowerCase(Locale.ROOT);
        if (low.endsWith(".mp3")) return mp3(name, Files.readAllBytes(p));
        if (low.endsWith(".ogg")) return ogg(name, Files.readAllBytes(p));
        try (AudioInputStream in = AudioSystem.getAudioInputStream(p.toFile())) {
            AudioFormat f = in.getFormat();
            AudioFormat pcm = new AudioFormat(f.getSampleRate(), 16, f.getChannels(), true, false);
            try (AudioInputStream conv = AudioSystem.getAudioInputStream(pcm, in)) {
                return new Decoded(name, conv.readAllBytes(), pcm);
            }
        }
    }

    private static Decoded mp3(String name, byte[] data) throws Exception {
        InputStream in = new ByteArrayInputStream(data);
        javazoom.jl.decoder.Bitstream bits = new javazoom.jl.decoder.Bitstream(in);
        javazoom.jl.decoder.Decoder dec = new javazoom.jl.decoder.Decoder();
        ByteArrayOutputStream out = new ByteArrayOutputStream(data.length * 10);
        int rate = 44100, channels = 2;
        try {
            for (javazoom.jl.decoder.Header h; (h = bits.readFrame()) != null; ) {
                javazoom.jl.decoder.SampleBuffer buf = (javazoom.jl.decoder.SampleBuffer) dec.decodeFrame(h, bits);
                rate = buf.getSampleFrequency();
                channels = buf.getChannelCount();
                short[] s = buf.getBuffer();
                for (int i = 0, n = buf.getBufferLength(); i < n; i++) {
                    out.write(s[i] & 0xFF);
                    out.write((s[i] >> 8) & 0xFF);
                }
                bits.closeFrame();
            }
        } finally {
            bits.close();
        }
        if (out.size() == 0) return null;
        return new Decoded(name, out.toByteArray(), new AudioFormat(rate, 16, channels, true, false));
    }

    private static Decoded ogg(String name, byte[] data) {
        ByteBuffer src = org.lwjgl.system.MemoryUtil.memAlloc(data.length);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            src.put(data).flip();
            IntBuffer ch = stack.mallocInt(1), rate = stack.mallocInt(1);
            ShortBuffer pcm = STBVorbis.stb_vorbis_decode_memory(src, ch, rate);
            if (pcm == null) return null;
            try {
                ByteBuffer bytes = ByteBuffer.allocate(pcm.remaining() * 2).order(ByteOrder.LITTLE_ENDIAN);
                bytes.asShortBuffer().put(pcm);
                return new Decoded(name, bytes.array(), new AudioFormat(rate.get(0), 16, ch.get(0), true, false));
            } finally {
                org.lwjgl.system.MemoryUtil.memFree(pcm);
            }
        } finally {
            org.lwjgl.system.MemoryUtil.memFree(src);
        }
    }

    // ------------------------------------------------------------------ playing

    /** Plays a sound at volume 0..1 (times the game's master volume), off the game thread. */
    public static void play(Decoded d, float volume) {
        Minecraft mc = Minecraft.getInstance();
        float master = mc.options.getSoundSourceVolume(SoundSource.MASTER);
        float v = Math.max(0.0F, Math.min(1.0F, volume * master));
        if (v <= 0.0F) return;
        CompletableFuture.runAsync(() -> {
            try {
                Clip clip = AudioSystem.getClip();
                clip.open(d.format(), d.pcm(), 0, d.pcm().length);
                if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                    FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                    float db = (float) (20.0 * Math.log10(Math.max(v, 0.0001F)));
                    gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
                }
                clip.addLineListener(e -> {
                    if (e.getType() == LineEvent.Type.STOP) clip.close();
                });
                clip.start();
            } catch (Exception e) {
                System.err.println("[DreamVisual] sound " + d.name() + ": " + e);
            }
        });
    }
}
