# In-game editor

An editor inside a running game: a developer selects an object or an effect, changes its values with the mouse or by touch, pauses, steps and undoes, and what was built from the changed file follows at once, between two steps.

- State: Available
- Modules: `edit-live`; its engine parts in `ui`, `graphics`, `ecs`, `scenery`, `level`; Fox Hop in `showcase`, `showcase-editor`, `android/showcase`
- Requirements: `REQ-EDIT-004`, `REQ-EDIT-005`, `REQ-EDIT-007`, `REQ-EDIT-018`
- Decision records (the reasons, opened by number): ADR-0330, ADR-0331, ADR-0332, ADR-0335, ADR-0347, ADR-0349, ADR-0354, ADR-0356, ADR-0360, ADR-0385, ADR-0401, ADR-0468, ADR-0478, ADR-0483, ADR-0484, ADR-0595

## What it does

- Opens the files of a running game as documents ([`edit-documents.md`](edit-documents.md)) and applies each change between two steps.
- Updates what was built from a file with live reloaders: particles, object definitions, sprite sheets, backgrounds, water, levels, interface pages, and those of the game.
- Draws a bar of controls and an inspector built from the schemas, with the widgets of `ui`, for a mouse or for fingers.
- Keeps the changes as a journal, which the command `apply` brings into the project.
- Serves the players too, within what the game allows: [`player-editor.md`](player-editor.md). The level mode is in [`level-format.md`](level-format.md), the layout of the menus in [`interface-pages.md`](interface-pages.md), the session with the desktop editor in [`editor-attachment.md`](editor-attachment.md).

## Rules

### What the game does

The editor is off unless the game creates a `LiveEditor`. The game, in order:

1. creates it with its scene, with one of the two constructors: `LiveEditor(inbox, resources, formats, store, log)` for `EditProfile.DEVELOPMENT`, in a development build; `LiveEditor(inbox, patches, strings, log)` for `EditProfile.PLAYER`;
2. puts `getProvider()` first in the resources of its loaders, so that what it builds later has the edited values;
3. registers a `LiveReloader` per format that follows the changes;
4. opens the interface with `openInterface`, giving the `LiveObjects` that may be selected, the front-end and the size of its frame; or posts changes itself;
5. calls at each step `update(input, view, seconds)`, then `beginStep()` once, and steps its world only when that answers `true`;
6. calls `render(commands, view, layer)` at each frame;
7. calls `close()` with the scene.

The editor reads no device: the game fills the `UiInput`, and samples the `CameraView` from its camera; a view never sampled is an `IllegalStateException` while the interface is open.

### Changes between two steps

- `post(key, group)`, `postUndo(key)` and `postRedo(key)`, from any thread, go to the inbox of the loop and apply at the start of a turn, paused or not, never during a step. They answer `false` when the inbox is full or the editor closed. Each document has its own undo history.
- A document is opened from the resources of the game when it is first needed, with the edit format of its format, and kept until the editor closes. A file of a format that the game gave no edit format for is a `DefinitionException`.
- A group applied goes to the reloaders of its format, in the order of their registration, then to the `LiveListener`s.
- A refused group changes nothing. A reloader that fails leaves the change applied, and the next reloaders are called. Both are kept in `getLastRefusal()`, counted and logged at `WARNING`, and the loop goes on, for a `DefinitionException`, a `ResourceException` or an `IllegalArgumentException`: another exception of a reloader goes to the loop. An undo without a change to undo is a refusal too, `Nothing to undo: <key>`, as a redo. An exception of a listener goes to the loop once every listener was told.
- `postRemote(group)` applies one group of a session by the replay rule of the journal ([`editor-attachment.md`](editor-attachment.md)); a player editor refuses it.

### Reloaders

A reloader reads the new content with the engine reader, over `document.over(resources)`, on the runtime thread. The game tells each one what it built from which file.

- `ParticleReloader`: the emitters take the new `ParticleDefinition` at once; the living particles keep what was drawn for them (speed, life, sizes, frame), and follow the rest, such as the gravity, the drag and the colors ([`particles.md`](particles.md)). A file whose frames differ from those of an emitter is refused for all.
- `ObjectReloader`: on each alive object of the file, the traits whose parameter object changed are replaced at the next flush of the world, in the state of a new object; the others stay the same instances. A trait added to the file is added to them; no trait is removed. An object added after a change gets the changes made before it; one still pending gets them with the next object added or the next change of the file.
- `SheetReloader`: the sheet takes the new animations, and each sprite that plays an animation of the sheet goes on in the one of the same name, its frame, time and state kept. The cells and the image never change in a live reload: another grid is refused, as is a file without an animation that a sprite plays. A file has one sheet.
- `BackgroundReloader` and `WaterReloader`: [`background-file.md`](background-file.md). `LevelReloader`: [`level-format.md`](level-format.md). `PagesReloader`: [`interface-pages.md`](interface-pages.md).

