# Command `render` and agent server of the editor

What an agent uses to see and change the data of a game without a window: the command `render`, which draws a data file into a PNG, and the command `serve`, a Model Context Protocol server over the standard input and output.

- State: Available
- Modules: `editor`; the launchers of `showcase-editor` and `examples`
- Requirements: `REQ-EDIT-010`, `REQ-EDIT-006`, `REQ-EDIT-001`, `REQ-EDIT-007`
- Decision records (the reasons, opened by number): ADR-0337, ADR-0341, ADR-0414, ADR-0415, ADR-0416, ADR-0421, ADR-0469, ADR-0480, ADR-0491, ADR-0495, ADR-0496

## What it does

- Draws a level, an object, a sprite sheet, a particle file, a theme or a format of the game that has a view, with the pixels of the window, without a display.
- Lets an agent list and read the files of a project, get their schemas, check them, list the objects of a level, apply, undo and redo groups of operations, see the result, and save.
- Applies the checks, the undo history and the journal of a person's change. Nothing is written until `save`, so the agent shows a diff of the files.
- The playtest tools of the same server are in [`playtest-bots.md`](playtest-bots.md).

How an agent uses it, with the configuration of the server: [`../agent-workflow.md`](../agent-workflow.md), "Editing data with the editor".

## Rules

### The command `render`

```text
editor render <file> <out.png> [--size <width>x<height>] [--steps <count>] <folder>...
```

- The file is a data file of the project of the folders. It is drawn by the view the window shows for its format, from the table `PreviewScenes`: the same document, size and steps give the pixels of the window (`REQ-EDIT-006`).
- Size: each side in `[1, 4096]`. By default a level is drawn whole at the scale of the game, clamped to these bounds, and any other format in 320 by 240 pixels.
- Steps: fixed steps of the view run before the picture, `0` by default, at most 216,000, one hour at 60 steps per second. A particle file needs some to show its particles.
- The picture is an 8-bit RGB PNG: a frame is opaque.
- The registry needs pictures (`EditorRegistry.setPictures`). `SwingLauncher` gives them; a launcher on `EditorLauncher` gives the extension `new ViewPictures()`. Without them: `No pictures: the launcher gives no views of the engine`.
- Exit codes: `0` written; `1` the file is invalid or cannot be drawn, its line on the standard output; `2` a usage, input or output error on the standard error: a file outside the project, a format without a view, a size or steps out of bounds, no pictures, an output that cannot be written. Nothing is written unless the picture is drawn.

### The protocol of `serve`

```text
editor serve <folder>...
```

- The launcher of a game serves its project with its formats and traits. A folder that does not exist and an input that cannot be read exit with `2`, the end of the input with `0`.
- Messages are JSON-RPC 2.0, one per line of UTF-8 text. Nothing but messages goes to the standard output; the log goes to the standard error, with a line `Not saved: <path>` per file left changed at the end.
- Protocol version `2025-06-18`. `initialize` answers the server `lionengine-editor`, the version of its JAR, or `development` without one, and the capability `tools`. `ping`, `tools/list` and `tools/call` are served: no resource, prompt nor sampling.
- The `id` of a request is a text or an integer; any other, and a batch of messages in an array, are `-32600`. A notification is not answered, and an empty line is ignored.

| Error | Case |
|---|---|
| `-32700` | a line that is not JSON |
| `-32600` | a message that is not a JSON-RPC 2.0 request |
| `-32601` | an unknown method |
| `-32602` | an unknown tool; an argument unknown, missing, of the wrong type or out of its bounds |
| `-32603` | an exception nobody expected: its trace on the standard error, the session and its edits kept |

- A tool that refuses is no error of the protocol: its result is marked `isError`, with the reason, and the file, line and field when the engine refused.

### The tools

The arguments of each tool have a JSON Schema in `tools/list`. A result is a text, JSON on one line but for `read_file` and `get_schema`, or a PNG image in base64.

| Tool | Arguments | Result |
|---|---|---|
| `list_files` | none | the data files, those created or deleted looked for first: `path`, `format`, `opened`, `changed`, `conflict`, `problem` (as last checked on the disk) |
| `read_file` | `path` | the JSON text of the document as edited; the bytes of the disk for a file that cannot be opened |
| `get_schema` | `format` or `trait`, one of them | the JSON Schema that `schema` writes |
| `validate` | `path` (optional: every file) | `checked`, `problems`: the lines `validate` prints |
| `level_objects` | `path` of a level | per object: `layer`, `layerIndex`, `index`, `pointer`, `file` or `id`, `name`, `x`, `y`, `values` |
| `apply` | `path`, `operations` (RFC 6902 objects), `label` (optional) | `path`, `label`, `operations` (their count), `changed` |
| `undo`, `redo` | `path` | the same members |
| `render` | `path`, `width`, `height`, `steps` (optional) | the picture, with the bounds and the defaults of the command; a side given alone is completed |
| `reload` | `path` | `path`, `opened`, `problem`: the version of the disk taken |
| `save` | `path` (optional: every changed file), `journal` (optional) | `saved`, `journal`, and `problems` when there are some |

