# ADR-0394 — CI jobs and packages of Windows x86, Windows ARM64 and Linux ARM64, and no allocation left to the C2 compiler

- Status: ACCEPTED
- Date: 2026-12-13
- Decision makers: project owner (goal of 2026-12-13: a game can be made on Windows 32 and 64 bits, Linux 32 and 64 bits, and if possible Windows ARM and Linux ARM; the jobs and the packages of [ADR-0393](0393-java-21-for-the-whole-engine-and-its-desktop-systems.md) decisions 9 and 10 asked for as its follow-up); agent, for the details marked "(agent)", reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-SUPPORT-001`, `REQ-TECH-001`, `REQ-PERF-002`, `REQ-IN-008`
- Open questions resolved: none; updates `OQ-278`, which stays open
- Supersedes / superseded by: completes [ADR-0393](0393-java-21-for-the-whole-engine-and-its-desktop-systems.md) (decisions 9 and 10: the CI jobs and the packages it left as a follow-up; its table of systems is continued by the table of [`../testing.md`](../testing.md)); applies the rule of [ADR-0031](0031-runtime-defaults-loop-calibration-inbox-scenes-platform-lifecycle.md), [ADR-0152](0152-benchmark-after-the-merge-and-blocking-desktop-jobs.md) and `REQ-SUPPORT-001` on claiming a desktop system

## Context

[ADR-0393](0393-java-21-for-the-whole-engine-and-its-desktop-systems.md) moved the engine to Java 21 so that a game runs on 32-bit Windows, and named the systems the owner wants: Windows x86 (required), Windows ARM64, Linux ARM64 and Linux ARM32 (wanted), Linux x86 (if possible). It added their natives and left their CI jobs and packages to a follow-up: a system is *supported* only once CI runs the headless tests on it (`REQ-SUPPORT-001`).

Facts of 2026-12-13:

- GitHub hosts runners for Windows ARM64 (`windows-11-arm`) and Linux ARM64 (`ubuntu-24.04-arm`). It hosts no 32-bit runner and no 32-bit ARM runner.
- A 32-bit JDK runs on a 64-bit Windows runner: `actions/setup-java` installs BellSoft Liberica JDK 21 for `architecture: x86`, the only distribution with a 32-bit JDK 21 ([ADR-0393](0393-java-21-for-the-whole-engine-and-its-desktop-systems.md)). Maven and every test JVM it starts are then 32-bit processes, which load the 32-bit natives.
- LWJGL 3.4.3 publishes the natives of `lwjgl`, `lwjgl-glfw`, `lwjgl-opengl` and `lwjgl-sdl` for Windows x86, Windows ARM64 and Linux ARM64 (and Linux ARM32); none for Linux x86. The three native codecs publish theirs for the eight systems.
- The first run of the three jobs, in the pull request of this ADR: Linux ARM64 and Windows ARM64 passed as they were (11,212 tests each, the SDL gamepad test and the three native codecs included). Windows x86 failed one test, `TypedTextTest.testNoAllocation` of `input-api`: 80,000 bytes allocated, 16 per step.
- The cause is not Windows nor 32 bits, but the compiler of the JVM. The 32-bit Windows JDK starts the **client VM** by default (`OpenJDK 32-Bit Client VM`), which compiles with C1 only; every other JDK of the build starts the server VM, whose C2 compiler removes by escape analysis a short-lived object that does not leave its method. `TypedText.appendTo` called `StringBuilder.appendCodePoint`, which makes a `char[2]` for a code point outside the Basic Multilingual Plane (16 bytes on a 32-bit JVM, 24 on a 64-bit one): C2 removed it, C1 does not. The same failure shows on a 64-bit JDK 21 run with `-XX:TieredStopAtLevel=1` (120,000 bytes).
- The engine already forbids relying on escape analysis, for Android ([`../implementation-guide.md`](../implementation-guide.md) section 7); its allocation tests ran on C2 only, but for the two LWJGL modules whose test JVM turns escape analysis off ([ADR-0206](0206-sdl-gamepad-thread-calls-without-lwjgl-segment.md), [ADR-0208](0208-lwjgl-frame-calls-without-binding-segment.md)).

## Decision

1. **`setup-build` chooses the JDK (agent).** The composite action takes the inputs `distribution` (default `temurin`) and `architecture` (default: the one of the runner), passed to `actions/setup-java` beside `java-version`. Temurin stays the JDK of every 64-bit job; Liberica is asked for by the 32-bit jobs only.
2. **The job `architectures` of `build.yml` (owner; the form by the agent).** One job per system, on JDK 21, with the command of the `desktop` jobs (`mvn -B verify`: the build and every test but those tagged `platform`, `audio-device`, `gamepad-device` and `benchmark`):

   | Check | Runner | JDK |
   |---|---|---|
   | `architectures (windows-x86)` | `windows-latest` (x64) | BellSoft Liberica 21, `architecture: x86` (32-bit, client VM) |
   | `architectures (windows-arm64)` | `windows-11-arm` | Temurin 21 |
   | `architectures (linux-arm64)` | `ubuntu-24.04-arm` | Temurin 21 |

   The Windows x86 job proves a 32-bit Java runtime with its 32-bit natives on 64-bit Windows; no hosted runner has a 32-bit Windows installation. Each system has a Maven cache of its own (the scheme of `build.yml`).
3. **Claimed and blocking (owner rule of `REQ-SUPPORT-001`, applied by the agent).** The three systems are claimed supported for the headless build and its tests on JDK 21, each having been green in the pull request of this ADR, and their job is blocking: the `merge` job of `build.yml` needs `architectures` beside `linux`, `android`, `jdk25` and `desktop`, and the fallback path of `auto-merge-agent-prs.yml` waits for the three checks. As for Windows and macOS ([ADR-0152](0152-benchmark-after-the-merge-and-blocking-desktop-jobs.md)), the claim covers what the jobs run: the platform tests (windows, OpenGL, input) still run on Linux x64 only. The rule of the missing macOS runner ([`../../AGENTS.md`](../../AGENTS.md) section 6, owner decision of 2026-12-13) holds for `architectures (windows-arm64)` too, GitHub not always having a `windows-11-arm` runner: a job that could not start or ran no build step may be merged over by hand, a job that ran and failed never.
4. **No allocation left to the C2 compiler (agent).** Code of a per-step or per-frame path allocates nothing on a JVM that compiles with C1 only, not merely after escape analysis: the rule Android already sets is now checked on the desktop by the Windows x86 job, whose JVM is the client VM. `TypedText.appendTo` appends the two surrogates of a code point outside the Basic Multilingual Plane itself instead of calling `StringBuilder.appendCodePoint`. A change of such a path is checked locally with `JAVA_TOOL_OPTIONS=-XX:TieredStopAtLevel=1` (a 64-bit JDK that compiles with C1 only), which shows the same allocations.
5. **Packages (agent).** `showcase-desktop.yml` offers the systems `windows-x86`, `windows-arm64` and `linux-arm64` beside `linux`, `windows` and `macos`; each gives `scripts/package-showcase.sh` its runner and its JDK, and the script, unchanged, makes the package of the architecture of that JDK ([ADR-0393](0393-java-21-for-the-whole-engine-and-its-desktop-systems.md) decision 9). The choice `all` makes the six packages.
6. **Linux x86 and Linux ARM32 stay targeted (owner goal; agent for what is claimed).** No hosted runner exists for them, so no job is added and nothing is claimed. What is known: on the 32-bit Liberica JDK 21 for Linux x86, run on a Linux x64 machine, the headless modules and the three native codecs pass their tests; LWJGL has no natives there, so a game has the AWT platform only (no OpenGL platform, no GPU filter, no SDL gamepad), and `SdlGamepadsNativeTest` fails for want of them. Linux ARM32 has its JDK, its LWJGL natives and its codec natives, and was run nowhere. `OQ-278` stays open on how each is verified; the owner's goal of Linux 32 bits is recorded there.

## Options considered

- The new systems in the matrix of the `desktop` job. Refused: `merge` needs a job as a whole, so a system could not be added without blocking before being seen green, and the check names would mix runner labels and architectures.
- Non-blocking jobs for good. Refused: with the automatic merge nobody reads a job nothing waits for ([ADR-0152](0152-benchmark-after-the-merge-and-blocking-desktop-jobs.md)), and Windows 32 bits is the reason for Java 21.
- The server VM on Windows x86 (`-server` in the test JVMs), which would have made the failing test pass. Refused: a player's 32-bit runtime starts the client VM, the allocation was real there, and the job would have tested another VM than the packages carry.
- Loosening or skipping the allocation test on a JVM without C2. Refused: the test was right.
- A Linux x86 job on the x64 runner with a 32-bit JDK and the 32-bit system libraries (option B of `OQ-278`). Not in this ADR: it needs the test of the SDL natives to state where LWJGL has none, and a decision on what an AWT-only system claims; left to the answer of `OQ-278`.

## Consequences

- Positive consequences: a change that breaks the 32-bit Windows runtime, Windows ARM64 or Linux ARM64 can no longer be merged; the allocation tests of every module now run on a JVM without escape analysis at each change, which Android needs too; the three packages can be made from the Actions tab.
- Costs / constraints: three more jobs per pull request (about 7 to 9 minutes each on ARM64 in the first run), and the merge waits for them; an outage of the ARM64 runners blocks the automatic merges, with the hand rule for Windows ARM64; an allocation the C2 compiler hides now fails the build and must be removed, never tolerated.
- Impact on modules and APIs: no public API changes. `TypedText.appendTo` keeps its contract (`REQ-IN-008`) and allocates nothing on any JVM.
- Impact on tests and documentation (including Android/DEX compatibility): `.github/actions/setup-build`, `.github/workflows/build.yml`, `auto-merge-agent-prs.yml`, `merge-agent-pr.yml`, `update-agent-branches.yml`, `showcase-desktop.yml`; [`../testing.md`](../testing.md) (the table of the desktop systems), [`../implementation-guide.md`](../implementation-guide.md) section 7, `REQ-SUPPORT-001` and its traceability row, [`../change-process.md`](../change-process.md), `AGENTS.md` section 6, [`../dependencies.md`](../dependencies.md), [`../engine-features.md`](../engine-features.md), `README.md`, the engine-batch skill, `OQ-278`. No Android impact: `StringBuilder.append(char)`, `Character.highSurrogate` and `Character.lowSurrogate` exist since API 1 and 19.
- Not proven by this ADR: a 32-bit Windows installation (the job runs a 32-bit JVM on 64-bit Windows); the platform tests, the LWJGL window and a played game on the three systems (the jobs run the headless build; the packages are made, not played); JDK 25 on them (the job `jdk25` is Linux x64, and no JDK 25 exists for Windows x86); Linux x86 and Linux ARM32.

## Validation

Owner goal of 2026-12-13, given to the agent with the request to add the jobs and the packages; ACCEPTED on that date. The details marked "(agent)" are reviewed in the pull request of this ADR, which holds the results of the jobs.
