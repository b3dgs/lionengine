# ADR-0294 — A structural check against the `StrictMath` methods that allocate: `sin`, `cos`, `tan` and `pow`

- Status: ACCEPTED
- Date: 2026-12-09
- Decision makers: owner (answer "all recommended" of 2026-12-09 to the two points of the follow-up of [ADR-0292](0292-a-sine-and-a-cosine-of-an-eighth-of-a-turn-that-never-allocate.md): the rule in `scripts/check-modules.py`, on the main sources of the engine modules only, for `sin`, `cos` and `tan`); agent for the details below, `pow` included, reviewed in the pull request of the change
- Related requirements: `REQ-PERF-001`; keeps `REQ-CORE-005` (the other rules of the script), `REQ-DET-003`
- Open questions resolved: none
- Supersedes / superseded by: lifts the limit stated in the consequences of [ADR-0292](0292-a-sine-and-a-cosine-of-an-eighth-of-a-turn-that-never-allocate.md) ("nothing but the documents stops a later change from calling `StrictMath.sin` again"); nothing else of it changes

## Context

On the JDK, `StrictMath.sin`, `cos` and `tan` create a small array at their entry; once a process has computed such functions on large angles, each later call may allocate 32 bytes, whatever its angle (ADR-0292). The engine calls `EighthTurn` instead. The allocation tests of ADR-0292 prove the defect only when their class runs alone: in the whole build the order of the test classes decides, so a later change that calls `StrictMath.sin` again could pass every test. Decisions and pages written before ADR-0292 still describe that call as the way to a sine without allocation, so the mistake is easy to make again.

Measured for this decision on the JDK 25 of the build (the class files of `java.lang.FdLibm` read with `javap`, then 100,000 calls of each method in steady state, in a new JVM, twice):

| Method | Arrays created in its code | Bytes per call, new process | Bytes per call, after 200,000 calls on large values |
|---|---|---|---|
| `sin`, `cos`, `tan` | one, at the entry | 0 | 32 |
| `pow` | three, in the method | 96 | 96 |
| `exp`, `expm1`, `log`, `atan`, `atan2`, `sinh`, `cbrt`, `hypot` | none in the method (`atan` and `exp` fill tables once) | 0 | 0 |

The zeros of `sin`, `cos` and `tan` in a new process need the second compiler of the JVM: with the first one alone (`-XX:TieredStopAtLevel=1`) the review of the change measured 32 bytes per call at once. `pow` allocates whatever ran before, unless its exponent is one of its special cases (0 bytes for an exponent of `2` or `0.5`; 96 for `1.5`, `1.7` and `3`). The engine calls `StrictMath.pow` nowhere.

## Decision

