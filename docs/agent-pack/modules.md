# Modules

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

Maven coordinates: `com.b3dgs.lionengine:<module>:11.0.0-SNAPSHOT`. Import `lionengine-bom` once in the dependency management of the build (type `pom`, scope `import`; `platform(...)` in a Gradle build) and declare each module without a version. Depend on the smallest set: a module brings the engine modules it depends on, but not an optional one, which a game that uses the feature declares itself. Shared game code depends on no platform, renderer, input or audio backend (`*-awt`, `*-lwjgl`, `*-opengl`, `*-glfw`, `*-sdl`, `*-javasound`, the Android modules): only a launcher does. The editor modules are desktop tools: only the editor launcher of a game, a desktop module of its own, depends on them, never the game code or an Android build.

| Module | Content | Engine modules it depends on | Scope |
|---|---|---|---|
| `lionengine-audio-api` | Backend-independent audio contracts | `lionengine-core`, `lionengine-resources` | compile |
| `lionengine-audio-codec-adlmidi` | MIDI music decoder on an emulated OPL3 chip (libADLMIDI), desktop and Android | `lionengine-audio-api` | compile |
| `lionengine-audio-codec-adplug` | AdLib (OPL2/OPL3) music decoder on AdPlug, desktop and Android | `lionengine-audio-api` | compile |
| `lionengine-audio-codec-mp3` | MP3 decoder in Java, every platform | `lionengine-audio-api` | compile |
| `lionengine-audio-codec-ogg` | OGG Vorbis decoder on JOrbis, desktop and Android | `lionengine-audio-api` | compile |
| `lionengine-audio-codec-sc68` | SC68 and Sonic Arranger music decoder on sc68, desktop and Android | `lionengine-audio-api` | compile |
| `lionengine-audio-javasound` | Desktop audio backend on Java Sound | `lionengine-audio-api`, `lionengine-audio-mixer` | compile |
| `lionengine-audio-mixer` | Software mixer shared by the audio backends | `lionengine-audio-api` | compile |
| `lionengine-bom` | Versions of the engine modules, imported once by a game instead of a version on each
        module | none | import |
| `lionengine-camera` | Camera | `lionengine-core` | compile |
| `lionengine-composition` | Optional ready-made scene composition | `lionengine-runtime`, `lionengine-ecs`, `lionengine-traits`, `lionengine-physics`, `lionengine-camera`, `lionengine-graphics`, `lionengine-scenery`, `lionengine-tilemap`, `lionengine-resources`, `lionengine-level`, `lionengine-audio-api`, `lionengine-input-api`, `lionengine-platform-api`, `lionengine-render-api` | compile |
| `lionengine-core` | Engine core | none | compile |
| `lionengine-debug` | Debug overlay: frame times, draw calls, memory, collision boxes, log console | `lionengine-core`, `lionengine-render-api`, `lionengine-graphics`, `lionengine-ecs`, `lionengine-traits`, `lionengine-camera`, `lionengine-dynamics`, `lionengine-physics`, `lionengine-tilemap`, `lionengine-level` | compile |
| `lionengine-dynamics` | Rigid-body dynamics: bodies, contacts and the impulse solver (optional) | `lionengine-traits`, `lionengine-ecs`, `lionengine-physics`, `lionengine-core` | compile |
| `lionengine-ecs` | The object model | `lionengine-core` | compile |
| `lionengine-edit` | Headless edit documents: JSON Pointers, JSON Patch operations, canonical bytes | `lionengine-core`, `lionengine-resources`, `lionengine-level` | compile |
| `lionengine-edit-live` | In-game editor: edit documents changed between two steps of a running game,
        live reloaders | `lionengine-core`, `lionengine-resources`, `lionengine-edit`, `lionengine-ecs`, `lionengine-camera`, `lionengine-render-api`, `lionengine-graphics`, `lionengine-scenery`, `lionengine-ui`, `lionengine-level` | compile |
| `lionengine-edit-session` | Session of the desktop editor attached to a running game in a development build: the protocol, the
        game side over the in-game editor and the editor side | `lionengine-core`, `lionengine-resources`, `lionengine-edit`, `lionengine-edit-live`, `lionengine-network` | compile |
