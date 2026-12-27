# Review report: LionEngine v11 (2026-12-27)

Review of the engine since the one of 2026-12-22, and of the two games built on it, asked by the owner on 2026-12-27: "Perform a extensive full review of the lionengine v11, and two games using it (lionheart-remake, swell-window). Check for general inconsistencies, potential bugs, recommended improvements, and keep them all aligned. Check also build CI to make them all same, performance wise and economical. Update also all skills as necessary to increase agent performance.", then "Check also for code duplication and maximize sharing (lionheart effect, rain...)". Written by a cloud session working unattended, which split the reading and the changes between subagents. The two reviews before are in [`REVIEW_REPORT.md`](REVIEW_REPORT.md) and [`REVIEW_REPORT_2026-12-22.md`](REVIEW_REPORT_2026-12-22.md).

Severity: **High** a defect or a repetition that hurts every game; **Medium** a real cost in use; **Low** polish; a dash where the reviewer gave none. State: **Fixed**, with its decision record or the letter of its commit (section 3); **Open question**, a section of [`docs/open-questions.md`](docs/open-questions.md); **Not done**, with its reason in section 5; **Noted**, nothing to change in the repository. A finding has the name of its reviewer and its number there.

## 1. Summary

- **Defects.** Those found in the engine, in Crimson Fell and in the scripts are corrected, but for three left as questions because their correction changes a contract or needs a limit no document gives. The ones a player meets: a bone that jumped in the middle of a blend, a gamepad that went on rumbling after its player had changed, a client stopped by the tick of a snapshot, a match left by the button that blocks, a game on Android ended by a dark mode.
- **Sharing.** The particles take a floor of any shape, a drawing of the game and a bank that holds the emitters of a scene, which is what the rain and the snow of Lionheart Remake lacked. The small operations every game wrote again (a value toward a target, a color between two others, the label of a key, a window icon) have one place, and a saved document covers what the games had written beside it.
- **Continuous integration.** A pull request that changes a checker script or a workflow no build runs takes the standard build instead of the full one, 36 minutes of jobs instead of 126 on average. A gate that passed is not built again. What is left to save is a rule of the owner (`OQ-340`).
- **Scripts.** Six findings were checks that passed although they had not run, or had seen a part only.

Numbers: 15 reviewers over the three repositories; for the engine, 50 rows in section 3, 35 fixed, 9 left as open questions (`OQ-337` to `OQ-341`), 4 not done and 2 noted. Four decision records: [ADR-0526](docs/decisions/0526-the-full-tier-follows-what-a-build-job-runs-and-a-gate-is-green-by-its-required-check.md) to [ADR-0529](docs/decisions/0529-rules-set-by-the-corrections-of-the-engine-review.md).

## 2. Method and coverage

- **Reading.** Fifteen read-only reviewers, one area each: four on the changes of the engine since the review of 2026-12-22 (graphics and scenery; the other modules; lifecycle and threads; numbers and determinism), one on Crimson Fell, one on the scripts of the three repositories, one on the workflows with the data of the runs of 23 to 27 December, four on Lionheart Remake (scenes, actors, view, converters and editor), two on Swell Window (screens, simulation), and two on the duplication across the three repositories (effects; scaffolding).
- **Changing.** Five code batches in the engine, each in its own git worktree with its own local Maven repository; a defect of the code has a test that failed before its correction. The documents were written by batches of their own, from the reports of the code batches and from the code.
- **Not covered.** What the review of 2026-12-22 covered and nothing changed since; the native codecs; a real sound device, a physical gamepad, macOS, Windows and an Android device (the CI covers the last three for what it runs).

## 3. Findings and their state

The commits, by letter:

