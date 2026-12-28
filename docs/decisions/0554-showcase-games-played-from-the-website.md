# ADR-0554 — The showcase games played from the website

- Status: ACCEPTED
- Date: 2026-12-28
- Decision makers: owner (request of 2026-12-28 to launch each showcase game in a browser from the website and the README) and agent (the shape)
- Related requirements: `REQ-DOC-001`, `REQ-PLATFORM-009`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0350](0350-tutorial-website.md) (decision 3, the build of the website) and [ADR-0545](0545-web-front-end-with-teavm.md) (decision 2, the replaced classes)

## Context

The engine runs in a web page, and the showcase games had no web application. Their code is already shared with Android. Bog and Bone plays over UDP, which a page does not have, and TeaVM refuses to compile a game that names a class it lacks, even one that is never reached. The website is built apart from the engine, with Node.js only.

## Decision

1. **One application, `web/showcase`, runs the eight games**, from the sources of `lionengine-showcase` copied at build time without their desktop classes, as `android/showcase` does. The address names the game (`?arg=fox-hop`); only its files are loaded.
2. **The website gives this page under `play/`.** `website.yml` compiles it in a job of its own and copies it into the built site. It runs on `main` when the website, `web/` or the showcase changes, not at each change of the engine: a change of the engine alone reaches the games with the next of them. The page `05-play` and the README link each game.
3. **`classlib-web` gives the classes the module `network` names**: the addresses, `Mac` for HmacSHA256, and a `DatagramChannel` whose opening always fails, as a machine without a network does. A game that links the module compiles, and `UdpTransport` throws its usual `NetworkException`.
4. **Bog and Bone leaves its network play out of its menu in a page**: the application says so to the game.
5. **`WebLauncher` sets the default locale to the language of the browser**, so that a game finds the language of the player where it finds it on the other platforms.

## Options considered

- **One build for each game.** Rejected: eight compilations for smaller downloads, while the code compresses to about 2 megabytes for all the games, and the browser keeps it from one game to the next.
- **The games committed in the repository.** Rejected: about 24 megabytes of build output at each change.
- **A job at each change of the engine.** Rejected: a deployment of the website at almost every merge.
- **The network code of Bog and Bone left out of the web sources.** Rejected: a second version of the game to keep.

## Consequences

- Positive consequences: anyone tries the engine without installing anything, and a game that links the network module runs in a page.
- Costs / constraints: the workflow of the website installs the engine modules and compiles the games, some minutes more, for every change of the website too; the site grows by about 24 megabytes.
- Impact on modules and APIs: none on the engine modules; `launcher-web` sets the locale.
- Impact on tests and documentation: the smoke test of the website starts every game it links; [`web-frontend.md`](../features/web-frontend.md), the README and the website.

## Validation

The eight games start and play in Chromium, in WebAssembly and in JavaScript.