| `lionengine-editor` | Headless engine editor: extension registry, command line (schema, validate) | `lionengine-core`, `lionengine-resources`, `lionengine-edit`, `lionengine-ecs`, `lionengine-traits`, `lionengine-dynamics`, `lionengine-graphics`, `lionengine-scenery`, `lionengine-render-api`, `lionengine-render-awt`, `lionengine-platform-api`, `lionengine-platform-awt`, `lionengine-graphics-imageio`, `lionengine-input-api`, `lionengine-tilemap`, `lionengine-inventory`, `lionengine-inventory-ui`, `lionengine-ui`, `lionengine-runtime`, `lionengine-edit-live`, `lionengine-edit-session`, `lionengine-network`, `lionengine-camera`, `lionengine-debug`, `lionengine-level`, `lionengine-composition` | editor launcher |
| `lionengine-editor-swing` | Desktop editor on Swing and FlatLaf: the window over the editor workspace | `lionengine-editor`, `lionengine-edit-session`, `lionengine-network`, `lionengine-platform-awt`, `lionengine-render-awt` | editor launcher |
| `lionengine-graphics` | Graphics | `lionengine-core`, `lionengine-resources`, `lionengine-render-api` | compile |
| `lionengine-graphics-imageio` | Optional desktop image decoder on ImageIO, registered explicitly | `lionengine-graphics` | compile |
| `lionengine-input-api` | Input contracts | `lionengine-core`, `lionengine-resources` | compile |
| `lionengine-input-awt` | AWT input adapter | `lionengine-input-api`, `lionengine-platform-api`, `lionengine-platform-awt` | compile |
| `lionengine-input-glfw` | Keyboard and mouse adapter of the LWJGL platform, over the GLFW callbacks of its window | `lionengine-input-api`, `lionengine-platform-api`, `lionengine-platform-lwjgl` | compile |
| `lionengine-input-sdl` | Desktop gamepad adapter on SDL3 through LWJGL | `lionengine-input-api`, `lionengine-platform-api` | compile |
| `lionengine-inventory` | Headless grid inventory: item catalog, items, stacks, placement and descriptions | `lionengine-core`, `lionengine-resources` | compile |
| `lionengine-inventory-ui` | Inventory interface: panel layouts, panels drawn as commands, pick and place, tooltip | `lionengine-core`, `lionengine-resources`, `lionengine-render-api`, `lionengine-graphics`, `lionengine-inventory`, `lionengine-ui` | compile |
| `lionengine-launcher-awt` | Launcher of a game on the AWT desktop | `lionengine-composition`, `lionengine-platform-awt`, `lionengine-render-awt`, `lionengine-input-awt`, `lionengine-input-sdl`, `lionengine-audio-javasound`, `lionengine-resources` | compile |
| `lionengine-launcher-desktop` | Launcher of a game on the desktop: OpenGL, or AWT where it is not available | `lionengine-composition`, `lionengine-launcher-lwjgl`, `lionengine-launcher-awt`, `lionengine-platform-lwjgl` | compile |
| `lionengine-launcher-lwjgl` | Launcher of a game on the LWJGL desktop, drawn with OpenGL | `lionengine-composition`, `lionengine-platform-lwjgl`, `lionengine-render-opengl`, `lionengine-input-glfw`, `lionengine-input-sdl`, `lionengine-audio-javasound`, `lionengine-resources` | compile |
| `lionengine-level` | The engine-native level format: its model, reader and writer | `lionengine-core`, `lionengine-resources`, `lionengine-tilemap`, `lionengine-physics` | compile |
| `lionengine-multiplayer` | Multiplayer: server-authoritative replication of an ECS world over the network sessions | `lionengine-network`, `lionengine-ecs`, `lionengine-traits`, `lionengine-dynamics` (optional), `lionengine-input-api`, `lionengine-core`, `lionengine-platform-api` | compile |
| `lionengine-network` | Network: wire encoding, packets, transports and sessions | `lionengine-core` | compile |
| `lionengine-pathfinding` | Headless searches over a grid of cells | `lionengine-core` | compile |
| `lionengine-physics` | Headless collision contracts | `lionengine-core` | compile |
| `lionengine-platform-api` | Platform contracts | `lionengine-core`, `lionengine-render-api` | compile |
| `lionengine-platform-awt` | Desktop implementation of the platform contracts with the JDK AWT | `lionengine-platform-api`, `lionengine-core` | compile |
| `lionengine-platform-lwjgl` | Desktop platform on GLFW with an OpenGL 2.1 context through LWJGL | `lionengine-platform-api`, `lionengine-render-opengl` | compile |
| `lionengine-render-api` | Rendering contracts | `lionengine-core`, `lionengine-resources` | compile |
| `lionengine-render-awt` | AWT renderer | `lionengine-render-api`, `lionengine-platform-api`, `lionengine-platform-awt` | compile |
| `lionengine-render-hqx` | Rules of the HQ2X and HQ3X output filters, ported from hqx (LGPL-2.1-or-later) | `lionengine-render-api` | compile |
| `lionengine-render-libretro` | Loader of libretro GLSL shaders and presets as custom output filters | `lionengine-render-api`, `lionengine-resources` | compile |
| `lionengine-render-opengl` | OpenGL ES 2.0 renderer over a binding given by the platform | `lionengine-render-api`, `lionengine-platform-api`, `lionengine-resources` | compile |
| `lionengine-resources` | Resources | `lionengine-core` | compile |
| `lionengine-runtime` | Runtime | `lionengine-core` | compile |
| `lionengine-scenery` | Scenery of a level: backgrounds, parallax, perspective floors, depth layers, waters and
        themes | `lionengine-core`, `lionengine-resources`, `lionengine-render-api`, `lionengine-graphics`, `lionengine-camera` | compile |