| Letter | Commit | What it holds |
|---|---|---|
| E | `fix(engine): correct the defects found by the engine review` | the engine; rules in [ADR-0529](docs/decisions/0529-rules-set-by-the-corrections-of-the-engine-review.md) |
| F | `fix(showcase): end of match, key capture and computer memory, Android configuration changes` | Crimson Fell, the key menus, the manifests; rules in [ADR-0529](docs/decisions/0529-rules-set-by-the-corrections-of-the-engine-review.md) |
| S | `fix(scripts): close gaps in the batch, package, run and provenance checks` | the scripts |
| C | `ci: full tier for what a build job runs, a gate green by its required check` | the workflows and the tiers; [ADR-0526](docs/decisions/0526-the-full-tier-follows-what-a-build-job-runs-and-a-gate-is-green-by-its-required-check.md) |
| P | `feat(graphics): give particles a floor of any shape, a painter and a bank of emitters` | the particles; [ADR-0527](docs/decisions/0527-a-floor-of-any-shape-a-painter-and-a-bank-for-the-particles.md) |
| H | `feat(core): share the small operations every game wrote again` | the shared operations and the saved document; [ADR-0528](docs/decisions/0528-small-operations-shared-by-the-games-and-what-a-saved-document-keeps.md) |

### Graphics and scenery

| Finding | Severity | Kind | What | State |
|---|---|---|---|---|
| engine-graphics-scenery S1 | Medium | defect | While a skeleton blended to an animation whose bone turned past the opposite of the pose left, the bone jumped to the other side. | **Fixed** ([ADR-0529](docs/decisions/0529-rules-set-by-the-corrections-of-the-engine-review.md)) |
| engine-graphics-scenery S2 | Low | performance, document | The colors of every line of a theme were computed again when one line changed; `themes.md` said that nothing was. | **Fixed** ([ADR-0529](docs/decisions/0529-rules-set-by-the-corrections-of-the-engine-review.md)) |

### Input, objects, maps, network and editor

| Finding | Severity | Kind | What | State |
|---|---|---|---|---|
| engine-delta-other F1 | Medium | defect | A device attached to another state kept its rumble running. | **Fixed** ([ADR-0529](docs/decisions/0529-rules-set-by-the-corrections-of-the-engine-review.md)) |
| engine-delta-other F2 | Low | inconsistency | The platform of an editor view said that its vertical synchronization was on, and accepted both. | **Fixed** ([ADR-0529](docs/decisions/0529-rules-set-by-the-corrections-of-the-engine-review.md)) |
| engine-delta-other F3 | Low | Javadoc | `HangSystem.descend` did not say that the end margin widens the span of the line. | **Fixed** (E) |
| engine-numerics N1 | Medium | defect | `Transformable.setSize` took a negative size or `NaN`; sent in a snapshot, it made the clients leave. | **Fixed** ([ADR-0529](docs/decisions/0529-rules-set-by-the-corrections-of-the-engine-review.md)) |
| engine-numerics N2 | Medium | defect | A snapshot whose tick is near `Integer.MAX_VALUE` stopped the update of the client with an exception. | **Fixed** ([ADR-0529](docs/decisions/0529-rules-set-by-the-corrections-of-the-engine-review.md)) |
| engine-numerics N3 | Low | inconsistency | A number of a map object could be `NaN` or infinite. | **Fixed** ([ADR-0529](docs/decisions/0529-rules-set-by-the-corrections-of-the-engine-review.md)) |
| engine-numerics N4 | Low | defect | The three tileset readers ask for the memory of the tiles before the size of the image is checked. | **Open question** (`OQ-338`) |

### Lifecycle and threads

| Finding | Severity | Kind | What | State |
|---|---|---|---|---|
| engine-threads T1 | Medium | defect | The result of an asynchronous load that arrives when the game has closed goes to no one: what it opened outside the Java memory is lost. | **Open question** (`OQ-337`) |
| engine-threads T2 | Low | defect | `AwtPlatform.start`, interrupted, returns while the runtime thread still runs. | **Open question** (`OQ-337`) |
| engine-threads T3 | Low | Javadoc | `GameContext.stopSounds` was said to end the streamed sounds; it stops the short ones. | **Fixed** (E) |

