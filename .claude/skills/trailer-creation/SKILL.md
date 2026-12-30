---
name: trailer-creation
description: Make or fix the trailer of a game built with LionEngine, from recorded takes, an edit list on the bars of the music and scripts/trailer.py, with checks that need no screen and no sound device.
---

# Trailer of a game

Read [Making a trailer](../../../docs/trailer.md): the tool, the edit list and what a game keeps. In a game repository the
tool is `scripts/trailer.py` of the engine checkout at the pinned revision. The order below is the one that costs the
least: each step is cheap to redo, and the whole trailer is drawn once.

1. **Brief.** Write the length, the sections with what each shows, and the words on screen. Ask together about what the
   owner did not say and that changes the takes: the size of the picture, the music, the end card.
2. **Music first.** Choose a tempo whose beat is a whole number of frames at 60 a second (34 frames is 105.9 beats a
   minute), so that every bar starts on a frame. Write down the bar of each section and of each accent. A music made by
   a script is made again when a section moves.
3. **Recorder.** In the test sources of the game, play it without a window, by fixed steps of 1/60 second, from a
   seed and a script of inputs, and give each step to a `TakeRecorder` of the engine
   ([Take recording](../../../docs/features/take-recording.md), example `TakeRecordingTest`): the frame captured at the
   logical size, never scaled, the sound of a `SoftwareMixer` at 48 kHz, and a mark for each thing worth showing (step,
   what happened). The same arguments give the same take. Hide what a trailer does not show: hints, tutorials, a
   pointer.
4. **Takes.** List them in one file: name, arguments, first and last step, a note. Record several for each scene, and
   each important scene in more than one light or place, all in one run in the background. A take is found again by its
   name, never by a path typed by hand.
5. **Scout without watching.** Find the moments in the marks (`<take>.tsv`), then look at one sheet of small pictures around a
   step. Read a full picture only to judge a detail. Note the step of each moment in the list of takes.
6. **Edit list.** One shot for each line: where it starts on the bars, the clip, its step. Put an action on its accent
   with `hit` and `hit_at` instead of counting frames. Captions say what the player does, in few words.
   `--plan` prints the times; a cut belongs on the first beat of a section.
7. **Look before drawing all.** `--proof` gives one picture for each shot, `--stills` the frames around a cut or a
   text, `--from` and `--to` a part with its sound. Fix the list and repeat: seconds each time.
8. **Draw once**, then measure what nobody can watch or hear in a container: the size, the frame count and the
   duration with `ffprobe`, the loudness line the tool prints (near -14 LUFS, a true peak under -1 dBFS), a proof sheet
   of the final file. Say in the report that nobody listened when there was no sound device.
9. **Deliver** the video to the owner. Commit the scripts, the list of takes, the edit list and the music script as the
   owner says; never the clips, which are large and made again by the recorder.

What goes wrong:

- A game that changes its view or fades at a moment gives a frame of one colour near it: read the frames around each
  cut that follows an action, and move the cut by a few frames.
- A text drawn before a fade stays bright over a black picture: the tool draws fades last, keep it so in a card of the
  end.
- Pixel art scaled by a fraction shimmers: record and draw at the logical size, or scale by a whole number in the
  chain of the kind of clip; `--pix yuv444p` keeps a colour for each pixel.
- The sound of the game recorded 10 dB under the music is not heard: set `sound.level` near 0 and listen to the
  numbers, a shot at a time.
- A recorder started in the background of a command that returns is stopped with it: run it as a background task of
  the tool, and read its log when it ends.
