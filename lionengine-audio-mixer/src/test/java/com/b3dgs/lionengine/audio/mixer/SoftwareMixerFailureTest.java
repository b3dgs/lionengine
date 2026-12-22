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
package com.b3dgs.lionengine.audio.mixer;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.PcmStream;

/**
 * Regression tests of the failure paths of the {@link SoftwareMixer} (ADR-0464): an {@link Error} thrown by a stream
 * leaves no control waiting, and the pool of end events never runs out when a voice is played while the last buffer of
 * a fade is read.
 */
final class SoftwareMixerFailureTest
{
    /** Sample rate of the output. */
    private static final int RATE = 44_100;
    /** Frames of a mixed buffer. */
    private static final int FRAMES = 64;
    /** Format of the sounds. */
    private static final PcmFormat STEREO = new PcmFormat(RATE, PcmFormat.STEREO);
    /** Bound of a control that must not wait for ever. */
    private static final Duration BOUND = Duration.ofSeconds(5L);

    /** The inbox. */
    private final InboxSpy inbox = new InboxSpy();
    /** The mixer. */
    private final SoftwareMixer mixer = new SoftwareMixer(inbox, 2, RATE, FRAMES);
    /** The bytes of a buffer. */
    private final byte[] bytes = new byte[mixer.getBufferBytes()];
    /** The voices ended. */
    private final List<Integer> ended = new ArrayList<>();
    /** The voices whose fade ended. */
    private final List<Integer> faded = new ArrayList<>();

    /**
     * Creates the test.
     */
    SoftwareMixerFailureTest()
    {
        super();
    }

    /**
     * An error thrown while a voice is read leaves the mixer, ends the voice, and no control waits for a read that is
     * over: the stop, the pauses and the close return.
     */
    @Test
    void testErrorLeavesNoControlWaiting()
    {
        final StackOverflowError failure = new StackOverflowError("Injected");
        mixer.setVoiceListener(ended::add);
        final int voice = mixer.play(new ActionStream(() ->
        {
            throw failure;
        }), 1.0);
        final int other = mixer.play(new PcmBuffer(STEREO, new short[FRAMES * 8 * PcmFormat.STEREO]), 1.0, true);

        assertEquals(failure, assertThrows(StackOverflowError.class, () -> mixer.mix(bytes)));

        assertTimeoutPreemptively(BOUND, () ->
        {
            mixer.pause(voice);
            mixer.stop(voice);
            mixer.pauseOutput();
            mixer.resumeOutput();
        });
        inbox.deliverAll();
        assertEquals(List.of(Integer.valueOf(voice)), ended);
        assertTrue(mixer.isPlaying(other));
        assertTimeoutPreemptively(BOUND, mixer::close);
        assertFalse(mixer.isPlaying(other));
    }

    /**
     * A voice played while the last buffer of a fade is read finds an event for its end, as the fade and the faded
     * voice do, although none is delivered meanwhile.
     */
    @Test
    void testPlayDuringTheLastBufferOfFade()
    {
        mixer.setVoiceListener(ended::add);
        mixer.setFadeListener(faded::add);
        final PcmBuffer sound = new PcmBuffer(STEREO, new short[FRAMES / 2 * PcmFormat.STEREO]);
        final int[] second = new int[1];
        final int first = mixer.play(new ActionStream(() -> second[0] = mixer.play(sound, 1.0, false)), 1.0);
        mixer.fade(first, 0.0, 0.0);

        assertDoesNotThrow(() -> mixer.mix(bytes));
        assertDoesNotThrow(() -> mixer.mix(bytes));

        inbox.deliverAll();
        assertEquals(List.of(Integer.valueOf(first)), faded);
        assertEquals(List.of(Integer.valueOf(second[0]), Integer.valueOf(first)), ended);
    }

    /**
     * A mix into no array or into one too short is refused before anything is mixed.
     */
    @Test
    void testMixTarget()
    {
        final byte[] tooShort = new byte[mixer.getBufferBytes() - 1];

        assertThrows(IllegalArgumentException.class, () -> mixer.mix(tooShort));
        assertThrows(IllegalArgumentException.class, () -> mixer.mix(null));
        assertEquals(0L, mixer.getMixedFrames());
    }

    /**
     * Stream of a buffer and a half that runs an action inside its only read.
     */
    private static final class ActionStream implements PcmStream
    {
        /** The action. */
        private final Runnable action;

        /**
         * Creates the stream.
         *
         * @param action The action of the read.
         */
        ActionStream(Runnable action)
        {
            this.action = action;
        }

        @Override
        public PcmFormat getFormat()
        {
            return STEREO;
        }

        @Override
        public int read(short[] target, int offset, int frames)
        {
            action.run();
            return FRAMES + FRAMES / 2;
        }
    }
}
