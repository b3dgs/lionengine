# Take recording

A recorder that writes a game played without a window to files, step by step: its frames as a lossless video, its sound and the moments worth finding again, for a trailer or a review.

- State: Available
- Modules: `test-support`
- Requirements: `REQ-TEST-001`
- Decision records (the reasons, opened by number): ADR-0045, ADR-0459

## What it does

- Takes each captured frame, the sound a software mixer mixed for the same step, and marks (a step, a name, a detail).
- Writes them as `<take>.mkv`, `<take>.wav` and `<take>.tsv`, the three files [`scripts/trailer.py`](../../scripts/trailer.py) and a person read ([`trailer.md`](../trailer.md)).
- The same arguments of a game give the same take: the game is stepped by the program that records, never by a clock.

## Rules

### Format

- `TakeFormat(width, height, frameRate, soundRate)`: the size of the frames, the steps recorded per second, and the sound frames per second, a multiple of the frame rate. A value under 1 or a sound rate the frame rate does not divide is an `IllegalArgumentException`.
- `getSoundFrames()` is the buffer size to give a `SoftwareMixer` so that one `mix` is the sound of one step.
- The sound is 16-bit signed little-endian interleaved stereo, as `SoftwareMixer.mix` gives it.

### Recorder

- `new TakeRecorder(format, take)` encodes with `ffmpeg`; `new TakeRecorder(format, take, encoder)` with another `TakeEncoder`. `take` is the path of the files without extension, in an existing folder.
- `addFrame(pixels)` takes a capture of the logical frame (`RenderBackend.capture(FrameSource.LOGICAL, pixels)`, [`frame-capture.md`](frame-capture.md)): `0xAARRGGBB`, row-major from the top-left corner. The encoder receives four bytes per pixel: blue, green, red, alpha.
- `addSound(mixed, length)` appends a whole number of sound frames.
- `mark(step, name, detail)` appends a line `step`, `name`, `detail` separated by tabs, in UTF-8. A text with a tab or a line break is refused.
- The game chooses the steps it records: marks are written for any step, so that a moment of a long run is found again when a part only is kept as frames.
- A file is created at the first frame, sound or mark: a take without frames starts no encoder.
- `close()` closes the frames and waits for the encoder, writes the header of the sound, closes the marks. When one fails, the others are completed all the same and the failure is thrown. A second call does nothing; any other call after it is an `IllegalStateException`.
- A `null` argument, pixels fewer than the format has, or a sound length out of range or that cuts a sound frame, is an `IllegalArgumentException`; nothing is written then.

### Encoder

- `TakeEncoder.start(format, video)` gives the stream of the frames; `end()` is called once the stream is closed and waits for the file.
- `FfmpegEncoder` runs the program `ffmpeg` of the machine, or the command given to it, with the arguments of a lossless H.264 video in RGB (`libx264rgb`, `-qp 0`) at the size and the rate of the format. What the program prints goes to `<video>.log`, removed when it ends with 0; another code is an `IOException` that names that file. A program that cannot be started is the `IOException` of `start`.

## API

Signatures: [`lionengine-test-support.txt`](../agent-pack/api/lionengine-test-support.txt).

| Type | Module | Example |
|---|---|---|
| `TakeRecorder`, `TakeFormat`, `TakeEncoder`, `FfmpegEncoder` | `test-support` | `TakeRecordingTest` |

## Files and formats

- `<take>.mkv`: written by the encoder. With `FfmpegEncoder`, Matroska with H.264 in RGB, every pixel as drawn.
- `<take>.wav`: PCM, 16 bits, 2 channels, at the sound rate of the format, with a header of 44 bytes.
- `<take>.tsv`: one line per mark, ended by a line feed, without a header.

## Lifecycle and threads

- One recorder per take, used by the thread that steps the game and closed by it. It owns its files and the stream of the encoder; the encoder owns its process.
- A frame is copied into a buffer the recorder keeps: after the first one, `addFrame` allocates nothing.

## Platforms

Desktop only: `test-support` is used in test scope, and `FfmpegEncoder` starts a program. The engine ships no encoder: `ffmpeg` is installed on the machine that records.

## Editor impact

None: no schema, no data file of a game and no view. The editor records nothing.

## Tests

- `TakeRecorderTest`: the format, the bytes given to the encoder, the header and the content of the sound, the marks, the refusals, a take without frames, a failing encoder.
- `FfmpegEncoderTest`, over a program run in place of `ffmpeg`: the arguments, the frames, the log removed, a failure that names the log, a missing program.
- `TakeRecordingTest` (`examples`): a moving square drawn by the AWT renderer in memory with a beep of the software mixer, recorded, then read back.
- No test runs `ffmpeg` itself: a build machine may not have it. A take encoded by it is checked by hand, with `ffprobe` and `scripts/trailer.py --proof`.

## Not done

- The loop that plays a game for a take, its script of inputs and its list of takes: a game writes them from its own scenes ([`trailer.md`](../trailer.md)).
- Another container or codec than those of `FfmpegEncoder`, and a sound that is not stereo.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 311
-->
