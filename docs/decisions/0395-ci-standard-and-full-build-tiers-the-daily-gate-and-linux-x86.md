# ADR-0395 — CI in two tiers: a standard build on a pull request, the full build on platform changes and as a daily gate, and a Linux x86 job

- Status: ACCEPTED
- Date: 2026-12-13
- Decision makers: project owner (instructions of 2026-12-13: "maybe simply ignore macOS, win32, linux32, winArm for standard build, and keep only linux64 and win64. Use full build for core rendering / important fix only. [...] So maybe a 'short' profile with minimal build. Should be enough for many batches, then define a gate with full build once many batches ended. Choose best."; and "do as recommended" for the Linux x86 job of `OQ-278`); agent, for the details marked "(agent)", reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-SUPPORT-001`, `REQ-TECH-001`, `REQ-TEST-001`
- Open questions resolved: none; answers point 2 of `OQ-278` for the CI job of Linux x86, the question staying open for Linux ARM32 and for a Linux x86 package
- Supersedes / superseded by: supersedes decision 3 of [ADR-0394](0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md) on when its jobs run and block (they stay blocking, in the full tier), and the same point of [ADR-0152](0152-benchmark-after-the-merge-and-blocking-desktop-jobs.md) for the macOS job and of [ADR-0393](0393-java-21-for-the-whole-engine-and-its-desktop-systems.md) for the job `jdk25`; completes [ADR-0394](0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md) decision 6 with the Linux x86 job

## Context

Since [ADR-0394](0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md), every pull request that changes more than documentation runs nine blocking jobs: `linux`, `android`, `jdk25`, two `desktop` jobs and three `architectures` jobs. Measured on its pull request (2026-12-13): `android` 7 minutes, Linux ARM64 10, `jdk25` 11, Windows x64 12, macOS 13, Windows ARM64 13, `linux` 17, Windows x86 21. The merge waits for the slowest one, and for runners GitHub does not always have (macOS, `windows-11-arm`).

Most batches change a game of the showcase, a headless module or a test: nothing a system, an architecture or a JDK changes the behavior of. The owner asks for a short build for them, the full one for what is platform related, and a gate with the full build after many batches.

What the three new systems of ADR-0394 found in their first full run tells what a short build misses: three of the four defects were in code no path could name as platform related (an allocation the C2 compiler hides in `input-api`, two tests that kept frames without bound in `composition` and `showcase`). A short build lets such a defect reach `rewrite/v11`; a gate must then find it soon and say so.

Linux x86: `OQ-278` point 2, option B, a CI job on the 32-bit JDK in the hosted x64 runner. GitHub hosts no 32-bit runner; BellSoft Liberica is the one 32-bit JDK 21. LWJGL publishes no natives for Linux x86. Run locally before this ADR (32-bit Liberica JDK 21, Ubuntu 24.04 x64 with `libc6:i386`, `zlib1g:i386`, `libfontconfig1:i386` and `libfreetype6:i386`): the default build passes, 11,214 tests, the eight tests that load the SDL natives of LWJGL skipped by the assumption of decision 7. Without the 32-bit fontconfig, the headless tests of the Swing editor fail (`Fontconfig head is null`).

## Decision

1. **Two tiers of `build.yml` (owner; the jobs of each by the agent).**

   | Tier | Jobs | When |
   |---|---|---|
   | standard | `linux` (JDK 21, the platform tests, Sonar, the structural checks), `android`, `desktop (windows-latest)` | a pull request that changes more than documentation and nothing platform sensitive |
   | full | the standard jobs, `desktop (macos-latest)`, `jdk25`, `architectures (windows-x86)`, `architectures (windows-arm64)`, `architectures (linux-arm64)`, `architectures (linux-x86)` | a pull request that changes a platform-sensitive path or carries the label `full-build`; a build started by hand; the gate |

   `docs-check` stays a workflow of its own, on every pull request. `android` stays in the standard tier: any change of shared Java can break lint `NewApi` or DEX, and it is the shortest job. A build of `rewrite/v11` after an automatic merge keeps running `linux` only (the tier `after-merge`). `mac-run.yml` was never a check of a pull request and is unchanged.
2. **The tier is computed once, by the job `changes` (agent).** Every other job reads its output; none decides for itself. A pull request is full when it carries the label `full-build`, else when one of its files (old or new path of a renamed one) matches a pattern of `.github/full-build-paths.txt`; `scripts/build-tier.py` is the only reader of that list. A push to `rewrite/v11` (a merge by hand) is judged on the files it changes; a build started by hand and the gate are always full. Adding the label `full-build` starts the build again as the full tier and cancels the standard one still running; any other label starts a run that skips every job and cancels nothing.
3. **The platform-sensitive paths (agent, from the module map).** One list, `.github/full-build-paths.txt`, with the reason of each group:

   | Paths | Why |
   |---|---|
   | `pom.xml` of every module, `.mvn/`, `.github/`, `android/`, `scripts/build-tier.py`, `scripts/package-showcase.sh`, `scripts/mac-run.sh` | the build itself: what is compiled, with which dependencies, natives and JVM arguments, on which runner |
   | `lionengine-core` | every module depends on it; the worker pool, the thread confinement, and in its test JAR the allocation measure of every allocation test |
   | `lionengine-runtime` | the loop and its clock |
   | `lionengine-platform-*` | windows, displays, OpenGL contexts, the natives of LWJGL |
   | `lionengine-render-*` | the renderers and their contracts: Java2D, OpenGL drivers, shaders |
   | `lionengine-input-*` | the input adapters and their contracts: AWT, GLFW, the SDL natives |
   | `lionengine-audio-*` | the audio backends, the mixer, the codecs and their natives |
   | `lionengine-resources-file`, `lionengine-resources-archive` | the files of the system: paths, separators, case |
   | `lionengine-network` | sockets and their threads |
   | `lionengine-graphics-imageio`, `lionengine-editor-swing` | ImageIO, and the fonts and look and feel of the system |

   Everything else is standard: the headless modules (`graphics`, `physics`, `tilemap`, `ecs`, `traits`, `ui`, `inventory`, `level`, `edit`, `editor`, ...), `test-support`, `composition`, `examples`, `showcase` and its games, their tests. A pattern that matches no file fails `python3 -I scripts/build-tier.py --check`, a step of the `linux` job. A batch whose scope is platform related although its files are not listed (a test of timing, of memory, of a file path; a fix of a defect the gate found) adds the label `full-build` to its pull request.
4. **One check tells a build passed: `required` (agent).** The job `required (standard)` or `required (full)` fails unless every job of the tier succeeded and every other job was skipped: a job of the tier that was skipped is a failure, never a success. The `merge` job of `build.yml` needs it, and the `wait` job of `auto-merge-agent-prs.yml` waits for the last one started on the head commit. The rules of the missing macOS runner and of the missing `windows-11-arm` runner ([`../../AGENTS.md`](../../AGENTS.md) section 6) stay, and now concern full builds only.
5. **The gate (owner; the form by the agent).** The full tier on `rewrite/v11`, every day at 02:23 UTC when `rewrite/v11` has a commit since the last green gate, and at once when `build.yml` is started by hand on `rewrite/v11`. A gate run is named `full build gate`; the last green one is the latest successful run of that name. A red gate opens the issue `Full build gate failed on rewrite/v11` with the jobs that did not pass and the commits since the last green gate, or updates the open one; a green gate closes it (job `gate-report`). A red gate is fixed before any other batch, in a pull request with the label `full-build`.
6. **A release needs a green gate on its commit (owner).** Between two gates, `rewrite/v11` is known good on Linux x64, Windows x64 and Android only.
7. **Linux x86 in the full tier (owner, `OQ-278` point 2 option B; the form by the agent).** `architectures (linux-x86)`: `ubuntu-latest`, the 32-bit BellSoft Liberica JDK 21 of `actions/setup-java` (`architecture: x86`), the 32-bit libraries `libc6`, `zlib1g`, `libfontconfig1` and `libfreetype6` of the system, the default `mvn -B verify`. Linux x86 is claimed for the **AWT platform only**: LWJGL ships no natives there, so no OpenGL platform, no GPU filter and no SDL gamepad. The tests that load the real SDL natives of LWJGL call `LwjglNatives.assume()` (test JAR of `input-sdl`) and are skipped where LWJGL ships no natives for the system: `SdlGamepadsNativeTest` (6 tests) and `testHeadless` of `GamepadDesktopTest` and `GamepadLwjglTest` in the examples. The assumption reads the class path (the library of the system in the archives of natives the build depends on), never a list of systems; `LwjglNativesTest` fails on any system but Linux x86 where it does not find them, so a wrong path cannot skip tests on a system that has its natives, and natives that fail to load still fail their tests.

## Options considered

- Path filters of the workflow trigger (`paths`). Refused: they start or do not start the whole workflow, not a job of it, and a second workflow for the full tier gives two sets of checks to wait for and to tell apart.
- A third-party action that filters paths. Refused: no such action is used in the repository, and the list fits a text file read by twenty lines of Python.
- `android` out of the standard tier. Refused: it is the shortest job (7 minutes) and the only one that sees a Java API Android lacks.
- `jdk25` or Windows x86 in the standard tier, for the defects no path names. Refused: Windows x86 is the longest job (21 minutes) and what the owner asks to leave out; the gate finds such a defect within a day.
- The gate after a number of merges instead of every day. Refused: a count needs a state to keep; a day bounds the commits to search, and the gate runs only when something was merged.
- A tag or a commit status for the last green gate. Refused: it needs a write permission on the contents or the statuses; the run list of the workflow already holds it.
- Skipping the three tests on Linux x86 by its name (`os.arch`). Refused: the reason is the missing natives, and a test of them tells so on every system.
- A Linux x86 package. Not in this ADR: left to `OQ-278`.

## Consequences

- Positive consequences: a pull request that changes nothing platform sensitive waits for three jobs instead of nine, none on a runner GitHub may lack; a platform change is still tested everywhere before its merge; Linux x86 is tested; a build that passes shows one check to read.
- Measured on the pull request of this ADR, a full build (2026-12-13, ten jobs started together): 17 minutes 35 seconds from the start of `changes` to the end of `required (full)`; `android` 8 minutes, Linux ARM64 10, `jdk25` 11, Linux x86 11, Windows x64 11, macOS 13, Windows ARM64 14, `linux` 15, Windows x86 17: 110 minutes of runners. The standard jobs of that run took 34 of them, and the longest, `linux`, 15 minutes: when every runner is there, a standard build ends about two minutes before a full one. What it saves is two thirds of the runner time and the wait for the macOS and `windows-11-arm` runners, not the time of the `linux` job, which bounds both tiers.
- The Linux x86 job of that run: `OpenJDK 32-Bit Server VM` of BellSoft, `os.arch` `i386`, 11,214 tests, 170 skipped against 162 on Linux ARM64, the eight of decision 7. On the nine other jobs `SdlGamepadsNativeTest` ran its 6 tests and `LwjglNativesTest` found the natives.
- Costs / constraints: a defect only another system, JDK or JVM shows (an allocation the C2 compiler hides, a heap of 256 MB, a path separator in a module not listed) can be merged by a standard build and is found by the gate, at most a day later, among the commits of that day; the fix then comes first. A full build has ten jobs.
- Impact on modules and APIs: no API of the engine changes. `LwjglNatives` is a public class of the test JAR of `input-sdl`, beside `VirtualGamepad`.
- Impact on tests and documentation (including Android/DEX compatibility): `.github/workflows/build.yml`, `auto-merge-agent-prs.yml`, `merge-agent-pr.yml`, `update-agent-branches.yml`, `.github/full-build-paths.txt`, `scripts/build-tier.py`; `SdlGamepadsNativeTest`, `LwjglNativesTest`, `GamepadDesktopTest`, `GamepadLwjglTest`; `AGENTS.md` section 6, [`../change-process.md`](../change-process.md), [`../testing.md`](../testing.md), [`../implementation-guide.md`](../implementation-guide.md), [`../agent-workflow.md`](../agent-workflow.md), the batch prompt template, [`../roadmap.md`](../roadmap.md) (release gate), `REQ-SUPPORT-001` and its traceability row, [`../dependencies.md`](../dependencies.md), the engine-batch skill, `OQ-278`. The Android job is unchanged.
- Not proven by this ADR: a standard build (a pull request builds with the workflow of its merge result, and this one is full: the first one comes after the merge); the gate itself (the daily schedule, the search of the last green gate and the issue of a red gate run on `rewrite/v11` only, after the merge of this ADR; its pull request ran the full tier, and the scripts of the jobs `changes` and `required` were run by hand against real pull requests and results); a 32-bit Linux installation (the job runs a 32-bit JVM on 64-bit Linux); Linux ARM32.

## Validation

Owner instructions of 2026-12-13, given to the agent with the design to implement; ACCEPTED on that date. The details marked "(agent)" are reviewed in the pull request of this ADR, which holds the results of both tiers.