### Crimson Fell and the Android manifests

| Finding | Severity | Kind | What | State |
|---|---|---|---|---|
| showcase-fell F1 | Medium | defect | The button that blocks, tapped just after the last blow, left the end of the match. | **Fixed** (F) |
| showcase-fell F2 | Low | defect | The back key of Android was bound to the action instead of giving up the capture, in every showcase game. | **Fixed** ([ADR-0529](docs/decisions/0529-rules-set-by-the-corrections-of-the-engine-review.md)) |
| showcase-fell F3 | Low | defect | The computer player remembered the last attack and its aim from the round before: a match depended on the one before. | **Fixed** (F) |
| showcase-fell F4 | Low | improvement | The only gamepad plays for nobody when the first player chose the keyboard. | **Open question** (`OQ-341`) |
| dup-scaffolding A5 | High | defect | The activities of the showcase, the examples and the verification application lacked configuration changes: a dark mode or a font size ended the game. | **Fixed** ([ADR-0529](docs/decisions/0529-rules-set-by-the-corrections-of-the-engine-review.md)) |

### Duplication and sharing

The engine already shared its rain (`Precipitation`); what the games needed beyond it, and the lines they each wrote again, are now in the engine.

| Finding | Severity | Kind | What | State |
|---|---|---|---|---|
| dup-effects A | — | sharing | The rain and the snow of Lionheart Remake needed a floor of tiles and slopes, a restart under the ground and a drawing of their own. | **Fixed** ([ADR-0527](docs/decisions/0527-a-floor-of-any-shape-a-painter-and-a-bank-for-the-particles.md)) |
| dup-effects B | — | duplication | The rain of Grim Hollow could use `Precipitation`. | **Not done** (section 5) |
| dup-effects D | — | duplication | Eight showcase classes each kept a set of emitters; a ninth, `Sparkles` of Fox Hop, holds one emitter and stays. | **Fixed** ([ADR-0527](docs/decisions/0527-a-floor-of-any-shape-a-painter-and-a-bank-for-the-particles.md)) |
| dup-effects E | — | duplication | Crimson Fell had its own flash beside `ScreenFlash`. | **Fixed** (F) |
| dup-effects C, F | — | sharing | The weather of Swell Window (seen from above, without state) and the fogs, lightnings, embers and leaves of Lionheart Remake follow other models. | **Noted**: they stay in the games |
| dup-effects G, dup-scaffolding D1, D4 | Medium | duplication | A value between two others, toward a target or in a period, and the color between two others, were written again in each game. | **Fixed** ([ADR-0528](docs/decisions/0528-small-operations-shared-by-the-games-and-what-a-saved-document-keeps.md)) |
| dup-scaffolding A2 | High | duplication | "OpenGL, else AWT" is written in the showcase and in Lionheart Remake. | **Open question** (`OQ-339`) |
| dup-scaffolding A4 | Medium | duplication | The window icon read from a PNG image. | **Fixed** ([ADR-0528](docs/decisions/0528-small-operations-shared-by-the-games-and-what-a-saved-document-keeps.md)) |
| dup-scaffolding B1, B2 | High | defect, sharing | `SavedDocument` warned at a first start, threw from `save()` for a content too long, and lost a refused content: the games kept their own code. | **Fixed** ([ADR-0528](docs/decisions/0528-small-operations-shared-by-the-games-and-what-a-saved-document-keeps.md)) |
| dup-scaffolding B3, C4 | Medium | sharing | A lenient read of one member; a key given to one action only. | **Not done** (section 5) |
| dup-scaffolding C3 | Medium | duplication | The label of a key in a menu. | **Fixed** ([ADR-0528](docs/decisions/0528-small-operations-shared-by-the-games-and-what-a-saved-document-keeps.md)) |
| dup-scaffolding F3 | Medium | sharing | A list of the engine modules that a game imports once. | **Open question** (`OQ-339`) |

### Scripts

