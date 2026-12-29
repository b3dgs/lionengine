# Open questions

**Status: VALIDATED — the registry of every `TO BE DEFINED` item, and of the open ones only. The table "Open now" is generated from one file per question, `open-questions/OQ-NNN.txt`; each question has its section below.**

Rules:
- Do not guess the answer to an open question in code or documentation. Ask, or record the assumption you made and keep it reversible.
- A new question is added only when a gap is found: its file `open-questions/OQ-NNN.txt`, and its section `## OQ-NNN: <subject>` here, with the options, the recommended one and the assumption made meanwhile ([`open-questions/README.md`](open-questions/README.md)).
- A new question takes a number of the range reserved for the batch in its prompt (ADR-0218), never the next number read from this file. `python3 -I scripts/dispatch-check.py` gives the first free one.
- When a question is answered, write the decision record, change the rules it changes in the documents, and remove the question here and its file. Its number stays in the `resolution:` line of the index file of the record ([`decisions/index/`](decisions/index/README.md)) and is never used again. A question that ends without a record goes to the last table of this document.
- A closed question is found by its number: `grep -r OQ-NNN docs/decisions/index`, or the last table of this document when no record closed it. A document cites the record, never a closed question.
- "Needed by" is the moment before which the question must be settled.

## Open now

<!-- generated:begin open-now (do not edit: the sources are the files docs/open-questions/OQ-NNN.txt; run python3 -I scripts/generate-docs.py) -->

| ID | Subject | State | Needed by |
|---|---|---|---|
| `OQ-170` | Local model benchmark results | Postponed by the owner: no local agent in use yet | The first use of local agents |
| `OQ-278` | Linux ARM32: how it is verified and what is claimed for it; Linux x86 (32-bit): its package | Open, answered by the owner before the batch that adds the Linux ARM32 job or one of the two packages | Before a game is distributed for Linux ARM32, or packaged for Linux x86 |

<!-- generated:end open-now -->

## OQ-170: Local model benchmark results

Which local model runs on which machine? The profiles of [`local-agents.md`](local-agents.md) section 1 are a starting point, confirmed by a benchmark on each machine: [`local-tasks/benchmark-random-example.md`](local-tasks/benchmark-random-example.md), 3 runs, a model being confirmed by 2 passing runs under 30 minutes each (ADR-0053).

- Postponed by the owner: no local agent is in use. The benchmark runs when the owner starts using them, by [`../local-agents/README.md`](../local-agents/README.md), and its results go to [`local-agents.md`](local-agents.md) section 8.
- Until then: no work is delegated to a local model.

## OQ-278: Linux ARM32, and the package of Linux x86

Linux ARM32 is wanted by the owner, Linux x86 "only if possible" (ADR-0393).

**1. Linux ARM32: how is it verified, and what is claimed for it?** BellSoft Liberica JDK 21 and the natives of LWJGL and of the codecs exist for it, and the build carries those natives. GitHub hosts no 32-bit ARM runner, so no job runs the headless tests there and `REQ-SUPPORT-001` does not claim it.

- (A, recommended) *targeted*, not claimed, until a run on a device (a Raspberry Pi with a 32-bit system) is recorded as the Mac runs are;
- (B) a job in a 32-bit ARM container under QEMU on the hosted Linux ARM64 runner: slow, without a display driver;
- (C) the target dropped.

**2. Linux x86: does it get a package, and more than AWT?** The job `architectures (linux-x86)` runs the headless build on a 32-bit JDK 21 of a 64-bit system, and Linux x86 is claimed for the AWT platform only (ADR-0395), LWJGL publishing no natives for it.

- (A, recommended) no package until someone asks for one;
- (B) an AWT-only package of `showcase-desktop.yml`, with a 32-bit Liberica runtime to embed, after a run on a 32-bit Linux installation;
- (C) GLFW, SDL and the LWJGL natives built for Linux x86 in a repository of the project, as the codecs are.

Assumption until the answer: neither system has a package, Linux ARM32 is not claimed, and nothing in the build depends on them.

## Numbers used and closed without a record

These numbers are never given again. Every other closed number is in a `resolution:` line of [`decisions/index/`](decisions/index/README.md). A number in neither place, below the last one given, was reserved and never used: it is not given either.

| Number | How it ended |
|---|---|
| OQ-097 | Never a question: announced in a plan of issue #852 for the pixel-buffer abstraction, which is OQ-100 (ADR-0026) |
| OQ-098 | Never a question: announced in a plan of issue #852 for the image cache policy, which is OQ-101 (ADR-0026) |
| OQ-099 | Never a question: announced in a plan of issue #852 for the color-transform capability model, which is OQ-102 (ADR-0026) |
