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
package net.dreamvisual.helper;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.dreamvisual.core.Category;
import net.dreamvisual.core.Lang;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Setting;
import net.dreamvisual.hud.Toasts;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.system.MemoryStack;

/**
 * Replay, like NVIDIA's Instant Replay: the last minutes of play are always being recorded, and a key saves them as
 * an .mp4. FFmpeg (set up by the Dream Visual launcher) takes the game's part of the screen straight from the graphics
 * card (Desktop Duplication) and encodes it there (NVENC, AMF; the processor only as the last resort), so the game
 * keeps its frame rate. It writes ten-second pieces in a ring; saving joins the newest ones. The sound of the computer
 * and the microphone come from a small helper (dvaudio.exe, WASAPI) through a pipe.
 */
public final class Replay extends Module {
    private static final String NO_SOUND = "Без звука";
    private static final String GAME = "Только игра";
    private static final String GAME_MIC = "Игра + микрофон";
    private static final String MIC = "Только микрофон";
    private static final int PIECE = 10; // seconds in each piece of the ring

    public final Setting.Num minutes =
            this.add(new Setting.Num("minutes", "Сколько хранить", 5.0, 1.0, 10.0, 1.0, " мин"));
    public final Setting.Mode fps = this.add(new Setting.Mode("fps", "Кадров в секунду", "120", "120", "60", "30"));
    public final Setting.Mode quality =
            this.add(new Setting.Mode("quality", "Качество", "Высокое", "Высокое", "Среднее", "Низкое"));
    public final Setting.Mode sound = this.add(new Setting.Mode("sound", "Звук", GAME, NO_SOUND, GAME, GAME_MIC, MIC));
    public final Setting.Num micVolume = this.add(
                    new Setting.Num("mic_volume", "Громкость микрофона", 100.0, 0.0, 200.0, 5.0, "%"))
            .showIf(() -> this.sound.is(GAME_MIC) || this.sound.is(MIC));
    public final Setting.Key key = this.add(new Setting.Key("save_key", "Клавиша сохранения"));
    public final Setting.Action saveNow =
            this.add(new Setting.Action("save", "Сохранить повтор", () -> this.status(), this::save));
    public final Setting.Action folder = this.add(new Setting.Action(
            "folder", "Папка с повторами", "Открыть", () -> Util.getPlatform().openPath(this.outDir())));

    private Process ffmpeg, audio;
    private String running = "";
    private String encoder; // the first one that works here, found once
    private boolean probing, saving, warned;
    /** When a failed FFmpeg download is tried again (0: not waiting). */
    private volatile long retryAt;

    private int checkIn;
    private long startedAt;
    private final ArrayDeque<String> log = new ArrayDeque<>();

    public Replay() {
        super(
                "replay",
                "Повтор",
                "Последние минуты игры всегда пишутся; клавиша сохраняет их в .mp4, как повтор у NVIDIA",
                Category.UTILITY,
                false);
        this.key.set(GLFW.GLFW_KEY_F8);
        Runtime.getRuntime().addShutdownHook(new Thread(this::stop));
    }

    private String status() {
        if (this.saving) return Lang.tr("Сохраняю…");
        if (this.ffmpeg != null && this.ffmpeg.isAlive()) {
            long secs =
                    Math.min((System.currentTimeMillis() - this.startedAt) / 1000L, (long) (this.minutes.get() * 60));
            return Lang.tr("Сохранить") + " (" + secs / 60 + ":" + String.format(Locale.ROOT, "%02d", secs % 60) + ")";
        }
        return Lang.tr("Сохранить");
    }

    // ------------------------------------------------------------------ where things are

    private Path gameDir() {
        return Minecraft.getInstance().gameDirectory.toPath();
    }

    private Path outDir() {
        Path p = this.gameDir().resolve("replays");
        try {
            Files.createDirectories(p);
        } catch (IOException ignored) {
        }
        return p;
    }

    private Path ringDir() {
        return this.gameDir().resolve("replays").resolve(".buffer");
    }

