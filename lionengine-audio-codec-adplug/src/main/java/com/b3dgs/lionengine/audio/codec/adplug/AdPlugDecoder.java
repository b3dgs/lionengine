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
package com.b3dgs.lionengine.audio.codec.adplug;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.b3dgs.adplug.AdPlug;
import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.AudioStreamDecoder;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmSource;

/**
 * Decoder of AdLib music, the OPL2 and OPL3 formats of AdPlug, entirely or by streaming, on the desktop and on Android
 * (ADR-0368, REQ-AUDIO-002, REQ-AUDIO-006).
 *
 * <p>
 * AdPlug recognizes some formats by the extension of their file only, so a decoder plays the format of one extension,
 * given at creation, one of {@link #getExtensions()}. It is registered by the game for that extension, never
 * discovered (ADR-0020), most often for the long sounds only:
 * </p>
 *
 * <pre>
 * loader.setDecoder("lds", new AdPlugDecoder("lds"));
 * loader.setDecoder("ksm", new AdPlugDecoder("ksm", companions, AdPlugEmulator.WOODY, 44_100, maxFrames));
 * </pre>
 *
 * <p>
 * A music is the data of a player routine that AdPlug runs on an emulated OPL chip ({@link AdPlugEmulator}): the
 * frames are emulated as they are read, 16-bit stereo at the sample rate of the decoder. Some formats read other files
 * besides the music (the instruments of KSM, ROL, MUS, IMS and Sierra music): the game gives them at creation, by file
 * name, case ignored. One subsong is played once: subsong 1, or the one given to {@link #open(InputStream, int)} and
 * {@link #decode(InputStream, int)}, which {@code LongSoundLoader.stream(key, track)} and {@code decode(key, track)}
 * use (ADR-0359); a looping long sound starts it again (ADR-0069). It ends where its player reports the end of the
 * song, which most songs would follow by a jump back to their start, or after 10 minutes. Refused with an
 * {@link AudioDecodingException}: a file AdPlug does not play (it tries the players of the extension first, then the
 * players that recognize their data), a companion file it needs and is not given, a subsong the file does not have,
 * an empty file, a file of more than {@link #MAX_FILE_BYTES} bytes, and a replay failure while reading. By
 * {@link #decode(InputStream)} only, a subsong above the frame limit.
 * </p>
 *
 * <p>
 * Natives: the game adds the AdPlug natives of its platforms, {@code com.b3dgs:adplug} with the classifier
 * {@code natives-linux}, {@code natives-linux-arm64}, {@code natives-linux-arm32}, {@code natives-linux-x86},
 * {@code natives-macos}, {@code natives-windows}, {@code natives-windows-arm64} or {@code natives-windows-x86} on the
 * desktop, the AAR {@code android} on Android. Without them, creating a decoder throws an {@link UnsatisfiedLinkError}.
 * </p>
 *
 * <p>
 * Memory: the decoder keeps a copy of its companion files; the whole music file is read into memory when a sound is
 * opened; each open source holds a native decoder (the player and the emulated chip, a few hundred kilobytes at
 * most), released when its subsong ends or fails, or when the source is closed: the long sounds close it when they
 * stop reading it (ADR-0359). Reading a source allocates nothing.
 * </p>
 *
 * <p>
 * Threads: thread-safe and immutable; each source is independent and read by one thread at a time (ADR-0068); the
 * sources of the {@link AdPlugEmulator#WOODY} emulator decode one at a time.
 * </p>
 *
 * @since 11.0.0
 */