### Pause, step and slow time

- `beginStep()` answers `false` while paused; `true` once after `step()`; `true` at every step, every second (`HALF`) or every fourth one (`QUARTER`) otherwise. The world always steps by the fixed step, so a slowed game stays deterministic. The loop never slows, nor does the editor.
- Opening the interface pauses, so that a moving object can be selected; closing it resumes and saves. A `LiveEditor` without its interface runs.

### Selection

- The game lists at each step, in `LiveObjects`, its objects (file, id, center and size in meters) and its effects (file, id, position), selected within a square of 16 pixels.
- A press selects the last entry of the list that holds the point, read through the view, zoom and shake included; a press elsewhere clears the selection. The selected entry is outlined. The widgets of an interface page come first when the game gives its pages ([`interface-pages.md`](interface-pages.md), "In the running game").
- `update` answers `true` when the pointer belongs to the editor: every press, hold and release in the frame while the interface is open, on the scene too, and the release of a finger that left it. The game then ignores it.

### Inspector

- One page per file. An object definition has a button per trait, which opens the page of its parameters; another file has its parameters, without its header. With a mouse, every parameter; by touch, those flagged `basic`, a `basic` group with all its rows.
- The parameters of a trait come from the `TraitFactoryRegistry` given to `LiveObjects`; without it, or for a factory without schema, the page of the trait has no row.
- A list of groups, of any count and at any depth, gives one button per element written in the document, in its order, labeled by the text of its member `name`, else `<list>.<index>`. The button opens the page of the element: `BACK`, then its members, named from the member (`factor.x`) and written at their own pointer (`/layers/1/factor/x`). By touch, the `basic` lists, and in an element its `basic` members. A list that the document does not hold gives no button.
- The buttons are those of the traits and the elements found when the page of the file is first shown. The inspector neither adds, removes nor moves an element; one added or removed otherwise shows once the interface is opened again.
- The widget of a parameter:

| Parameter | Widget |
|---|---|
| integer with both bounds | `Slider` of its step, `1` without one |
| real with both bounds | `Slider` over whole steps, 1/100 of the range without one |
| number without both bounds, beyond `int`, or with a range below one step | `Stepper` of its step, `1` for an integer and `0.1` for a real without one, clamped to the bound it has |
| boolean, choice | `Toggle`, `Choice` |
| another type, or a number whose minimum is not below its maximum | a `Label`: shown, not changed |

- A group gives one row per member, `size.start.min`; a range two rows, `.min` and `.max`; a list of fixed count of numbers, booleans or choices one row per item, `gravity.0`. Each row changes the document at its own place, by the rule of `FieldPath` ([`edit-documents.md`](edit-documents.md)).
- A change is posted at once. The changes of one widget while the pointer or a direction is held make one undo step.
- The widgets follow the document at each revision and after a refusal. An infinite default is shown as `Infinity`.
- A page longer than the frame ends with `MORE`, which opens the next rows; every page but the first starts with `BACK`.
- The texts are English constants: this profile is for developers. A player reads the strings of the game.

### Controls and layout

- The bar holds pause or resume, step, `1X`, `HALF`, `QUARTER`, undo and redo of the file shown, save and close. The line below shows the last refusal, the notice of `setNotice`, or the widget selected in an interface page, whichever came last. The bar reads the pointer only; the keys go to the inspector, or to the widget selected in an interface page.
- A row is 16 pixels high with a mouse and 32 by touch (`MOUSE_ROW`, `TOUCH_ROW`), a button 64 wide, the panel 256, with 2 between them.
- The interface fits its frame: the buttons in one row when it is 592 pixels wide or more, else in two rows of five and four with narrower buttons if needed; a panel no wider than the frame; lower rows when the bar, its line and three rows would not fit. In 640 by 360, a page has 18 rows with a mouse and 8 by touch, its first one, the key of the file or `BACK`, included; at least three in any frame. It is made for a frame from 320 by 180, and the size is read at the opening.
- The bar has an opaque background over the whole width, the panel one in the tooltip color of the theme (none for `UiTheme.NO_FILL`).

### Saving