    /** ffmpeg.exe: where the launcher says, or its usual place, or one on the PATH. */
    private static Path ffmpegExe() {
        String told = System.getProperty("dreamvisual.ffmpeg");
        if (told != null && Files.isRegularFile(Path.of(told))) return Path.of(told);
        String appData = System.getenv("APPDATA");
        if (appData != null) {
            Path p = Path.of(appData, ".dreamvisual", "runtime", "ffmpeg", "ffmpeg.exe");
            if (Files.isRegularFile(p)) return p;
        }
        String path = System.getenv("PATH");
        if (path != null) {
            for (String d : path.split(File.pathSeparator)) {
                Path p = Path.of(d.trim(), "ffmpeg.exe");
                if (Files.isRegularFile(p)) return p;
            }
        }
        return null;
    }

    /** The sound helper, put next to the ring from the mod's own files. */
    private Path audioExe() throws IOException {
        Path out = this.gameDir().resolve("replays").resolve(".bin").resolve("dvaudio.exe");
        Files.createDirectories(out.getParent());
        try (InputStream in = Replay.class.getResourceAsStream("/assets/dreamvisual/replay/dvaudio.exe")) {
            if (in == null) throw new IOException("dvaudio.exe is missing from the mod");
            byte[] data = in.readAllBytes();
            if (!Files.exists(out) || Files.size(out) != data.length) Files.write(out, data);
        }
        return out;
    }

    // ------------------------------------------------------------------ the game's part of the screen

    /** The monitor (its index for Desktop Duplication) and the game's rectangle on it, in pixels. */
    private record Area(int output, int x, int y, int w, int h) {}

