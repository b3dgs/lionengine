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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;
import static org.junit.Assume.assumeTrue;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import org.junit.Test;
import org.junit.runner.RunWith;

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.PackageManager.NameNotFoundException;
import android.os.Debug;
import android.os.SystemClock;
import android.util.Log;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.FrameTimes;
import com.b3dgs.lionengine.showcase.Showcase;
import com.b3dgs.lionengine.showcase.ShowcaseGame;
import com.b3dgs.lionengine.showcase.ShowcaseMenu;
import com.b3dgs.lionengine.showcase.demos.app.DemoEntry;
import com.b3dgs.lionengine.showcase.meadow.app.DevelopmentBuild;
import com.b3dgs.lionengine.showcase.meadow.app.Game;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;

/**
 * Device tests of the showcase games on Android (ADR-0145): each activity starts its game on the GL thread, shows its
 * menu, plays its game scene and finishes, releasing the game, Bog and Bone by taps too (ADR-0290), Crimson Fell by
 * taps and the back key (ADR-0504), Windfall Ridge by a finger pulled back and
 * its pause button; and, on the reference device only, the frame-time and allocation measurement of REQ-PERF-002 during
 * a game (ADR-0117).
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
 *
 * <p>
 * The in-game editor of Fox Hop (in-game-editor.md, "Fox Hop"; REQ-EDIT-004, REQ-EDIT-005) is tested by the two tests
 * {@link #testFoxHopEditor()} and {@link #testFoxHopWithoutEditor()}: the application is built with the Gradle property
 * {@code showcase.develop=true} for the first, without it for the second, and the one that does not match the build
 * is skipped. The Android verification job runs the whole class without the property, then
 * {@code -Pshowcase.develop=true} with the instrumentation argument {@code class} naming the first test only
 * ({@code docs/android-compatibility.md}).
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
    private static final double BOG_PLAY_Y = 187.5;
    /** The middle of the world of Bog and Bone, in pixels of its logical frame. */
    private static final double BOG_WORLD_X = 384.0;
    /** The middle of the world of Bog and Bone, in pixels of its logical frame. */
    private static final double BOG_WORLD_Y = 186.0;
    /** The key of the text of the option {@code PLAY} of a menu. */
    private static final String PLAY = "option.play";
    /** The middle of the button that attacks of Crimson Fell, in pixels of its logical frame. */
    private static final double FELL_ATTACK_X = 596.0;
    /** The middle of the button that attacks of Crimson Fell, in pixels of its logical frame. */
    private static final double FELL_ATTACK_Y = 316.0;
    /** Where the finger of Windfall Ridge lands on the field, in pixels of its logical frame. */
    private static final double RIDGE_FIELD_X = 320.0;
    /** Where the finger of Windfall Ridge lands on the field, in pixels of its logical frame. */
    private static final double RIDGE_FIELD_Y = 150.0;
    /** How far to the left the finger of Windfall Ridge is pulled, in pixels of its logical frame. */
    private static final double RIDGE_PULL_X = 30.0;
    /** How far down the finger of Windfall Ridge is pulled, in pixels of its logical frame. */
    private static final double RIDGE_PULL_Y = 70.0;
    /** The middle of the pause button of Windfall Ridge, in pixels of its logical frame. */
    private static final double RIDGE_PAUSE_X = 612.0;
    /** The middle of the pause button of Windfall Ridge, in pixels of its logical frame. */
    private static final double RIDGE_PAUSE_Y = 44.0;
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
    /** Frames of the play scene of Fox Hop before the editor is used. */
    private static final int PLAY_FRAMES = 60;
    /** The middle of the button of the next technical demo, in pixels of the frame. */
    private static final double NEXT_X = 540.0;
    /** The middle of the button of the next technical demo, in pixels of the frame. */
    private static final double NEXT_Y = 13.0;
    /** Frames each technical demo runs. */
    private static final int DEMO_FRAMES = 8;
    /** The first finger of the gesture of the editor, in pixels of the frame: clear of the virtual buttons. */
    private static final double FINGER_X = 260.0;
    /** The second finger of the gesture of the editor, in pixels of the frame. */
    private static final double SECOND_FINGER_X = 300.0;
    /** The height of both fingers, in pixels of the frame. */
    private static final double FINGER_Y = 150.0;
    /** Frames the two fingers are held before the interface is looked for: more than the second of the gesture. */
    private static final int GESTURE_FRAMES = 90;
    /** The page of the dust of a run: its file. */
    private static final ResourceKey DUST = new ResourceKey("particles/dust.json");
    /** Top of the page of an inspector, in pixels of the frame: under the controls bar and its status line. */
    private static final double PAGE_TOP = 2.0 * (LiveEditor.TOUCH_ROW + LiveEditor.SPACING);
    /** Distance between two rows of a touch page, in pixels of the frame. */
    private static final double PITCH = LiveEditor.TOUCH_ROW + LiveEditor.SPACING;
    /** The middle of the button of the next rows of the dust page, in pixels: after the header and six rows. */
    private static final double MORE_X = LiveEditor.PANEL_WIDTH / 2.0;
    /** The middle of the button of the next rows of the dust page, in pixels of the frame. */
    private static final double MORE_Y = PAGE_TOP + 7.0 * PITCH + LiveEditor.TOUCH_ROW / 2.0;
    /** The middle of the {@code +} part of the stepper of the drag, in pixels of the frame. */
    private static final double DRAG_X = LiveEditor.PANEL_WIDTH - LiveEditor.TOUCH_ROW / 2.0;
    /** The middle of the row of the drag in the second page, in pixels: after its back button and gravity.1. */
    private static final double DRAG_Y = PAGE_TOP + 2.0 * PITCH + LiveEditor.TOUCH_ROW / 2.0;
    /** Step of the stepper of the drag. */
    private static final double DRAG_STEP = 0.1;
    /** Tolerance on a drag. */
    private static final double EPSILON = 1.0e-9;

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
    static void onRuntime(Showcase game, Runnable task) throws InterruptedException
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
     * Reads a value on the runtime thread of a game.
     *
     * @param <T> The type of the value.
     * @param game The game.
     * @param read The reading, run on the GL thread at the next iteration.
     * @return The value read.
     * @throws InterruptedException If interrupted.
     */
    static <T> T read(Showcase game, Supplier<T> read) throws InterruptedException
    {
        final AtomicReference<T> value = new AtomicReference<>();
        onRuntime(game, () -> value.set(read.get()));
        return value.get();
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
    static void waitFrames(Showcase game, int more) throws InterruptedException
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
    static ShowcaseGame game(ActivityScenario<? extends ShowcaseActivity> scenario)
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
     * Reads the meta-data of the manifest that makes the application a development build.
     *
     * @return The value of the meta-data, {@code null} if the manifest has none.
     */
    @SuppressWarnings("deprecation")
    private static Object developmentMetaData()
    {
        final android.content.Context target = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Object value = null;
        try
        {
            final ApplicationInfo info = target.getPackageManager()
                                               .getApplicationInfo(target.getPackageName(),
                                                                   PackageManager.GET_META_DATA);
            if (info.metaData != null)
            {
                value = info.metaData.get(DevelopmentBuild.META_DATA);
            }
        }
        catch (final NameNotFoundException exception)
        {
            throw new AssertionError("The application is installed", exception);
        }
        return value;
    }

    /**
     * Starts the play scene of Fox Hop, with the editor of its development build or without.
     *
     * @param scenario The scenario of the activity.
     * @return The game, in its play scene.
     * @throws InterruptedException If interrupted.
     */
    static Game play(ActivityScenario<FoxHopAndroid> scenario) throws InterruptedException
    {
        final Game game = (Game) game(scenario);
        waitFrames(game, SMOKE_FRAMES);
        onRuntime(game, game::showMatch);
        waitFrames(game, PLAY_FRAMES);
        return game;
    }

    /**
     * Tells whether the interface of the in-game editor of Fox Hop is open.
     *
     * @param game The game.
     * @return {@code true} if the game holds an editor with its interface open.
     * @throws InterruptedException If interrupted.
     */
    private static boolean isEditorOpen(Game game) throws InterruptedException
    {
        return read(game, () ->
        {
            final LiveEditor editor = DevelopmentBuild.getEditor(game);
            return editor != null && editor.isInterfaceOpen();
        });
    }

    /**
     * Holds two fingers on the frame, as the touch adapter of the platform sets them, until the interface of the editor
     * opens, then lifts them.
     *
     * @param game The game.
     * @param x The horizontal position of the first finger, in pixels of the logical frame.
     * @param y The vertical position of both fingers, in pixels of the logical frame.
     * @param frames The frames the fingers are held.
     * @throws InterruptedException If interrupted.
     */
    private static void holdTwoFingers(Game game, double x, double y, int frames) throws InterruptedException
    {
        onRuntime(game, () ->
        {
            game.getInput().setPointer(0, x, y, true);
            game.getInput().setPointer(1, SECOND_FINGER_X, y, true);
            game.getInput().press(PointerButton.LEFT);
        });
        waitFrames(game, frames);
        onRuntime(game, () ->
        {
            game.getInput().setPointer(0, x, y, false);
            game.getInput().setPointer(1, SECOND_FINGER_X, y, false);
            game.getInput().release(PointerButton.LEFT);
        });
        waitFrames(game, 2);
    }

    /**
     * Presses and releases the back key of the device.
     *
     * @param game The game.
     * @throws InterruptedException If interrupted.
     */
    private static void back(Showcase game) throws InterruptedException
    {
        onRuntime(game, () -> game.getInput().press(Key.BACK));
        waitFrames(game, 2);
        onRuntime(game, () -> game.getInput().release(Key.BACK));
        waitFrames(game, 2);
    }

    /**
     * The in-game editor of Fox Hop on a device, in an application built with {@code showcase.develop=true} (ADR-0335
     * decision 3): two fingers held for a second open the interface over the play scene and pause the world, a tap on
     * the dust at the feet of the fox selects it, a tap on the {@code +} part of the stepper of its drag, in a row of
     * 32 pixels, raises the drag of the definition of its emitter by one step, and the back key closes the interface
     * with the journal holding the change. Skipped in an application built without the property.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    public void testFoxHopEditor() throws InterruptedException
    {
        assumeTrue("Built with -Pshowcase.develop=true", DevelopmentBuild.isDevelopment(developmentMetaData()));
        try (ActivityScenario<FoxHopAndroid> scenario = ActivityScenario.launch(FoxHopAndroid.class))
        {
            final Game game = play(scenario);
            assertNotNull(read(game, () -> DevelopmentBuild.getEditor(game)));
            assertFalse(isEditorOpen(game));

            final long end = SystemClock.uptimeMillis() + TIMEOUT_MILLIS;
            while (!isEditorOpen(game))
            {
                assertTrue("The two fingers open the editor", SystemClock.uptimeMillis() < end);
                holdTwoFingers(game, FINGER_X, FINGER_Y, GESTURE_FRAMES);
            }
            assertTrue(read(game, () -> DevelopmentBuild.getEditor(game).isPaused()));

            final double[] pixel = new double[2];
            waitFrames(game, 2);
            assertTrue(read(game, () -> DevelopmentBuild.locate(game, DUST, pixel)));
            touch(game, pixel[0], pixel[1], 2);
            assertEquals(DUST, read(game, () -> DevelopmentBuild.getEditor(game).getShownFile()));

            final double drag = read(game, () -> DevelopmentBuild.getDefinition(game, DUST).getDrag());
            touch(game, MORE_X, MORE_Y, 2);
            touch(game, DRAG_X, DRAG_Y, 2);
            waitFrames(game, 2);
            final double changed = read(game, () -> DevelopmentBuild.getDefinition(game, DUST).getDrag());
            // The part held steps again at the repeat delay: a slow device holds it longer than two of its frames.
            final long steps = Math.round((changed - drag) / DRAG_STEP);
            assertTrue("One step at least: " + changed, steps > 0L);
            assertEquals(drag + steps * DRAG_STEP, changed, EPSILON);
            assertTrue(read(game, () -> DevelopmentBuild.getEditor(game).getJournalSize()) > 0);

            back(game);
            assertFalse(isEditorOpen(game));
            assertNotNull(read(game, () -> DevelopmentBuild.getEditor(game)));
            assertEquals(changed, read(game, () -> DevelopmentBuild.getDefinition(game, DUST).getDrag()), EPSILON);
            onRuntime(game, game::showMenu);
            waitFrames(game, 2);
        }
    }

    /**
     * Fox Hop in an application built without the property {@code showcase.develop} (ADR-0335 decision 3,
     * REQ-EDIT-005): the manifest holds the meta-data as {@code false}, the game holds no editor and two fingers held
     * for twice the second of the gesture open nothing. Skipped in an application built with the property.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    public void testFoxHopWithoutEditor() throws InterruptedException
    {
        final Object value = developmentMetaData();
        assumeFalse("Built without -Pshowcase.develop=true", DevelopmentBuild.isDevelopment(value));
        assertNotNull("The manifest holds the meta-data", value);
        try (ActivityScenario<FoxHopAndroid> scenario = ActivityScenario.launch(FoxHopAndroid.class))
        {
            final Game game = play(scenario);
            holdTwoFingers(game, FINGER_X, FINGER_Y, 2 * GESTURE_FRAMES);

            assertNull(read(game, () -> DevelopmentBuild.getEditor(game)));
            assertFalse(isEditorOpen(game));
            onRuntime(game, game::showMenu);
            waitFrames(game, 2);
        }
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
     * Copper Coast starts, plays a race and finishes (ADR-0455).
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    public void testCopperCoast() throws InterruptedException
    {
        smoke(CopperCoastAndroid.class);
    }

    /**
     * Taps the option {@code PLAY} of the menu shown, in the middle of its row, wherever the menu puts it.
     *
     * @param game The game, its menu active.
     * @throws InterruptedException If interrupted.
     */
    private static void tapPlay(ShowcaseGame game) throws InterruptedException
    {
        final double[] point = read(game, () ->
        {
            final ShowcaseMenu<?> menu = (ShowcaseMenu<?>) game.getScenes().getActive();
            final String play = game.getStrings().get(PLAY);
            int row = 0;
            while (!play.equals(menu.getLabel(row)))
            {
                row++;
            }
            final int[] frame = menu.getFrame();
            final int[] bounds = menu.getBounds(row);
            return new double[]
            {
                (frame[0] + frame[2]) / 2.0, (bounds[0] + bounds[1]) / 2.0
            };
        });
        touch(game, point[0], point[1], SMOKE_FRAMES / 10);
    }

    /**
     * Crimson Fell starts, plays a match by touch and finishes (ADR-0504): a tap on {@code PLAY} starts a match against
     * the computer, a finger held on the button that attacks plays on, and the back key pauses the match, then leaves
     * it for the menu.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    public void testCrimsonFell() throws InterruptedException
    {
        try (ActivityScenario<CrimsonFellAndroid> scenario = ActivityScenario.launch(CrimsonFellAndroid.class))
        {
            final ShowcaseGame game = game(scenario);
            waitFrames(game, SMOKE_FRAMES);
            final Scene menu = active(game);
            assertNotNull(menu);

            tapPlay(game);
            waitFrames(game, SMOKE_FRAMES);
            final Scene match = active(game);
            assertNotNull(match);
            assertNotSame(menu, match);

            touch(game, FELL_ATTACK_X, FELL_ATTACK_Y, SMOKE_FRAMES);
            assertEquals(match, active(game));

            back(game);
            assertEquals(match, active(game));
            back(game);
            assertEquals(menu, active(game));
        }
    }

    /**
     * Windfall Ridge starts, plays a turn by touch and finishes: a tap on {@code PLAY} starts a match against the
     * computer, a finger pulled back on the field and lifted fires a shot, the turn passes to the other crew, the pause
     * button pauses and resumes the match, and the back key leaves it for the menu.
     *
     * @throws Exception If interrupted, or if the play scene cannot be read.
     */
    @Test
    public void testWindfallRidge() throws Exception
    {
        try (ActivityScenario<WindfallRidgeAndroid> scenario = ActivityScenario.launch(WindfallRidgeAndroid.class))
        {
            final ShowcaseGame game = game(scenario);
            waitFrames(game, SMOKE_FRAMES);
            final Scene menu = active(game);
            assertNotNull(menu);

            tapPlay(game);
            waitFrames(game, SMOKE_FRAMES);
            final Scene play = active(game);
            assertNotNull(play);
            assertNotSame(menu, play);

            final Method getMatch = accessible(play, "getMatch");
            final Method isPaused = accessible(play, "isPaused");
            final Match match = (Match) getMatch.invoke(play);
            await(game, "The turn starts", () -> match.getPhase() == Phase.AIM);
            final int crew = read(game, () -> Integer.valueOf(match.getCrew())).intValue();

            pull(game);
            await(game, "A shot flies", () -> match.getPhase() == Phase.FLIGHT);
            await(game, "The turn passes", () -> match.getCrew() != crew);

            touch(game, RIDGE_PAUSE_X, RIDGE_PAUSE_Y, 2);
            assertTrue(read(game, () -> Boolean.valueOf(isTrue(isPaused, play))).booleanValue());
            touch(game, RIDGE_PAUSE_X, RIDGE_PAUSE_Y, 2);
            assertFalse(read(game, () -> Boolean.valueOf(isTrue(isPaused, play))).booleanValue());

            back(game);
            assertEquals(play, active(game));
            back(game);
            assertEquals(menu, active(game));
        }
    }

    /**
     * The technical demos start on their menu, a finger opens one, then each of them by the button of the next one, and
     * the back key goes back to the menu, then ends it. Every demo runs: one calls what the level of the device may lack.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    public void testTechDemos() throws InterruptedException
    {
        try (ActivityScenario<TechDemosAndroid> scenario = ActivityScenario.launch(TechDemosAndroid.class))
        {
            final AtomicReference<Showcase> demo = new AtomicReference<>();
            final AtomicReference<ShowcaseActivity> shown = new AtomicReference<>();
            scenario.onActivity(activity ->
            {
                shown.set(activity);
                demo.set(activity.getGame());
            });
            final Showcase game = demo.get();
            waitFrames(game, SMOKE_FRAMES);
            touch(game, FINGER_X, FINGER_Y, SMOKE_FRAMES);
            waitFrames(game, SMOKE_FRAMES);
            for (int i = 0; i < DemoEntry.values().length; i++)
            {
                touch(game, NEXT_X, NEXT_Y, 2);
                waitFrames(game, DEMO_FRAMES);
            }

            assertTrue(game.getInbox().post(() -> game.getInput().press(Key.BACK)));
            waitFrames(game, 2);
            assertTrue(game.getInbox().post(() -> game.getInput().release(Key.BACK)));
            waitFrames(game, SMOKE_FRAMES);
            assertFalse("The menu is shown", shown.get().isFinishing());
            assertTrue(game.getInbox().post(() -> game.getInput().press(Key.BACK)));
            final long end = SystemClock.uptimeMillis() + TIMEOUT_MILLIS;
            while (!shown.get().isFinishing())
            {
                assertTrue("The activity ends", SystemClock.uptimeMillis() < end);
                SystemClock.sleep(POLL_MILLIS);
            }
        }
    }

    /**
     * Returns a method of a scene that the test package cannot call.
     *
     * @param scene The scene.
     * @param name The name of the method, without parameter.
     * @return The method, made accessible.
     * @throws NoSuchMethodException If the scene has no such method.
     */
    private static Method accessible(Scene scene, String name) throws NoSuchMethodException
    {
        final Method method = scene.getClass().getDeclaredMethod(name);
        method.setAccessible(true);
        return method;
    }

    /**
     * Calls a method of a scene that tells something.
     *
     * @param method The method.
     * @param scene The scene.
     * @return What it tells.
     */
    private static boolean isTrue(Method method, Scene scene)
    {
        try
        {
            return ((Boolean) method.invoke(scene)).booleanValue();
        }
        catch (final ReflectiveOperationException exception)
        {
            throw new AssertionError(exception);
        }
    }

    /**
     * Waits until a condition of a game holds, read on the runtime thread.
     *
     * @param game The game.
     * @param message What is waited for.
     * @param condition The condition.
     * @throws InterruptedException If interrupted.
     */
    private static void await(Showcase game, String message, BooleanSupplier condition) throws InterruptedException
    {
        final long end = SystemClock.uptimeMillis() + TIMEOUT_MILLIS;
        while (!read(game, () -> Boolean.valueOf(condition.getAsBoolean())).booleanValue())
        {
            assertTrue(message, SystemClock.uptimeMillis() < end);
            SystemClock.sleep(POLL_MILLIS);
        }
    }

    /**
     * Puts the first finger on the field of Windfall Ridge, pulls it back down and to the left, then lifts it.
     *
     * @param game The game.
     * @throws InterruptedException If interrupted.
     */
    private static void pull(Showcase game) throws InterruptedException
    {
        onRuntime(game, () ->
        {
            game.getInput().setPointer(0, RIDGE_FIELD_X, RIDGE_FIELD_Y, true);
            game.getInput().press(PointerButton.LEFT);
        });
        waitFrames(game, 4);
        onRuntime(game,
                  () -> game.getInput()
                            .setPointer(0, RIDGE_FIELD_X - RIDGE_PULL_X, RIDGE_FIELD_Y + RIDGE_PULL_Y, true));
        waitFrames(game, 4);
        onRuntime(game, () ->
        {
            game.getInput()
                .setPointer(0, RIDGE_FIELD_X - RIDGE_PULL_X, RIDGE_FIELD_Y + RIDGE_PULL_Y, false);
            game.getInput().release(PointerButton.LEFT);
        });
        waitFrames(game, 2);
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
    static void touch(Showcase game, double x, double y, int held) throws InterruptedException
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
        worst = Math.max(worst, measure(CopperCoastAndroid.class, "Copper Coast", report));
        worst = Math.max(worst, measure(CrimsonFellAndroid.class, "Crimson Fell", report));
        worst = Math.max(worst, measure(WindfallRidgeAndroid.class, "Windfall Ridge", report));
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
