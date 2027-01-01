# Desktop editor attached to a running game

A session between the desktop editor and a game in a development build, on the same computer or on a phone: a change made in the window is seen at once in the game, and a change made in the game reaches the documents of the window.

- State: Available
- Modules: `edit-session`, `editor`, `editor-swing`; its transport in `network`, the groups told in `edit-live`; used by `showcase`, `showcase-editor` and `android/showcase`
- Requirements: `REQ-EDIT-005`, `REQ-EDIT-004`, `REQ-EDIT-007`, `REQ-NET-002`, `REQ-NET-018`
- Decision records (the reasons, opened by number): ADR-0330, ADR-0335, ADR-0400, ADR-0401, ADR-0402, ADR-0403, ADR-0404, ADR-0406, ADR-0407, ADR-0408, ADR-0466, ADR-0468, ADR-0469, ADR-0471, ADR-0474

## What it does

- The game shows a pairing code; the developer types it in the window and is attached, over UDP on the computer or the local network, or over USB.
- Both sides send each other the groups of operations they apply to the same documents; the in-game editor and the window stay usable together.
- The window pauses, resumes, steps and slows the simulation of the game.
- The window finds the games of the local network.
- A release build holds none of it, and the packaging fails if it does.

## Rules

### Ways and binding

| Way | Transport | The game listens on | The editor connects to |
|---|---|---|---|
| Same computer | `SessionWay.UDP` | `127.0.0.1` | `127.0.0.1` |
| Wi-Fi | `SessionWay.UDP` | every interface | the address of the device |
| USB | `SessionWay.TCP`, the `StreamTransport` of `network` | `127.0.0.1` of the device | `127.0.0.1` of the computer, after `adb forward tcp:19890 tcp:19890` |
| Tests | `LoopbackNetwork` | the same process | the same process |

- The game is the server, for one editor at a time; the editor is the client. The default port is `19890` for UDP and TCP (`SessionProtocol.DEFAULT_PORT`), another than that of the games, so a networked game and its session run side by side.
- USB needs TCP, since `adb forward` carries no UDP; the transport is described in [`network.md`](network.md).
- There is no relay, host name or encryption: the session is for a development build on a computer or a local network.

### Pairing and end

- `GameSession.start(transports)` draws a code of six decimal digits from `SecureRandom`, shows it in the notice line of the in-game editor, `Attach: <code> (port <port>)`, and logs it at `INFO`. The port is that of the first transport. Once an editor is attached, the notice is `Attached: <editor name>`; when it leaves, the code again.
- The code is compared in constant time. A wrong one is refused with `Wrong pairing code`; after five wrong ones in a row, the game draws a new code. Each start draws a new code.
- The joins use the game id `lionengine:edit-session` and the protocol version `2` for every game; the id and the version of the game travel in the hello. An editor of another protocol version, of other message types, or a second editor is refused by `network` (`GAME_MISMATCH`, `CONTENT_MISMATCH`, `SERVER_FULL`).
- The session ends when the editor detaches, the game stops it, or nothing arrives for the timeout of `network`, 10 s. The game goes on, and the window keeps its documents and their unsaved changes.
- `GameSession` refuses a `LiveEditor` of the player profile with an `IllegalArgumentException`. `SessionConfig` refuses an empty game id, a negative version and a name that `network` refuses. When a start or a connection fails, the transports given are closed.

### Messages

- Every message is reliable: the texts travel in parts (`edit-session:part`, each answered by `received`), and `applied`, `refused`, `control` and `state` are messages of their own, not ordered with the texts.
- The texts are JSON: the hello (`lionengine.session-hello`: the game id and version, the formats the game reloads, its opened documents with key, format, base hash, hash and revision, paused, slowdown), then the journal of the run, then one journal of one group per change. Data only, never a class name.
- A text travels in parts of 32 KiB, at most eight in flight, and is at most 16 MiB: a journal of the run that is larger is not sent and is logged; a larger group is refused by `EditorLink.send`. A part out of order ends the session on the side of the game.
- `applied` carries the number of the group of the editor it answers, the key, and the new revision and hash of the document of the game; `refused` its number, the key and the message, cut to 1,024 characters.

### Documents on attach

- Each document of the hello is linked to the file of the project whose path ends with its key; a key without a file is left out and listed.
- The groups of the run are replayed on the documents of the window by the rules of the journal ([`edit-documents.md`](edit-documents.md)). The changes are unsaved, and undone like any other.
- A document is different when its hash is then not that of the game. The developer sends the version of the project, or leaves it: `sendProjectVersion(file)` sends one group that adds each member of the root but `format`, and removes nothing that only the game has. The game refuses it for a document it never told the hash of, since its base is unknown.
- A game opens a document at its first change, so a game just started lists none: a file of a format the game reloads is linked by its first change in the window.

### Changes during the session

- A group applied in the window to a linked file, an undo or a redo included, is sent with the hash of the document before it. The game posts it to its `LiveEditor`, which applies it at the start of a turn, never during a step, and calls the reloaders of its format.
- The game answers `applied`, or `refused` when the check, the replay rule or its inbox refuses it. The window undoes the refused group while it is still the last change of its document; else it keeps it. Either way it tells the reason.
- A format without a reloader in the game is refused with `Format not edited by the game: <format>`; a group the replay rule leaves out with `Group not applied: <reason>`.
- A group applied in the game is sent to the window, which applies it by the same replay rule; a group left out is told with the reason of the journal, a key without a file with `No file of the project has this key`.
- No echo: the game answers a group of the editor and does not send it back, and the window does not send back a group of the game.
- Two changes of one document at the same time are ordered by the game: there is no merge beyond the replay rule.