    private static Area area() {
        long win = Minecraft.getInstance().getWindow().handle();
        try (MemoryStack st = MemoryStack.stackPush()) {
            var wx = st.mallocInt(1);
            var wy = st.mallocInt(1);
            var fw = st.mallocInt(1);
            var fh = st.mallocInt(1);
            GLFW.glfwGetWindowPos(win, wx, wy);
            GLFW.glfwGetFramebufferSize(win, fw, fh);
            PointerBuffer monitors = GLFW.glfwGetMonitors();
            if (monitors == null) return null;
            long full = GLFW.glfwGetWindowMonitor(win);
            int cx = wx.get(0) + fw.get(0) / 2, cy = wy.get(0) + fh.get(0) / 2;
            for (int i = 0; i < monitors.limit(); i++) {
                long m = monitors.get(i);
                var mx = st.mallocInt(1);
                var my = st.mallocInt(1);
                GLFW.glfwGetMonitorPos(m, mx, my);
                GLFWVidMode mode = GLFW.glfwGetVideoMode(m);
                if (mode == null) continue;
                boolean inside = cx >= mx.get(0)
                        && cy >= my.get(0)
                        && cx < mx.get(0) + mode.width()
                        && cy < my.get(0) + mode.height();
                if (full == m || (full == 0L && inside)) {
                    if (full == m) return new Area(i, 0, 0, mode.width() & ~1, mode.height() & ~1);
                    int x = Math.max(0, wx.get(0) - mx.get(0)), y = Math.max(0, wy.get(0) - my.get(0));
                    int w = Math.min(fw.get(0), mode.width() - x) & ~1, h = Math.min(fh.get(0), mode.height() - y) & ~1;
                    if (w < 64 || h < 64) return null;
                    return new Area(i, x, y, w, h);
                }
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ running

    @Override
    protected void onEnable() {
        this.warned = false;
        this.checkIn = 0;
    }

    @Override
    protected void onDisable() {
        this.stop();
        deleteRing(this.ringDir());
    }

    @Override
    public void tick() {
        if (--this.checkIn > 0) return;
        this.checkIn = 20;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() == null) return;
        Path exe = ffmpegExe();
        if (exe == null) {
            if (!this.warned) {
                this.warned = true;
                // started by the launcher: it fetches FFmpeg in the background now, and recording starts by itself
                boolean coming = System.getProperty("dreamvisual.ffmpeg") != null;
                if (!coming && FfmpegFetch.target() != null) {
                    // another launcher (Lunar Client, say): the mod fetches it itself, once
                    Toasts.setting(Lang.tr("Повтор: скачиваю FFmpeg (около 100 МБ), запись начнётся сама"), true);
                    CompletableFuture.runAsync(() -> {
                        try {
                            FfmpegFetch.fetch();
                        } catch (Exception e) {
                            System.err.println("[DreamVisual] FFmpeg download failed: " + e);
                            Minecraft.getInstance()
                                    .execute(() -> Toasts.setting(
                                            Lang.tr("Повтор: не удалось скачать FFmpeg — проверь интернет"), false));
                            // try again a minute later
                            this.retryAt = System.currentTimeMillis() + 60_000L;
                        }
                    });
                } else {
                    Toasts.setting(
                            coming
                                    ? Lang.tr("Повтор: лаунчер скачивает FFmpeg, запись начнётся сама")
                                    : Lang.tr("Повтор: нужен FFmpeg — запусти игру через лаунчер Dream Visual"),
                            coming);
                }
            } else if (this.retryAt > 0 && System.currentTimeMillis() > this.retryAt) {
                this.retryAt = 0;
                this.warned = false;
            }
            return;
        }
        if (this.encoder == null) {
            if (!this.probing) {
                this.probing = true;
                CompletableFuture.runAsync(() -> {
                    this.encoder = probe(exe);
                    this.probing = false;
                });
            }
            return;
        }
        Area a = area();
        if (a == null) return;
        // what the recording is made of: when any of it changes (the window moved, a setting), it starts again
        String wanted = a + "|" + this.fps.get() + "|" + this.quality.get() + "|" + this.sound.get() + "|"
                + this.micVolume.get() + "|" + this.minutes.get() + "|" + this.encoder;
        boolean alive = this.ffmpeg != null && this.ffmpeg.isAlive();
        if (alive && wanted.equals(this.running)) return;
        if (!alive && this.ffmpeg != null && wanted.equals(this.running)) {
            System.err.println("[DreamVisual] replay: ffmpeg stopped: " + String.join(" | ", this.log));
            Toasts.setting(Lang.tr("Повтор: запись остановилась, запускаю снова"), false);
        }
        this.stop();
        this.start(exe, a, wanted);
    }

    private int bitrate() {
        int base =
                switch (this.quality.get()) {
                    case "Низкое" -> 15;
                    case "Среднее" -> 30;
                    default -> 50;
                };
        // the rate is for 120 frames a second at 1080p: fewer frames or a smaller window need less
        Area a = area();
        double pixels = a == null ? 1.0 : (a.w() * (double) a.h()) / (1920.0 * 1080.0);
        double frames = Integer.parseInt(this.fps.get()) / 120.0;
        return (int) Math.max(4, Math.round(base * Math.max(0.35, pixels) * Math.max(0.5, frames)));
    }

    private void start(Path exe, Area a, String signature) {
        try {
            Path ring = this.ringDir();
            deleteRing(ring);
            Files.createDirectories(ring);
            int f = Integer.parseInt(this.fps.get());
            int pieces = (int) Math.ceil(this.minutes.get() * 60.0 / PIECE) + 2;
            boolean withSound = !this.sound.is(NO_SOUND);
            List<String> cmd = new ArrayList<>(List.of(exe.toString(), "-hide_banner", "-loglevel", "warning", "-y"));
            cmd.addAll(List.of(
                    "-f",
                    "lavfi",
                    "-i",
                    String.format(
                            Locale.ROOT,
                            "ddagrab=output_idx=%d:framerate=%d:video_size=%dx%d:offset_x=%d:offset_y=%d:draw_mouse=0",
                            a.output(),
                            f,
                            a.w(),
                            a.h(),
                            a.x(),
                            a.y())));
            if (withSound) {
                cmd.addAll(List.of("-f", "s16le", "-ar", "48000", "-ac", "2", "-i", "pipe:0"));
            }
            int mbps = this.bitrate();
            String rate = mbps + "M";
            switch (this.encoder) {
                case "h264_nvenc" ->
                    // the encoders take the captured frames on the card as they are and turn them into 4:2:0 there
                    cmd.addAll(List.of(
                            "-c:v",
                            "h264_nvenc",
                            "-preset",
                            "p4",
                            "-rc",
                            "cbr",
                            "-b:v",
                            rate,
                            "-maxrate",
                            rate,
                            "-bufsize",
                            mbps * 2 + "M"));
                case "h264_amf" ->
                    cmd.addAll(List.of(
                            "-c:v", "h264_amf", "-quality", "speed", "-rc", "cbr", "-b:v", rate, "-maxrate", rate));
                default ->
                    cmd.addAll(List.of(
                            "-vf",
                            "hwdownload,format=bgra",
                            "-c:v",
                            "libx264",
                            "-preset",
                            "ultrafast",
                            "-tune",
                            "zerolatency",
                            "-pix_fmt",
                            "yuv420p",
                            "-b:v",
                            rate,
                            "-maxrate",
                            rate,
                            "-bufsize",
                            mbps * 2 + "M"));
            }
            // a key frame every second, so each piece starts cleanly
            cmd.addAll(List.of("-g", String.valueOf(f), "-bf", "0"));
            if (withSound) cmd.addAll(List.of("-c:a", "aac", "-b:a", "160k"));
            cmd.addAll(List.of(
                    "-f",
                    "segment",
                    "-segment_time",
                    String.valueOf(PIECE),
                    "-segment_wrap",
                    String.valueOf(pieces),
                    "-reset_timestamps",
                    "1",
                    "-segment_format",
                    "mpegts",
                    ring.resolve("piece%03d.ts").toString()));
            ProcessBuilder pb = new ProcessBuilder(cmd).redirectOutput(ProcessBuilder.Redirect.DISCARD);
            this.ffmpeg = pb.start();
            this.drain(this.ffmpeg.getErrorStream(), "ffmpeg");
            if (withSound) {
                List<String> acmd = new ArrayList<>(List.of(this.audioExe().toString()));
                if (!this.sound.is(MIC)) acmd.add("--game");
                if (this.sound.is(GAME_MIC) || this.sound.is(MIC)) {
                    acmd.add("--mic");
                    acmd.add("--mic-volume");
                    acmd.add(String.format(Locale.ROOT, "%.2f", this.micVolume.get() / 100.0));
                }
                this.audio = new ProcessBuilder(acmd).start();
                this.drain(this.audio.getErrorStream(), "dvaudio");
                pipe(this.audio.getInputStream(), this.ffmpeg.getOutputStream());
            }
            this.running = signature;
            this.startedAt = System.currentTimeMillis();
        } catch (IOException | RuntimeException e) {
            System.err.println("[DreamVisual] replay: " + e);
            this.stop();
            this.running = signature;
        }
    }

    private void stop() {
        if (this.audio != null) {
            this.audio.destroy();
            this.audio = null;
        }
        if (this.ffmpeg != null) {
            this.ffmpeg.destroy();
            try {
                this.ffmpeg.waitFor(2, java.util.concurrent.TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
            }
            this.ffmpeg = null;
        }
        this.running = "";
    }

    /** Keeps the last lines a process wrote, for the log when it stops. */
    private void drain(InputStream err, String who) {
        Thread t = new Thread(
                () -> {
                    try (BufferedReader r = new BufferedReader(new InputStreamReader(err, StandardCharsets.UTF_8))) {
                        for (String line; (line = r.readLine()) != null; ) {
                            synchronized (this.log) {
                                this.log.addLast(who + ": " + line);
                                while (this.log.size() > 12) this.log.removeFirst();
                            }
                        }
                    } catch (IOException ignored) {
                    }
                },
                "Dream Visual replay " + who);
        t.setDaemon(true);
        t.start();
    }

    private static void pipe(InputStream from, OutputStream to) {
        Thread t = new Thread(
                () -> {
                    byte[] buf = new byte[19200];
                    try (from;
                            to) {
                        for (int n; (n = from.read(buf)) > 0; ) {
                            to.write(buf, 0, n);
                            to.flush();
                        }
                    } catch (IOException ignored) {
                    }
                },
                "Dream Visual replay sound");
        t.setDaemon(true);
        t.start();
    }

    /** The first encoder that works on this computer: the graphics card's, else the processor's. */
    private static String probe(Path exe) {
        for (String enc : new String[] {"h264_nvenc", "h264_amf", "libx264"}) {
            List<String> cmd = new ArrayList<>(List.of(
                    exe.toString(),
                    "-hide_banner",
                    "-loglevel",
                    "error",
                    "-f",
                    "lavfi",
                    "-i",
                    "ddagrab=output_idx=0:framerate=30:video_size=256x256",
                    "-frames:v",
                    "10"));
            if (enc.equals("libx264")) cmd.addAll(List.of("-vf", "hwdownload,format=bgra", "-pix_fmt", "yuv420p"));
            cmd.addAll(List.of("-c:v", enc, "-f", "null", "-"));
            try {
                Process p = new ProcessBuilder(cmd)
                        .redirectErrorStream(true)
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .start();
                if (p.waitFor(15, java.util.concurrent.TimeUnit.SECONDS) && p.exitValue() == 0) {
                    System.out.println("[DreamVisual] replay: encoding with " + enc);
                    return enc;
                }
                p.destroyForcibly();
            } catch (IOException | InterruptedException ignored) {
            }
        }
        return "libx264";
    }

    // ------------------------------------------------------------------ saving

    /** Called for every key the player presses in the game. */
    public void pressed(int code) {
        if (this.enabled() && this.key.bound() && code == this.key.code()) this.save();
    }

    public void save() {
        Path exe = ffmpegExe();
        if (!this.enabled() || exe == null || this.saving) return;
        if (this.ffmpeg == null || !this.ffmpeg.isAlive()) {
            Toasts.setting(Lang.tr("Повтор ещё не пишется"), false);
            return;
        }
        this.saving = true;
        Toasts.setting(Lang.tr("Сохраняю повтор…"), true);
        Path ring = this.ringDir();
        int keep = (int) Math.ceil(this.minutes.get() * 60.0 / PIECE) + 1;
        boolean withSound = !this.sound.is(NO_SOUND);
        Path out = this.outDir()
                .resolve("Replay " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss"))
                        + ".mp4");
        CompletableFuture.runAsync(() -> {
            Path work = null;
            try {
                // the newest pieces, oldest first, read where they are: the ring holds one piece more than is kept, and
                // that
                // oldest one is the next to be overwritten, so joining them (a few seconds) never races the recording
                List<Path> pieces;
                try (Stream<Path> s = Files.list(ring)) {
                    pieces = new ArrayList<>(
                            s.filter(p -> p.toString().endsWith(".ts")).toList());
                }
                pieces.sort(Comparator.comparingLong(Replay::modified));
                if (pieces.size() > keep) pieces = pieces.subList(pieces.size() - keep, pieces.size());
                if (pieces.isEmpty()) throw new IOException("nothing recorded yet");
                work = Files.createTempDirectory(this.outDir().resolve(".bin").getParent(), ".save");
                StringBuilder list = new StringBuilder();
                for (Path p : pieces) {
                    list.append("file '")
                            .append(p.toString().replace("\\", "/").replace("'", "'\\''"))
                            .append("'\n");
                }
                Path listFile = work.resolve("list.txt");
                Files.writeString(listFile, list.toString());
                List<String> cmd = new ArrayList<>(List.of(
                        exe.toString(),
                        "-hide_banner",
                        "-loglevel",
                        "error",
                        "-y",
                        "-f",
                        "concat",
                        "-safe",
                        "0",
                        "-i",
                        listFile.toString(),
                        "-c",
                        "copy"));
                if (withSound) cmd.addAll(List.of("-bsf:a", "aac_adtstoasc"));
                // no faststart: moving the index to the front rewrites the whole file, a minute on a hard disk
                Path part = out.resolveSibling(out.getFileName() + ".part");
                cmd.addAll(List.of("-f", "mp4", part.toString()));
                Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
                String err = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
                if (p.waitFor() != 0 || !Files.exists(part)) throw new IOException(err);
                Files.move(part, out, StandardCopyOption.REPLACE_EXISTING);
                long mb = Files.size(out) / (1024 * 1024);
                Minecraft.getInstance()
                        .execute(() -> Toasts.setting(
                                Lang.tr("Повтор сохранён") + ": " + out.getFileName() + " (" + mb + " МБ)", true));
            } catch (IOException | InterruptedException | RuntimeException e) {
                System.err.println("[DreamVisual] replay save: " + e);
                Minecraft.getInstance().execute(() -> Toasts.setting(Lang.tr("Не удалось сохранить повтор"), false));
            } finally {
                if (work != null) deleteRing(work);
                this.saving = false;
            }
        });
    }

    private static long modified(Path p) {
        try {
            return Files.getLastModifiedTime(p).toMillis();
        } catch (IOException e) {
            return 0L;
        }
    }

    private static void deleteRing(Path dir) {
        if (!Files.isDirectory(dir)) return;
        try (Stream<Path> s = Files.list(dir)) {
            for (Path p : s.toList()) Files.deleteIfExists(p);
            Files.deleteIfExists(dir);
        } catch (IOException ignored) {
        }
    }
}