| `lionengine-test-support` | Headless application kit for tests | `lionengine-core`, `lionengine-runtime`, `lionengine-platform-api`, `lionengine-render-api` | test |
| `lionengine-tilemap` | Tile maps | `lionengine-core`, `lionengine-resources`, `lionengine-graphics`, `lionengine-render-api`, `lionengine-physics` | compile |
| `lionengine-traits` | Standard traits and systems | `lionengine-ecs`, `lionengine-physics`, `lionengine-core` | compile |
| `lionengine-ui` | Interface widgets: pages of widgets, focus navigation, page stack, theme, render commands | `lionengine-core`, `lionengine-resources`, `lionengine-input-api`, `lionengine-platform-api`, `lionengine-render-api`, `lionengine-graphics` | compile |

## Android modules

Source modules of the engine's Gradle build (`android/<module>` of the engine repository), not Maven artifacts: an Android game compiles them from an engine checkout of the pinned revision.

| Module | Engine modules it depends on |
|---|---|
| `audio-android` | `lionengine-audio-api`, `lionengine-audio-mixer` |
| `graphics-android` | `lionengine-graphics` |
| `input-android` | `lionengine-input-api` |
| `launcher-android` | `lionengine-composition`, `lionengine-render-opengl`, `lionengine-resources` |
| `platform-android` | `lionengine-platform-api`, `lionengine-render-opengl` |
| `resources-android` | `lionengine-resources` |

## iOS modules

Source modules of the Gradle build `ios/<module>` of the engine repository, not Maven artifacts (ADR-0543).

| Module | Engine modules it depends on |
|---|---|
| `audio-ios` | `lionengine-audio-api`, `lionengine-audio-mixer` |
| `graphics-ios` | `lionengine-graphics` |
| `input-ios` | `lionengine-input-api` |
| `launcher-ios` | `lionengine-composition` |
| `platform-ios` | `lionengine-platform-api`, `lionengine-render-opengl` |

## Web modules

Source modules of the Gradle build `web/<module>` of the engine repository, not Maven artifacts (ADR-0545).

| Module | Engine modules it depends on |
|---|---|
| `audio-web` | `lionengine-audio-mixer` |
| `graphics-web` | `lionengine-graphics` |
| `input-web` | `lionengine-input-api` |
| `launcher-web` | `lionengine-composition` |
| `network-web` | `lionengine-network` |
| `platform-web` | `lionengine-platform-api`, `lionengine-render-opengl` |
| `resources-web` | `lionengine-resources` |
