# ADR-0545 — The web front-end, with TeaVM

- Status: ACCEPTED
- Date: 2026-12-28
- Decision makers: owner (request of 2026-12-28 to add the web platform the gap analysis reports as missing, and the choice of TeaVM with both outputs) and agent (the shape of the modules)
- Related requirements: new: `REQ-PLATFORM-009`; kept: `REQ-FE-001`, `REQ-CORE-005`, `REQ-TECH-006`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0037](0037-package-tree-per-module-callbacks-and-canonical-names.md) (one more Gradle build beside Maven) and [ADR-0487](0487-a-game-launched-on-each-front-end-from-one-set-of-options.md) (one more launcher)

## Context

A game of the engine runs on the desktop and on Android, and not in a web page. A browser runs JavaScript and WebAssembly, in one thread that must never wait, and gives files through the network only. The shared modules name no platform type, their renderer draws with OpenGL ES 2.0 through a binding the platform gives, which WebGL 1 matches function by function, and their mixer writes to an output the backend gives: a web front-end is a set of adapters, as the Android one is.

## Decision

1. **TeaVM compiles a game for a browser**, version 0.17.1, ahead of time, from its classes. Each application gets both outputs: WebAssembly with the garbage collection of the browser, and JavaScript, which the page takes where the first one does not run.
2. **The engine stays at Java 21**, and no shared class changes for the browser. TeaVM fails the build on a class or a method its Java library lacks. What the engine calls and this library lacks, or does otherwise, is in `classlib-web`, a module of replacements its compiler takes through its extension point: `StringJoiner`, `ReentrantLock` with its condition, `LockSupport`, `FutureTask`, `Inflater`, and `MessageDigest` for SHA-256.
3. **The front-end is a Gradle build of its own, `web/`**: `classlib-web`, `platform-web`, `input-web`, `audio-web`, `graphics-web`, `resources-web` and `launcher-web`.
4. **The renderer is `render-opengl` on WebGL 1**, with its shaders in GLSL ES 1.00.
5. **The loop runs in a Java thread** that waits for each frame of the browser: TeaVM turns this wait into a suspension, so that the code of a launch reads as on the desktop and may load a file. A callback of the browser never waits: what may wait there starts a thread.
6. **The files are listed by an index and loaded before the game**: the build writes in each folder the list of its files, so that an absent file is known without a request.
7. **The saves are in the local storage of the browser**, which a write reaches before it returns: a page can close at any time after it is hidden. `SaveStore.createOff(readLimit)` is public, since only the front-end knows that a browser refuses this storage.
8. **The proof is a page that checks itself in a browser** and sends its result to the script that opened it. It runs in the `android` job, in both outputs, and blocks a pull request.

## Options considered

- **CheerpJ, a JVM in the browser.** Rejected: a commercial license, a download of tens of megabytes, and slow for a game loop.
- **GraalVM native image to WebAssembly.** Rejected: experimental, without threads nor bindings of the browser.
- **GWT or J2CL.** Rejected: they compile sources, for a smaller part of the Java library.
- **JavaScript alone.** Rejected: WebAssembly takes a third of its processor time for the same game. **WebAssembly alone**: rejected, the browsers without its garbage collection would be left out, for one more file.
- **IndexedDB for the saves.** Not now: more space than the 5 megabytes of the local storage, but a write ends later than its call.
- **The mixer in a worklet.** Not now: the sound would survive a long pause of the page, but the mixer would need a second instance of the program with a shared memory, and a server that allows it.

## Consequences

- Positive consequences: the same game code and files run in a browser, without an installation, from any static server.
- Costs / constraints: a page has one thread: a worker task shares it with the game, and a long one delays a frame. The JavaScript output does not check the null references, the bounds of the arrays and the casts. A new version of TeaVM may add one of the replaced classes: its replacement is then removed.
- Impact on modules and APIs: seven modules; one public method in a shared one, `SaveStore.createOff`.
- Impact on tests and documentation (including Android/DEX compatibility): [`../features/web-frontend.md`](../features/web-frontend.md), [`../dependencies.md`](../dependencies.md), `docs/architecture/`; nothing changes for Android.

## Validation

The verification page passes in Chromium in both outputs, and the examples draw and sound there. The owner chose the compiler and the two outputs on 2026-12-28.
