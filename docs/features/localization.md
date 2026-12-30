# Localization

The texts of a game by key in the language of the player: one strings file per language, plural forms by the rules of each language, placeholders, and a fallback language for the keys a translation lacks.

- State: Available
- Modules: `core` (the table, the plural rules), `resources` (the loader)
- Requirements: `REQ-L10N-001` to `REQ-L10N-003`
- Decision records (the reasons, opened by number): ADR-0032, ADR-0163, ADR-0195, ADR-0200, ADR-0457, ADR-0458, ADR-0621

## What it does

- Gives a text by key, or the form of a plural entry for a count, and formats it into a builder without allocating.
- Falls back on another language for a key that a translation lacks, and lists for a test what a translation has wrong.

## Rules

### Entries

- A `StringTable` holds texts and plural entries by key. A key is not empty and is unique in a table; its dots are only a convention (`menu.start`).
- A plural entry has a text per category it uses (`zero`, `one`, `two`, `few`, `many`, `other`); `other` is required, and is read for a category the entry lacks.

### Plural rules

`PluralRule.forLanguage(tag)` gives the rule of the Unicode CLDR for whole numbers. The tag is looked up whole, then by its first part, in any case, with `-` or `_`. A negative count has the category of its absolute value.

| Languages | Categories |
|---|---|
| `ja`, `zh`, `ko`, `vi`, `th`, `id`, `ms` | `other` |
| `en`, `de`, `nl`, `sv`, `da`, `nb`, `nn`, `no`, `fi`, `et`, `el`, `hu`, `tr`, `bg` | `one` for 1 |
| `es`, `it`, `ca`, `pt-PT` | `one` for 1, `many` for whole millions |
| `fr`, `pt` | `one` for 0 and 1, `many` for whole millions |
| `hi` | `one` for 0 and 1 |
| `he` | `one` for 1, `two` for 2 |
| `ru`, `uk` | `one` (1, 21, not 11), `few` (2 to 4, 22 to 24, not 12 to 14), `many` |
| `pl` | `one` for 1 only, `few` as above, `many` |
| `cs`, `sk` | `one` for 1, `few` for 2 to 4 |
| `ar` | the six categories |

Another language is refused, `No built-in plural rule for the language: <tag>`, unless the game gives its own `PluralRule`.

### Placeholders and formatting

- `{0}` to `{9}` are the arguments of the call; `{n}`, in a plural form only, the count in decimal digits; `{{` and `}}` one brace. Any other brace is refused when the table is built or read.
- `append(builder, key, arguments...)` and `appendPlural(builder, key, count, arguments...)` write into the builder of the caller. A missing or `null` argument is an `IllegalArgumentException`.
- `get(key)` and `getPlural(key, count)` give the text as stored.

### Fallback and errors

- `withFallback(table)` gives a table that reads the keys it lacks from the other, with the plural rule of that one; a chain may be longer.
- A key found in no table, or read as the other kind, is an `IllegalArgumentException`: `Unknown string key: <key> (language <language>)`.
- `findProblems(reference)` gives one line per key of the reference that the table itself lacks, holds as the other kind, or writes with other placeholders.

### Building and loading

- `StringTableBuilder` makes the same checks in code, and refuses a key or a form given twice. It may go on after `build()`, the tables built not changing.
- `StringTableLoader.load(key)` reads a file whole, up to the document limit of its `JsonReader`. `load(folder, reference, language)` reads `<folder>/<language>.json` over `<folder>/<reference>.json`; without a file for the language, it gives the reference table.
- The engine chooses no language and no folder.

## API

Signatures: [`lionengine-core.txt`](../agent-pack/api/lionengine-core.txt), [`lionengine-resources.txt`](../agent-pack/api/lionengine-resources.txt). In `core`: `StringTable`, `StringTableBuilder`, `PluralRule`, `PluralCategory`; in `resources`: `StringTableLoader`. Example: `LocalizationExample`.

## Files and formats

`lionengine.strings`, version 1, a file per language: `language`, the tag, and `strings`, an object from a key to a text or to an object of forms by category. `comment` is allowed at the root, in `strings` and in an object of forms, so no key is named `comment`. A wrong header, language, key, category or placeholder, an entry of another type, a plural entry without `other` and an unknown member are a `DefinitionException` with the file, the line, the column and the path.

## Lifecycle and threads

A table is immutable: any thread may read it, and it may be loaded on a worker. A builder is for one thread. The loader keeps no state between calls, but its reader. Nothing is closed. Reading and formatting allocate nothing, with a builder of enough capacity and an array of arguments that the caller keeps.

## Editor impact

The editor registers `lionengine.strings` with its reader and validates it. The format has no schema, since its keys are data, and no view.

## Tests

- `PluralRuleTest` (each language around its boundaries), `StringTableTest`, `StringTableReadTest` (each refusal at its place), `StringTableAllocationTest`; `StringTableLoaderTest` of `resources`; `LocalizationExampleTest`.

## Not done

- The language of the system is not detected: a game reads it from its settings or `Locale.getDefault()`.
- No fractional count, no format of numbers, dates and currencies, no selection by gender.
- The table does not tell which languages are read from right to left: the game mirrors its menus for them ([`ui-widgets.md`](ui-widgets.md), "Mirror"); their texts are drawn by [`text.md`](text.md). The messages of the engine stay in English.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 320
-->
