# Changelog

All notable changes to Dream Visual are listed here, newest first.

## 1.10.0

- Friends chat redrawn: message bubbles, avatars, the last message in the list, a header for the conversation and a
  send button; without Premium it says what the chat is.
- Premium marks in the menu: a gold PREMIUM pill on Premium functions, a quieter "+ PREMIUM" on those with Premium parts.
- Nick Title (Players, Premium): a short coloured title over your nick that every Dream Visual player sees; the sync
  server passes it on only for Premium accounts.
- Players Nearby (Utility): a note when a player comes into view - the nick, the distance, whether it is a friend.
- Elytra HUD (Utility): speed, height above the ground, elytra durability and rockets while gliding.
- Premium, all checked by the server: Aura and Trail (sparks other Dream Visual players see around you and behind you),
  title styles (gradient, rainbow, pulse), Invisible (friends see you offline) and Cloud Settings (the whole
  configuration saved to the account and loaded on another PC).
- Free: Death Recap (who and what hurt you before you died), Totem Counter (totems burnt, over each player),
  Lag Alert (the server stopped answering), Tool Wear (the tool in hand is nearly broken), Inventory Full.
- Kill Banner (Combat): KILL, DOUBLE KILL, TRIPLE KILL... with the nick of who fell.
- Break Progress (Utility): a bar and a percent under the crosshair while a block is mined.
- The online part (accounts, friends, sync, chat, Premium) is no longer in this repository: the open-source
  build compiles stand-ins from src/offline and works on its own; the official client is built with the
  online part beside it.
- Motion Blur can no longer crash the game: a failure inside it switches the effect off and says so; it also checks
  the sizes and format of the frame it copies.

## 1.9.0

- Cheat radar (Combat): checks every hit of another player the server reports - reach, hits through walls, hits
  at someone they were not looking at, a snap of the head onto the target, and clicks per second. A score builds up and
  fades; players past it get a mark over the head ("suspect" or "cheater" with the reason) and a line in chat.
- Friends chat (Utility, Premium): messages to a friend or to a group of up to 10 friends through Dream Visual, so a mute
  on a game server does not reach them. A window with the groups and the conversations, its own key, new messages in
  the game's chat, and "@@ text" there answers. The server checks Premium.

## 1.8.9

- The old entry name is gone everywhere; only the direct address of the main server is left as the way past Cloudflare.

## 1.8.8

- The way past Cloudflare (for players in Russia) and the sync line now go straight to the main server; the old
  entry server is gone. Lua scripts cannot reach the new direct address either.

## 1.8.7

- Discord status: while you play, your Discord profile shows Dream Visual - the logo, the mod's version and the server
  (a bare IP stays hidden). The module "Статус в Discord" turns it off or hides the server.

## 1.8.6

- Lua: `m:blocks` - a block picker with every block as a small icon, as in the creative inventory, with search.
- Lua: `player.pos` and `player.yaw` in a `tick` handler give this tick's exact values instead of the frame's in-between ones.

## 1.8.5

- HUD: new icons for session stats (a chart) and for ping in the status strip.

## 1.8.4

- Lua: `player.moveYaw` steers where the player walks and sprint-jumps apart from the camera, which stays free;
  `player.model` turns only how your own model is drawn; `world.collision` gives the top of what can be stood on.

## 1.8.3

- Lua Scripts (renamed from Lua): a script's modules are on the first time it runs, and `render` draws over open
  windows too, so a script dropped into the folder and switched on works at once.
- Lua plays the game: the game's keys (`input`), looking, hitting, interacting, using, placing and breaking blocks,
  inventory clicks and the hotbar, the game's options, particles, light and height; every loaded entity and block.
- Lua moves and sizes any HUD element, ours too (`hud.move`, `hud.scale`).
- Scripts cannot reach the Dream Visual servers; files outside the scripts folder and Java stay closed as before.
- The script log names the script again.

## 1.8.2

- Main menu look (the swatch at the top right of the main menu, or Menu in the settings): its animations, the
  background following the cursor, and an own background picture (PNG or JPEG).
- Accounts: the x on a profile removes it (the profile took the click before); Delete removes the one under the
  mouse; a Microsoft account asks for a second press.

