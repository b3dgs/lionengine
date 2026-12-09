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
package com.b3dgs.lionengine.showcase.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.Test;
import org.junit.runner.RunWith;

import android.os.Debug;
import android.os.SystemClock;
import android.util.Log;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.FrameTimes;
import com.b3dgs.lionengine.showcase.Showcase;
import com.b3dgs.lionengine.showcase.ShowcaseGame;

/**
 * Device tests of the showcase games on Android (ADR-0145): each activity starts its game on the GL thread, shows its
 * menu, plays its game scene and finishes, releasing the game, Bog and Bone by taps too (ADR-0290); and, on the
 * reference device only, the frame-time and allocation measurement of REQ-PERF-002 during a game (ADR-0117).
 *
 * <p>
 * The test thread reaches the game through events posted to the inbox of its loop, delivered on the GL thread: it
 * reads the frame count and the active scene there, and switches scenes there. The measurement runs only when the
 * instrumentation argument {@value #ARGUMENT} is {@code true}, which no CI build passes:
 * {@code ./gradlew :showcase:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.benchmark=true} on
 * the reference device of ADR-0117; otherwise it is skipped. It lets each game play its game scene for
 * {@value #WARMUP} frames, then measures for {@value #MEASURE_MILLIS} ms, the test thread sleeping: the time of each
 * frame from its first update step to the end of its render ({@link FrameTimes}, the buffer swap excluded), and the
 * bytes the whole process allocated meanwhile ({@link Debug#getGlobalAllocSize()}, every thread counted: the loop, the
 * mixing thread and the system), per frame.
 * The report is in the log (tag {@value #TAG}) and in the message of the assertion, the 99th percentile being asserted
 * within the frame budget of 16.6 ms (REQ-PERF-002); the owner records it in {@code docs/testing.md}.
 * </p>
 */
@RunWith(AndroidJUnit4.class)
public final class ShowcaseActivityTest
{
    /** Instrumentation argument running the measurement. */
    private static final String ARGUMENT = "benchmark";
    /** Log tag of the report. */
    private static final String TAG = "lionengine";
    /** Frames run in the menu and in the game scene of the smoke test. */
    private static final int SMOKE_FRAMES = 30;
    /** The option {@code PLAY} of Bog and Bone, in pixels of its logical frame. */
    private static final double BOG_PLAY_X = 200.0;
    /** The option {@code PLAY} of Bog and Bone, in pixels of its logical frame. */
    private static final double BOG_PLAY_Y = 111.5;
    /** The middle of the world of Bog and Bone, in pixels of its logical frame. */
    private static final double BOG_WORLD_X = 384.0;
    /** The middle of the world of Bog and Bone, in pixels of its logical frame. */
    private static final double BOG_WORLD_Y = 186.0;
    /** Frames of the game scene before the measurement. */
    private static final int WARMUP = 600;
    /** Duration of the measurement, in milliseconds: about 1,800 frames at 60 frames per second. */
    private static final long MEASURE_MILLIS = 30_000L;
    /** Frame budget, in nanoseconds (REQ-PERF-002). */
    private static final long BUDGET = 16_600_000L;
    /** Longest wait of a step of the test, in milliseconds. */
    private static final long TIMEOUT_MILLIS = 60_000L;
    /** Pause between two reads of the game, in milliseconds. */
    private static final long POLL_MILLIS = 50L;
    /** Nanoseconds per millisecond. */
    private static final double NANOS = 1_000_000.0;
    /** Percent. */
    private static final int PERCENT = 100;

    /**
     * Creates the test.
     */
    public ShowcaseActivityTest()
    {
        super();
    }

    /**
     * Runs a task on the runtime thread of a game and waits for it.
     *
     * @param game The game.
     * @param task The task, run on the GL thread at the next iteration.
     * @throws InterruptedException If interrupted.
     */
    private static void onRuntime(Showcase game, Runnable task) throws InterruptedException
    {
        final CountDownLatch done = new CountDownLatch(1);
        assertTrue(game.getInbox().post(() ->
        {
            task.run();
            done.countDown();
        }));
        assertTrue("The loop runs", done.await(TIMEOUT_MILLIS, TimeUnit.MILLISECONDS));
    }

    /**
     * Returns the number of frames the game measured.
     *
     * @param game The game.
     * @return The frame count, read on the runtime thread.
     * @throws InterruptedException If interrupted.
     */
    private static long frames(Showcase game) throws InterruptedException
    {
        final long[] count = new long[1];
        onRuntime(game, () -> count[0] = game.getFrameTimes().getCount());
        return count[0];
    }

