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
import java.util.Arrays;

import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.b3dgs.lionengine.audio.AudioStreamDecoder;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmDecoding;
import com.b3dgs.lionengine.audio.PcmSource;

/**
 * Decoder of Amiga Sonic Arranger modules ({@code .sa}), entirely or by streaming, on the sc68 emulator, on the desktop
 * and on Android (ADR-0358, REQ-AUDIO-002, REQ-AUDIO-006).
 *
 * <p>
 * A Sonic Arranger module is data played by the 68000 player routine of the Sonic Arranger editor. Two kinds of files
 * are accepted:
 * </p>
 * <ul>
 * <li>a module with its player, as the editor saves it: the player (its jump table first) followed by the module;</li>
 * <li>a module alone, its data only, as games store their music: it needs a player, which the game gives to the
 * decoder, either the player alone or any module file with its player, from which the decoder takes it.</li>
 * </ul>
 *
 * <p>
 * The engine ships no player: the player is the code of the Sonic Arranger editor, a game asset with its own terms, as
 * the modules are. The decoder writes an SC68 music in memory, its own 68000 entry code calling the player, then the
 * player and the module, and sc68 runs it on an emulated Amiga (Paula): the init entry of the player, then its start
 * entry with the subsong, then its play entry once per tick at the tempo of the subsong.
 * </p>
 *
 * <p>
 * A game may give a replay rate instead, fractional, the same for every subsong (issue 1401): the rate at which the
 * original calls the player, such as a CIA timer of 709,379 / 14,321 = 49.534 Hz. The ticks are then spaced by
 * {@code 1 / rate} seconds on average, each one late by less than a millisecond, and the pitch is unchanged: the length
 * of a subsong becomes its ticks divided by the rate.
 * </p>
 *
 * <pre>
 * final SonicArrangerDecoder sa = new SonicArrangerDecoder(player); // the player bytes from the game data
 * decoders.set("sa", sa); // the AudioDecoders of the game </pre>
 *
 * <p>
 * One subsong is played once: subsong 1, or the track given to {@link #open(InputStream, int)} and {@link
 * #decode(InputStream, int)}, which {@code LongSoundLoader.stream(key, track)} and {@code decode(key, track)} use
 * (ADR-0359), for example a level music and its jingles in one module; its length is computed from its positions, rows
 * and speed (see the format notes of ADR-0358). A looping streamed long sound goes on where the player of the module
 * loops, at the restart position of the subsong, without opening the module again ({@link
 * com.b3dgs.lionengine.audio.PcmSource#continueLoop()}, ADR-0453); a fully decoded one loops at its first frame
 * (ADR-0069). The source keeps its emulator after the first play, until it is closed. Frames are 16-bit stereo at the
 * sample rate of the decoder. Refused with an {@link AudioDecodingException}: a file holding no module, a module alone
 * given to a decoder without a player, a subsong the module does not have or without length, a subsong outside its
 * positions or notes or longer than an hour (at its replay rate), whatever the other subsongs of the module, a file of
 * more than {@link Sc68Decoder#MAX_FILE_BYTES} bytes, and an emulation failure. By {@link #decode(InputStream)} only, a
 * subsong above the frame limit.
 * </p>
 *
 * <p>
 * Natives, memory and threads: as {@link Sc68Decoder}.
 * </p>
 *
 * @since 11.0.0
 */
public final class SonicArrangerDecoder implements AudioStreamDecoder
{
    /** Largest player accepted: 65,536 bytes (the player of the editor has 6,524). */
    public static final int MAX_PLAYER_BYTES = 65_536;
    /**
     * Lowest replay rate given to {@link #SonicArrangerDecoder(byte[], int, int, double)}: 1 Hz.
     *
     * @since 11.0.0
     */
    public static final double MIN_REPLAY_RATE = 1.0;
    /**
     * Highest replay rate given to {@link #SonicArrangerDecoder(byte[], int, int, double)}: 200 Hz.
     *
     * @since 11.0.0
     */
    public static final double MAX_REPLAY_RATE = 200.0;

    /** The opcode of the entries of the jump table of the player ({@code jmp d16(pc)}). */
    private static final int JUMP = 0x4EFA;
    /** The entries of the jump table of the player. */
    private static final int JUMP_ENTRIES = 7;
    /** The bytes of a jump table entry. */
    private static final int JUMP_SIZE = 4;
    /** The 68000 address the music is loaded at. */
    private static final int LOAD_ADDRESS = 0x8000;
    /** Name of the format, of the written music and in the messages. */
    private static final String NAME = "Sonic Arranger";
    /** Start of the messages about a subsong. */
    private static final String SUBSONG_TEXT = NAME + " subsong ";
    /** The track of the written music. */
    private static final int WRITTEN_TRACK = 1;
    /** Mask of a byte. */
    private static final int BYTE = 0xFF;
    /** Bits of a byte. */
    private static final int BITS = 8;

