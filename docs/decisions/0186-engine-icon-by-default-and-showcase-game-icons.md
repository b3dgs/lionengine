# ADR-0186 — The engine icon by default, and an icon for each showcase game

- Status: ACCEPTED
- Date: 2026-12-05
- Decision makers: project owner (the request of 2026-12-05: the engine icon `docs/logo/lionengine-icon.svg` set by default on the engine window, a dedicated icon for each showcase game set by it, so that a running application of the engine always has an icon, at least the engine's); agent, under that request, for the format, the size, the API name and the icons below, reversible by a superseding ADR
- Related requirements: `REQ-PLATFORM-003`, `REQ-DOC-001`, `REQ-DOC-006`
- Open questions resolved: none
- Supersedes / superseded by: supersedes [ADR-0139](0139-window-appearance-capability-title-and-icon.md) decision 5 for the icon only (the title keeps its default, the empty string)

## Context

ADR-0139 gave the desktop window a title and an icon through the `WindowAppearance` capability, with no change of default: a game that sets no icon runs in a window with the icon of the Java runtime (AWT) or of the window system (GLFW), and `getIcon()` returns `null`. On Android the launcher icon comes from the manifest, and no application of the repository names one, so the showcase games show the system's default icon. The owner wants every running application of the engine to show an icon, the engine's at least, and each showcase game to show its own.

`platform-api` depends on `core` only and holds no image decoder (ADR-0139, Option D), so the engine icon cannot be a PNG decoded by the platform.

## Decision

1. `WindowIcon.getEngineIcon()`, a public static method of `platform-api`, returns the LionEngine icon: 64 by 64 pixels, the lion head of [`docs/logo/lionengine-icon.svg`](../logo/lionengine-icon.svg) rasterized at that size. The pixels are a resource of `platform-api`, `com/b3dgs/lionengine/platform/lionengine-icon.argb`: 4,096 big-endian `0xAARRGGBB` values, row by row from the top left, without header, read with a `DataInputStream` at the first call and kept (one instance). No decoder is needed; a missing or truncated resource is an `IllegalStateException`. The `.argb` extension joins the asset kinds of `scripts/check-provenance.py`.
2. A window always has an icon: every `WindowAppearance` starts with the engine icon, and `getIcon()` returns it until the game sets its own; it is never `null`. `platform-awt` gives it to the `Frame` when the window opens, `platform-lwjgl` applies it with `glfwSetWindowIcon` when the window opens; GLFW still ignores it on macOS and Wayland (ADR-0139 decision 4). The contract suite `WindowAppearanceContract` and `FakeWindowAppearance` follow.
3. Android: `platform-android` declares `android:icon="@mipmap/lionengine_icon"` on the `<application>` of its library manifest, a 192 by 192 rasterization of the same SVG in `res/mipmap-xxxhdpi`; the manifest merger gives it to every application built on the engine that names no icon of its own (the examples and verification applications included).
4. Each showcase game has its own icon, drawn by `lionengine-showcase/src/assets/generate-icons.py` (Pillow) from its own sprites on a rounded tile in its colors: the paddles and the ball of Neon Rally, the puffed-up fish of Pearl Puff, the fox of Fox Hop, the moth of Star Moth, the soldier of Grim Hollow. The script writes `<game>/images/icon.png` (64 by 64) beside the game's resources and `android/showcase/src/main/res/mipmap-xxxhdpi/showcase_<game>.png` (192 by 192).
5. On the desktop, `GameIcon.load(Class)` of the showcase package decodes `images/icon.png` of a game with the PNG decoder of `graphics`, and `DesktopLauncher.launch` takes the icon (a new `WindowIcon` parameter before the factory) and sets it on the platform before the start. On Android each game activity names its icon with `android:icon` in the showcase manifest; the application keeps the engine icon.

## Options considered

### Option A — the engine icon in `platform-api` as raw pixels (chosen)

As decided above. Advantages: one place for the default, shared by both desktop platforms and the fake; no decoder in `platform-api`; 16 KiB in the JAR, compressed by it. Drawbacks: a raw format of the repository's own; one size only (64), scaled by the window system.

### Option B — a PNG decoded by each desktop platform

Rejected: `platform-awt` could use ImageIO, `platform-lwjgl` would need a decoder of its own (ADR-0139, Option D).

### Option C — the icon drawn by code

Rejected: the logo is a traced painting, not a few shapes; the icon would not be the engine's logo.

## Consequences

- Positive consequences: no window or launcher of the engine is without icon; each showcase game is recognizable in the task bar and in the Android launcher.
- Costs / constraints: `WindowIcon.getEngineIcon()` is a new public method; `getIcon()` is no longer `null` at first; `DesktopLauncher.launch` takes one more parameter; the icons are regenerated with their scripts when the logo or the sprites change.
- Impact on modules and APIs: `platform-api` (method, resource, contract suite, fake), `platform-awt`, `platform-lwjgl`, `platform-android` (manifest, resource), `showcase` (`GameIcon`, `DesktopLauncher`, the five launchers, the Android manifest).
- Impact on tests and documentation (including Android/DEX compatibility): `WindowIconTest.testEngineIcon`, `WindowAppearanceContract.testInitial`, `LwjglAppearanceTest.testApply`, `LwjglPlatformTest.testEngineIconByDefault`, platform test `AwtPlatformWindowTest.testEngineIconByDefault`, `GameIconTest`, the launch tests of the showcase; `Class.getResourceAsStream` and `DataInputStream` are API 1 on Android, where the engine icon is not used.

## Validation

Asked by the owner on 2026-12-05; the details are the agent's, reviewed in the pull request.
