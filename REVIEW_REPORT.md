# Review report: LionEngine v11 (night run of 2026-12-01)

Full review of the branch `rewrite/v11` asked by the owner on 2026-12-01: CI, documentation consistency, architecture and code, gap analysis, process and README. Written by a cloud agent working unattended; every decision it took alone is listed in section 6 so that the owner can check it.

Severity: **High** misleads an implementer, breaks a stated rule or hides a failure; **Medium** costs time or performance, or is a stale status; **Low** is wording or tidiness. State: **Fixed** (pull request named), **Batch** (a batch of `docs/features/review-follow-ups.md` (added by the last pull request of the review)), **Decision** (an open question or a decision packet, section 6), **Noted** (no action proposed).

## 1. Summary

_To be completed by the last pull request of the review._

## 2. Findings by area

### 2.1 CI

Measured on the 600 workflow runs of 2026-11-27 to 2026-12-01 (job medians over the last 25 successful runs of each kind).

| # | Severity | Finding | State |
|---|---|---|---|
| C1 | High | A code pull request was built twice on the same merge commit: the `linux` job of `build.yml` and the `verify` job of the auto-merge workflow (3.9 min, a subset of `linux`) | Fixed (#1046) |
| C2 | High | The concurrency group of the auto-merge workflow covered the whole run (about 8 min per pull request): merges of parallel sessions queued behind each other's builds, and a third waiting run cancelled the second one, leaving its pull request unmerged (4 cancelled runs and 12 merges by hand in the window) | Fixed (#1046): the group covers the merge job only |
| C3 | Medium | The `merge` job kept a runner for the whole wait, polling the two checks every 30 s | Fixed (#1046): `needs: [linux, android]` in the same run |
| C4 | Medium | `android` job: the install of the modules was serial and ran checkstyle and the Javadoc again (126 s median, 169 s in the last run before the change) | Fixed (#1046): 78 s in the first run after it |
| C5 | Medium | The JDK and Maven setup (9 steps with the retries) was copied in five jobs, about 250 lines | Fixed (#1046): one local action |
| C6 | Medium | A failed `gh pr diff` in the change detection counted as "documentation only": a code pull request could be merged after the documentation check alone | Fixed (#1046) |
| C7 | Medium | The benchmark job runs on the pull request and again after the merge (2.4 min each); nothing reads the first one before the merge. ADR-0079 (decision 7) fixes both | Decision (packet P1) |
| C8 | Low | A pull request that edits only `.claude/` or `local-agents/` started the full build, Android included | Fixed (#1046): same rule as `docs/` |
| C9 | Low | A documentation-only pull request that edits `docs/api-index.md` is merged without `check-api-index.py` (it needs compiled classes); the next code pull request then fails | Noted (OQ-196) |
| C10 | Low | The `desktop` jobs (Windows, macOS) are "non-blocking until green" (REQ-SUPPORT-001, ADR-0031) and have been green on the last 25 runs: the owner can now claim both platforms and make the jobs blocking, or keep them as they are | Decision (packet P1) |
| C11 | Low | `claude-packet.yml` starts on every issue or pull request comment (the Sonar bot included): 111 skipped runs of the 600; they cost nothing but hide the real runs | Noted |
| C12 | Low | The `android` artifact lacked the reports of `audio-android` | Fixed (#1046) |
| C13 | Low | The documentation check at merge time runs on the merge result computed when the pull request was pushed, not on the branch as it is at the merge: two open pull requests taking the same ADR number are caught only by the conflict of their index lines. The earlier text of `change-process.md` claimed more | Fixed in the text (#1046); the gap itself is Noted |

### 2.2 Documentation consistency

Checked by script: 144 ADR files numbered 0001 to 0144 without gap or duplicate, each title matching its file and each `ACCEPTED`; 221 requirement rows without duplicate; 144 open-question rows without duplicate; no reference anywhere (Markdown, Java, Gradle, workflows, scripts) to an undefined `REQ-*`, `OQ-*` or `ADR-*`; every Javadoc `{@link}`, ADR, requirement and document path cited in the Java sources resolves. The gaps in the `OQ` numbers come from the first numbering by blocks; the header of `open-questions.md` explains only `OQ-097` to `OQ-099`.

_To be completed by the last pull request of the review._

### 2.3 Architecture and code

_To be completed by the last pull request of the review._

_To be completed by the last pull request of the review._

## 3. Pull requests

_To be completed by the last pull request of the review._

## 4. CI metrics before and after

_To be completed by the last pull request of the review._

## 5. Batches

_To be completed by the last pull request of the review._

## 6. Decision packets, open questions and decisions made on the owner's behalf

_To be completed by the last pull request of the review._
