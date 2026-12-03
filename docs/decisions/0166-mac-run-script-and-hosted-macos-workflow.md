# ADR-0166 — The Mac run checklist as a script, and a manual workflow on a hosted macOS runner

- Status: ACCEPTED
- Date: 2026-12-03
- Decision makers: project owner (request of 2026-12-03: the Mac run checklist as a script that can be run, on a GitHub workflow or from a cloud machine, the owner having no Mac); agent, for the details marked "agent", reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-SUPPORT-001`, `REQ-IN-002`, `REQ-DISPLAY-009`
- Open questions resolved: none; `OQ-174`, `OQ-189` and `OQ-190` stay open; `OQ-202` raised (two findings of the hosted run)
- Supersedes / superseded by: none; completes [ADR-0164](0164-lwjgl-test-settings-first-thread-jvm-and-mac-run-checklist.md) decision 5 (the checklist)

## Context

The "Mac run checklist" of [`../roadmap.md`](../roadmap.md) (ADR-0164) waits for a person with a Mac, and the owner has none. A script makes the run repeatable by anyone with a Mac, and a GitHub-hosted macOS runner can run what needs no person. A first run on that runner (`macos-latest`, Apple silicon, 2026-12-03, run 47128159242 of `mac-run.yml`) showed what such a runner can and cannot answer:

- `mvn -B install` passed: 5,097 tests.
- The display has a scale of 1, so AWT (and GLFW) cannot show the unit of the display modes on a scaled screen.
- GLFW opened no window: `NSGL: Failed to find a suitable pixel format`. The examples, the window tests of `platform-lwjgl` (5 errors) and the robot test of `input-glfw` (1 error) all failed on it, with the OpenGL 2.1 request of `LwjglGlfw`.
- Without `-XstartOnFirstThread`, LWJGL refused GLFW with the message that asks for the option, as ADR-0124 decision 3 says.
- Three AWT window tests of `platform-awt` failed. Their messages are in the artifact of the run, which this session could not download.
- `examples` and `showcase` with the platform tests did not finish in 30 minutes: 5 of the 7 classes of the first-thread JVM (ADR-0164 decision 3) had reported.
- Two later runs found no free macOS runner in 15 minutes ("not acquired by Runner of type hosted", with a GitHub notice of capacity limits on macOS arm64).

A run with the thread dumps and the three-context GLFW probe (run 47143836817, 2026-12-03) explained what the first one only showed:

- **No OpenGL renderer on the runner.** GLFW refused the three context requests: the OpenGL 2.1 of `LwjglGlfw`, the default hints, and a 3.2 core one. All gave `NSGL: Failed to find a suitable pixel format`: the virtual Mac has no OpenGL renderer that GLFW accepts.
- **The GLFW tests failed before any window, because of JaCoCo.** Inside the test JVMs, `GLFWErrorCallback.create` threw `IllegalArgumentException: Unsupported type: class [Z`, while the same call worked in the plain `java` probe and the game launches.
  - The coverage agent (JaCoCo, from the `b3dgs-parent` POM) adds `private static boolean[] $jacocoInit()` to every class it instruments, LWJGL's callback interfaces included (checked on Linux).
  - The FFM backend of LWJGL 3.4.3 takes the first non-default method of the interface as the callback (`BCCallUp`), and the order of `getDeclaredMethods` is unspecified. On Linux the callback method comes first; the macOS error shows the boolean-returning method was taken there.
  - This would fail a run on a real Mac too.
- **AWT deadlocks in a JVM started with `-XstartOnFirstThread`.** The step-5 hang is `DesktopRendererParityTest` in the first-thread JVM of `examples` (ADR-0164 decision 3).
  - The main thread waits in `EventQueue.invokeAndWait` (`AwtWindow.open`).
  - The AWT event thread waits in `LWCToolkit.getScreenInsets`, which needs the AppKit thread, and that thread is the waiting main thread.

  `AwtPlatform.start` on the first thread follows the same path, so an AWT game launched with `-XstartOnFirstThread` cannot open its window either.
- **Three AWT resize tests depend on the screen size.** `AwtPlatformContractTest` (`testResize`, `testIntegerFallback` and one more) failed with "The window did not keep the size 1280x720" (and 1000x800). The runner's screen is 1024x768 with a work area of 1024x674, and macOS keeps a window inside the screen.

## Decision

1. **Script (owner request, agent details).** `scripts/mac-run.sh` runs the automated steps of the checklist:
   - the machine of step 0;
   - the install of step 1;
   - the AWT probe and the window tests of step 2;
   - the tests and the GLFW probe of step 3;
   - each game launched for a few seconds with a screenshot;
   - the launch without `-XstartOnFirstThread` of step 3e;
   - the run of step 5.

   `--interactive` adds the questions that need a person, the games then played until closed. `--gamepad` adds the physical gamepad steps of `OQ-189`. A step that hangs is stopped after a limit and recorded as `TIMEOUT`, with the thread dumps of its JVMs. Everything goes to one folder (`summary.md`, `report.md`, logs, probes, screenshots, test reports) and a `.tar.gz`, which the ADR of the run cites. The script answers no question: its probes print which question a measure can answer ("scale 1: this display cannot answer OQ-174", "no OpenGL context at all: this machine cannot answer OQ-190"). It runs on the bash 3.2 of macOS, and on Linux under `xvfb-run` as a test of the script itself.
2. **Workflow (owner request, agent details).** `.github/workflows/mac-run.yml` runs the script on a macOS runner, never blocking:
   - Triggers: started by hand from the Actions tab, its `runner` input taking the label (`macos-latest` by default, or the label of a self-hosted Mac); and on a push of another branch than `rewrite/v11` that changes the script or the workflow.
   - Output: the summary in the job summary, `report.md` in the job log, and the results as the artifact `mac-run`, kept 30 days.
3. **What a hosted runner settles (agent, from the runs above).** On a GitHub-hosted macOS runner:
   - `OQ-174` cannot be answered (scale 1).
   - The GLFW part of `OQ-190` cannot be answered while the runner has no OpenGL pixel format. The probe tells this from a refused OpenGL 2.1 request.
   - `OQ-189` cannot be answered (no USB device).

   What a hosted run does give: the macOS build, the AWT platform and the hang of step 5. These are recorded as findings, not as answers, until a run on a Mac with a GPU and a Retina display. Such a Mac can be the owner's, a contributor's, or a cloud Mac registered as a self-hosted runner.

4. **The coverage agent leaves LWJGL alone (agent).** The `prepare-agent` execution of JaCoCo excludes `org.lwjgl.*` (aggregator `pom.xml`), so no LWJGL interface gains a method. The coverage of the engine modules is unchanged: LWJGL was never part of it.
5. **The workflow reports findings as warnings (agent).** A failed or hung step makes the script exit with 1, which the workflow turns into a warning. Only a failure of the script itself (an exit code above 1) fails the job.
6. **Two findings need a decision, recorded as `OQ-202`.** First, a test that needs AWT and GLFW in one JVM cannot run on macOS: `DesktopRendererParityTest` deadlocks in the first-thread JVM. Second, AWT tests that ask for a window larger than the screen fail where the window system keeps windows on the screen.

## Options considered

- A script and a manual workflow (chosen): the same steps on any Mac, and the part that needs no person on GitHub at no cost for a public repository.
- A blocking macOS job running the platform tests: refused. The hosted runner opens no GLFW window, so the job would be red for a reason of the runner.
- The checklist as a document only (the state before): every run written by hand.

## Consequences

- Positive consequences:
  - A run on any Mac is one command, with one folder of results.
  - The hosted runner gives the macOS findings that need neither a GPU nor a Retina display.
- Costs / constraints:
  - Hosted macOS runners can queue or not be available (two runs out of three on 2026-12-03).
  - A run takes about 40 minutes.
  - The OpenGL, Retina and gamepad parts still need a real Mac.
- Impact on modules and APIs: none (a script, a workflow, and the coverage agent configuration).
- Impact on tests and documentation (including Android/DEX compatibility): `roadmap.md` (the checklist names the script and the workflow), `decisions/README.md`. Android/DEX: none.

## Validation

Requested by the project owner on 2026-12-03; the agent details are reviewed in the pull request.
