# ADR-0234 — Parent POM reduced to what the engine uses

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: project owner (request of 2026-12-07: rewrite `b3dgs-parent` from what `rewrite/v11` needs, without the Tycho and Eclipse RCP parts and the other unnecessary dependencies, refresh `b3dgs-buildtools`, move the plugins to their latest versions, stay on 3.0.0-SNAPSHOT; answers of the same day: keep none of the unused parts, keep Checkstyle 14.1.0, publish the parent before the engine change); the list of what stays and what goes written by the agent from the build of the engine
- Related requirements: `REQ-TECH-002`, `REQ-CORE-003`, `REQ-CORE-005`, `REQ-CORE-006`, `REQ-DOC-007`
- Open questions resolved: none
- Supersedes / superseded by: replaces the third point of decision 3 of [ADR-0051](0051-parent-pom-b3dgs-parent-3-snapshot.md) (the scopes given to the inherited `slf4j-api` and `b3dgs-buildtools`); the rest of ADR-0051 stands, its checkstyle version included, and its decision 2 gains the update policy of decision 2 below. Completes [ADR-0042](0042-build-skeleton-closure-and-maven-central.md) (unchanged)

## Context

`b3dgs-parent` 3.0.0-SNAPSHOT (ADR-0051) was written for the previous engine line and its Eclipse RCP editor. The engine of this branch has no editor (ADR-0042, decision 3) and inherited from the parent things it never used:
- the Tycho plugins, the PDE target plugin and the Apache Felix `maven-bundle-plugin`, which wrote an OSGi manifest in a `META-INF` folder of every module so that the editor could read the engine JARs as bundles;
- `maven-jarsigner-plugin`, and the versions of the release and site plugins;
- `maven-failsafe-plugin`, run in every module although the engine has no test named for it (its integration tests are JUnit tests run by Surefire, [`../testing.md`](../testing.md));
- a `copy-dependencies` execution that copied the dependencies of every module to its `target` folder;
- `slf4j-api` in compile scope with `slf4j-simple`, `junit-platform-suite-engine` and `b3dgs-buildtools` as dependencies of every module: the aggregator had to move `slf4j-api` to test scope (`REQ-CORE-006`) and `b3dgs-buildtools` to `provided` so that neither shipped, and no engine source uses SLF4J or a JUnit suite;
- the JVM option `--enable-native-access=ALL-UNNAMED` for every test, which only the modules using LWJGL need and already set themselves (`lwjgl.jvmArgs`, ADR-0164).

Measured on the 40 projects of the reactor on 2026-12-07: 160 plugin executions of each build did nothing useful (bundle manifest, dependency copy, and the two Failsafe goals, in each project).

The parent fixes Checkstyle 14.1.0, the version of the latest Eclipse Checkstyle plugin (eclipse-cs) on 2026-12-07; the latest Checkstyle release on that day is 14.5.0. Every Maven plugin of the parent was already at its latest stable release.

## Decision

1. **Parent.** `b3dgs-parent` stays at 3.0.0-SNAPSHOT and keeps only what the engine uses:
   - the Java level property `jdk.version` (21), used as the compiler release, and the compiler settings;
   - JUnit Jupiter in test scope (`junit.version`), the only inherited dependency;
   - the versions of the plugins of the build, each the latest stable release on 2026-12-07 (list in [`../dependencies.md`](../dependencies.md));
   - checkstyle in the `validate` phase with the rules of `b3dgs-buildtools`, which is a dependency of the checkstyle plugin only;
   - Surefire with the JaCoCo agent and the XML coverage report;
   - the sources and Javadoc JARs;
   - the Maven 3.9.0 rule of the enforcer plugin;
   - the configuration of `radial-encapsulation-maven-plugin`, enabled by the aggregator;
   - the profiles `sonar` and `sign` (GPG and the Sonatype Central portal, ADR-0042);
   - the repositories, unchanged.

   Everything listed in the context is removed, with the profile `jdk25`, which no module used (a desktop-only module sets `jdk.version` itself, ADR-0044).
