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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmSource;

/**
 * The test music, written here from OPL register values of this project, no third-party file (ADR-0368): the same
 * files as the test music of {@code com.b3dgs:adplug}.
 *
 * <p>
 * Every file plays one sustained FM instrument. The DRO tone (DOSBox Raw OPL 2.0) plays the notes C, E and A of
 * octave 4, 300 ms each with 20 ms of silence after each, then 60 ms of silence: 1,020 ms, one subsong. The D00 song
 * (EdLib packed, version 3, 70 Hz) has two subsongs: C then E, and G alone. The KSM song (Ken Silverman Music) plays
 * C, E and G and needs its instrument file {@code insts.dat} beside it.
 * </p>
 *
 * <p>
 * Published in the test JAR of the module, for the examples; copied into the instrumentation tests of the Android
 * verification job, so it uses no API above Android API 26.
 * </p>
 *
 * @since 11.0.0
 */
public final class AdPlugTestMusic
{
    /** Sample rate of the tests. */
    public static final int RATE = 44_100;
    /** Frames of the DRO tone at 44,100 Hz: 1,020 ms. */
    public static final int TONE_FRAMES = 44_982;
    /** Name of the instrument file of the KSM song. */
    public static final String INSTRUMENTS = "insts.dat";

    /** Modulator registers of the instrument: characteristic, level, attack and decay, sustain and release, wave. */
    private static final int[] MODULATOR =
    {
        0x21, 0x20, 0xF2, 0x24, 0x00
    };
    /** Carrier registers of the instrument, as {@link #MODULATOR}. */
    private static final int[] CARRIER =
    {
        0x21, 0x00, 0xF2, 0x24, 0x00
    };
    /** Feedback and connection register of the instrument. */
    private static final int FEEDBACK = 0x00;
    /** Frames read at once by {@link #stream(PcmSource)}. */
    private static final int PIECE = 1_000;
    /** The registers of the DRO tone, in the order of its code map. */
    private static final int[] DRO_REGISTERS =
    {
        0x01, 0x20, 0x23, 0x40, 0x43, 0x60, 0x63, 0x80, 0x83, 0xE0, 0xE3, 0xC0, 0xA0, 0xB0
    };
    /** Code of a short delay of the DRO tone: its value plus 1 milliseconds. */
    private static final int DRO_SHORT = 0x70;
    /** Code of a long delay of the DRO tone: its value plus 1 times 256 milliseconds. */
    private static final int DRO_LONG = 0x71;
    /** F-numbers in block 4 (OPL clock 49,716 Hz) of the DRO notes: C, E and A. */
    private static final int[] DRO_NOTES =
    {
        345, 435, 580
    };
    /** Block of the DRO notes. */
    private static final int BLOCK = 4;
    /** Key on bit of the register B0. */
    private static final int KEY_ON = 0x20;
    /** Size of the D00 header. */
    private static final int D00_HEADER = 119;

    /**
     * Returns the DRO tone.
     *
     * @return The file, to play with the extension {@code dro}.
     */
    public static byte[] tone()
    {
        final Bytes data = new Bytes();
        droWrite(data, 0x01, 0x20);
        final int[] modulator =
        {
            0x20, 0x40, 0x60, 0x80, 0xE0
        };
        final int[] carrier =
        {
            0x23, 0x43, 0x63, 0x83, 0xE3
        };
        for (int i = 0; i < modulator.length; i++)
        {
            droWrite(data, modulator[i], MODULATOR[i]);
        }
        for (int i = 0; i < carrier.length; i++)
        {
            droWrite(data, carrier[i], CARRIER[i]);
        }
        droWrite(data, 0xC0, FEEDBACK);
        for (final int fnum : DRO_NOTES)
        {
            droWrite(data, 0xA0, fnum & 0xFF);
            droWrite(data, 0xB0, KEY_ON | BLOCK << 2 | fnum >> 8);
            droWait(data, 300);
            droWrite(data, 0xB0, BLOCK << 2 | fnum >> 8);
            droWait(data, 20);
        }
        droWait(data, 60);
        final byte[] body = data.toBytes();
        final Bytes file = new Bytes();
        file.text("DBRAWOPL");
        file.int32(2);
        file.int32(body.length / 2);
        file.int32(1020);
        file.bytes(0, 0, 0, DRO_SHORT, DRO_LONG, DRO_REGISTERS.length);
        file.bytes(DRO_REGISTERS);
        file.append(body);
        return file.toBytes();
    }

