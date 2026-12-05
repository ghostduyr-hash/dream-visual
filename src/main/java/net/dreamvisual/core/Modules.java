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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.dreamvisual.arc.Capes;
import net.dreamvisual.arc.HandShaders;
import net.dreamvisual.arc.MeleeSkins;
import net.dreamvisual.cosmetic.Wearables;
import net.dreamvisual.emote.Emotes;
import net.dreamvisual.fx.Ambience;
import net.dreamvisual.fx.ArcVisuals;
import net.dreamvisual.fx.AspectRatio;
import net.dreamvisual.fx.AutoSprint;
import net.dreamvisual.fx.BlockHighlight;
import net.dreamvisual.fx.ClickPearl;
import net.dreamvisual.fx.CombatFx;
import net.dreamvisual.fx.ComboHelper;
import net.dreamvisual.fx.Crosshair;
import net.dreamvisual.fx.CustomFog;
import net.dreamvisual.fx.CustomTime;
import net.dreamvisual.fx.DrillHelper;
import net.dreamvisual.fx.ExplosiveThing;
import net.dreamvisual.fx.FloatingCrystals;
import net.dreamvisual.fx.Friends;
import net.dreamvisual.fx.HandGlow;
import net.dreamvisual.fx.HitSound;
import net.dreamvisual.fx.Hitboxes;
import net.dreamvisual.fx.ItemScroller;
import net.dreamvisual.fx.ItemZones;
import net.dreamvisual.fx.KillSound;
import net.dreamvisual.fx.LowFire;
import net.dreamvisual.fx.MaceFx;
import net.dreamvisual.fx.MotionBlur;
import net.dreamvisual.fx.NoRender;
import net.dreamvisual.fx.Optimizer;
import net.dreamvisual.fx.Outline;
import net.dreamvisual.fx.Paint;
import net.dreamvisual.fx.PlayerTrail;
import net.dreamvisual.fx.PotionFx;
import net.dreamvisual.fx.SkyShader;
import net.dreamvisual.fx.SwingAnimation;
import net.dreamvisual.fx.TntZone;
import net.dreamvisual.fx.TotemFx;
import net.dreamvisual.fx.Trajectories;
import net.dreamvisual.fx.TrapZone;
import net.dreamvisual.fx.VisualFx;
import net.dreamvisual.fx.WorldLyrics;
import net.dreamvisual.fx.WorldPlus;
import net.dreamvisual.fx.impact.ProjectileHit;
import net.dreamvisual.helper.ChatCoords;
import net.dreamvisual.helper.ChatTools;
import net.dreamvisual.helper.CommandBinds;
import net.dreamvisual.helper.EnchantSearch;
import net.dreamvisual.helper.FakePlayer;
import net.dreamvisual.helper.HolyEvents;
import net.dreamvisual.helper.HolyEventsHud;
import net.dreamvisual.helper.HolyFeatures;
import net.dreamvisual.helper.Kits;
import net.dreamvisual.helper.ShulkerPreview;
import net.dreamvisual.helper.SoundMixer;
import net.dreamvisual.helper.Waypoints;
import net.dreamvisual.hud.DynamicIsland;
import net.dreamvisual.hud.HudElements;
import net.dreamvisual.hud.HudModule;
import net.dreamvisual.hud.Notify;
import net.dreamvisual.hud.Overlays;
import net.dreamvisual.hud.Survival;
import net.dreamvisual.hud.TargetHud;

