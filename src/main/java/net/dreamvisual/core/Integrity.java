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

import java.io.InputStream;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Tells an unmodified, officially signed build of this jar apart from a self-built or tampered one.
 *
 * <p>The release pipeline signs the published jar with a private key that never leaves the maintainer's machine (see
 * {@code signing/} and the {@code signJar} Gradle task, both outside this repository's history). Anyone can still
 * read this source, modify it and build their own jar under the GPL-3.0 license this project is released under —
 * that is the point of the license, and nothing here tries to stop it. What this class detects is a jar that is
 * passed off as the official release but was not produced by that pipeline: a binary patch to this same compiled
 * jar invalidates its signature, because any byte changed anywhere in a signed entry breaks the per-entry digest
 * recorded at signing time, and so does an unsigned or self-signed rebuild made without the real private key.
 *
 * <p>This is a factual flag, not an enforcement mechanism: it does not block startup, does not disable features and
 * never throws. A server or the (closed-source, not in this repository) online backend can read {@link #official()}
 * to decide how much to trust a connecting client, the same way a code-signed desktop app lets Windows or macOS
 * tell the user whether the publisher is verified.
 */
public final class Integrity {
    private Integrity() {}

    /** SHA-256 of the DER-encoded release certificate, from {@code signing/dreamvisual-release.jks}. Not a secret:
     * this is the public half of the signing key, the same value {@code keytool -list -v} prints. */
    private static final String TRUSTED_FINGERPRINT =
            "0F549FE16E3EFD45958896FE6598D9805814B9CF08FFF9FF4211F17EA7D58A78";

    private static volatile Boolean official;
    private static volatile String fingerprint = "";

    /** Whether this running jar carries a valid signature matching the official release key. False for a self-built,
     * unsigned, re-signed or tampered jar; also false if the check itself could not run (e.g. not packaged as a
     * jar, as in a development run from class files). */
    public static boolean official() {
        if (official == null) check();
        return official;
    }

    /** The checked jar's signer certificate fingerprint (SHA-256, hex, uppercase), or "" if there is none. For
     * diagnostics and logs; not a secret. */
    public static String fingerprint() {
        if (official == null) check();
        return fingerprint;
    }

    private static synchronized void check() {
        if (official != null) return;
        boolean ok = false;
        String fp = "";
        try {
            String path = Integrity.class
                    .getProtectionDomain()
                    .getCodeSource()
                    .getLocation()
                    .toURI()
                    .getPath();
            if (path != null && path.endsWith(".jar")) {
                String self = Integrity.class.getName().replace('.', '/') + ".class";
                try (JarFile jar = new JarFile(path, true)) {
                    JarEntry entry = jar.getJarEntry(self);
                    if (entry != null) {
                        try (InputStream in = jar.getInputStream(entry)) {
                            byte[] buf = new byte[8192];
                            while (in.read(buf) != -1) {
                                // the whole entry has to be read before the JDK fills in its certificates
                            }
                        }
                        Certificate[] certs = entry.getCertificates();
                        if (certs != null && certs.length > 0) {
                            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
                            byte[] digest = sha256.digest(certs[0].getEncoded());
                            StringBuilder sb = new StringBuilder(digest.length * 2);
                            for (byte b : digest) sb.append(String.format("%02X", b));
                            fp = sb.toString();
                            ok = TRUSTED_FINGERPRINT.equals(fp);
                        }
                    }
                }
            }
        } catch (Exception ignored) {
            // not running from a jar, no certificates, or a broken signature: treat as unverified, never fail init
        }
        fingerprint = fp;
        official = ok;
    }
}
