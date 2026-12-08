# ADR-0280 — The line-scroll budget counts the edge fill in its reference

- Status: ACCEPTED
- Date: 2026-12-08
- Decision makers: the owner (answer of 2026-12-08 to the question round of the fix of the line-scroll budget, once the cost of each part of the stage was measured), reviewed in the pull request of the fix
- Related requirements: `REQ-RASTER-002`; kept: `REQ-PERF-001`
- Open questions resolved: none; opened: none
- Supersedes / superseded by: amends, in part, decision 9 of [ADR-0259](0259-perspective-floor-batch-2-the-line-entry-and-the-line-scroll-in-render-awt-their-contract-and-their-benchmark.md), its line-scroll item: what the stage without source rows is measured against

## Context

[ADR-0259](0259-perspective-floor-batch-2-the-line-entry-and-the-line-scroll-in-render-awt-their-contract-and-their-benchmark.md) decision 9 measures a line-scroll stage over 640 by 360 pixels, every line shifted by its own offset of 1 to 12 pixels, against one row copy per line and nothing else: the move in place of the part of each row that stays. The comparison is asserted with a miss beyond 20 %. In the 4-processor cloud container the stage cost 1.02 to 1.07 of that reference. In the trend job of the CI (`benchmark.yml`, GitHub's `ubuntu-latest` runner) the ratio measured 1.18, then 1.20 and 1.23, two misses, while the ratio with source rows and the budgets of the plane passed.

The stage also does what [`../features/raster-effects.md`](../features/raster-effects.md) ("Line scroll", "Result") and `REQ-RASTER-002` require and the reference leaves out: the columns uncovered by a shift repeat the edge pixel of the line. Before the stage moves its lines, it reads the source row of each line once to know whether a line shows another one, and for each line it reads the start and the step.

Each part was timed alone by a probe, not kept in the repository, in the container and on the runner (three runs of the benchmark workflow on a throwaway branch, the best of 9 interleaved rounds of 400 frames, paired ratios against the reference), the edge fill written as in the stage:

| Part, against the reference row moves | Container (Intel Xeon, 2.1 GHz) | Runner, AMD EPYC 9V74 (Zen 4) | Runner, AMD EPYC 7763 (Zen 3) |
|---|---|---|---|
| Row moves alone | 17.4 µs | 12 to 21 µs | 21 to 22 µs |
| Table reads (start and step of each line) | 0.98 to 1.04 | 1.01 to 1.04 | not measured |
| Scan of the source rows | 0.1 µs (0.6 %) | 0.1 µs (0.5 %) | not measured |
| Row moves and edge fill | 0.99 to 1.03 | 1.05 to 1.12 | 1.10 to 1.12 |
| The stage | 0.99 to 1.09 | 1.07 to 1.18 | 1.11 to 1.18 |
| The stage, against row moves and edge fill | 1.01 to 1.03 | about 1.03 to 1.10 (from the two rows above, run by run) | 1.01 to 1.02 |

In the container the copies are bound by memory and hide each extra part. On the runner the row copies are faster and the edge fill shows: 5 to 12 % of the reference. Writing the fill another way did not change its cost: `Arrays.fill`, stores unrolled by blocks of 4 and 8, a second pass after all the moves, the lines in reverse order, or the fill of a line deferred until after the copy of the next line all cost 6 to 14 % more than the moves alone on the Zen 4 runner. Moving the fields of the stage into locals and its line loop into one method measured 1.005 to 1.062 against row moves and edge fill on the Zen 3 runner, the stage as it is 1.005 to 1.020: no gain, so the stage is left as it is. Even a stage with no cost beyond its required work would sit at 1.05 to 1.12 of the old reference. Within the same runner model, the benchmark measured that ratio from 1.10 to 1.27 from one run to the next. The 20 % margin cannot hold reliably on the old reference.

## Decision

1. **Reference of the line scroll (owner).** Without source rows, a line-scroll stage is measured against the least work the shift of a line asks under `REQ-RASTER-002`. For each line, the move in place of the part of the row that stays, then the fill of the columns it uncovers with the edge pixel of the row, in a plain loop. This is the work of the stage without its table reads and its scan. The budget of [`../features/raster-effects.md`](../features/raster-effects.md) becomes: a line scroll costs no more than one row copy and one edge fill per shifted line, and one copy of the viewport when source rows are given.
2. **Kept.** The comparison with source rows (one copy of the frame and one row copy per line from it, in the arrays the stage uses), the margin of the other benchmarks of the renderer (a miss beyond 20 %), the 9 interleaved rounds of 400 frames, each round by its median, the paired ratios, the run without coverage instrumentation and the code of `AwtLineScroll`: the pixels and the allocations do not change.
3. **Measured.** The numbers of the container and of the runner are recorded in [`../features/raster-effects.md`](../features/raster-effects.md), "Budgets".

## Options considered

### Count the edge fill in the reference (chosen by the owner)

The reference does the work the requirement asks and nothing more, so the comparison measures what the stage adds: its reads of the table and its branches. Costs: the reference no longer is a single row copy, and the budget sentence changes in the feature page and in `testing.md`.

### Make the stage cheaper, the reference and the budget unchanged

Rejected: the fill alone costs 5 to 12 % on the runner however it is written, and a stage with no cost beyond its required work would sit at 1.05 to 1.12 of the old reference, against runs measured up to 1.27. It would keep missing on the faster runners.

### A margin of its own for this comparison

Rejected: a wider margin (35 %, for example) hides the cost of the fill instead of measuring it, and would also hide what the stage adds beyond it.

## Consequences

- Positive consequences: the comparison measures the overhead of the stage, about 1.01 to 1.10 on the runner, within the 20 % margin with room for the variation of a shared machine.
- Costs / constraints: the trend of the column "Line scroll / row moves, paired" changes basis at this commit; its earlier points are against the row moves alone.
- Impact on modules and APIs: none; `AwtLineScroll` unchanged.
- Impact on tests and documentation (including Android/DEX compatibility): `AwtLinesBenchmarkTest` (its reference `moves`, its Javadoc and its report, whose first column becomes "Row moves and edge fills in place"); [`../features/raster-effects.md`](../features/raster-effects.md) "Budgets"; the line-scroll sentence of the paragraph "AWT plane and line scroll" of [`../testing.md`](../testing.md) is changed in a separate change once the batch that holds that section has merged. No Android impact: a desktop benchmark.

## Validation

Owner answer of 2026-12-08 to the question round of the fix (the reference counts the edge fill); reviewed in the pull request of the fix.