- The development profile writes nothing in the project. Every group applied, undo and redo included, goes to one journal for the run. `save()`, the closing of the interface and `close()` write it to the `SaveStore` of the game under `edit/journal.json`, over the one before, even when it is empty. A write that fails is a refusal for the button `SAVE` and the closing of the interface, and an exception of `save()` and `close()`. A run starts with an empty journal.
- On the desktop, `apply` of the launcher of the game brings it into the project: `FoxHopEditor apply <storage>/edit/journal.json lionengine-showcase/src/main/resources`.

### Development and release builds

- The game decides what a development build is, and creates the development profile in one only. A release build may link `edit-live`, which the player profile needs, but not the session of the desktop editor.
- Showcase, on the desktop: a game started with `--debug` and not from a package (the system property `jpackage.app-path`). On Android: an application built with `-Pshowcase.develop=true`, which sets the meta-data `com.b3dgs.lionengine.showcase.develop` that the activity reads.

### Fox Hop

- `F4` opens and closes the editor over the play scene, with the mouse. On Android, exactly two fingers held for one second on the same half of the frame, outside the virtual buttons, open it by touch, once until they are lifted, and the back key closes it.
- It lists the background, the water, the bodies and the objects of the level, and the emitters of the run, of the landing and of the sparkles, the run last, so that it wins at the feet of the fox.
- The editor lives with the play scene; without a writable storage it is not created and a warning is logged. The reloaders are bound again to the world of the next life, whose crates take the edited values.
- While the interface is open, the world is flushed at each step, so that an object changed in pause is seen at once. The keys of the game still play it.

## API

Module `edit-live`; signatures: [`lionengine-edit-live.txt`](../agent-pack/api/lionengine-edit-live.txt).

| Type | Role | Example |
|---|---|---|
| `LiveEditor`, `EditProfile`, `LiveFrontEnd`, `LiveObjects` | the editor and what it may select | `LiveEditExample` |
| `LiveReloader`, `ParticleReloader`, `ObjectReloader` | live reload | `LiveEditExample` |
| `SheetReloader`, `BackgroundReloader`, `WaterReloader` | live reload | `SheetReloadExample`, `BackgroundReloadExample` |
| `LiveListener` | groups applied and remote refusals | `LiveListenerExample` |
| `LevelReloader`, `LevelGame` | levels | `LevelEditExample` |
| `PagesReloader`, `LiveObjects.setPages` | interface pages | `PagesEditExample` |
| `PlayerPatches`, `PlayerScope`, `LevelOperation` | changes of the players | `PlayerEditExample` |

## Files and formats

`edit/journal.json`, a `lionengine.journal` ([`edit-documents.md`](edit-documents.md)).

## Lifecycle and threads

- The posts are for any thread, as is the reading of `getProvider()`; the rest is for the runtime thread.
- `close()` closes the interface, which releases the images of its theme, saves, and drops the documents. A closed editor accepts no change and serves no file. The inbox, the resources, the store, the objects and the emitters stay the game's.
- Nothing is allocated per step and per frame while nothing changes, with the interface open; a change writes and reads its document.
- `edit-live` depends on `edit`, `ecs`, `camera`, `graphics`, `scenery`, `render-api`, `ui`, `level`, `core` and `resources`; no engine module depends on it.

## Platforms

Shared code, the same on the desktop and on Android. Only Fox Hop reads the build of its platform.

## Editor impact

This is the editor. It adds no parameter to a schema; it reads those of the formats the game gives, and their `basic` flag by touch.

## Tests

- `LiveEditorTest`, `SimulationTest`, `ListenerFailureTest`, `EditedFilesTest`: changes between the steps and never during one, undo, refusals, the journal.
- `ReloaderTest`, `SheetReloaderTest`, `BackgroundReloaderTest`, `WaterReloaderTest`, `LevelReloaderTest`, `PageModeTest`: what follows a change.
- `ObjectPickerTest`, `InspectorTest`, `NestedRowsTest`, `GroupListTest`, `PageBuilderTest`, `PageRowsTest`, `LiveInterfaceTest`, `LiveLayoutTest`: selection, pages, widgets, bar and frame sizes, nothing allocated.
- `LiveEditTest` and `TouchEditTest` of `showcase`, `FoxHopApplyTest` of `showcase-editor`: Fox Hop, and no editor outside a development build.
- On an Android device or emulator: `ShowcaseActivityTest.testFoxHopEditor` with `-Pshowcase.develop=true`, `testFoxHopWithoutEditor` without it ([`android-compatibility.md`](../android-compatibility.md)).

## Not done

- A text, a key, an id, a color, a map or a list of variable count of plain values is shown and not changed here: the desktop editor changes them.
- A new image or another grid of a sheet needs the scene restarted.
- A rotated body is selected and outlined by its box without the rotation.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 440
-->
