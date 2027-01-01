# Object, sprite sheet and collision editors

The two tabs of the desktop editor for a sprite sheet file and for an object definition file: the inspector of the file, and beside it a view of what the game shows of it, drawn by the engine, with the collision shapes of the object over its sprite.

- State: Available
- Modules: `editor` (previews), `editor-swing` (tabs), with `ecs` (registry over another world) and `debug` (drawing of the shapes)
- Requirements: `REQ-EDIT-012`, `REQ-EDIT-006`, `REQ-DEBUG-004`
- Decision records (the reasons, opened by number): ADR-0330, ADR-0334, ADR-0370, ADR-0371, ADR-0372, ADR-0373, ADR-0374, ADR-0375, ADR-0376, ADR-0377, ADR-0469, ADR-0477, ADR-0480, ADR-0484, ADR-0491, ADR-0630

## What it does

- A sprite sheet file opens with its image cut into its cells, each numbered. An animation is chosen in a list, played as the game plays it, and built by clicking cells.
- An object definition file opens with the list of its traits (added from the ids the game registers, or removed), the inspector of each trait, and the object as the game builds it: its sprite, and over it the shapes of its traits, drawn by the debug drawing of the engine.
- Every change is seen at the next frame, undone as one step and checked by the engine reader of the format.
- A game gives a few more lines of data in its launcher: its scale, and the sprite of its object files.

The workspace, the inspector, the views and the shell are those of [`desktop-editor.md`](desktop-editor.md); the level tab is in [`level-format.md`](level-format.md).

## Rules

### Data of the game

- `EditorRegistry.setPixelsPerMeter(value)`: the scale of the game, the logical pixels per meter of its camera at zoom `1`, positive and finite; `16` by default (`DEFAULT_PIXELS_PER_METER`). The object preview uses it; the particle preview keeps its own constant, `ParticlePreview.PIXELS_PER_METER` (`16`).
- `EditorRegistry.addObjectSprite(objectKey, sheetKey, animation)`: the sprite the game draws an object file with. It is refused when a key is `null`, when the animation name is empty, or when the file already has one (`Object sprite already registered: <key>`). The registry does not check the sheet nor the animation: the preview reports them. `getObjectSprite(objectKey)` gives an `ObjectSprite(sheet, animation)`, or `null`.
- The sheet key is read in the resources of the object file.
- `Workspace.getResources(file)`: the resources of the resource root of a data file, else of the folder of the project that holds it. The views read `getLiveResources(file)`: the same resources, a file opened in the workspace giving its edited content (ADR-0480).
- The key of a map of registered objects, such as `traits` of an object file, is a trait id. `InspectorRow.getKeyChoices()` gives the ids of the registry the map does not write yet; adding an entry asks one of them in a dialog, and a map that writes every id it offers takes no other.

### The sheet preview

- `SheetPreview` loads the document with `SheetLoader`, its image with the resources of the file into the textures of the view. A document of another format is refused: `Not a sheet file: <format>`.
- Two modes. `SHEET`, the initial one: the whole image, centered in the logical frame, at its left or top edge when it is larger than the frame. `ANIMATION`: the selected animation, the pivot of the sheet at the center of the logical frame.
- The first animation is selected at the opening, none when the sheet has no animation. `selectAnimation(name)` plays another from its start and refuses an unknown name.
- `getCellAt(frameX, frameY)` gives the index of the cell under a point of the logical frame, or `NO_CELL`.
- `reload(document)` follows a change. The `SheetReloader` of `edit-live` gives the sheet its new animations: the sprite keeps its frame and the time spent in it. When it refuses (the cells or the pivot changed), or when the document names another image, the sheet is built again and the selected animation plays from its start, the first one if its name is gone.
- A sheet that cannot be built, such as one whose image cannot be read, leaves the view as it is: `reload` returns `false` and `getRefusal()` says why; the document keeps the change. At the opening, the exception of the reader goes out of the constructor.

### The object preview

