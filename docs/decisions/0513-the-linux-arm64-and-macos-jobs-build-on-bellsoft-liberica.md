# ADR-0513 — The Linux ARM64 and macOS jobs build on BellSoft Liberica

- Status: ACCEPTED
- Date: 2026-12-24
- Decision makers: project owner (asked on 2026-12-24 to switch the Linux ARM64 job to Liberica, to see whether it gets past its Java setup, then the macOS job as well), agent for the implementation
- Related requirements: `REQ-SUPPORT-001`
- Open questions resolved: none
- Supersedes / superseded by: for the build jobs only, the JDK of `architectures (linux-arm64)` in the table of decision 2 of [ADR-0394](0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md), the sentence of its decision 1 that keeps Liberica for the 32-bit jobs only, and the JDK of the CI jobs of Linux ARM64 and macOS ARM64 in the table of decision 6 of [ADR-0393](0393-java-21-for-the-whole-engine-and-its-desktop-systems.md); the rest of both records stands, the JDK of the packages included

## Context

Two jobs of `build.yml` run on a runner that holds no JDK 21 in its tool cache: `architectures (linux-arm64)` on `ubuntu-24.04-arm` and `desktop (macos-latest)`. Both asked `actions/setup-java` for Eclipse Temurin 21 ([ADR-0393](0393-java-21-for-the-whole-engine-and-its-desktop-systems.md), [ADR-0394](0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md)), which the action resolves and downloads through the Adoptium API at each run. The other jobs of the full tier find their Temurin on their runner and ask nothing.

On 2026-12-24 the Adoptium API answered `HTTP 403` with the page "API temporarily offline ... as a precaution while we investigate a security incident", and asked automation to pause its retries. Both jobs failed in their step "Java and Maven", seconds after their start; "Build and tests" never ran. The Linux ARM64 job is blocking in the full tier ([ADR-0395](0395-ci-standard-and-full-build-tiers-the-daily-gate-and-linux-x86.md)): while the API is offline, no pull request of that tier passes `required (full)`, whatever it changes. The macOS job that did not run its build counts as optional ([ADR-0399](0399-a-full-build-job-without-a-runner-is-optional.md)), so nothing is blocked, but macOS is then not built at all.

`build.yml` already takes BellSoft Liberica 21 for its two 32-bit jobs, through the inputs of the composite action `setup-build`.

## Decision

1. The job `architectures (linux-arm64)` asks for `distribution: liberica`, with the architecture of its runner (`aarch64`): the 64-bit BellSoft Liberica JDK 21.
2. The job `desktop (macos-latest)` asks for the same distribution, with the architecture of its runner; `desktop (windows-latest)`, whose runner holds Temurin 21, keeps it.
3. The command, the runner, the tier and the blocking state of both jobs do not change, nor the rule of the macOS job without a runner (ADR-0399).

The other jobs keep their JDK: Temurin 21 where the runner holds it (`linux`, `desktop (windows-latest)`, `android`, `architectures (windows-arm64)`), Temurin 25 for `jdk25`, the 32-bit Liberica 21 for `architectures (windows-x86)` and `architectures (linux-x86)`.

The packages are not concerned: `showcase-desktop.yml` and `editor-desktop.yml` keep the JDK they bundle for Linux ARM64 and for macOS (Temurin 21), with its license and its source notice ([`../dependencies.md`](../dependencies.md)).

## Options considered

### Wait for the Adoptium API

Nothing to change, and each job gets one re-run when the API answers again. The length of the outage is not known; the full tier stays closed meanwhile, and macOS unbuilt.

### Liberica for the two jobs (chosen)

One word of a matrix and one input of a step. The distribution is already a dependency of the build, with the same license as every OpenJDK build (GPL-2.0-only WITH Classpath-exception-2.0). The jobs then prove the engine on a second 64-bit JDK vendor, and two jobs less depend on a single download service.

### Merge over the red job

Refused for the Linux ARM64 job: a job that did not run its build proves nothing, and the rule that lets a job without a runner pass (ADR-0399) names two jobs for a reason of GitHub, not this one.

## Consequences

- Positive consequences: the two jobs no longer depend on the Adoptium API; a second vendor of a 64-bit JDK 21 builds and tests the engine, on Linux ARM64 and on macOS.
- Costs / constraints: each job downloads its JDK from BellSoft at each run, as it downloaded it from Adoptium; an outage of that service stops it the same way. The JDK that builds on these two systems is no longer the one their packages bundle.
- Impact on modules and APIs: none.
- Impact on tests and documentation (including Android/DEX compatibility): the table of the desktop systems in [`../testing.md`](../testing.md) and the JDK line of [`../dependencies.md`](../dependencies.md) name the JDK of the jobs; the comments of `build.yml` and of `setup-build` say why. No Android impact.

## Validation

Asked by the project owner on 2026-12-24, the Linux ARM64 job first, then the macOS job.
