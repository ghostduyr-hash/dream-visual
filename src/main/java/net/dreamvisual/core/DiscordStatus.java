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
package net.dreamvisual.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.EOFException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.dreamvisual.DreamVisual;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

/**
 * The player's Discord profile shows that they play with Dream Visual: our logo, the version, the server (or single player)
 * and the time in it. It is Discord's own local protocol (the Discord app's pipe on this PC); nothing goes to our server.
 * The Application ID comes with the online part of the mod; a build without it shows no status.
 */
public final class DiscordStatus extends Module {
    /**
     * Dream Visual's own Discord application: its name, "Dream Visual", is the first line of the status. Used when the
     * online part does not give one; -Ddream.discord.app=<id> overrides both (for testing another application).
     */
    static final String APP_ID = "1577396957431857263";

    /** Where the spinning logo GIFs (tools/DiscordLogo.java renders them) are served from: the public repository. */
    private static final String LOGO_URL =
            "https://raw.githubusercontent.com/ghostduyr-hash/dream-visual/main/discord/logo-";

    private static final String[] COLOUR_NAMES = {
        "Фиолетовый",
        "Синий",
        "Голубой",
        "Бирюзовый",
        "Зелёный",
        "Жёлтый",
        "Оранжевый",
        "Красный",
        "Розовый",
        "Белый",
        "Золотой",
        "Радуга"
    };
    private static final String[] COLOUR_IDS = {
        "violet", "blue", "cyan", "teal", "green", "yellow", "orange", "red", "pink", "white", "gold", "rainbow"
    };

    private static final String TIME_GAME = "С запуска игры";
    private static final String TIME_SERVER = "На текущем сервере";
    private static final String TIME_TOTAL = "Всего наиграно";
    private static final String TIME_NONE = "Не показывать";

    private final Setting.Mode logo =
            this.add(new Setting.Mode("logo_color", "Цвет логотипа", "Фиолетовый", COLOUR_NAMES));
    private final Setting.Mode time =
            this.add(new Setting.Mode("time", "Время", TIME_SERVER, TIME_GAME, TIME_SERVER, TIME_TOTAL, TIME_NONE));
    private final Setting.Bool nick = this.add(new Setting.Bool("nick", "Показывать ник", true));
    private final Setting.Bool server = this.add(new Setting.Bool("server", "Показывать сервер", true));
    private final Setting.Bool numericIp = this.add(new Setting.Bool("numeric_ip", "Показывать цифровые IP", false))
            .showIf(this.server::on);
    /** Seconds played in worlds and on servers, over all sessions, for "Всего наиграно". */
    private final Setting.Num played = this.add(new Setting.Num("played_total", "Наиграно", 0.0, 0.0, 1.0E9, 1.0, " с"))
            .showIf(() -> false);

    private volatile String wanted = ""; // the activity to show, as JSON; "" = none
    private volatile boolean running;
    private String where = "";
    private long since = System.currentTimeMillis() / 1000;
    private final long launched = System.currentTimeMillis() / 1000;
    private long lastCount = System.currentTimeMillis();
    private int ticks;

    public DiscordStatus() {
        super(
                "discord_status",
                "Статус в Discord",
                "Статус в профиле Discord: вращающийся 3D-логотип Dream Visual в выбранном цвете, твой ник, сервер и время",
                Category.UTILITY,
                true);
    }

    @Override
    protected void onEnable() {
        this.where = "";
        if (this.running) return;
        this.running = true;
        Thread.ofVirtual().name("dream-discord").start(this::loop);
    }

    @Override
    protected void onDisable() {
        this.running = false;
    }

    @Override
    public void tick() {
        if (!this.running) this.onEnable(); // on by default: the first tick starts the line
        if (++this.ticks % 40 != 0) return; // every two seconds is plenty
        Minecraft mc = Minecraft.getInstance();
        long nowMs = System.currentTimeMillis();
        // count the time played in a world, for "Всего наиграно"
        if (mc.level != null) this.played.set(this.played.get() + (nowMs - this.lastCount) / 1000.0);
        this.lastCount = nowMs;
        String now;
        String place; // the third line: the server, or where the player is
        if (mc.level == null) {
            now = "menu";
            place = "В главном меню";
        } else if (mc.hasSingleplayerServer()) {
            now = "single";
            place = "Одиночная игра";
        } else {
            ServerData d = mc.getCurrentServer();
            String host = d == null ? "" : shownHost(d.ip, this.numericIp.on());
            now = "server:" + host;
            place = !this.server.on() || host.isEmpty() ? "Играет на сервере" : host;
        }
        if (!now.equals(this.where)) {
            this.where = now;
            this.since = nowMs / 1000;
        }
        long start =
                switch (this.time.get()) {
                    case TIME_GAME -> this.launched;
                    case TIME_TOTAL -> nowMs / 1000 - Math.round(this.played.get());
                    case TIME_NONE -> 0L;
                    default -> this.since;
                };
        String name = this.nick.on() ? mc.getUser().getName() : "";
        String colour = COLOUR_IDS[this.logo.index()];
        // the lines, joined for the Discord thread: nick, place, start of the timer, logo colour
        this.wanted = name + "\n" + place + "\n" + start + "\n" + colour;
    }

