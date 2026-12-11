# ADR-0346 — Free JSON value parameters in schemas

- Status: ACCEPTED
- Date: 2026-12-11
- Decision makers: project owner (decision of 2026-12-11: "add the free JSON value parameter in core", and every PROPOSED choice of the run validated); agent, for the names and details, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-002`, `REQ-EDIT-007`, `REQ-DEF-002`
- Open questions resolved: none
- Supersedes / superseded by: amends [ADR-0331](0331-parameter-schemas-of-definition-factories.md) decision 2 (a new parameter type); resolves the engine change request of [ADR-0345](0345-edit-journal-and-its-replay.md) decision 4; the rest of ADR-0331, [ADR-0338](0338-map-parameters-and-alternatives-in-schemas.md), [ADR-0339](0339-schema-constraints-counts-ranges-colors-and-cross-member-checks.md), [ADR-0340](0340-union-parameters-and-text-lengths-in-schemas.md) and ADR-0345 stands

## Context

The `value` of an operation of the journal `lionengine.journal` is any JSON value: an object, an array, a number, a boolean, a text or `null` (RFC 6902). No parameter of `core` could declare it: a union ([ADR-0340](0340-union-parameters-and-text-lengths-in-schemas.md)) has forms of one JSON kind each, a nested object has the members of a schema, and nothing accepts `null`. So [ADR-0345](0345-edit-journal-and-its-replay.md) decision 4 declared the `value` as a union of its number, boolean and text forms, the reader checked the member names of each operation itself, and the JSON Schema that the command `schema` writes for the journal refused a `value` that the reader accepts. ADR-0345 recorded it as an engine change request. The owner decided on 2026-12-11 to add the parameter in `core`.

## Decision

1. **A free JSON value.** A parameter may be a free JSON value: its value is any JSON value, with no constraint on its content.
   - Reading gives the `JsonValue` as written, the same instance the reader made (`JsonNull` for a written `null`), so a caller tells its kind with `getKind()` and reads it as it needs.
   - The member counts as read for `Configuration.checkAllRead()`; the members of an object value and the elements of an array value are data of the value, never reported as unread. A member beside the free value that no parameter reads stays an error (`REQ-DEF-002`).
   - It is required (a missing member refused at the object, naming the parameter, as any required member), or optional without default: `read` gives `null` when the member is missing, and `isPresent` tells a missing member from a written `null`. It has no default value (decision 3).
   - Like any declaration it may become a list (`list()`, with its counts) or the value of a map (`map(keys)`). It has no unit, range, step, length or other constraint, and no primitive read. It is not a form of a union: it has every JSON kind, so a union of it and another form would have two forms of one kind ([ADR-0340](0340-union-parameters-and-text-lengths-in-schemas.md) decision 1).
2. **Names in `core`:** `Schema.value(name)` returning a `ParameterBuilder<JsonValue>`, and the type `Parameter.Type.VALUE`; no new method on `Parameter` or `ParameterBuilder`. The `x-lionengine-type` annotation of the editor is `value`.
3. **No default.** `defaultValue(v)` with a value other than `null` is refused (`IllegalArgumentException`), as for a nested object; a list or a map of free values has an empty default or none. Reason: a `JsonValue` is made only by a reader, so a default would carry the location of another document, and no format needs one; a default can be allowed later without breaking a schema.
4. **Completeness suite** ([ADR-0331](0331-parameter-schemas-of-definition-factories.md) decision 6). Check 1 writes a free value as an object of one member `text` whose value is `text` (in a list, one such element; in a map, one such entry value), so that a factory that reads it and then checks its unread members shows that the members of the value are not reported; check 2 does not follow a free value into its members, so a factory that reads a member of a free value by name through the parameter object (`getObject(name)` then a name) reads outside its schema and fails; check 3 has nothing to check (no default).
5. **JSON Schema mapping** ([`../features/editor-command-line.md`](../features/editor-command-line.md), "JSON Schema mapping"). A free value is mapped to a schema with no `type` and no other constraint, only its `description` and the annotation `x-lionengine-type: value`, so that a validator accepts any JSON value, as the engine does.
6. **The journal.** `JournalSchema` declares the `value` of an operation as an optional free value, and drops its three scalar forms. `JournalFile` reads each operation with `Operation.read` as before, then reads its `op`, `path`, `from` and `value` through their parameters, so that a member the schema does not declare is refused by `checkAllRead()` like in every engine file; the operations are declared with dotted names, so the error still names `operations.<member>`, at the value of the member, with its file, line, column and JSON path. The reader's own member check (its list of member names) and its own check of an empty list of operations (the minimum count `1` of the parameter does it) are removed. A consequence: a `from` that is not a text is refused in every operation, also one that does not use it (`remove`); the journal's JSON Schema refused it already, so reader and schema now agree; `Operation.read` itself still ignores the members an operation does not use (RFC 6902 appendix A.11).

## Options considered

### A: a free JSON value parameter in `core`, read as the `JsonValue` written (chosen)

One parameter for "any JSON value"; the journal's schema says what its reader reads, its JSON Schema accepts what the reader accepts, and an editor or the agent server can show the value as raw JSON. Cost: a new type and one `Schema` method.

### B: keep the union of the scalar forms and the hand check of the members (ADR-0345 decision 4)

No change to `core`. Rejected by the owner (decision of 2026-12-11): the JSON Schema of the journal stays narrower than its reader, so the agents and the editor would refuse a valid journal.

### C: a union whose forms may include an object of no schema, an array of anything and `null`

Would add three types instead of one, each with its own reading rules, for the same result. Rejected: no format needs to tell these forms apart by declaration; the caller reads the `JsonValue` it gets.

### D (for decision 3): a default given as a `JsonValue`

Would need a way to write any `JsonValue` in the JSON Schema mapping and in the completeness suite, for a need no format has. Rejected for now (reversible: allowing a default later breaks no schema).

## Consequences

- **Positive consequences:**
  - the journal is closed by its schema alone; its JSON Schema accepts an operation whose `value` is an object, an array or `null`, as its reader does;
  - an editor and the agent server can show a free value as raw JSON from the declaration;
  - a format that carries an opaque value (a patch, a payload of a game) declares it instead of reading it by name.
- **Costs / constraints:**
  - a free value is checked by no parameter: the caller that reads it owns its checks, located with the location of the `JsonValue`;
  - the members of a free value are not reported as unread: a typo inside it is the caller's to find.
- **Impact on modules and APIs:**
  - `core`: `Schema.value(name)`, `Parameter.Type.VALUE`; `ParameterBuilder` refuses a default of a free value; `SchemaContract` writes a free value (test JAR);
  - `edit`: package-private changes only (`JournalSchema`, `JournalFile`); no public signature changes;
  - `editor`: package-private change only (`JsonSchemaTypes`).
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - `ParameterValueTest` (each JSON kind, missing required, optional, unread members, list and map, the declarations refused), `SchemaContractTest.testFreeValuesWritten`; `JournalTest` (`testSchemaValue`, `testUnknownOperationMemberLocated`, a `from` of the wrong kind), `JournalSchemaContractTest` (values of every JSON kind); `JsonSchemaMappingTest.testFreeValue`;
  - no new Java API: the type reuses `JsonValue` of `core`, at the shared Java 21 level.

## Validation

Decided by the owner on 2026-12-11 ("add the free JSON value parameter in core"); the names and details are the agent's, accepted with every PROPOSED choice of the run by the owner decision of 2026-12-11.