- `ObjectPreview` owns a world of its own, over `TraitFactoryRegistry.copy(world)` of the registry of the editor: the same ids, schemas and factories, shared. The world of the registry never creates an object.
- `copy(world)` registers the trait types of the registry in the other world, once each, and changes neither the source nor its world. It refuses a world that already holds one of the types, before it registers any. It is a snapshot of the registrations at the call. `getStorage(type)` gives the storage of a type in the world of a registry, or `null`.
- The preview reads the document with `ObjectDefinition.read` and creates one object. A document of another format is refused, `Not an object file: <format>`, and at the opening the exception of the reader goes out of the constructor. When the file names no `lionengine:transformable`, the preview adds one at the origin to its object, never to the file.
- No system runs: the object stands where it is created. Play and pause drive the animation of its sprite only.
- The camera is centered on the origin, at the scale of the game multiplied by the zoom.
- `reload(document)` removes the object and creates it again from the new definition, so a trait removed from the file is gone at the next frame. A definition the reader refuses leaves the object, with `getRefusal()`.
- The sprite stands with the pivot of its sheet on the position of the object. `setSprite(sprite, document)` chooses another one, or none with `null`; it reads the sheet from the document when one is given, else from the resources. A document that is not the sheet file of the sprite is an `IllegalArgumentException`. A sprite that cannot be loaded, or whose sheet has no such animation (`No animation <name> in <sheet>`), leaves the one shown and is told by `getSpriteRefusal()`, apart from the refusal of the definition.
- A frame is, in order: the background, the sprite, the shapes by `CollisionBoxes` then `BodyOutlines` of `debug`, in their default colors. `setSpriteVisible` and `setShapesVisible` hide them; both are shown at first.
- The shapes are those of the debug overlay of a game ([`debug-overlay.md`](debug-overlay.md)): the box or the circle of a `Collidable` at its offset, and the circle, box or polygon of a `RigidBody` around its center of mass at its angle, also before any step of the dynamics.

### Both previews

- The zoom is a whole factor from `1` to `8`, `1` at first: `Zoom out of [1, 8]: <value>`. The background is `0xRRGGBB`, or `NO_BACKGROUND` (`-1`), the initial value.
- `reload` refuses the document of another file: `Not the document of <key>`. After `close()`, a call that draws, updates or changes the content is an `IllegalStateException`, `Preview closed`.
- Render parity (`REQ-EDIT-006`): a preview gives the same render commands as a game that loads the same file and draws it at the same place and scale.

### The tabs

- `TabContents` chooses the tab of a document in one table by format: particles, sheet, object, level and level theme, then the formats a game gives a view of ([`desktop-editor.md`](desktop-editor.md)).
- Every tab has the common content `PreviewPane`: the controls above the view, a list beside it, the inspector at the right, and a line of the refusal below the view (`Not shown by the preview: <reason>`).
- The controls of every view (`ViewControls`), icons with a tool tip: pause and play, one step, the time scales `1`, `1/2` and `1/4`, the zoom, also changed by the wheel over the view (in a level, with the shortcut key of the system held), the background color. They are kept for the life of the tab and never written in a file.
- An overlay is painted by Swing over the frame, outside the commands of the engine, so it does not change the render parity.

### The sheet tab

- The list beside the view holds the animations; selecting one plays it. Animations are added, removed and renamed by the map rows of the inspector.
- In the sheet mode the overlay outlines and numbers every cell, marks the cells of the selected animation with their places (`#1`, `#2`), and fills the cell of the current frame. In the animation mode it draws a cross on the pivot.
- In the sheet mode, a left click on a cell appends it to the `frames` of the selected animation. A click with the shortcut key of the system held (Ctrl, or Command on macOS) removes its last occurrence.
- For an animation with `frameDurations`, the same group appends its `frameDuration` with the frame, or removes the duration of the removed frame: the format refuses a list of another length.
- Each click is one group applied by the workspace. A group the document refuses changes nothing and is shown as `Not applied: <reason>`.

### The object tab

- The list beside the view holds the traits of the file in their order. "Add" asks an id among those the file does not name and adds the entry with its required members, asking for a value that cannot be built; "Remove" removes the selected one. Each is one group; a refusal is shown under the list as `Not applied: <reason>`.
- Two toggles, for the shapes and for the sprite, hide what the view draws.
- The sprite is the one the launcher gives, and the button "Choose sprite" is then disabled. Else it is the one chosen in the tab: "None" or a sheet file without problem under the resource folder of the object file, then one of its animations. A sprite not drawn is shown as `Sprite not shown: <reason>`.
- The choice, when its sprite can be loaded, is kept in the state file of the editor, never in the project, and restored when the tab opens again, in this window or the next.
- The shell tells the other tabs each change, reload or closing of a file (`PreviewTab.follow`): the object tab reads the sheet of its sprite again when it changes.

