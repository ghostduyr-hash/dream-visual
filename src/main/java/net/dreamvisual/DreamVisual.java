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
package net.dreamvisual;

import com.mojang.blaze3d.platform.InputConstants.Type;
import net.dreamvisual.arc.ClothSimulations;
import net.dreamvisual.arc.HandMovement;
import net.dreamvisual.arc.HandShaders;
import net.dreamvisual.arc.KnifeStudio;
import net.dreamvisual.arc.MeleeAnimator;
import net.dreamvisual.arc.MeleeShots;
import net.dreamvisual.arc.MeleeSkins;
import net.dreamvisual.core.Config;
import net.dreamvisual.core.Integrity;
import net.dreamvisual.core.Module;
import net.dreamvisual.core.Modules;
import net.dreamvisual.core.Sync;
import net.dreamvisual.emote.EmoteWheel;
import net.dreamvisual.emote.Emotes;
import net.dreamvisual.fx.AmbienceWeather;
import net.dreamvisual.fx.ArcChams;
import net.dreamvisual.fx.Effects;
import net.dreamvisual.fx.ExplosiveThing;
import net.dreamvisual.fx.ItemScroller;
import net.dreamvisual.fx.OptimizerMod;
import net.dreamvisual.fx.Studio;
import net.dreamvisual.fx.TntZone;
import net.dreamvisual.fx.TrapZone;
import net.dreamvisual.fx.WorldFx;
import net.dreamvisual.fx.impact.ImpactEffects;
import net.dreamvisual.helper.EnchantSearch;
import net.dreamvisual.helper.HolyFeatures;
import net.dreamvisual.helper.ItemCatalog;
import net.dreamvisual.helper.Kits;
import net.dreamvisual.helper.Pings;
import net.dreamvisual.helper.ShulkerPreview;
import net.dreamvisual.helper.Waypoints;
import net.dreamvisual.hud.DynamicIsland;
import net.dreamvisual.hud.FriendCards;
import net.dreamvisual.hud.HudElements;
import net.dreamvisual.hud.HudModule;
import net.dreamvisual.hud.HudRenderer;
import net.dreamvisual.hud.Notify;
import net.dreamvisual.hud.TargetHud;
import net.dreamvisual.lua.Scripts;
import net.dreamvisual.media.Music;
import net.dreamvisual.render.Px;
import net.dreamvisual.render.TexWarm;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DreamVisual implements ClientModInitializer {
    private static int worldFxErrors, seasonErrors;
    public static final String ID = "dreamvisual";
    private static final Logger LOGGER = LoggerFactory.getLogger("dreamvisual");
    private static KeyMapping menuKey;
    private static KeyMapping inspectKey;
    private static KeyMapping emoteKey;
    private static KeyMapping markKey;
    private static KeyMapping acceptKey;

    public void onInitializeClient() {
        long started = System.nanoTime();
        LOGGER.info(
                "Dream Visual ({} edition): {} build (signer fingerprint {})",
                net.dreamvisual.core.Edition.name(),
                Integrity.official() ? "official signed" : "unverified (self-built or modified)",
                Integrity.fingerprint().isEmpty() ? "none" : Integrity.fingerprint());
        Sync.pickApi();
        long tConfig = System.nanoTime();
        Config.load();
        LOGGER.info("Dream Visual: modules and config in {} ms", (System.nanoTime() - tConfig) / 1_000_000L);
        // ZakoOpt is always on, whatever the Optimizer module says
        OptimizerMod.set(true);
        net.dreamvisual.fx.Optimizer.startup();
        ClientTickEvents.END_CLIENT_TICK.register(OptimizerMod::guard);
        // Discord direct messages: signs back in by itself, then runs Discord's callbacks every tick
        ClientTickEvents.END_CLIENT_TICK.register(new ClientTickEvents.EndTick() {
            private boolean started;

            @Override
            public void onEndTick(net.minecraft.client.Minecraft mc) {
                if (!this.started) {
                    this.started = true;
                    net.dreamvisual.discord.DiscordChat.startup();
                }
                net.dreamvisual.discord.DiscordChat.tick();
            }
        });
        net.dreamvisual.core.MemoryTrim.apply(); // unused heap goes back to Windows
        ClientPlayConnectionEvents.JOIN.register((ClientPlayConnectionEvents.Join) (handler, sender, mc) -> {
            net.dreamvisual.core.Lunar.warnWrongJar();
        });
        ClientPlayConnectionEvents.JOIN.register((ClientPlayConnectionEvents.Join) (handler, sender, mc) -> {
            for (HudModule h : Modules.HUD) {
                if (h instanceof DynamicIsland island) {
                    island.joined();
                }
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((ClientPlayConnectionEvents.Disconnect) (handler, mc) -> {
            for (HudModule h : Modules.HUD) {
                if (h instanceof DynamicIsland island) {
                    island.disconnected();
                }
            }
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register((ClientLifecycleEvents.ClientStopping) (mc) -> {
            HandShaders.close();
            Music.close();
        });
        KeyMapping.Category cat = Category.register(Identifier.fromNamespaceAndPath("dreamvisual", "main"));
        menuKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.dreamvisual.menu", Type.KEYSYM, net.dreamvisual.core.Lunar.menuKey(), cat));
        inspectKey =
                KeyBindingHelper.registerKeyBinding(new KeyMapping("key.dreamvisual.inspect", Type.KEYSYM, 71, cat));
        markKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.dreamvisual.mark", Type.KEYSYM, 78, cat));
        emoteKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.dreamvisual.emotes", Type.KEYSYM, 66, cat));
        acceptKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.dreamvisual.friend_accept", Type.KEYSYM, 89, cat));
        Emotes.register();
        TrapZone.register();
        HolyFeatures.register();
        ItemScroller.register();
        ItemCatalog.register();
        Waypoints.register();
        Studio.register();
        net.dreamvisual.fx.TitleScene.register();
        KnifeStudio.register();
        net.dreamvisual.helper.FtEvents.register();
        net.dreamvisual.fx.FtRegions.register();
        net.dreamvisual.hud.Totems.register();
        net.dreamvisual.hud.Session.register();
        net.dreamvisual.fx.Tooltips.register();
        net.dreamvisual.helper.ServerPresets.register();
        SelfTest.register();
        net.dreamvisual.fx.Extras.register();
        net.dreamvisual.helper.ServerTools.register();
        net.dreamvisual.helper.ChestSorter.register();
        TntZone.register();
        EnchantSearch.register();
        ExplosiveThing.register();
        ShulkerPreview.register();
        Kits.register();
        Scripts.register();
        // "@@ text" in the game's chat goes to the Dream Visual chat and never to the game server
        net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents.ALLOW_CHAT.register(
                m -> !(Modules.FRIEND_CHAT.enabled() && net.dreamvisual.core.ArcChat.fromGameChat(m)));
        net.dreamvisual.media.MusicAccounts.load();
        ClientTickEvents.END_CLIENT_TICK.register((ClientTickEvents.EndTick) (mc) -> {
            try {
                Scripts.tick();
                net.dreamvisual.media.MusicAccounts.tick();
            } catch (RuntimeException e) {
                LOGGER.debug("Lua tick failed", e);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register((ClientTickEvents.EndTick) (mc) -> {
            HandMovement.tick(mc);
            MeleeShots.tick(mc);
            MeleeSkins.tickAnimators();
            if (mc.level != null) {
                ClothSimulations.getInstance().tickAll(mc.level);
            } else {
                ClothSimulations.getInstance().clear();
            }

            while (inspectKey.consumeClick()) {
                if (mc.screen == null && (Modules.KNIVES.enabled() || Modules.GUNS.enabled())) {
                    MeleeAnimator.getInstance().onInspect();
                }
            }

            while (menuKey.consumeClick()) {
                if (mc.screen == null) {
                    mc.setScreen(new net.dreamvisual.gui.dream.ClickGui(null));
                }
            }

            while (markKey.consumeClick()) {
                if (mc.screen == null && Modules.MARKS.enabled()) {
                    Modules.MARKS.key();
                }
            }

            while (acceptKey.consumeClick()) {
                if (mc.screen == null) {
                    FriendCards.acceptNewest();
                }
            }

            FriendCards.keyName(acceptKey.getTranslatedKeyMessage().getString());
            Pings.tick(mc);

            while (emoteKey.consumeClick()) {
                if (mc.screen == null && mc.player != null && Modules.EMOTES.enabled()) {
                    mc.setScreen(new EmoteWheel(emoteKey));
                }
            }

            for (Module m : Modules.ALL) {
                if (m.enabled()) {
                    try {
                        m.tick();
                    } catch (RuntimeException e) {
                        LOGGER.debug("Client tick failed", e);
                    }
                }
            }

            try {
                net.dreamvisual.fx.Seasons.tick(); // also with Ambience off: the leaves go back to green
            } catch (RuntimeException e) {
                if (seasonErrors++ < 3) LOGGER.warn("Seasons tick failed", e);
            }
            net.dreamvisual.gui.dream.DevTour.tick();
            try {
                net.dreamvisual.fx.WeatherFx.tick();
            } catch (RuntimeException e) {
                System.err.println("[DreamVisual] weather tick: " + e);
            }

            Config.tick();
            TexWarm.pump(4000000L);
            Notify.tick(mc);

            try {
                Sync.tick(mc);
            } catch (RuntimeException e) {
                LOGGER.debug("Client tick failed", e);
            }

            try {
                EmoteWheel.warm(mc);
            } catch (RuntimeException e) {
                LOGGER.debug("Client tick failed", e);
            }

            Effects.tick();
            if (Modules.MARKER.enabled()) {
                TargetHud.update();
            }
        });
        AttackEntityCallback.EVENT.register((AttackEntityCallback) (player, level, hand, entity, hit) -> {
            if (level.isClientSide() && player == Minecraft.getInstance().player) {
                if (Modules.HIT.enabled()) {
                    Modules.HIT.onAttack(player, entity);
                }

                if (Modules.KILL.enabled()) {
                    Modules.KILL.onAttack(entity);
                }

                ImpactEffects.attack(entity);
                if (Modules.KILLSOUND.enabled()) {
                    Modules.KILLSOUND.onAttack(entity);
                }

                if (Modules.KILL_MESSAGE.enabled()) {
                    Modules.KILL_MESSAGE.onAttack(entity);
                }

                if (Modules.HITSOUND.enabled()) {
                    Modules.HITSOUND.onAttack(entity);
                }

                if (Modules.COMBO.enabled()) {
                    Modules.COMBO.onAttack(player, entity);
                }

                TargetHud.hit(entity);
                Scripts.attack(entity);
            }

            return InteractionResult.PASS;
        });
        UseItemCallback.EVENT.register((UseItemCallback) (player, level, hand) -> {
            if (level.isClientSide() && player == Minecraft.getInstance().player && Modules.POTION_FX.enabled()) {
                Modules.POTION_FX.used(player.getItemInHand(hand));
            }

            return InteractionResult.PASS;
        });
        ClientPreAttackCallback.EVENT.register((ClientPreAttackCallback) (mc, player, clicks) -> {
            if (clicks > 0) {
                HudElements.Clicks.click();
            }

            return false;
        });
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((WorldRenderEvents.BeforeBlockOutline)
                (ctx, state) -> !Modules.BLOCK.enabled() || !Modules.BLOCK.outline.on());
        WorldRenderEvents.END_MAIN.register(AmbienceWeather::render);
        WorldRenderEvents.END_MAIN.register(AmbienceWeather::potionWaves);
        WorldRenderEvents.END_MAIN.register(AmbienceWeather::grade);
        WorldRenderEvents.END_MAIN.register(ArcChams::render);
        WorldRenderEvents.AFTER_ENTITIES.register((WorldRenderEvents.AfterEntities) (ctx) -> {
            try {
                WorldFx.render(ctx);
            } catch (RuntimeException e) {
                if (worldFxErrors++ < 3) LOGGER.warn("World effects failed", e);
            }
        });
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath("dreamvisual", "hud"),
                (g, dt) -> HudRenderer.renderAll(g));
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath("dreamvisual", "lua"),
                (g, dt) -> Scripts.render(g));
        HudElementRegistry.replaceElement(VanillaHudElements.FOOD_BAR, (vanilla) -> (g, dt) -> {
            vanilla.render(g, dt);
            Modules.SATURATION.overlay(g);
            Modules.TOTEM_BAR.render(g);
        });
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.CROSSHAIR, Identifier.fromNamespaceAndPath("dreamvisual", "use_fall"), (g, dt) -> {
                    Modules.USE_PROGRESS.render(g);
                    Modules.FALL_DAMAGE.render(g);
                });
        HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, (vanilla) -> (g, dt) -> {
            if (!Modules.GLASS_HOTBAR.render(g)) {
                vanilla.render(g, dt);
            }
        });
        HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, (vanilla) -> (g, dt) -> {
            if (!Modules.BOSS_BARS.enabled()) {
                vanilla.render(g, dt);
            }
        });
        HudElementRegistry.replaceElement(VanillaHudElements.PLAYER_LIST, (vanilla) -> (g, dt) -> {
            if (Modules.TAB.enabled()) {
                Modules.TAB.render(g);
            } else {
                Modules.UI_ANIMATIONS.tab(g, () -> vanilla.render(g, dt));
            }
        });
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, (vanilla) -> (g, dt) -> {
            if (Modules.CROSSHAIR.enabled()) {
                if (!Minecraft.getInstance().options.hideGui) {
                    Modules.CROSSHAIR.render(g);
                }
            } else {
                vanilla.render(g, dt);
            }

            if (Modules.COMBO.enabled()
                    && !Minecraft.getInstance().options.hideGui
                    && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
                Px.begin(g);

                try {
                    Modules.COMBO.render(g);
                } finally {
                    Px.end(g);
                }
            }
        });
        LOGGER.info("Dream Visual: client init in {} ms", (System.nanoTime() - started) / 1_000_000L);
    }
}
