# Open-question sources

**Status: VALIDATED — the source of the table "Open now" of [`../open-questions.md`](../open-questions.md) ([ADR-0218](../decisions/0218-generated-shared-documents-reserved-ids-and-parallel-batches.md)).**

Each file `OQ-NNN.txt` holds one line: `open: ` followed by the row of a question still open, written exactly as it appears in the table (its four cells: the identifier in a code span, the question, its state, when it is needed). `python3 -I scripts/generate-docs.py` lists the rows in number order; `scripts/check-docs.py` fails while the table differs from them.

- A batch that opens a question adds the file of its row here, under a number reserved in its prompt, and its section `## OQ-NNN: <subject>` to [`../open-questions.md`](../open-questions.md), with the options, the recommended one and the assumption made meanwhile. `check-docs.py` refuses one without the other.
- When a question is answered, write the decision record, change the rules it changes in the documents, and remove the question: its section and its file. Its number stays in the `resolution:` line of the index file of the record ([`../decisions/index/README.md`](../decisions/index/README.md)) and is never used again. A question that ends without a record (withdrawn, a duplicate, an answer that fixes no choice) goes to the last table of `open-questions.md`.
- `python3 -I scripts/dispatch-check.py` reads the three places to give the next free number, and refuses with `--changed` a branch that loses one.
