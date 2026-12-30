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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;

import android.os.SystemClock;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxEvent;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.PcmStream;
import com.b3dgs.lionengine.audio.android.AndroidAudioBackend;

/**
 * Runs the {@code AndroidAudioBackend} of {@code audio-android} on Android API 26 over a real {@code AudioTrack}
 * (ADR-0045, ADR-0126, REQ-AUDIO-002, REQ-AUDIO-009): the cases of the {@code AudioBackendContract} suite of the
 * {@code audio-api} test JAR, replicated in JUnit 4 with their expected values, and the positions reported by the
 * track. The suite itself is in JUnit Jupiter, which the Android runner does not run (ADR-0050): {@code
 * AndroidAudioBackendContractTest} of {@code audio-android} runs it on the JVM, over a fake device. No sound device is
 * needed: the track consumes its frames at the pace of the platform mixer, and the time of the suite is the position of
 * the mixing thread: letting frames play waits until the backend has mixed them, or until their time and a timeout have
 * passed while the output is held. The track takes its frames in periods of the platform mixer, so the mixing runs
 * ahead by up to one period; the timeline of the test does not follow it, so that the excess
 * never adds up, and the margin of the fade checks of the suite covers one period: checked on the JVM against a track
 * emulated at the pace of a device, with periods of 240, 1,024 and 2,048 frames.
 */
@RunWith(AndroidJUnit4.class)
public final class AndroidAudioTest
{
    /** Format of the sounds of the suite. */
    private static final PcmFormat FORMAT = new PcmFormat(44_100, PcmFormat.STEREO);
    /** Frames of the sound of the suite: 0.05 s. */
    private static final int FRAMES = 2_205;
    /** Duration of the fades of the suite, in seconds: {@link #FADE_FRAMES} frames of {@link #FORMAT}. */
    private static final double FADE_SECONDS = 0.2;
    /** Frames of a fade of the suite. */
    private static final int FADE_FRAMES = 8_820;
    /** Margin of the fade checks, in frames: four audio buffers of 512 frames. */
    private static final int MARGIN = 2_048;
    /** Wait after the creation, in milliseconds, so that the track buffer is full and the mixing paced. */
    private static final long SETTLE_MILLIS = 300L;
    /** Longest wait beyond the time of the frames let play, in milliseconds. */
    private static final long TIMEOUT_MILLIS = 1_000L;
    /** Wait between two checks of the position, in milliseconds. */
    private static final long POLL_MILLIS = 1L;
    /** Milliseconds per second. */
    private static final long MILLIS = 1_000L;

    /**
     * Creates a sound of the suite: a quiet square wave.
     *
     * @param frames The number of frames.
     * @return The sound.
     */
    private static PcmBuffer sound(int frames)
    {
        final short[] samples = new short[frames * FORMAT.channels()];
        for (int i = 0; i < samples.length; i++)
        {
            samples[i] = (short) ((i / 100 & 1) == 0 ? 1_000 : -1_000);
        }
        return new PcmBuffer(FORMAT, samples);
    }

    /**
     * Creates a backend on the target context, posting to an inbox, waits until its track buffer is full, and starts
     * the timeline of the test at the frames it has mixed.
     *
     * @param inbox The inbox.
     * @return The backend, open.
     */
    private AndroidAudioBackend createBackend(Inbox inbox)
    {
        final AndroidAudioBackend backend = new AndroidAudioBackend(InstrumentationRegistry.getInstrumentation()
                                                                                           .getTargetContext(),
                                                                    inbox);
        SystemClock.sleep(SETTLE_MILLIS);
        timeline = backend.getMixedFrames();
        return backend;
    }

