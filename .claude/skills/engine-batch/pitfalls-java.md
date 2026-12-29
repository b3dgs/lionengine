# Pitfalls: Java code, checkstyle and Sonar

Read before writing Java in any module. Part of the engine-batch skill ([`SKILL.md`](SKILL.md)); the rules are in
[`docs/implementation-guide.md`](../../../docs/implementation-guide.md) sections 3 to 5, these are the cases they hit
most often.

## Code

- Design for the checkstyle limits of implementation-guide section 3 from the start; the ones hit most often:
  an anonymous class over 20 lines (move its body to a private method of the outer class), cyclomatic
  complexity over 10 (split into private helpers), more than 7 instantiated types in a class (data abstraction
  coupling: drop a convenience type such as a config object), more than 3 boolean operators in one expression
  (a small private predicate; a bitwise `&` or `|` inside the expression counts too, so name such a test in a local
  `final boolean`).
- Class fan-out and data abstraction coupling: fan-out counts the types of fields,
  parameters, locals and return values, not a class literal (`GlContext.class`) nor the class of a static call; data
  abstraction coupling counts each `new X[0]` too. A platform extends `AbstractPlatform` (ADR-0459), which holds
  the shared support objects, and leaves its capability lookup to the class that owns the capabilities.
- An example drawing images reaches the data abstraction coupling of 7 quickly (`SheetGroup`, `BitmapFont`, the loader,
  the panel, the style, the model): take the game's `ImageCache` as an argument and build the `Resources` and the cache in
  its test, as a game owns them.
- An example that encodes and decodes its documents (`JsonReader`, `Configuration`) besides its wiring (a store, a
  provider, the writer, the `Log` of `main`) passes the data abstraction coupling of 7: put each document's `encode` and
  `decode` in its nested record, which counts its own instantiations.
- Start each new Java file from the first 16 lines of an existing one: the license header has lines ending in
  `" * "` with a trailing space, which a generated file easily loses (checkstyle `HeaderCheck` then fails on line 3).
- An allocation test measures with `AllocationMeasure.steadyState(round, tolerance)` of the `core` test JAR
  (testing.md), never one warm-up run then one measured run: a late JIT compilation lands in the measure.
- Before the flush an object is pending: `storage.get(id)` throws for it, so set up a trait through the instance
  `storage.add(id)` returned.
- A cache belongs to the thread of its first use (ADR-0055) and passes to another thread only once that thread has ended
  (ADR-0119): a test that uses a cache on a second thread keeps the first one alive, or the refusal it expects does not
  happen. A failure on a thread the test started goes unseen: run the game on the test thread (platform tests).
- A list a game returns may be immutable: `List.of(...).contains(null)` throws a `NullPointerException`, so check
  its elements for `null` with an indexed loop. On a shared module, `Map.putIfAbsent`
  and `Map.getOrDefault` (API 24) and `String.join` (API 26) are native on the Android minimum, API 26 (ADR-0162); an API above 26 is used only once `android-compatibility.md` lists it as verified.
- `StringBuilder.isEmpty()` and `CharSequence.isEmpty()` need API 35, and only the Android lint sees it (`NewApi`): in a
  shared module compare `length()` with 0, or keep a `boolean` where Sonar asks for `isEmpty()` (ADR-0471).
- The Write tool turns a `\uXXXX` escape of a Java source into the character itself: write a special character as
  `(char) 0xFEFF`, and check new files for non-ASCII characters before the build.
- A text resource is checked out with CRLF line endings on the Windows `desktop` job (`.gitattributes` fixes `*.sh` and `*.json` only):
  a test that searches its text for a `\n` normalizes it first.
- Generated images of a desktop example whose keys are fixed by shared data files (the catalog, a layout): put them in a
  sub-folder with its own `provenance.json` and serve it first, `new Resources(new ClassPathProvider(loader, sub), new
  ClassPathProvider(loader, root))`; a folder record covers one source, so generated PNG files beside hand-made JSON
  files would each need a `<file>.provenance.json`.
- On Windows `File.getCanonicalPath()` resolves no symbolic link on a JDK 21, the minimum of the engine (it does from
  Java 24 only): a check that a file stays under a root compares real paths (`Path.toRealPath()` of the file, or of
  its nearest existing parent, against the real path of the root, as `FileRoot.isUnderRoot`), never canonical paths
  (ADR-0393). A test of such a check fails on the Windows job only.
- A test of an object that holds a file open (`ArchiveProvider`, a `URLClassLoader` over a JAR) closes it in an
  `@AfterEach`: on the Windows `desktop` job the `@TempDir` that holds the file cannot be deleted otherwise, and the
  test fails.
- `CommandBuffer.readEntry(entry, command)` takes the submission index, `read(rank, command)` the presentation rank (by
  layer, then submission), and `getViewportX()` includes the guard with both (ADR-0485): a widget that interleaves fills and texts (a list fills its selected row just before its
  text) submits its later fills after earlier texts.
- Name a new example after a search of `lionengine-examples`: a simple name already used in another package
  (`examples.input.PlayersExample`) makes the API index ambiguous.

## Sonar rules easy to miss, beyond the table of implementation-guide section 5

- restricted names (`record`, `var`, `yield`); wildcard return types; fields differing only by case (S1845, a record's
  `LEVEL` constant beside its `level` component too);
- `int` arithmetic widened to `long`; negated ternaries; floating-point equality (S1244: `Double.compare(a, b) == 0`);
- more than 7 constructor parameters (S107); more than one throwing call in an `assertThrows` lambda (S5778,
  an argument built inside the lambda counts: build it in a local first);
  `throws` clauses a method cannot throw (S1130);
- `this` exposed from a constructor (S3366: register listeners in a static factory);
- an `int` sum passed as a `float` render position: compute it in an `int` local and pass `(float) local` (casting the sum,
  float arithmetic and no cast each raise one of S1905, S2164, S2184, S9395);
- a private helper of the outer class used only by a nested record (S3398: make it package-private);
- `CopyOnWriteArrayList.add`/`remove` (S2250: an array replaced at each change), `ArrayList.contains` and `remove(Object)`
  (S2250 too: a private indexed `indexOf` loop and `remove(int)`); a getter returning a field of
  another name, such as an unmodifiable view (S4275: name the view after the getter); POM lines over 120 characters.
- a bug of the cross-file engine (`javabugs:S6416`, "Fix this IllegalArgumentException when executed") is raised in
  the engine file that throws, from a path that starts in the new code: neither `check-sonar.py` nor the analysis of
  the pull request shows it (both report the changed lines only); it turns the quality gate of `main` red after the
  merge. A loop that asks an engine object for an index it checks (`TouchAreas.isEnabled(i)`, `getX(i)`) is bounded
  by the count of that object (`Math.min(COUNT, areas.getCount())`), never by a constant of the caller alone.

## A new module

- A new module touches the aggregator `pom.xml`, the `examples` POM, `modules.md` (row and diagram), `overview.md`,
  `interfaces.md`, `testing.md`, `android-compatibility.md`, the API index source `docs/api-index/NNN-<part>.txt`, the
  glossary and the root `README.md`; the Android Gradle build reads its shared modules from the aggregator by itself. To
  find every place that names an existing module, grep it (`grep -rln "<module>" --exclude-dir=target .`).
- A test that compares with the character data of Java (`Character.getDirectionality`, `getType`) compares letters only:
  the class of a few marks and signs changes with the Unicode version, so with the JDK. Run such a test on JDK 25 too.
