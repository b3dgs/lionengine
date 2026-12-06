# ADR-0214 — Particle definition files `lionengine.particles` and their loader

- Status: ACCEPTED
- Date: 2026-12-06
- Decision makers: the owner (answers of 2026-12-06 to the two questions of the batch session: the recommended option of each, builder names and a static loader); decisions 3 to 8 are the details chosen by the agent in batch 2 of [`../features/particles.md`](../features/particles.md), reviewed in its pull request
- Related requirements: `REQ-PART-004`; keeps `REQ-DEF-001`, `REQ-DEF-002`
- Open questions resolved: none (the two points below were asked and answered in the batch session)
- Supersedes / superseded by: none; completes [ADR-0211](0211-particle-emitters-in-graphics.md) (decision 4, batch 2) and applies [ADR-0032](0032-definition-files-registry-ids-resource-providers-dependency-policy.md) (strict fields, errors by file, line and path) unchanged

## Context

Batch 1 of the particles feature built a definition in code only. `REQ-PART-004` asks for definition files of format `lionengine.particles`, every field of the builder optional with its default, each mistake reported with the file, the line and the field. [`features/particles.md`](../features/particles.md) leaves the field names and the loader signature to this batch.

## Decision

1. **Field names and shapes.** One member per method of `ParticleDefinitionBuilder`, in its words. A ranged value is a number (a range of one value) or `[min, max]`; a color is `"#RRGGBB"`; an enumeration value is its constant name, in upper case (`"CIRCLE"`, `"LIFE"`, `"QUAD_OUT"`, `"ADDITIVE"`); the groups are objects. The members: `rate`; `area` {`shape`, `width`, `height`}; `direction` {`angle`, `spread`}; `speed`; `life`; `gravity` `[x, y]`; `drag`; `size` {`start`, `end`}; `color` {`start`, `end`}; `opacity` {`start`, `end`}; `easing`; `rotation` {`start`, `spin`}; `frames` {`first`, `last`, `choice`}; `blend`; and `comment` at any level (ADR-0032). `format` is `lionengine.particles`, `version` is `1`.
2. **Loader shape.** `ParticleLoader.load(Resources, ResourceKey)` and `load(Resources, ResourceKey, JsonReader)` (limits of the reader), static, returning the immutable `ParticleDefinition`; the constants `FORMAT` and `VERSION`. No instance: a definition is a plain value, with no group or cache to own (unlike `SheetLoader`, which adds a sheet to a `SheetGroup`). Any thread.

Details chosen by the batch, within the page and ADR-0032:

3. **Defaults.** A member missing, at any level, keeps the default of the builder: a file with the header alone is `new ParticleDefinitionBuilder().build()`, and a member missing from a group keeps its own default (an `area` without `width` has a width of `0`).
4. **Values the builder refuses.** The builder stays the one place of the rules: the loader reads the members of a group, then calls the builder method, and an `IllegalArgumentException` becomes a `DefinitionException` located at the member that holds the value (the group object for a group, so a negative `area.width` is reported at `$.area`, field `area`), the refusal being its cause. A wrong kind or an unknown name is reported at the faulty value itself (`$.area.shape`, field `area.shape`). A range given as an array must hold exactly two numbers, in order.
5. **Error contents.** The message and the getters give the file, the line, the column, the JSON path and the field, the field being written with the dotted names of its groups (`size.end`). An unknown member is reported at its value, as `Configuration.checkAllRead()` does, with the message `Unknown field`, in every group; a missing or unknown `format` or `version` is checked first, by `Configuration.checkFormat`.
6. **Numbers.** A member that expects a real number accepts an integer or a real; `frames.first` and `frames.last` accept an integer only. A color has no alpha: `#AARRGGBB` is refused (the opacity is its own member).
7. **Names are exact.** An enumeration name is matched exactly, so `"linear"` is refused; the message lists the names of the type.
8. **Tests and example.** `ParticleLoaderTest` (a file with every field equals the definition built in code, the defaults, partial groups, each refusal with its path and field, the cause, the lines, the header, a document that is not an object, the limit of the reader, the resource errors); the headless example `ParticleLoaderExample` reads a sparks file equal to `ParticleExample.sparkDefinition()` and reports a broken one, its test `ParticleLoaderExampleTest`. Using the files in a showcase game is batch 3.

## Options considered

- Field names: (A, taken) the builder names; (B) flat names (`sizeStart`, `colorEnd`, ...): no nested object, but more and longer names, and a second vocabulary beside the builder.
- Loader: (A, taken) a static `load`; (B) an instance holding the `Resources` like `SheetLoader`: a stateless object kept for nothing.

## Consequences

- Positive consequences: a game changes its effects without touching the code; the same vocabulary in the code and in the files; every mistake is found at load time, with its position.
- Costs / constraints: a refusal of the builder on a group is located at the group, not at the member inside it; two package-private helpers (`ParticleFields`, `ParticleDefinitionFile`) beside the public loader.
- Impact on modules and APIs: `graphics` gains one public type, `ParticleLoader`; no dependency changes (`graphics` already depends on `core` for `JsonReader` and `DefinitionException`, and on `resources`).
- Impact on tests and documentation (including Android/DEX compatibility): nothing new to verify for Android (the JSON reader of `core`, `String` and arrays); [`features/particles.md`](../features/particles.md), [`api-index.md`](../api-index.md), [`traceability.md`](../traceability.md), [`engine-features.md`](../engine-features.md).

## Validation

Accepted by the owner on 2026-12-06 (answers to the two questions of the batch session). `ParticleLoaderTest` and `ParticleLoaderExampleTest`.