    /**
     * Returns the D00 song of two subsongs.
     *
     * @return The file, to play with the extension {@code d00}.
     */
    public static byte[] twoSubsongs()
    {
        final byte[] info = "AdPlug decoder test\0".getBytes(StandardCharsets.ISO_8859_1);
        final Bytes instrument = new Bytes();
        instrument.bytes(CARRIER[2], CARRIER[3], CARRIER[1], CARRIER[0], CARRIER[4]);
        instrument.bytes(MODULATOR[2], MODULATOR[3], MODULATOR[1], MODULATOR[0], MODULATOR[4], FEEDBACK);
        instrument.bytes(0, 0, 0, 0, 0);
        final int setInstrument = 0xC000;
        final int[][] patterns =
        {
            {
                setInstrument, d00Note(48, 15), d00Note(52, 15), 0, 0xFFFF
            },
            {
                setInstrument, d00Note(55, 7), 0, 0xFFFF
            }
        };
        final int speed = 0x20;
        final int infoAt = D00_HEADER;
        final int instrumentAt = infoAt + info.length;
        final int tracksAt = instrumentAt + instrument.size();
        final int trackSize = 6;
        final Bytes tracks = new Bytes();
        final Bytes pointers = new Bytes();
        for (int i = 0; i < patterns.length; i++)
        {
            tracks.int16(speed);
            tracks.int16(i);
            tracks.int16(0xFFFE);
            pointers.int16(tracksAt + i * trackSize);
            pointers.zeros(8 * 2 + 9 + 5);
        }
        final int pointersAt = tracksAt + tracks.size();
        final int sequenceAt = pointersAt + pointers.size();
        final int patternsAt = sequenceAt + 2 * patterns.length;
        final Bytes sequence = new Bytes();
        final Bytes body = new Bytes();
        for (final int[] pattern : patterns)
        {
            sequence.int16(patternsAt + body.size());
            for (final int event : pattern)
            {
                body.int16(event);
            }
        }
        final Bytes file = new Bytes();
        file.text("JCH");
        file.bytes(0x26, 0x02, 0x66, 0, 3, 70, patterns.length, 0);
        file.padded("Test", 32, ' ');
        file.padded("b3dgs", 32, ' ');
        file.zeros(32);
        for (final int pointer : new int[]
        {
            pointersAt, sequenceAt, instrumentAt, infoAt, 0, patternsAt + body.size()
        })
        {
            file.int16(pointer);
        }
        file.append(info);
        file.append(instrument.toBytes());
        file.append(tracks.toBytes());
        file.append(pointers.toBytes());
        file.append(sequence.toBytes());
        file.append(body.toBytes());
        return file.toBytes();
    }

    /**
     * Returns the KSM song, which needs {@link #instruments()} as {@link #INSTRUMENTS}.
     *
     * @return The file, to play with the extension {@code ksm}.
     */
    public static byte[] ksm()
    {
        final Bytes file = new Bytes();
        file.zeros(16);
        for (int i = 0; i < 16; i++)
        {
            file.bytes(240);
        }
        file.bytes(1);
        file.zeros(15 + 16);
        file.bytes(63);
        file.zeros(15);
        final int[] notes =
        {
            25, 29, 32
        };
        file.int16(notes.length * 2);
        int time = 1;
        for (final int note : notes)
        {
            file.int32(time << 12 | 64 | note);
            file.int32(time + 60 << 12 | note);
            time += 72;
        }
        return file.toBytes();
    }