    /**
     * Waits until the game ran more frames.
     *
     * @param game The game.
     * @param more The frames to wait for.
     * @throws InterruptedException If interrupted.
     */
    private static void waitFrames(Showcase game, int more) throws InterruptedException
    {
        final long target = frames(game) + more;
        final long end = SystemClock.uptimeMillis() + TIMEOUT_MILLIS;
        while (frames(game) < target)
        {
            assertTrue("Frames are drawn", SystemClock.uptimeMillis() < end);
            SystemClock.sleep(POLL_MILLIS);
        }
    }

    /**
     * Returns the active scene of the game.
     *
     * @param game The game.
     * @return The scene, read on the runtime thread.
     * @throws InterruptedException If interrupted.
     */
    private static Scene active(ShowcaseGame game) throws InterruptedException
    {
        final AtomicReference<Scene> scene = new AtomicReference<>();
        onRuntime(game, () -> scene.set(game.getScenes().getActive()));
        return scene.get();
    }

    /**
     * Launches the activity of a game and returns its game.
     *
     * @param scenario The scenario of the activity.
     * @return The game, created in {@code onCreate}.
     */
    private static ShowcaseGame game(ActivityScenario<? extends ShowcaseActivity> scenario)
    {
        final AtomicReference<Showcase> game = new AtomicReference<>();
        scenario.onActivity(activity -> game.set(activity.getGame()));
        assertNotNull(game.get());
        return (ShowcaseGame) game.get();
    }

    /**
     * Shows the menu of a game, plays its game scene, then goes back to the menu; the activity then finishes.
     *
     * @param type The activity of the game.
     * @throws InterruptedException If interrupted.
     */
    private static void smoke(Class<? extends ShowcaseActivity> type) throws InterruptedException
    {
        try (ActivityScenario<? extends ShowcaseActivity> scenario = ActivityScenario.launch(type))
        {
            final ShowcaseGame game = game(scenario);
            waitFrames(game, SMOKE_FRAMES);
            final Scene menu = active(game);
            assertNotNull(menu);

            onRuntime(game, game::showMatch);
            waitFrames(game, SMOKE_FRAMES);
            final Scene match = active(game);
            assertNotNull(match);
            assertNotSame(menu, match);

            onRuntime(game, game::showMenu);
            waitFrames(game, 2);
            assertEquals(menu, active(game));
        }
    }

    /**
     * Neon Rally starts, plays a match and finishes.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    public void testNeonRally() throws InterruptedException
    {
        smoke(NeonRallyAndroid.class);
    }

    /**
     * Pearl Puff starts, plays a game and finishes.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    public void testPearlPuff() throws InterruptedException
    {
        smoke(PearlPuffAndroid.class);
    }

    /**
     * Fox Hop starts, plays a game and finishes.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    public void testFoxHop() throws InterruptedException
    {
        smoke(FoxHopAndroid.class);
    }

    /**
     * Star Moth starts, plays a flight and finishes.
     * @throws InterruptedException If interrupted.
     */
    @Test
    public void testStarMoth() throws InterruptedException
    {
        smoke(StarMothAndroid.class);
    }

    /**
     * Grim Hollow starts, plays a hunt and finishes.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    public void testGrimHollow() throws InterruptedException
    {
        smoke(GrimHollowAndroid.class);
    }

    /**
     * Bog and Bone starts, plays a match against the computer and finishes (ADR-0290).
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    public void testBogAndBone() throws InterruptedException
    {
        smoke(BogAndBoneAndroid.class);
    }

    /**
     * Bog and Bone played by taps (ADR-0290): a tap on {@code PLAY} starts a match against the computer, a tap and a
     * held finger on the world play on, and the game goes back to its menu and finishes. The finger is set in the input
     * state of the game on the GL thread, in pixels of the logical frame, as the touch adapter of the platform sets it.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    public void testBogAndBoneByTaps() throws InterruptedException
    {
        try (ActivityScenario<BogAndBoneAndroid> scenario = ActivityScenario.launch(BogAndBoneAndroid.class))
        {
            final ShowcaseGame game = game(scenario);
            waitFrames(game, SMOKE_FRAMES);
            final Scene menu = active(game);
            assertNotNull(menu);

            touch(game, BOG_PLAY_X, BOG_PLAY_Y, SMOKE_FRAMES / 10);
            waitFrames(game, SMOKE_FRAMES);
            final Scene match = active(game);
            assertNotNull(match);
            assertNotSame(menu, match);

            touch(game, BOG_WORLD_X, BOG_WORLD_Y, 2);
            touch(game, BOG_WORLD_X, BOG_WORLD_Y, SMOKE_FRAMES);
            assertEquals(match, active(game));

            onRuntime(game, game::showMenu);
            waitFrames(game, 2);
            assertEquals(menu, active(game));
        }
    }

    /**
     * Touches the frame with the first finger, holds it, then lifts it.
     *
     * @param game The game.
     * @param x The horizontal position, in pixels of the logical frame.
     * @param y The vertical position, in pixels of the logical frame.
     * @param held The frames the finger is held.
     * @throws InterruptedException If interrupted.
     */
    private static void touch(Showcase game, double x, double y, int held) throws InterruptedException
    {
        onRuntime(game, () ->
        {
            game.getInput().setPointer(0, x, y, true);
            game.getInput().press(PointerButton.LEFT);
        });
        waitFrames(game, held);
        onRuntime(game, () ->
        {
            game.getInput().setPointer(0, x, y, false);
            game.getInput().release(PointerButton.LEFT);
        });
        waitFrames(game, 2);
    }

