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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmSource;

/**
 * The test music, written here: 68000 code of this project, no third-party file (ADR-0358).
 *
 * <p>
 * The SC68 tone starts Paula channel 0 (left) on a 32-byte square wave at period 428 (a tone of about 259 Hz) and does
 * nothing per frame; its track 1 lasts 100 frames at 50 Hz (2 s), its track 2 50 frames (1 s), the same file as the
 * test music of {@code com.b3dgs:sc68}. The Sonic Arranger player is a stand-in for the player of the editor, with its
 * jump table: its start entry plays the same square wave at period 428 shifted left by the subsong (from 0), so subsong
 * 1 sounds as the tone, subsong 2 an octave lower; its other entries do nothing. The modules are data only, built from
 * their subsongs, positions and note effects.
 * </p>
 *
 * <p>
 * Published in the test JAR of the module, for the examples; copied into the instrumentation tests of the Android
 * verification job, so it uses no API above Android API 26.
 * </p>
 *
 * @since 11.0.0
 */
public final class Sc68TestMusic
{
    /** Frames of track 1 of the tone at 44,100 Hz: 2 s. */
    public static final int TONE_FRAMES = 88_200;
    /** Sample rate of the tests. */
    public static final int RATE = 44_100;

    /** Load address of the tone. */
    private static final int LOAD_ADDRESS = 0x8000;
    /** The square wave: 16 samples at 100, 16 at -100. */
    private static final byte[] SQUARE = square();
    /** Frames read at once by {@link #stream(PcmSource)}. */
    private static final int PIECE = 1_000;

    /**
     * Appends bytes to a stream, as {@code writeBytes} which Android lacks below API 33: the class runs in the Android
     * verification job too.
     *
     * @param output The stream.
     * @param bytes The bytes.
     */
    static void append(ByteArrayOutputStream output, byte[] bytes)
    {
        output.write(bytes, 0, bytes.length);
    }

    /**
     * Returns the SC68 tone of two tracks.
     *
     * @return The file.
     */
    public static byte[] tone()
    {
        final Code code = new Code();
        code.words(0x6000, 0x000A, 0x4E75, 0x4E71, 0x4E75, 0x4E71);
        squareStart(code, false);
        code.bytes(SQUARE);
        final ByteArrayOutputStream body = new ByteArrayOutputStream();
        chunk(body, "FN", "Test tone\0".getBytes(StandardCharsets.ISO_8859_1));
        for (final int frames : new int[]
        {
            100, 50
        })
        {
            chunk(body, "MU", new byte[0]);
            chunk(body, "AT", little(LOAD_ADDRESS));
            chunk(body, "TY", little(Sc68File.HARDWARE_AMIGA));
            chunk(body, "FQ", little(50));
            chunk(body, "FR", little(frames));
            chunk(body, "LP", little(1));
            if (frames == 100)
            {
                chunk(body, "DA", code.toBytes());
            }
        }
        chunk(body, "EF", new byte[0]);
        final ByteArrayOutputStream file = new ByteArrayOutputStream();
        append(file, Sc68File.HEADER.getBytes(StandardCharsets.ISO_8859_1));
        append(file, "SC68".getBytes(StandardCharsets.ISO_8859_1));
        append(file, little(body.size()));
        append(file, body.toByteArray());
        return file.toByteArray();
    }

    /**
     * Returns the stand-in Sonic Arranger player.
     *
     * @return The player, its jump table first.
     */
    public static byte[] player()
    {
        return player(false);
    }

    /**
     * Returns the stand-in Sonic Arranger player whose play entry switches the volume of the tone between 0 and 64 at
     * each tick, from 64: the tone is silent during the even ticks, from 0, and heard during the odd ones.
     *
     * @return The player, its jump table first.
     */
    static byte[] blinkingPlayer()
    {
        return player(true);
    }

    /**
     * Returns a stand-in Sonic Arranger player.
     *
     * @param blinking {@code true} for a play entry switching the volume at each tick, {@code false} for none.
     * @return The player, its jump table first.
     */
    private static byte[] player(boolean blinking)
    {
        final Code code = new Code();
        // Jump table: init, interrupt install, interrupt remove, start, stop, (unused), play.
        final int rts = 0x1C;
        final int start = 0x1E;
        final int[] targets =
        {
            rts, rts, rts, start, -1, rts, rts
        };
        for (int i = 0; i < targets.length; i++)
        {
            code.words(0x4EFA, 0);
        }
        code.words(0x4E75);
        squareStart(code, true);
        final int stop = code.size();
        // move.w #$0001,$dff096 (DMACON: clear AUD0EN), rts
        code.words(0x33FC, 0x0001, 0x00DF, 0xF096, 0x4E75);
        if (blinking)
        {
            targets[6] = code.size();
            code.words(0x41FA, 0x000E); // lea state(pc),a0
            code.words(0x0A50, 0x0040); // eori.w #64,(a0)
            code.words(0x33D0, 0x00DF, 0xF0A8); // move.w (a0),$dff0a8 (AUD0VOL)
            code.words(0x4E75); // rts
            code.words(0x0040); // state: the volume
        }
        code.bytes(SQUARE);
        targets[4] = stop;
        final byte[] bytes = code.toBytes();
        for (int i = 0; i < targets.length; i++)
        {
            Code.put(bytes, i * 4 + 2, targets[i] - (i * 4 + 2));
        }
        return bytes;
    }

