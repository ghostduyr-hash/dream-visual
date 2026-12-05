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
package net.dreamvisual.discord;

import com.mojang.blaze3d.platform.NativeImage;
import com.sun.jna.Callback;
import com.sun.jna.Library;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.dreamvisual.core.Lang;
import net.dreamvisual.hud.Toasts;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Discord direct messages inside the game, through Discord's official Social SDK (its C library, called with JNA).
 * The player signs in once with Discord's own consent window ("Authorize"); the refresh token is kept in the config
 * folder, so later starts connect on their own. Friends, their status and the messages come from Discord itself:
 * nothing goes through a server of ours. Callbacks fire on the client thread, from {@link #tick}.
 */
public final class DiscordChat {
    private static final Logger LOGGER = LoggerFactory.getLogger("dreamvisual");
    private static final long APP_ID = 1577396957431857263L;
    private static final String DLL = "discord_partner_sdk.dll";

    // --------------------------------------------------------------- the C API

    @Structure.FieldOrder({"ptr", "size"})
    public static class DStr extends Structure implements Structure.ByValue {
        public Pointer ptr;
        public long size;
        private transient Memory keep;

        public DStr() {}

        DStr(String s) {
            byte[] b = s.getBytes(StandardCharsets.UTF_8);
            this.keep = new Memory(Math.max(1, b.length));
            this.keep.write(0, b, 0, b.length);
            this.ptr = this.keep;
            this.size = b.length;
        }

        String text() {
            if (this.ptr == null || this.size <= 0) return "";
            return new String(this.ptr.getByteArray(0, (int) this.size), StandardCharsets.UTF_8);
        }
    }

    /** A span of 8-byte handles (messages), passed by value. */
    @Structure.FieldOrder({"ptr", "size"})
    public static class Span extends Structure implements Structure.ByValue {
        public Pointer ptr;
        public long size;
    }

    public interface FreeFn extends Callback {
        void invoke(Pointer p);
    }

    public interface StatusCb extends Callback {
        void invoke(int status, int error, int detail, Pointer ud);
    }

    public interface AuthCb extends Callback {
        void invoke(Pointer result, DStr code, DStr redirect, Pointer ud);
    }

    public interface TokenCb extends Callback {
        void invoke(Pointer result, DStr access, DStr refresh, int type, int expires, DStr scopes, Pointer ud);
    }

    public interface ResultCb extends Callback {
        void invoke(Pointer result, Pointer ud);
    }

    public interface IdCb extends Callback {
        void invoke(long id, Pointer ud);
    }

    public interface RelCb extends Callback {
        void invoke(long userId, byte discordUpdate, Pointer ud);
    }

    public interface SentCb extends Callback {
        void invoke(Pointer result, long messageId, Pointer ud);
    }

    public interface HistoryCb extends Callback {
        void invoke(Pointer result, Span messages, Pointer ud);
    }

    public interface VoidCb extends Callback {
        void invoke(Pointer ud);
    }

    public interface Sdk extends Library {
        void Discord_Free(Pointer p);

        void Discord_RunCallbacks();

        void Discord_Client_Init(Pointer self);

        void Discord_Client_SetApplicationId(Pointer self, long id);

        void Discord_Client_SetStatusChangedCallback(Pointer self, StatusCb cb, FreeFn f, Pointer ud);

        int Discord_Client_GetStatus(Pointer self);

        void Discord_Client_CreateAuthorizationCodeVerifier(Pointer self, Pointer ret);

        void Discord_AuthorizationCodeVerifier_Challenge(Pointer self, Pointer ret);

        void Discord_AuthorizationCodeVerifier_Verifier(Pointer self, Pointer ret);

        void Discord_AuthorizationArgs_Init(Pointer self);

        void Discord_AuthorizationArgs_SetClientId(Pointer self, long id);

        void Discord_AuthorizationArgs_SetScopes(Pointer self, DStr v);

        void Discord_AuthorizationArgs_SetCodeChallenge(Pointer self, Pointer challenge);

        void Discord_Client_GetDefaultCommunicationScopes(Pointer ret);

        void Discord_Client_Authorize(Pointer self, Pointer args, AuthCb cb, FreeFn f, Pointer ud);

        void Discord_Client_GetToken(
                Pointer self, long app, DStr code, DStr verifier, DStr redirect, TokenCb cb, FreeFn f, Pointer ud);

        void Discord_Client_RefreshToken(Pointer self, long app, DStr refresh, TokenCb cb, FreeFn f, Pointer ud);

        void Discord_Client_UpdateToken(Pointer self, int type, DStr token, ResultCb cb, FreeFn f, Pointer ud);

        void Discord_Client_SetTokenExpirationCallback(Pointer self, VoidCb cb, FreeFn f, Pointer ud);

        void Discord_Client_Connect(Pointer self);

        void Discord_Client_Disconnect(Pointer self);

        byte Discord_Client_GetCurrentUserV2(Pointer self, Pointer ret);

        byte Discord_Client_GetUser(Pointer self, long id, Pointer ret);

        void Discord_Client_GetRelationships(Pointer self, Pointer retSpan);

        int Discord_RelationshipHandle_DiscordRelationshipType(Pointer h);

        long Discord_RelationshipHandle_Id(Pointer h);

        byte Discord_RelationshipHandle_User(Pointer h, Pointer ret);

        void Discord_RelationshipHandle_Drop(Pointer h);

        long Discord_UserHandle_Id(Pointer h);

        void Discord_UserHandle_Username(Pointer h, Pointer ret);

        void Discord_UserHandle_DisplayName(Pointer h, Pointer ret);

        int Discord_UserHandle_Status(Pointer h);

        void Discord_UserHandle_AvatarUrl(Pointer h, int animated, int still, Pointer ret);

        void Discord_UserHandle_Drop(Pointer h);

        void Discord_Client_SetRelationshipCreatedCallback(Pointer self, RelCb cb, FreeFn f, Pointer ud);

        void Discord_Client_SetRelationshipDeletedCallback(Pointer self, RelCb cb, FreeFn f, Pointer ud);

        void Discord_Client_SetUserUpdatedCallback(Pointer self, IdCb cb, FreeFn f, Pointer ud);

        void Discord_Client_SetMessageCreatedCallback(Pointer self, IdCb cb, FreeFn f, Pointer ud);

        byte Discord_Client_GetMessageHandle(Pointer self, long id, Pointer ret);

        void Discord_Client_SendUserMessage(
                Pointer self, long recipient, DStr content, SentCb cb, FreeFn f, Pointer ud);

        void Discord_Client_GetUserMessagesWithLimit(
                Pointer self, long recipient, int limit, HistoryCb cb, FreeFn f, Pointer ud);

        long Discord_MessageHandle_Id(Pointer h);

        long Discord_MessageHandle_AuthorId(Pointer h);

        long Discord_MessageHandle_RecipientId(Pointer h);

        long Discord_MessageHandle_SentTimestamp(Pointer h);

        void Discord_MessageHandle_Content(Pointer h, Pointer ret);

        void Discord_MessageHandle_Drop(Pointer h);

        byte Discord_ClientResult_Successful(Pointer r);

        void Discord_ClientResult_Error(Pointer r, Pointer ret);

        void Discord_ClientResult_ToString(Pointer r, Pointer ret);

        int Discord_ClientResult_Status(Pointer r);

        void Discord_ClientResult_Drop(Pointer r);
    }

    // --------------------------------------------------------------- state

    /** Where the chat stands, for the page. */
    public enum Phase {
        UNAVAILABLE, // no Discord library in this build, or not Windows
        SIGNED_OUT,
        WAITING, // the consent window is open in Discord
        CONNECTING,
        READY,
        FAILED
    }

    /** A friend: id, the name to show, the Discord status (0 online, 1 offline, 3 idle, 4 do not disturb). */
    public record Friend(long id, String name, String username, int status, String avatar) {
        public boolean online() {
            return this.status != 1 && this.status != 5 && this.status != 7;
        }
    }

    /** One message: mine or theirs. */
    public record Message(long id, long author, String text, long time, boolean pending) {}

    private static Sdk sdk;
    private static Memory client;
    private static volatile Phase phase = SIGNED_OUT_OR_UNAVAILABLE();
    private static String problem;
    private static long me;
    private static List<Friend> friends = List.of();
    private static boolean friendsDirty;
    private static long friendsAt;
    private static final Map<Long, List<Message>> CHATS = new HashMap<>();
    private static final Set<Long> LOADED = ConcurrentHashMap.newKeySet();
    private static final Map<Long, Integer> UNREAD = new HashMap<>();
    private static long open; // the friend whose chat is on the screen, 0 = none
    private static final List<Object> KEEP = new ArrayList<>(); // callbacks the C side holds: never collected
    private static final FreeFn NOFREE = p -> {};
    private static String verifier;

    private DiscordChat() {}

    private static Phase SIGNED_OUT_OR_UNAVAILABLE() {
        return bundled() ? Phase.SIGNED_OUT : Phase.UNAVAILABLE;
    }

    private static boolean bundled() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")
                && DiscordChat.class.getResource("/dreamvisual-native/" + DLL) != null;
    }

    public static Phase phase() {
        return phase;
    }

    public static String problem() {
        return problem;
    }

    public static List<Friend> friends() {
        return friends;
    }

    public static long me() {
        return me;
    }

    public static List<Message> chat(long friend) {
        return CHATS.getOrDefault(friend, List.of());
    }

    public static int unread(long friend) {
        return UNREAD.getOrDefault(friend, 0);
    }

    public static int unreadTotal() {
        int n = 0;
        for (int v : UNREAD.values()) n += v;
        return n;
    }

    // --------------------------------------------------------------- start

    /** At game start: connects by itself when the player signed in before. */
    public static void startup() {
        if (phase == Phase.UNAVAILABLE || !Files.exists(tokenFile())) return;
        try {
            String saved = Files.readString(tokenFile()).trim();
            if (!saved.isEmpty() && load()) {
                phase = Phase.CONNECTING;
                sdk.Discord_Client_RefreshToken(client, APP_ID, new DStr(saved), onToken, NOFREE, null);
            }
        } catch (Exception e) {
            LOGGER.warn("Discord chat: saved sign-in unreadable", e);
        }
    }

    /** Runs Discord's callbacks; also rebuilds the friend list when it changed. Client thread, every tick. */
    public static void tick() {
        if (sdk == null) return;
        try {
            sdk.Discord_RunCallbacks();
        } catch (Throwable t) {
            LOGGER.error("Discord chat: callbacks failed", t);
        }
        long now = System.currentTimeMillis();
        if (phase == Phase.READY && friendsDirty && now - friendsAt > 1000L) {
            friendsDirty = false;
            friendsAt = now;
            rebuildFriends();
        }
    }

    /** The "Sign in with Discord" button: Discord shows its consent window, in the app or the browser. */
    public static void signIn() {
        if (phase == Phase.UNAVAILABLE || !load()) return;
        problem = null;
        phase = Phase.WAITING;
        Memory v = handle();
        sdk.Discord_Client_CreateAuthorizationCodeVerifier(client, v);
        Memory challenge = handle();
        sdk.Discord_AuthorizationCodeVerifier_Challenge(v, challenge);
        Memory vs = new Memory(16);
        sdk.Discord_AuthorizationCodeVerifier_Verifier(v, vs);
        verifier = out(vs);
        Memory args = handle();
        sdk.Discord_AuthorizationArgs_Init(args);
        sdk.Discord_AuthorizationArgs_SetClientId(args, APP_ID);
        Memory sc = new Memory(16);
        sdk.Discord_Client_GetDefaultCommunicationScopes(sc);
        sdk.Discord_AuthorizationArgs_SetScopes(args, new DStr(out(sc)));
        sdk.Discord_AuthorizationArgs_SetCodeChallenge(args, challenge);
        sdk.Discord_Client_Authorize(client, args, onAuth, NOFREE, null);
    }

    /** Forgets the sign-in. */
    public static void signOut() {
        try {
            Files.deleteIfExists(tokenFile());
        } catch (Exception ignored) {
            // nothing saved
        }
        if (sdk != null) sdk.Discord_Client_Disconnect(client);
        phase = Phase.SIGNED_OUT;
        friends = List.of();
        CHATS.clear();
        LOADED.clear();
        UNREAD.clear();
        me = 0L;
    }

    /** Loads the library out of the jar, once, and sets the client up. */
    private static boolean load() {
        if (sdk != null) return true;
        try {
            Path dir = FabricLoader.getInstance()
                    .getConfigDir()
                    .resolve("dreamvisual")
                    .resolve("native");
            Files.createDirectories(dir);
            Path dll = dir.resolve(DLL);
            try (InputStream in = DiscordChat.class.getResourceAsStream("/dreamvisual-native/" + DLL)) {
                byte[] bytes = in.readAllBytes();
                if (!Files.exists(dll) || Files.size(dll) != bytes.length) {
                    Path tmp = dir.resolve(DLL + ".tmp");
                    Files.write(tmp, bytes);
                    try {
                        Files.move(tmp, dll, StandardCopyOption.REPLACE_EXISTING);
                    } catch (Exception locked) {
                        Files.deleteIfExists(tmp); // another game has it open: that copy is the same
                    }
                }
            }
            sdk = Native.load(dll.toString(), Sdk.class);
            client = handle();
            sdk.Discord_Client_Init(client);
            sdk.Discord_Client_SetApplicationId(client, APP_ID);
            sdk.Discord_Client_SetStatusChangedCallback(client, onStatus, NOFREE, null);
            sdk.Discord_Client_SetTokenExpirationCallback(client, onExpired, NOFREE, null);
            sdk.Discord_Client_SetMessageCreatedCallback(client, onMessage, NOFREE, null);
            sdk.Discord_Client_SetRelationshipCreatedCallback(client, onRelation, NOFREE, null);
            sdk.Discord_Client_SetRelationshipDeletedCallback(client, onRelation, NOFREE, null);
            sdk.Discord_Client_SetUserUpdatedCallback(client, onUser, NOFREE, null);
            return true;
        } catch (Throwable t) {
            LOGGER.error("Discord chat: the Social SDK did not load", t);
            sdk = null;
            phase = Phase.FAILED;
            problem = Lang.tr("Не удалось загрузить Discord SDK");
            return false;
        }
    }

    // --------------------------------------------------------------- callbacks

    private static final StatusCb onStatus = (status, error, detail, ud) -> {
        if (status == 3) {
            phase = Phase.READY;
            Memory u = handle();
            if (sdk.Discord_Client_GetCurrentUserV2(client, u) != 0) {
                me = sdk.Discord_UserHandle_Id(u);
                sdk.Discord_UserHandle_Drop(u);
            }
            rebuildFriends();
        } else if (status == 0 && error != 0 && phase != Phase.SIGNED_OUT) {
            phase = Phase.FAILED;
            problem = Lang.tr("Discord отключился") + " (" + error + ")";
        }
    };

    private static final AuthCb onAuth = (r, code, redirect, ud) -> {
        boolean ok = sdk.Discord_ClientResult_Successful(r) != 0;
        String why = ok ? null : err(r);
        sdk.Discord_ClientResult_Drop(r);
        String c = code.text(), rd = redirect.text();
        free(code);
        free(redirect);
        if (!ok) {
            phase = Phase.SIGNED_OUT;
            problem = why;
            LOGGER.warn("Discord chat: sign-in refused: {}", why);
            return;
        }
        phase = Phase.CONNECTING;
        sdk.Discord_Client_GetToken(
                client, APP_ID, new DStr(c), new DStr(verifier), new DStr(rd), DiscordChat.onToken, NOFREE, null);
    };

    private static final TokenCb onToken = (r, access, refresh, type, expires, scopes, ud) -> {
        boolean ok = sdk.Discord_ClientResult_Successful(r) != 0;
        int http = ok ? 200 : sdk.Discord_ClientResult_Status(r);
        String why = ok ? null : err(r);
        sdk.Discord_ClientResult_Drop(r);
        String acc = access.text(), ref = refresh.text();
        free(access);
        free(refresh);
        free(scopes);
        if (!ok) {
            LOGGER.warn("Discord chat: token refused (HTTP {}): {}", http, why);
            phase = Phase.SIGNED_OUT;
            problem = Lang.tr("Войди через Discord ещё раз");
            if (http == 400 || http == 401)
                try {
                    Files.deleteIfExists(tokenFile());
                } catch (Exception ignored) {
                    // gone already
                }
            return;
        }
        try {
            Files.createDirectories(tokenFile().getParent());
            Files.writeString(tokenFile(), ref);
        } catch (Exception e) {
            LOGGER.warn("Discord chat: sign-in not saved", e);
        }
        sdk.Discord_Client_UpdateToken(client, 1, new DStr(acc), DiscordChat.onTokenSet, NOFREE, null);
    };

    private static final ResultCb onTokenSet = (r, ud) -> {
        sdk.Discord_ClientResult_Drop(r);
        sdk.Discord_Client_Connect(client);
    };

    private static final VoidCb onExpired = ud -> startup();

    private static final RelCb onRelation = (id, upd, ud) -> friendsDirty = true;

    private static final IdCb onUser = (id, ud) -> friendsDirty = true;

    private static final IdCb onMessage = (id, ud) -> {
        Memory h = handle();
        if (sdk.Discord_Client_GetMessageHandle(client, id, h) == 0) return;
        Message m = read(h);
        long recipient = sdk.Discord_MessageHandle_RecipientId(h);
        sdk.Discord_MessageHandle_Drop(h);
        long peer = m.author() == me ? recipient : m.author();
        List<Message> chat = CHATS.computeIfAbsent(peer, k -> new ArrayList<>());
        chat.removeIf(x -> x.pending() && x.author() == me && x.text().equals(m.text()));
        if (chat.stream().noneMatch(x -> x.id() == m.id())) chat.add(m);
        if (m.author() != me && peer != open) {
            UNREAD.merge(peer, 1, Integer::sum);
            Friend f = friend(peer);
            String who = f == null ? "Discord" : f.name();
            Toasts.setting(who + ": " + shorten(m.text(), 60), true);
        }
    };

    private static final SentCb onSent = (r, messageId, ud) -> {
        boolean ok = sdk.Discord_ClientResult_Successful(r) != 0;
        String why = ok ? null : err(r);
        sdk.Discord_ClientResult_Drop(r);
        if (!ok) {
            LOGGER.warn("Discord chat: message not sent: {}", why);
            for (List<Message> chat : CHATS.values()) chat.removeIf(Message::pending);
            Toasts.setting(Lang.tr("Сообщение не отправлено") + ": " + shorten(why, 60), false);
        }
    };

    private static final Map<Long, Long> HISTORY_FOR = new HashMap<>();

    private static final HistoryCb onHistory = (r, span, ud) -> {
        boolean ok = sdk.Discord_ClientResult_Successful(r) != 0;
        sdk.Discord_ClientResult_Drop(r);
        long peer = ud == null ? 0L : Pointer.nativeValue(ud);
        List<Message> got = new ArrayList<>();
        for (int i = 0; i < span.size; i++) {
            Pointer h = span.ptr.share(i * 8L);
            if (ok) got.add(read(h));
            sdk.Discord_MessageHandle_Drop(h);
        }
        if (span.ptr != null) sdk.Discord_Free(span.ptr);
        if (!ok || peer == 0L) return;
        List<Message> chat = CHATS.computeIfAbsent(peer, k -> new ArrayList<>());
        for (Message m : got) if (chat.stream().noneMatch(x -> x.id() == m.id())) chat.add(m);
        chat.sort(Comparator.comparingLong(Message::time));
    };

    // --------------------------------------------------------------- actions

    /** Shows this friend's chat: loads the last messages the first time. */
    public static void open(long friend) {
        open = friend;
        UNREAD.remove(friend);
        if (friend != 0L && phase == Phase.READY && LOADED.add(friend))
            sdk.Discord_Client_GetUserMessagesWithLimit(client, friend, 50, onHistory, NOFREE, new Pointer(friend));
    }

    public static long opened() {
        return open;
    }

    /** Sends a message to a friend; it shows at once and is confirmed by Discord. */
    public static void send(long friend, String text) {
        String t = text.strip();
        if (t.isEmpty() || phase != Phase.READY) return;
        if (t.length() > 2000) t = t.substring(0, 2000);
        CHATS.computeIfAbsent(friend, k -> new ArrayList<>())
                .add(new Message(0L, me, t, System.currentTimeMillis(), true));
        sdk.Discord_Client_SendUserMessage(client, friend, new DStr(t), onSent, NOFREE, null);
    }

    // --------------------------------------------------------------- friends

    private static void rebuildFriends() {
        Memory span = new Memory(16);
        sdk.Discord_Client_GetRelationships(client, span);
        Pointer arr = span.getPointer(0);
        long n = span.getLong(8);
        List<Friend> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Pointer h = arr.share(i * 8L);
            if (sdk.Discord_RelationshipHandle_DiscordRelationshipType(h) == 1) {
                Memory u = handle();
                if (sdk.Discord_RelationshipHandle_User(h, u) != 0) {
                    list.add(user(u));
                    sdk.Discord_UserHandle_Drop(u);
                }
            }
            sdk.Discord_RelationshipHandle_Drop(h);
        }
        if (arr != null) sdk.Discord_Free(arr);
        list.sort(Comparator.comparing((Friend f) -> !f.online())
                .thenComparing(f -> f.name().toLowerCase(Locale.ROOT)));
        friends = List.copyOf(list);
    }

    private static Friend user(Pointer u) {
        long id = sdk.Discord_UserHandle_Id(u);
        Memory s = new Memory(16);
        sdk.Discord_UserHandle_DisplayName(u, s);
        String display = out(s);
        Memory s2 = new Memory(16);
        sdk.Discord_UserHandle_Username(u, s2);
        String name = out(s2);
        Memory s3 = new Memory(16);
        sdk.Discord_UserHandle_AvatarUrl(u, 2, 2, s3); // PNG both: the game reads PNG
        String avatar = out(s3);
        return new Friend(id, display.isEmpty() ? name : display, name, sdk.Discord_UserHandle_Status(u), avatar);
    }

    public static Friend friend(long id) {
        for (Friend f : friends) if (f.id() == id) return f;
        return null;
    }

    // --------------------------------------------------------------- avatars

    private static final Map<Long, Identifier> AVATARS = new ConcurrentHashMap<>();
    private static final Set<Long> AVATAR_ASKED = ConcurrentHashMap.newKeySet();
    private static final HttpClient HTTP =
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8L)).build();

    /** The friend's avatar once fetched, else null (the page draws the first letter). */
    public static Identifier avatar(Friend f) {
        Identifier id = AVATARS.get(f.id());
        if (id != null || f.avatar().isEmpty() || !AVATAR_ASKED.add(f.id())) return id;
        String url = f.avatar().contains("?") ? f.avatar() : f.avatar() + "?size=64";
        Thread t = new Thread(
                () -> {
                    try {
                        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                                .timeout(Duration.ofSeconds(15L))
                                .header("User-Agent", "DreamVisual")
                                .build();
                        byte[] bytes = HTTP.send(req, HttpResponse.BodyHandlers.ofByteArray())
                                .body();
                        Minecraft.getInstance().execute(() -> {
                            try {
                                NativeImage img = NativeImage.read(bytes);
                                Identifier loc = Identifier.fromNamespaceAndPath(
                                        "dreamvisual", "discord/avatar_" + Long.toUnsignedString(f.id()));
                                Minecraft.getInstance()
                                        .getTextureManager()
                                        .register(loc, new DynamicTexture(() -> "discord avatar", img));
                                AVATARS.put(f.id(), loc);
                            } catch (Exception ignored) {
                                // not a PNG: the letter stays
                            }
                        });
                    } catch (Exception ignored) {
                        // no avatar then
                    }
                },
                "Dream Discord avatar");
        t.setDaemon(true);
        t.start();
        return null;
    }

    // --------------------------------------------------------------- helpers

    private static Message read(Pointer h) {
        Memory s = new Memory(16);
        sdk.Discord_MessageHandle_Content(h, s);
        return new Message(
                sdk.Discord_MessageHandle_Id(h),
                sdk.Discord_MessageHandle_AuthorId(h),
                out(s),
                sdk.Discord_MessageHandle_SentTimestamp(h),
                false);
    }

    private static Memory handle() {
        Memory m = new Memory(8);
        m.clear();
        KEEP.add(m); // handles live as long as the client does: a few bytes each
        if (KEEP.size() > 4096) KEEP.subList(0, 2048).clear();
        return m;
    }

    /** A Discord_String handed back through a pointer: copied, then freed. */
    private static String out(Memory m) {
        Pointer p = m.getPointer(0);
        long n = m.getLong(8);
        String s = p == null || n <= 0 ? "" : new String(p.getByteArray(0, (int) n), StandardCharsets.UTF_8);
        if (p != null) sdk.Discord_Free(p);
        return s;
    }

    private static String err(Pointer r) {
        Memory m = new Memory(16);
        sdk.Discord_ClientResult_Error(r, m);
        String e = out(m);
        if (!e.isEmpty()) return e;
        Memory t = new Memory(16);
        sdk.Discord_ClientResult_ToString(r, t);
        return out(t);
    }

    private static void free(DStr s) {
        if (s != null && s.ptr != null) sdk.Discord_Free(s.ptr);
    }

    private static String shorten(String s, int n) {
        if (s == null) return "";
        return s.length() <= n ? s : s.substring(0, n - 1) + "…";
    }

    private static Path tokenFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("dreamvisual").resolve("discord.token");
    }
}