| Finding | Severity | Kind | What | State |
|---|---|---|---|---|
| scripts S4 | Medium | defect | `dispatch-check.py` and `local-task.sh` missed the old path of a renamed file. | **Fixed** (S) |
| scripts S9 | Medium | performance | `check-sonar.py` runs the tests a second time. | **Not done** (section 5) |
| scripts S10 | Medium | performance | A changed checker script asked for the full build. | **Fixed** ([ADR-0526](docs/decisions/0526-the-full-tier-follows-what-a-build-job-runs-and-a-gate-is-green-by-its-required-check.md)) |
| scripts S11 | Medium | defect | `package-showcase.sh` read a JAR it could not open as one without a session class. | **Fixed** (S) |
| scripts S12 | Low | defect | `dispatch-check.py` saw no overlap between a folder without its slash and a pattern below it. | **Fixed** (S) |
| scripts S13 | Low | defect | `mac-run.sh` passed a game that had ended with an error. | **Fixed** (S) |
| scripts S14 | Low | defect | `screenshot-game.sh` passed when the game ended early or no picture was written, and kept an old class path. | **Fixed** (S) |
| scripts S15 | Low | defect | `check-provenance.py` skipped a file of an unknown kind without a word. | **Fixed** (S) |

### Continuous integration

Measured on the runs of 23 to 27 December (wall time / minutes of jobs): a pull request 16.5 / 35.9 in the standard tier and 23.9 / 126.2 in the full one; `main` after a merge 18.2 / 17.7; the daily gate 23.3 / 122.2. A merged pull request takes 2.6 runs, about 153 minutes of jobs and 12 of benchmarks. Eight cancelled runs cost 430 minutes of jobs. The slowest jobs: `windows-x86` 20.3 minutes, `linux` after a merge 16.9, `windows-arm64` 15.6; Android takes 8.6.

| Finding | Severity | Kind | What | State |
|---|---|---|---|---|
| ci 2 | — | economy | Four architecture jobs are about 62 of the 126 minutes of a full build of a pull request. | **Open question** (`OQ-340`) |
| ci 3 | — | reliability | A gate whose check had passed was built again when a macOS job had found no runner. | **Fixed** ([ADR-0526](docs/decisions/0526-the-full-tier-follows-what-a-build-job-runs-and-a-gate-is-green-by-its-required-check.md)) |
| ci 6 | — | economy | The benchmarks run after every merge that changes more than documentation, 8 to 14 minutes. | **Open question** (`OQ-340`) |
| ci 9, 15 | — | settings | The repository variable `CI_SCOPE`, and rulesets without a required check. | **Noted**: settings of the owner (section 5) |
| ci 10 | — | economy | A change of any file under `.github/` asked for the full build. | **Fixed** ([ADR-0526](docs/decisions/0526-the-full-tier-follows-what-a-build-job-runs-and-a-gate-is-green-by-its-required-check.md)) |
| ci 11 | — | security | The token of SonarCloud was in the environment of the whole `linux` job. | **Fixed** ([ADR-0526](docs/decisions/0526-the-full-tier-follows-what-a-build-job-runs-and-a-gate-is-green-by-its-required-check.md)) |
| ci 12 | — | security | `claude-packet.yml` printed the full output of the agent in a public log. | **Fixed** (C) |
| ci 13 | — | security | Checkouts that push nothing kept their credential. | **Fixed** ([ADR-0526](docs/decisions/0526-the-full-tier-follows-what-a-build-job-runs-and-a-gate-is-green-by-its-required-check.md)) |
| ci 16 | — | reliability | `LaunchTest.testAwt` of the showcase fails now and then. | **Not done**: not reproduced (section 5) |
| ci 18 | — | reliability | The packaging workflows downloaded Temurin on macOS and Linux ARM64, which fails at times. | **Fixed** ([ADR-0526](docs/decisions/0526-the-full-tier-follows-what-a-build-job-runs-and-a-gate-is-green-by-its-required-check.md)) |
| ci 19 | — | reliability | A run of `main` that deploys could be cancelled by the next one. | **Fixed** ([ADR-0526](docs/decisions/0526-the-full-tier-follows-what-a-build-job-runs-and-a-gate-is-green-by-its-required-check.md)) |
| ci 20 | — | economy | The auto-merge workflow builds a pull request of a local agent once more. | **Open question** (`OQ-340`) |
| ci, time limits | — | reliability | Jobs without a time limit could hold a runner for six hours. | **Fixed** ([ADR-0526](docs/decisions/0526-the-full-tier-follows-what-a-build-job-runs-and-a-gate-is-green-by-its-required-check.md)); the website jobs by `ci(website): bound the website jobs in time` |

