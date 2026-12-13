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
package com.b3dgs.lionengine.audio.codec.adlmidi;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import com.b3dgs.adlmidi.AdlMidi;
import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.AudioStreamDecoder;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmSource;

/**
 * Decoder of MIDI music played on an emulated OPL3 chip by libADLMIDI, entirely or by streaming, on the desktop and on
 * Android (ADR-0369, REQ-AUDIO-002, REQ-AUDIO-006).
 *
 * <p>
 * A decoder plays the formats of one extension, given at creation, one of {@link #getExtensions()}: {@code mid},
 * {@code midi}, {@code kar}, {@code smf} and {@code rmi} a Standard MIDI File or a RIFF MIDI file; {@code xmi} an
 * XMIDI file, whose songs are its tracks; {@code mus} a DMX MUS (Doom) or an EA MUS file; {@code hmi} and {@code hmp}
 * the two HMI formats; {@code gmf} a GMF file; {@code cmf} a Creative Music File, with its own instruments; {@code imf}
 * and {@code wlf} an id Software Music File, and {@code klm} a Wacky Wheels file, which write the OPL registers
 * themselves. The format is detected from the bytes and must be one of the extension. The decoder is registered by the
 * game for that extension, never discovered (ADR-0020), most often for the long sounds only:
 * </p>
 *
 * <pre>
 * loader.setDecoder("mid", new AdlMidiDecoder("mid"));
 * loader.setDecoder("xmi", new AdlMidiDecoder("xmi", bankFile, AdlMidiEmulator.DOSBOX, 44_100, maxFrames));
 * </pre>
 *
 * <p>
 * A music plays its notes with the instruments of a bank on an emulated OPL3 chip ({@link AdlMidiEmulator}): the frames
 * are emulated as they are read, 16-bit stereo at the sample rate of the decoder. The bank is an embedded bank of
 * libADLMIDI chosen by its number ({@link #getBanks()}, {@link #getBankName(int)}; {@link #DEFAULT_BANK} by default),
 * or a WOPL bank file the game gives at creation. One song is played once, to its end event, its loop points ignored:
 * song 1, or the one given to {@link #open(InputStream, int)} and {@link #decode(InputStream, int)}, which
 * {@code LongSoundLoader.stream(key, track)} and {@code decode(key, track)} use (ADR-0359); a looping long sound starts
 * it again (ADR-0069). A song that has not ended after 10 minutes ends there. Refused with an
 * {@link AudioDecodingException}: a file that is not a music of a format of the extension, a truncated file, a bank
 * file libADLMIDI cannot read, a song the file does not have, an empty file, a file of more than
 * {@link #MAX_FILE_BYTES} bytes, and a replay failure while reading. By {@link #decode(InputStream)} only, a song above
 * the frame limit.
 * </p>
 *
 * <p>
 * Natives: the game adds the libADLMIDI natives of its platforms, {@code com.b3dgs:adlmidi} with the classifier
 * {@code natives-linux}, {@code natives-linux-arm64}, {@code natives-linux-arm32}, {@code natives-linux-x86},
 * {@code natives-macos}, {@code natives-windows}, {@code natives-windows-arm64} or {@code natives-windows-x86} on the
 * desktop, the AAR {@code android} on Android. Without them, creating a decoder throws an {@link UnsatisfiedLinkError}.
 * </p>
 *
 * <p>
 * Memory: the decoder keeps a copy of its bank file; the whole music file is read into memory when a sound is opened;
 * each open source holds a native decoder (the sequencer, the bank and two emulated chips, about 0.9 MB), released when
 * its song ends or fails, or when the source is closed: the long sounds close it when they stop reading it (ADR-0359).
 * Reading a source allocates nothing.
 * </p>
 *
 * <p>
 * Threads: thread-safe and immutable; each source is independent and read by one thread at a time (ADR-0068).
 * </p>
 *
 * @since 11.0.0
 */