public final class Modules {
    public static final CombatFx.HitEffects HIT = new CombatFx.HitEffects();
    public static final CombatFx.DamageNumbers DAMAGE = new CombatFx.DamageNumbers();
    public static final CombatFx.KillEffects KILL = new CombatFx.KillEffects();
    public static final MaceFx MACE = new MaceFx();
    public static final ProjectileHit PROJECTILE_HIT = new ProjectileHit();
    public static final TotemFx TOTEM = new TotemFx();
    public static final PotionFx POTION_FX = new PotionFx();
    public static final SwingAnimation SWING_ANIMATION = new SwingAnimation();
    public static final CombatFx.TargetMarker MARKER = new CombatFx.TargetMarker();
    public static final CombatFx.HitMarker HITMARKER = new CombatFx.HitMarker();
    public static final ComboHelper COMBO = new ComboHelper();
    public static final CombatFx.SwingTrail SWING = new CombatFx.SwingTrail();
    public static final TargetHud TARGET = new TargetHud();
    public static final VisualFx.JumpCircles JUMP = new VisualFx.JumpCircles();
    public static final VisualFx.Footprints FEET = new VisualFx.Footprints();
    public static final Crosshair CROSSHAIR = new Crosshair();
    public static final VisualFx.HandView HANDS = new VisualFx.HandView();
    public static final MeleeSkins KNIVES = new MeleeSkins();
    public static final MeleeSkins GUNS = MeleeSkins.guns();
    public static final ItemZones FT_ITEMS = ItemZones.funTime();
    public static final net.dreamvisual.fx.FtHelper FT_HELPER = new net.dreamvisual.fx.FtHelper();
    public static final net.dreamvisual.helper.FtEvents FT_EVENTS = new net.dreamvisual.helper.FtEvents();
    public static final net.dreamvisual.fx.FtRegions FT_REGIONS = new net.dreamvisual.fx.FtRegions();
    public static final net.dreamvisual.hud.Totems.Tracker TOTEM_TRACKER = new net.dreamvisual.hud.Totems.Tracker();
    public static final net.dreamvisual.hud.Totems.Bar TOTEM_BAR = new net.dreamvisual.hud.Totems.Bar();
    public static final net.dreamvisual.fx.Extras.HitColor HIT_COLOR = new net.dreamvisual.fx.Extras.HitColor();
    public static final net.dreamvisual.fx.Extras.HitBubble HIT_BUBBLE = new net.dreamvisual.fx.Extras.HitBubble();
    public static final net.dreamvisual.fx.Extras.BodyGlow BODY_GLOW = new net.dreamvisual.fx.Extras.BodyGlow();
    public static final net.dreamvisual.fx.Extras.Halo HALO = new net.dreamvisual.fx.Extras.Halo();
    public static final net.dreamvisual.fx.Extras.ChinaHat CHINA_HAT = new net.dreamvisual.fx.Extras.ChinaHat();
    public static final net.dreamvisual.fx.Pets PETS = new net.dreamvisual.fx.Pets();
    public static final net.dreamvisual.hud.GlassHotbar GLASS_HOTBAR = new net.dreamvisual.hud.GlassHotbar();
    public static final net.dreamvisual.fx.Markers.Tracers TRACERS = new net.dreamvisual.fx.Markers.Tracers();
    public static final net.dreamvisual.fx.DeathAnimation DEATH_ANIM = new net.dreamvisual.fx.DeathAnimation();
    public static final net.dreamvisual.fx.Extras2.UseProgress USE_PROGRESS =
            new net.dreamvisual.fx.Extras2.UseProgress();
    public static final net.dreamvisual.fx.Extras2.FallDamage FALL_DAMAGE = new net.dreamvisual.fx.Extras2.FallDamage();
    public static final net.dreamvisual.fx.Glint GLINT = new net.dreamvisual.fx.Glint();
    public static final net.dreamvisual.fx.ThirdPerson THIRD_PERSON = new net.dreamvisual.fx.ThirdPerson();
    public static final net.dreamvisual.helper.Replay REPLAY = new net.dreamvisual.helper.Replay();
    public static final net.dreamvisual.fx.Saturation COLOR_GRADE = new net.dreamvisual.fx.Saturation();
    public static final net.dreamvisual.fx.Markers.DeathMarker DEATH_MARKER =
            new net.dreamvisual.fx.Markers.DeathMarker();
    public static final net.dreamvisual.fx.Extras.SelfName SELF_NAME = new net.dreamvisual.fx.Extras.SelfName();
    public static final net.dreamvisual.fx.Extras.WorldParticles WORLD_PARTICLES =
            new net.dreamvisual.fx.Extras.WorldParticles();
    public static final net.dreamvisual.hud.UiAnimations UI_ANIMATIONS = new net.dreamvisual.hud.UiAnimations();
    public static final net.dreamvisual.helper.ServerTools.AutoReconnect AUTO_RECONNECT =
            new net.dreamvisual.helper.ServerTools.AutoReconnect();
    public static final net.dreamvisual.helper.ServerTools.PickupLog PICKUP_LOG =
            new net.dreamvisual.helper.ServerTools.PickupLog();
    public static final net.dreamvisual.helper.ServerTools.LockSlot LOCK_SLOT =
            new net.dreamvisual.helper.ServerTools.LockSlot();
    public static final net.dreamvisual.helper.ServerTools.RwHelper RW_HELPER =
            new net.dreamvisual.helper.ServerTools.RwHelper();
    public static final net.dreamvisual.helper.ChestSorter CHEST_SORTER = new net.dreamvisual.helper.ChestSorter();
    public static final Capes CAPES = new Capes();
    public static final HandShaders HAND_SHADER = new HandShaders();
    public static final Paint.Armor ARMOR_PAINT = new Paint.Armor();
    public static final Outline OUTLINE = new Outline();
    public static final SkyShader SKY_SHADER = new SkyShader();
    public static final CustomFog CUSTOM_FOG = new CustomFog();
    public static final CustomTime CUSTOM_TIME = new CustomTime();
    public static final Ambience AMBIENCE = new Ambience();
    public static final FloatingCrystals FLOATING_CRYSTALS = new FloatingCrystals();
    public static final HandGlow HAND_GLOW = new HandGlow();
    /** Hands: the hand shader and the item glow above, in one module with five modes and a setting per hand. */
    public static final net.dreamvisual.arc.Hands HANDS_FX = new net.dreamvisual.arc.Hands();