    /**
     * Lets frames of {@link #FORMAT} play: moves the timeline of the test by them at the rate of the backend and waits
     * until the backend has mixed up to it, so that every end posted by then is in the inbox (the mixer posts them
     * before it counts the buffer), or until their time and {@link #TIMEOUT_MILLIS} have passed, when the output is
     * held. The timeline does not follow the frames mixed beyond it, so that the bursts of the track do not add up, unless
     * they are more than {@link #MARGIN}.
     *
     * @param backend The backend.
     * @param frames The number of frames.
     */
    private void advance(AudioBackend backend, int frames)
    {
        final AndroidAudioBackend android = (AndroidAudioBackend) backend;
        final long rate = FORMAT.sampleRate();
        // The mixing is ahead by more than a period of the track: the test itself was held since the last frames let play.
        timeline = Math.max(timeline, android.getMixedFrames() - MARGIN);
        timeline += ((long) frames * android.getSampleRate() + rate - 1L) / rate;
        final long target = timeline;
        final long deadline = SystemClock.uptimeMillis() + frames * MILLIS / FORMAT.sampleRate() + TIMEOUT_MILLIS;
        while (android.getMixedFrames() < target && SystemClock.uptimeMillis() < deadline)
        {
            SystemClock.sleep(POLL_MILLIS);
        }
    }

    /**
     * Waits until the backend has read a stream once, or until {@link #TIMEOUT_MILLIS} have passed: when the test is held
     * between the creation of the backend and the play, the frames of {@link #advance} are already mixed.
     *
     * @param stream The stream.
     */
    private static void waitRead(CountingStream stream)
    {
        final long deadline = SystemClock.uptimeMillis() + TIMEOUT_MILLIS;
        while (stream.getRead() == 0 && SystemClock.uptimeMillis() < deadline)
        {
            SystemClock.sleep(POLL_MILLIS);
        }
    }

    /** The timeline of the test: the output frame the backend has to reach, at its rate. */
    private long timeline;

    /**
     * Creates the test.
     */
    public AndroidAudioTest()
    {
        super();
    }

    /**
     * The track plays: its position advances at the output rate of the device, behind the frames mixed, and stays
     * while the output is held; once resumed the mixing and the track go on (a pause interrupting a blocked write must
     * not end the mixing); the backend runs at the output rate of the device and closes.
     */
    @Test
    public void testPositions()
    {
        final AndroidAudioBackend backend = createBackend(new SyncInbox());
        final int rate = backend.getSampleRate();
        assertTrue(rate >= 8_000);
        final long before = backend.getPlayedFrames();
        final long start = SystemClock.uptimeMillis();

        SystemClock.sleep(MILLIS);

        final long played = backend.getPlayedFrames() - before;
        final long elapsed = SystemClock.uptimeMillis() - start;
        assertTrue("Played " + played + " frames in " + elapsed + " ms", played >= rate * elapsed / MILLIS / 2L);
        assertTrue(backend.getMixedFrames() >= backend.getPlayedFrames());
        backend.pauseOutput();
        SystemClock.sleep(SETTLE_MILLIS);
        final long held = backend.getPlayedFrames();
        final long mixed = backend.getMixedFrames();
        SystemClock.sleep(SETTLE_MILLIS);
        assertEquals(held, backend.getPlayedFrames());
        backend.resumeOutput();
        SystemClock.sleep(SETTLE_MILLIS);
        final String resumed = "Played " + backend.getPlayedFrames() + " after " + held + " held, mixed "
                               + backend.getMixedFrames() + " after " + mixed;
        assertTrue(resumed, backend.getMixedFrames() > mixed);
        assertTrue(resumed, backend.getPlayedFrames() > held);
        backend.close();
        assertEquals(backend.getPlayedFrames(), backend.getPlayedFrames());
    }

    /**
     * A sound plays on a positive voice until its end, which reaches the listener at the inbox delivery, once.
     */
    @Test
    public void testPlayToEnd()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final List<Integer> ended = new ArrayList<>();
        backend.setVoiceListener(ended::add);

        final int voice = backend.play(sound(FRAMES), 1.0, false);