    /**
     * Tells if a file starts with the jump table of a player.
     *
     * @param data The file.
     * @return {@code true} if it does.
     */
    private static boolean hasPlayer(byte[] data)
    {
        boolean jumps = data.length >= JUMP_ENTRIES * JUMP_SIZE;
        for (int i = 0; jumps && i < JUMP_ENTRIES; i++)
        {
            jumps = ((data[i * JUMP_SIZE] & BYTE) << BITS | data[i * JUMP_SIZE + 1] & BYTE) == JUMP;
        }
        return jumps;
    }

    /**
     * Takes the player of the bytes a game gives: the player alone, or a module file with its player.
     *
     * @param bytes The bytes.
     * @return The player.
     * @throws IllegalArgumentException If the bytes do not start with the jump table of a player, or the player is
     *             larger than {@link #MAX_PLAYER_BYTES}.
     */
    private static byte[] player(byte[] bytes)
    {
        if (bytes == null || !hasPlayer(bytes))
        {
            throw new IllegalArgumentException("Not a Sonic Arranger player: no jump table at its start");
        }
        final int module = SonicArrangerModule.find(bytes, JUMP_ENTRIES * JUMP_SIZE);
        final int size = module < 0 ? bytes.length : module;
        if (size > MAX_PLAYER_BYTES)
        {
            throw new IllegalArgumentException("Sonic Arranger player of more than " + MAX_PLAYER_BYTES
                                               + " bytes: " + size);
        }
        return Arrays.copyOf(bytes, size);
    }

    /** The player for the modules alone, empty if none. */
    private final byte[] player;
    /** The sample rate in Hz. */
    private final int sampleRate;
    /** The frame limit of {@link #decode(InputStream)}. */
    private final int maxFrames;
    /** The replay rate in Hz, 0 for the tempo of each subsong. */
    private final double replayRate;

    /**
     * Creates a decoder of the modules with their player only, at
     * {@link Sc68Decoder#DEFAULT_SAMPLE_RATE}, with the {@link Sc68Decoder#DEFAULT_MAX_FRAMES} limit.
     *
     * @throws UnsatisfiedLinkError If the sc68 natives of the running system are missing.
     */
    public SonicArrangerDecoder()
    {
        this(new byte[0], Sc68Decoder.DEFAULT_SAMPLE_RATE, Sc68Decoder.DEFAULT_MAX_FRAMES);
    }

    /**
     * Creates a decoder of the modules with or without their player, at
     * {@link Sc68Decoder#DEFAULT_SAMPLE_RATE}, with the {@link Sc68Decoder#DEFAULT_MAX_FRAMES} limit.
     *
     * @param player The player for the modules alone: the player, or a module file with its player (copied, never
     *            {@code null}).
     * @throws IllegalArgumentException If the bytes hold no player, or a player larger than {@link #MAX_PLAYER_BYTES}.
     * @throws UnsatisfiedLinkError If the sc68 natives of the running system are missing.
     */
    public SonicArrangerDecoder(byte[] player)
    {
        this(player, Sc68Decoder.DEFAULT_SAMPLE_RATE, Sc68Decoder.DEFAULT_MAX_FRAMES);
    }

    /**
     * Creates a decoder playing every subsong at a replay rate instead of its tempo, at {@link
     * Sc68Decoder#DEFAULT_SAMPLE_RATE}, with the {@link Sc68Decoder#DEFAULT_MAX_FRAMES} limit (ADR-0464).
     *
     * <pre>
     * new SonicArrangerDecoder(player, 709_379.0 / 14_321.0); // a CIA timer of the original </pre>
     *
     * @param player The player for the modules alone: the player, or a module file with its player (copied, never
     *            {@code null}); an empty array for none, only the modules with their player being accepted then.
     * @param replayRate The ticks per second, from {@link #MIN_REPLAY_RATE} to {@link #MAX_REPLAY_RATE}.
     * @throws IllegalArgumentException If the bytes hold no player, or a player larger than {@link #MAX_PLAYER_BYTES},
     *             or the replay rate is out of range.
     * @throws UnsatisfiedLinkError If the sc68 natives of the running system are missing.
     * @see #SonicArrangerDecoder(byte[], int, int, double)
     */
    public SonicArrangerDecoder(byte[] player, double replayRate)
    {
        this(player, Sc68Decoder.DEFAULT_SAMPLE_RATE, Sc68Decoder.DEFAULT_MAX_FRAMES, replayRate);
    }

