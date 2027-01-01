# ADR-0634 — One launcher for the showcase games

- Status: ACCEPTED
- Date: 2027-01-01
- Decision makers: owner (request of 2027-01-01 for a launcher that shows a picture, the title and a short description of each showcase game, easy to extend) and agent (the shape)
- Related requirements: `REQ-DOC-001`, `REQ-PLATFORM-009`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0310](0310-manual-workflows-that-package-a-showcase-game-for-desktop-and-android.md) (one more package) and [ADR-0554](0554-showcase-games-played-from-the-website.md) (decision 1, the address without a game)

## Context

Each showcase game has its own program and its own address in the web page. Somebody who wants to look around has to know the name of a class, or to go back to the website between two games. Nothing in the code lists the games.

## Decision

1. **The launcher is a showcase program of its own**, `com.b3dgs.lionengine.showcase.launcher`, written with the engine as the games are: the picture of the chosen game fills the frame, with its title, its description and a play button, over a strip of all the games. It is played with the keys, the mouse, a finger or a gamepad, in the six languages, and keeps the last game chosen.
2. **`CatalogGame` is the one list of the games**: a constant gives the title and the folder of a game, from which come its identifier, its picture and the key of its description. The launcher, the web page and the tests read it.
3. **The start of a game is a `switch` over that list, one for each front-end** (`DesktopGames`, `WebGames`): a game added to the list without its line does not compile. A test compares the list with the folders of the games, and checks the picture and the description of each.
4. **On the desktop, `ShowcaseLauncher` closes its window, runs the program of the game in the window of that game, then opens the launcher again.** The games do not know the launcher.
5. **In a web page, the address without a game opens the launcher**, and a choice goes to the address of the game, which the links of the website and the README already use. Moonlit Colonnade, which the page does not hold, is not offered there.
6. **`package-showcase.sh showcase` packages the launcher with every game.**
7. **Android keeps one icon for each game**: the home screen already chooses.

## Options considered

- **The games run as scenes of the launcher, in one window.** Rejected: each game chooses its resolution, its platform options, its settings file and its sound, and would have to give them back.
- **A page of Swing or HTML.** Rejected: two launchers to write, and none that shows the engine.
- **The games found by scanning the classes or a file.** Rejected: TeaVM and Android have no such scan, and a mistake would show at run time only.

## Consequences

- Positive consequences: one command shows the whole showcase, and a new game joins it with a constant, a picture, six descriptions and one line for each front-end.
- Costs / constraints: the pictures of the README are copied into the resources of the launcher; the window closes and opens between the launcher and a game.
- Impact on modules and APIs: none on the engine modules. `launcher.app.DesktopGames` names the games and is left out of the package rule, as the applications of the games are.
- Impact on tests and documentation: the tests of the showcase package `launcher`; the README, [`engine-features.md`](../engine-features.md), [`web-frontend.md`](../features/web-frontend.md), the website and the showcase notes.

## Validation

The launcher is used in an OpenGL and an AWT window, and in Chromium in WebAssembly and in JavaScript: a game starts from it, and it comes back once the game is left.