- A path is relative to the folder of the project that holds the file, with `/`, as `list_files` gives it, or absolute. A relative path is looked for in the folders in their order.
- The server keeps no selection: a tool names its file, and an object of a level by the `pointer` of `level_objects`.
- `read_file`, `level_objects`, `apply`, `render` and `playtest` open the file as a document, which stays open until the end of the input. `undo`, `redo`, `reload` and `save` with a `path` refuse a file that is not open: `File not opened: `.
- Only `list_files` looks for the files created and deleted: the other tools take a new file after it. A path outside the list is refused: `Not a data file of the project: <path>`.
- `playtest_probes` and `playtest` are in [`playtest-bots.md`](playtest-bots.md), "Rules". A run takes at most the `steps` of its script, from `1` to one hour at the update rate of the game: 216,000 at 60 steps per second.

### Reading and changing

- `apply`, `undo` and `redo` go through the `Workspace`: the engine reader checks the change with the other files as edited, and the group goes to the undo history and to the journal of the session. A refused one changes nothing.
- `validate`, `level_objects` and `render` read every file as edited, saved or not, so `validate` agrees with `apply`. The command `validate` reads the disk (ADR-0495).
- In `validate`, a resource that a reader cannot read is a problem of that file.
- Before each call, the open files are compared with the disk. A document without changes follows its file. A changed one keeps its edits: every result that finds it ends with the text `Changed on the disk since it was read: <path>`, and `list_files` marks it `conflict` until it is saved, reloaded or closed.
- `reload` drops the edits and the undo history of the document. The groups dropped stay in the journal: a replay applies or skips them by their base.

### Saving

- `save` writes the file given, or every changed file in opening order, each read again by the engine reader first. It stops at the first failure, the files before it written.
- When this call finds a file it would write changed on the disk under its edits, it writes nothing. The next `save` writes over it; `reload` takes the version of the disk.
- The journal is a `.json` file, absolute or relative to the first folder, in a folder of the project once the symbolic links are followed, new or a journal already. Anything else is refused before a file is written, starting with `Journal refused, `.
- `problems` names each file the save leaves refused on the disk, with its `path`, its `problem` and `unsaved`, the changed files to save too, empty when saving them would not remove the problem:
  - each file written that has a problem, whatever its cause; `unsaved` holds the changed files it comes from (ADR-0495);
  - then each other changed file whose version on the disk this save broke, its `path` not in `saved` (ADR-0496).
- Without a problem, the result has no member `problems`. The rules of the search are those of [`desktop-editor.md`](desktop-editor.md), "Saving".

## API

Module `editor`; signatures: [`lionengine-editor.txt`](../agent-pack/api/lionengine-editor.txt). The server and the commands are package-private.

| Type | Role | Example |
|---|---|---|
| `EditorPictures`, `ViewPictures` (package `view`) | pictures of the registry, drawn by the views | `LevelPictureExample` |
| `ViewPlatform` | platform of a view, without a display | |
| `EditorLauncher.launch(args, in, out, err, extensions...)` | a command with its standard input given | `LevelServerExample` |

## Lifecycle and threads

- Both commands run on the main thread: the server reads a line, answers it, then reads the next.
- A picture is drawn off screen by `render-awt` over a canvas that is never shown, with `java.awt.headless=true` too. Its steps run one by one, without a timer, and all it loads is released before the answer.
- The edits not saved at the end of the input are lost.

## Platforms

Desktop only: `editor` is left out of the Android build. The protocol is written on the `JsonReader` and `JsonWriter` of `core`, the PNG by the `PngEncoder` of `graphics`: no third-party library.

## Editor impact

This is the editor. It adds no parameter and no format of a data file.

## Tests

All run without a display.

- `RenderCommandTest`: levels, definitions, a theme, every exit code. `RenderParityTest` of `editor-swing`: the picture of a level has the pixels of its tab.
- `AgentServerTest`: the handshake, the queries, the refusals, the errors of the protocol, over a fake standard input and output.
- `AgentChangesTest`: apply, undo, redo, pictures and objects as edited, save and conflicts.
- `AgentSafetyTest`: the unexpected exception, the journal inside the project, the conflict refused once, `reload`, a file created.
- `AgentUnsavedTest`: the member `problems` in both directions, `validate` as edited.
- `LevelPictureExampleTest`, `LevelServerExampleTest` (`examples`); `FoxHopServeTest` (`showcase-editor`): an object of a level of Fox Hop moved, drawn, saved and checked with its launcher.

## Not done

- No transport over a network, and no attachment of the server to a running game: it works on the files of a project.
- A level is drawn at the zoom 1 only.
- No tool closes a document or creates a file.
- A copy of the data of a game keeps the path of its resource root, such as `com/b3dgs/lionengine/showcase/meadow`, for the files it names to be found.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 495
-->