    /**
     * Creates a decoder.
     *
     * @param player The player for the modules alone: the player, or a module file with its player (copied, never
     *            {@code null}); an empty array for none, only the modules with their player being accepted then.
     * @param sampleRate The sample rate of the decoded frames in Hz, from 8,000 to 96,000.
     * @param maxFrames The frame limit of {@link #decode(InputStream)} (positive).
     * @throws IllegalArgumentException If the bytes hold no player, or a player larger than {@link #MAX_PLAYER_BYTES},
     *             the rate is out of range or the limit not positive.
     * @throws UnsatisfiedLinkError If the sc68 natives of the running system are missing.
     */
    public SonicArrangerDecoder(byte[] player, int sampleRate, int maxFrames)
    {
        this(player, sampleRate, maxFrames, 0.0, true);
    }

    /**
     * Creates a decoder playing every subsong at a replay rate instead of its tempo (issue 1401).
     *
     * <p>
     * The play entry of the player is called {@code replayRate} times per second of the decoded frames on average: an
     * integer rate calls it at each pass of the emulation, as the tempo does; a fractional rate runs the emulation at
     * 1,000 passes per second and calls it at the pass due, each tick being late by less than 1 ms. The pitch does not
     * change. A subsong lasts its ticks divided by the rate.
     * </p>
     *
     * <pre>
     * new SonicArrangerDecoder(player, sampleRate, maxFrames, 709_379.0 / 14_321.0); // a CIA timer of the original
     * </pre>
     *
     * @param player The player for the modules alone: the player, or a module file with its player (copied, never
     *            {@code null}); an empty array for none, only the modules with their player being accepted then.
     * @param sampleRate The sample rate of the decoded frames in Hz, from 8,000 to 96,000.
     * @param maxFrames The frame limit of {@link #decode(InputStream)} (positive).
     * @param replayRate The ticks per second, from {@link #MIN_REPLAY_RATE} to {@link #MAX_REPLAY_RATE}.
     * @throws IllegalArgumentException If the bytes hold no player, or a player larger than {@link #MAX_PLAYER_BYTES},
     *             the sample rate or the replay rate is out of range or the limit not positive.
     * @throws UnsatisfiedLinkError If the sc68 natives of the running system are missing.
     * @since 11.0.0
     */
    public SonicArrangerDecoder(byte[] player, int sampleRate, int maxFrames, double replayRate)
    {
        this(player, sampleRate, maxFrames, replayRate, false);
    }

    /**
     * Creates a decoder.
     *
     * @param player The player for the modules alone, an empty array for none.
     * @param sampleRate The sample rate of the decoded frames in Hz.
     * @param maxFrames The frame limit of {@link #decode(InputStream)}.
     * @param replayRate The replay rate in Hz, ignored with {@code tempo}.
     * @param tempo {@code true} to play each subsong at its tempo.
     * @throws IllegalArgumentException If a setting is refused.
     * @throws UnsatisfiedLinkError If the sc68 natives of the running system are missing.
     */
    private SonicArrangerDecoder(byte[] player, int sampleRate, int maxFrames, double replayRate, boolean tempo)
    {
        super();

        if (player == null)
        {
            throw new IllegalArgumentException("Player must not be null");
        }
        Sc68Decoding.checkSettings(sampleRate, maxFrames);
        if (!tempo && !(replayRate >= MIN_REPLAY_RATE && replayRate <= MAX_REPLAY_RATE))
        {
            throw new IllegalArgumentException("Replay rate out of [" + MIN_REPLAY_RATE + ", " + MAX_REPLAY_RATE
                                               + "]: " + replayRate);
        }
        this.player = player.length == 0 ? player : player(player);
        com.b3dgs.sc68.Sc68.load();
        this.sampleRate = sampleRate;
        this.maxFrames = maxFrames;
        this.replayRate = tempo ? 0.0 : replayRate;
    }

