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
package net.dreamvisual.lua;

import static net.dreamvisual.lua.LuaApi.act;
import static net.dreamvisual.lua.LuaApi.fn;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.luaj.vm2.Globals;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;
import org.lwjgl.glfw.GLFW;

/**
 * Scripts playing the game: the keys of the game held or tapped, where the player looks, hitting, using, placing and
 * breaking, the inventory, the game's options and particles. Inside the game a script may do whatever the player
 * could; what it cannot reach is outside the game - our servers, the account, files and Java (see Script, LuaMod).
 */
public final class LuaControl {
    private LuaControl() {}

    /** How the player's own model is drawn (yaw, pitch), when a script turned it; null - as it really looks. */
    public static volatile float[] model;

    /** The direction the player walks in, apart from the camera, when a script steers; null - where the camera looks. */
    public static volatile Float moveYaw;

    /** The yaw the player's own movement uses: the script's direction when it steers, else the camera's. */
    public static float steer(Object entity, float yaw) {
        Float own = moveYaw;
        return own != null && entity == Minecraft.getInstance().player ? own : yaw;
    }

    /** A script stopped: its keys go back to the player, the model to its real look. */
    static void reset() {
        model = null;
        moveYaw = null;
        for (KeyMapping k : HELD.keySet()) HELD.put(k, 0);
    }

    /** The game's keys held by scripts: the key and the ticks left. */
    private static final Map<KeyMapping, Integer> HELD = new HashMap<>();

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private static LocalPlayer me() {
        LocalPlayer p = mc().player;
        if (p == null || mc().gameMode == null) throw new LuaError("нет игрока: скрипт работает только в мире");
        return p;
    }

