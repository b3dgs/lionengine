# Edit session

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Attach the desktop editor to a running game in a development build: the game serves a session paired by a code it shows, the editor follows what the game applies, sends its own groups and controls the simulation

- Module: `edit-session`
- Types: `GameSession`, `SessionConfig`, `EditorLink`, `LinkListener`, `SessionHello`, `SessionDocument`, `SessionProtocol`, `SessionWay`
- Example: `EditSessionExample`
- Since: 11.0.0

In a development build only, the game creates `new GameSession(liveEditor, new SessionConfig("ns:game", version, "Game Name"), clock::nanoTime, log)` and `start(List.of(SessionWay.UDP.openGame(SessionWay.LOOPBACK, SessionProtocol.DEFAULT_PORT)))` (on a device also `SessionWay.TCP.openGame(SessionWay.LOOPBACK, 19890)` for `adb forward tcp:19890 tcp:19890`, and UDP on `SessionWay.EVERY_INTERFACE` for Wi-Fi); the session shows `Attach: <code> (port 19890)` in the notice line of the in-game editor and logs it; `update()` once per step on the runtime thread; `stop()` or `close()` before closing the in-game editor. The editor side: `new EditorLink(linkListener, System::nanoTime)`, `connect(SessionWay.UDP, NetAddress.parse("127.0.0.1", 19890), code, "Editor")`, `update()` every few milliseconds; the listener is told `onHello(SessionHello)` (game, formats with a reloader, documents with their base hash, hash and revision, pause and slowdown), `onJournal(Journal)`, `onGroup(JournalGroup)` for each group the game applies, `onApplied(number, key, revision, hash)` or `onRefused(number, key, message)` for each group `send(group)` numbered (an answer is not ordered with the groups), `onState(paused, slowdown)`, `onInvalid(message)` and `onEnded(rejection, reason, text)` (`AUTH_FAILED` and `Wrong pairing code` for a wrong code, `SERVER_FULL` while another editor is attached); `pause()`, `resume()`, `step()`, `setSlowdown(LiveEditor.HALF)` (`features/editor-attachment.md` batch 3, ADR-0402); the game and the editor must be of the same protocol version, 2 since ADR-0468; the editor of a player is refused