### Count by state

A row that names several findings counts once.

| State | Rows |
|---|---|
| Fixed | 35 |
| Open question | 9 |
| Not done | 4 |
| Noted | 2 |
| Total | 50 |

## 4. Decisions to check

Taken by the session on the request of the owner; none was confirmed by him one by one.

### Decisions that change an accepted record or a requirement

| Record | Changes | What to check |
|---|---|---|
| [ADR-0526](docs/decisions/0526-the-full-tier-follows-what-a-build-job-runs-and-a-gate-is-green-by-its-required-check.md) | ADR-0395 decisions 3 and 5, ADR-0397, in part | The full build runs for fewer paths: under `.github/`, only `build.yml`, the actions and the list of paths. The checks, generators, tools and other workflows have a category of their own, `checker`, which takes the standard build. A gate is green by its check `required (full)`. |
| [ADR-0528](docs/decisions/0528-small-operations-shared-by-the-games-and-what-a-saved-document-keeps.md) | ADR-0481 decision 1, in part | A missing saved document is an information, not a warning; a refused content may be kept beside the file. |
| [ADR-0528](docs/decisions/0528-small-operations-shared-by-the-games-and-what-a-saved-document-keeps.md) | `REQ-SAVE-006`, reworded | The requirement asked for a warning for a missing file. It now asks for the defaults, and for a warning only for a file refused in both copies. A requirement is a contract of the owner: he has not confirmed this wording. |

### Rules, behaviors and limits chosen

| Record | What to check |
|---|---|
| [ADR-0527](docs/decisions/0527-a-floor-of-any-shape-a-painter-and-a-bank-for-the-particles.md) | The floor is asked for each falling particle where its step ends, then where it starts if the floor rose over it, and met from above only; what a particle still passes through (a wall, a slope over 45 degrees or steeper than its own way); a particle that crosses it with a gap is hidden, counted, and told as a landing once. The painter of a game receives no tint, layer nor blend mode. |
| [ADR-0528](docs/decisions/0528-small-operations-shared-by-the-games-and-what-a-saved-document-keeps.md) | `save()` of a saved document never throws. The first refused content kept stays; a later one is lost with a warning. `Argb.mix` ignores the alpha. |
| [ADR-0529](docs/decisions/0529-rules-set-by-the-corrections-of-the-engine-review.md) | `Transformable.setSize` throws for a negative or not finite size, where it took it. `AdapterDevice.attach` to a new state stops the rumble. |
| [ADR-0529](docs/decisions/0529-rules-set-by-the-corrections-of-the-engine-review.md) | The largest tick of a snapshot, `Integer.MAX_VALUE - 2^20`: a value chosen by the batch, so that the client tick has room ahead of it. |
| [ADR-0529](docs/decisions/0529-rules-set-by-the-corrections-of-the-engine-review.md) | The whole list of configuration changes on every activity; the showcase categorized as a game. |
| [ADR-0526](docs/decisions/0526-the-full-tier-follows-what-a-build-job-runs-and-a-gate-is-green-by-its-required-check.md) | The JDK of the macOS and Linux ARM64 packages is BellSoft Liberica instead of Temurin: the runtime given to the players changes with it. |
| commit C, no record | `show_full_output` removed from `claude-packet.yml`: the log of a packet run no longer shows the whole output of the agent. |

