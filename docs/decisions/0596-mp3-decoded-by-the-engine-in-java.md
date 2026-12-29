# ADR-0596 — MP3 decoded by the engine in Java

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: project owner (MP3 sound, on every platform, the App Store included); agent, for the decoder and its limits
- Related requirements: `REQ-AUDIO-002`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0033](0033-media-defaults-module-names-filters-graphics-data-audio.md) and [ADR-0073](0073-audio-codec-ogg-desktop-ogg-vorbis-decoder.md) with a second compressed format

## Context

MP3 is the format a game receives most often after WAV, and the engine did not read it. The patents on MP3 ended in 2017. The license of a decoder is the remaining question: the application store permission of [ADR-0566](0566-application-store-permission-added-to-the-gpl.md) covers the code of the project only, so a library under the LGPL, as JOrbis, leaves an iOS game with a duty the permission does not lift. A library must also run on Android, on iOS through RoboVM and in a page through TeaVM.

## Decision

1. The project decodes MP3 itself, in a shared optional module, `audio-codec-mp3`, without any library: MPEG-1, MPEG-2 and MPEG-2.5 Layer III, mono and stereo, at a constant or a variable bitrate. One class is public, `Mp3Decoder`, an `AudioStreamDecoder` the game registers for `mp3`.
2. The decoder is written from the description of the format. The Huffman code tables come from minimp3, which its authors dedicate to the public domain (CC0-1.0): the module is entirely under the license of the engine and its permission.
3. The silence an encoder adds at both ends is removed when the file tells its length (the Xing, Info or VBRI header with the delay and the padding of LAME, Lavf or Lavc): such a file loops without gap. A file without this header plays from its first sample to its last one, that silence included.
4. As for OGG Vorbis, a corrupted, truncated or unsupported file is refused with an `AudioDecodingException`, not patched: a game ships its files, and a broken one is a defect to see. Tags at both ends are skipped.
5. Free bitrate, Layer I and Layer II are refused.

## Options considered

- A decoder of the project (chosen): one code and the same samples on every platform, no license to carry.
- JLayer or another Java library: LGPL, unmaintained.
- minimp3 through JNI: a native library for each system, and nothing in a page.
- The decoders of the platforms (`MediaCodec`, Audio Toolbox, Web Audio): four pieces of code, four behaviors at the ends of a file, and nothing on the desktop.

## Consequences

- Positive consequences: a game plays MP3 on every platform of the engine, in the App Store too.
- Costs / constraints: about 3,800 lines to maintain, tables and Javadoc included; the decoding costs more than the one of WAV, on the decoder thread.
- Impact on modules and APIs: new shared module `audio-codec-mp3`, depending on `audio-api` only; no other API changes.
- Impact on tests and documentation (including Android/DEX compatibility): test files made by the project and compared with their decodings by ffmpeg, on the JVM, on Android and in a page; plain `java.io` and `java.util`, nothing to desugar.

## Validation

MP3 sound asked for by the project owner on 2026-12-29, among the features approved for the first group of additions.
