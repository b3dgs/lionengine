# ADR-0396 — A bound on the frames the recording backend keeps

- Status: ACCEPTED
- Date: 2026-12-13
- Decision makers: project owner (decision of 2026-12-13, "do as recommended": the bounded history of `RecordingBackend` that [ADR-0394](0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md) left to a decision of its own); agent, for the signature and the details marked "(agent)", reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-TEST-001`
- Open questions resolved: none
- Supersedes / superseded by: completes [ADR-0045](0045-test-fixtures-with-their-contracts-and-test-support-kit.md) (the recording backend of the test-support kit); supersedes in part decision 7 of [ADR-0394](0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md) (a long test keeps the last frame only: by this method, the `LastFrameBackend` of the test code of `showcase` being removed)

## Context

`RecordingBackend` (`test-support`) keeps every frame it presents for its life: the commands and the stages of each. A test that plays minutes of a game and reads the last frame only keeps them all: 1,120 MB for twenty minutes of the showcase game `hollow`, more than the 256 MB the 32-bit client JVM of the Windows x86 job gives its heap (ADR-0394). ADR-0394 fixed that test with a backend of its own in the test code of `showcase`, `LastFrameBackend`: 110 lines that hand everything to a `RecordingBackend` but the frames, recorded by a recorder dropped at the next frame. It named the bound on the frames as "the change to ask for if other games meet the same need", a public API needing its own decision. Every game of the showcase tests itself with a `RecordingBackend`, and a game made with the engine does too ([`../game-development-guide.md`](../game-development-guide.md)).

## Decision

1. **One method, `RecordingBackend.keepLastFrames(int count)` (owner; the signature by the agent).** From the call on, the backend keeps the last `count` frames only: the frames before them are dropped, at the call and at each `present`, with their commands and their stages. `count` is at least `1`, else `IllegalArgumentException`.
2. **By default nothing changes (owner).** A backend the test does not bound keeps every frame, as before: no existing test changes its result or its memory.
3. **A frame keeps its index (agent).** `getFrameCount()` stays the number of frames presented, the dropped ones included, and `getFrame(index)` and `getStages(index)` still take the rank of the frame among the frames presented: the frames kept are those from `getFrameCount() - count`. A dropped frame is refused with `IndexOutOfBoundsException`, as an index no frame has. `getLastFrame()` is unchanged. A test thus reads the same indexes with or without a bound, and a count of frames a test asserts does not depend on it.
4. **A bound is not removed (agent).** A larger bound set later keeps more frames from then on and brings no dropped frame back; only a new backend keeps every frame. No getter of the bound: the test that sets it knows it.
5. **Only the frames (agent).** The textures, the index maps, the line palettes, the filters and their parameters are not concerned: they are bounded by what the game creates and releases.
6. **Use (agent).** `GameTest` of the game `hollow` calls `keepLastFrames(1)` on its backend, and `LastFrameBackend` is removed. `GameWiringTest` (`composition`) keeps its private backend that counts the frames and records none: its allocation test measures the loop, and a recording backend, bounded or not, allocates the record of each frame it presents.

## Options considered

- A constructor argument. Refused: the constructor takes the filters as a variable argument list, and a number before them reads as one of them in a test.
- `getFrameCount()` as the number of frames kept, and indexes among the frames kept. Refused: the index of a frame would change at each presentation, and a test that counts the frames presented would break when it bounds them.
- A method that clears the frames, called by the test. Refused: a game test drives the platform, which presents; the test would clear between two calls of its own only, and the count would restart.
- A bound by default. Refused: the tests that read a frame by its index far back would fail, and the owner asks for the current behavior as the default.
- Returning an empty list for a dropped frame. Refused: it reads as a frame that drew nothing.

## Consequences

- Positive consequences: a test that plays a game for minutes fits in a small heap with one line; one backend less to maintain in the test code of a game.
- Costs / constraints: none at run time for a backend without a bound (one comparison per frame). A test that bounds its frames and reads an older one gets an exception that says so.
- Impact on modules and APIs: `test-support` gains one public method, `RecordingBackend.keepLastFrames(int)`; the Javadoc of `getFrameCount`, `getFrame` and `getStages` tells what a bound changes. No other module changes, and no engine module depends on `test-support` outside its tests.
- Impact on tests and documentation (including Android/DEX compatibility): `RecordingBackendTest` (`testFramesKeptByDefault`, `testKeepLastFrames`, `testKeepLastFrame`, `testKeepLastFramesInvalid`); `GameTest` of `hollow`; the row "Test a game without a window" of the API index; [`../features/platform-and-rendering.md`](../features/platform-and-rendering.md); [`../testing.md`](../testing.md); the engine-batch skill; the row of `REQ-TEST-001`. Editor impact: none, the editor does not use the recording backend outside its tests. No Android impact: lists of the Java 8 collections.

## Validation

Owner decision of 2026-12-13 ("do as recommended" on the bounded history ADR-0394 proposed); ACCEPTED on that date. The signature and the details marked "(agent)" are reviewed in the pull request of this ADR.