    /**
     * Returns a module alone.
     *
     * @param subsongs The subsongs: speed, rows, first, last, restart, tempo.
     * @param positions The positions: the first note of each of the four voices.
     * @param notes The notes: effect, argument.
     * @return The module.
     */
    static byte[] module(int[][] subsongs, int[][] positions, int[][] notes)
    {
        final int subsongStart = SonicArrangerModule.TABLE_SIZE;
        final int positionStart = subsongStart + subsongs.length * 12;
        final int noteStart = positionStart + positions.length * 16;
        final int end = noteStart + notes.length * 4;
        final Code code = new Code();
        code.longs(subsongStart, positionStart, noteStart, end, end, end, end, end);
        code.longs(0, 0);
        for (final int[] subsong : subsongs)
        {
            code.words(subsong);
        }
        for (final int[] position : positions)
        {
            for (final int note : position)
            {
                code.words(note, 0);
            }
        }
        for (final int[] note : notes)
        {
            code.words(0, note[0] << 8 | note[1]);
        }
        return code.toBytes();
    }

    /**
     * Returns a module of one subsong lasting {@code ticks} of speed 1 at a tempo: one position of {@code ticks} rows of
     * notes without effect.
     *
     * @param ticks The ticks, from 1 to 64.
     * @param tempo The tempo.
     * @return The module.
     */
    static byte[] module(int ticks, int tempo)
    {
        final int[][] notes = new int[ticks][2];
        return module(new int[][]
        {
            {
                1, ticks, 0, 0, 0, tempo
            }
        }, new int[][]
        {
            {
                0, 0, 0, 0
            }
        }, notes);
    }

    /**
     * Returns the module of the contract tests: subsong 1 of 100 ticks at 50 Hz (speed 5, 4 rows, 5 positions), as
     * long as track 1 of the tone, and subsong 2 of 50 ticks (speed 5, 2 rows, 5 positions).
     *
     * @return The module.
     */
    public static byte[] twoSubsongs()
    {
        return module(new int[][]
        {
            {
                5, 4, 0, 4, 0, 50
            },
            {
                5, 2, 0, 4, 0, 50
            }
        }, new int[][]
        {
            {
                0, 0, 0, 0
            },
            {
                0, 0, 0, 0
            },
            {
                0, 0, 0, 0
            },
            {
                0, 0, 0, 0
            },
            {
                0, 0, 0, 0
            }
        }, new int[4][2]);
    }

    /**
     * Joins a player and a module, as the editor saves a module with its player.
     *
     * @param player The player.
     * @param module The module.
     * @return The file.
     */
    static byte[] withPlayer(byte[] player, byte[] module)
    {
        final byte[] file = Arrays.copyOf(player, player.length + module.length);
        System.arraycopy(module, 0, file, player.length, module.length);
        return file;
    }

    /**
     * Returns all the samples of a buffer.
     *
     * @param buffer The buffer.
     * @return The interleaved samples.
     */
    static short[] samples(PcmBuffer buffer)
    {
        final short[] samples = new short[buffer.getFrames() * buffer.getFormat().channels()];
        buffer.readFrames(0, samples, 0, buffer.getFrames());
        return samples;
    }

