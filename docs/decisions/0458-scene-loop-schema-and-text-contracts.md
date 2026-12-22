# ADR-0458 — Scene, loop, schema and text contracts of `core` and `runtime`

- Status: ACCEPTED
- Date: 2026-12-22
- Decision makers: owner (the review request of 2026-12-22, which leaves each change to this run: a full review of the engine with the refactors worth their cost, breaking changes allowed before the release) and agent (every decision below), reviewed in the pull request
- Related requirements: changed: `REQ-SCENE-001`, `REQ-SCENE-002`, `REQ-SCENE-004`, `REQ-SCENE-005`, `REQ-SCENE-006`, `REQ-SCENE-007`, `REQ-LOOP-009`, `REQ-RT-004`, `REQ-L10N-001`; kept: `REQ-SCENE-003`, `REQ-SCENE-008`, `REQ-LOOP-011`, `REQ-DEF-003`, `REQ-SAVE-001`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0021](0021-scene-world-viewport-and-object-model.md) decision 1 (`dispose` in the lifecycle of a scene), [ADR-0052](0052-background-frame-rate-and-disposal-after-a-failed-scene-call.md) decision 2 (disposal after a failed call), [ADR-0059](0059-overlay-stack-one-change-per-frame-switch-replaces-stack.md) decisions 2, 4, 6 and 7 (exit, then dispose; `isSwitchPending`), [ADR-0036](0036-scene-flow-ids-triggers-conditions-transitions.md) decisions 2, 5, 6, 8 and 9 (reuse of a scene, the kind as an argument, an unknown trigger, the disposal, the wrong shapes), [ADR-0037](0037-package-tree-per-module-callbacks-and-canonical-names.md) section 4 (`TransitionKind` as a public name) and [ADR-0200](0200-localization-string-tables-and-plural-rules.md) decision 5 (`findMissing`)

## Context

The review of 2026-12-22 found contracts of `core` and `runtime` that were hard to use as documented:

- `Scene.exit()` and `Scene.dispose()` were always called one after the other, but after a failed `enter()`, when `dispose()` alone was called; the Javadoc told a scene to release in `exit()`, so it leaked after that failure, and `dispose()` was empty in nearly every scene (FOUND-3).
- `SceneFlow` was a second scene manager beside `SceneManager`, could not be given to `GameWiring`, took a `null` target for two of its four kinds, and ignored a misspelled trigger (FOUND-6, FOUND-14).
- An `Error` thrown by an asynchronous load left its handle pending for ever (FOUND-2).
- A game dropped the lag of a load with `pause()` then `resume()`, and changed the update rate by repeating every default of `LoopConfig` (USE-16, FOUND-4).
- Smaller traps: a boolean argument of `Timer.start` (FOUND-15), `getChoices()` returning `null` (FOUND-16), two ways to declare an optional parameter (FOUND-18), the rule of a registry id written six times (FOUND-17), no way to write a `JsonValue` back (FOUND-9), the check of the placeholders of a translation written by each game (FOUND-12).

## Decision

### Scenes

1. **`exit()` is the only end of a scene.** `Scene.dispose()` is removed. `SceneManager` calls `exit()` exactly once for each call of `enter()`, also when that `enter()` threw: at once, the scene not being added to the stack, and an exception of that `exit()` added to the first one as suppressed. `exit()` therefore accepts what `enter()` did not acquire.
2. **A scene may come back.** An instance that left the stack may be given to the manager again; `enter()` starts a new life of it. An instance in the stack is still refused.
3. **One name per question.** `SceneManager.isChangePending()` alone tells a pending change (`isSwitchPending()` removed); `getActive() != null` tells a scene is active (`hasActive()` removed).

### Scene flow

4. **A flow drives the manager of the game.** `SceneFlow.start(context, SceneManager, LoopControl)` takes the manager that the game gives to its loop; the flow is no update nor render callback, and its `clear()` is that of the manager. It refuses to start while a change is pending in the manager (`IllegalStateException`). A scene that the game gives to the manager itself has no id: while it is on top, only the transitions of any scene apply, and the listener gets a `null` source.
5. **One method per kind.** `SceneFlowBuilder.switchTo(from, trigger, to)`, `push(from, trigger, to)`, `pop(from, trigger)` and `exit(from, trigger)` replace `transition(...)`, each with an overload whose last argument is the condition. A target can no longer be missing or in excess, and `TransitionKind` is package-private.
6. **An unknown trigger is an error.** `trigger(name)` throws `IllegalArgumentException` for a name that no transition of the flow declares. A declared trigger that selects nothing in the current scene still returns `false`.

### Loop, loading and time

