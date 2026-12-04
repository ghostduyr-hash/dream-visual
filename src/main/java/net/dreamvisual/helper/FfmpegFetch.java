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

import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * FFmpeg for Replay when the game was not started by the Dream Visual launcher (Lunar Client, another launcher): the
 * same build the launcher fetches (GyanD's essentials build, checked by its SHA-256), put where the launcher keeps it
 * (%APPDATA%\.dreamvisual\runtime\ffmpeg\ffmpeg.exe), so the two share one copy.
 */
final class FfmpegFetch {
    private static final String VERSION = "9.1";
    private static final String URL = "https://github.com/GyanD/codexffmpeg/releases/download/" + VERSION + "/ffmpeg-"
            + VERSION + "-essentials_build.zip";
    private static final String SHA256 = "b9bbbb3acece000cbeec994f856649354e52c773807841e78908374b24d658fd";

    private FfmpegFetch() {}

    static Path target() {
        String appData = System.getenv("APPDATA");
        return appData == null ? null : Path.of(appData, ".dreamvisual", "runtime", "ffmpeg", "ffmpeg.exe");
    }

    /** Downloads, checks and unpacks ffmpeg.exe; returns it, or throws why not. Slow: call it off the game thread. */
    static Path fetch() throws Exception {
        Path exe = target();
        if (exe == null) throw new IllegalStateException("no APPDATA");
        if (Files.isRegularFile(exe)) return exe;
        Files.createDirectories(exe.getParent());
        Path zip = exe.resolveSibling("ffmpeg.zip.part");
        HttpClient http = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(20))
                .build();
        HttpResponse<Path> res = http.send(
                HttpRequest.newBuilder(URI.create(URL))
                        .header("User-Agent", "DreamVisual")
                        .timeout(Duration.ofMinutes(15))
                        .build(),
                HttpResponse.BodyHandlers.ofFile(zip));
        try {
            if (res.statusCode() != 200) throw new IllegalStateException("HTTP " + res.statusCode());
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            try (InputStream in = Files.newInputStream(zip)) {
                byte[] buf = new byte[1 << 16];
                for (int n; (n = in.read(buf)) > 0; ) sha.update(buf, 0, n);
            }
            if (!HexFormat.of().formatHex(sha.digest()).equalsIgnoreCase(SHA256))
                throw new IllegalStateException("hash mismatch");
            Path part = exe.resolveSibling("ffmpeg.exe.part");
            try (ZipInputStream z = new ZipInputStream(Files.newInputStream(zip))) {
                for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                    if (!e.isDirectory() && e.getName().replace('\\', '/').endsWith("/bin/ffmpeg.exe")) {
                        try (OutputStream out = Files.newOutputStream(part)) {
                            z.transferTo(out);
                        }
                        Files.move(part, exe, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                        return exe;
                    }
                }
            }
            throw new IllegalStateException("ffmpeg.exe is not in the archive");
        } finally {
            Files.deleteIfExists(zip);
        }
    }
}