    /**
     * Reads a source to its end.
     *
     * @param source The source.
     * @return Its samples.
     */
    static PcmBuffer stream(PcmSource source)
    {
        try
        {
            final int channels = source.getFormat().channels();
            short[] samples = new short[PIECE * channels];
            int frames = 0;
            int read;
            do
            {
                if (samples.length < (frames + PIECE) * channels)
                {
                    samples = Arrays.copyOf(samples, samples.length * 2);
                }
                read = source.read(samples, frames * channels, PIECE);
                frames += read;
            }
            while (read == PIECE);
            return new PcmBuffer(source.getFormat(), Arrays.copyOf(samples, frames * channels));
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    /**
     * Returns a stream of bytes.
     *
     * @param bytes The bytes.
     * @return The stream.
     */
    static ByteArrayInputStream input(byte[] bytes)
    {
        return new ByteArrayInputStream(bytes);
    }

    /**
     * Counts the sign changes of the left channel, from the tone frequency.
     *
     * @param samples The interleaved stereo samples.
     * @return The count.
     */
    static int signChanges(short[] samples)
    {
        int changes = 0;
        for (int i = 2; i < samples.length; i += 2)
        {
            if (samples[i] < 0 != samples[i - 2] < 0)
            {
                changes++;
            }
        }
        return changes;
    }

    /**
     * Writes the code starting the square wave on Paula channel 0, ending with {@code rts}; the wave follows the whole
     * code, at its end.
     *
     * @param code The code.
     * @param shifted {@code true} to shift the period left by {@code d0}.
     */
    private static void squareStart(Code code, boolean shifted)
    {
        final int lea = code.size();
        code.words(0x43FA, 0); // lea sample(pc),a1, patched by the caller through the size below
        code.words(0x23C9, 0x00DF, 0xF0A0); // move.l a1,$dff0a0 (AUD0LC)
        code.words(0x33FC, 0x0010, 0x00DF, 0xF0A4); // move.w #16,$dff0a4 (AUD0LEN, words)
        if (shifted)
        {
            code.words(0x323C, 0x01AC); // move.w #428,d1
            code.words(0xE169); // lsl.w d0,d1
            code.words(0x33C1, 0x00DF, 0xF0A6); // move.w d1,$dff0a6 (AUD0PER)
        }
        else
        {
            code.words(0x33FC, 0x01AC, 0x00DF, 0xF0A6); // move.w #428,$dff0a6 (AUD0PER)
        }
        code.words(0x33FC, 0x0040, 0x00DF, 0xF0A8); // move.w #64,$dff0a8 (AUD0VOL)
        code.words(0x33FC, 0x8201, 0x00DF, 0xF096); // move.w #$8201,$dff096 (DMACON: SET, DMAEN, AUD0EN)
        code.words(0x4E75); // rts
        code.patchSample(lea + 2);
    }

    /**
     * Returns the square wave.
     *
     * @return The 32 samples.
     */
    private static byte[] square()
    {
        final byte[] wave = new byte[32];
        Arrays.fill(wave, 0, 16, (byte) 100);
        Arrays.fill(wave, 16, 32, (byte) -100);
        return wave;
    }

    /**
     * Writes a chunk.
     *
     * @param output The output.
     * @param id The identifier.
     * @param data The data.
     */
    private static void chunk(ByteArrayOutputStream output, String id, byte[] data)
    {
        append(output, ("SC" + id).getBytes(StandardCharsets.ISO_8859_1));
        append(output, little(data.length));
        append(output, data);
    }

    /**
     * Encodes 4 bytes little endian.
     *
     * @param value The value.
     * @return The bytes.
     */
    private static byte[] little(int value)
    {
        return new byte[]
        {
            (byte) value, (byte) (value >>> 8), (byte) (value >>> 16), (byte) (value >>> 24)
        };
    }

    /**
     * Private constructor.
     */
    private Sc68TestMusic()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * 68000 code and big-endian data being written.
     */
    private static final class Code
    {
        /**
         * Puts a word big endian.
         *
         * @param bytes The bytes.
         * @param at The position.
         * @param word The word.
         */
        static void put(byte[] bytes, int at, int word)
        {
            bytes[at] = (byte) (word >> 8);
            bytes[at + 1] = (byte) word;
        }

        /** The bytes. */
        private final ByteArrayOutputStream output = new ByteArrayOutputStream();
        /** The positions of the {@code lea} displacements to the wave. */
        private int samplePatch = -1;

        /**
         * Creates empty code.
         */
        Code()
        {
            super();
        }

        /**
         * Returns the size.
         *
         * @return The bytes written.
         */
        int size()
        {
            return output.size();
        }

        /**
         * Writes words.
         *
         * @param words The words.
         */
        void words(int... words)
        {
            for (final int word : words)
            {
                output.write(word >> 8);
                output.write(word);
            }
        }

        /**
         * Writes long words.
         *
         * @param longs The long words.
         */
        void longs(int... longs)
        {
            for (final int value : longs)
            {
                words(value >>> 16, value & 0xFFFF);
            }
        }

        /**
         * Writes bytes, the wave when a displacement is pending.
         *
         * @param bytes The bytes.
         */
        void bytes(byte[] bytes)
        {
            if (samplePatch >= 0)
            {
                final byte[] current = output.toByteArray();
                put(current, samplePatch, output.size() - samplePatch);
                output.reset();
                append(output, current);
                samplePatch = -1;
            }
            append(output, bytes);
        }

        /**
         * Marks the displacement of a {@code lea} to the wave written next by {@link #bytes(byte[])}.
         *
         * @param at The position of the displacement.
         */
        void patchSample(int at)
        {
            samplePatch = at;
        }

        /**
         * Returns the bytes.
         *
         * @return The bytes.
         */
        byte[] toBytes()
        {
            return output.toByteArray();
        }
    }
}
