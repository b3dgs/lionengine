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

import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.lang.reflect.Field;
import java.util.Arrays;

import org.junit.Test;
import org.junit.runner.RunWith;

import android.media.AudioTimestamp;
import android.media.AudioTrack;
import android.os.SystemClock;
import android.util.Log;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxEvent;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.android.AndroidAudioBackend;

/**
 * Latency of the {@code AndroidAudioBackend} on a device, from the request to the first sample: a measure taken on a
 * physical device outside CI (ADR-0027, ADR-0117, ADR-0126, REQ-AUDIO-003).
 *
 * <p>
 * It runs only when the instrumentation argument {@value #ARGUMENT} is {@code true}, which no CI build passes:
 * {@code ./gradlew :verification:connectedDebugAndroidTest
 * -Pandroid.testInstrumentationRunnerArguments.audioLatency=true} on the reference device of ADR-0117; otherwise it is
 * skipped. A sound played now starts at the output frame the mixer mixes next; the latency is the time from the play
 * until the track reports that frame played, which covers the track buffer and the mixing, plus what the output of the
 * device holds after that position, from the time stamp of the track (ADR-0623). The median of {@link #PLAYS} plays must stay within the
 * best-effort Android target of 100 ms (ADR-0027); the measured value is in the message of the assertion and in the
 * log (tag {@value #TAG}).
 * </p>
 */
@RunWith(AndroidJUnit4.class)
public final class AndroidAudioLatencyTest
{
    /** Instrumentation argument running the measure. */
    private static final String ARGUMENT = "audioLatency";
    /** Log tag of the report. */
    private static final String TAG = "lionengine";
    /** Number of plays measured. */
    private static final int PLAYS = 11;
    /** Android latency target, in milliseconds (ADR-0027). */
    private static final long TARGET_MILLIS = 100L;
    /** Longest wait of one play, in milliseconds. */
    private static final long TIMEOUT_MILLIS = 2_000L;
    /** Pause between two measures, in milliseconds. */
    private static final long PAUSE_MILLIS = 37L;
    /** Wait for the first time stamps of the track, in milliseconds. */
    private static final long WARM_MILLIS = 500L;
    /** Mask of an unsigned 32-bit position. */
    private static final long POSITION_MASK = 0xFFFF_FFFFL;
    /** Nanoseconds per millisecond. */
    private static final double NANOS = 1_000_000.0;

    /**
     * Measures one play.
     *
     * @param backend The backend.
     * @param sound The sound.
     * @return The latency in nanoseconds.
     */
    private static long measure(AndroidAudioBackend backend, PcmBuffer sound)
    {
        final long start = SystemClock.elapsedRealtimeNanos();
        final long frame = backend.getMixedFrames();
        backend.play(sound, 1.0, false);
        final long deadline = SystemClock.uptimeMillis() + TIMEOUT_MILLIS;
        while (backend.getPlayedFrames() < frame && SystemClock.uptimeMillis() < deadline)
        {
            Thread.yield();
        }
        return SystemClock.elapsedRealtimeNanos() - start;
    }

    /**
     * Measures what the output of the device holds after the head of the track, not yet heard.
     *
     * @param track The track, playing.
     * @return The delay in nanoseconds, {@code 0} while the device gives no time stamp.
     */
    private static long measureOutput(AudioTrack track)
    {
        final AudioTimestamp stamp = new AudioTimestamp();
        long delay = 0L;
        if (track.getTimestamp(stamp))
        {
            final double period = NANOS * 1_000.0 / track.getSampleRate();
            final long head = track.getPlaybackHeadPosition() & POSITION_MASK;
            delay = Math.round((head - stamp.framePosition) * period) - (System.nanoTime() - stamp.nanoTime);
        }
        return Math.max(0L, delay);
    }

    /**
     * Gets a private field of the engine: the measure needs the track, which no game does.
     *
     * @param <T> The type of the field.
     * @param owner The object that holds it.
     * @param name The name of the field.
     * @param type The type of the field.
     * @return The value of the field.
     * @throws ReflectiveOperationException If there is no such field.
     */
    private static <T> T get(Object owner, String name, Class<T> type) throws ReflectiveOperationException
    {
        final Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return type.cast(field.get(owner));
    }

    /**
     * Creates the test.
     */
    public AndroidAudioLatencyTest()
    {
        super();
    }

    /**
     * The median latency from the play to its first sample given by the output is within 100 ms.
     *
     * @throws ReflectiveOperationException If the track cannot be read.
     */
    @Test
    public void testLatency() throws ReflectiveOperationException
    {
        assumeTrue(Boolean.parseBoolean(InstrumentationRegistry.getArguments().getString(ARGUMENT)));
        final AndroidAudioBackend backend = new AndroidAudioBackend(InstrumentationRegistry.getInstrumentation()
                                                                                           .getTargetContext(),
                                                                    new SilentInbox());
        final PcmFormat format = new PcmFormat(backend.getSampleRate(), PcmFormat.STEREO);
        final PcmBuffer sound = new PcmBuffer(format, new short[AndroidAudioBackend.BUFFER_FRAMES * 2]);
        final AudioTrack track = get(get(backend, "device", Object.class), "track", AudioTrack.class);
        final long[] latencies = new long[PLAYS];
        final long[] outputs = new long[PLAYS];
        SystemClock.sleep(WARM_MILLIS);
        for (int i = 0; i < PLAYS; i++)
        {
            outputs[i] = measureOutput(track);
            latencies[i] = measure(backend, sound) + outputs[i];
            SystemClock.sleep(PAUSE_MILLIS);
        }
        final boolean fast = track.getPerformanceMode() == AudioTrack.PERFORMANCE_MODE_LOW_LATENCY;
        final int held = track.getBufferSizeInFrames();
        backend.close();
        Arrays.sort(latencies);
        Arrays.sort(outputs);

        final long median = latencies[PLAYS / 2];
        final String report = "Android audio latency, request to speaker: median "
                              + median / NANOS
                              + " ms, from "
                              + latencies[0] / NANOS
                              + " to "
                              + latencies[PLAYS - 1] / NANOS
                              + " ms, at "
                              + backend.getSampleRate()
                              + " Hz, the output "
                              + outputs[PLAYS / 2] / NANOS
                              + " ms of it, low latency "
                              + fast
                              + ", track "
                              + held
                              + " frames";
        Log.i(TAG, report);
        assertTrue(report, median / NANOS <= TARGET_MILLIS);
    }

    /**
     * Inbox of the measure: the ends of the voices are dropped, nothing listens to them.
     */
    private static final class SilentInbox implements Inbox
    {
        /**
         * Creates the inbox.
         */
        SilentInbox()
        {
            super();
        }

        @Override
        public boolean post(InboxEvent event)
        {
            return true;
        }

        @Override
        public void deliverAll()
        {
            // Nothing is kept: the measure reads the positions only.
        }

        @Override
        public long getDroppedCount()
        {
            return 0L;
        }
    }
}