    /**
     * The server's address as the player typed it, without the port. A bare IP is shown only when the player asks for it
     * (it may be someone's home); a LAN address or an IPv6 one never.
     */
    static String shownHost(String ip, boolean numeric) {
        if (ip == null) return "";
        String h = ip.trim().toLowerCase(Locale.ROOT);
        if (h.startsWith("[")) return ""; // IPv6
        int colon = h.lastIndexOf(':');
        if (colon > 0) h = h.substring(0, colon);
        if (h.equals("localhost") || h.length() > 48) return "";
        if (h.matches("[0-9.]+")) {
            boolean lan = h.startsWith("10.")
                    || h.startsWith("192.168.")
                    || h.startsWith("127.")
                    || h.matches("172\\.(1[6-9]|2[0-9]|3[01])\\..*");
            return numeric && !lan ? h : "";
        }
        return h;
    }

    // ------------------------------------------------------------------ the Discord pipe, on its own thread

    private void loop() {
        String app = "";
        String invite = "";
        Pipe pipe = null;
        String shown = null;
        long nextTry = 0;
        while (this.running) {
            try {
                if (app.isEmpty() && System.currentTimeMillis() >= nextTry) {
                    String[] info = appInfo();
                    app = info[0];
                    invite = info[1];
                    nextTry = System.currentTimeMillis() + 10 * 60_000L; // no ID yet: ask again in a while
                }
                if (!app.isEmpty() && pipe == null && System.currentTimeMillis() >= nextTry) {
                    pipe = Pipe.open(app);
                    shown = null;
                    if (pipe == null) nextTry = System.currentTimeMillis() + 20_000; // Discord is not running
                }
                String want = this.wanted;
                if (pipe != null && !want.isEmpty() && !want.equals(shown)) {
                    pipe.send(1, activity(want, invite).toString());
                    pipe.drain();
                    shown = want;
                }
                if (pipe != null) pipe.drain(); // reads what Discord says, notices when it is gone
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                break;
            } catch (IOException | RuntimeException e) {
                if (pipe != null) pipe.close();
                pipe = null;
                nextTry = System.currentTimeMillis() + 20_000;
            }
        }
        if (pipe != null) pipe.close(); // the line closes: the status is gone
    }

    /** The application to show the status as: the test override, the online part's, or Dream Visual's own. */
    private static String[] appInfo() {
        String forced = System.getProperty("dream.discord.app", "");
        String[] online = Sync.discordInfo();
        String app = !forced.isEmpty() ? forced : !online[0].isEmpty() ? online[0] : APP_ID;
        return new String[] {app, online[1]};
    }

