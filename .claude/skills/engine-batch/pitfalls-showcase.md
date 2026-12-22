# Pitfalls: showcase games and menus in a window

Read only for a batch on a showcase game or on a `ui` window test, with
[`lionengine-showcase/AGENTS.md`](../../../lionengine-showcase/AGENTS.md). Part of the engine-batch skill
([`SKILL.md`](SKILL.md)).

- A showcase game (Star Moth, 2026-12-02): run only its tests with `-Dtest='**/<package>/**/*Test'` (the rules tests and those of its `app` sub-package, ADR-0456; a class name alone also
  matches the other games); in a test, read nothing from a trait after its object was removed (the trait is recycled and
  reset), flush pending objects with one step before counting them, and give a tap more frames under a time scale below 1
  (fewer steps per frame). To look at the game, a temporary probe test opens the AWT platform under `xvfb-run -a -s
  "-screen 0 1400x900x24"`, posts key events to the inbox and saves `java.awt.Robot` screen captures; the pointer of
  Xvfb sits in the middle of the window and chooses the menu option under it. A new game also needs its launcher in the
  `desktop` list and its folder in `showcaseAssets` of `android/showcase/build.gradle.kts`.
- A showcase game with engine modules the others do not use (Grim Hollow, 2026-12-05): add them to `gameModules` of
  `android/showcase/build.gradle.kts` too, its sources being compiled there even without an activity. Its `Assets` class
  passes the data abstraction coupling of 7 at once: load the catalog, the style and the panels in a second holder
  through a static factory.
- A showcase game played by touch with virtual buttons and a pointer play (Grim Hollow on Android, 2026-12-05): on
  Android pointer `0` is whichever finger touched first, often the one on a button, so read the aiming finger from every
  pointer (the first one that did not touch down on a button), not from `PointerButton.LEFT`; `InventoryUi` has no hit
  test for the game, so a press that must become a tap, a long press or a carry is decided at the release, the screen
  telling at the touch down (`update` with no press) whether the finger is its own. Run the tests of a game delegated to `test-writer` only once it has finished: both builds
  share the `target` folder of the module.
- A showcase game that builds something from the sheets during play (a `TileMap` of a generated level) passes its headless
  `GameTest` and fails in a real window: the loop of a desktop platform runs on another thread than the one that loaded
  the cache (ADR-0018). Create such objects with the assets and draw over them, and start that path from the game's
  `LaunchTest`. `jacoco.exec` appends: delete `target/jacoco*.exec` after a probe run, before reading the coverage
  (Grim Hollow update, 2026-12-05).
- A window test of a `ui` menu under `xvfb-run` (ui-widgets batch 5, 2026-12-07): the pointer of Xvfb rests in the middle
  of the window and its hover focuses the button under it, so keys sent from there navigate from that button (to Quit,
  stopping the loop); drive such a test by a mouse event sent to the canvas, its position mapped through the scaling of
  the window, and take its capture with `RenderBackend.capture` right after a present.
- A showcase game built by parallel agents (Copper Coast, 2026-12-21): commit a scaffold first (the package, stubs of
  the classes each part calls, placeholder files of the final names and sizes) and give each agent its own files; an
  agent in a worktree starts from `main`, so tell it to fast-forward to the lead's commit, and to commit there, never to
  install. The package rule of a module runs at `verify`, not at `compile`. To look at a place a key sequence cannot
  reach (the third stretch of a road), a scratch launcher outside the repository calls `DesktopLauncher.launch` with the
  game's factory and moves the game from a daemon thread by reflection; start the run with a click on `PLAY`, the
  pointer of Xvfb resting on another row.
- The test rig of a game whose tests play whole runs calls `keepLastFrames(1)` on its `RecordingBackend` (ADR-0396):
  the 32-bit JVM of `architectures (windows-x86)` gives the tests 256 MB, and that job runs only in the full build. To
  meet its heap before the push: `mvn -B -pl lionengine-showcase verify
  -Dshowcase.testLocale="-Duser.language=en -Duser.country=US -Xmx256m"` (the `argLine` property is taken by JaCoCo).
- A showcase game in two packages (ADR-0456, 2026-12-22): its launcher is `<game>/app/<Launcher>.java` in the `desktop`
  list of `android/showcase/build.gradle.kts`, in `scripts/screenshot-game.sh` and in `scripts/package-showcase.sh`; a
  file read with `Class.getResourceAsStream` beside an application class is not found (the files are one folder up:
  use `PackagedResources`); a rules test that needs a level takes it from the rules fixture of the game, never from
  `Assets`; and a member of the rules read only by a rules test stays package-private.
