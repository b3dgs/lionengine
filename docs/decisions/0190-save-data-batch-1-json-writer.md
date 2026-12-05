# ADR-0190 — Save data batch 1: the `JsonWriter` of `core`, its calls and its details

- Status: ACCEPTED
- Date: 2026-12-05
- Decision makers: agent, under the delegation of save-data batch 1 (new signatures implementing the VALIDATED [`features/save-data.md`](../features/save-data.md) and ADR-0189 decision 2, `AGENTS.md` section 3), reviewed in the pull request of the batch and reversible by a superseding ADR
- Related requirements: `REQ-SAVE-001`
- Open questions resolved: none
- Supersedes / superseded by: none; follows [ADR-0189](0189-save-data-writable-storage-json-writer-and-save-store.md) decisions 2 and 3

## Context

ADR-0189 decision 2 puts a streaming JSON writer in `core`, the counterpart of `JsonReader`, and the feature page fixes what it writes (layout, escapes, number forms), what it refuses and how it is reused; the signatures, the names and the details the page leaves to the batch are written here.

## Decision

1. **Calls.** `public final class JsonWriter` in `com.b3dgs.lionengine`, created empty by `new JsonWriter()`. `beginObject()`, `endObject()`, `beginArray()`, `endArray()`, `name(String)`, `value(long)`, `value(double)`, `value(boolean)`, `value(String)` and `nullValue()` each return the writer, so that calls chain (as the builders of the engine do); an `int` goes to `value(long)` by widening. `toBytes()` gives the finished document as a new array; `reset()` empties the writer and keeps its buffer. `value(String)` refuses `null` with `IllegalArgumentException` (`nullValue()` writes `null`), as every `null` argument of the page.
2. **A refused call changes nothing.** Every check (arguments, state, limits) runs before the first byte of the call is written, so after any refusal the writer is as before it and the document can go on. The size is checked against the bytes the call writes, the final `\n` of a completed root included; the end of an open object or array is not reserved ahead: a value that leaves no room for the ends is accepted, and the end that does not fit is refused.
3. **Names.** Duplicates are found without allocation once the tables are large enough: the names of the open objects are kept by reference in a stack with a chained hash table (their `String.hashCode`), removed when their object ends (newest first, so each chain stays newest first and its scan stops at the first name of an outer object); a name may repeat in another object, nested or not. 16 names at start, doubled when full.
4. **Buffer.** 1,024 bytes at start, doubled when needed (or grown to the bytes needed), at most `JsonReader.DEFAULT_MAX_DOCUMENT_SIZE`; kept by `reset()`. Strings are encoded byte by byte (escapes and UTF-8 written directly), a `long` digit by digit, `true`, `false` and `null` from constants: none allocates. A `double` allocates its `Double.toString` text; `toBytes()` allocates the document.
5. **Messages.** The refusals carry a constant text, with the value at fault where it helps: the `double` (`NaN and Infinity are not allowed: NaN`), the index of a lone surrogate, the duplicate name, the limit; the constants are package-private for the tests. Strings and names count their length in `char` values, as the reader does.
6. **Example.** `JsonWriterExample` (`examples.core`) writes a settings document of the save file convention (`format`, `version`, then a name, an enum by its name, a `double`, a `boolean` and an array of strings), reads it back with `JsonReader` and `Configuration` (`checkFormat`, `checkAllRead`) and refuses a newer version and an unknown enum name with a `DefinitionException` giving the path.

## Options considered

- **A (taken): chained calls returning the writer.** A document reads in the order it is written, as the engine builders (`BindingsBuilder`, `ItemDefinitionBuilder`) do; no allocation.
- B: calls returning nothing. Same behavior, longer code in every game.
- C: duplicate names found by a linear scan of the open object. Simpler, but a long object (the members of a big save) costs a scan per name; the chained table costs two `int` arrays.
- D: reserving the bytes of the open ends, so that a document can always be closed. Refuses a value that would still fit if the caller closed nothing more, and adds a rule the page does not state.

## Consequences

- Positive consequences: a game encodes its save files, the showcase its settings (batch 4), with the rules of the reader; a reset writer writes the usual values without garbage, per frame if a game ever needs it.
- Costs / constraints: one public class of `core` (`@since 11.0.0`); the writer keeps the names of the open objects by reference until they end; one thread at a time, not checked.
- Impact on modules and APIs: `core` only (`JsonWriter`), no new dependency; `examples` (`JsonWriterExample`).
- Impact on tests and documentation (including Android/DEX compatibility): `JsonWriterTest`, `JsonWriterExampleTest`; `api-index.md`, `traceability.md`, `testing.md`, `architecture/interfaces.md`, `engine-features.md`, `features/save-data.md`, `features/README.md`, `roadmap.md`, `android-compatibility.md`. Shared code at the Java 21 level using only `String`, `Character`, `Arrays.copyOf` and `Double.toString` (API 1): no new Android concern; not run on the device by this batch.

## Validation

Delegation of the batch prompt of 2026-12-05 (save-data batch 1), reviewed in the pull request. Tests: `JsonWriterTest` (the round trip of every value kind through `JsonReader`: `Long.MIN_VALUE` and `MAX_VALUE`, `0.1`, `-0.0`, `1e300`, `Double.MIN_VALUE`, every control character, a supplementary character; the exact text of a document; every refusal leaving the document as without it; the depth and size limits at their exact bounds; name scopes past the growth of the table; `reset`; no allocation of a reset writer, 0 bytes), `JsonWriterExampleTest`.
