# ADR-0513 — The Linux ARM64 job builds on BellSoft Liberica

- Status: ACCEPTED
- Date: 2026-12-24
- Decision makers: project owner (asked on 2026-12-24 to switch the Linux ARM64 job to Liberica, to see whether it gets past its Java setup), agent for the implementation
- Related requirements: `REQ-SUPPORT-001`
- Open questions resolved: none
- Supersedes / superseded by: the JDK of `architectures (linux-arm64)` in the table of decision 2 of [ADR-0394](0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md), and the sentence of its decision 1 that keeps Liberica for the 32-bit jobs only; the rest of ADR-0394 stands

## Context

The job `architectures (linux-arm64)` of `build.yml` runs on the runner `ubuntu-24.04-arm` and asked `actions/setup-java` for Eclipse Temurin 21 ([ADR-0394](0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md)). That runner holds no JDK 21 in its tool cache: the action resolves and downloads one through the Adoptium API at each run. The other jobs of the full tier find their Temurin on their runner and ask nothing.

On 2026-12-24 the Adoptium API answered `HTTP 403` with the page "API temporarily offline ... as a precaution while we investigate a security incident", and asked automation to pause its retries. The job failed in its step "Java and Maven", 11 seconds after its start, on two heads of the same pull request; "Build and tests" never ran. The job is blocking in the full tier ([ADR-0395](0395-ci-standard-and-full-build-tiers-the-daily-gate-and-linux-x86.md)): while the API is offline, no pull request of that tier passes `required (full)`, whatever it changes.

`build.yml` already takes BellSoft Liberica 21 for its two 32-bit jobs, through the inputs of the composite action `setup-build`.

## Decision

The job `architectures (linux-arm64)` asks for `distribution: liberica`, with the architecture of its runner (`aarch64`): the 64-bit BellSoft Liberica JDK 21. Its command, its runner, its tier and its blocking state do not change.

The other jobs keep their JDK: Temurin 21 where the runner holds it (`linux`, `desktop`, `android`, `architectures (windows-arm64)`), Temurin 25 for `jdk25`, the 32-bit Liberica 21 for `architectures (windows-x86)` and `architectures (linux-x86)`.

The packages are not concerned: `showcase-desktop.yml` and `editor-desktop.yml` keep the JDK they bundle for Linux ARM64 (Temurin 21), with its license and its source notice ([`../dependencies.md`](../dependencies.md)).

## Options considered

### Wait for the Adoptium API

Nothing to change, and the job gets one re-run when the API answers again. The length of the outage is not known, and the full tier stays closed meanwhile.

### Liberica for the Linux ARM64 job (chosen)

One word of the matrix. The distribution is already a dependency of the build, with the same license as every OpenJDK build (GPL-2.0-only WITH Classpath-exception-2.0). The job then proves the engine on a second 64-bit JDK vendor, and one job less depends on a single download service.

### Merge over the red job

Refused: a job that did not run its build proves nothing, and the rule that lets a job without a runner pass ([ADR-0399](0399-a-full-build-job-without-a-runner-is-optional.md)) names two jobs for a reason of GitHub, not this one.

## Consequences

- Positive consequences: the job no longer depends on the Adoptium API; a second vendor of a 64-bit JDK 21 builds and tests the engine.
- Costs / constraints: the job downloads its JDK from BellSoft at each run, as it downloaded it from Adoptium; an outage of that service stops it the same way.
- Impact on modules and APIs: none.
- Impact on tests and documentation (including Android/DEX compatibility): the table of the desktop systems in [`../testing.md`](../testing.md) and the JDK line of [`../dependencies.md`](../dependencies.md) name the JDK of the job; the comments of `build.yml` and of `setup-build` say why. No Android impact.

## Validation

Asked by the project owner on 2026-12-24.
