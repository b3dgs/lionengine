# ADR-0338 — Map parameters and groups of alternatives in parameter schemas

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: project owner (decision of 2026-12-10: add a map type and an either/or group to the parameter schemas, through a new ADR amending ADR-0331 decision 2, before migrating the other modules; choice "add the map and either/or types first"); agent, for the design details, reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-EDIT-002`, `REQ-DEF-002`, `REQ-DEF-003`
- Open questions resolved: none
- Supersedes / superseded by: amends [ADR-0331](0331-parameter-schemas-of-definition-factories.md) decision 2 (the types a parameter declares); the rest of ADR-0331 stands

## Context

[ADR-0331](0331-parameter-schemas-of-definition-factories.md) decision 2 lists the types a parameter declares: integer, long, real, boolean, text, one of a list, resource key, registry id, color, a nested object of another schema, a list of one type. Batch 1 of [`../features/parameter-schemas.md`](../features/parameter-schemas.md) implemented them and found two gaps before the other modules are migrated:

- **Objects keyed by data.** Some members are objects whose keys are values, not declared names: the `traits` of an object definition, keyed by trait registry ids, each value read by the factory of its id; the animations of a sprite sheet, keyed by name (batch 3, `graphics`); the bindings of an input file, keyed by action (batch 8, `input-api`). A schema cannot describe them: batch 1 kept the root schema of `lionengine.object` private and read the keys of `traits` by name, behind an empty nested schema.
- **Members that exclude each other.** A shape is a radius, or a width and a height, never both. Declared as separate optional parameters, the schema tells neither an editor nor a JSON Schema that exactly one of the two sets is expected, and each factory checks it in code, with its own message.

## Decision

1. **A map parameter.** A parameter may be a map: a JSON object whose keys are data.
   - **Kind of its keys:** free text, a registry id (`namespace:name`, `REQ-DEF-003`), or one of a list of keys.
   - **Value type:** one type for every entry, any parameter type: a number with its unit and range, a text, a choice, a nested object of a schema, a list, another map.
   - **Registered objects.** The value of a map keyed by registry ids may instead be a registered object: the parameter object of its key, whose schema is the one the registry of the format gives for that id (the traits of an object definition). It has no fixed schema, so it is only the value of a map keyed by registry ids.
   - **Reading.** The value read is an unmodifiable map in file order. Every member of the object is an entry, a member named `comment` included: the keys are data, so a map has no comment member. A key that is not of its kind and an invalid value are refused with a `DefinitionException` located at the value of the entry, naming its key as the parameter. For a map of registered objects, an invalid key is refused naming it as the registry id, as a registry refuses an invalid id. A map that is not an object is refused naming the map.
   - **Default:** a map is required, or optional with a default: none (`null`) or an immutable map, empty for a map of objects.
   - **Entry count.** No minimum or maximum count is declared: no format of the migration needs one; a later ADR adds it when one does.
2. **A group of alternatives.** A schema may group some of its parameters in an either/or group: named alternatives, each a set of members of the schema.
   - **Presence.** An alternative is present when at least one of its members is. Exactly one alternative is present in an object; a group declared optional allows none.
   - **Refusals.** Members of two alternatives are refused, located at the first member found of the second alternative and naming every member found; no alternative in a required group is refused, located at the object and naming the alternatives. The error names the group as its parameter.
   - **Reading.** The factory first reads which alternative is present: its index in declaration order, `-1` for none in an optional group. It then reads the members of that alternative only, through their parameters. A member declared required is required when its alternative is present. The members of the other alternatives are absent, so an unread member stays an error (`REQ-DEF-002`).
   - **Declaration.** A group has a name, unique among the groups of its schema (it names the group in an editor and in the errors, not a member), a short English description and at least two alternatives, each with a name unique in the group and at least one member. A parameter belongs to one alternative of one group at most.
3. **Names in `core`** (proposed by the agent, reviewed in the pull request):
   - the map: `ParameterBuilder.map(Parameter.Type keys, String... choices)` turns a declaration into a map whose values are of the type declared so far, like `list()`; the keys are `Parameter.Type.TEXT`, `REGISTRY_ID` or `CHOICE` with the accepted keys; the new type `Parameter.Type.MAP`; `Parameter.getKey()` describes the key (its type and accepted keys) and `getElement()` the value; `Schema.registeredObject(name)` starts a registered object, `getSchema()` of which is `null`;
   - the group: the class `Alternatives`, started by `Schema.alternatives(name)`, described by `description(text)` and `alternative(name, members...)`, ended by `required()` or `optional()`, read by `read(configuration)`; `Schema.getAlternativesCount()` and `getAlternatives(index)` give the groups to an editor.
4. **Completeness suite** ([ADR-0331](0331-parameter-schemas-of-definition-factories.md) decision 6). The suite writes a map with one entry, its key made from its kind (a fixed text, a fixed registry id, the first accepted key), none for a map of registered objects, whose schema only its registry knows. It runs checks 1 and 2 once per variant: variant `n` writes the alternative `n` of each group (its last one for a group with fewer), so the first variant writes the first alternative and every alternative is written once at least. Check 2 still sees the names read inside map entries and alternatives; check 3 checks the values and keys of a map default.
5. **First use: `lionengine.object`.** The `traits` member of `ObjectDefinition` becomes a map keyed by registry ids of registered objects; each value is read by the factory of its id, through its schema when it has one, by name otherwise. The files, the objects created and the error locations stay those of before; a `comment` key in `traits` stays refused, as an invalid registry id. Batches 3 (animations by name) and 8 (bindings by action) declare their maps the same way.

## Options considered

### A: a map type and a group of alternatives in the schemas (chosen)

The formats of the migration are described whole; an editor, its checks and the JSON Schema export read the keys and the alternatives from the declaration. Cost: two more concepts in `core`, and the suite learns them.

### B: keep the maps private and check exclusive members in code

No change to the schemas. Rejected by the owner: the root of `lionengine.object`, the animations and the bindings could not be described, and each factory would keep its own exclusivity check, which the editor cannot see.

### C: one schema per registry id inside the map declaration

The map of traits would list the schema of every id. Rejected: the ids are registered at run time by the game, after the static declaration of the format; the registry already gives the schema of each id.

### D: alternatives as separate schemas (a nested object per alternative)

Each alternative would be a nested object (`"circle": {"radius": 1}`). Rejected: it changes the definition files, against [ADR-0331](0331-parameter-schemas-of-definition-factories.md) decision 7.

## Consequences

- **Positive consequences:**
  - the object definition, the animations and the bindings can be described by their schemas;
  - exclusive members are declared once, checked with one message and shown as one choice by an editor.
- **Costs / constraints:**
  - a factory with alternatives reads the group before the members;
  - a key named `comment` is an entry of a map, not a comment;
  - a parameter object per map key and per group, allocated at startup, never per frame; reading a map allocates its result once, when the definition is read.
- **Impact on modules and APIs:**
  - `core`: `Alternatives`; `Schema.registeredObject`, `alternatives`, `getAlternativesCount`, `getAlternatives`; `ParameterBuilder.map`; `Parameter.getKey`; `Parameter.Type.MAP`;
  - `ecs`: the root schema of `ObjectDefinition` declares `traits` as a map; no public signature changes;
  - the migration batches 2 to 9 use the two types where their formats need them.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - unit tests of the map and of the groups, failing cases of the completeness suite;
  - no new Java API beyond the collections `core` already uses (`LinkedHashMap`, `Collections.unmodifiableMap`), at the shared Java 21 level.

## Validation

Decided by the owner on 2026-12-10 ("add the map and either/or types first"); the design details are the agent's, reviewed in the pull request of the batch.
