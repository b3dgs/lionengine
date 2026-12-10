# ADR-0339 — Schema constraints: list counts, number or range values, color keys, opaque colors, cross-member checks and optional numbers

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: project owner (decision of 2026-12-10: extend the parameter schemas once, before migrating the other modules, through a new ADR; choice "run the ADR-0339 batch first"); agent, for the design details, reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-EDIT-002`, `REQ-DEF-002`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0338](0338-map-parameters-and-alternatives-in-schemas.md) decision 2, "Refusals" (the parameter named when two alternatives are present); amends [ADR-0331](0331-parameter-schemas-of-definition-factories.md) decision 2 (new types and constraints); the rest of both ADRs stands

## Context

Batch 3 of [`../features/parameter-schemas.md`](../features/parameter-schemas.md) migrated the sprite sheet and particle formats of `graphics` and found what the schemas of [ADR-0331](0331-parameter-schemas-of-definition-factories.md) and [ADR-0338](0338-map-parameters-and-alternatives-in-schemas.md) cannot state, each kept in code beside the declaration:

- a list with a minimum count (`frames`: one frame at least), an exact count (`gravity`: two numbers) or the count of another list (`frameDurations`: one per frame);
- a value that is a number or an array of two numbers `[min, max]` (the speed, life, size, rotation and spin of a particle);
- a map that allows a `comment` member (the `animations` and `templates` of a sheet), and a map whose keys are colors (the key colors of a template);
- a color without alpha (`#RRGGBB` only, the particle colors);
- a number not below another number of the same object (`frames.last` not before `frames.first`);
- an optional number whose absence has a meaning (the `columns` and `rows` of a sheet, derived from the image when absent, refused when written `0`), and a default that depends on other values (the pivot, the center of the cell);
- the members of a group named with their path in the errors (`size.start`, pinned by `ParticleLoaderTest`).

Batch 3 also settled, by an owner decision of 2026-12-10 (option A), the parameter named when two alternatives are present, which ADR-0338 decision 2 stated otherwise.

## Decision

1. **Two alternatives present** (supersedes in part ADR-0338 decision 2, "Refusals"). Members of two alternatives are refused, located at the first member found of the second alternative, naming that member as the parameter; the message still lists every member found. No alternative present in a required group is refused at the object, naming the group as the parameter. This is what batch 3 implemented (owner decision of 2026-12-10, option A).
2. **List counts.** A list may declare a minimum count, a maximum count (equal for an exact count), and "as many elements as another list member of the same object". A list of another count is refused at the list, naming it; for "as many as", only when both lists are present, the message giving both counts. The declaration of "as many as" names a list of the same schema; it is a check of a member, not of a list nested in a list.
3. **A number or a range.** A number parameter may accept a number, or an array of two numbers `[min, max]` with `min <= max`. It is read as a list of two numbers, the minimum then the maximum, a single number giving the same value twice. Its unit and its bounds apply to both numbers, each refused at its own value; an array of another size, or not of numbers, is refused at the array; a minimum above the maximum is refused at the array. Its default is a range of two ordered numbers.
4. **Maps.**
   - **Comment.** A map declares whether a member named `comment` is skipped, as a comment, or is an entry. The default stays an entry (ADR-0338 decision 1): only a map that declares it skips `comment`.
   - **Color keys.** A map may be keyed by colors, `#RRGGBB` (opaque) or `#AARRGGBB`, in any letter case. A key is given to the reader as `#AARRGGBB` in capitals. A key that is not a color is refused at its entry, naming the key as written; two keys of the same color written differently (in another letter case, with and without their opaque alpha) are refused at the second entry, naming it as written.
