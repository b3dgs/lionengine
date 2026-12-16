# ADR-0415 — The agent server of the editor: its protocol and its queries

- Status: ACCEPTED
- Date: 2026-12-16
- Decision makers: project owner (2026-12-16: decision 2 of [`editor-agents.md`](../features/editor-agents.md), option A: the protocol written on the JSON reader and writer of `core`, no dependency); agent for decisions 3 and 5 of the page (tools only, no selection) and for the names and the details below that the page leaves to its batch 2, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-010`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

[ADR-0337](0337-agent-surface-of-the-editor.md) decision 2 asks for an agent server of the editor: the Model Context Protocol over the standard input and output, the tools of the editor with the checks of a person. Batch 2 of [`editor-agents.md`](../features/editor-agents.md) delivers the transport, the handshake and the queries; batch 3 the changes, the picture and the save.

## Decision

1. **The command**: `serve <folder>...`, a command of `CommandLine` (`ServeCommand`, package-private): the workspace of the folders, then the server reads its standard input line by line until its end, and exits `0`; the standard error tells `Serving <n> data files of <m> folders.` at the start and `Not saved: <path>` for each opened document still changed at the end; a missing folder or an input error exits `2`. Nothing but messages is written on the standard output.
2. **The input of a launcher**: `EditorLauncher.launch(args, in, out, err, extensions...)`, public, gives the standard input of a command (the server's messages); `launch(args, out, err, extensions...)` and `run(args, extensions...)` give `System.in`. A test or a launcher of a game serves fake input through it (example `LevelServerExample`).
3. **The transport** (`AgentServer`, package-private): JSON-RPC 2.0, one message per line of UTF-8 text, each answer written on one line (the `JsonWriter` of `core` writes indented text, put on one line by `AgentMessage`, the escapes of its strings kept) and flushed; a blank line is ignored; requests are answered one at a time, in order. An id is a string or an integer; a message without id is a notification, never answered, whatever its method. Errors: `-32700` a line that is not JSON (id `null`); `-32600` a value that is not an object, a `jsonrpc` other than `"2.0"`, a method that is not a string, an id that is neither a string nor an integer; `-32601` an unknown method; `-32602` the parameters of `tools/call` (not an object, no tool name, an unknown tool, an unknown, missing or mistyped argument).
4. **The handshake**: `initialize` answers the protocol version `2025-06-18` whatever the client asks, the capability `tools` (`listChanged` false) and the server `lionengine-editor` with the implementation version of the `editor` jar (`development` when run from classes); `ping` answers `{}`; `tools/list` answers the tools, each with its name, description and input schema (JSON Schema, `type` object, its properties, the required ones, no other property).
5. **The queries** (`AgentTools`, `AgentQueries`): `list_files` (each data file of the workspace: path relative to its folder with `/`, format, whether opened, changed, and its problem when it has one), `read_file` (the JSON text of the document in its edited state when opened, else the bytes of the disk), `get_schema` (exactly one of `format` or `trait`: the JSON Schema `schema` writes), `validate` (one file, or the whole project: `{"checked": n, "problems": [...]}`, each problem a line as `validate` prints it, the edited state of an opened document checked), `level_objects` (each object of a level: its layer name and index, its index in the layer, the JSON Pointer of the object in the document, its definition file, kind (`id`), name, position in pixels (`x`, `y`) and values). A path is a path of the workspace, absolute or relative to one of its folders, tried in order. A tool that cannot answer (a file outside the project, a level tool on another format, a format without schema, an unreadable file) answers a result marked `isError` with its message, never a protocol error.
6. **No resources, no selection** (decisions 3 and 5): the server offers tools only, and keeps no selection: a tool names its file and, for a level, its object by layer and index as `level_objects` lists them.

## Options considered

- **The official Java SDK of the protocol.** Rejected by the owner (decision 2, option B): a dependency and its JSON library for the five methods the server needs.
- **The server in a new module.** Rejected: it serves the workspace of `editor` and its commands; a module of its own would publish their types.
- **An answer to a notification of an unknown method.** Rejected: JSON-RPC 2.0 never answers a notification.

## Consequences

- **Positive consequences:** an agent client starts a game launcher with `serve` and reads the data files of the game, their schemas, their problems and the objects of a level, with the readers of the engine.
- **Costs / constraints:** one request at a time; the output is the protocol only, so a launcher writes its log to the standard error.
- **Impact on modules and APIs:** `editor`: the command `serve`, `EditorLauncher.launch(args, in, out, err, extensions...)`; no new dependency; the row of `editor` of [`../architecture/modules.md`](../architecture/modules.md).
- **Impact on tests and documentation (including Android/DEX compatibility):** `AgentServerTest` (the handshake, each query, the refusals, each protocol error, the notifications, the end of the input, a missing folder), `LevelServerExampleTest`; desktop only, no Android impact.

## Validation

Batch 2 of [`editor-agents.md`](../features/editor-agents.md).