public final class AdPlugDecoder implements AudioStreamDecoder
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
    /** Largest music or companion file accepted: 4,194,304 bytes (4 MiB). */
    public static final int MAX_FILE_BYTES = 4 * 1024 * 1024;
    /** Largest number of companion files: 15. */
    public static final int MAX_COMPANIONS = AdPlug.MAX_COMPANIONS;
    /** Longest name of a companion file: 255 characters. */
    public static final int MAX_NAME = AdPlug.MAX_NAME;

    /**
     * Returns the extensions of the formats AdPlug plays, as it recognizes them in a file name: the extensions a
     * decoder can be created for.
     *
     * @return The extensions in lowercase, without their dot, sorted (unmodifiable).
     * @throws UnsatisfiedLinkError If the AdPlug natives of the running system are missing.
     */
    public static List<String> getExtensions()
    {
        return AdPlug.getExtensions();
    }

    /** The extension of the format, lowercase. */
    private final String extension;
    /** The file name given to AdPlug, which recognizes the format by its extension. */
    private final String name;
    /** The companion files by name, unmodifiable. */
    private final Map<String, byte[]> companions;
    /** The emulator. */
    private final AdPlugEmulator emulator;
    /** The sample rate in Hz. */
    private final int sampleRate;
    /** The frame limit of {@link #decode(InputStream)}. */
    private final int maxFrames;

    /**
     * Creates a decoder of a format without companion files, on the {@link AdPlugEmulator#NUKED} emulator, at
     * {@link #DEFAULT_SAMPLE_RATE}, with the {@link #DEFAULT_MAX_FRAMES} limit.
     *
     * @param extension The extension of the format, one of {@link #getExtensions()}, without dot, case ignored.
     * @throws IllegalArgumentException If the extension is {@code null} or not played by AdPlug.
     * @throws UnsatisfiedLinkError If the AdPlug natives of the running system are missing.
     */
    public AdPlugDecoder(String extension)
    {
        this(extension, Collections.emptyMap(), AdPlugEmulator.NUKED, DEFAULT_SAMPLE_RATE, DEFAULT_MAX_FRAMES);
    }

    /**
     * Creates a decoder.
     *
     * @param extension The extension of the format, one of {@link #getExtensions()}, without dot, case ignored.
     * @param companions The files the format reads besides the music, by file name without folder, case ignored by
     *            AdPlug (copied, at most {@link #MAX_COMPANIONS}, each name of at most {@link #MAX_NAME} characters,
     *            each file of 1 to {@link #MAX_FILE_BYTES} bytes); for example {@code insts.dat} for KSM,
     *            {@code standard.bnk} for ROL.
     * @param emulator The emulator of the OPL chip.
     * @param sampleRate The sample rate of the decoded frames in Hz, from 8,000 to 96,000.
     * @param maxFrames The frame limit of {@link #decode(InputStream)} (positive).
     * @throws IllegalArgumentException If the extension is {@code null} or not played by AdPlug, a companion file is
     *             refused, the emulator is {@code null}, the rate is out of range or the limit not positive.
     * @throws UnsatisfiedLinkError If the AdPlug natives of the running system are missing.
     */
    public AdPlugDecoder(String extension,
                         Map<String, byte[]> companions,
                         AdPlugEmulator emulator,
                         int sampleRate,
                         int maxFrames)
    {
        super();

        AdPlugDecoding.checkSettings(sampleRate, maxFrames);
        if (emulator == null)
        {
            throw new IllegalArgumentException("Emulator must not be null");
        }
        this.companions = AdPlugDecoding.companions(companions);
        this.extension = AdPlugDecoding.extension(extension);
        name = "music." + this.extension;
        this.emulator = emulator;
        this.sampleRate = sampleRate;
        this.maxFrames = maxFrames;
    }

    /**
     * Returns the extension of the format.
     *
     * @return The extension in lowercase, without dot.
     */
    public String getExtension()
    {
        return extension;
    }

    /**
     * Returns the emulator of the OPL chip.
     *
     * @return The emulator.
     */
    public AdPlugEmulator getEmulator()
    {
        return emulator;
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
     * The subsong is emulated in blocks of at most {@link #BLOCK_FRAMES} frames, each allocated only within the frame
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
     * The track is the subsong, from 1. It is emulated in blocks of at most {@link #BLOCK_FRAMES} frames, each
     * allocated only within the frame limit, then copied into the returned buffer.
     * </p>
     */
    @Override
    public PcmBuffer decode(InputStream input, int track) throws IOException
    {
        return AdPlugDecoding.decode(openSource(input, track), maxFrames);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Reads the whole file and starts the player on subsong 1; no frame is decoded yet. The frame limit does not apply.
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
     * The track is the subsong, from 1. Reads the whole file and starts the player on the subsong; no frame is decoded
     * yet. The frame limit does not apply.
     * </p>
     */
    @Override
    public PcmSource open(InputStream input, int track) throws IOException
    {
        return openSource(input, track);
    }

    /**
     * Reads a file and opens a subsong.
     *
     * @param input The stream of the file, read to its end and not closed.
     * @param track The subsong, from 1.
     * @return The source of the subsong.
     * @throws IOException If reading the stream fails.
     * @throws AudioDecodingException If the file is refused or has no such subsong.
     * @throws IllegalArgumentException If the subsong is below 1 or the stream is {@code null}.
     */
    private AdPlugSource openSource(InputStream input, int track) throws IOException
    {
        AdPlugDecoding.checkTrack(track);
        final byte[] data = AdPlugDecoding.readAll(input, MAX_FILE_BYTES);
        return AdPlugSource.open(name, data, companions, track, sampleRate, emulator);
    }
}
