# API index sources

**Status: VALIDATED — the source of the table "Index by task" of [`../api-index.md`](../api-index.md) ([ADR-0218](../decisions/0218-generated-shared-documents-reserved-ids-and-parallel-batches.md)).**

Each file `NNN-<part>.txt` holds the rows of one module part, as table rows of six cells written exactly as they appear in [`../api-index.md`](../api-index.md) (links relative to that document). `python3 -I scripts/generate-docs.py` concatenates the files in name order into the table; `scripts/check-docs.py` fails while the table differs from them, and `scripts/check-api-index.py` checks the types and examples of the generated table.

- A batch adds or changes the rows of its module's part only, then regenerates. It never edits the table of `api-index.md`.
- A new part takes a number between those of its neighbours (`125-<part>.txt`, or `120a-<part>.txt`), so the order of the table does not change.
- The notes follow the rules of [`../api-index.md`](../api-index.md), "Rules": short, without the numbers of requirements and decisions. A row that grows with each change is rewritten, not extended.
- A `|` inside a cell, even inside a code span, is written `\|`.
