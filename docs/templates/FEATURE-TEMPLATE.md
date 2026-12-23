# <Feature>

**Status: VALIDATED — template of a feature page; delete this line in a page. The shape and the writing rules are in [`../documentation.md`](../documentation.md), "A feature page"; example: [`../features/camera.md`](../features/camera.md). No date, no batch, no history. A section with nothing to say is left out, but "Editor impact".**

One or two sentences: what it is.

- State: <Available | In progress: what is missing, in one line | Specified>
- Modules: <`module`, ... | none, with the modules it extends>
- Requirements: <`REQ-<AREA>-NNN`, ... or a range of identifiers>
- Decision records (the reasons, opened by number): <ADR-NNNN, ...>

## What it does

What a game or a tool gets, in a few lines.

## Rules

The contract in force: behaviors, default values, limits, units, order of operations, refusals, and their messages when a test compares them. One rule per item, grouped under `###` headings when there are many. A rule may end with the number of the record that explains it, in parentheses. An implementer must not have to open a record to find a value.

## API

The main types and the module of each, the compiled example class, and the link to the generated signatures `docs/agent-pack/api/<module>.txt`. No copy of the signatures.

## Files and formats

Only if the feature reads or writes a file: its members, their defaults, its version.

## Lifecycle and threads

Creation, use, closing, ownership of the resources, calling thread, allocation.

## Platforms

Android/DEX and desktop-only notes, only where something differs.

## Editor impact

The parameter schemas, the editor tool and the views it needs, or `None` with the reason ([ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md) decision 9).

## Tests

The suites that prove the rules, and the command of those that need a display or a device.

## Not done

The limits, and what is left, each with its open question if one exists.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: <a number placing the page in README.md, between those of its neighbours>
next-rank: <rank among the unfinished pages, given by the owner; delete the line otherwise, and always on an Available page>
-->
