# Traceability sources

**Status: VALIDATED — the source of the matrix of [`../traceability.md`](../traceability.md) ([ADR-0218](../decisions/0218-generated-shared-documents-reserved-ids-and-parallel-batches.md)).**

Each file `NNN-<AREA>.txt` holds the rows of the requirements `REQ-<AREA>-*` of one group, as table rows of seven cells written exactly as they appear in [`../traceability.md`](../traceability.md) (links relative to that document). `python3 -I scripts/generate-docs.py` concatenates the files in name order into the matrix; `scripts/check-docs.py` fails while the matrix differs from them, and still checks that the matrix and [`../requirements.md`](../requirements.md) list the same requirements with the same priority and status.

- A batch changes the rows of its own area, then regenerates. It never edits the matrix of `traceability.md`.
- A row that many batches extend (the examples of `REQ-DOC-001`, the allocation tests of `REQ-RT-006`, the Android tests of `REQ-TECH-006`) is not edited by every batch: a batch adds, in the file of its own area, an addendum line `+ REQ-<ID> | <column> | <text>`, where the column is `ADR`, `Still open` or `Tests`. The generator appends the text to that cell of the row, after `, ` in the `ADR` and `Still open` columns and after `; ` in `Tests`, and replaces a cell holding `—`. Addenda are applied in file name order, then line order.
- A new requirement area gets its own file, with a number between those of its neighbours. The area `MP` has two files, `290-MP.txt` and `310-MP.txt`, to keep the order of the matrix.
- A `|` inside a cell, even inside a code span, is written `\|`.
