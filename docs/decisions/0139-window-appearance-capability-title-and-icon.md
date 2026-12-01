# ADR-0139 — Window appearance: a typed capability for the title and the icon of a desktop window

- Status: ACCEPTED
- Date: 2026-12-01
- Decision makers: the owner
- Related requirements: `REQ-PLATFORM-001`, `REQ-PLATFORM-002`, `REQ-FE-001`; new `REQ-PLATFORM-NNN` to add when accepted (ids assigned then)
- Open questions resolved: `OQ-179` (when accepted and implemented)
- Supersedes / superseded by: none

## Context

The desktop window has no title and no icon: `AwtPlatform` takes neither, `LwjglGlfw` creates its window with a fixed constant title, and no platform-independent setting carries them (`OQ-179`, raised by the Neon Rally showcase, ADR-0104; already listed as a gap by `features/platform-and-rendering.md` batch 3 and `features/android-frontend.md`). A released desktop game needs both. Android takes them from the manifest. A headless platform has no window.

Constraints already decided: no frontend type in a core or `*-api` module (`AGENTS.md` section 2); optional features are typed capabilities looked up on the platform (ADR-0020); display state goes through `DisplayRequest` with an effective result (ADR-0006), which is a different thing (a resolution and a screen mode, not window decoration); `platform-api` depends on `core` only and must not depend on `graphics` or on an image decoder.

## Decision

1. `platform-api` gets a capability interface `WindowAppearance`, looked up with `Platform.getCapability(WindowAppearance.class)`; a platform without a window (headless, Android) does not offer it (`hasCapability` is `false`). No method is added to `Platform`.
2. `WindowAppearance` has two operations, both on the runtime thread (ADR-0018):
   - set the title: a non-null string (an empty string is allowed);
   - set the icon: a `WindowIcon`, a small immutable value of `platform-api` holding a width, a height (both positive) and straight-alpha packed ARGB pixels (the pixel format of ADR-0033), copied on construction. `platform-api` carries pixels only: the game decodes its image with the `graphics` decoders and passes the pixels, so `platform-api` depends on no decoder and no resource provider.
3. Timing: the operations may be called before `Platform.start` (applied when the window is created) and while the loop runs (applied at the next frame boundary, never blocking the loop). The title and the icon are not part of `DisplayRequest` and produce no effective result.
4. Best effort, documented per platform: `platform-awt` uses `Frame.setTitle` and `Frame.setIconImages`; `platform-lwjgl` uses `glfwSetWindowTitle` and `glfwSetWindowIcon`, which GLFW ignores on macOS (the icon comes from the application bundle) and on Wayland; an ignored icon is not an error. The values stay readable through getters so a test can check them on the headless fake.
5. Until a game sets a title, the current behavior is unchanged (no change of defaults).
6. Signatures and Javadoc are proposed in the implementing batch (`AGENTS.md` section 3), reviewed in its pull request. Contract tests: a contract suite for the capability in the `platform-api` test JAR (title round trip, null refused, icon copied, bad sizes refused, call before and after start), run against the headless fake and, in the `platform-tests` profile, against `platform-awt` and `platform-lwjgl`.

## Options considered

### Option A — a typed optional capability (recommended)

As decided above. Advantages: follows ADR-0020; absent where it makes no sense, so no no-op method on Android; changeable at run time (a score in the title); no change to `Platform` or its implementers; pixels keep `platform-api` free of decoders. Drawbacks: one more capability type for a game to look up, and `WindowIcon` is one more public type.

### Option B — fields of `DisplayRequest`

Rejected: `DisplayRequest` is a display request with an effective result and fallback orders (ADR-0006); a title has no fallback and no degraded state, and a request is applied at the frame boundary as a whole.

### Option C — constructor parameters of each platform

Rejected: each platform would repeat them, they could not change after the start, and a game written for several platforms would branch on the platform type.

### Option D — an icon resource key decoded by the platform

Rejected: it would make `platform-awt` and `platform-lwjgl` depend on a decoder (ImageIO would work for AWT only, LWJGL would need its own), contrary to the dependency direction of `architecture/modules.md`.

## Consequences

- Positive consequences: a released desktop game can name its window and brand it; the headless tests can check what a game asks for.
- Costs / constraints: `WindowIcon` and `WindowAppearance` are new public API; GLFW limits on macOS and Wayland stay visible in the documentation.
- Impact on modules and APIs: `platform-api` (two types and the contract suite), `platform-awt` and `platform-lwjgl` (the capability), `test-support` or the headless platform (the fake); `platform-android` unchanged.
- Impact on tests and documentation (including Android/DEX compatibility): the new `platform-api` types use `int[]` and `String` only (DEX safe, no desugaring); `interfaces.md`, `contracts.md`, `api-index.md`, `engine-features.md` and `features/platform-and-rendering.md` (gap closed) change with the batch; an example (`MovingRectangleDesktop` sets a title and an icon) per REQ-DOC-001.

## Validation

Accepted by the owner on 2026-12-01 (answer "ADR-0139 to ADR-0142 ACCEPTED"). Implementation: one batch per ADR, signatures proposed in the batch and reviewed in its pull request.
