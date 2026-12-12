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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmSource;

/**
 * The test music, written here note by note, no third-party file (ADR-0369): the same files as the test music of
 * {@code com.b3dgs:adlmidi}.
 *
 * <p>
 * Every music plays the same tune of this project: three piano notes (C4, E4, G4) of a quarter second each, a bass drum
 * with the first and a snare drum after the third, one second in all. The MIDI file is a Standard MIDI File of type 1
 * whose tempo track holds the {@code loopStart} and {@code loopEnd} markers of a loop, which the decoder ignores. The
 * XMIDI file holds two songs: the tune, then its first half. The DMX MUS file plays the tune at the MUS rate of
 * libADLMIDI, 257 ticks per 1,804,806 microseconds: 0.983 second. The WOPL bank holds an organ of this project as every
 * melodic instrument and a short tone as every drum.
 * </p>
 *
 * <p>
 * Published in the test JAR of the module, for the examples; copied into the instrumentation tests of the Android
 * verification job, so it uses no API above Android API 26.
 * </p>
 *
 * @since 11.0.0
 */
public final class AdlMidiTestMusic
{
    /** Sample rate of the tests. */
    public static final int RATE = 44_100;
    /** Frames of the tune at 44,100 Hz, of the MIDI file and of the first song of the XMIDI file: one second. */
    public static final int TONE_FRAMES = 44_100;
    /** Frames of the second song of the XMIDI file at 44,100 Hz: half a second. */
    public static final int HALF_FRAMES = 22_050;
    /** Frames of the DMX MUS file at 44,100 Hz. */
    public static final int MUS_FRAMES = 43_357;

    /** The piano notes of the tune, in steps of a sixteenth of its second: start, length, MIDI note. */
    private static final int[][] PIANO =
    {
        {
            0, 4, 60
        },
        {
            4, 4, 64
        },
        {
            8, 4, 67
        }
    };
    /** The drum notes of the tune, as {@link #PIANO}, on the percussion channel. */
    private static final int[][] DRUMS =
    {
        {
            0, 2, 36
        },
        {
            12, 2, 38
        }
    };
    /** Steps of the tune: sixteenths of its second. */
    private static final int STEPS = 16;
    /** Velocity of the piano notes. */
    private static final int VELOCITY = 100;
    /** Velocity of the drum notes. */
    private static final int DRUM_VELOCITY = 127;
    /** Velocity of the notes off. */
    private static final int RELEASE = 64;
    /** Note on of the first channel. */
    private static final int NOTE_ON = 0x90;
    /** Note on of the percussion channel. */
    private static final int DRUM_ON = 0x99;
    /** Note off from note on. */
    private static final int OFF = 0x10;
    /** Microseconds per quarter of the tempo events: 500,000, 120 quarters per minute. */
    private static final int TEMPO = 500_000;
    /** Ticks per quarter of the MIDI file. */
    private static final int DIVISION = 96;
    /** Ticks per second of the MIDI file: {@link #DIVISION} quarters at 120 quarters per minute. */
    private static final int MIDI_RATE = 192;
    /** Ticks per second of the XMIDI file. */
    private static final int XMI_RATE = 120;
    /** Largest delay byte of the XMIDI file. */
    private static final int XMI_DELAY = 127;
    /** Frames read at once by {@link #stream(PcmSource)}. */
    private static final int PIECE = 1_000;
    /** Modulator of the organ: registers 0x20, 0x40, 0x60, 0x80 and 0xE0. */
    private static final int[] ORGAN_MODULATOR =
    {
        0x01, 0x10, 0xF4, 0x55, 0x00
    };
    /** Carrier of the organ, as {@link #ORGAN_MODULATOR}. */
    private static final int[] ORGAN_CARRIER =
    {
        0x01, 0x00, 0xF4, 0x55, 0x00
    };
    /** Modulator and carrier of the drum, as {@link #ORGAN_MODULATOR}. */
    private static final int[] DRUM_OPERATOR =
    {
        0x01, 0x00, 0xF8, 0xF6, 0x00
    };
    /** Feedback and connection of the instruments. */
    private static final int FEEDBACK = 0x06;
    /** Key the drums of the bank play. */
    private static final int DRUM_KEY = 48;
    /** Instruments of a bank of the WOPL file. */
    private static final int INSTRUMENTS = 128;
    /** Length of a name of the WOPL file. */
    private static final int WOPL_NAME = 32;

