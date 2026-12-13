/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.audio.codec.sc68;

import java.io.IOException;
import java.io.InputStream;

import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.AudioStreamDecoder;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmSource;

/**
 * Decoder of Atari ST and Amiga music files, SC68 and SNDH, entirely or by streaming, on the sc68 emulator, on the
 * desktop and on Android (ADR-0358, REQ-AUDIO-002, REQ-AUDIO-006).
 *
 * <p>
 * Registered by the game for the extensions it uses, never discovered (ADR-0020), most often for the long sounds only:
 * </p>
 *
 * <pre>
 * final Sc68Decoder sc68 = new Sc68Decoder();
 * loader.setDecoder("sc68", sc68);
 * loader.setDecoder("sndh", sc68);
 * </pre>
 *
 * <p>
 * A music is 68000 code and data that sc68 runs on an emulated Atari ST (YM-2149 sound chip, STE DMA sound) or Amiga
 * (Paula): the frames are emulated as they are read, 16-bit stereo at the sample rate of the decoder. One track is
 * played once: track 1, or the track given to {@link #open(InputStream, int)} and {@link #decode(InputStream, int)},
 * which {@code LongSoundLoader.stream(key, track)} and {@code decode(key, track)} use (ADR-0359); a looping long sound
 * starts it again (ADR-0069). Its length is the one its file states; a track without one plays 3 minutes, the default
 * of sc68. Accepted: SC68 files, packed with gzip or ICE or not, and SNDH files. Refused with an
 * {@link AudioDecodingException}: a file sc68 does not load, a music needing a replay routine of the sc68 data that
 * this build leaves out (a {@code RE} chunk), an SC68 file shorter than its header declares (truncated), a track the
 * file does not have, a file of more than {@link #MAX_FILE_BYTES} bytes, and an emulation failure while reading. By
 * {@link #decode(InputStream)} only, a track above the frame limit.
 * </p>
 *
 * <p>
 * Natives: the game adds the sc68 natives of its platforms, {@code com.b3dgs:sc68} with the classifier
 * {@code natives-linux}, {@code natives-linux-arm64}, {@code natives-linux-arm32}, {@code natives-linux-x86},
 * {@code natives-macos}, {@code natives-windows}, {@code natives-windows-arm64} or {@code natives-windows-x86} on the
 * desktop, the AAR {@code android} on Android. Without them, creating a decoder throws an {@link UnsatisfiedLinkError}.
 * </p>
 *
 * <p>
 * Memory: the whole file is read into memory when a sound is opened; each open source holds a native decoder of about
 * the memory of the emulated machine, released when its track ends or fails, or when the source is closed: the long
 * sounds close it when they stop reading it (ADR-0359). Reading a source allocates nothing.
 * </p>
 *
 * <p>
 * Threads: thread-safe and immutable; each source is independent and read by one thread at a time (ADR-0068).
 * </p>
 *
 * @since 11.0.0
 */
public final class Sc68Decoder implements AudioStreamDecoder
{
    /** Default sample rate of the decoded frames: 44,100 Hz; the mixer resamples to its own rate. */
    public static final int DEFAULT_SAMPLE_RATE = 44_100;
    /**
     * Default frame limit of {@link #decode(InputStream)}: 1,920,000 frames, the limit of {@code WavDecoder} and
     * {@code OggVorbisDecoder} (43.5 s at 44.1 kHz).
     */
    public static final int DEFAULT_MAX_FRAMES = 1_920_000;
    /** Frames of a block of {@link #decode(InputStream)}: 16,384, 64 KB of stereo samples. */
    public static final int BLOCK_FRAMES = 16_384;
    /** Largest file accepted: 4,194,304 bytes (4 MiB), above the memory of the emulated machines. */
    public static final int MAX_FILE_BYTES = 4 * 1024 * 1024;

    /** The sample rate in Hz. */
    private final int sampleRate;
    /** The frame limit of {@link #decode(InputStream)}. */
    private final int maxFrames;

    /**
     * Creates a decoder at {@link #DEFAULT_SAMPLE_RATE}, with the {@link #DEFAULT_MAX_FRAMES} limit.
     *
     * @throws UnsatisfiedLinkError If the sc68 natives of the running system are missing.
     */
    public Sc68Decoder()
    {
        this(DEFAULT_SAMPLE_RATE, DEFAULT_MAX_FRAMES);
    }

    /**
     * Creates a decoder.
     *
     * @param sampleRate The sample rate of the decoded frames in Hz, from 8,000 to 96,000.
     * @param maxFrames The frame limit of {@link #decode(InputStream)} (positive).
     * @throws IllegalArgumentException If the rate is out of range or the limit not positive.
     * @throws UnsatisfiedLinkError If the sc68 natives of the running system are missing.
     */
    public Sc68Decoder(int sampleRate, int maxFrames)
    {
        super();

        Sc68Decoding.checkSettings(sampleRate, maxFrames);
        com.b3dgs.sc68.Sc68.load();
        this.sampleRate = sampleRate;
        this.maxFrames = maxFrames;
    }

    /**
     * Returns the sample rate of the decoded frames.
     *
     * @return The rate in Hz.
     */
    public int getSampleRate()
    {
        return sampleRate;
    }

    /**
     * Returns the frame limit of {@link #decode(InputStream)}.
     *
     * @return The largest number of frames decoded (positive).
     */
    public int getMaxFrames()
    {
        return maxFrames;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The track is emulated in blocks of at most {@link #BLOCK_FRAMES} frames, each allocated only within the frame
     * limit, then copied into the returned buffer.
     * </p>
     */
    @Override
    public PcmBuffer decode(InputStream input) throws IOException
    {
        return decode(input, 1);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The track is emulated in blocks of at most {@link #BLOCK_FRAMES} frames, each allocated only within the frame
     * limit, then copied into the returned buffer.
     * </p>
     */
    @Override
    public PcmBuffer decode(InputStream input, int track) throws IOException
    {
        return Sc68Decoding.decode(openSource(input, track), maxFrames);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Reads the whole file and starts the emulation of the track; no frame is decoded yet. The frame limit does not
     * apply.
     * </p>
     */
    @Override
    public PcmSource open(InputStream input) throws IOException
    {
        return open(input, 1);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Reads the whole file and starts the emulation of the track; no frame is decoded yet. The frame limit does not
     * apply.
     * </p>
     */
    @Override
    public PcmSource open(InputStream input, int track) throws IOException
    {
        return openSource(input, track);
    }

    /**
     * Reads a file and opens a track.
     *
     * @param input The stream of the file, read to its end and not closed.
     * @param track The track, from 1.
     * @return The source of the track.
     * @throws IOException If reading the stream fails.
     * @throws AudioDecodingException If the file is refused or has no such track.
     * @throws IllegalArgumentException If the track is below 1.
     */
    private Sc68Source openSource(InputStream input, int track) throws IOException
    {
        Sc68Decoding.checkTrack(track);
        final byte[] data = Sc68Decoding.readAll(input, MAX_FILE_BYTES, "SC68");
        Sc68File.checkComplete(data);
        return Sc68Source.open(data, track, sampleRate);
    }
}
