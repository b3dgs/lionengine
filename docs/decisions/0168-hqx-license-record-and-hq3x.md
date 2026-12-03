# ADR-0168 — The hqx license record, and `HQ3X` beside `HQ2X`

- Status: ACCEPTED
- Date: 2026-12-03
- Decision makers: project owner (answer of 2026-12-03: write the license record of `HQ2X` from the `hqx` code, and add `HQ3X`); agent, for the details marked "agent", reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-FILTER-001`, `REQ-FILTER-004`
- Open questions resolved: none (the license check that ADR-0025 decision 1 asked for, under the resolved `OQ-148`, is recorded here)
- Supersedes / superseded by: completes [ADR-0025](0025-filter-implementation-shaders-and-display-settings.md) decision 1 and [ADR-0033](0033-media-defaults-module-names-filters-graphics-data-audio.md) (the `HQ2X` license record); extends [ADR-0002](0002-display-modes-resolution-and-output-filtering.md) (the standard identifiers) with `HQ3X`

## Context

`HQ2X` ships only after the license of the algorithm and of any reference implementation is checked and recorded (ADR-0025 decision 1). Until then `Scale2x` stands in for it (ADR-0063, ADR-0144). The algorithm description of hqx (Maxim Stepin, 2003) gives the method:

- each of the 8 neighbours of a pixel is compared to it in the YUV color space, against a threshold;
- the 8 "close" or "distant" results form a pattern from 0 to 255;
- the pattern selects the rule that blends the pixel with its neighbours into the output block.

The 256 rules themselves are published only as code. In the `hqx` project, they are a literal `switch` over the patterns in `src/hq2x.c` and `src/hq3x.c`; no description or generator exists. An implementation therefore ports that table, which makes it ported code in the sense of ADR-0033.

Checked on 2026-12-03 in [github.com/grom358/hqx](https://github.com/grom358/hqx):

- the headers of `src/hq2x.c` and `src/hq3x.c` read "Copyright (C) 2003 Maxim Stepin" and "Copyright (C) 2010 Cameron Zemek";
- both headers say "GNU Lesser General Public License ... version 2.1 of the License, or (at your option) any later version";
- `COPYING` is the GNU Lesser General Public License, version 2.1, February 1999.

[`../dependencies.md`](../dependencies.md) lists LGPL-2.1-or-later among the licenses compatible with the engine.

## Decision

1. **License record (owner).** The interpolation rules of `HQ2X` and `HQ3X` may be ported from `src/hq2x.c` and `src/hq3x.c` of `hqx`, LGPL-2.1-or-later. The port is recorded in the table "Ported code and algorithms" of [`../dependencies.md`](../dependencies.md). The YUV comparison and its threshold are written from the published description.
2. **Notices of the ported code (agent).** A Java or GLSL file that holds ported rules starts with the engine's license header, as every source file does. Its class Javadoc (or the comment opening the shader) then names the origin: "interpolation rules ported from hqx (`src/hq2x.c` or `src/hq3x.c`), Copyright (C) 2003 Maxim Stepin, Copyright (C) 2010 Cameron Zemek, LGPL-2.1-or-later". This keeps the copyright notices that the LGPL requires. The `NOTICE` or third-party list of the release, if the project has one, names hqx too.
3. **`HQ3X` (owner).** `HQ3X` becomes a standard scaling identifier beside `HQ2X` (`REQ-FILTER-001`), with the 3x rules of hqx. It is implemented on `render-awt` (CPU) and `render-opengl` (GPU, desktop and Android) in the same batch as the real `HQ2X`.
4. **Left to the batch (agent).** [`../features/output-filtering.md`](../features/output-filtering.md) batch 4 proposes these points, and the owner answers them in its question round:
   - the identifier of `HQ3X` and its place in the fallback order;
   - what `HQ2X` and `HQ3X` draw below their scale (under 2 and under 3);
   - the form of the 256 rules on the GPU (a lookup texture or code);
   - the threshold values.

## Options considered

- Port the rules from `hqx`, recorded (chosen): the rules exist only as code, and LGPL-2.1-or-later is compatible.
- Rewrite the rules from the description alone: not possible, since no description of the 256 rules exists.
- Keep `Scale2x` as the stand-in: no license question, but not the look `HQ2X` names.
- Another reference implementation: some ports say "public domain" or GPL, with a less clear origin. The `hqx` code carries the original author's notice.

## Consequences

- Positive consequences: the real `HQ2X` and `HQ3X` can be written; the last waiting part of output-filtering batch 4 becomes a normal batch.
- Costs / constraints:
  - Ported files carry the hqx notices (decision 2).
  - `HQ3X` is a new public identifier, with its fallback and tests on every backend.
  - The 3x table (about 120 case groups) is larger than the 2x one.
- Impact on modules and APIs: `render-api` (`OutputFilter.HQ3X`, its fallback), `render-awt`, `render-opengl`; done by output-filtering batch 4.
- Impact on tests and documentation (including Android/DEX compatibility):
  - Documents: `dependencies.md` (the record), `requirements.md` (`REQ-FILTER-001`, `REQ-FILTER-004`), `features/output-filtering.md` (batch 4), `features/README.md` (next batch).
  - Android/DEX: ported code in shared modules uses no new JDK API; the batch checks it as usual.

## Validation

Approved by the project owner on 2026-12-03 ("write the HQ2X license record and batch prompt, and also add HQ3X").