    private static KeyMapping key(String name) {
        Options o = mc().options;
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "forward" -> o.keyUp;
            case "back" -> o.keyDown;
            case "left" -> o.keyLeft;
            case "right" -> o.keyRight;
            case "jump" -> o.keyJump;
            case "sneak" -> o.keyShift;
            case "sprint" -> o.keySprint;
            case "attack" -> o.keyAttack;
            case "use" -> o.keyUse;
            case "drop" -> o.keyDrop;
            case "swap" -> o.keySwapOffhand;
            case "inventory" -> o.keyInventory;
            case "pick" -> o.keyPickItem;
            default ->
                throw new LuaError(
                        "нет клавиши игры " + name
                                + " (forward, back, left, right, jump, sneak, sprint, attack, use, drop, swap, inventory, pick)");
        };
    }

    /** Whether the player holds the key with their own hands right now. */
    private static boolean physical(KeyMapping k) {
        InputConstants.Key key = InputConstants.getKey(k.saveString());
        long window = mc().getWindow().handle();
        if (key.getType() == InputConstants.Type.MOUSE)
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        return key.getValue() >= 0 && InputConstants.isKeyDown(mc().getWindow(), key.getValue());
    }

    /** Each client tick: the held keys stay down, the ones whose time is up go back to the player's own hands. */
    static void tick() {
        for (Iterator<Map.Entry<KeyMapping, Integer>> it = HELD.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<KeyMapping, Integer> e = it.next();
            if (mc().player == null || e.getValue() <= 0) {
                e.getKey().setDown(physical(e.getKey()));
                it.remove();
            } else {
                e.getKey().setDown(true);
                e.setValue(e.getValue() - 1);
            }
        }
    }

    private static Entity entity(int id) {
        Entity e = mc().level == null ? null : mc().level.getEntity(id);
        if (e == null) throw new LuaError("нет сущности " + id);
        return e;
    }

    private static Direction face(Varargs a, int i) {
        Direction d = Direction.byName(a.optjstring(i, "up").toLowerCase(Locale.ROOT));
        return d == null ? Direction.UP : d;
    }

    private static InteractionHand hand(Varargs a, int i) {
        return a.optjstring(i, "main").equalsIgnoreCase("off") ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    private static void look(LocalPlayer p, float yaw, float pitch) {
        pitch = Math.max(-90.0F, Math.min(90.0F, pitch));
        p.setYRot(yaw);
        p.setXRot(pitch);
        p.setYHeadRot(yaw);
        p.yRotO = yaw;
        p.xRotO = pitch;
    }

    static void install(Globals g) {
        // ---- input: the game's own keys
        LuaTable input = new LuaTable();
        input.set("hold", act(a -> HELD.put(key(a.checkjstring(1)), Math.max(1, a.optint(2, 1)))));
        input.set(
                "press",
                act(a -> KeyMapping.click(
                        InputConstants.getKey(key(a.checkjstring(1)).saveString()))));
        input.set("release", act(a -> {
            if (a.isnoneornil(1)) {
                for (KeyMapping k : HELD.keySet()) HELD.put(k, 0);
            } else HELD.put(key(a.checkjstring(1)), 0);
        }));
        input.set("down", fn(a -> LuaValue.valueOf(key(a.checkjstring(1)).isDown())));
        g.set("input", input);

        // ---- the player: looking, hitting, using, placing, breaking
        LuaTable player = g.get("player").checktable();
        player.set("setYaw", act(a -> look(me(), (float) a.checkdouble(1), me().getXRot())));
        player.set("setPitch", act(a -> look(me(), me().getYRot(), (float) a.checkdouble(1))));
        player.set("setRotation", act(a -> look(me(), (float) a.checkdouble(1), (float) a.checkdouble(2))));
        player.set("lookAt", act(a -> {
            LocalPlayer p = me();
            Vec3 eye = p.getEyePosition();
            double dx = a.checkdouble(1) - eye.x, dy = a.checkdouble(2) - eye.y, dz = a.checkdouble(3) - eye.z;
            double flat = Math.sqrt(dx * dx + dz * dz);
            look(p, (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F, (float) -Math.toDegrees(Math.atan2(dy, flat)));
        }));
        player.set("attack", act(a -> {
            LocalPlayer p = me();
            mc().gameMode.attack(p, entity(a.checkint(1)));
            p.swing(InteractionHand.MAIN_HAND);
        }));
        player.set("interact", act(a -> mc().gameMode.interact(me(), entity(a.checkint(1)), hand(a, 2))));
        player.set("swing", act(a -> me().swing(hand(a, 1))));
        player.set("use", act(a -> mc().gameMode.useItem(me(), hand(a, 1))));
        player.set("stopUsing", act(a -> mc().gameMode.releaseUsingItem(me())));
        player.set("useOn", act(a -> {
            BlockPos pos = new BlockPos(a.checkint(1), a.checkint(2), a.checkint(3));
            Direction d = face(a, 4);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).relative(d, 0.5), d, pos, false);
            mc().gameMode.useItemOn(me(), hand(a, 5), hit);
        }));
        player.set("breakBlock", act(a -> {
            BlockPos pos = new BlockPos(a.checkint(1), a.checkint(2), a.checkint(3));
            me();
            if (!mc().gameMode.continueDestroyBlock(pos, face(a, 4)))
                mc().gameMode.startDestroyBlock(pos, face(a, 4));
        }));
        player.set("stopBreaking", act(a -> {
            me();
            mc().gameMode.stopDestroyBlock();
        }));
        player.set("jump", act(a -> {
            LocalPlayer p = me();
            if (p.onGround()) p.jumpFromGround();
        }));
        player.set("setSprinting", act(a -> me().setSprinting(a.checkboolean(1))));
        // the walking direction only: the camera stays the player's, free to turn all round
        player.set("moveYaw", act(a -> moveYaw = a.isnoneornil(1) ? null : (float) a.checkdouble(1)));
        // the model only, as you see yourself (F5): where you really look, and what the server knows, stay the same
        player.set(
                "model",
                act(a -> model = a.isnoneornil(1)
                        ? null
                        : new float[] {
                            (float) a.checkdouble(1), (float) Math.max(-90.0, Math.min(90.0, a.optdouble(2, 0.0)))
                        }));

        // ---- inventory: choosing, clicking, dropping
        LuaTable inv = g.get("inventory").checktable();
        inv.set("select", act(a -> {
            int slot = a.checkint(1);
            if (slot < 1 || slot > 9) throw new LuaError("inventory.select: слот хотбара 1..9");
            me().getInventory().setSelectedSlot(slot - 1);
        }));
        inv.set("click", act(a -> {
            LocalPlayer p = me();
            ClickType type =
                    switch (a.optjstring(3, "pickup").toLowerCase(Locale.ROOT)) {
                        case "quick_move", "shift" -> ClickType.QUICK_MOVE;
                        case "swap" -> ClickType.SWAP;
                        case "throw" -> ClickType.THROW;
                        case "pickup_all" -> ClickType.PICKUP_ALL;
                        case "clone" -> ClickType.CLONE;
                        default -> ClickType.PICKUP;
                    };
            mc().gameMode
                    .handleInventoryMouseClick(p.containerMenu.containerId, a.checkint(1), a.optint(2, 0), type, p);
        }));
        inv.set("drop", act(a -> me().drop(a.optboolean(1, false))));
        inv.set(
                "swapHands",
                act(a -> KeyMapping.click(
                        InputConstants.getKey(mc().options.keySwapOffhand.saveString()))));
        inv.set("find", fn(a -> {
            LocalPlayer p = mc().player;
            String id = a.checkjstring(1);
            if (p != null)
                for (int slot = 0; slot < p.getInventory().getContainerSize(); slot++)
                    if (LuaGame.id(p.getInventory().getItem(slot)).equals(id)) return LuaValue.valueOf(slot);
            return LuaValue.NIL;
        }));
        inv.set("open", value(() -> mc().player != null ? mc().player.containerMenu.containerId : 0));

        // ---- world: light, height, particles
        LuaTable world = g.get("world").checktable();
        world.set("light", fn(a -> {
            if (mc().level == null) return LuaValue.NIL;
            BlockPos p = new BlockPos(a.checkint(1), a.checkint(2), a.checkint(3));
            return LuaValue.varargsOf(
                    LuaValue.valueOf(mc().level.getBrightness(LightLayer.BLOCK, p)),
                    LuaValue.valueOf(mc().level.getBrightness(LightLayer.SKY, p)));
        }));
        // the top of what can be stood on at x, y, z (y + 0.5 for a slab, y + 1.5 for a fence), nil for air and plants
        world.set("collision", fn(a -> {
            if (mc().level == null) return LuaValue.NIL;
            BlockPos p = new BlockPos(a.checkint(1), a.checkint(2), a.checkint(3));
            if (!mc().level.hasChunkAt(p)) return LuaValue.NIL;
            var shape = mc().level.getBlockState(p).getCollisionShape(mc().level, p);
            if (shape.isEmpty()) return LuaValue.NIL;
            return LuaValue.valueOf(p.getY() + shape.max(Direction.Axis.Y));
        }));
        world.set("height", fn(a -> {
            if (mc().level == null) return LuaValue.NIL;
            return LuaValue.valueOf(
                    mc().level.getHeight(Heightmap.Types.MOTION_BLOCKING, a.checkint(1), a.checkint(2)));
        }));
        world.set("particle", act(a -> {
            if (mc().level == null) return;
            Identifier id = Identifier.tryParse(a.checkjstring(1));
            var type = id == null ? null : BuiltInRegistries.PARTICLE_TYPE.getValue(id);
            if (!(type instanceof SimpleParticleType simple))
                throw new LuaError("нет простой частицы " + a.checkjstring(1));
            mc().level
                    .addParticle(
                            (ParticleOptions) simple,
                            a.checkdouble(2),
                            a.checkdouble(3),
                            a.checkdouble(4),
                            a.optdouble(5, 0),
                            a.optdouble(6, 0),
                            a.optdouble(7, 0));
        }));

        // ---- the game's options
        LuaTable options = new LuaTable();
        options.set(
                "fov",
                option(() -> mc().options.fov().get(), v -> mc().options.fov().set((int) Math.round(v))));
        options.set("gamma", option(() -> mc().options.gamma().get(), v -> mc().options
                .gamma()
                .set(v)));
        options.set("renderDistance", option(() -> mc().options.renderDistance().get(), v -> mc().options
                .renderDistance()
                .set((int) Math.round(v))));
        options.set("sensitivity", option(() -> mc().options.sensitivity().get(), v -> mc().options
                .sensitivity()
                .set(v)));
        g.set("options", options);
    }

    /** options.fov() reads, options.fov(90) sets. */
    private static LuaValue option(java.util.function.Supplier<Number> get, java.util.function.DoubleConsumer set) {
        return fn(a -> {
            if (!a.isnoneornil(1)) set.accept(a.checkdouble(1));
            return LuaValue.valueOf(get.get().doubleValue());
        });
    }

    private static LuaValue value(java.util.function.Supplier<Object> get) {
        return LuaApi.value(get);
    }
}
