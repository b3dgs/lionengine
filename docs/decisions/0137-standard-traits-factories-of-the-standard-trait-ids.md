# ADR-0137 — Standard traits batch 8: the factories of the standard trait ids

- Status: ACCEPTED
- Date: 2026-12-01
- Decision makers: project owner (answers of 2026-12-01 to the question round of the batch: a `FACTORY` constant per trait class, configuration parameters only, bit masks and width and height for `Collidable`); agent, under the delegation of the batch, for the details listed as such
- Related requirements: `REQ-RT-007`, `REQ-DEF-002`, `REQ-STD-007`, `REQ-STD-011`, `REQ-RT-006`, `REQ-DOC-001`, `REQ-DOC-002`
- Open questions resolved: none (`OQ-178` was resolved by ADR-0117)
- Supersedes / superseded by: none; implements [ADR-0117](0117-multicast-lock-holder-definition-file-batches-audio-background-pause-and-android-benchmark-device.md) decision 2 for `traits`, over the registry of [ADR-0134](0134-ecs-trait-factory-registry-and-object-definition-files.md) and the ids and parameter names of [ADR-0032](0032-definition-files-registry-ids-resource-providers-dependency-policy.md) decision 1 (all unchanged)

## Context

ADR-0134 gave `ecs` the trait factory registry (`TraitFactoryRegistry`, `TraitFactory<T>`, `TraitInitializer<T>`, `ObjectDefinition`) and left the standard factories to this batch, so that `ecs` depends on `core` only. ADR-0032 fixed the registry ids `lionengine:transformable`, `lionengine:movable`, `lionengine:gravity`, `lionengine:jumpable`, `lionengine:collidable` and `lionengine:lifetime`, and parameter names equal to the field names in lower camel case, in the units of ADR-0034. `standard-traits.md` gives the defaults and ranges of the fields.

## Decision

1. **Where (owner answer).** One `public static final TraitFactory<T> FACTORY` constant per trait class (`Transformable.FACTORY`, `Movable.FACTORY`, `Gravity.FACTORY`, `Jumpable.FACTORY`, `Collidable.FACTORY`, `Lifetime.FACTORY`), beside its `TYPE`. The game registers the ones it uses: `registry.register("lionengine:movable", movables, Movable.FACTORY)`. No class registers all six: a game picks a subset, and a game-defined trait follows the same shape. The registry ids are not constants of the engine; they are the ones of ADR-0032.
2. **Parameters (owner answer).** Configuration only. The runtime state (`Transformable` previous position, `Jumpable` `grounded`, jump held, coyote and buffer times remaining) is not a parameter: a file naming it fails with the unread-parameter error of ADR-0134. The previous position of a created `Transformable` is set equal to its position, so that an object created at a place is not interpolated from the origin.
3. **`Collidable` in JSON (owner answer).** `layer` and `mask` are `int` bit sets (`mask: -1` is `Collidable.ALL_LAYERS`; a value outside the `int` range is refused by the typed reader); the box is `width` and `height` (full size, as the fields), `offsetX` and `offsetY` of its center, `trigger` a boolean.
4. **Parameters and defaults (agent, from `standard-traits.md`).** Meters, m/s, m/s&sup2;, seconds, `double`; an integer is read as a `double`.

   | Id | Parameter | Default | Range |
   |---|---|---|---|
   | `lionengine:transformable` | `x`, `y` | `0` | any |
   | | `width`, `height` | `0` | at least `0` |
   | `lionengine:movable` | `velocityX`, `velocityY` | `0` | any |
   | | `maxSpeed` | no limit | at least `0` |
   | `lionengine:gravity` | `acceleration` | required | any (negative pulls down) |
   | | `terminalVelocity` | no limit | at least `0` |
   | `lionengine:jumpable` | `impulse` | required | at least `0` |
   | | `coyoteTime`, `jumpBuffer` | `Jumpable.DEFAULT_COYOTE_TIME`, `DEFAULT_JUMP_BUFFER` (`0.1`) | at least `0` |
   | | `cutFactor` | `Jumpable.DEFAULT_CUT_FACTOR` (`0.5`) | `[0, 1]` |
   | | `variableHeight` | `false` | boolean |
   | `lionengine:collidable` | `width`, `height` | required | at least `0` |
   | | `offsetX`, `offsetY` | `0` | any |
   | | `layer` | `Collidable.DEFAULT_LAYER` (`1`) | any `int` |
   | | `mask` | `Collidable.ALL_LAYERS` (`-1`) | any `int` |
   | | `trigger` | `false` | boolean |
   | `lionengine:lifetime` | `duration` | required | at least `0` |

   "No limit" is the reset state (`Double.POSITIVE_INFINITY`); a file cannot write infinity, so it omits the parameter. Every value is finite: the JSON reader of `core` refuses a number that overflows a `double`.
