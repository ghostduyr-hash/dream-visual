# Dream Visual

A free and open-source visual client for Minecraft 1.21.11, built on [Fabric](https://fabricmc.net/).
Hit effects, hand animations, a custom HUD, melee skins and cosmetics that every Dream Visual player can see.
Dream Visual only changes what you see: it never touches game mechanics or sends anything that would give an
advantage.

Based on [Arcanic Visuals](https://github.com/arcanic-su/arcanic) (GPL-3.0). Dream Visual is a fork and is not affiliated with Arcanic.

## Building

```
./gradlew build
```

The jar is written to `build/libs/`.

## License

This project is subject to the [GNU General Public License v3.0](LICENSE). This does only apply for source code
located directly in this clean repository. During the development and compilation process, additional source code may
be used to which we have obtained no rights. Such code is not covered by the GPL license.

For those who are unfamiliar with the license, here is a summary of its main points. This is by no means legal advice
nor legally binding.

*Actions that you are allowed to do:*

- Use
- Share
- Modify

*If you do decide to use ANY code from the source:*

- **You must disclose the source code of your modified work and the source code you took from this project. This means
  you are not allowed to use code from this project (even partially) in a closed-source and/or obfuscated
  application.**
- **You must state clearly and obviously to all end users that you are using code from this project.**
- **Your application must also be licensed under the same license.**

Bundled third-party mods keep their own licenses, see [third-party](third-party).

## Jar signing

Official releases are signed with a private key that is not part of this repository (see `signing/`,
gitignored). `net.dreamvisual.core.Integrity` checks the running jar's signature against the known public
fingerprint and reports whether it is that exact official build — a self-built jar from this source (which
the GPL-3.0 license above fully allows) is simply unsigned, and a jar edited after the fact fails the
check outright, the same way an invalid code signature does on a desktop app. It does not block startup or
disable anything by itself; it only gives a server, or the closed-source online backend, something honest
to check before trusting a connecting client.

## Contributing

We welcome contributions! Please read our [coding standards](.github/CODING_STANDARDS.md) before opening a pull
request.

## Setting up a workspace

Dream Visual uses Gradle. Gradle itself needs Java 25 to run Loom; the mod is compiled for Java 21.

1. Clone the repository: `git clone https://github.com/arcanic-su/arcanic`
2. Open the folder as a Gradle project in your IDE (IntelliJ IDEA is recommended).
3. Run `./gradlew genSources` once to get readable Minecraft sources.
4. Start the game with `./gradlew runClient`, or build the jar with `./gradlew build` (output in `build/libs`).

## Project layout

| Path | What is there |
|---|---|
| `src/main/java/net/dreamvisual/core` | modules, settings, config, theme, sync with other players |
| `src/main/java/net/dreamvisual/fx` | visual effects: hits, trails, outlines, sky, trajectories |
| `src/main/java/net/dreamvisual/hud` | HUD elements, dynamic island, target HUD |
| `src/main/java/net/dreamvisual/gui` | menus and screens |
| `src/main/java/net/dreamvisual/arc` | melee skins (animated knives) and cloth capes |
| `src/main/java/net/dreamvisual/cosmetic` | hats, pets, wings, backpacks |
| `src/main/java/net/dreamvisual/mixin` | Mixins into Minecraft |

## Open-source build

This repository builds a complete mod that works on its own. The online part of the official client (accounts,
friends, sync, chat, Premium) is not here: in its place the build compiles the stand-ins from `src/offline`, which
have the same calls and nothing behind them. The official client comes from the launcher or as a ready .jar.