        assertTrue(voice > 0);
        assertTrue(backend.isPlaying(voice));
        advance(backend, 2 * FRAMES);
        assertTrue(ended.isEmpty());
        inbox.deliverAll();
        assertEquals(List.of(Integer.valueOf(voice)), ended);
        assertFalse(backend.isPlaying(voice));
        inbox.deliverAll();
        assertEquals(1, ended.size());
        backend.close();
    }

    /**
     * Voices are distinct and never reused, even after their end.
     */
    @Test
    public void testVoicesDistinct()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final int first = backend.play(sound(FRAMES), 1.0, false);
        final int second = backend.play(sound(FRAMES), 1.0, false);
        advance(backend, 2 * FRAMES);
        inbox.deliverAll();

        final int third = backend.play(sound(FRAMES), 1.0, false);

        assertNotEquals(first, second);
        assertNotEquals(first, third);
        assertNotEquals(second, third);
        backend.close();
    }

    /**
     * A stopped voice stops at once and posts no end; stopping again, or an unknown voice, has no effect.
     */
    @Test
    public void testStop()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final List<Integer> ended = new ArrayList<>();
        backend.setVoiceListener(ended::add);
        final int voice = backend.play(sound(FRAMES), 1.0, false);

        backend.stop(voice);
        backend.stop(voice);
        backend.stop(Integer.MAX_VALUE);
        advance(backend, 2 * FRAMES);
        inbox.deliverAll();

        assertFalse(backend.isPlaying(voice));
        assertFalse(backend.isPlaying(Integer.MAX_VALUE));
        assertTrue(ended.isEmpty());
        backend.close();
    }

    /**
     * A play refused for its arguments takes no voice: the next one plays, on a new voice.
     */
    @Test
    public void testPlayAfterRefusal()
    {
        final AudioBackend backend = createBackend(new SyncInbox());
        final PcmBuffer buffer = sound(FRAMES);
        final int voice = backend.play(buffer, 1.0, false);

        assertThrows(IllegalArgumentException.class, () -> backend.play(buffer, Double.NaN, false));

        assertTrue(backend.play(buffer, 1.0, false) > voice);
        backend.close();
    }

    /**
     * Beyond the voice limit nothing is played and {@link AudioBackend#NO_VOICE} is returned; a voice is free again
     * once one is stopped.
     */
    @Test
    public void testVoiceLimit()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final PcmBuffer longer = sound(20 * FRAMES);
        final int max = backend.getMaxVoices();
        assertTrue(max > 0);
        int first = AudioBackend.NO_VOICE;
        for (int i = 0; i < max; i++)
        {
            final int voice = backend.play(longer, 1.0, false);
            assertTrue(voice > 0);
            if (i == 0)
            {
                first = voice;
            }
        }

        assertEquals(AudioBackend.NO_VOICE, backend.play(longer, 1.0, false));
        backend.stop(first);
        assertTrue(backend.play(longer, 1.0, false) > 0);
        backend.close();
    }

    /**
     * Without listener an end is delivered without effect; the listener can be replaced.
     */
    @Test
    public void testListener()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final List<Integer> ended = new ArrayList<>();
        backend.setVoiceListener(voice -> ended.add(Integer.valueOf(-voice)));
        backend.setVoiceListener(null);
        backend.play(sound(FRAMES), 1.0, false);
        advance(backend, 2 * FRAMES);
        inbox.deliverAll();
        backend.setVoiceListener(ended::add);
        final int voice = backend.play(sound(FRAMES), 1.0, false);
        advance(backend, 2 * FRAMES);
        inbox.deliverAll();

        assertEquals(List.of(Integer.valueOf(voice)), ended);
        backend.close();
    }

    /**
     * Closing stops every voice and is idempotent; a closed backend refuses to play; a {@code null} buffer is refused.
     */
    @Test
    public void testClose()
    {
        final SyncInbox inbox = new SyncInbox();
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
     * A stream plays on a positive voice until it returns fewer frames than asked; it is read to its end, never after,
     * and its end reaches the listener at the inbox delivery, once.
     */
    @Test
    public void testStreamToEnd()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final List<Integer> ended = new ArrayList<>();
        backend.setVoiceListener(ended::add);
        final CountingStream stream = new CountingStream(3 * FRAMES);

        final int voice = backend.play(stream, 1.0);

        assertTrue(voice > 0);
        assertTrue(backend.isPlaying(voice));
        advance(backend, 5 * FRAMES);
        assertTrue(ended.isEmpty());
        inbox.deliverAll();
        assertEquals(List.of(Integer.valueOf(voice)), ended);
        assertFalse(backend.isPlaying(voice));
        assertEquals(3 * FRAMES, stream.getRead());
        final int calls = stream.getCalls();
        advance(backend, 2 * FRAMES);
        inbox.deliverAll();
        assertEquals(calls, stream.getCalls());
        assertEquals(1, ended.size());
        backend.close();
    }

    /**
     * A stopped stream is no longer read once the stop returned and posts no end; buffer and streamed voices share the
     * numbering.
     */
    @Test
    public void testStreamStop()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final List<Integer> ended = new ArrayList<>();
        backend.setVoiceListener(ended::add);
        final CountingStream stream = new CountingStream(100 * FRAMES);
        final int buffered = backend.play(sound(FRAMES), 1.0, false);
        final int voice = backend.play(stream, 1.0);
        advance(backend, FRAMES / 2);
        waitRead(stream);

        backend.stop(voice);
        final int calls = stream.getCalls();
        advance(backend, 2 * FRAMES);
        inbox.deliverAll();

        assertNotEquals(buffered, voice);
        assertTrue(stream.getRead() > 0);
        assertEquals(calls, stream.getCalls());
        assertFalse(backend.isPlaying(voice));
        assertEquals(List.of(Integer.valueOf(buffered)), ended);
        backend.close();
    }

    /**
     * Streamed and buffer voices share the voice limit; a stream refused for lack of voice is never read.
     */
    @Test
    public void testStreamVoiceLimit()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final int max = backend.getMaxVoices();
        int first = AudioBackend.NO_VOICE;
        for (int i = 0; i < max; i++)
        {
            final int voice = backend.play(new CountingStream(100 * FRAMES), 1.0);
            assertTrue(voice > 0);
            if (i == 0)
            {
                first = voice;
            }
        }
        final CountingStream refused = new CountingStream(FRAMES);

        assertEquals(AudioBackend.NO_VOICE, backend.play(refused, 1.0));
        assertEquals(AudioBackend.NO_VOICE, backend.play(sound(FRAMES), 1.0, false));
        advance(backend, FRAMES);
        assertEquals(0, refused.getCalls());
        backend.stop(first);
        assertTrue(backend.play(sound(FRAMES), 1.0, false) > 0);
        backend.close();
    }

    /**
     * Closing stops the streams, which are no longer read; a closed backend refuses to play a stream; a {@code null}
     * stream is refused.
     */
    @Test
    public void testStreamClose()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final CountingStream stream = new CountingStream(100 * FRAMES);
        assertThrows(IllegalArgumentException.class, () -> backend.play((PcmStream) null, 1.0));
        final int voice = backend.play(stream, 1.0);
        advance(backend, FRAMES / 2);

        backend.close();
        final int calls = stream.getCalls();
        advance(backend, FRAMES);

        assertFalse(backend.isPlaying(voice));
        assertEquals(calls, stream.getCalls());
        final CountingStream late = new CountingStream(FRAMES);
        assertThrows(IllegalStateException.class, () -> backend.play(late, 1.0));
    }

    /**
     * Gains in {@code [0, 1]} are accepted at the play and later, also for an ended or unknown voice, without effect;
     * NaN, infinite and out of range gains are refused at the play and later.
     */
    @Test
    public void testGain()
    {
        final SyncInbox inbox = new SyncInbox();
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
     * A looping buffer voice never ends by itself and posts no end, until it is stopped; a looping buffer of no frame
     * ends at once.
     */
    @Test
    public void testLooping()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final List<Integer> ended = new ArrayList<>();
        backend.setVoiceListener(ended::add);

        final int voice = backend.play(sound(FRAMES), 1.0, true);
        final int empty = backend.play(sound(0), 1.0, true);
        advance(backend, 5 * FRAMES + FRAMES / 3);
        inbox.deliverAll();

        assertTrue(backend.isPlaying(voice));
        assertFalse(backend.isPlaying(empty));
        assertEquals(List.of(Integer.valueOf(empty)), ended);
        backend.stop(voice);
        advance(backend, FRAMES);
        inbox.deliverAll();
        assertFalse(backend.isPlaying(voice));
        assertEquals(1, ended.size());
        backend.close();
    }

    /**
     * A paused buffer voice keeps its voice, is still playing and does not end; resumed, it ends after its remaining
     * frames; pausing or resuming twice, an ended or an unknown voice has no effect; stopping a paused voice posts no
     * end.
     */
    @Test
    public void testPause()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final List<Integer> ended = new ArrayList<>();
        backend.setVoiceListener(ended::add);
        final int voice = backend.play(sound(20 * FRAMES), 1.0, false);
        final int stopped = backend.play(sound(20 * FRAMES), 1.0, false);

        backend.pause(voice);
        backend.pause(voice);
        backend.pause(stopped);
        advance(backend, 40 * FRAMES);
        inbox.deliverAll();

        assertTrue(backend.isPlaying(voice));
        assertTrue(ended.isEmpty());
        backend.stop(stopped);
        backend.resume(voice);
        backend.resume(voice);
        backend.pause(Integer.MAX_VALUE);
        backend.resume(Integer.MAX_VALUE);
        advance(backend, 40 * FRAMES);
        inbox.deliverAll();
        assertEquals(List.of(Integer.valueOf(voice)), ended);
        backend.pause(voice);
        backend.resume(voice);
        assertFalse(backend.isPlaying(voice));
        assertFalse(backend.isPlaying(stopped));
        backend.close();
    }

    /**
     * A paused voice counts in the voice limit.
     */
    @Test
    public void testPausedVoiceLimit()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final PcmBuffer longer = sound(20 * FRAMES);
        final int max = backend.getMaxVoices();
        for (int i = 0; i < max; i++)
        {
            backend.pause(backend.play(longer, 1.0, false));
        }

        assertEquals(AudioBackend.NO_VOICE, backend.play(longer, 1.0, false));
        backend.close();
    }

    /**
     * A paused stream is not read once the pause returned, and is read again once resumed, to its end.
     */
    @Test
    public void testStreamPause()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final List<Integer> ended = new ArrayList<>();
        backend.setVoiceListener(ended::add);
        final CountingStream stream = new CountingStream(3 * FRAMES);
        final int voice = backend.play(stream, 1.0);
        advance(backend, FRAMES / 2);

        backend.pause(voice);
        final int calls = stream.getCalls();
        advance(backend, 5 * FRAMES);
        inbox.deliverAll();

        assertEquals(calls, stream.getCalls());
        assertTrue(backend.isPlaying(voice));
        assertTrue(ended.isEmpty());
        backend.resume(voice);
        advance(backend, 5 * FRAMES);
        inbox.deliverAll();
        assertEquals(3 * FRAMES, stream.getRead());
        assertEquals(List.of(Integer.valueOf(voice)), ended);
        backend.close();
    }

    /**
     * A paused output holds every voice: none ends, no stream is read, a voice played meanwhile waits; once resumed
     * they play on, except a voice paused on its own; pausing or resuming the output twice has no effect.
     */
    @Test
    public void testOutputPause()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final List<Integer> ended = new ArrayList<>();
        backend.setVoiceListener(ended::add);
        final int alone = backend.play(sound(FRAMES), 1.0, false);
        backend.pause(alone);
        final CountingStream stream = new CountingStream(FRAMES);
        final int streamed = backend.play(stream, 1.0);

        backend.pauseOutput();
        backend.pauseOutput();
        final int calls = stream.getCalls();
        final int during = backend.play(sound(FRAMES), 1.0, false);
        advance(backend, 5 * FRAMES);
        inbox.deliverAll();

        assertEquals(calls, stream.getCalls());
        assertTrue(ended.isEmpty());
        assertTrue(backend.isPlaying(during));
        backend.resumeOutput();
        backend.resumeOutput();
        advance(backend, 5 * FRAMES);
        inbox.deliverAll();
        assertEquals(2, ended.size());
        assertTrue(ended.contains(Integer.valueOf(streamed)));
        assertTrue(ended.contains(Integer.valueOf(during)));
        assertTrue(backend.isPlaying(alone));
        backend.resume(alone);
        advance(backend, 5 * FRAMES);
        inbox.deliverAll();
        assertEquals(3, ended.size());
        backend.close();
        backend.pauseOutput();
        backend.resumeOutput();
    }

    /**
     * A fade completes once, through the inbox, after its duration and not before; the voice plays on at the target
     * gain, also at {@code 0}; without listener a completion is delivered without effect, and the listener can be
     * replaced.
     */
    @Test
    public void testFadeEnd()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final List<Integer> faded = new ArrayList<>();
        backend.setFadeListener(voice -> faded.add(Integer.valueOf(-voice)));
        backend.setFadeListener(faded::add);
        final int voice = backend.play(sound(40 * FRAMES), 1.0, false);
        final int silent = backend.play(sound(40 * FRAMES), 1.0, false);

        backend.fade(voice, 0.0, FADE_SECONDS);
        backend.fade(silent, 0.5, FADE_SECONDS);
        advance(backend, FADE_FRAMES - MARGIN);
        inbox.deliverAll();
        assertTrue(faded.isEmpty());
        advance(backend, 2 * MARGIN);
        inbox.deliverAll();

        // Two fades asked one after the other may start in two buffers: their ends have no order.
        Collections.sort(faded);
        assertEquals(List.of(Integer.valueOf(voice), Integer.valueOf(silent)), faded);
        assertTrue(backend.isPlaying(voice));
        advance(backend, FADE_FRAMES);
        inbox.deliverAll();
        assertEquals(2, faded.size());
        backend.setFadeListener(null);
        backend.fade(voice, 1.0, 0.0);
        advance(backend, MARGIN);
        inbox.deliverAll();
        assertEquals(2, faded.size());
        backend.close();
    }

    /**
     * A fade of no duration completes after the next audio buffer; a streamed voice fades as a buffer voice.
     */
    @Test
    public void testFadeZeroAndStream()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final List<Integer> faded = new ArrayList<>();
        backend.setFadeListener(faded::add);
        final int voice = backend.play(sound(40 * FRAMES), 1.0, false);
        final int stream = backend.play(new CountingStream(40 * FRAMES), 1.0);

        backend.fade(voice, 0.5, 0.0);
        advance(backend, MARGIN);
        inbox.deliverAll();
        assertEquals(List.of(Integer.valueOf(voice)), faded);
        backend.fade(stream, 0.0, FADE_SECONDS);
        advance(backend, FADE_FRAMES + MARGIN);
        inbox.deliverAll();

        assertEquals(List.of(Integer.valueOf(voice), Integer.valueOf(stream)), faded);
        assertTrue(backend.isPlaying(stream));
        backend.close();
    }

    /**
     * Gains and durations are checked whatever the voice: NaN, infinite and out of range gains, NaN, infinite and
     * negative durations are refused; a fade of an ended or unknown voice has no effect.
     */
    @Test
    public void testFadeRefused()
    {
        final SyncInbox inbox = new SyncInbox();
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
     * A new fade replaces the ramp of its voice: only the new one completes, after its own duration from its call.
     */
    @Test
    public void testFadeReplaced()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final List<Integer> faded = new ArrayList<>();
        backend.setFadeListener(faded::add);
        final int voice = backend.play(sound(40 * FRAMES), 1.0, false);
        backend.fade(voice, 0.0, FADE_SECONDS);
        advance(backend, 2 * MARGIN);

        backend.fade(voice, 1.0, FADE_SECONDS);
        advance(backend, FADE_FRAMES - MARGIN);
        inbox.deliverAll();
        assertTrue(faded.isEmpty());
        advance(backend, 2 * MARGIN);
        inbox.deliverAll();

        assertEquals(List.of(Integer.valueOf(voice)), faded);
        backend.close();
    }

    /**
     * A new fade started once the previous one ended, but before its completion is delivered, drops that completion:
     * only the new one completes, at its own time (ADR-0464).
     */
    @Test
    public void testFadeReplacedBeforeDelivery()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final List<Integer> faded = new ArrayList<>();
        backend.setFadeListener(faded::add);
        final int voice = backend.play(sound(40 * FRAMES), 1.0, false);
        backend.fade(voice, 0.0, 0.0);
        advance(backend, 2 * MARGIN);

        backend.fade(voice, 1.0, FADE_SECONDS);
        inbox.deliverAll();
        assertTrue(faded.isEmpty());
        advance(backend, FADE_FRAMES + MARGIN);
        inbox.deliverAll();

        assertEquals(List.of(Integer.valueOf(voice)), faded);
        backend.close();
    }

    /**
     * A gain change during a fade does not end it: the fade completes at its own time.
     */
    @Test
    public void testFadeSetGain()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final List<Integer> faded = new ArrayList<>();
        backend.setFadeListener(faded::add);
        final int voice = backend.play(sound(40 * FRAMES), 1.0, false);
        backend.fade(voice, 0.0, FADE_SECONDS);
        advance(backend, FADE_FRAMES / 2);

        backend.setGain(voice, 0.5);
        advance(backend, FADE_FRAMES / 2 - MARGIN);
        inbox.deliverAll();
        assertTrue(faded.isEmpty());
        advance(backend, 2 * MARGIN);
        inbox.deliverAll();

        assertEquals(List.of(Integer.valueOf(voice)), faded);
        backend.close();
    }

    /**
     * A fade holds while its voice is paused and while the output is paused, and completes once both are resumed.
     */
    @Test
    public void testFadePaused()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final List<Integer> faded = new ArrayList<>();
        backend.setFadeListener(faded::add);
        final int voice = backend.play(sound(40 * FRAMES), 1.0, false);
        final int output = backend.play(sound(40 * FRAMES), 1.0, false);
        backend.fade(voice, 0.0, FADE_SECONDS);
        backend.fade(output, 0.0, FADE_SECONDS);
        advance(backend, MARGIN);

        backend.pause(voice);
        backend.pauseOutput();
        advance(backend, 2 * FADE_FRAMES);
        inbox.deliverAll();
        assertTrue(faded.isEmpty());
        backend.resumeOutput();
        advance(backend, FADE_FRAMES);
        inbox.deliverAll();
        assertEquals(List.of(Integer.valueOf(output)), faded);
        backend.resume(voice);
        advance(backend, FADE_FRAMES);
        inbox.deliverAll();

        assertEquals(List.of(Integer.valueOf(output), Integer.valueOf(voice)), faded);
        backend.close();
    }

    /**
     * A fade is dropped without completion when its voice is stopped, ends by itself first, or the backend closes.
     */
    @Test
    public void testFadeDropped()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final List<Integer> faded = new ArrayList<>();
        final List<Integer> ended = new ArrayList<>();
        backend.setFadeListener(faded::add);
        backend.setVoiceListener(ended::add);
        final int stopped = backend.play(sound(40 * FRAMES), 1.0, false);
        final int shorter = backend.play(sound(FRAMES), 1.0, false);
        final int closed = backend.play(sound(40 * FRAMES), 1.0, false);
        backend.fade(stopped, 0.0, FADE_SECONDS);
        backend.fade(shorter, 0.0, FADE_SECONDS);
        backend.fade(closed, 0.0, FADE_SECONDS);
        advance(backend, FADE_FRAMES / 4);

        backend.stop(stopped);
        advance(backend, FADE_FRAMES / 2);
        backend.close();
        advance(backend, 2 * FADE_FRAMES);
        inbox.deliverAll();

        assertTrue(faded.isEmpty());
        assertEquals(List.of(Integer.valueOf(shorter)), ended);
    }

    /**
     * A stream that throws an unchecked exception ends its voice: the end is posted once, the stream is not read
     * again, and the other voices play on to their end (ADR-0072).
     */
    @Test
    public void testStreamThrowing()
    {
        final SyncInbox inbox = new SyncInbox();
        final AudioBackend backend = createBackend(inbox);
        final List<Integer> ended = new ArrayList<>();
        backend.setVoiceListener(ended::add);
        final CountingStream failing = new CountingStream(100 * FRAMES, FRAMES);
        final int other = backend.play(sound(4 * FRAMES), 1.0, false);
        final int voice = backend.play(failing, 1.0);

        advance(backend, 2 * FRAMES);
        inbox.deliverAll();
        assertEquals(List.of(Integer.valueOf(voice)), ended);
        assertFalse(backend.isPlaying(voice));
        final int calls = failing.getCalls();
        advance(backend, 4 * FRAMES);
        inbox.deliverAll();

        assertEquals(calls, failing.getCalls());
        assertEquals(List.of(Integer.valueOf(voice), Integer.valueOf(other)), ended);
        assertTrue(backend.play(sound(FRAMES), 1.0, false) > 0);
        backend.close();
    }

    /**
     * Stream of the suite in {@link #FORMAT}: a quiet square wave of a given number of frames, counting the frames read
     * and the calls. Thread-safe, since a real backend reads it on its own thread.
     */
    private static final class CountingStream implements PcmStream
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
        CountingStream(int frames)
        {
            this(frames, -1);
        }

        /**
         * Creates a stream that fails: its first read once {@code failAfter} frames were read throws an
         * {@link IllegalStateException}, as a decoder bug would.
         *
         * @param frames The frames of the sound.
         * @param failAfter The frames read before the failure, {@code -1} for never.
         */
        CountingStream(int frames, int failAfter)
        {
            this.frames = frames;
            this.failAfter = failAfter;
        }

        /**
         * Returns the frames read.
         *
         * @return The frames given to the backend.
         */
        synchronized int getRead()
        {
            return read;
        }

        /**
         * Returns the number of reads.
         *
         * @return The calls of {@link #read(short[], int, int)}.
         */
        synchronized int getCalls()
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

    /**
     * Inbox of the test: the events posted by the mixing thread, delivered on the test thread. Thread-safe.
     */
    private static final class SyncInbox implements Inbox
    {
        /** The events posted and not delivered. */
        private final List<InboxEvent> events = new ArrayList<>();

        /**
         * Creates the inbox.
         */
        SyncInbox()
        {
            super();
        }

        @Override
        public synchronized boolean post(InboxEvent event)
        {
            events.add(event);
            return true;
        }

        @Override
        public void deliverAll()
        {
            final List<InboxEvent> delivered;
            synchronized (this)
            {
                delivered = new ArrayList<>(events);
                events.clear();
            }
            for (final InboxEvent event : delivered)
            {
                event.deliver();
            }
        }

        @Override
        public long getDroppedCount()
        {
            return 0L;
        }
    }
}