    public static final BlockHighlight BLOCK = new BlockHighlight();
    public static final ArcVisuals.ProjectileTrails PROJECTILES = new ArcVisuals.ProjectileTrails();
    public static final net.dreamvisual.fx.PearlParticles PEARL_PARTICLES = new net.dreamvisual.fx.PearlParticles();
    public static final Hitboxes HITBOXES = new Hitboxes();
    public static final ArcVisuals.NameTags NAMETAGS = new ArcVisuals.NameTags();
    public static final ArcVisuals.TNTTimer TNT = new ArcVisuals.TNTTimer();
    public static final ArcVisuals.ConsumeESP CONSUME = new ArcVisuals.ConsumeESP();
    public static final PlayerTrail TRAILS = new PlayerTrail();
    public static final Trajectories TRAJECTORIES = new Trajectories();
    public static final NoRender NO_RENDER = new NoRender();
    public static final LowFire LOW_FIRE = new LowFire();
    public static final WorldLyrics LYRICS = new WorldLyrics();
    public static final Friends FRIENDS = new Friends();
    public static final ItemZones HOLY_ITEMS = new ItemZones();
    public static final TrapZone HOLY_TRAP;
    public static final TrapZone HOLY_BLAST_TRAP;
    public static final TrapZone HOLY_STUN;
    public static final List<TrapZone> ZONES;
    public static final ExplosiveThing HOLY_THING;
    public static final TntZone HOLY_TNT;
    public static final List<Module> ITEM_PARTS;
    public static final Waypoints MARKS;
    public static final ChatCoords CHAT_COORDS;
    public static final HolyEvents HOLY_EVENTS;
    public static final EnchantSearch ENCHANT_SEARCH;
    public static final EnchantSearch FT_ENCHANT_SEARCH = EnchantSearch.funTime();
    public static final DrillHelper DRILL;
    public static final HolyEventsHud HOLY_EVENTS_HUD;
    public static final AspectRatio ASPECT;
    public static final MotionBlur MOTION_BLUR;
    public static final AutoSprint AUTO_SPRINT;
    public static final ItemScroller ITEM_SCROLLER;
    public static final ClickPearl CLICK_PEARL;
    public static final ArcVisuals.Zoom ZOOM;
    public static final Emotes EMOTES;
    public static final Wearables WINGS;
    public static final Wearables BACKPACKS;
    public static final Wearables HEADWEAR;
    public static final KillSound KILLSOUND;
    public static final net.dreamvisual.fx.KillMessage KILL_MESSAGE = new net.dreamvisual.fx.KillMessage();
    public static final net.dreamvisual.fx.Christmas CHRISTMAS = new net.dreamvisual.fx.Christmas();
    public static final net.dreamvisual.cosmetic.Avatars CUSTOM_MODEL = new net.dreamvisual.cosmetic.Avatars();
    public static final net.dreamvisual.fx.FrameSync FRAME_SYNC = new net.dreamvisual.fx.FrameSync();
    public static final HitSound HITSOUND;
    public static final Optimizer OPTIMIZER;
    public static final Notify.Prefs NOTIFY;
    public static final ShulkerPreview SHULKER;
    public static final net.dreamvisual.helper.Screenshots SCREENSHOTS;
    public static final net.dreamvisual.fx.LightLevels LIGHT_LEVELS;
    public static final net.dreamvisual.fx.Borderless BORDERLESS;
    public static final DiscordStatus DISCORD_STATUS;
    public static final net.dreamvisual.fx.CheatRadar CHEAT_RADAR;
    public static final FriendChat FRIEND_CHAT;
    public static final net.dreamvisual.fx.NickTitle NICK_TITLE;
    public static final net.dreamvisual.fx.PlayerAlert PLAYER_ALERT;
    public static final net.dreamvisual.fx.ElytraHud ELYTRA_HUD;
    public static final net.dreamvisual.fx.KillBanner KILL_BANNER;
    public static final net.dreamvisual.fx.BreakProgress BREAK_PROGRESS;
    public static final net.dreamvisual.fx.PremiumLook.Aura PREMIUM_AURA;
    public static final net.dreamvisual.fx.PremiumLook.Trail PREMIUM_TRAIL;
    public static final PremiumTools.Invisible INVISIBLE;
    public static final PremiumTools.Cloud CLOUD_CONFIG;
    public static final net.dreamvisual.fx.Handy.DeathRecap DEATH_RECAP;
    public static final net.dreamvisual.fx.Handy.TotemPops TOTEM_POPS;
    public static final net.dreamvisual.fx.Handy.LagAlert LAG_ALERT;
    public static final net.dreamvisual.fx.Handy.ToolGuard TOOL_GUARD;
    public static final net.dreamvisual.fx.Handy.InventoryAlert INVENTORY_ALERT;
    public static final net.dreamvisual.helper.ServerPresets SERVER_PRESETS;
    public static final net.dreamvisual.fx.Tooltips TOOLTIPS;
    public static final ChatTools.Helper CHAT_HELPER;
    public static final ChatTools.Safe COMMAND_SAFE;
    public static final ChatTools.Auction AUCTION;
    public static final CommandBinds COMMAND_BINDS;
    public static final SoundMixer SOUND_MIXER;
    public static final FakePlayer FAKE_PLAYER;
    public static final Kits KITS;
    public static final Overlays.Streamer STREAMER;
    public static final WorldPlus.ItemPhysics ITEM_PHYSICS;
    public static final WorldPlus.ChunkAnimator CHUNKS;
    public static final WorldPlus.HitRange HIT_RANGE;
    public static final WorldPlus.Fullbright FULLBRIGHT;
    public static final WorldPlus.Slipstream SLIPSTREAM;
    public static final WorldPlus.Crystals CRYSTALS;
    public static final ArcVisuals.ArrowTags ARROW_TAGS;
    public static final Survival.Saturation SATURATION;
    public static final Survival.ArmorAlert ARMOR_ALERT;
    public static final Overlays.TabList TAB;
    public static final Overlays.BossBars BOSS_BARS;
    public static final MenuPrefs PREFS;
    public static final ThemeStudio THEMES;
    public static final List<Module> ALL;
    public static final List<HudModule> HUD;
    private static final Set<String> UTILITIES;

