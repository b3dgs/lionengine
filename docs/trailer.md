# Making a trailer

**Status: PROPOSED**

A trailer of a game is drawn from recorded takes by [`scripts/trailer.py`](../scripts/trailer.py), a tool of a person
or an agent: no build runs it and no module depends on it. The steps, in the order that costs the least, are the skill
[`trailer-creation`](../.claude/skills/trailer-creation/SKILL.md).

## What the tool does

It reads an edit list (a JSON file), composes the frames at 60 a second from lossless clips (the takes of a
`TakeRecorder`, or any video), and gives them to ffmpeg
with the sound: H.264 with AAC, or a lossless file to encode again. The top of the script describes every key of the
list and every option. In short:

- a **frame**: the size of the picture, and for each kind of clip the ffmpeg chain that brings it to that size. A
  **profile** replaces values of the list, for a second size of the same trailer;
- **shots**: a clip from a step of the game, from a time until the next shot, with a dissolve, a grade, a speed, a
  crop, fades and a flash; a clip in a window, or several clips of the same run in slanted bands;
- **times** in seconds or in bars of the music (`b21`, `b21+4` four eighth notes later), so that a cut follows the
  music when the music changes; `hit` and `hit_at` put a step of a clip at a time;
- **texts** in the fonts of the game, a bitmap font with its description or a sheet of cells: lines, a ribbon, a
  picture, a stack of pictures and lines, with a fade, a slide and a dim of the picture under them;
- **sound**: the music alone, or the music with the sound of the game of each shot under it, limited and brought to a
  loudness.

```bash
python3 -I scripts/trailer.py edit.json --plan                    # the shots and their times
python3 -I scripts/trailer.py edit.json sheet.png --proof         # one picture for each shot
python3 -I scripts/trailer.py edit.json stills --stills b21,47.2  # full pictures at these times
python3 -I scripts/trailer.py edit.json part.mp4 --from 45 --to 60
python3 -I scripts/trailer.py edit.json trailer.mp4 --crf 20 --preset slow
```

It needs Python 3 with numpy and Pillow, scipy when the list mixes the sound of the game, and ffmpeg with ffprobe.
`--plan` needs Python alone.

## What a game keeps

The engine has the tool that draws. A game keeps what is its own, in a folder of its repository:

- a recorder: a small program, in its test sources, that plays the game without a window by fixed steps, from a seed
  and a script of inputs, and gives each step to the `TakeRecorder` of the engine
  ([`features/take-recording.md`](features/take-recording.md)): the frame captured from the renderer, the sound of the
  software mixer at 48 kHz, and a mark for each thing worth showing;
- the list of its takes, each with its arguments and the steps of its moments;
- the edit list, and the script of its music when the music is made for the trailer.

The clips are not committed: the recorder makes them again from the list of takes.

## Tests

`TrailerTest` of [`scripts/test-ci.py`](../scripts/test-ci.py): the times, the shots and the profiles of an edit list
with Python alone; then, where numpy, Pillow and ffmpeg are installed, a trailer of two shots drawn from a clip made by
the test, with a ribbon and the sound of the clip, whose pixels, size, frame count and loudness are checked. The
structural job of the build has no numpy: it runs the first three and skips the last, which is run by hand after a
change of the tool.

## Not done

- The loop that plays a game for a take and its script of inputs: each game writes them, from its scenes.
- A check of a trailer by ear or by eye: the tool gives pictures and numbers, a person judges the result.