## API

Signatures: [`lionengine-editor.txt`](../agent-pack/api/lionengine-editor.txt), [`lionengine-ecs.txt`](../agent-pack/api/lionengine-ecs.txt), [`lionengine-debug.txt`](../agent-pack/api/lionengine-debug.txt). The types of `editor-swing` are package-private.

| Type | Module | Role | Example |
|---|---|---|---|
| `SheetPreview` | `editor`, package `view` | view of a sheet file | `SheetPreviewExample` |
| `ObjectPreview` | `editor`, package `view` | view of an object file | `ObjectPreviewExample` |
| `EditorRegistry`, `ObjectSprite` | `editor` | scale of the game, sprite of an object file | `BombEditor` |
| `Workspace.getResources`, `getLiveResources` | `editor` | resources of a data file | |
| `TraitFactoryRegistry.copy`, `getStorage` | `ecs` | registry over another world | |
| `CollisionBoxes`, `BodyOutlines` | `debug`, package `drawing` | drawing of the shapes | `DebugOverlayExample` |

A launcher gives the data as in the recipe "Extending the editor for a game" of [`../game-development-guide.md`](../game-development-guide.md). Each launcher of `showcase-editor` gives the scale of its game.

## Files and formats

- The game files are `lionengine.sheet` and `lionengine.object`; no member exists for the editor.
- The state file of the editor holds the sprites chosen in `objectSprites`, an array of objects: `object`, the absolute path of the object file; `sheet`, the key of the sheet; `animation`, its name.

## Lifecycle and threads

- The workspace, the inspectors and the views run on the Swing event thread, so a change is always between two iterations of a view.
- A preview is created when its tab first shows, iterated while it is shown and closed with it. The sheet preview releases its sheet and textures; the object preview removes its object and releases the sheet it loaded and the texture of its shapes.
- Two previews at once keep their objects apart.

## Platforms

`editor` and `editor-swing` are desktop only, excluded from the Android build. `ecs` and `debug` are shared modules, built and run by the Android verification.

## Editor impact

This is the editor: it adds no parameter to a schema.

## Tests

- `TraitFactoryRegistryCopyTest` (`ecs`), `CollisionBoxesTest` and `BodyOutlinesTest` (`debug`): the copy of a registry, the shapes and their allocation.
- `EditorRegistryTest`, `WorkspaceTest`, `InspectorKeyChoicesTest`, `SheetPreviewTest`, `ObjectPreviewTest` (`editor`): the data of the game, the resources, the ids offered, both previews with their reloads and refusals.
- `SheetPreviewExampleTest` and `ObjectPreviewExampleTest` (`examples`): the render parity over 60 steps, for two animations and four object files.
- `SheetTabTest`, `SheetFramesTest`, `ObjectTabTest`, `InspectorTraitIdsTest`, `EditorStateTest` (`editor-swing`, without a window), and `SheetWindowTest`, `ObjectWindowTest` with the tag `platform` (`xvfb-run -a mvn -B verify -Pplatform-tests`).
- `ShowcaseGameDataTest` (`showcase-editor`) and `BombEditorTest`: the data the launchers give.

## Not done

- The color templates of a sheet are edited in the inspector and not shown by the preview.
- The object preview does not simulate its object.
- Traits are not reordered. A trait id that shares its storage with a trait of the file is still offered: the reader refuses it.
- A `REGISTRY_ID` parameter outside the key of a map stays a text field: the model does not know its registry.
- A sheet under a resource root nested in the one of the object file is read from its file, not from its open document.
- Under no registered resource root, the command `validate` reads a file from its own folder and the workspace from the folder of the project: a sheet in a sub-folder cannot name its image for both, so a game registers a root (`EditorRegistry.addRoot`).
- The pixels of an image cannot be painted, and an atlas or an Aseprite file has no tab: a sheet file is a grid ([`sprite-sheet.md`](sprite-sheet.md)).
- No launcher of the showcase gives the sprite of an object file: no game of it has both an object file and its sheet file.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 460
-->
