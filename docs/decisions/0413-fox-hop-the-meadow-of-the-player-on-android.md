# ADR-0413 — Fox Hop: the meadow of the player on Android

- Status: ACCEPTED
- Date: 2026-12-16
- Decision makers: agent for the names and the details below that [`player-editor.md`](../features/player-editor.md) leaves to its batch 5 (decision 8, option A, taken from the accepted ADRs), reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-005`, `REQ-SAVE-005`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

[ADR-0412](0412-fox-hop-the-meadow-of-the-player.md) gives the players of Fox Hop a meadow of their own, played, edited and reset from the menu, in every build. Batch 5 of [`player-editor.md`](../features/player-editor.md) brings it to the Android application and to the guide.

## Decision

1. **The same code**: the Android application runs the meadow of the player of the shared code unchanged: the menu entries, the player editor played by touch (a tap selects and places, a drag moves), the back key closing the editor as its close button does, the patch in the application storage of the save store ([ADR-0192](0192-save-data-batch-3-android-application-storage.md)). No class is added to the application.
2. **The hooks of the device test**: the device test reads the game through the public class `PlayerBuild` of the meadow package (`getEditor`, `count`, `play`, `reset`), as `AttachDeviceTest` reads it through `DevelopmentBuild` ([ADR-0407](0407-fox-hop-attached-to-the-desktop-editor-on-android.md)); the class gives no access a player could use.
3. **The device test**: `PlayerDeviceTest` of `src/androidTest/java` runs in the application built without the property `showcase.develop`: a tap on "Edit my meadow" opens the player editor, taps on the ground, `MORE` and `CRATE` place a light crate, the back key closes the editor and saves the patch, the activity is recreated, and a new game of "Play my meadow" holds one more crate; the meadow is reset before and after. It runs in the existing step `:showcase:connectedDebugAndroidTest` of the `android` job.
4. **The guide**: the recipe "Letting players change a game" of [`game-development-guide.md`](../game-development-guide.md) names the scope, the patches, the player profile of the in-game editor and the example of each.

## Options considered

- **A test of the development build only.** Rejected: the player editor is a feature of the release build, which is the one a player installs.
- **Reading the crate in the save store from the test.** Rejected: the test checks what the player sees, the level the game builds from the patch.

## Consequences

- **Positive consequences:** the player editor is checked on a device in the build a player installs, its patch surviving a recreated activity.
- **Costs / constraints:** `PlayerBuild` is a public class of the showcase for tests; the device test changes the storage of the application and resets it when it ends.
- **Impact on modules and APIs:** `showcase` (`PlayerBuild`), `android/showcase` (`PlayerDeviceTest`, `ShowcaseActivityTest.touch` package-private); no engine API changes.
- **Impact on tests and documentation (including Android/DEX compatibility):** `PlayerMeadowTest.testTouch` (the same gestures headless); the Android verification job row of [`android-compatibility.md`](../android-compatibility.md).

## Validation

Batch 5 of [`player-editor.md`](../features/player-editor.md), with the device test run on the API 26 emulator.