public final class AdlMidiDecoder implements AudioStreamDecoder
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
    /** Largest music or bank file accepted: 4,194,304 bytes (4 MiB). */
    public static final int MAX_FILE_BYTES = 4 * 1024 * 1024;
    /** The embedded bank played by default: 0, the AIL set of The Fat Man. */
    public static final int DEFAULT_BANK = AdlMidi.BANK_DEFAULT;
    /** The bank of a decoder playing on a bank file, as {@link #getBank()} gives it: -1. */
    public static final int BANK_FILE = AdlMidi.BANK_FILE;

    /**
     * Returns the extensions of the formats libADLMIDI plays: the extensions a decoder can be created for.
     *
     * @return The extensions in lowercase, without their dot, sorted (unmodifiable).
     * @throws UnsatisfiedLinkError If the libADLMIDI natives of the running system are missing.
     */
    public static List<String> getExtensions()
    {
        return AdlMidi.getExtensions();
    }

    /**
     * Returns the number of embedded banks: a decoder plays on a bank from 0 to this number minus 1.
     *
     * @return The number of banks, from 1.
     * @throws UnsatisfiedLinkError If the libADLMIDI natives of the running system are missing.
     */
    public static int getBanks()
    {
        return AdlMidi.getBanks();
    }

    /**
     * Returns the name of an embedded bank: the games its instruments come from, or the author of the set.
     *
     * @param bank The bank, from 0 to {@link #getBanks()} minus 1.
     * @return The name.
     * @throws IllegalArgumentException If the bank is out of range.
     * @throws UnsatisfiedLinkError If the libADLMIDI natives of the running system are missing.
     */
    public static String getBankName(int bank)
    {
        return AdlMidi.getBankName(AdlMidiDecoding.bank(bank));
    }

    /** The extension of the formats, lowercase. */
    private final String extension;
    /** The file name given to libADLMIDI, which checks the format against its extension. */
    private final String name;
    /** The embedded bank, or {@link #BANK_FILE}. */
    private final int bank;
    /** The bank file, or {@code null} to play on the embedded bank. */
    private final byte[] bankFile;
    /** The emulator. */
    private final AdlMidiEmulator emulator;
    /** The sample rate in Hz. */
    private final int sampleRate;
    /** The frame limit of {@link #decode(InputStream)}. */
    private final int maxFrames;

    /**
     * Creates a decoder of the formats of an extension, on the embedded bank {@link #DEFAULT_BANK}, the
     * {@link AdlMidiEmulator#NUKED} emulator, at {@link #DEFAULT_SAMPLE_RATE}, with the {@link #DEFAULT_MAX_FRAMES}
     * limit.
     *
     * @param extension The extension of the formats, one of {@link #getExtensions()}, without dot, case ignored.
     * @throws IllegalArgumentException If the extension is {@code null} or not played by libADLMIDI.
     * @throws UnsatisfiedLinkError If the libADLMIDI natives of the running system are missing.
     */
    public AdlMidiDecoder(String extension)
    {
        this(extension, DEFAULT_BANK, AdlMidiEmulator.NUKED, DEFAULT_SAMPLE_RATE, DEFAULT_MAX_FRAMES);
    }

    /**
     * Creates a decoder playing on an embedded bank.
     *
     * @param extension The extension of the formats, one of {@link #getExtensions()}, without dot, case ignored.
     * @param bank The embedded bank, from 0 to {@link #getBanks()} minus 1.
     * @param emulator The emulator of the OPL3 chip.
     * @param sampleRate The sample rate of the decoded frames in Hz, from 8,000 to 96,000.
     * @param maxFrames The frame limit of {@link #decode(InputStream)} (positive).
     * @throws IllegalArgumentException If the extension is {@code null} or not played by libADLMIDI, the bank is out of
     *             range, the emulator is {@code null}, the rate is out of range or the limit not positive.
     * @throws UnsatisfiedLinkError If the libADLMIDI natives of the running system are missing.
     */
    public AdlMidiDecoder(String extension, int bank, AdlMidiEmulator emulator, int sampleRate, int maxFrames)
    {
        this(extension, AdlMidiDecoding.bank(bank), null, emulator, sampleRate, maxFrames);
    }

    /**
     * Creates a decoder playing on a bank file.
     *
     * @param extension The extension of the formats, one of {@link #getExtensions()}, without dot, case ignored.
     * @param bankFile The bytes of a WOPL bank file, as the OPL3 Bank Editor saves it (copied, 1 to
     *            {@link #MAX_FILE_BYTES} bytes); libADLMIDI reads it at each opening, and refuses the music when it
     *            cannot.
     * @param emulator The emulator of the OPL3 chip.
     * @param sampleRate The sample rate of the decoded frames in Hz, from 8,000 to 96,000.
     * @param maxFrames The frame limit of {@link #decode(InputStream)} (positive).
     * @throws IllegalArgumentException If the extension is {@code null} or not played by libADLMIDI, the bank file is
     *             {@code null}, empty or too large, the emulator is {@code null}, the rate is out of range or the limit
     *             not positive.
     * @throws UnsatisfiedLinkError If the libADLMIDI natives of the running system are missing.
     */
    public AdlMidiDecoder(String extension, byte[] bankFile, AdlMidiEmulator emulator, int sampleRate, int maxFrames)
    {
        this(extension, BANK_FILE, AdlMidiDecoding.bankFile(bankFile), emulator, sampleRate, maxFrames);
    }

    /**
     * Creates a decoder.
     *
     * @param extension The extension of the formats.
     * @param bank The embedded bank, checked, or {@link #BANK_FILE}.
     * @param bankFile The copy of the bank file, checked, or {@code null}.
     * @param emulator The emulator.
     * @param sampleRate The sample rate in Hz.
     * @param maxFrames The frame limit.
     * @throws IllegalArgumentException If the extension, the emulator, the rate or the limit is refused.
     * @throws UnsatisfiedLinkError If the libADLMIDI natives of the running system are missing.
     */
    private AdlMidiDecoder(String extension,
                           int bank,
                           byte[] bankFile,
                           AdlMidiEmulator emulator,
                           int sampleRate,
                           int maxFrames)
    {
        super();

        AdlMidiDecoding.checkSettings(sampleRate, maxFrames);
        this.emulator = AdlMidiDecoding.checkEmulator(emulator);
        this.extension = AdlMidiDecoding.extension(extension);
        name = "music." + this.extension;
        this.bank = bank;
        this.bankFile = bankFile;
        this.sampleRate = sampleRate;
        this.maxFrames = maxFrames;
    }

    /**
     * Returns the extension of the formats.
     *
     * @return The extension in lowercase, without dot.
     */
    public String getExtension()
    {
        return extension;
    }

    /**
     * Returns the bank the music plays on.
     *
     * @return The embedded bank, or {@link #BANK_FILE} for a bank file.
     */
    public int getBank()
    {
        return bank;
    }

    /**
     * Returns the emulator of the OPL3 chip.
     *
     * @return The emulator.
     */
    public AdlMidiEmulator getEmulator()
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
     * The first song is emulated in blocks of at most {@link #BLOCK_FRAMES} frames, each allocated only within the
     * frame limit, then copied into the returned buffer.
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
     * The track is the song, from 1: an XMIDI file holds several, the other formats one. It is emulated in blocks of
     * at most {@link #BLOCK_FRAMES} frames, each allocated only within the frame limit, then copied into the returned
     * buffer.
     * </p>
     */
    @Override
    public PcmBuffer decode(InputStream input, int track) throws IOException
    {
        return AdlMidiDecoding.decode(openSource(input, track), maxFrames);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Reads the whole file and starts the first song; no frame is decoded yet. The frame limit does not apply.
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
     * The track is the song, from 1: an XMIDI file holds several, the other formats one. Reads the whole file and
     * starts the song; no frame is decoded yet. The frame limit does not apply.
     * </p>
     */
    @Override
    public PcmSource open(InputStream input, int track) throws IOException
    {
        return openSource(input, track);
    }

    /**
     * Reads a file and opens a song.
     *
     * @param input The stream of the file, read to its end and not closed.
     * @param track The song, from 1.
     * @return The source of the song.
     * @throws IOException If reading the stream fails.
     * @throws AudioDecodingException If the file or the bank file is refused, or the file has no such song.
     * @throws IllegalArgumentException If the song is below 1 or the stream is {@code null}.
     */
    private AdlMidiSource openSource(InputStream input, int track) throws IOException
    {
        AdlMidiDecoding.checkTrack(track);
        final byte[] data = AdlMidiDecoding.readAll(input, MAX_FILE_BYTES);
        return AdlMidiSource.open(name, data, bank, bankFile, track, sampleRate, emulator);
    }
}
