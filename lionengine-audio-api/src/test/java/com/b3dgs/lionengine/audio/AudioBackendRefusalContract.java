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
package com.b3dgs.lionengine.audio;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;

/**
 * Contract suite of what every {@link AudioBackend} refuses, whether it plays or not (ADR-0045, ADR-0069, ADR-0071,
 * ADR-0213, ADR-0464): the arguments out of range, whatever the voice, and a play once closed.
 *
 * <p>
 * Published in the {@code audio-api} test JAR. A backend that plays binds {@link AudioBackendContract}, which extends
 * this suite; {@link SilentAudioBackend}, which never gives a voice, binds this suite only. It holds the sounds and the
 * streams of both.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class AudioBackendRefusalContract
{
    /** Format of the sounds of the suite. */
    protected static final PcmFormat FORMAT = new PcmFormat(44_100, PcmFormat.STEREO);
    /** Frames of the sound of the suite: 0.05 s. */
    protected static final int FRAMES = 2_205;
    /** Duration of the fades of the suite, in seconds: {@link #FADE_FRAMES} frames of {@link #FORMAT}. */
    protected static final double FADE_SECONDS = 0.2;
    /** Margin of the fade checks, in frames: four audio buffers of 512 frames. */
    protected static final int MARGIN = 2_048;
    /** Cutoff of the low-pass checks, in Hz. */
    protected static final double LOW_PASS = 1_000.0;

    /**
     * Creates a sound of the suite: a quiet square wave.
     *
     * @param frames The number of frames.
     * @return The sound.
     */
    protected static PcmBuffer sound(int frames)
    {
        final short[] samples = new short[frames * FORMAT.channels()];
        for (int i = 0; i < samples.length; i++)
        {
            samples[i] = (short) ((i / 100 & 1) == 0 ? 1_000 : -1_000);
        }
        return new PcmBuffer(FORMAT, samples);
    }

    /**
     * Creates a backend posting to an inbox.
     *
     * @param inbox The inbox.
     * @return The backend, open.
     */
    protected abstract AudioBackend createBackend(InboxSpy inbox);

    /**
     * Lets frames of {@link #FORMAT} play, then returns, so that every end posted by then is in the inbox.
     *
     * @param backend The backend.
     * @param frames The number of frames.
     */
    protected abstract void advance(AudioBackend backend, int frames);

    /**
     * Closing stops every voice and is idempotent; a closed backend refuses to play; a {@code null} buffer is refused.
     */
    @Test
    void testClose()
    {
        final InboxSpy inbox = new InboxSpy();
        final AudioBackend backend = createBackend(inbox);
        final PcmBuffer buffer = sound(FRAMES);
        assertThrows(IllegalArgumentException.class, () -> backend.play((PcmBuffer) null, 1.0, false));
        final int voice = backend.play(buffer, 1.0, false);

        backend.close();
        backend.close();

        assertFalse(backend.isPlaying(voice));
        assertThrows(IllegalStateException.class, () -> backend.play(buffer, 1.0, false));
    }
    /**
     * Gains in {@code [0, 1]} are accepted at the play and later, also for an ended or unknown voice, without effect;
     * NaN, infinite and out of range gains are refused at the play and later.
     */
    @Test
    void testGain()
    {
        final InboxSpy inbox = new InboxSpy();
        final AudioBackend backend = createBackend(inbox);
        final PcmBuffer buffer = sound(FRAMES);
        final int voice = backend.play(buffer, 0.0, false);
        final int stream = backend.play(new CountingStream(FRAMES), 0.5);

        backend.setGain(voice, 1.0);
        backend.setGain(stream, 0.25);
        backend.setGain(Integer.MAX_VALUE, 0.5);
        final double[] refused =
        {
            -0.5, 1.5, Double.NaN, Double.POSITIVE_INFINITY
        };
        final CountingStream refusedStream = new CountingStream(FRAMES);
        for (final double gain : refused)
        {
            assertThrows(IllegalArgumentException.class, () -> backend.play(buffer, gain, false));
            assertThrows(IllegalArgumentException.class, () -> backend.play(refusedStream, gain));
            assertThrows(IllegalArgumentException.class, () -> backend.setGain(voice, gain));
        }
        advance(backend, 3 * FRAMES);
        inbox.deliverAll();

        assertFalse(backend.isPlaying(voice));
        assertFalse(backend.isPlaying(stream));
        backend.setGain(voice, 0.5);
        assertEquals(0, refusedStream.getCalls());
        backend.close();
    }
    /**
     * Gains and durations are checked whatever the voice: NaN, infinite and out of range gains, NaN, infinite and
     * negative durations are refused; a fade of an ended or unknown voice has no effect.
     */
    @Test
    void testFadeRefused()
    {
        final InboxSpy inbox = new InboxSpy();
        final AudioBackend backend = createBackend(inbox);
        final List<Integer> faded = new ArrayList<>();
        backend.setFadeListener(faded::add);
        final int voice = backend.play(sound(FRAMES), 1.0, false);
        final double[] gains =
        {
            -0.5, 1.5, Double.NaN, Double.POSITIVE_INFINITY
        };
        final double[] durations =
        {
            -0.1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
        };
        for (final double gain : gains)
        {
            assertThrows(IllegalArgumentException.class, () -> backend.fade(voice, gain, FADE_SECONDS));
            assertThrows(IllegalArgumentException.class, () -> backend.fade(Integer.MAX_VALUE, gain, FADE_SECONDS));
        }
        for (final double seconds : durations)
        {
            assertThrows(IllegalArgumentException.class, () -> backend.fade(voice, 0.5, seconds));
            assertThrows(IllegalArgumentException.class, () -> backend.fade(Integer.MAX_VALUE, 0.5, seconds));
        }

        backend.fade(Integer.MAX_VALUE, 0.5, 0.0);
        advance(backend, 2 * FRAMES);
        inbox.deliverAll();
        backend.fade(voice, 0.5, 0.0);
        advance(backend, MARGIN);
        inbox.deliverAll();

        assertFalse(backend.isPlaying(voice));
        assertTrue(faded.isEmpty());
        backend.close();
    }
    /**
     * An invalid reverb send is refused at the play and later, whatever the voice, and no reverberation too; valid ones
     * are accepted, also for an unknown voice.
     */
    @Test
    void testReverbRefused()
    {
        final AudioBackend backend = createBackend(new InboxSpy());
        final PcmBuffer buffer = sound(FRAMES);
        final CountingStream stream = new CountingStream(FRAMES);
        final int voice = backend.play(buffer, 1.0, false);
        backend.setReverbSend(voice, Audio.MAX_REVERB_SEND);
        backend.setReverbSend(Integer.MAX_VALUE, Audio.MAX_REVERB_SEND);
        backend.setReverb(Reverb.CAVE);
        assertThrows(IllegalArgumentException.class, () -> backend.setReverb(null));
        final double[] sends =
        {
            -0.5, 1.5, Double.NaN
        };
        for (final double send : sends)
        {
            assertThrows(IllegalArgumentException.class,
                         () -> backend.play(buffer,
                                            1.0,
                                            Audio.CENTER_PAN,
                                            Audio.NORMAL_PITCH,
                                            Audio.NO_LOW_PASS,
                                            send,
                                            false));
            assertThrows(IllegalArgumentException.class,
                         () -> backend.play(stream,
                                            1.0,
                                            Audio.CENTER_PAN,
                                            Audio.NORMAL_PITCH,
                                            Audio.NO_LOW_PASS,
                                            send));
            assertThrows(IllegalArgumentException.class, () -> backend.setReverbSend(voice, send));
            assertThrows(IllegalArgumentException.class, () -> backend.setReverbSend(Integer.MAX_VALUE, send));
        }
        assertEquals(0, stream.getCalls());
        backend.close();
    }

    /**
     * Pans in {@code [-1, 1]}, pitches in {@code [0.5, 2]} and positive cutoffs are accepted at the play and later,
     * also for an ended or unknown voice, without effect; NaN and out of range values are refused at the play and
     * later, whatever the voice, and nothing is played then.
     */
    @Test
    void testShapeRefused()
    {
        final InboxSpy inbox = new InboxSpy();
        final AudioBackend backend = createBackend(inbox);
        final PcmBuffer buffer = sound(FRAMES);
        final CountingStream stream = new CountingStream(FRAMES);
        final int voice = backend.play(buffer, 1.0, false);
        backend.setPan(Integer.MAX_VALUE, Audio.MAX_PAN);
        backend.setPitch(Integer.MAX_VALUE, Audio.MIN_PITCH);
        backend.setLowPass(Integer.MAX_VALUE, LOW_PASS);
        final double[] pans =
        {
            -1.5, 1.5, Double.NaN
        };
        for (final double pan : pans)
        {
            assertThrows(IllegalArgumentException.class,
                         () -> backend.play(buffer, 1.0, pan, Audio.NORMAL_PITCH, Audio.NO_LOW_PASS, false));
            assertThrows(IllegalArgumentException.class,
                         () -> backend.play(stream, 1.0, pan, Audio.NORMAL_PITCH, Audio.NO_LOW_PASS));
            assertThrows(IllegalArgumentException.class, () -> backend.setPan(voice, pan));
            assertThrows(IllegalArgumentException.class, () -> backend.setPan(Integer.MAX_VALUE, pan));
        }
        final double[] pitches =
        {
            0.25, 2.5, 0.0, Double.NaN
        };
        for (final double pitch : pitches)
        {
            assertThrows(IllegalArgumentException.class,
                         () -> backend.play(buffer, 1.0, Audio.CENTER_PAN, pitch, Audio.NO_LOW_PASS, false));
            assertThrows(IllegalArgumentException.class,
                         () -> backend.play(stream, 1.0, Audio.CENTER_PAN, pitch, Audio.NO_LOW_PASS));
            assertThrows(IllegalArgumentException.class, () -> backend.setPitch(voice, pitch));
        }
        final double[] cutoffs =
        {
            0.0, -LOW_PASS, Double.NaN, Double.NEGATIVE_INFINITY
        };
        for (final double cutoff : cutoffs)
        {
            assertThrows(IllegalArgumentException.class,
                         () -> backend.play(buffer, 1.0, Audio.CENTER_PAN, Audio.NORMAL_PITCH, cutoff, false));
            assertThrows(IllegalArgumentException.class,
                         () -> backend.play(stream, 1.0, Audio.CENTER_PAN, Audio.NORMAL_PITCH, cutoff));
            assertThrows(IllegalArgumentException.class, () -> backend.setLowPass(voice, cutoff));
        }
        advance(backend, 3 * FRAMES);
        inbox.deliverAll();

        assertFalse(backend.isPlaying(voice));
        backend.setPan(voice, Audio.MIN_PAN);
        backend.setPitch(voice, Audio.MAX_PITCH);
        backend.setLowPass(voice, LOW_PASS);
        assertEquals(0, stream.getCalls());
        assertDoesNotThrow(() -> backend.play(buffer, 1.0, false));
        backend.close();
    }
    /**
     * Stream of the suite in {@link #FORMAT}: a quiet square wave of a given number of frames, counting the frames read
     * and the calls. Thread-safe, since a real backend reads it on its own thread.
     */
    protected static final class CountingStream implements PcmStream
    {
        /** The frames of the sound. */
        private final int frames;
        /** The frames read. */
        private int read;
        /** The frames after which a read throws, {@code -1} for never. */
        private final int failAfter;
        /** The calls of {@link #read(short[], int, int)}. */
        private int calls;

        /**
         * Creates the stream.
         *
         * @param frames The frames of the sound.
         */
        public CountingStream(int frames)
        {
            this(frames, -1);
        }

        /**
         * Creates a stream that fails: its first read once {@code failAfter} frames were read throws an {@link
         * IllegalStateException}, as a decoder bug would.
         *
         * @param frames The frames of the sound.
         * @param failAfter The frames read before the failure, {@code -1} for never.
         */
        public CountingStream(int frames, int failAfter)
        {
            this.frames = frames;
            this.failAfter = failAfter;
        }

        /**
         * Returns the frames read.
         *
         * @return The frames given to the backend.
         */
        public synchronized int getRead()
        {
            return read;
        }

        /**
         * Returns the number of reads.
         *
         * @return The calls of {@link #read(short[], int, int)}.
         */
        public synchronized int getCalls()
        {
            return calls;
        }

        @Override
        public PcmFormat getFormat()
        {
            return FORMAT;
        }

        @Override
        public synchronized int read(short[] target, int offset, int count)
        {
            final int channels = FORMAT.channels();
            if (target == null || offset < 0 || count < 0 || offset > target.length - count * channels)
            {
                throw new IllegalArgumentException("Invalid frame range");
            }
            calls++;
            if (failAfter >= 0 && read >= failAfter)
            {
                throw new IllegalStateException("Failing stream of the suite");
            }
            final int copied = Math.min(count, frames - read);
            for (int i = 0; i < copied * channels; i++)
            {
                target[offset + i] = (short) (((read * channels + i) / 100 & 1) == 0 ? 1_000 : -1_000);
            }
            read += copied;
            return copied;
        }
    }
}