1. **A rule of `scripts/check-modules.py`** (rule 8), the structural check the CI and the pre-push sequence already run: no main source of an engine module calls `StrictMath.sin`, `StrictMath.cos`, `StrictMath.tan` or `StrictMath.pow`. No new script, no new command, no new step in a workflow.
2. **What is refused:** the name `StrictMath` followed by `.sin`, `.cos`, `.tan` or `.pow` (a call, with or without `java.lang.` before it, and a static import by name), by `::` and one of the four names (a method reference), or by `.*` (the static import of every method, which would hide a call). Spaces, line breaks, comments and type arguments between the tokens are allowed for. The other methods are not concerned: `sinh`, `cosh`, `tanh`, `asin`, `acos`, `atan` and the rest create no array per call; `StrictMath.expm1` of `CameraFollow` stays.
3. **`pow` is in the rule though the owner's answer named three methods.** It was found by the measure above while the rule was written. An allocation test would catch it in any order, as it always allocates; the rule says so earlier, with the line. Nothing in the engine has to change for it.
4. **What is read:** the Java files under `lionengine-<module>/src/main/java` of every module but `examples` and `showcase`, with their comments, Javadoc, string and character literals and text blocks blanked first, so that a mention in a comment or in a message is not a call. The tests are not read (they compare `EighthTurn` with `StrictMath`), nor the two modules of game code (the scope the owner took), nor the Android modules under `android/` (the defect is one of the Java code of the JDK).
5. **The message** gives the file, the line, the method and what to do: for an angle, reduce it to an eighth of a turn and call `EighthTurn` of `core`; for a power, compute it another way; for the import of every method, name the methods by their class (the checkstyle rules of the build refuse a static import anyway). A source that cannot be read as UTF-8 is reported with its name, and the others are still read. The line of success of the script gives the number of sources read (797 when the change was pushed), and the check fails when it read none.
6. **The rule checks itself.** It reads text with a small reader of its own (comments, string and character literals, text blocks), and the scripts have no test suite. Eight short sources are held in the script with the line each must report, or none (a call over two lines with a comment, a method reference with type arguments, the import of every method, a text block that holds an escaped delimiter, quotes in literals, mentions in comments and strings, methods and classes that are not concerned): the rule reads them before the tree at every run and fails if one is no longer read as it must. The defect the review of the change found in the first version (a text block holding `\"""` hid the code after it) fails that way when put back.
7. **Not a rule on `Math`.** In the source of the JDK, `Math.sin`, `cos`, `tan` and `pow` call `StrictMath`; the JVM of the build replaces them by intrinsics that allocate nothing (0 bytes per call, measured by the review of the change on JDK 25, x86-64), and with these intrinsics switched off they allocate as `StrictMath` does (32 bytes after large values, 96 for `pow`). Engine code calls them on purpose where the same bits on every platform are not asked: the rotations of `dynamics` (`Math.sin` and `cos` at each step) and the decoding of the OGG headers (`Math.pow`). They stay allowed; whether a JVM the engine targets lacks these intrinsics was not looked into, and the allocation tests of those modules are what would show it. A power with the same bits everywhere and no allocation does not exist in the engine: nothing needs one yet.

## Options considered

- A script of its own (`check-sources.py`): one more command in `AGENTS.md`, in the skill, in two workflows and in `update-branch.py`, for one rule. Taken: the existing script, which already knows the modules.
- The examples and the showcase games read too: their code is game code, free to call what it wants, and an example may show the difference; the engine modules are what `REQ-PERF-001` binds.
- A checkstyle rule in the parent POM: the rules live in another repository (`b3dgs-buildtools`), shared by other projects, and are published before an engine pull request can use them.
- Tests that hold in any order (the measured code loaded again by a class loader of its own after the large angles, or the test JVM run without escape analysis): they would prove the allocation itself, at the cost of a test rig or of a build setting that changes every other allocation test of the module; the call is what must not come back, and a rule on the sources sees it at once, with the line.
- `pow` left out, as the answer named three methods: the rule would then pass a call that allocates at every use.

## Consequences

- Positive consequences: a call of `StrictMath.sin`, `cos`, `tan` or `pow` in engine code fails the structural check on every machine, whatever the order of the tests, with a message that says what to do.
- Costs / constraints: the rule reads text, not compiled code. It does not see a call made by reflection or through a method handle, one written with unicode escapes or with a character the compiler ignores inside a name, or one on a value of type `StrictMath`; the review found each of these, and none passes the compiler flags, the checkstyle rules or a review of this code base unnoticed, except reflection, which nothing in the engine uses for this. A class of the engine named `StrictMath` with such a method would be refused wrongly. The measures are those of one JDK: a method that starts to allocate in a later one is not covered until it is added. The check takes about one second where it took a twentieth. In the CI its failure shows under the step named after the module dependencies, as no workflow is changed.
- Impact on modules and APIs: none; `scripts/check-modules.py` only.
- Impact on tests and documentation (including Android/DEX compatibility): [`../implementation-guide.md`](../implementation-guide.md), sections 4 and 7, and [`../testing.md`](../testing.md) name the check; the traceability of `REQ-PERF-001`. Beside its own samples (decision 6), the rule was probed with 35 sources (21 that must fail, with their lines, 14 that must not), a tree of game code and of a module without sources, unreadable sources and an empty tree; the independent review ran 57 cases of its own. Those are not kept in the repository. Android/DEX: not concerned.

## Validation

ACCEPTED on 2026-12-09: the place and the scope of the rule by the owner's answer; `pow` and the other details under `AGENTS.md` section 3, reviewed in the pull request of the change.