    /**
     * Tells if the decoder has a player for the modules alone.
     *
     * @return {@code true} if it has one.
     */
    public boolean hasPlayer()
    {
        return player.length > 0;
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
     * Returns the replay rate given to {@link #SonicArrangerDecoder(byte[], int, int, double)}.
     *
     * @return The ticks per second, 0 when each subsong plays at its tempo (no {@code Optional} in a shared public API,
     *         ADR-0037).
     * @since 11.0.0
     */
    public double getReplayRate()
    {
        return replayRate;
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
     * The subsong is emulated in blocks, each allocated only within the frame limit, then copied into the returned
     * buffer.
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
     * The track is the subsong, emulated in blocks, each allocated only within the frame limit, then copied into the
     * returned buffer.
     * </p>
     */
    @Override
    public PcmBuffer decode(InputStream input, int track) throws IOException
    {
        return PcmDecoding.readAll(openSource(input, track), maxFrames, Sc68Decoding.MUSIC);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Reads the whole file, finds its module and its player, computes the length of the subsong and starts its
     * emulation; no frame is decoded yet. The frame limit does not apply.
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
     * The track is the subsong. Reads the whole file, finds its module and its player, computes the length of the
     * subsong and starts its emulation; no frame is decoded yet. The frame limit does not apply.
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
     * @param subsong The subsong, from 1.
     * @return The source of the subsong.
     * @throws IOException If reading the stream fails.
     * @throws AudioDecodingException If the file is refused or has no such subsong.
     * @throws IllegalArgumentException If the subsong is below 1.
     */
    private Sc68Source openSource(InputStream input, int subsong) throws IOException
    {
        PcmDecoding.checkTrack(subsong);
        final byte[] data = PcmDecoding.readFile(input, Sc68Decoder.MAX_FILE_BYTES, NAME);
        final boolean own = hasPlayer(data);
        final int offset = locate(data, own);
        final SonicArrangerModule module = SonicArrangerModule.read(data, offset);
        if (subsong > module.getSubsongCount())
        {
            throw new AudioDecodingException(SUBSONG_TEXT + subsong + " not in the module, which has "
                                             + module.getSubsongCount());
        }
        final SonicArrangerModule.Subsong song = module.readSubsong(subsong);
        checkLength(subsong, song.ticks());
        final SonicArrangerPace pace = pace(song);
        final int passes = pace.passes(song.ticks());
        final byte[] code = own ? Arrays.copyOf(data, offset) : player;
        final byte[] music = Sc68File.write(NAME,
                                            music(pace, code, data, offset),
                                            new Sc68File.Track(LOAD_ADDRESS,
                                                               Sc68File.HARDWARE_AMIGA,
                                                               pace.rate(),
                                                               passes,
                                                               subsong));
        final long firstFrames = (long) passes * SonicArrangerPace.passFrames(pace.rate(), sampleRate);
        return Sc68Source.open(music, WRITTEN_TRACK, sampleRate, firstFrames);
    }

    /**
     * Finds the module of a file, which this decoder has a player for.
     *
     * @param data The file.
     * @param own {@code true} if the file starts with its own player.
     * @return The offset of the module in the file.
     * @throws AudioDecodingException If the file has no module, or no player is given for a module alone.
     */
    private int locate(byte[] data, boolean own)
    {
        final int offset = SonicArrangerModule.find(data, own ? JUMP_ENTRIES * JUMP_SIZE : 0);
        if (offset < 0 || !own && offset > 0)
        {
            throw new AudioDecodingException("No Sonic Arranger module in the file");
        }
        if (!own && player.length == 0)
        {
            throw new AudioDecodingException("Sonic Arranger module without player: give the player to the decoder");
        }
        return offset;
    }

    /**
     * Returns the pace of a subsong.
     *
     * @param song The subsong.
     * @return The pace of the replay rate, or of the tempo of the subsong without one.
     */
    private SonicArrangerPace pace(SonicArrangerModule.Subsong song)
    {
        return replayRate > 0.0 ? SonicArrangerPace.of(replayRate, sampleRate) : SonicArrangerPace.of(song.tempo());
    }

    /**
     * Checks the length of a subsong at the replay rate.
     *
     * @param subsong The subsong, from 1.
     * @param ticks Its ticks.
     * @throws AudioDecodingException If it lasts more than an hour at the replay rate.
     */
    private void checkLength(int subsong, int ticks)
    {
        if (replayRate > 0.0 && ticks > SonicArrangerModule.MAX_SECONDS * replayRate)
        {
            throw new AudioDecodingException(SUBSONG_TEXT + subsong + " longer than an hour at " + replayRate + " Hz");
        }
    }

    /**
     * Joins the entry code, the player and the module.
     *
     * @param pace The pace of the subsong.
     * @param code The player.
     * @param data The file.
     * @param offset The offset of the module in the file.
     * @return The code and data of the music.
     */
    private static byte[] music(SonicArrangerPace pace, byte[] code, byte[] data, int offset)
    {
        final byte[] entry = SonicArrangerEntry.code(pace.increment());
        final byte[] music = new byte[entry.length + code.length + data.length - offset];
        System.arraycopy(entry, 0, music, 0, entry.length);
        System.arraycopy(code, 0, music, entry.length, code.length);
        System.arraycopy(data, offset, music, entry.length + code.length, data.length - offset);
        return music;
    }
}