    /**
     * Returns the instrument file of the KSM song: 256 instruments, the first named {@code tone}.
     *
     * @return The file.
     */
    public static byte[] instruments()
    {
        final Bytes file = new Bytes();
        for (int i = 0; i < 256; i++)
        {
            file.padded(i == 0 ? "tone" : "", 20, '\0');
            file.bytes(CARRIER);
            file.bytes(MODULATOR);
            file.bytes(FEEDBACK, 0, 0);
        }
        return file.toBytes();
    }

    /**
     * Returns the companion files of the KSM song.
     *
     * @return The instrument file by name.
     */
    public static Map<String, byte[]> ksmCompanions()
    {
        return Collections.singletonMap(INSTRUMENTS, instruments());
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
     * Returns the largest absolute sample.
     *
     * @param samples The samples.
     * @return The peak.
     */
    static int peak(short[] samples)
    {
        int peak = 0;
        for (final short sample : samples)
        {
            peak = Math.max(peak, Math.abs(sample));
        }
        return peak;
    }

    /**
     * Writes a register of the DRO tone.
     *
     * @param data The data.
     * @param register The register, one of {@link #DRO_REGISTERS}.
     * @param value The value.
     */
    private static void droWrite(Bytes data, int register, int value)
    {
        int index = 0;
        while (DRO_REGISTERS[index] != register)
        {
            index++;
        }
        data.bytes(index, value);
    }

    /**
     * Waits in the DRO tone.
     *
     * @param data The data.
     * @param milliseconds The delay, from 1.
     */
    private static void droWait(Bytes data, int milliseconds)
    {
        int left = milliseconds;
        while (left > 256)
        {
            data.bytes(DRO_LONG, 0);
            left -= 256;
        }
        data.bytes(DRO_SHORT, left - 1);
    }

    /**
     * Returns a D00 note event.
     *
     * @param note The note, 12 times the octave plus the semitone.
     * @param hold The rows to hold after this one, below 32.
     * @return The event word.
     */
    private static int d00Note(int note, int hold)
    {
        return hold << 8 | note;
    }

    /**
     * Private constructor.
     */
    private AdPlugTestMusic()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Little-endian bytes written in sequence.
     */
    private static final class Bytes
    {
        /** The bytes. */
        private final ByteArrayOutputStream output = new ByteArrayOutputStream();

        /**
         * Creates empty bytes.
         */
        Bytes()
        {
            super();
        }

        /**
         * Appends bytes.
         *
         * @param values The bytes, each from 0 to 255.
         */
        void bytes(int... values)
        {
            for (final int value : values)
            {
                output.write(value);
            }
        }

        /**
         * Appends zeros.
         *
         * @param count The number of zeros.
         */
        void zeros(int count)
        {
            for (int i = 0; i < count; i++)
            {
                output.write(0);
            }
        }

        /**
         * Appends a 16-bit value.
         *
         * @param value The value.
         */
        void int16(int value)
        {
            bytes(value & 0xFF, value >> 8 & 0xFF);
        }

        /**
         * Appends a 32-bit value.
         *
         * @param value The value.
         */
        void int32(int value)
        {
            int16(value & 0xFFFF);
            int16(value >>> 16);
        }

        /**
         * Appends a text in ISO-8859-1.
         *
         * @param text The text.
         */
        void text(String text)
        {
            append(text.getBytes(StandardCharsets.ISO_8859_1));
        }

        /**
         * Appends a text padded to a length.
         *
         * @param text The text.
         * @param length The length.
         * @param pad The padding character.
         */
        void padded(String text, int length, char pad)
        {
            text(text);
            for (int i = text.length(); i < length; i++)
            {
                output.write(pad);
            }
        }

        /**
         * Appends bytes, as {@code writeBytes} which Android lacks below API 33.
         *
         * @param data The bytes.
         */
        void append(byte[] data)
        {
            output.write(data, 0, data.length);
        }

        /**
         * Returns the number of bytes.
         *
         * @return The size.
         */
        int size()
        {
            return output.size();
        }

        /**
         * Returns the bytes.
         *
         * @return A copy of the bytes.
         */
        byte[] toBytes()
        {
            return output.toByteArray();
        }
    }
}