5. **Required parameters (agent, reversible).** `standard-traits.md` states no default for the `Gravity` acceleration, the `Jumpable` impulse, the `Collidable` box size and the `Lifetime` duration: a trait without them does nothing (a reset acceleration, impulse and size are `0`, a reset duration never expires), so a missing one is a `DefinitionException` naming the id and the parameter rather than a silent value. A later ADR may give them defaults.
6. **Errors (agent).** Ranges are checked at read time with `Configuration.createError(parameter, message)`, so the initializer never throws; the refusals of ADR-0134 are unchanged. Reading goes through a package-private `Parameters` helper of `traits`.
7. **Initializers (agent).** Each initializer captures the values read, calls the public setters of its trait and allocates nothing (`TraitFactoryContract.testCreateAllocatesNothing`, 1 KiB over 1,000 objects replaced per round). `Gravity` sets its terminal velocity before its acceleration.
8. **Dependencies (agent).** `traits` already depends on `ecs` and `core`; `Configuration` and the factory types are named in public signatures, which `TraitDependencyTest` allows (only `java.lang`, `core`, `ecs`, `physics` and `traits` types). No trait names a system, no cycle.
9. **Tests (agent).** `TransformableFactoryContractTest`, `MovableFactoryContractTest`, `GravityFactoryContractTest`, `JumpableFactoryContractTest`, `CollidableFactoryContractTest` and `LifetimeFactoryContractTest` bind the `TraitFactoryContract` of the `ecs` test JAR once each (every parameter, the defaults, an unknown parameter, a comment, each invalid parameter, a reusable definition, no allocation); `HeroDefinitionExampleTest` runs a hero and a spark created from files through the pipeline and compares the hero with the hand-built one of `LandingExample` step by step; the device test `TraitsTest.testStandardFactories` on API 21, its logic checked on the JVM by a temporary copy since the container has no emulator.
10. **Example (agent).** `HeroDefinitionExample` with the world `DefinedHero` (`examples.traits`): a platformer hero (a 0.5 m box, gravity, a jump impulse of 5 m/s with a variable height, a collision box) and a spark (`Lifetime` of 0.25 s) created from two `lionengine.object` files with the six factories; the hero falls and lands at the step of the hand-built hero, the spark is removed at the flush of its expiry step.

## Options considered

- **A (taken): a `FACTORY` constant per trait.** Parsing next to the trait; a game registers what it uses.
- B: one `StandardFactories.register(registry, storages...)`. One entry point, but one class that knows every trait and no subset.
- Runtime state readable: more freedom (save and restore) but lets a file contradict state the systems own (rejected by the owner).
- `Collidable` layers as arrays of bit indices, or the box as half extents: more readable or more physical, but diverging from the field names of ADR-0032 (rejected by the owner).

## Consequences

- Positive consequences: a platformer hero, an enemy or a bullet are described in data with the ready-made behaviors; every typo or invalid value is reported with its file position, id and parameter; creating from a read definition allocates nothing.
- Costs / constraints: a game registers each factory with its storage; the required parameters make a file longer than the reset state would.
- Impact on modules and APIs: `traits` gains six `FACTORY` constants and a package-private helper; no other signature changes; `ecs` and `core` unchanged.
- Impact on tests and documentation (including Android/DEX compatibility): the six contract bindings, `HeroDefinitionExampleTest`, `TraitsTest.testStandardFactories` (lambdas desugared by D8, no new Java API); `standard-traits.md`, `ecs.md`, `game-development-guide.md`, `api-index.md`, `interfaces.md`, `traceability.md`, `engine-features.md`, `roadmap.md`, `features/README.md`.

## Validation

Owner answers of 2026-12-01 for decisions 1 to 3; the rest decided by the agent under the delegation of the batch, reversible by a superseding ADR.
