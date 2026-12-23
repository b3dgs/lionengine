# Open-question sources

**Status: VALIDATED — the source of the table "Open now" of [`../open-questions.md`](../open-questions.md) ([ADR-0218](../decisions/0218-generated-shared-documents-reserved-ids-and-parallel-batches.md)).**

Each file `OQ-NNN.txt` holds one line: `open: ` followed by the row of a question still open, written exactly as it appears in the table (its four cells: the identifier in a code span, the question, its state, when it is needed). `python3 -I scripts/generate-docs.py` lists the rows in number order; `scripts/check-docs.py` fails while the table differs from them.

- A batch that opens a question adds its section to [`../open-questions.md`](../open-questions.md) under a number reserved in its prompt, and the file of its row here.
- A batch that settles a question deletes its file here and removes its section from `open-questions.md`, and writes the `resolution:` line of the index file of its ADR ([`../decisions/index/README.md`](../decisions/index/README.md)), where the closed number stays findable.