### Simulation

- `pause()`, `resume()`, `step()` and `setSlowdown(1, 2 or 4)` act on the `LiveEditor` of the game at its next `update`. The game tells its state after each control and whenever it changes on its side.

### In the window

- The menu `Game`: attach, search, detach, send the version of the project of the document shown, pause, resume, one step, the three slowdowns.
- Once attached, a dialog lists the different documents, all selected, to send or to leave, and the keys left out; it does not open when there are none.
- The attach dialog asks the address (`127.0.0.1` by default), the port (`1` to `65535`), the way and the code; it lists the games found and gives the USB line.
- The search broadcasts to the port and asks `127.0.0.1` for one second, and keeps the answers of the game id of the session.
- The status bar shows `Game: <id> <version> - running` or `- paused`, with the slowdown. The groups refused or left out are rows of the problems panel, emptied at the next attachment: `Refused by the game: <message>`, with ` (undone in the window)` when it was, and `Change of the game not applied: <reason>`.
- A Swing timer of 15 ms calls the attachment, on the event thread, while a game is attached or searched.

### In the game

- A game creates a `GameSession` over its `LiveEditor` in a development build only, starts it, calls `update()` once per step, and closes it before its editor. Closing it writes to the network: on Android, where the game closes on the main thread when its activity is destroyed, it is closed on another thread, waited for, as `EditorSessions` of the Android showcase does.
- Fox Hop starts it with its in-game editor, behind the interface `EditorAttach`, which names no type of `edit-session`: over UDP on `127.0.0.1` on the desktop; over UDP on every interface and TCP on `127.0.0.1` on Android, with `-Pshowcase.develop=true`. When a transport does not open (a port in use), none is kept: there is no session, a `WARNING` tells why and the game goes on.
- The log of Android does not show `INFO`: the code is read in the notice line.

### Release builds

- Desktop: `scripts/package-showcase.sh` leaves the JAR of `edit-session` out of the image, then fails when a JAR of the image holds an entry under `com/b3dgs/lionengine/edit/session/`. `--check-image DIR` runs the check alone.
- Android: without `showcase.develop=true`, `android/showcase` compiles an `EditorSessions` that starts nothing and does not depend on `edit-session`; the task `check<Variant>EditSession`, run before each variant, fails when the module is in its runtime class path.
- `scripts/check-modules.py` lets only `editor`, `editor-swing`, `examples`, `showcase` and `showcase-editor` depend on `edit-session`.

## API

Module `edit-session`; signatures: [`lionengine-edit-session.txt`](../agent-pack/api/lionengine-edit-session.txt). Recipe: [`game-development-guide.md`](../game-development-guide.md), "Attaching the editor to a running game".

| Type | Role | Example |
|---|---|---|
| `GameSession`, `SessionConfig` | side of the game | `EditSessionExample` |
| `EditorLink`, `LinkListener` | side of the editor, without documents | `EditSessionExample` |
| `SessionHello`, `SessionDocument`, `SessionProtocol`, `SessionWay` | what the game tells, constants, transports | `EditSessionExample` |
| `GameAttachment`, `AttachmentListener` of `editor.session` | a `Workspace` attached to a game | `GameAttachmentExample` |
| `LiveEditor.postRemote`, `LiveListener` of `edit-live` | groups of the session and their answers | `LiveListenerExample` |
| `StreamTransport` of `network` | datagrams over TCP | `StreamTransportExample` |

## Lifecycle and threads

- `GameSession` runs on the runtime thread, `EditorLink` and `GameAttachment` on the thread that owns the workspace; everything happens in their `update()`. No thread is started and nothing blocks.
- The session owns the transports it is given and closes them at `stop()`; `close()` stops it and is idempotent. The `LiveEditor` and its documents stay the game's.
- `EditorLink` closes its client when it is refused or the session ends, so a mistyped code keeps no socket; it can connect again.
- Nothing is allocated per step while nothing is sent, beyond what `network` does.
- `edit-session` depends on `edit-live`, `edit`, `network`, `core` and `resources`: no frontend type, no reflection.

## Platforms

`edit-session` is shared code, and its sockets are `java.nio.channels` calls that Android has. The Android code that opens the session is in `android/showcase`. `editor` and `editor-swing` are desktop only.

## Editor impact

This is the editor. It adds no parameter and no format of a data file.

## Tests

- `GameSessionTest`, `SessionStartTest`, `SessionAnswersTest`, `EditorLinkTransportTest`, `SessionProtocolTest`: pairing, hello, groups both ways, refusals, parts, versions, over `LoopbackNetwork`; `SessionSocketTest`: UDP and TCP on `127.0.0.1`.
- `GameAttachmentTest` of `editor`; `GameControlsTest` of `editor-swing`, headless; `GameWindowTest`, tagged `platform`.
- `StreamContractTest` and `StreamTransportTest` of `network`; `LiveListenerTest` of `edit-live`.
- `AttachTest` of `showcase` and `FoxHopAttachTest` of `showcase-editor`: Fox Hop attached, and no session outside a development build.
- `AttachDeviceTest` of `android/showcase`, with `-Pshowcase.develop=true`, on an emulator or a device: over UDP, then TCP.
- `PackageCheckTest` of `scripts/test-ci.py`: the packaging check.

## Not done

- Images, sounds and other files that are not documents do not travel: a changed image needs the scene restarted.
- No picture of the game in the window, and no selection shared between the two.
- One editor for one game.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 480
-->