    /**
     * Returns the MIDI file: a Standard MIDI File of type 1, a tempo track with loop markers, the piano track, the drum
     * track.
     *
     * @return The file, to play with the extension {@code mid}.
     */
    public static byte[] tone()
    {
        final List<Event> conductor = new ArrayList<>();
        conductor.add(new Event(0, 0, tempo()));
        conductor.add(new Event(0, 0, meta(0x03, "tone")));
        conductor.add(new Event(ticks(4, MIDI_RATE), 0, meta(0x06, "loopStart")));
        conductor.add(new Event(ticks(12, MIDI_RATE), 0, meta(0x06, "loopEnd")));
        final List<Event> drums = new ArrayList<>();
        for (final Event event : events(MIDI_RATE, STEPS, true, false, false))
        {
            if ((event.data()[0] & 0x0F) == DRUM_ON - NOTE_ON)
            {
                drums.add(event);
            }
        }
        final int end = ticks(STEPS, MIDI_RATE);
        final Bytes file = new Bytes();
        file.text("MThd");
        file.int32(6);
        file.int16(1);
        file.int16(3);
        file.int16(DIVISION);
        for (final List<Event> events : Arrays.asList(conductor, events(MIDI_RATE, STEPS, false, false, false), drums))
        {
            final byte[] track = track(events, end);
            file.text("MTrk");
            file.int32(track.length);
            file.append(track);
        }
        return file.toBytes();
    }

    /**
     * Returns a MIDI file holding one piano note: a Standard MIDI File of type 0, for the longest play of a song.
     *
     * @param seconds The length of the note, in seconds.
     * @return The file, to play with the extension {@code mid}.
     */
    public static byte[] held(int seconds)
    {
        final List<Event> events = new ArrayList<>();
        events.add(new Event(0, 0, tempo()));
        events.add(new Event(0, 0, new byte[]
        {
            (byte) NOTE_ON, (byte) PIANO[0][2], VELOCITY
        }));
        final byte[] track = track(events, seconds * MIDI_RATE);
        final Bytes file = new Bytes();
        file.text("MThd");
        file.int32(6);
        file.int16(0);
        file.int16(1);
        file.int16(DIVISION);
        file.text("MTrk");
        file.int32(track.length);
        file.append(track);
        return file.toBytes();
    }

    /**
     * Returns the XMIDI file of two songs: the tune, then its first half (its two first notes and the bass drum).
     *
     * @return The file, to play with the extension {@code xmi}.
     */
    public static byte[] songs()
    {
        final Bytes count = new Bytes();
        count.bytes(2, 0);
        final Bytes directory = new Bytes();
        directory.text("XDIR");
        directory.append(iff("INFO", count.toBytes()));
        final Bytes forms = new Bytes();
        forms.text("XMID");
        for (final int steps : new int[]
        {
            STEPS, STEPS / 2
        })
        {
            final Bytes form = new Bytes();
            form.text("XMID");
            form.append(iff("EVNT", xmiEvents(steps)));
            forms.append(iff("FORM", form.toBytes()));
        }
        final Bytes file = new Bytes();
        file.append(iff("FORM", directory.toBytes()));
        file.append(iff("CAT ", forms.toBytes()));
        return file.toBytes();
    }

    /**
     * Returns the DMX MUS file: events of one byte (last of their group, type, channel), their data, then the delay
     * after the group; channel 15 is the percussion channel.
     *
     * @return The file, to play with the extension {@code mus}.
     */
    public static byte[] mus()
    {
        final Bytes body = new Bytes();
        musEvent(body, 0x40, new int[]
        {
            0, 0
        }, 0);
        musEvent(body, 0x1F, new int[]
        {
            0x80 | 36, DRUM_VELOCITY
        }, 0);
        musEvent(body, 0x10, new int[]
        {
            0x80 | 60, VELOCITY
        }, 17);
        musEvent(body, 0x0F, new int[]
        {
            36
        }, 18);
        musEvent(body, 0x00, new int[]
        {
            60
        }, 0);
        musEvent(body, 0x10, new int[]
        {
            64
        }, 35);
        musEvent(body, 0x00, new int[]
        {
            64
        }, 0);
        musEvent(body, 0x10, new int[]
        {
            67
        }, 35);
        musEvent(body, 0x00, new int[]
        {
            67
        }, 0);
        musEvent(body, 0x1F, new int[]
        {
            0x80 | 38, DRUM_VELOCITY
        }, 17);
        musEvent(body, 0x0F, new int[]
        {
            38
        }, 18);
        musEvent(body, 0x60, new int[0], 0);
        final int[] instruments =
        {
            0, 135, 137
        };
        final Bytes file = new Bytes();
        file.text("MUS");
        file.bytes(0x1A);
        for (final int value : new int[]
        {
            body.size(), 16 + 2 * instruments.length, 1, 0, instruments.length, 0
        })
        {
            file.int16le(value);
        }
        for (final int instrument : instruments)
        {
            file.int16le(instrument);
        }
        file.append(body.toBytes());
        return file.toBytes();
    }

