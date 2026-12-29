#!/bin/bash
# Generates the MP3 test files of lionengine-audio-codec-mp3 and their decodings by ffmpeg (ADR-0596).
# Deterministic: tones and seeded noise bursts of the ffmpeg lavfi source, encoded with libmp3lame, bit-exact flags, no
# metadata. The bursts make the encoder use short blocks. Verified with ffmpeg 6.1.1 and LAME 3.100.
# The references (*.reference.wav) are the 16-bit samples of the float decoder of ffmpeg, without dither.
# Usage: src/test/generate-mp3.sh (from lionengine-audio-codec-mp3), then update the provenance date if they change.
set -e
TOOLS="$(cd "$(dirname "$0")" && pwd)"
cd "$TOOLS/resources/com/b3dgs/lionengine/audio/codec/mp3"
F="-map_metadata -1 -fflags +bitexact -flags:a +bitexact -id3v2_version 0"
LEFT="0.3*sin(2*PI*440*t)+0.3*(2*random(0)-1)*gt(sin(2*PI*9*t)\,0.95)"
RIGHT="0.3*sin(2*PI*660*t)+0.2*(2*random(1)-1)*gt(sin(2*PI*7*t)\,0.95)"
# enc <file> <channels expression> <rate> <seconds> <options of the encoder>
enc() {
  local file=$1 source=$2 rate=$3 seconds=$4
  shift 4
  ffmpeg -hide_banner -loglevel error -y -f lavfi -i "aevalsrc=$source:d=$seconds:s=$rate" -c:a libmp3lame "$@" $F "$file"
}
enc mono-22050.mp3 "$LEFT" 22050 0.5 -b:a 32k
enc mono-11025.mp3 "$LEFT" 11025 0.5 -b:a 16k
enc mono-8000.mp3 "$LEFT" 8000 0.5 -b:a 16k
enc stereo-44100.mp3 "$LEFT|$RIGHT" 44100 0.25 -q:a 4
enc long-mono-22050.mp3 "$LEFT" 22050 5 -b:a 24k
enc no-header-32000.mp3 "$LEFT|$RIGHT" 32000 0.25 -b:a 64k -write_xing 0
enc joint.mp3 "$LEFT|$RIGHT" 48000 0.25 -b:a 96k
python3 -I "$TOOLS/patch-mp3.py" intensity joint.mp3 intensity-48000.mp3
# Clicks: no granule changed to mixed blocks comes before another one of short blocks, where ffmpeg drops an overlap that
# no encoder leaves.
enc short.mp3 "0.3*sin(2*PI*440*t)+0.6*lt(mod(t\,0.05)\,0.0005)" 44100 0.5 -b:a 48k
python3 -I "$TOOLS/patch-mp3.py" mixed short.mp3 mixed-44100.mp3
rm joint.mp3 short.mp3
for f in mono-22050 mono-11025 mono-8000 stereo-44100 no-header-32000 intensity-48000 mixed-44100; do
  ffmpeg -hide_banner -loglevel error -y -i $f.mp3 -c:a pcm_s16le -map_metadata -1 -fflags +bitexact -flags:a +bitexact $f.reference.wav
done
ffmpeg -hide_banner -loglevel error -y -f lavfi -i "sine=frequency=440:sample_rate=44100" -t 0.1 -c:a mp2 $F -f mp2 layer-2.mp2
