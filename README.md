<div align="center">

# <img src="docs/logo/lionengine-vector.svg" height="240" alt="LionEngine"/>

**A Java 2D game engine: one game code base for desktop, Android, iOS and web browsers, testable without a window.**

Born from the [Lionheart Remake](https://lionheart.b3dgs.com) project.

[![Build](https://img.shields.io/github/actions/workflow/status/b3dgs/lionengine/build.yml?branch=main&label=build&logo=github)](https://github.com/b3dgs/lionengine/actions/workflows/build.yml?query=branch%3Amain)
[![Version](https://img.shields.io/badge/dynamic/xml?url=https%3A%2F%2Fraw.githubusercontent.com%2Fb3dgs%2Flionengine%2Fmain%2Fpom.xml&query=%2F*%5Blocal-name%28%29%3D%27project%27%5D%2F*%5Blocal-name%28%29%3D%27version%27%5D&label=version&color=yellow)](https://github.com/b3dgs/lionengine/milestone/35)
[![Java](https://img.shields.io/badge/Java-21%2B-orange?logo=openjdk&logoColor=white)](docs/decisions/0393-java-21-for-the-whole-engine-and-its-desktop-systems.md)
[![Platforms](https://img.shields.io/badge/platforms-Windows%20%7C%20Linux%20%7C%20macOS%20%7C%20Android%20%7C%20iOS%20%7C%20Web-blue)](docs/engine-features.md)
[![License](https://img.shields.io/github/license/b3dgs/lionengine)](LICENSE)

[![Quality gate](https://img.shields.io/sonar/quality_gate/b3dgs_lionengine?server=https%3A%2F%2Fsonarcloud.io&logo=sonarqubecloud)](https://sonarcloud.io/summary/overall?id=b3dgs_lionengine)
[![Coverage](https://img.shields.io/sonar/coverage/b3dgs_lionengine?server=https%3A%2F%2Fsonarcloud.io&logo=sonarqubecloud)](https://sonarcloud.io/component_measures?id=b3dgs_lionengine&metric=coverage)
[![Tests](https://img.shields.io/sonar/tests/b3dgs_lionengine?server=https%3A%2F%2Fsonarcloud.io&logo=sonarqubecloud)](https://sonarcloud.io/component_measures?id=b3dgs_lionengine&metric=tests)

**[📖 Tutorial](https://b3dgs.github.io/lionengine/) · [🚀 Sample project](https://github.com/b3dgs/sample-project) · [🎬 Trailer](#-see-it-in-motion) · [🎮 Play the games](https://b3dgs.github.io/lionengine/05-play/) · [🧩 Features](docs/engine-features.md) · [🎤 Presentation](presentation/README.md)**

</div>

---

LionEngine is a library (an optional editor edits its data files): you write a game in Java against small engine contracts, and the engine runs it in a desktop window (Java AWT, or OpenGL through LWJGL), on Android (OpenGL ES 2.0, from API 26), on iOS (OpenGL ES 2.0, from iOS 15), in a web page (WebGL, WebAssembly or JavaScript) or headless in a test.

<p align="center">
  <a href="https://b3dgs.github.io/lionengine/play/?arg=crimson-fell"><img src="docs/images/showcase-crimson-fell.png" width="9%" alt="Crimson Fell, the medieval duel of the showcase"/></a>
  <a href="https://b3dgs.github.io/lionengine/play/?arg=windfall-ridge"><img src="docs/images/showcase-windfall-ridge.png" width="9%" alt="Windfall Ridge, the artillery game of the showcase"/></a>
  <a href="https://b3dgs.github.io/lionengine/play/?arg=copper-coast"><img src="docs/images/showcase-copper-coast.png" width="9%" alt="Copper Coast, the road racer of the showcase"/></a>
  <a href="https://b3dgs.github.io/lionengine/play/?arg=bog-and-bone"><img src="docs/images/showcase-bog-and-bone.png" width="9%" alt="Bog and Bone, the real-time strategy game of the showcase"/></a>
  <a href="https://b3dgs.github.io/lionengine/play/?arg=grim-hollow"><img src="docs/images/showcase-grim-hollow.png" width="9%" alt="Grim Hollow, the hack and slash of the showcase"/></a>
  <a href="https://b3dgs.github.io/lionengine/play/?arg=fox-hop"><img src="docs/images/showcase-fox-hop.png" width="9%" alt="Fox Hop, the platform game of the showcase"/></a>
  <a href="https://b3dgs.github.io/lionengine/play/?arg=star-moth"><img src="docs/images/showcase-star-moth.png" width="9%" alt="Star Moth, the shooter of the showcase"/></a>
  <a href="https://b3dgs.github.io/lionengine/play/?arg=pearl-puff"><img src="docs/images/showcase-pearl-puff.png" width="9%" alt="Pearl Puff, the maze chase of the showcase"/></a>
  <a href="https://b3dgs.github.io/lionengine/play/?arg=neon-rally"><img src="docs/images/showcase-neon-rally.png" width="9%" alt="Neon Rally, the ball game of the showcase"/></a>
  <a href="https://b3dgs.github.io/lionengine/play/?arg=tech-demos"><img src="docs/images/showcase-tech-demos.png" width="9%" alt="Tech Demos, one capability of the engine at a time"/></a>
</p>
<p align="center"><em>The nine games and the technical demos of <code>lionengine-showcase</code>, written on the public API of the engine (screenshots of the AWT platform). <strong>Click one to play it in your browser.</strong></em></p>

## 🎬 See it in motion

<p align="center">
  <a href="https://lionengine.b3dgs.com/v11/videos/crimson-fell-trailer.mp4"><img src="docs/images/crimson-fell-trailer.png" width="640" alt="Play the trailer of Crimson Fell: two soldiers cross blades at dusk, in front of the mountains and of two distant armies"/></a>
</p>
<p align="center"><em>▶ <a href="https://lionengine.b3dgs.com/v11/videos/crimson-fell-trailer.mp4">The trailer of Crimson Fell</a>, the medieval duel of the showcase: one minute, with sound.</em></p>

Every picture of the trailer is the game itself, written in Java on the public API of the engine. What it shows of the engine:

| In the trailer | From the engine |
|---|---|
| Soldiers that change weapon, shield and armor in the menu, and lose a head, an arm or a leg | Skeleton figures: bones, slots and animations read from data |
| Dawn, day, dusk and night in one match | A theme cycle with a sky palette per line (raster colors) and a light that tints the scene |
| Mountains, forest, two distant armies, and a view that widens when the soldiers part | Parallax scenery, a ground drawn in depth and a camera that frames and zooms |
| Rain, storm, snow, fog, dust, blood and sparks | Particle emitters with wind, ground and tint |
| A blow that slows the time down | The time scale of the game loop |
| Menus, bars, banners and texts | The menu and text components, with strings in six languages |
| Blows, shields, weather and crowd under the music | The software mixer: voices with gain, pan, pitch and filter |

The pictures were not filmed from a screen: the game ran without a window, frame by frame, on the headless platform of the tests, and the AWT renderer handed over each frame, which is also how the engine tests a whole game. The music is a band arrangement of the tune of the game.

## ✨ Why LionEngine

- **Same game everywhere.** The game talks to engine contracts only; windows, renderers, input devices and audio outputs are plug-in modules. The examples run one scene unchanged on AWT, LWJGL and Android.
- **Deterministic by design.** A fixed-step simulation (60 updates per second by default) drawn with interpolation, a seeded random generator, and the same results for the same inputs and steps, whatever the frame rate of the screen.
- **Testable without hardware.** A headless platform, a recording renderer, a fake audio backend and a controllable clock: a whole game runs in a unit test.
- **Predictable cost.** No reflection, no hidden thread (the one documented thread of the shared modules decodes the streamed music while it plays), no allocation on the per-frame paths; a step of 1,000 objects with four behaviors has a budget of 1 ms, checked by a benchmark.
- **Documented for people and for AI agents.** Every public type has Javadoc, every capability has a compiled example, and the API index tells which type solves which task.

## 🧩 Features

| Area | What a game gets |
|---|---|
| Game loop and scenes | Fixed-step loop, pause, slow motion, background loading with progress; scenes, overlays (pause menu) and a declared scene flow |
| Rendering | A logical resolution scaled to any window (fit, whole multiples, stretch), layers and views, windowed, borderless and exclusive full screen, output filters (smooth, pixel-art scaler, CRT, custom and libretro shaders) |
| Images and sprites | PNG and GIF everywhere (JPEG, BMP, WebP per platform), sprite sheets from JSON, tint, fade, flash, team colors, animations, bitmap text, parallax backgrounds, screen flash and fade |
| Audio | Short sounds on voices with priorities, random variants, streamed music and playlists, volume groups with fades, echoes of a place; WAV, OGG Vorbis and MP3 on desktop, Android, iOS and web |
| Objects | Objects with composable traits and ordered systems, queries, objects described in JSON; ready-made movement, gravity, jump (coyote time, jump buffer), collision with layers and triggers, lifetime |
| Tile maps and camera | Tiled maps (JSON) with object layers, auto-tiling, destroyable and one-way tiles, tile collision; a camera that follows, zooms, shakes and stays inside the level |
| Input | Actions bound to keys, mouse, touch and gamepads, rebinding, several local players, recording and replay, of a step or of a whole run into a file |
| Network | A server as the reference with client prediction and interpolation, player list and chat, local discovery, a simulated bad link for tests |
| Extras | Path finding (distance maps, A* with costs), nine small complete games in `lionengine-showcase` |

The detail, area by area, with the state of each: [`docs/engine-features.md`](docs/engine-features.md). How it works, in a few diagrams: [`docs/how-the-engine-works.md`](docs/how-the-engine-works.md).

## 🚀 Quick start

To see it at work first, [play the showcase games in your browser](https://b3dgs.github.io/lionengine/05-play/): nothing to install.

You need JDK 21 or later and Maven 3.9 (Python 3 for the checks). Three steps to a running game:

```bash
git clone https://github.com/b3dgs/lionengine.git
```

```bash
cd lionengine && mvn -B -q install -DskipTests
```

```bash
mvn -B -q -pl lionengine-showcase exec:java -Dexec.mainClass=com.b3dgs.lionengine.showcase.launcher.app.ShowcaseLauncher
```

The launcher shows every game of the showcase: choose one with the arrows, `Enter` plays it, and the launcher comes back when you leave it. [It opens in the browser too](https://b3dgs.github.io/lionengine/play/).

![The launcher of the showcase games](docs/images/showcase-launcher.png)

Each game also starts alone, with its class in place of the one above, all in package `com.b3dgs.lionengine.showcase`:

| Game | In the browser | Class | What it is |
|---|---|---|---|
| Fox Hop | [▶ play](https://b3dgs.github.io/lionengine/play/?arg=fox-hop) | `meadow.app.FoxHop` | a platform game in a meadow |
| Neon Rally | [▶ play](https://b3dgs.github.io/lionengine/play/?arg=neon-rally) | `rally.app.NeonRally` | a two-paddle ball game |
| Pearl Puff | [▶ play](https://b3dgs.github.io/lionengine/play/?arg=pearl-puff) | `reef.app.PearlPuff` | a maze chase in a coral reef |
| Star Moth | [▶ play](https://b3dgs.github.io/lionengine/play/?arg=star-moth) | `nebula.app.StarMoth` | a shooter in a nebula |
| Grim Hollow | [▶ play](https://b3dgs.github.io/lionengine/play/?arg=grim-hollow) | `hollow.app.GrimHollow` | a hack and slash with an inventory, bows and a random map |
| Bog and Bone | [▶ play](https://b3dgs.github.io/lionengine/play/?arg=bog-and-bone) | `bog.app.BogAndBone` | a real-time strategy game, goblins against skeletons, against the computer (three levels) or over the network |
| Tech Demos | [▶ play](https://b3dgs.github.io/lionengine/play/?arg=tech-demos) | `demos.app.TechDemos` | 36 small demos, each showing one capability of the engine alone: backgrounds, light and effects, sprites, maps, physics, systems (`N` and `P` change the demo, `SPACE` and `X` act on it, `H` hides the texts) |
| Copper Coast | [▶ play](https://b3dgs.github.io/lionengine/play/?arg=copper-coast) | `coast.app.CopperCoast` | a road racer on a coast road |
| Crimson Fell | [▶ play](https://b3dgs.github.io/lionengine/play/?arg=crimson-fell) | `fell.app.CrimsonFell` | a medieval duel, one against one, for one or two players, by day or night, in fair weather, rain, storm, snow, fog or dust |
| Windfall Ridge | [▶ play](https://b3dgs.github.io/lionengine/play/?arg=windfall-ridge) | `ridge.app.WindfallRidge` | a turn-based artillery game on a ground that every shot digs, for one or two players, over a local network too, or the computer alone |

<details>
<summary>More ways to play: OpenGL, debug overlay, Android, no Java at all</summary>

- **OpenGL or AWT**: a game opens an OpenGL window (the LWJGL platform), or an AWT window where OpenGL is not available. `-Dexec.args=--awt` or `-Dexec.args=--lwjgl` forces one. On macOS OpenGL needs `-XstartOnFirstThread`, so launch the game from an IDE to have it; it is verified there with the software renderer of macOS, not on a graphics card, and physical gamepads are not.
- **Debug overlay**: add `--debug` to the arguments of Fox Hop, then press `F3` in play (frame times, draw calls, memory, collision boxes, log console; desktop only). The same argument gives the in-game editor: `F4` in play opens and closes it (not in a packaged game).
- **CRT look**: both platforms offer a CRT setting in the menus, a shader with OpenGL. AWT computes it on the processor, which is slow on a large screen.
- **In a browser**: the links above open the games compiled by `web/showcase` ([`docs/features/web-frontend.md`](docs/features/web-frontend.md)), by keyboard, mouse, touch or gamepad; Bog and Bone joins there a match hosted on a computer ([`real-time-strategy.md`](docs/features/real-time-strategy.md#network-play)). `?build=js` in the address takes the JavaScript build instead of the WebAssembly one.
- **Android**: the application `android/showcase` runs the nine games and the technical demos from the same code, by touch or gamepad ([`docs/android-compatibility.md`](docs/android-compatibility.md) for the build; `BogAndBoneAndroid` for Bog and Bone).
- **Without Java or an IDE** ([ADR-0310](docs/decisions/0310-manual-workflows-that-package-a-showcase-game-for-desktop-and-android.md)): in the Actions tab, run `showcase-desktop` (Linux x64 or ARM64, Windows x64, 32-bit x86 or ARM64, macOS on Apple silicon or Intel) or `showcase-android`, then download the artifact. The desktop package holds its own Java runtime and two launchers, `<Name>` (AWT) and `<Name>-OpenGL` (LWJGL); the Android one is a debug APK. They are not signed: on macOS open the application with a right click the first time, on Android allow unknown applications. `scripts/package-showcase.sh <game>` builds the desktop package locally; the choice `showcase` packages the launcher with every game.

</details>

### 🛠️ Your own game

A game in a desktop window is its options and the factory of its first scene, given to the launcher of a front-end, which opens the window, runs the loop and releases everything (from the compiled example [`MovingRectangleDesktop`](lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/render/MovingRectangleDesktop.java)):

```java
public static void main(String[] args)
{
    AwtLauncher.launch(createOptions(), MovingRectangleDesktop::createScene);
}

public static LaunchOptions createOptions()
{
    return LaunchOptions.of(ExampleWindow.TITLE, WIDTH, HEIGHT).withIcon(ExampleWindow.createIcon());
}

public static Scene createScene(GameContext context)
{
    return new MovingRectangle(context.getRenderer().getTextureStore(),
                               context.getWiring().getCommands(),
                               WIDTH,
                               HEIGHT);
}
```

`DesktopLauncher.launch` runs the same options and scene with OpenGL where the machine gives it, else with AWT, `GameActivity` on Android, `GameApplication` on iOS and `WebLauncher` in a web page; [`LaunchExample`](lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/launcher/LaunchExample.java) adds input, sounds, saves and a scene flow. `ExampleWindow` is a helper of the examples.

Where to go next:

- 🚀 **Start from a working project**: copy the [sample project](https://github.com/b3dgs/sample-project), a minimal game for desktop, Android, iOS and the web (one scene and its game loop, the build files of each platform), rename it with its script `rename-project.py`, and grow your game from it. Two games are built this way, each in its repository: [Lionheart Remake](https://github.com/b3dgs/lionheart-remake) and [Swell Window](https://github.com/b3dgs/swell-window).
- 📖 **Learn step by step**: the [tutorial website](https://b3dgs.github.io/lionengine/) walks from the basics to a Tic Tac Toe and a platform game, in English and French.
- 🗺️ **Follow the path from nothing to a small game**: [`docs/game-development-guide.md`](docs/game-development-guide.md).
- 🔎 **Find the type for a task**: [`docs/api-index.md`](docs/api-index.md).
- 🧪 **Run one example per capability**: [`lionengine-examples`](lionengine-examples).

## 📦 Modules

Maven modules (`lionengine-<name>`), plus the Android library modules built by Gradle in [`android/`](android), the iOS ones in [`ios/`](ios) and the web ones in [`web/`](web). A game depends only on what it uses.

| Group | Modules | Role |
|---|---|---|
| Foundation | `core`, `runtime`, `resources` | Units, data files, logging, random; game loop and scenes; file access by key (folders, ZIP archives, memory, packaged files), saves |
| Contracts | `platform-api`, `render-api`, `audio-api`, `input-api` | What a platform, a renderer, an audio output and an input device must provide |
| Media | `graphics`, `scenery` (optional), `audio-mixer`, `audio-codec-ogg`, `audio-codec-mp3`, `audio-codec-sc68`, `audio-codec-adplug`, `audio-codec-adlmidi`, `render-libretro`, `render-hqx` (optional) | Images, sprites, animations, text; backgrounds, parallax, water, themes and depth layers of a level; software mixer; OGG Vorbis; MP3; Atari ST and Amiga music (sc68); AdLib music (AdPlug); MIDI music on an emulated OPL3 chip (libADLMIDI); libretro shader files; rules of the `HQ2X` and `HQ3X` filters |
| World | `ecs`, `traits`, `physics`, `tilemap`, `camera`, `pathfinding`, `composition` (optional), `level`, `dynamics` (optional) | Objects and behaviors, collision, rigid bodies, tile maps, camera, path finding |
| Online | `network`, `multiplayer` | Transport, sessions and messages, HTTP and WebSocket; world replication, prediction and lag compensation, or lockstep |
| Gameplay | `inventory`, `inventory-ui`, `ui` | Grid inventory: items of several cells, stacks, an item catalog file, colored descriptions, sort, pockets, equipment slots; inventory panels read from a layout file and drawn, items picked and placed with the pointer; menus of pages of widgets played with the keys or a gamepad |
| Desktop | `platform-awt`, `render-awt`, `input-awt`, `platform-lwjgl`, `render-opengl`, `input-glfw`, `input-sdl`, `audio-javasound`, `graphics-imageio`, `launcher-awt`, `launcher-lwjgl`, `launcher-desktop` | AWT window and renderer; GLFW window drawn with OpenGL; SDL3 gamepads; Java Sound; the launch of a game in one call on each of the two, or on the best one of the machine |
| Android (`android/`) | `platform-android`, `resources-android`, `graphics-android`, `input-android`, `audio-android`, `launcher-android` (with the shared `render-opengl`) | Activity, assets, the files folder of the application (saves), image decoding, touch and gamepads, `AudioTrack`; the activity that launches a game |
| iOS (`ios/`) | `platform-ios`, `input-ios`, `audio-ios`, `graphics-ios`, `launcher-ios` (with the shared `render-opengl`), built with RoboVM | View, image decoding, touch, keys and gamepads, audio queue; the application that launches a game |
| Web (`web/`) | `platform-web`, `resources-web`, `graphics-web`, `input-web`, `audio-web`, `network-web`, `launcher-web`, `classlib-web` (with the shared `render-opengl`), built with TeaVM | Canvas, files beside the page, saves of the browser, image decoding, keyboard, mouse, touch and gamepads, Web Audio, WebSocket; the launch of a game in a page |
| Development | `debug` | Debug overlay: frame times, draw calls, memory, collision boxes and the last log lines, drawn over the game |
| Editor | `edit`, `edit-live`, `edit-session`, `editor` (desktop), `editor-swing` (desktop), `showcase-editor` (desktop) | Edit documents changed by groups of JSON Patch operations; the in-game editor and its session with the desktop one; the editor command line (`schema`, `validate`, `apply`, `import`, `render`, `playtest`) with the agent server (`serve`); the desktop editor window (`SwingLauncher`: file tree, inspectors built from the schemas, tabs of levels, themes, objects, sprite sheets and particles); the editor launchers of the showcase games, which open it |
| Build | `bom` | The versions of all the modules, which a game imports once in each of its builds |
| Tests and samples | `test-support`, `examples`, `showcase` | Headless platform and recording renderer; one example per capability; nine small games |

Boundaries and allowed dependencies: [`docs/architecture/modules.md`](docs/architecture/modules.md), checked by `scripts/check-modules.py`.

## 🔧 Building and checking

| Goal | Command |
|---|---|
| Build, checkstyle, tests, Javadoc | `mvn -B verify` |
| One module and what it needs | `mvn -B -pl lionengine-<module> -am verify` |
| With the tests that open windows | `mvn -B verify -Pplatform-tests` (Linux without a display: `xvfb-run -a mvn -B verify -Pplatform-tests`) |
| Benchmarks with their time budgets | `mvn -B -pl lionengine-traits,lionengine-tilemap,lionengine-dynamics,lionengine-multiplayer,lionengine-scenery -am verify -Pbenchmark` |
| Structural checks | `python3 -I scripts/check-modules.py`, `python3 -I scripts/check-api-index.py` (after the build), `python3 -I scripts/check-provenance.py`, `python3 -I scripts/check-docs.py`, `python3 -I scripts/check-website.py` |
| iOS build, tests and simulator | [`docs/features/ios-frontend.md`](docs/features/ios-frontend.md), section "Tests" |
| Web build, tests and browser check | [`docs/features/web-frontend.md`](docs/features/web-frontend.md), section "Tests" |
| Android/DEX verification | [`docs/android-compatibility.md`](docs/android-compatibility.md), section "Android verification job" |

Every command and quality gate: [`docs/implementation-guide.md`](docs/implementation-guide.md).

## 📊 Project state

Version 11 is a rewrite of the engine, in development (`11.0.0-SNAPSHOT`); nothing of the API of the earlier versions is carried over.

- ✅ **Available on the desktop**: the game loop, scenes, images and sprites, audio, objects and behaviors, tile maps, the camera, input and network play.
- 🤖 **Android** runs the same code with rendering, assets, input and sound, the showcase games included (`android/showcase`); its frame-time measure on a reference phone is still to be run.
- 🍏 **iOS** runs the same code in the simulator, checked by a self-checking application; no physical device yet ([`docs/features/ios-frontend.md`](docs/features/ios-frontend.md)).
- 🌐 **Web browsers** run the same code, compiled to WebAssembly and to JavaScript, checked by a page that tests itself in the continuous integration ([`docs/features/web-frontend.md`](docs/features/web-frontend.md)).
- 🔁 **Continuous integration**: every engine pull request builds on Linux x64 and Windows x64, and [the test plan](docs/testing.md#test-selection-and-ci-timings) selects suites and Android checks by impact. Shared runtime changes run on an Android API 26 emulator. Platform-sensitive changes and the daily full gate also run Linux ARM64 and a 32-bit Java runtime on Linux, Windows ARM64 and a 32-bit Java runtime on Windows, macOS on Apple silicon and Intel, and JDK 25.
- 🗓️ **What is done and what remains**, feature by feature: [`docs/features/README.md`](docs/features/README.md) and [`docs/roadmap.md`](docs/roadmap.md). Open points: [`docs/open-questions.md`](docs/open-questions.md).

## 🤝 Contributing

Every branch starts from `main` and every pull request targets it. Read [`AGENTS.md`](AGENTS.md) (the rules, for people and AI agents alike), [`CONTRIBUTING.md`](CONTRIBUTING.md) and [`docs/change-process.md`](docs/change-process.md) first. Most of the engine is written by AI agents under these rules, in small batches ([`docs/agent-workflow.md`](docs/agent-workflow.md)).

## 📚 Documentation

The document index: [`AGENTS.md`](AGENTS.md) section 1 refers to this list.

Reading order:

1. [`AGENTS.md`](AGENTS.md) — mandatory rules for agents.
2. [`docs/how-the-engine-works.md`](docs/how-the-engine-works.md) — the engine in a few diagrams.
3. [`docs/engine-features.md`](docs/engine-features.md) — what a game can do with the engine, area by area, and the state of each area.
4. [`docs/vision.md`](docs/vision.md) — scope and goals.
5. [`docs/requirements.md`](docs/requirements.md) — functional and non-functional requirements.
6. [`docs/architecture/overview.md`](docs/architecture/overview.md) — principles and boundaries.
7. [`docs/architecture/modules.md`](docs/architecture/modules.md) — modules and their dependencies.
8. [`docs/architecture/interfaces.md`](docs/architecture/interfaces.md) — public types per module and the contracts that cross modules.
9. [`docs/architecture/contracts.md`](docs/architecture/contracts.md) — cross-cutting contracts.
10. [`docs/conventions.md`](docs/conventions.md) — code conventions, commit and pull request title format.
11. [`docs/implementation-guide.md`](docs/implementation-guide.md) — how to write code that passes the quality gates.
12. [`docs/testing.md`](docs/testing.md) — test strategy.
13. [`docs/android-compatibility.md`](docs/android-compatibility.md) — Android/DEX verification checklist.
14. [`docs/documentation.md`](docs/documentation.md) — documentation rules.
15. [`docs/roadmap.md`](docs/roadmap.md) — delivery order.
16. [`docs/decisions/`](docs/decisions/README.md) — architecture decisions (ADRs): the reasons, opened by number, not read before a task.
17. [`docs/open-questions.md`](docs/open-questions.md) — every `TO BE DEFINED` item, in one place, the open ones only.
18. [`docs/change-process.md`](docs/change-process.md) — how to modify a feature or add a module consistently.

Building the engine and games with it (people and agents):

- [`docs/features/`](docs/features/README.md) — one page per feature with the rules in force: the entry point for implementers.
- [`docs/game-development-guide.md`](docs/game-development-guide.md) — path from nothing to a small game.
- [`website/`](website/AGENTS.md) — the tutorial website for people, in English and French, step by step up to two small games ([ADR-0350](docs/decisions/0350-tutorial-website.md)); built apart from the engine, published to GitHub Pages.
- [`docs/api-index.md`](docs/api-index.md) — find the right types by task.
- [`docs/agent-pack/`](docs/agent-pack/SKILL.md) — the engine for the agents of a game repository: tasks, notes, public signatures, guide and modules, generated here and copied by the game at its pinned revision, so that no engine checkout is read ([ADR-0405](docs/decisions/0405-agent-pack-for-game-repositories.md)).
- [`docs/agent-workflow.md`](docs/agent-workflow.md) — division of work between local and cloud agents. [Start from a brief](docs/agent-workflow.md#starting-from-a-brief) in Codex or Claude Code to plan a feature, game or CI change.
- [`docs/trailer.md`](docs/trailer.md) — making the trailer of a game from recorded takes with `scripts/trailer.py`.
- [`docs/local-agents.md`](docs/local-agents.md) — delegating work to local models: profiles, machine setup, task files, escalation, merge gate, benchmark (ADR-0053).
- [`docs/local-agent-entry.md`](docs/local-agent-entry.md) — compact entry file of a local worker.
- [`local-agents/`](local-agents/README.md) — owner's guide, not for agents: how to set up the machines and run the benchmark of the local models.
- [`docs/templates/LOCAL-TASK-TEMPLATE.md`](docs/templates/LOCAL-TASK-TEMPLATE.md) — task file given to a local worker.
- [`docs/templates/GAME-AGENTS-TEMPLATE.md`](docs/templates/GAME-AGENTS-TEMPLATE.md) — the rules of the `AGENTS.md` of a game repository, which starts as a copy of the sample project.

Reference material:

- [`docs/glossary.md`](docs/glossary.md) — terminology.
- [`docs/traceability.md`](docs/traceability.md) — requirement → decision → test matrix.
- [`docs/dependencies.md`](docs/dependencies.md) — every dependency with its purpose, license and Android status.
- [`docs/templates/DECISION-PACKET-TEMPLATE.md`](docs/templates/DECISION-PACKET-TEMPLATE.md) — note to fill in during a discussion, then hand to an agent to propagate the change consistently.
- [`docs/templates/FEATURE-TEMPLATE.md`](docs/templates/FEATURE-TEMPLATE.md) — template of a feature page.
- [`docs/templates/BATCH-PROMPT-TEMPLATE.md`](docs/templates/BATCH-PROMPT-TEMPLATE.md) — format of the prompt that starts a batch.
- [`docs/templates/ORCHESTRATION-RUN-TEMPLATE.md`](docs/templates/ORCHESTRATION-RUN-TEMPLATE.md) — prompt of a single-session run: mode line, shared subagent header, batch blocks, final pass.
- [`scripts/check-docs.py`](scripts/check-docs.py) — documentation consistency check (`python3 -I scripts/check-docs.py`).
- [`docs/decisions/ADR-TEMPLATE.md`](docs/decisions/ADR-TEMPLATE.md) — template for an architecture decision.
- [`presentation/`](presentation/README.md) — the talk on how the engine is specified, built and merged with coding agents: slides in English and French, exported to PDF and HTML.
- [`docs/logo/`](docs/logo/README.md) — the logo as vector, and its two compact marks.
- [`REVIEW_REPORT.md`](REVIEW_REPORT.md), [`REVIEW_REPORT_2026-12-22.md`](REVIEW_REPORT_2026-12-22.md) and [`REVIEW_REPORT_2026-12-27.md`](REVIEW_REPORT_2026-12-27.md) — frozen review reports, not read unless asked.

### Statuses used in the documents

- **VALIDATED**: approved decision, binding.
- **PROPOSED**: suggested direction, open for discussion.
- **TO BE DEFINED**: missing information; do not guess it. Tracked in [`docs/open-questions.md`](docs/open-questions.md).
- **OUT OF SCOPE**: not planned for the version concerned.

ADRs use their own lifecycle (`PROPOSED`, `ACCEPTED`, `REJECTED`, `SUPERSEDED`); `ACCEPTED` means the same thing as `VALIDATED`. The status of each one, the index and the supersession map are in [`docs/decisions/README.md`](docs/decisions/README.md).

A `VALIDATED` document prevails over a proposal. If two validated documents contradict each other, follow [`docs/documentation.md`](docs/documentation.md), "When documents disagree", and ask when it does not settle the point. Never silently turn a proposal into a decision.

## ⚖️ License

LionEngine is free software under the GNU General Public License, version 3 or later: see [`LICENSE`](LICENSE). An additional permission lets a game that publishes its source go on an application store such as the App Store: see [`LICENSE-EXCEPTION.md`](LICENSE-EXCEPTION.md).