## 1.8.1

- Lua: the `overlay` event draws over the open window (a chest, the inventory, a furnace); `client.container()` gives
  the open container's window in screen pixels and `draw.guiScale()` the game's GUI scale.
- Lua: `client.screen()` and the `screen` event name the window the same way in every build: `chest`,
  `large_chest`, `inventory`, `hopper`, `furnace` and so on (they gave the class's inner name before).

## 1.8

- Minimap: the land around you from above in the colours of the game's maps, round or square, turning with the
  camera or north up, with your marks and north on it; moved in the HUD editor and sized with its Size slider.
  Land only - no players or mobs.
- Compass: a strip across the top with the directions, degrees and your marks.
- Session: time played, kills, deaths, K/D, kill streak and totems this game. Premium: the same for all time, kept
  on the server.
- Status: the clock, FPS and ping in one strip.
- Chat: the time in front of each message (a click on it copies the message) and search with Ctrl+F.
- Screenshots: F2 copies the picture to the clipboard at once; a gallery of all of them.
- Death mark: where you died is marked and written in the chat, copied with a click.
- Light levels: the blocks where mobs can spawn, red at any time, yellow at night.
- Borderless window: the game over the whole screen without a frame, instant Alt+Tab.
- Server presets: a preset saved for a server is put on when you join it.
- Item tooltips: a frame in the item's rarity colour and its durability.
- Premium minimap frames (Neon, Gold, Ice, Flame), handed out by the server only.
- Premium from Russia: when Cloudflare or a block answers instead of our server, the game moves to ru.dream.su,
  also when the launcher reached dream.su at the start.
## 1.7

- Premium skins and backpacks work from Russia without a VPN: when dream.su does not answer, the game uses the
  ru.dream.su entry, the way the launcher does.
- Premium files come sealed for the player's own session and are opened only in memory.

## 1.6.1

- Knife and weapon studio: the left hand has its own offsets and size for each skin, like the right one.
- Size in the cosmetics studio grows and shrinks a piece where it is, without moving it.
- The cosmetics studio shows the piece you clicked, not the one you wear.

## 1.6

- Studio for wings, backpacks and headwear (right click in the wardrobe): size, offsets, tilt and turn.
- Hands in the knife and weapon studio: where the hands sit and how large they are, the left hand on its own.
- The menu moves when dragged by its top bar and keeps its place.
- Trust mode is started from the launcher: modules that act for the player and Lua are off for that game.

## 1.5

- Lua: scripts add their own modules to the menu and HUD elements to the HUD editor, draw on screen and over the
  world, read the player, the world in sight, the inventory and chat, send chat messages and commands, bind keys,
  play sounds, switch and set our modules, change the theme, load configs, keep data, use timers, JSON and HTTPS.
  The reference is API.md next to the scripts; the Lua page is the list of scripts.
- Premium backpacks with exclusive prints and a Labubu on each: Gucci Flora, Louis Vuitton Multicolore, Dior Oblique.
  Their models come from the Dream Visual API; only Premium accounts show them to others.
- The sidebar shows the Dream Visual account and its plan: Beta, Premium or Free.
- Removed trust mode and the dark/light and wide-menu buttons in the header (themes are in Theme Studio).

## 1.4

- The Dream Visual A replaces the cauldron: the mod icon, the intro animation, the menu mark and the nametag badge.
- Theme Studio (Client → Theme Studio): ten ready themes, every menu colour with the colour picker, menu opacity and
  a code to share a theme.
- Lua (Tools → Lua): your own scripts from config/dreamvisual/scripts, run in a sandbox.
- World Lyrics: sign in to Yandex Music or Spotify and take the lyrics straight from there, as the first or a second
  source next to lrclib, YouTube Music and NetEase.

## 1.3

- Premium AWP skins: AWP | Asimov, AWP | Dragon Lore and AWP | Information Flow, sharp paint with highlights.
  Their textures come from the Dream Visual API to Premium accounts only; without Premium the wardrobe shows them locked.
- Premium keys are gone: the developers give Premium to an Dream Visual account.

## 1.2

- FunTime Helper: events of the FunTime servers, item zones and server tools.
- Friends: a friends page, friend cards, their inventory, friend highlight; middle click a player to add or remove.
- Pings: mark a place, an enemy or loot for your friends; an interaction menu.
- World Lyrics: the song playing on your PC sings line by line in the world; when no lyrics are found, Whisper
  recognises the words.
- FastSwap: swap an item for another in the chosen hand on a key.
- No Render is back and covers all particles, screen overlays, camera shake, fog, weather and HUD parts.
- A new crosshair page, chest sorting, slot locking, see-invisible, low fire, interface animations.
- The menu can be resized from its bottom-right corner.
- Translations: the English interface no longer shows Russian text; feature and section names are in English.
- Removed the proxy screen.

## 1.6.7

- Main menu: singleplayer and multiplayer are horizontal cards in the same style as "Visual settings".
- Kill sounds and hit sounds with their own volume; the vanilla hit sound can be muted while a hit sound is on.
- Optimizer module with three profiles (Balance, Max FPS, Ultra); it also switches the bundled optimisation mod.
- Wardrobe: capes, knives, headwear, backpacks, wings and pets, each in its own tab.
- Cosmetics and emotes are shared between players who signed in through the launcher.
- Presets: one row per preset with an active one, "save over it", share by a code and delete; All / Local / Cloud tabs;
  a new preset can be marked as made for the current server.
- The language is picked from a list in the same dialog style.

## 1.6.6

- New singleplayer and multiplayer cards in the main menu: dark surface, accent colours, illustrations that follow
  the cursor.
- Hovering a card no longer moves its neighbours or changes the click area.
- The cards work in Russian and English, in a small window and from the keyboard.

## 1.6.5

- English interface: Settings → English / Русский, applied without a restart.
- Menus, descriptions, settings, modes, HUD and notifications are translated.
- Search finds modules in both languages whatever language is selected.

## 1.6.4

- Dynamic Island rebuilt: compact pill with the clock on the left, FPS and connection on the right.
- Music on the island: cover, title, artist and a player with progress, pause and track switching. Reads the Windows
  media session, so it works with any player that reports there.
- Cloth capes: 16 segments, turning and wind.
- Fixed camera and hand bobbing jumping when walking speed changes.

## 1.6.3

- The off-hand item is held at the end of the visible hand next to a knife; it no longer tilts or drops off screen.
- Fixed the mirrored grip for a left main hand and for a knife in the off hand.

## 1.6.2

- Block highlight follows the block under the crosshair every frame, without delay or sliding between blocks.
- Highlight defaults: 2 px lines, 30% fill, static outline; pulse and wave modes. The vanilla outline is hidden while
  ours is on.

## 1.6.1

- New Dynamic Island: one compact pill, opening animation when you join a world or a server, smooth width changes.

## 1.6.0

- Main menu layout: logo and profile on the left, large game cards on the right, separate visual settings.
- The logo animation plays once at start and stays on its last frame.

## 1.5.0

- New main menu with four shader backgrounds (Ember, Nebula, Silk, Contour) and keyboard focus.
- Local profile manager: add, select and remove offline profiles.

## 1.4.0

- Dream Visual logo in the Dynamic Island, the menus and the loading screens.
- Custom resource loading screen with smooth progress.

## 1.3.0

- Animated shader background in the menus and loading screens.
- Target ESP and jump circles draw with their own shader; marker size from 0.1× to 2×.

## 1.2.0

- Module cards stay in their columns; hovering only changes the highlight.
- Compact floating colour picker: hue bar, alpha, pipette, saved colours, copy and paste of hex values.
- Clicking a knife card selects the knife.

## 1.0.0 – 1.1.0

- Animated melee skins with draw, idle, inspect and attack animations, in first and third person.
- Hand and item shaders: 28 modes with colour, speed and density.
- Target ESP styles (Vortex, Brackets, Orbit, Garland, Marker) and jump circle styles (Storm, Pool, Rings, Explosion).
- Modules: BlockOverlay, ProjectileTrails, ElytraTrails, Fireflies, BetterRain, Blizzard, Hitboxes, NameTags,
  TNTTimer, ConsumeESP, Predictions, Weather, Zoom, NoRender.
