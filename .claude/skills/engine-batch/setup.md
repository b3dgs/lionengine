# Session setup: an environment that is not prepared

Read only when `javac -version` or `mvn -v` fails, a Maven download fails, or the batch changes the parent POM. Part of
the engine-batch skill ([`SKILL.md`](SKILL.md)). A prepared environment (its startup instructions say so) already did
steps 1 and 2: keep its JDK and its proxy settings, and do not write them again.

1. `export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 PATH=/usr/lib/jvm/java-21-openjdk-amd64/bin:$PATH`: JDK 21 is the
   minimum and what the CI jobs build on (ADR-0393). A JDK 25 builds and tests too, and the CI job `jdk25` does: a batch
   that changes the build, a JVM option or the LWJGL modules runs `mvn -B verify` and the platform tests on both.
2. If `~/.mavenrc` is missing, write it and `~/.m2/settings.xml`: the port of the agent proxy changes during a session
   (three ports in one session, 2026-12-11), and a port fixed in `settings.xml` then fails every download and the
   Sonar scanner ("Call to URL [https://api.sonarcloud.io/analysis/engine] failed: null"). Maven 3.9 reads `<port>`
   as a number before it substitutes `${env.*}`, so `~/.mavenrc`, run by `mvn` at each start, copies the port of
   `HTTPS_PROXY` into the file:

   ```bash
   mkdir -p ~/.m2; cat > ~/.mavenrc <<'RC'
   if [ -n "$HTTPS_PROXY" ] && [ -f "$HOME/.m2/settings.xml" ]; then
     MAVEN_PROXY_PORT=${HTTPS_PROXY##*:}; MAVEN_PROXY_PORT=${MAVEN_PROXY_PORT%%/*}
     sed -i "s|<port>[^<]*</port>|<port>$MAVEN_PROXY_PORT</port>|g" "$HOME/.m2/settings.xml"
   fi
   RC
   cat > ~/.m2/settings.xml <<'XML'
   <settings><proxies>
   <proxy><id>https</id><active>true</active><protocol>https</protocol><host>127.0.0.1</host><port>1</port></proxy>
   <proxy><id>http</id><active>true</active><protocol>http</protocol><host>127.0.0.1</host><port>1</port></proxy>
   </proxies></settings>
   XML
   ```

   Gradle needs nothing: it reads the proxy of `JAVA_TOOL_OPTIONS`, kept current. After a run on a stale port, delete
   the failures Maven cached (`grep -rl "Connection refused" ~/.m2/repository --include=resolver-status.properties
   --include=*.lastUpdated`), or it does not retry them before their update interval. A 429 from Maven Central is
   transient: retry after a minute.

Maven pitfalls met:

- A change of the parent POM or of the checkstyle rules is tried before it is published (parent rewrite, 2026-12-07):
  `mvn -B -q install` in a checkout of `b3dgs-buildtools`, then of `b3dgs-parent`; the engine build then reads both from
  `~/.m2`, a local install being newer than the published snapshot. The Gradle build of `android/` and the CI still read
  the published parent, so the parent is published before the engine pull request that needs it.
- After a Maven Central 429, `-o` may refuse a POM first downloaded as a plugin dependency ("present, but
  unavailable": its `_remote.repositories` names `central-plugins` only); append the line `<file>>central=` to that file
  (the same file of Maven Central) instead of waiting.