5. **Opaque colors.** A color parameter may be declared opaque: only `#RRGGBB` is accepted, read as `0xFFRRGGBB`; `#AARRGGBB` is refused at the value. Its default is opaque.
6. **Not below another number.** A number may be declared not below another number of the same schema, of the same type. It is refused at its own value, naming it, when it is below the other, which is the value written, or the default of the other when the other is absent. Both are members of the same object: this is not a check across objects.
7. **Optional members without default.** A parameter of any type may be declared optional without a default: a missing member reads `null` through `read`, and a factory asks whether it is written with a presence test before reading a primitive value (`readInt`, `readDouble`), which refuses a missing member that has no default. The range of a number written is checked as usual, so an optional count may have the minimum `1` with its absence meaning "derived". A default that depends on other values (the pivot at the center of the cell) is the factory's rule, stated in the description of the parameter, the parameter being optional without default.
8. **Dotted names of a group** (a design detail of the agent, needed by the unchanged tests of the particle file). A nested object may declare that the errors about its members name them with their path from the parent (`size.start`), not with their own name alone. It changes no file and no location, only the parameter an error names.
9. **Names in `core`** (proposed by the agent, reviewed in the pull request): on `ParameterBuilder`, `minCount(int)`, `maxCount(int)`, `sameCount(list)`, `orRange()` (the type `Parameter.Type.RANGE`), `skipComment()`, the key kind `Parameter.Type.COLOR` of `map`, `opaque()`, `notBelow(number)`, `optional()` and `dottedNames()`; on `Parameter`, `isPresent(configuration)` and the getters `getMinCount()`, `getMaxCount()`, `getSameCount()`, `getNotBelow()`, `isOpaque()`, `isCommentSkipped()`, `hasDottedNames()`, so that an editor shows each constraint.
10. **Completeness suite** ([ADR-0331](0331-parameter-schemas-of-definition-factories.md) decision 6). Check 1 writes a valid value for each constraint: a list with its minimum count (one element when it has none, within its maximum), a list of "as many as" with the count of the other, a range as an array of two numbers in one variant and as a single number in the next, a number not below another raised to the value of the other, an opaque color `#RRGGBB`, a map keyed by colors with a color key, and a `comment` member in a map that skips it. Check 3 also checks that a default holds the count, the order of a range and the opacity declared. Checks 2 and 3 are otherwise unchanged.

## Options considered

### A: extend the schemas once, before migrating the other modules (chosen)

Every constraint of batch 3 is declared once and shown by an editor; the sheet and particle formats read through their declarations; the next batches (`ui`, `tilemap`, `input-api`) find the same constraints ready. Cost: more declarations in `core` and in the suite, at one time.

### B: keep each constraint in the code of its factory

No change to `core`. Rejected by the owner: the editor cannot see a check kept in code, and every batch would repeat the workarounds of batch 3.

### C: add each constraint when a batch needs it

Smaller steps. Rejected by the owner: each batch would need its own ADR and touch `core`, and two batches running in parallel would both edit it.

### D (for decision 3): a separate range type holding two parameters, `min` and `max`

A range would be an object `{"min": 1, "max": 2}`. Rejected: it changes the definition files, against [ADR-0331](0331-parameter-schemas-of-definition-factories.md) decision 7.

### E (for decision 7): a default outside the range, or a `NaN` default meaning "absent"

Rejected: the default would not hold its range (check 3 of the suite), and a sentinel value hides the absence an editor must show.

## Consequences

- **Positive consequences:**
  - the sheet and particle formats read through their parameters, with the suite bound on both; the workarounds of batch 3 (the double reading of `columns` and `rows`, the `NaN` pivot, the key colors checked in code, the hand reading of `animations` and `templates`, the count checks of `frames` and `frameDurations`, the field reader of the particle file) are removed;
  - an editor shows the counts, the ranges, the color kinds and the cross-member checks from the declaration.
- **Costs / constraints:**
  - a factory reads an optional member without default with a presence test before a primitive read;
  - a number or a range is read boxed, as a list, when a definition is read, never per frame;
  - the checks of `ParticleDefinitionBuilder` across the members of a group (the area, the direction, the opacity, the frames) and of the drag stay the builder's, so that their errors keep the location of the group and the refusal as cause pinned by `ParticleLoaderTest`: those members are read by the name of their declared parameter, and their ranges and the "not below" of `frames.last` are declared for the editor.
- **Impact on modules and APIs:**
  - `core`: the methods of decision 9; the type `Parameter.Type.RANGE`; a primitive read of a missing member without default throws `IllegalStateException`; `SchemaContract` writes the constraints (test JAR, with the constant `OPAQUE_COLOR`);
  - `graphics`: package-private changes only; `ParticleFields` is removed; `ParticleSchemaContractTest` binds the suite on the particle format.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - unit tests of each constraint and each refusal, with file, line, column, path and parameter; new cases of `SchemaContractTest`;
  - no new Java API beyond those `core` already uses (`String.format` with `Locale.ROOT`, `Long.parseLong`), at the shared Java 21 level.

## Validation

Decided by the owner on 2026-12-10 ("run the ADR-0339 batch first"); the design details are the agent's, reviewed in the pull request of the batch.