### Requirements added

| Requirement | Subject | Record |
|---|---|---|
| `REQ-CORE-007` | The small operations every game writes | [ADR-0528](docs/decisions/0528-small-operations-shared-by-the-games-and-what-a-saved-document-keeps.md) |
| `REQ-IN-017` | The label of a code in a menu of the keys | [ADR-0528](docs/decisions/0528-small-operations-shared-by-the-games-and-what-a-saved-document-keeps.md) |
| `REQ-SAVE-008` | A saved document never stops the game | [ADR-0528](docs/decisions/0528-small-operations-shared-by-the-games-and-what-a-saved-document-keeps.md) |
| `REQ-PART-012` | A floor of any shape for the particles | [ADR-0527](docs/decisions/0527-a-floor-of-any-shape-a-painter-and-a-bank-for-the-particles.md) |
| `REQ-PART-013` | The particles drawn by the game | [ADR-0527](docs/decisions/0527-a-floor-of-any-shape-a-painter-and-a-bank-for-the-particles.md) |
| `REQ-PART-014` | The bank of the emitters of a scene | [ADR-0527](docs/decisions/0527-a-floor-of-any-shape-a-painter-and-a-bank-for-the-particles.md) |

## 5. Open questions and what is left

None blocks the code of the review.

| Question | Subject | Recommended |
|---|---|---|
| `OQ-337` | What a closing game does with the work still running | The inbox closed at the end of the loop gives its waiting results to their discard; `AwtPlatform` waits for its runtime thread |
| `OQ-338` | The number of tiles a tileset file may ask for | A limit of 2^20 tiles |
| `OQ-339` | One desktop launcher with its fallback, and a list of versions for the games | A module `lionengine-launcher-desktop` and a `lionengine-bom` |
| `OQ-340` | What a pull request and a merge pay in continuous integration | One architecture job in a pull request, the benchmarks only for the modules they measure, no second build in the auto-merge |
| `OQ-341` | The gamepad of the second player of Crimson Fell against a keyboard | Any gamepad when the opponent chose the keyboard |

### Left without a question

- **Next shared helpers**, proposed and not done; no decision holds them: a lenient read of one member of a file with the fallback of the game (dup-scaffolding B3); `BindingsBuilder.give(action, code, exclusive)`, which takes a key from the other actions (dup-scaffolding C4); the mixing function of `RandomSource` made public (dup-effects G).
- **The rain of Grim Hollow on `Precipitation`** (dup-effects B): about 45 lines fewer, but it changes the sequence of its seeded weather and the tests of it.
- **`check-sonar.py`** (scripts S9): the analysis needs the coverage of the same tree. Measure before changing it.
- **`LaunchTest.testAwt`** (ci 16) fails now and then with "The AWT platform lacks the CRT ... or the gamepads". It was not reproduced.
- **Settings of the owner** (ci 9, 15): the repository variable `CI_SCOPE`, and a required status check in the rulesets of the three repositories, which have none.

## 6. Verification

Reported by the batches, each in its own worktree on Linux with JDK 21. Each command ended without a failure but where the row says so.

| Batch | Command | Not run by the batch |
|---|---|---|
| Engine defects (E) | `mvn verify` of the modules changed and of `dynamics`, `input-awt`, `input-glfw`, `editor-swing`, `examples`, `showcase`, `ui`, `level`, `debug`, `launcher-awt`, `launcher-lwjgl` and `showcase-editor` | Sonar, the structural scripts, `edit-live`, `graphics-imageio`, `inventory-ui`, Android, the platform tests |
| Crimson Fell (F) | `mvn verify` of `showcase` | Android, so the manifests were not built; Sonar, the platform tests |
| Particles (P) | `mvn verify` of `graphics`, `scenery`, `examples` and `showcase`; `check-modules.py`, `check-website.py` | Sonar, Android, the platform tests |
| Shared operations (H) | `mvn verify` of `core`, `graphics`, `input-api`, `composition`, `scenery`, `camera` and `examples`; `check-modules.py`; `showcase`: 2,097 tests, 1 failure, a count of warnings in Crimson Fell corrected by `test(showcase): a first start of Crimson Fell gives no warning` | Sonar, Android |
| Documents | `generate-docs.py`, `check-docs.py`, `check-website.py`, `check-modules.py` | `check-api-index.py`, which needs the compiled classes |