    /**
     * The status: Discord shows the application's name (Dream Visual) on top, then the nick, then the server, then the
     * timer; the big picture is the spinning 3D logo in the chosen colour.
     */
    private static JsonObject activity(String want, String invite) {
        String[] p = want.split("\n", -1);
        String version = FabricLoader.getInstance()
                .getModContainer(DreamVisual.ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse("");
        JsonObject act = new JsonObject();
        act.addProperty("type", 0);
        // Discord needs at least two characters in a line, and shows none of an empty one
        if (p[0].length() >= 2) act.addProperty("details", p[0]);
        if (p[1].length() >= 2) act.addProperty("state", p[1]);
        long start = Long.parseLong(p[2]);
        if (start > 0) {
            JsonObject stamps = new JsonObject();
            stamps.addProperty("start", start);
            act.add("timestamps", stamps);
        }
        JsonObject assets = new JsonObject();
        assets.addProperty("large_image", LOGO_URL + p[3] + ".gif");
        assets.addProperty("large_text", "Dream Visual " + version);
        act.add("assets", assets);
        JsonArray buttons = new JsonArray();
        buttons.add(button("Dream Visual", "https://github.com/ghostduyr-hash/dream-visual/releases/tag/launcher"));
        if (!invite.isEmpty()) buttons.add(button("Discord", invite));
        act.add("buttons", buttons);
        JsonObject args = new JsonObject();
        args.addProperty("pid", ProcessHandle.current().pid());
        args.add("activity", act);
        JsonObject cmd = new JsonObject();
        cmd.addProperty("cmd", "SET_ACTIVITY");
        cmd.add("args", args);
        cmd.addProperty("nonce", Long.toString(System.nanoTime()));
        return cmd;
    }

    private static JsonObject button(String label, String url) {
        JsonObject b = new JsonObject();
        b.addProperty("label", label);
        b.addProperty("url", url);
        return b;
    }

    /**
     * One connection to the Discord app: frames of [op, length, JSON], little-endian. Never blocks on a read: on Windows
     * a read waiting on the pipe would hold up every write on it, so it only reads what has already arrived.
     */
    private abstract static class Pipe {
        abstract void write(byte[] b) throws IOException;

        /** How many bytes can be read right now without waiting. */
        abstract int available() throws IOException;

        abstract void readFully(byte[] b) throws IOException;

        abstract void close();

        /** The pipe of a running Discord that accepted our application, or null. */
        static Pipe open(String app) {
            for (int i = 0; i < 10; i++) {
                Pipe p = connect(i);
                if (p == null) continue;
                try {
                    JsonObject hello = new JsonObject();
                    hello.addProperty("v", 1);
                    hello.addProperty("client_id", app);
                    p.send(0, hello.toString());
                    if (p.read(5000) == 1) return p; // READY
                } catch (IOException | RuntimeException ignored) {
                }
                p.close();
            }
            return null;
        }

        private static Pipe connect(int i) {
            try {
                if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win"))
                    return new WindowsPipe(new RandomAccessFile("\\\\.\\pipe\\discord-ipc-" + i, "rw"));
                Path sock = unixSocket(i);
                if (sock == null) return null;
                SocketChannel ch = SocketChannel.open(StandardProtocolFamily.UNIX);
                ch.connect(UnixDomainSocketAddress.of(sock));
                ch.configureBlocking(false);
                return new UnixPipe(ch);
            } catch (IOException | RuntimeException e) {
                return null;
            }
        }

        private static Path unixSocket(int i) {
            List<String> dirs = new ArrayList<>();
            for (String env : new String[] {"XDG_RUNTIME_DIR", "TMPDIR", "TMP", "TEMP"}) {
                String v = System.getenv(env);
                if (v != null && !v.isEmpty()) dirs.add(v);
            }
            dirs.add("/tmp");
            for (String d : dirs) {
                for (String sub : new String[] {"", "app/com.discordapp.Discord/", "snap.discord/"}) {
                    Path p = Path.of(d, sub + "discord-ipc-" + i);
                    if (Files.exists(p)) return p;
                }
            }
            return null;
        }

        void send(int op, String json) throws IOException {
            byte[] body = json.getBytes(StandardCharsets.UTF_8);
            ByteBuffer b = ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN);
            b.putInt(op).putInt(body.length).put(body);
            this.write(b.array());
        }

        private void await(int n, long until) throws IOException {
            while (this.available() < n) {
                if (System.currentTimeMillis() >= until) throw new IOException("Discord did not answer");
                try {
                    Thread.sleep(20);
                } catch (InterruptedException e) {
                    throw new IOException(e);
                }
            }
        }

        /** Reads one frame, waiting at most waitMs for it to start; returns its op, or -1 if nothing came. */
        int read(int waitMs) throws IOException {
            long until = System.currentTimeMillis() + waitMs;
            if (this.available() < 8) {
                if (waitMs <= 0) return -1;
                try {
                    this.await(8, until);
                } catch (IOException e) {
                    return -1;
                }
            }
            byte[] head = new byte[8];
            this.readFully(head);
            ByteBuffer b = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN);
            int op = b.getInt();
            int len = b.getInt();
            if (len < 0 || len > 1 << 20) throw new IOException("bad frame");
            this.await(len, System.currentTimeMillis() + 5000);
            this.readFully(new byte[len]);
            if (op == 2) throw new IOException("Discord closed the line"); // CLOSE
            return op;
        }

        /** Takes whatever Discord has sent so far. */
        void drain() throws IOException {
            while (this.available() >= 8) this.read(0);
        }
    }

    private static final class WindowsPipe extends Pipe {
        private final RandomAccessFile f;

        WindowsPipe(RandomAccessFile f) {
            this.f = f;
        }

        void write(byte[] b) throws IOException {
            this.f.write(b);
        }

        int available() throws IOException {
            return (int) Math.min(Integer.MAX_VALUE, this.f.length()); // a pipe's "length" is what waits to be read
        }

        void readFully(byte[] b) throws IOException {
            this.f.readFully(b);
        }

        void close() {
            try {
                this.f.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static final class UnixPipe extends Pipe {
        private final SocketChannel ch;
        private ByteBuffer got = ByteBuffer.allocate(0);

        UnixPipe(SocketChannel ch) {
            this.ch = ch;
        }

        void write(byte[] b) throws IOException {
            ByteBuffer buf = ByteBuffer.wrap(b);
            long until = System.currentTimeMillis() + 5000;
            while (buf.hasRemaining()) {
                if (this.ch.write(buf) == 0) {
                    if (System.currentTimeMillis() > until) throw new IOException("Discord is not reading");
                    Thread.onSpinWait();
                }
            }
        }

        int available() throws IOException {
            ByteBuffer more = ByteBuffer.allocate(8192);
            int n = this.ch.read(more);
            if (n < 0) throw new EOFException();
            if (n > 0) {
                more.flip();
                ByteBuffer all = ByteBuffer.allocate(this.got.remaining() + more.remaining());
                all.put(this.got).put(more).flip();
                this.got = all;
            }
            return this.got.remaining();
        }

        void readFully(byte[] b) throws IOException {
            if (this.available() < b.length) throw new EOFException();
            this.got.get(b);
        }

        void close() {
            try {
                this.ch.close();
            } catch (IOException ignored) {
            }
        }
    }
}
