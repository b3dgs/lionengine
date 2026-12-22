# ADR-0456 — Showcase games in two packages: the rules and the application

- Status: ACCEPTED
- Date: 2026-12-22
- Decision makers: owner (answer "split the packages" of 2026-12-22 to `OQ-279`, option A, after the batch that added Copper Coast had merged) and agent (the details below), reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-DOC-001`; `REQ-TECH-006` (the package rule); `REQ-AGENT-002`
- Open questions resolved: `OQ-279`
- Supersedes / superseded by: supersedes decision 7 of [ADR-0454](0454-one-menu-scene-and-one-option-type-for-the-showcase-games.md) ("each game stays one package"); its other decisions stand. Applies [ADR-0037](0037-package-tree-per-module-callbacks-and-canonical-names.md) (the package rule) and [ADR-0112](0112-pearl-puff-and-the-shared-showcase-package.md) (what the games share lives in the root package)

## Context

Each game of `lionengine-showcase` was one flat package: 109 classes for Bog and Bone, 55 for Grim Hollow, 52 for Fox Hop. A reader could not tell the rules of a game from what draws and plays them, and nothing kept a rule from reading a picture. `OQ-279` gave the one layout the package rule allows (a package uses itself and its ancestors only, so the class that wires a game sits in the deepest package) and what it costs outside the showcase; the owner chose it.

## Decision

1. **Two packages per game.** `com.b3dgs.lionengine.showcase.<game>` holds the **rules**: the simulation and its data, played without a window, a sound or an input device (the world and its objects, their traits and systems, the level data and its generation, the computer players, the messages of a network match, the values the rules read). `com.b3dgs.lionengine.showcase.<game>.app` holds the **application**: `Game` and the launcher, the scenes and the menu, the views, the images, the particles and the effects that are only drawn, the heads-up display, the sounds, the input, the settings file where the rules do not read it, the sessions and the screens of a network match, the editing of a level. Applied to Neon Rally, Pearl Puff, Fox Hop, Star Moth, Grim Hollow, Bog and Bone and Copper Coast. Moonlit Colonnade, a demo without rules, stays one package.
2. **One direction, checked by the build.** The application uses the rules; a class of the rules package that names a class of `app` fails the package rule of the build (`radial-encapsulation-maven-plugin`), main and test. A game adds no other sub-package: packages by feature would be siblings, which the rule does not let use each other.
3. **Visibility.** A type or a member of the rules is `public` when the application reads it, and only then; it keeps its Javadoc, and a public type takes `@since`. No field becomes public but a constant: a value read from the other package gets an accessor.
4. **Tests.** The tests of a rules class stay in the rules package and take what they need from a fixture of that package, built on the rules, the engine and `test-support`, never on an application class; the tests of the application are in `app` and may use that fixture. A test of both is split.
5. **The files of a game stay in the folder of its package** (`com/b3dgs/lionengine/showcase/<game>`), where the Android build, the editor launchers and the packaging scripts find them. `PackagedResources.folder(Class)` gives that folder for a class of either package (a class of `app` finds it one level up); `PackagedResources.create`, `GameIcon.load` and the editor's `GameRegistration.register` use it, so they take `Game` or the launcher as before.
6. **Entry points.** `Game` and the launcher of a game are `com.b3dgs.lionengine.showcase.<game>.app.Game` and `.app.<Launcher>`. What names them is changed with them: the activities, the list of desktop sources and the device tests of `android/showcase`; the launchers and the tests of `lionengine-showcase-editor`; `scripts/screenshot-game.sh`, `scripts/package-showcase.sh` (which takes the folder of the files from the package of the launcher without its `app`) and `scripts/mac-run.sh`; `scripts/ci_tests.py`, which tells the tests every plan keeps (`LaunchTest`, `StringsTest`, the `GameTest` of Star Moth) by their file name under the game, whatever their folder, with `scripts/test-ci.py`; `README.md` and the documents.
7. **A new game is written this way** from its first class ([`lionengine-showcase/AGENTS.md`](../../lionengine-showcase/AGENTS.md)).

## Options considered

- **Taken**: option A of `OQ-279`, the seven games in one batch, after Copper Coast had merged.
- Option B, one package per game with a reading order in `package-info.java`: nothing checks it, and the rules had started to read the drawing (cut by ADR-0454).
- Option C, the three large games only: two shapes of game to learn.
- Decision 5: moving the files under `app` (the paths of the Android assets, of the editor and of every level file would change), or passing a rules class wherever a class locates the files (some twenty call sites naming a class for no reason a reader can see).
- Decision 4: every test that needs a level in `app` (the tests of the rules would sit beside the application, and every member they read would be public: for Grim Hollow 411 public declarations instead of the 175 the application needs).

## Consequences

- Positive: a reader starts with the rules of a game, a few dozen classes at most, then reads how they are shown; the build refuses a rule that reads the application; the rules tests need no image the rules do not load.
- Costs: about half of the classes of a game are public with the members the application reads; `Game` and the launchers have a new name, changed in every place of decision 6; one more folder per game.
- Modules and APIs: `showcase`, `showcase-editor`, `android/showcase`, scripts; `PackagedResources.folder(Class)` and the constant `APPLICATION` added to the root package. No engine API. Android/DEX: nothing new.
- Tests and documentation: the tests moved with their classes, the fixtures of decision 4; `GameIconTest`, `ShowcaseStringsTest` and the editor tests over the new names; `scripts/test-ci.py`; [`../architecture/interfaces.md`](../architecture/interfaces.md), [`../architecture/modules.md`](../architecture/modules.md), the showcase notes of the skills.

## Validation

ACCEPTED on 2026-12-22: the owner's answer to `OQ-279` in the session ("split the packages"); the details under the delegation of the request, reviewed in the pull request. Checked by the package rule of the build on `lionengine-showcase`, the tests of the module and of `lionengine-showcase-editor`, the Android build of `android/showcase` and `python3 -I scripts/test-ci.py`.