    private Modules() {}

    public static Category section(Module m) {
        if (Edition.LITE && m == OPTIMIZER) return m.category.section();
        return UTILITIES.contains(m.id) ? Category.UTILITY : m.category.section();
    }

    /** Modules registered by Lua scripts while they run. */
    public static final List<Module> SCRIPTED = new ArrayList<>();

    /** What the menu lists: ours and the scripts', without what trust mode switches off. */
    public static List<Module> everything() {
        if (SCRIPTED.isEmpty() && !Trust.ON && !Edition.LITE) return ALL;
        List<Module> out = new ArrayList<>(ALL);
        out.addAll(SCRIPTED);
        out.removeIf(Trust::blocks);
        return out;
    }

    public static List<Module> of(Category c) {
        List<Module> out = new ArrayList<>();

        for (Module m : everything()) {
            if (section(m) == c && !HolyFeatures.hidden(m)) {
                out.add(m);
            }
        }

        if (c == Category.VISUALS) {
            out.sort(Comparator.comparingInt((mx) -> mx.category.ordinal()));
        }

        return out;
    }

    static {
        HOLY_TRAP = new TrapZone(HOLY_ITEMS, TrapZone.Kind.TRAP);
        HOLY_BLAST_TRAP = new TrapZone(HOLY_ITEMS, TrapZone.Kind.BLAST);
        HOLY_STUN = new TrapZone(HOLY_ITEMS, TrapZone.Kind.STUN);
        ZONES = List.of(HOLY_TRAP, HOLY_BLAST_TRAP, HOLY_STUN);
        HOLY_THING = new ExplosiveThing(HOLY_ITEMS);
        HOLY_TNT = new TntZone(HOLY_ITEMS);
        ITEM_PARTS = List.of(HOLY_TRAP, HOLY_BLAST_TRAP, HOLY_STUN, HOLY_THING, HOLY_TNT);
        MARKS = new Waypoints();
        CHAT_COORDS = new ChatCoords();
        HOLY_EVENTS = new HolyEvents();
        ENCHANT_SEARCH = new EnchantSearch();
        DRILL = new DrillHelper();
        HOLY_EVENTS_HUD = new HolyEventsHud();
        ASPECT = new AspectRatio();
        MOTION_BLUR = new MotionBlur();
        AUTO_SPRINT = new AutoSprint();
        ITEM_SCROLLER = new ItemScroller();
        CLICK_PEARL = new ClickPearl();
        ZOOM = new ArcVisuals.Zoom();
        EMOTES = new Emotes();
        WINGS = new Wearables(
                "wings",
                "Крылья",
                "Крылья за спиной в 3-м лице: дышат стоя, машут на ходу, бьют в прыжке и полёте, складываются, когда крадёшься. Видят и другие игроки с Dream Visual.",
                "wings");
        BACKPACKS = new Wearables(
                "backpacks",
                "Рюкзаки",
                "Брендовый рюкзак на спине в 3-м лице: подпрыгивает на шагу, бегунки и брелоки качаются. Видят и другие игроки с Dream Visual.",
                "bodywear");
        HEADWEAR = new Wearables(
                "headwear",
                "Головные уборы",
                "Головной убор в 3-м лице: зверёк на голове, шапка-моб, НЛО, туча с дождём, аквариум, медуза и другие — у каждого своя анимация. Видят и другие игроки с Dream Visual.",
                "hat");
        KILLSOUND = new KillSound();
        HITSOUND = new HitSound();
        OPTIMIZER = new Optimizer();
        NOTIFY = new Notify.Prefs();
        SHULKER = new ShulkerPreview();
        SCREENSHOTS = new net.dreamvisual.helper.Screenshots();
        LIGHT_LEVELS = new net.dreamvisual.fx.LightLevels();
        BORDERLESS = new net.dreamvisual.fx.Borderless();
        DISCORD_STATUS = new DiscordStatus();
        CHEAT_RADAR = new net.dreamvisual.fx.CheatRadar();
        FRIEND_CHAT = new FriendChat();
        NICK_TITLE = new net.dreamvisual.fx.NickTitle();
        PLAYER_ALERT = new net.dreamvisual.fx.PlayerAlert();
        ELYTRA_HUD = new net.dreamvisual.fx.ElytraHud();
        KILL_BANNER = new net.dreamvisual.fx.KillBanner();
        BREAK_PROGRESS = new net.dreamvisual.fx.BreakProgress();
        PREMIUM_AURA = new net.dreamvisual.fx.PremiumLook.Aura();
        PREMIUM_TRAIL = new net.dreamvisual.fx.PremiumLook.Trail();
        INVISIBLE = new PremiumTools.Invisible();
        CLOUD_CONFIG = new PremiumTools.Cloud();
        DEATH_RECAP = new net.dreamvisual.fx.Handy.DeathRecap();
        TOTEM_POPS = new net.dreamvisual.fx.Handy.TotemPops();
        LAG_ALERT = new net.dreamvisual.fx.Handy.LagAlert();
        TOOL_GUARD = new net.dreamvisual.fx.Handy.ToolGuard();
        INVENTORY_ALERT = new net.dreamvisual.fx.Handy.InventoryAlert();
        SERVER_PRESETS = new net.dreamvisual.helper.ServerPresets();
        TOOLTIPS = new net.dreamvisual.fx.Tooltips();
        CHAT_HELPER = new ChatTools.Helper();
        COMMAND_SAFE = new ChatTools.Safe();
        AUCTION = new ChatTools.Auction();
        COMMAND_BINDS = new CommandBinds();
        SOUND_MIXER = new SoundMixer();
        FAKE_PLAYER = new FakePlayer();
        KITS = new Kits();
        STREAMER = new Overlays.Streamer();
        ITEM_PHYSICS = new WorldPlus.ItemPhysics();
        CHUNKS = new WorldPlus.ChunkAnimator();
        HIT_RANGE = new WorldPlus.HitRange();
        FULLBRIGHT = new WorldPlus.Fullbright();
        SLIPSTREAM = new WorldPlus.Slipstream();
        CRYSTALS = new WorldPlus.Crystals();
        ARROW_TAGS = new ArcVisuals.ArrowTags();
        SATURATION = new Survival.Saturation();
        ARMOR_ALERT = new Survival.ArmorAlert();
        TAB = new Overlays.TabList();
        BOSS_BARS = new Overlays.BossBars();
        PREFS = new MenuPrefs();
        THEMES = new ThemeStudio();
        ALL = new ArrayList<>();
        HUD = new ArrayList<>();
        ALL.addAll(List.of(
                HIT,
                SWING,
                SWING_ANIMATION,
                DAMAGE,
                KILL,
                MACE,
                PROJECTILE_HIT,
                TOTEM,
                POTION_FX,
                MARKER,
                OUTLINE,
                FRIENDS,
                TRAILS,
                JUMP,
                FEET,
                ARMOR_PAINT,
                CROSSHAIR,
                COMBO,
                HANDS,
                HANDS_FX,
                KNIVES,
                GUNS,
                CAPES,
                WINGS,
                BACKPACKS,
                HEADWEAR,
                EMOTES));
        ALL.addAll(List.of(KILLSOUND, KILL_MESSAGE, HITSOUND, OPTIMIZER, HIT_RANGE, SLIPSTREAM, ARROW_TAGS));
        ALL.addAll(List.of(FT_ITEMS, FT_EVENTS, FT_ENCHANT_SEARCH, FT_REGIONS, TOTEM_TRACKER, TOTEM_BAR));
        ALL.addAll(List.of(HIT_COLOR, HIT_BUBBLE, BODY_GLOW, HALO, CHINA_HAT, SELF_NAME, WORLD_PARTICLES));
        ALL.addAll(List.of(CHRISTMAS, FRAME_SYNC, PETS, GLASS_HOTBAR, TRACERS, DEATH_MARKER));
        ALL.addAll(List.of(USE_PROGRESS, FALL_DAMAGE, GLINT, DEATH_ANIM, THIRD_PERSON, COLOR_GRADE, REPLAY));
        ALL.add(UI_ANIMATIONS);
        ALL.add(CUSTOM_MODEL);
        ALL.addAll(List.of(AUTO_RECONNECT, PICKUP_LOG, LOCK_SLOT, RW_HELPER, CHEST_SORTER));
        ALL.addAll(List.of(
                SKY_SHADER,
                CUSTOM_FOG,
                CUSTOM_TIME,
                AMBIENCE,
                NO_RENDER,
                LOW_FIRE,
                LYRICS,
                BLOCK,
                PROJECTILES,
                PEARL_PARTICLES,
                HITBOXES,
                NAMETAGS,
                TNT,
                CONSUME,
                TRAJECTORIES,
                HOLY_ITEMS,
                MARKS,
                CHAT_COORDS,
                HOLY_EVENTS,
                ENCHANT_SEARCH,
                DRILL,
                ZOOM,
                ASPECT,
                MOTION_BLUR,
                AUTO_SPRINT,
                ITEM_SCROLLER,
                CLICK_PEARL,
                ITEM_PHYSICS,
                CHUNKS,
                FULLBRIGHT,
                CRYSTALS,
                SHULKER,
                SCREENSHOTS,
                LIGHT_LEVELS,
                BORDERLESS,
                DISCORD_STATUS,
                CHEAT_RADAR,
                // FRIEND_CHAT and NICK_TITLE need the Arcanic server: not listed in Dream Visual
                PLAYER_ALERT,
                ELYTRA_HUD,
                KILL_BANNER,
                BREAK_PROGRESS,
                PREMIUM_AURA,
                PREMIUM_TRAIL,
                // INVISIBLE and CLOUD_CONFIG need the Arcanic server: not listed in Dream Visual
                DEATH_RECAP,
                TOTEM_POPS,
                LAG_ALERT,
                TOOL_GUARD,
                INVENTORY_ALERT,
                SERVER_PRESETS,
                TOOLTIPS,
                CHAT_HELPER,
                COMMAND_SAFE,
                AUCTION,
                COMMAND_BINDS,
                SOUND_MIXER,
                STREAMER,
                KITS,
                FAKE_PLAYER,
                SATURATION,
                ARMOR_ALERT,
                TAB));
        HUD.addAll(List.of(
                new DynamicIsland(),
                TARGET,
                new HudElements.Potions(),
                new HudElements.HotKeys(),
                new HudElements.Cooldowns(),
                new HudElements.Armor(),
                new HudElements.Coordinates(),
                new HudElements.Keystrokes(),
                new HudElements.Status(),
                new net.dreamvisual.hud.Session(),
                new net.dreamvisual.hud.Minimap(),
                new net.dreamvisual.hud.Compass(),
                HOLY_EVENTS_HUD,
                NOTIFY,
                new Survival.LowHealth(),
                new Survival.Inventory(),
                BOSS_BARS));
        ALL.addAll(HUD);

        // the old Hand glow lives on inside Hands: its settings show there, under "Свечение предмета и шлейф"
        HANDS_FX.adoptItemGlow(HAND_GLOW);

        // every module that throws particles gets its own size and amount sliders
        for (Module m : new Module[] {
            HIT, KILL, MACE, PROJECTILE_HIT, TOTEM, POTION_FX, MARKER, SWING, JUMP, AMBIENCE, PROJECTILES, TRAILS
        }) m.particleControls();

        for (Module m : ALL) {
            for (Setting<?> st : m.settings) {
                st.markDefault();
            }
        }

        for (Setting<?> st : PREFS.settings) {
            st.markDefault();
        }

        for (Setting<?> st : THEMES.settings) {
            st.markDefault();
        }

        UTILITIES = Set.of("optimizer", "zoom", "auto_sprint", "item_scroller", "click_pearl", "combohelper");

        // the lite edition: no Utilities section. The optimizer stays, back in World where it comes from.
        if (Edition.LITE) {
            for (Module m : ALL) {
                if (m != OPTIMIZER && section(m) == Category.UTILITY) m.stripped = true;
            }
        }
    }
}