    /**
     * Measures the frames of each game during its game scene, on the reference device (REQ-PERF-002, ADR-0117).
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    public void testFrameBenchmark() throws InterruptedException
    {
        assumeTrue(Boolean.parseBoolean(InstrumentationRegistry.getArguments().getString(ARGUMENT)));
        final StringBuilder report = new StringBuilder(512);
        report.append("Showcase frames (REQ-PERF-002): ")
              .append(android.os.Build.MODEL)
              .append(", API ")
              .append(android.os.Build.VERSION.SDK_INT)
              .append(", ")
              .append(WARMUP)
              .append(" warm-up frames, ")
              .append(MEASURE_MILLIS / 1000L)
              .append(" s of the game scene measured\n| Game | Median (ms) | p90 (ms) | p99 (ms) | Max (ms) |")
              .append(" Bytes per frame |\n|---|---|---|---|---|---|\n");
        long worst = 0L;
        worst = Math.max(worst, measure(NeonRallyAndroid.class, "Neon Rally", report));
        worst = Math.max(worst, measure(PearlPuffAndroid.class, "Pearl Puff", report));
        worst = Math.max(worst, measure(FoxHopAndroid.class, "Fox Hop", report));
        worst = Math.max(worst, measure(StarMothAndroid.class, "Star Moth", report));
        worst = Math.max(worst, measure(GrimHollowAndroid.class, "Grim Hollow", report));
        worst = Math.max(worst, measure(BogAndBoneAndroid.class, "Bog and Bone", report));
        Log.i(TAG, report.toString());
        assertTrue(report.toString(), worst <= BUDGET);
    }

    /**
     * Measures the frames of one game during its game scene and appends its row to the report.
     *
     * @param type The activity of the game.
     * @param name The name of the game.
     * @param report The report.
     * @return The 99th percentile of the frame time, in nanoseconds.
     * @throws InterruptedException If interrupted.
     */
    @SuppressWarnings("deprecation")
    private static long measure(Class<? extends ShowcaseActivity> type, String name, StringBuilder report)
            throws InterruptedException
    {
        try (ActivityScenario<? extends ShowcaseActivity> scenario = ActivityScenario.launch(type))
        {
            final ShowcaseGame game = game(scenario);
            waitFrames(game, SMOKE_FRAMES);
            onRuntime(game, game::showMatch);
            waitFrames(game, WARMUP);
            final long before = frames(game);
            Debug.resetAllCounts();
            Debug.startAllocCounting();
            SystemClock.sleep(MEASURE_MILLIS);
            Debug.stopAllocCounting();
            final long bytes = Debug.getGlobalAllocSize();
            final long elapsed = frames(game) - before;
            assertTrue("Frames are drawn", elapsed > 0L);
            final long[] durations = new long[FrameTimes.DEFAULT_CAPACITY];
            final int[] copied = new int[1];
            onRuntime(game, () -> copied[0] = game.getFrameTimes().copyLast(durations));
            final long[] sorted = Arrays.copyOfRange(durations, (int) Math.max(0L, copied[0] - elapsed), copied[0]);
            Arrays.sort(sorted);
            final long p99 = percentile(sorted, 99);
            report.append("| ")
                  .append(name)
                  .append(" | ")
                  .append(millis(percentile(sorted, 50)))
                  .append(" | ")
                  .append(millis(percentile(sorted, 90)))
                  .append(" | ")
                  .append(millis(p99))
                  .append(" | ")
                  .append(millis(sorted[sorted.length - 1]))
                  .append(" | ")
                  .append(bytes / Math.max(1L, elapsed))
                  .append(" |\n");
            return p99;
        }
    }

    /**
     * Returns a percentile of sorted durations, by the nearest rank.
     *
     * @param sorted The durations, sorted, at least one.
     * @param percent The percentile.
     * @return The duration.
     */
    private static long percentile(long[] sorted, int percent)
    {
        final int rank = (int) Math.ceil(percent / (double) PERCENT * sorted.length);
        return sorted[Math.max(0, Math.min(sorted.length - 1, rank - 1))];
    }

    /**
     * Formats a duration in milliseconds.
     *
     * @param nanos The duration, in nanoseconds.
     * @return The text, two decimals.
     */
    private static String millis(long nanos)
    {
        return String.format(Locale.ROOT, "%.2f", nanos / NANOS);
    }
}
