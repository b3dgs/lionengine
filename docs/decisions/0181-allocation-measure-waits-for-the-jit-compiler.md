# ADR-0181 — The allocation measure waits for the JIT compiler before a result over the tolerance is final

- Status: ACCEPTED
- Date: 2026-12-05
- Decision makers: agent, for a change of test support code that no contract describes, reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none; completes the measure described in `testing.md` for [ADR-0030](0030-ecs-details-ids-flush-scheduling-collision-and-traits.md), whose body is unchanged

## Context

The `linux` job of `build.yml` failed in two attempts of the same run (the post-merge build of PR #1116, which touches neither module):

- `AwtFrameAllocationTest.testAlternatingAllocatesNothing`: 78,080 bytes over a tolerance of 4,096. The same figure is the allocation of Java2D while its drawing code is not compiled (about 96 bytes per drawn entry). Reproduced with six JVMs on two processors: 3 of 12 runs failed with exactly 78,080 bytes. The probe of the first round under the tolerance gave 720 frames on an idle machine and 1,560 to 3,460 frames on busy processors, while the test warms up for 3,000 frames plus at most 20 rounds of 20 frames. The compilation runs in the background and takes the time it gets, not a number of frames: a warm-up counted in rounds ends before the compiler does on a loaded runner.
- `ReplicationAllocationTest.testConditions`: the failing line was not the allocation but `assertTrue(presentationTick < snapshotTick)`, sampled at the last step of the measured round. Under loss and latency the newest snapshot can be older than the delay (0.1 s), and the presentation tick is then held at that snapshot; whether the last step falls in such a gap depends on how many rounds the warm-up ran, which depends on the JIT. Reproduced: 7 of 36 fresh JVMs failed with `presentation 48081.0 snapshot 48081`. The allocation measure itself was not at fault.

## Decision

1. **`AllocationMeasure`.** A measured result at or over the tolerance is not final while the JIT compiler works. The rounds go on, unmeasured, until the accumulated compilation time of the JVM (`CompilationMXBean`) has not moved for 200 ms, then the measure starts again (up to three rounds, the smallest kept over the whole call). The loop ends when a whole idle window passes with no compilation, so code that allocates by design pays 200 ms once; a hard limit of 30 s over the call ends it for a compiler that never rests. A JVM that does not report its compilation time behaves as before. The tolerance is not changed and no test is skipped.
2. **`ReplicationAllocationTest`.** The lag of the presentation tick behind the newest snapshot is recorded at each step of the round and asserted after the measure (it must be seen at least once in the round), as `AllocationMeasure` asks of a test that checks the results of its round.
3. **The baselines of the composition tests.** Waiting for the compiler made the baseline of `ViewsTest.testNoAllocation` and `WorldSceneTest.testNoAllocation` (the view transforms read from the cameras alone) measure 0 bytes, the compiler replacing a transform that stays in the method by scalars, while the transforms of the rendering stay in the frames: 160,000 and 80,000 bytes against a baseline of 0. Until then both rounds were measured before the compilation and equal, a comparison that depended on the compiler. The baseline now keeps its transform in an array, as the rendering does.
4. **Not changed.** The warm-up rules (three rounds in a row without allocation, at most 20 rounds), the tolerances and the tests that keep their own copy of the measure (`NetworkAllocationTest`, `SessionAllocationTest`, `TransportAllocationTest`, `CameraAllocationTest`, `ShapeQueryContract`).

## Options considered

### Option A (taken)

Wait for the compiler, with a bounded idle window. The measure follows what the compiler does, not a guess of its speed.

### Option B

A larger fixed warm-up in each test: it moves the failure to a slower runner and costs time on every run.

### Option C

A larger tolerance: it hides a real allocation of the same size.

## Consequences

- Positive consequences: a late compilation on a loaded runner no longer fails an allocation test; a code that allocates in each step still fails.
- Costs / constraints: a test whose result stays over the tolerance, which then fails, takes at least 200 ms more; the compilation time counter has a resolution of a millisecond and moves when a compilation ends, so a single compilation longer than the idle window can still end the wait early (the next idle window then sees it end and measures again).
- Impact on modules and APIs: test code only (`AllocationMeasure` of the `core` test JAR, package-private `Jit`).
- Impact on tests and documentation (including Android/DEX compatibility): `AllocationMeasureTest` (a compilation after the warm-up, an idle compiler, a compiler that never rests), `ReplicationAllocationTest`, `ViewsTest`, `WorldSceneTest`; `testing.md`; no Android concern.

## Validation

`AwtFrameAllocationTest`: 3 of 12 failures before, 0 of 24 after, under the same load (six JVMs on two processors). `ReplicationAllocationTest`: 7 of 36 fresh JVMs failing before on `testConditions`, 0 of 18 after, six at a time on four processors.
