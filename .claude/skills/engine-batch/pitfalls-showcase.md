# Pitfalls: showcase games and menus in a window

Read only for a batch on a showcase game or on a `ui` window test, with
[`lionengine-showcase/AGENTS.md`](../../../lionengine-showcase/AGENTS.md). Part of the engine-batch skill
([`SKILL.md`](SKILL.md)).

- Tests of one showcase game: run only its tests with `-Dtest='**/<package>/**/*Test'` (the rules tests and those of its `app` sub-package, ADR-0456; a class name alone also
  matches the other games); in a test, read nothing from a trait after its object was removed (the trait is recycled and
  reset), flush pending objects with one step before counting them, and give a tap more frames under a time scale below 1
  (fewer steps per frame). To look at the game, a temporary probe test opens the AWT platform under `xvfb-run -a -s
  "-screen 0 1400x900x24"`, posts key events to the inbox and saves `java.awt.Robot` screen captures; the pointer of
  Xvfb sits in the middle of the window and chooses the menu option under it. A new game also needs its launcher in the
  `desktop` list and its folder in `showcaseAssets` of `android/showcase/build.gradle.kts`.
- A showcase game with engine modules the others do not use: add them to `gameModules` of
  `android/showcase/build.gradle.kts` too, its sources being compiled there even without an activity. Its `Assets` class
  passes the data abstraction coupling of 7 at once: load the catalog, the style and the panels in a second holder
  through a static factory.
- A showcase game played by touch with virtual buttons and a pointer play: on
  Android pointer `0` is whichever finger touched first, often the one on a button, so read the aiming finger from every
  pointer (the first one that did not touch down on a button), not from `PointerButton.LEFT`; `InventoryUi` has no hit
  test for the game, so a press that must become a tap, a long press or a carry is decided at the release, the screen
  telling at the touch down (`update` with no press) whether the finger is its own. Run the tests of a game delegated to `test-writer` only once it has finished: both builds
  share the `target` folder of the module.
- A showcase game that builds something from the sheets during play (a `TileMap` of a generated level) passes its headless
  `GameTest` and fails in a real window: the loop of a desktop platform runs on another thread than the one that loaded
  the cache (ADR-0018). Create such objects with the assets and draw over them, and start that path from the game's
  `LaunchTest`. `jacoco.exec` appends: delete `target/jacoco*.exec` after a probe run, before reading the coverage.
- A window test of a `ui` menu under `xvfb-run`: the pointer of Xvfb rests in the middle
  of the window and its hover focuses the button under it, so keys sent from there navigate from that button (to Quit,
  stopping the loop); drive such a test by a mouse event sent to the canvas, its position mapped through the scaling of
  the window, and take its capture with `RenderBackend.capture` right after a present.
- A showcase game built by parallel agents: commit a scaffold first (the package, stubs of
  the classes each part calls, placeholder files of the final names and sizes) and give each agent its own files; an
  agent in a worktree starts from `main`, so tell it to fast-forward to the lead's commit, and to commit there, never to
  install. The package rule of a module runs in the phase `process-classes`: `mvn compile` does not check it, `test` and
  `verify` do. To look at a place a key sequence cannot
  reach (the third stretch of a road), a scratch launcher outside the repository calls `DesktopLauncher.launch` with the
  game's factory and moves the game from a daemon thread by reflection; start the run with a click on `PLAY`, the
  pointer of Xvfb resting on another row.
- The test rig of a game whose tests play whole runs calls `keepLastFrames(1)` on its `RecordingBackend` (ADR-0396):
  the 32-bit JVM of `architectures (windows-x86)` gives the tests 256 MB, and that job runs only in the full build. To
  meet its heap before the push: `mvn -B -pl lionengine-showcase verify
  -Dshowcase.testLocale="-Duser.language=en -Duser.country=US -Xmx256m"` (the `argLine` property is taken by JaCoCo).
- A showcase game in two packages (ADR-0456): its launcher is `<game>/app/<Launcher>.java` in the `desktop`
  list of `android/showcase/build.gradle.kts`, in `scripts/screenshot-game.sh` and in `scripts/package-showcase.sh`; a
  file read with `Class.getResourceAsStream` beside an application class is not found (the files are one folder up:
  use `PackagedResources`); a rules test that needs a level takes it from the rules fixture of the game, never from
  `Assets`; and a member of the rules read only by a rules test stays package-private.
- A new game joins the launcher of the showcase (ADR-0634) by: a constant of `launcher.CatalogGame`, in the order of the
  strip, with its `GameKind` (a new kind needs `kind.<constant>` in the six files of `launcher/strings`) and the colors of its
  title, one for each word, those of its menu; its picture `covers/<identifier>.png`, 640 by 360, the one of `docs/images/showcase-<identifier>.png`, with its
  entry in `provenance.json`; its description `game.<identifier>` in the six files of `launcher/strings`, four lines
  at most; its line in `launcher.app.DesktopGames` and in `WebGames` of `web/showcase`; its card in `website/src/05-play/index.md` and
  its French page, with `GAMES_COUNT` of `website/tests/smoke.mjs` (only the publication of the website runs that test). The two `switch` do not compile without
  it; `CatalogGameTest` and the `GameTest` of the launcher check the rest. The launcher is laid out in 640 by 360 and drawn
  in as many pixels as the surface holds whole times (`FrameScale`): divide the pointer by that scale.
- A game whose application is split by subject (`fell.app.<subject>`, ADR-0504): the classes of `<game>.app` are left
  out of the package rule by an `exclude` of `lionengine-showcase/pom.xml` (a regular expression on class names, one
  line per game), and a main class of a subject package that names another one fails in `process-classes` (the rule does not read
  the test classes: keep it there by hand). Commit first
  the public class of each subject with its signatures as a stub: the scenes and the subjects are then written at the
  same time.
- A part of a game that asks its `SheetGroup` or its `ImageCache` for something while the loop runs passes every
  headless test driven by the thread that created the game, and stops the game in a window: keep the sheets when they
  are loaded, and give the game a headless test whose loop runs on a thread of its own, from the menu to a match
  (`GameTest.testRuntimeThread` of Crimson Fell).
- A light that changes over a whole scene (an hour, a weather, a lightning): on the AWT renderer a tint on many large
  pictures costs several times more than the same pictures drawn with a line palette that already holds the light. Give
  the layers and the sprites the `LinePalette` of one theme view, set the light on that view (`ThemeView.setLight`),
  and keep the tints for the few pictures without a palette.
- A `LaunchTest` watches the game from a thread of its own while the loop thread runs it. What the loop thread builds
  when it first draws (the label of `GamepadSeats`, a cached text) can be read half made from the watcher: a single
  read fails a few times in a thousand, on a loaded runner. Wait for the value with `await`, as for the active scene,
  and take from the launcher what it already gave (the number of slots) rather than from the game.
- A new technical demo (`demos`, ADR-0642) is: a class of the package of its family that implements `Demo` and takes a
  `DemoKit`, which owns what it creates (`kit.own` for each thing to close: a theme cycle does not close its themes); a
  constant of `DemoEntry`; its name, its explanation (three lines), its two actions and its figures in the six files of
  `demos/strings`; its pictures in `generate-demos-assets.py`. The list is tested as a whole: `GameTest` (textures left
  behind), `AllocationTest` (a method reference, a `Viewport`, a text or a
  `Math.sin` in a step fails it: `demos.Turn` has the sine), `TextsTest` (texts that
  do not fit). Count its data files in `ShowcaseRoundTripTest`.