The scripts (S) and the workflows (C) were checked with `python3 -I scripts/test-ci.py` (63 tests), `python3 -I scripts/build-tier.py --check` and a parse of every workflow.

On the whole branch, once the batches were put together, on Linux with JDK 21:

| Check | Result |
|---|---|
| `mvn -B verify` | 14,627 tests, no failure, 181 skipped (the tests tagged for a platform, a device or a benchmark), 19 minutes. |
| `check-modules.py`, `check-api-index.py`, `check-provenance.py`, `check-docs.py`, `check-website.py`, `test-ci.py` | Pass: 56 modules, the 1,695 names of the API index against 2,777 classes, 829 assets, 63 tests of the scripts. |
| `check-sonar.py` | First run: 6 issues that `main` does not have (the number of methods of `ParticleEmitter`, the number of fields and a long `case` of `ParticlePool`, an exception neither logged nor thrown in `SavedDocument`, two fields of Asphalt Coast named as constants). Corrected in a commit of their own; second run: no issue beyond those of `main`. |
| A reading of the whole difference by a run that had written none of it | 4 findings, each corrected with a test that failed first: a floor that rises in the way of a particle let it through; a skeleton blend started from the pose of the frame before its first step; a listing of the gate runs that failed read as "no green gate"; that listing could miss the last gate among the other runs of `main`. |

Not run in the session: the Android tasks (Maven Central answered 429 to this machine, so Gradle could not download what its cache lacked), the platform tests, JDK 25, Windows and macOS. The pull request changes `build.yml`, so it takes the full build, which runs them.

## 7. Games outside the repository

The pull request of each game carries the detail.

- **Both games.** Their install script could detach a working checkout of the engine (scripts S1, S2): corrected. Their CI has one shape: no build, a short one or a long one, a short build at most after a merge, the packages made inside the build jobs, a job for the tests of the generators, one concurrency group by commit, pinned actions and time limits as in the engine. Their scripts are aligned (`package-desktop.py`, `rename-project.py`, `check-website.py`, `test_check_android.py`) and their skills rewritten.
- **Lionheart Remake and Swell Window** each have a batch of corrections of the defects found by their reviewers: see their pull requests.
- **Swell Window** writes again the launch of a window, the activity of Android and the wiring that the engine has (dup-scaffolding A1): work of that game.
- **The new engine types** (the rain and the snow on the engine particles, `Values`, `Argb.mix`, `InputCodes.getLabel`, `SavedDocument`, `WindowIcons`) are adopted by a game once its engine pin has moved.
- **The template repository** `b3dgs/sample-project` was added to the session by the owner: it takes the same CI, scripts and skills as the two games and the same rules of the Android manifest, in a pull request of its own, so that the next game starts with them.

## 8. Cost

| Runs | Tokens |
|---|---|
| 15 read-only runs, 3 to 7 minutes each | 3.78 million |
| Scripts (S) | 0.15 million |
| Particles (P) | 0.28 million |
| Shared operations (H) | 0.29 million |
| Crimson Fell and manifests (F) | 0.21 million |
| Engine defects (E) | 0.27 million |
| Documents, three runs | 0.73 million |
| Reading of the whole difference | 0.27 million |
| Corrections after that reading (P, E) | 0.05 million |
| Lionheart Remake, two batches | 0.50 million |
| Swell Window, one batch | 0.26 million |

The four batches that build took 33 to 50 minutes each, most of it building, with five batches at once on four processors: half as many at once would have cost less time, since each waited for the processors of the others. The lead session is not counted.
