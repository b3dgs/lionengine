# Edit session

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Attach the desktop editor to a running game in a development build: the game serves a session paired by a code it shows, the editor follows what the game applies, sends its own groups and controls the simulation

- Module: `edit-session`
- Types: `GameSession`, `SessionConfig`, `EditorLink`, `LinkListener`, `SessionHello`, `SessionDocument`, `SessionProtocol`, `SessionWay`
- Example: `EditSessionExample`
- Since: 11.0.0

In a development build only: `new GameSession(liveEditor, new SessionConfig("ns:game", version, "Game Name"), clock::nanoTime, log)` and `start(List.of(SessionWay.UDP.openGame(SessionWay.LOOPBACK, SessionProtocol.DEFAULT_PORT)))`; on a device `SessionWay.TCP.openGame(SessionWay.LOOPBACK, 19890)` for `adb forward tcp:19890 tcp:19890`, or UDP on `SessionWay.EVERY_INTERFACE` for Wi-Fi. The session shows its pairing code in the in-game editor and in the log; `update()` once per step, `stop()` or `close()` before closing the in-game editor. The window of the desktop editor attaches from its menu `Game`. A tool of your own uses `new EditorLink(linkListener, System::nanoTime)`: `connect(SessionWay.UDP, NetAddress.parse("127.0.0.1", 19890), code, "Editor")`, `update()` every few milliseconds, `send(group)`, `pause()`, `step()`. The editor of a player is refused. More: `features/editor-attachment.md`
