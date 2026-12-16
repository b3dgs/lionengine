# ADR-0414 — The command `render` of the editor

- Status: ACCEPTED
- Date: 2026-12-16
- Decision makers: project owner (2026-12-16: decision 1 of [`editor-agents.md`](../features/editor-agents.md), option A: the AWT renderer of `render-awt` off screen in `editor`, headless); agent for the names and the details below that the page leaves to its batch 1, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-010`, `REQ-EDIT-006`
- Open questions resolved: none
- Supersedes / superseded by: amends [ADR-0364](0364-views-of-the-engine-in-the-desktop-editor.md) decision 1 and [ADR-0366](0366-particle-editor-of-the-desktop-editor.md) decision 1 for the module of the platform of a view only (moved from `editor-swing` to `editor`)

## Context

[ADR-0337](0337-agent-surface-of-the-editor.md) decision 1 asks for `render`: a PNG of a level or a definition, drawn by the engine through its frame capture, from the command line of `editor`, without a window. The views of the window (`LevelPreview`, `ObjectPreview`, `SheetPreview`, `ParticlePreview`) are in the package `editor.view` of `editor`; the platform that gives them the `AwtSurface` of a canvas never shown was in `editor-swing`. The package rule of the build (ADR-0015, ADR-0037) forbids a package to use its descendants, so the command line of the root package `editor` cannot name a class of `editor.view`.

## Decision

1. **The command**: `render <file> <out.png> [--size <width>x<height>] [--steps <count>] <folder>...`, a command of `CommandLine` (`RenderCommand`, package-private): the data file found in the workspace of the folders, opened as a document, drawn into a frame of the size given (default: the whole level at scale 1, each side clamped to [1, 4096]; 320 x 240 for any other format), after `--steps` fixed steps of its view (default 0), then encoded by the `PngEncoder` of `graphics` (8 bits per channel, RGB since a frame is opaque) and written only once drawn. Exit codes: `0` written; `1` the file is invalid (its problem printed on the standard output as `validate` prints it, or the file and the refusal of its view); `2` a launcher without pictures, a file outside the project, a format without picture, a size out of range, a wrong option, or an output that cannot be written, nothing written.
2. **The pictures of the documents**: the public interface `EditorPictures` of the root package (`draw(document, registry, resources, width, height, steps)`), given to the registry by the launcher (`EditorRegistry.setPictures`, `getPictures`), is how the command line reaches the views of `editor.view` without naming them. The public class `ViewPictures` of `editor.view` implements it: the view of the format (`PictureScenes`, package-private) in an `EngineView` over a `ViewPlatform` and the `AwtRenderBackend`, as the window creates it, the steps run one by one on a clock that never moves, then one frame drawn and read by the frame capture of the renderer (`FrameSource.LOGICAL`); everything is released before it returns. A level shown is centered at the zoom 1, as the level tab opens it.
3. **The launchers**: `SwingLauncher` (the window and the command line of the generic editor and of every game launcher of `showcase-editor` and `examples`) gives `ViewPictures` to the registry of a command and of the window. `EditorLauncher` alone gives none: a launcher on it adds the extension `registry -> registry.setPictures(new ViewPictures())` (example `LevelPictureExample`), and `render` answers `2` without it.
4. **The platform of a view moves to `editor`**: `EditorPlatform` of `editor-swing` becomes the public `ViewPlatform` of `editor.view`, unchanged but its name, the public constructor, `iterate()` and `close()`; `ViewPanel` of `editor-swing` uses it. `editor` gains `render-awt`, `platform-api` and `platform-awt` (the `AwtSurface`). No display is needed: the canvas is never shown, and AWT runs with `java.awt.headless=true`.
5. **Parity**: the picture of the meadow of the examples at the logical frame of the window has, pixel for pixel, the frame of the level tab of the window (`RenderParityTest` of `editor-swing`), so the render parity of `REQ-EDIT-006` holds for the command.

## Options considered

- **The command and the views in one package.** Rejected: the command line is in the root package, which every launcher names; the views need the registry and the workspace of the root package.
- **A copy of the platform in `editor`.** Rejected: two copies of the same platform drift and duplicate code.
- **`render` in `editor-swing`.** Rejected by the owner (decision 1, option B).

## Consequences

- **Positive consequences:** an agent, a person or the CI draws a level, an object, a sheet or a particle file of a project into a PNG without a display, with the pixels of the window.
- **Costs / constraints:** a launcher on `EditorLauncher` gives the pictures itself; `editor` links AWT classes (desktop only, as before).
- **Impact on modules and APIs:** `editor`: `EditorPictures`, `EditorRegistry.setPictures` and `getPictures`, `ViewPictures`, `ViewPlatform` (moved), the command `render`; `editor-swing`: `ViewPanel` and `SwingLauncher` use them; the rows of `editor` and `editor-swing` of [`../architecture/modules.md`](../architecture/modules.md).
- **Impact on tests and documentation (including Android/DEX compatibility):** `RenderCommandTest` (a level whole, an object, a sheet, a particle file after steps, every exit code), `ViewPlatformTest` (moved), `RenderParityTest` of `editor-swing`, `LevelPictureExampleTest`; desktop only, no Android impact.

## Validation

Batch 1 of [`editor-agents.md`](../features/editor-agents.md).