    /**
     * Returns the WOPL bank file (version 3): one melodic bank of 128 organs, one percussion bank of 128 drums.
     *
     * @return The bank file.
     */
    public static byte[] bank()
    {
        final Bytes file = new Bytes();
        file.text("WOPL3-BANK");
        file.bytes(0, 3, 0, 0, 1, 0, 1, 0, 0);
        file.padded("b3dgs melodic", WOPL_NAME);
        file.bytes(0, 0);
        file.padded("b3dgs drums", WOPL_NAME);
        file.bytes(0, 0);
        for (int i = 0; i < INSTRUMENTS; i++)
        {
            woplInstrument(file, "organ", ORGAN_MODULATOR, ORGAN_CARRIER, 0);
        }
        for (int i = 0; i < INSTRUMENTS; i++)
        {
            woplInstrument(file, "drum", DRUM_OPERATOR, DRUM_OPERATOR, DRUM_KEY);
        }
        return file.toBytes();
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
     * Returns the tick of a step of the tune.
     *
     * @param step The step, a sixteenth of the second of the tune.
     * @param rate The ticks per second.
     * @return The tick.
     */
    private static int ticks(int step, int rate)
    {
        return step * rate / STEPS;
    }

    /**
     * Returns the tune as timed MIDI events, sorted by tick, the ends of notes first.
     *
     * @param rate The ticks per second.
     * @param steps The steps played: the notes ending after them are left out.
     * @param drums {@code true} with the drum notes.
     * @param tempo {@code true} with a tempo event first.
     * @param durations {@code true} for notes on holding their duration (XMIDI) instead of notes off.
     * @return The events.
     */
    private static List<Event> events(int rate, int steps, boolean drums, boolean tempo, boolean durations)
    {
        final List<Event> events = new ArrayList<>();
        if (tempo)
        {
            events.add(new Event(0, 0, tempo()));
        }
        events.add(new Event(0, 1, new byte[]
        {
            (byte) 0xC0, 0
        }));
        addNotes(events, PIANO, NOTE_ON, rate, steps, durations);
        if (drums)
        {
            addNotes(events, DRUMS, DRUM_ON, rate, steps, durations);
        }
        events.sort(Comparator.comparingInt(Event::tick).thenComparingInt(Event::order));
        return events;
    }

    /**
     * Adds the notes of a channel to timed events.
     *
     * @param events The events.
     * @param notes The notes: start, length, MIDI note.
     * @param status The note on status of the channel.
     * @param rate The ticks per second.
     * @param steps The steps played: the notes ending after them are left out.
     * @param durations {@code true} for notes on holding their duration instead of notes off.
     */
    private static void addNotes(List<Event> events, int[][] notes, int status, int rate, int steps, boolean durations)
    {
        final int velocity = status == DRUM_ON ? DRUM_VELOCITY : VELOCITY;
        for (final int[] note : notes)
        {
            if (note[0] + note[1] <= steps)
            {
                final Bytes on = new Bytes();
                on.bytes(status, note[2], velocity);
                if (durations)
                {
                    on.varlen(ticks(note[1], rate));
                }
                else
                {
                    events.add(new Event(ticks(note[0] + note[1], rate), 0, new byte[]
                    {
                        (byte) (status - OFF), (byte) note[2], (byte) RELEASE
                    }));
                }
                events.add(new Event(ticks(note[0], rate), 2, on.toBytes()));
            }
        }
    }

    /**
     * Returns a track: the events with their deltas, then the End of Track event.
     *
     * @param events The events.
     * @param end The tick of the end.
     * @return The track.
     */
    private static byte[] track(List<Event> events, int end)
    {
        final Bytes track = new Bytes();
        int tick = 0;
        for (final Event event : events)
        {
            track.varlen(event.tick() - tick);
            track.append(event.data());
            tick = event.tick();
        }
        track.varlen(end - tick);
        track.bytes(0xFF, 0x2F, 0);
        return track.toBytes();
    }

    /**
     * Returns the events of a song of the XMIDI file: delays as sums of bytes below 128 before an event, notes on
     * holding their duration, without notes off, a tempo event first.
     *
     * @param steps The steps of the song.
     * @return The events.
     */
    private static byte[] xmiEvents(int steps)
    {
        final Bytes data = new Bytes();
        int tick = 0;
        for (final Event event : events(XMI_RATE, steps, true, true, true))
        {
            xmiDelay(data, event.tick() - tick);
            data.append(event.data());
            tick = event.tick();
        }
        xmiDelay(data, ticks(steps, XMI_RATE) - tick);
        data.bytes(0xFF, 0x2F, 0);
        return data.toBytes();
    }

    /**
     * Writes a delay of the XMIDI file.
     *
     * @param data The data.
     * @param ticks The ticks.
     */
    private static void xmiDelay(Bytes data, int ticks)
    {
        int left = ticks;
        while (left > 0)
        {
            final int step = Math.min(left, XMI_DELAY);
            data.bytes(step);
            left -= step;
        }
    }

    /**
     * Returns an IFF chunk: its name, its big-endian length, its data padded to an even size.
     *
     * @param name The name.
     * @param data The data.
     * @return The chunk.
     */
    private static byte[] iff(String name, byte[] data)
    {
        final Bytes chunk = new Bytes();
        chunk.text(name);
        chunk.int32(data.length);
        chunk.append(data);
        if (data.length % 2 != 0)
        {
            chunk.bytes(0);
        }
        return chunk.toBytes();
    }

    /**
     * Returns the tempo event.
     *
     * @return The event.
     */
    private static byte[] tempo()
    {
        return new byte[]
        {
            (byte) 0xFF, 0x51, 0x03, (byte) (TEMPO >> 16), (byte) (TEMPO >> 8), (byte) TEMPO
        };
    }

    /**
     * Returns a text meta event.
     *
     * @param type The type.
     * @param text The text.
     * @return The event.
     */
    private static byte[] meta(int type, String text)
    {
        final Bytes event = new Bytes();
        event.bytes(0xFF, type, text.length());
        event.text(text);
        return event.toBytes();
    }

    /**
     * Writes an event of the DMX MUS file.
     *
     * @param body The body.
     * @param event The type and channel.
     * @param data The data.
     * @param delay The delay after the group the event ends, 0 for none.
     */
    private static void musEvent(Bytes body, int event, int[] data, int delay)
    {
        body.bytes(delay > 0 ? 0x80 | event : event);
        body.bytes(data);
        if (delay > 0)
        {
            body.varlen(delay);
        }
    }

    /**
     * Writes an instrument of the WOPL file, version 3: name, note offsets, velocity offset, detune, percussion key,
     * flags, feedback and connection of its two voices, operators carrier 1, modulator 1, carrier 2, modulator 2,
     * delays on and off.
     *
     * @param file The file.
     * @param name The name.
     * @param modulator The modulator.
     * @param carrier The carrier.
     * @param key The key of a drum, 0 for a melodic instrument.
     */
    private static void woplInstrument(Bytes file, String name, int[] modulator, int[] carrier, int key)
    {
        file.padded(name, WOPL_NAME);
        file.bytes(0, 0, 0, 0, 0, 0, key, 0, FEEDBACK, 0);
        file.bytes(carrier);
        file.bytes(modulator);
        file.zeros(10 + 4);
    }

    /**
     * Private constructor.
     */
    private AdlMidiTestMusic()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * A timed MIDI event.
     */
    private static final class Event
    {
        /** The tick. */
        private final int tick;
        /** The order among the events of a tick. */
        private final int order;
        /** The bytes. */
        private final byte[] data;

        /**
         * Creates an event.
         *
         * @param tick The tick.
         * @param order The order among the events of a tick.
         * @param data The bytes (not copied).
         */
        Event(int tick, int order, byte[] data)
        {
            super();

            this.tick = tick;
            this.order = order;
            this.data = data;
        }

        /**
         * Returns the tick.
         *
         * @return The tick.
         */
        int tick()
        {
            return tick;
        }

        /**
         * Returns the order among the events of a tick.
         *
         * @return The order.
         */
        int order()
        {
            return order;
        }

        /**
         * Returns the bytes.
         *
         * @return The bytes (not copied).
         */
        byte[] data()
        {
            return data;
        }
    }

    /**
     * Bytes written in sequence, numbers in big-endian order.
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
         * Appends a 16-bit big-endian value.
         *
         * @param value The value.
         */
        void int16(int value)
        {
            bytes(value >> 8 & 0xFF, value & 0xFF);
        }

        /**
         * Appends a 16-bit little-endian value, as a DMX MUS file stores them.
         *
         * @param value The value.
         */
        void int16le(int value)
        {
            bytes(value & 0xFF, value >> 8 & 0xFF);
        }

        /**
         * Appends a 32-bit big-endian value.
         *
         * @param value The value.
         */
        void int32(int value)
        {
            int16(value >>> 16);
            int16(value & 0xFFFF);
        }

        /**
         * Appends a MIDI variable length quantity: 7 bits per byte, most significant first.
         *
         * @param value The value.
         */
        void varlen(int value)
        {
            int shift = 28;
            while (shift > 0 && value >> shift == 0)
            {
                shift -= 7;
            }
            while (shift > 0)
            {
                output.write(0x80 | value >> shift & 0x7F);
                shift -= 7;
            }
            output.write(value & 0x7F);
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
         * Appends a text padded with zeros to a length.
         *
         * @param text The text.
         * @param length The length.
         */
        void padded(String text, int length)
        {
            text(text);
            zeros(length - text.length());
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