7. **`LoopControl.dropLag()`** drops once the real time elapsed since the last measure of the clock: the next measure gives `0`, neither a step nor a dropped lag, the accumulated part of a step is kept and the pause state does not change. Any thread may ask. Asked by an inbox event it acts in the same iteration, by an update or a render in the next one. The method is abstract: every loop implementation has it, and `LoopDriverContract` checks it.
8. **`LoopConfig.withUpdateRate(int)`** gives the configuration with another update rate, the other values kept and checked against the new step: below 4 Hz the default lag cap is shorter than one step, so the rate is refused.
9. **A load that throws anything fails.** The work of an asynchronous load that throws an `Error` or another `Throwable` gives `AsyncState.FAILED`; the failure of the handle is then an `IllegalStateException` whose cause it is. A `RuntimeException` is kept as it is.
10. **`Timer.start(seconds)` and `Timer.startRepeating(periodSeconds)`** replace the boolean argument.

### Definition files and ids

11. **`RegistryIds`** (`core`) holds the form of an id, `isValid(String)`, and of a name, `isValidName(String)`, used by `core`, `runtime` and `multiplayer`; both answer `false` for `null`.
12. **One way to declare an optional parameter.** `ParameterBuilder.defaultValue(null)` is an `IllegalArgumentException` for every type; a parameter without default value is declared by `optional()`. `Parameter.getChoices()` is never `null`.
13. **Colors are ASCII.** A color of a definition file takes the hexadecimal digits `0-9`, `a-f`, `A-F` only.
14. **`JsonWriter.value(JsonValue)`** writes a parsed value back, its members and items included. A value refused part way writes nothing.

### Texts, logs and random draws

15. **`StringTable.findProblems(StringTable)`** replaces `findMissing`: the lines of what a translation has wrong against this table, `key: missing`, a text where a plural entry is expected or the reverse, and the placeholders that differ. The placeholders of the forms of a plural entry count together, `{n}` included.
16. **`RandomSource.nextInt(min, max)` and `nextDouble(min, max)`** draw in a range. Both bounds of the `int` range are included, unlike the JDK, since a game names the extremes it wants; the whole `int` range is allowed.
17. **`Log.log(LogLevel, String, CharSequence)`** logs a text argument without a formatting by the caller.
18. **Unused members leave the public API**: `JsonReader.getMaxDepth()` and `getMaxStringLength()`.

## Options considered

- **Keep `dispose()`, correct its Javadoc and give it an empty default body.** Rejected: two calls that are always consecutive are one, and the choice between them is what every scene got wrong.
- **After a failed `enter()`, call nothing.** Rejected: ADR-0052 exists to release what was acquired before the failure.
- **Refuse an instance that was already entered.** Rejected: the showcase games give the same menu and match scenes at each change, and `enter()` starts them well.
- **Remove `SceneFlow`.** Rejected: it is `REQ-SCENE-004` to `REQ-SCENE-008`; as a layer over the manager it costs little and works with every way to run a loop.
- **An unknown trigger returning `false`, with a log line.** Rejected: the name is a constant of the game, so a misspelling is a programming error, found at the first call.
- **`dropLag()` as a default method doing `pause()` then `resume()`.** Rejected: it would also end a pause of the platform in the background.

## Consequences

- **Positive consequences:** a scene releases in one place, whatever failed; a flow works with `GameWiring.getScenes()`; mistakes of a game are found at the build of the flow, at compile time or at the first call.
- **Costs / constraints:** breaking changes of `Scene`, `SceneManager`, `SceneFlow`, `SceneFlowBuilder`, `LoopControl`, `Timer`, `StringTable` and `ParameterBuilder`. A scene checks for `null` in `exit()` what a failed `enter()` may not have created. A literal `null` is ambiguous in `JsonWriter.value` and in `Log.log`. `GameWiring.start(Scene)` needs a first scene: a game with a flow starts the flow, then `platform.start(wiring.getLoop(), wiring.getInbox())`, as `GameWiringTest.testSceneFlow` does.
- **Impact on modules and APIs:** `core`, `runtime` and their test JARs (`ManualLoopDriver.dropLag()` and `getLagDropCount()`); every scene of `composition`, `examples` and `showcase`.
- **Impact on tests and documentation (including Android/DEX compatibility):** `AsyncLoadingTest.testWorkError`, `SchemaTest.testChoicesOfEveryType`, `ConfigurationTest.testLongListOfObjects`, `ParameterTest.testColorRefused`, `RegistryIdsTest`, `SceneManagerTest`, `SceneFlowTest`, `SceneFlowOverlayTest`, `SceneOverlayTest`, `GameLoopTest`, `LoopConfigTest`, `GameWiringTest`; the device test `RuntimeTest` follows the contract. No new JDK API on Android.

## Validation

Decided under the review request of the owner of 2026-12-22, accepted by the owner the same day (his answer in the session to the list of the decision records of the review: "mark all ACCEPTED") and reviewed in its pull request. Left to the owner: whether `GameWiring` deserves a `start()` without a scene for a game that uses a flow.