2. **Aggregator.** `pom.xml` no longer declares `slf4j-api` and `b3dgs-buildtools`: nothing gives them to the modules any more. The test JAR execution loses the archive setting that undid the OSGi manifest of the parent. The snapshot repository it declares to find the parent (ADR-0051, decision 2) takes the update policy `always`, which the parent already gives the same repository: each build asks the repository for a newer parent snapshot. With the default policy (once a day), a build kept the parent of its local repository or of its CI cache for the rest of the day, while the aggregator already followed the new one. Nothing else changes: the JUnit pin of ADR-0050, the compiler and Javadoc settings, the profiles and the JDK rule stay.
3. **Manifests.** The engine JARs carry the plain manifest of `maven-jar-plugin`, without OSGi headers. The build no longer writes a `META-INF` folder in the modules; `.gitignore` keeps their entry, so that a clone built before this change does not show the old ones as new files.
4. **Checkstyle stays at 14.1.0** (owner answer), the version of the Eclipse Checkstyle plugin: the build and the IDE run the same version on the same rules file. The engine has no violation with 14.5.0 and the unchanged rules either (checked on 2026-12-07), so the parent can follow the Eclipse plugin when it moves.
5. **`b3dgs-buildtools`** stays at 3.0.0-SNAPSHOT: its checkstyle rules, header and suppressions are unchanged; its Eclipse lifecycle mapping loses the Tycho entries.

## Options considered

- Reduce the parent to what the engine uses (chosen): the build runs only what it needs, and the aggregator stops undoing what it inherits.
- Keep the parent and switch the unused parts off in the aggregator: the engine would keep configuration for tools it does not have.
- Move Checkstyle to 14.5.0, the latest release: the engine passes with it, but the build would run a newer version than the Eclipse plugin; not chosen by the owner.

## Consequences

- Positive consequences:
  - 160 plugin executions fewer in each build of the reactor;
  - no generated `META-INF` folder in the modules;
  - the test classpath of a module holds JUnit and what the module declares, nothing else;
  - the aggregator no longer corrects scopes it did not choose.
- Costs / constraints:
  - The engine JARs are no longer OSGi bundles; a user who needs one wraps the JAR.
  - A module that needs a JVM option for its tests sets it itself, as the LWJGL modules do.
  - Each build sends one small request for the metadata of the parent snapshot; an offline build (`-o`) uses the parent it has.
  - The Gradle build of the Android modules reads the parent from the same repository through its own cache, which keeps a snapshot for 24 hours by default: after a parent change, `./gradlew --refresh-dependencies` makes it read the repository again. Its behavior with a parent older than the aggregator was not tested.
  - A game or tool that inherits `b3dgs-parent` 3.0.0-SNAPSHOT and used SLF4J, a JUnit suite, Failsafe or the copied dependencies declares them itself.
  - The parent is still a snapshot (ADR-0051): the aggregator of a branch made before this change reads the property `slf4j.version`, which the parent no longer has, and must take this change to build.
- Impact on modules and APIs: none; no source file changes.
- Impact on tests and documentation (including Android/DEX compatibility):
  - the same tests run, by Surefire as before;
  - documents updated: [`../dependencies.md`](../dependencies.md), [`../features/build-skeleton.md`](../features/build-skeleton.md), the traceability of `REQ-TECH-002`;
  - no Android/DEX impact: the Gradle build reads the modules and the JUnit version from the aggregator, and ignores the test and `provided` scopes it used to inherit.

## Validation

Requested by the project owner on 2026-12-07. With `b3dgs-buildtools` and `b3dgs-parent` installed from their rewritten sources, `mvn -B verify` passes on the whole reactor: checkstyle 14.1.0 without a violation, compile, the package rule, Javadoc and every test of the default build; a probe violation (a tab character in a source file) still fails the checkstyle step. The first CI run of this change failed in every job with "Manifest file: META-INF/MANIFEST.MF does not exist": the Maven cache of the CI held the previous parent, read that day. The failure was reproduced with a local repository holding the previous parent as read on the same day; with the update policy `always` the same build downloads the new parent and passes, a second build downloads only the metadata, and an offline build passes.
