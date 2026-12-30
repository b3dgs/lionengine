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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.Test;
import org.junit.runner.RunWith;

import android.app.Application;
import android.content.res.Configuration;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.ThreadConfinement;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.HardwareKeyboard;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.android.AndroidLogSink;
import com.b3dgs.lionengine.platform.android.AndroidPlatform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.opengl.GlContext;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Runs the Android platform and the OpenGL ES 2.0 renderer on Android API 26 (ADR-0114, ADR-0121, REQ-FE-002,
 * REQ-RT-008, REQ-PLATFORM-002, REQ-IN-005): the loop on the GL thread with the context current there only, the surface
 * size and the effective screen mode, the frame presented upright into the presentation geometry (a 2 by 2 texture
 * scaled to the whole logical frame, each quarter read back from the surface), the loop stopped while the activity is
 * paused and running again once resumed, the focus lost to the activity shown over it told to the focus listener on the
 * GL thread, then gained back, a close request vetoed then accepted with the back key, the activity finished by the
 * platform, and its GL thread ended once the activity is destroyed, so that an object confined to the GL thread is
 * handed to another thread (ADR-0119); the background told to the lifecycle listener on the GL thread before
 * {@code onPause} returns and the foreground after the resume, in order (ADR-0146); the hardware keyboard
 * capability read against the configuration of the activity, then following the configuration changes the application
 * reports, until the activity is destroyed (REQ-PLATFORM-005, ADR-0293). The pixels are those of the JVM checks of the
 * renderer against the AWT renderer.
 */
@RunWith(AndroidJUnit4.class)
public final class AndroidPlatformTest
{
    /** Logical frame width. */
    private static final int WIDTH = 64;
    /** Logical frame height. */
    private static final int HEIGHT = 48;
    /** Colors of the texture: top-left, top-right, bottom-left, bottom-right. */
    private static final int[] COLORS =
    {
        0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFFFFFFFF
    };
    /** Waiting limit in milliseconds. */
    private static final long TIMEOUT = 20_000L;
    /** Polling period in milliseconds. */
    private static final long POLL = 50L;
    /** Tolerance of a color channel read from the surface. */
    private static final int TOLERANCE = 2;

    /**
     * Waits until a condition holds.
     *
     * @param condition The condition.
     * @return {@code true} if it held before the limit.
     */
    private static boolean waitFor(Condition condition)
    {
        final long end = SystemClock.uptimeMillis() + TIMEOUT;
        while (!condition.holds() && SystemClock.uptimeMillis() < end)
        {
            SystemClock.sleep(POLL);
        }
        return condition.holds();
    }

    /**
     * Asserts that a color read from the surface is the expected one.
     *
     * @param expected The expected color.
     * @param actual The color read.
     */
    private static void assertColor(int expected, int actual)
    {
        for (int shift = 0; shift < 24; shift += 8)
        {
            final int difference = Math.abs((expected >> shift & 0xFF) - (actual >> shift & 0xFF));
            assertTrue(Integer.toHexString(actual) + " is not " + Integer.toHexString(expected), difference <= TOLERANCE);
        }
    }

    /**
     * Reports a configuration change of the keyboard to the application on the main thread, as the system does when a
     * keyboard is plugged in or out: the components registered on the application are told.
     *
     * @param application The application.
     * @param base The configuration the change starts from.
     * @param attached {@code true} for a typing keyboard shown, {@code false} for no keys.
     */
    private static void changeKeyboard(Application application, Configuration base, boolean attached)
    {
        final Configuration changed = new Configuration(base);
        if (attached)
        {
            changed.keyboard = Configuration.KEYBOARD_QWERTY;
            changed.hardKeyboardHidden = Configuration.HARDKEYBOARDHIDDEN_NO;
        }
        else
        {
            changed.keyboard = Configuration.KEYBOARD_NOKEYS;
            changed.hardKeyboardHidden = Configuration.HARDKEYBOARDHIDDEN_YES;
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> application.onConfigurationChanged(changed));
    }

    /**
     * Creates the test.
     */
    public AndroidPlatformTest()
    {
        super();
    }

    /**
     * The platform runs the game on its GL thread, presents it upright, pauses with the activity, stops on a close
     * request accepted by the game, and ends its GL thread once the activity is destroyed.
     */
    @Test
    public void testPlatform()
    {
        final Game game = new Game();
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(game::start);
            assertTrue(waitFor(() -> game.frames.get() >= 3));

            assertTrue(game.thread, game.thread.startsWith("GLThread"));
            assertTrue(game.generation > 0);
            assertEquals(0, game.context.getGeneration());
            assertTrue(game.surfaceWidth > 0 && game.surfaceHeight > 0);
            assertEquals(ScreenMode.WINDOWED, game.screenMode);
            for (int i = 0; i < COLORS.length; i++)
            {
                assertColor(COLORS[i], game.quarters[i]);
            }

            scenario.moveToState(Lifecycle.State.STARTED);
            final int paused = game.frames.get();
            SystemClock.sleep(POLL * 10);
            assertEquals(paused, game.frames.get());
            scenario.moveToState(Lifecycle.State.RESUMED);
            assertTrue(waitFor(() -> game.frames.get() > paused + 2));
            assertTrue(waitFor(() -> game.focusLost.get() >= 1));
            assertTrue(game.focusThread, game.focusThread.startsWith("GLThread"));
            // The back key reaches the view only once its window has the focus again
            assertTrue(waitFor(() -> game.focused));

            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
            assertTrue(waitFor(() -> game.closeRequests.get() == 1));
            final int vetoed = game.frames.get();
            assertTrue(waitFor(() -> game.frames.get() > vetoed + 2));
            assertTrue(game.loop.isRunning());

            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
            assertTrue(waitFor(() -> scenario.getState() == Lifecycle.State.DESTROYED));
            assertEquals(2, game.closeRequests.get());
            assertFalse(game.loop.isRunning());
            assertFalse(game.glThread.isAlive());
            game.confinement.check();
        }
    }

    /**
     * The background is told to the lifecycle listener on the GL thread before the {@code onPause} of the activity
     * returns, then the GL thread is parked; the foreground is told once the activity is resumed; each once, in order,
     * and nothing at the launch (ADR-0146, REQ-PLATFORM-002).
     */
    @Test
    public void testLifecycleOrder()
    {
        final Game game = new Game();
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(game::start);
            assertTrue(waitFor(() -> game.frames.get() >= 3));
            assertTrue(game.lifecycle.toString(), game.lifecycle.isEmpty());

            scenario.moveToState(Lifecycle.State.STARTED);
            assertEquals(Collections.singletonList(Boolean.FALSE), game.lifecycle);
            assertSame(game.glThread, game.lifecycleThread);
            final int paused = game.frames.get();
            SystemClock.sleep(POLL * 10);
            assertEquals(paused, game.frames.get());

            scenario.moveToState(Lifecycle.State.RESUMED);
            assertTrue(waitFor(() -> game.lifecycle.size() >= 2));
            assertTrue(waitFor(() -> game.frames.get() > paused + 2));
            final List<Boolean> expected = Arrays.asList(Boolean.FALSE, Boolean.TRUE);
            assertEquals(expected, game.lifecycle);
            assertSame(game.glThread, game.lifecycleThread);
        }
    }

    /**
     * The background is told before the {@code onPause} of the activity returns when the system hid the surface first,
     * so that no frame comes any more.
     */
    @Test
    public void testBackgroundWithoutSurface()
    {
        final Game game = new Game();
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(game::start);
            assertTrue(waitFor(() -> game.frames.get() >= 3));
            scenario.onActivity(activity -> hide(activity.findViewById(android.R.id.content)));
            assertTrue(waitFor(() ->
            {
                final int frames = game.frames.get();
                SystemClock.sleep(POLL * 10);
                return frames == game.frames.get();
            }));

            scenario.moveToState(Lifecycle.State.STARTED);

            assertEquals(Collections.singletonList(Boolean.FALSE), game.lifecycle);
            assertSame(game.glThread, game.lifecycleThread);
        }
    }

    /**
     * Hides the surfaces of a view, which destroys them.
     *
     * @param view The view.
     */
    private static void hide(View view)
    {
        if (view instanceof SurfaceView)
        {
            view.setVisibility(View.GONE);
        }
        else if (view instanceof ViewGroup)
        {
            final ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++)
            {
                hide(group.getChildAt(i));
            }
        }
    }

    /**
     * The arguments and the thread of the creation are checked; the capabilities, the worker pool and the display of a
     * platform not started yet are those of the documentation.
     */
    @Test
    public void testArguments()
    {
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            final DisplayRequest request = Game.request();
            final AndroidLogSink sink = new AndroidLogSink();
            scenario.onActivity(activity ->
            {
                assertThrows(IllegalArgumentException.class, () -> new AndroidPlatform(null, 1, 1, request, sink));
                assertThrows(IllegalArgumentException.class, () -> new AndroidPlatform(activity, 0, 1, request, sink));
                assertThrows(IllegalArgumentException.class, () -> new AndroidPlatform(activity, 1, 1, null, sink));
                assertThrows(IllegalArgumentException.class, () -> new AndroidPlatform(activity, 1, 1, request, null));
                final AndroidPlatform platform = new AndroidPlatform(activity, WIDTH, HEIGHT, request, sink);
                assertNotNull(platform.getCapability(GlContext.class));
                assertEquals(1, platform.getWorkerPool().getWorkerCount());
                assertFalse(platform.getDisplayModes().isEmpty());
                assertTrue(platform.getDisplayModes().contains(platform.getEffectiveResult().effective().displayMode()));
                assertTrue(platform.isSupported(ScreenMode.FULL_WINDOW));
                assertTrue(platform.isSupported(ScreenMode.WINDOWED));
                assertTrue(platform.isSupported(ScreenMode.FULL_SCREEN));
                assertEquals(0, platform.getSurfaceWidth());
                assertFalse(platform.getEffectiveResult().reason(), platform.getEffectiveResult().degraded());
            });
            final AtomicReference<GameActivity> launched = new AtomicReference<>();
            scenario.onActivity(launched::set);
            final GameActivity activity = launched.get();
            assertThrows(IllegalStateException.class, () -> new AndroidPlatform(activity, WIDTH, HEIGHT, request, sink));
        }
    }

    /**
     * The hardware keyboard capability gives the state of the configuration of the activity, whatever the keyboard of
     * the emulator; a configuration change the application reports, a typing keyboard shown then no keys, is read on
     * the GL thread; once the activity is destroyed, the capability no longer follows the changes (REQ-PLATFORM-005,
     * ADR-0293).
     */
    @Test
    public void testHardwareKeyboard()
    {
        final Game game = new Game();
        final AtomicReference<Application> application = new AtomicReference<>();
        final AtomicReference<Configuration> original = new AtomicReference<>();
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(activity ->
            {
                game.start(activity);
                application.set(activity.getApplication());
                final Configuration current = activity.getResources().getConfiguration();
                original.set(new Configuration(current));
                final boolean expected = current.keyboard == Configuration.KEYBOARD_QWERTY
                                         && current.hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO;
                assertNotNull(game.keyboard);
                assertEquals(expected, game.keyboard.isAttached());
            });
            assertTrue(waitFor(() -> game.frames.get() >= 3));
            assertEquals(game.keyboard.isAttached() ? 1 : 0, game.keyboardRead);

            changeKeyboard(application.get(), original.get(), true);
            assertTrue(game.keyboard.isAttached());
            assertTrue(waitFor(() -> game.keyboardRead == 1));

            changeKeyboard(application.get(), original.get(), false);
            assertFalse(game.keyboard.isAttached());
            assertTrue(waitFor(() -> game.keyboardRead == 0));
        }
        finally
        {
            if (application.get() != null)
            {
                InstrumentationRegistry.getInstrumentation()
                                       .runOnMainSync(() -> application.get().onConfigurationChanged(original.get()));
            }
        }
        changeKeyboard(application.get(), original.get(), true);
        assertFalse(game.keyboard.isAttached());
    }

    /**
     * Condition to wait for.
     */
    @FunctionalInterface
    private interface Condition
    {
        /**
         * Tells whether the condition holds.
         *
         * @return {@code true} if it holds.
         */
        boolean holds();
    }

    /**
     * Game of the test: a 2 by 2 texture scaled to the whole logical frame, the surface read back after each frame.
     */
    private static final class Game
    {
        /**
         * Returns the request of the test: windowed, the system bars shown (ADR-0144).
         *
         * @return The request.
         */
        static DisplayRequest request()
        {
            return new DisplayRequest(ScreenMode.WINDOWED, null, null, ScalingPolicy.FIT, Collections.emptyList());
        }

        /** Frames rendered. */
        final AtomicInteger frames = new AtomicInteger();
        /** Close requests received. */
        final AtomicInteger closeRequests = new AtomicInteger();
        /** Focus losses told to the focus listener. */
        final AtomicInteger focusLost = new AtomicInteger();
        /** Last focus told to the focus listener, written before {@link #focusLost} is counted. */
        volatile boolean focused;
        /** Changes told to the lifecycle listener, {@code false} for the background, in order. */
        final List<Boolean> lifecycle = new CopyOnWriteArrayList<>();
        /** Object confined to the GL thread by the render callback, like a cache of the game. */
        final ThreadConfinement confinement = new ThreadConfinement("Game");
        /** Colors read at the center of each quarter of the presented frame. */
        final int[] quarters = new int[COLORS.length];
        /** Surface captured through the renderer, reallocated when the surface size changes. */
        private int[] surface = new int[0];
        /** Commands of the frame. */
        private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 4);
        /** Platform. */
        AndroidPlatform platform;
        /** GL context of the platform. */
        GlContext context;
        /** Loop of the game. */
        GameLoop loop;
        /** Renderer. */
        private GlRenderBackend backend;
        /** Texture of the frame. */
        private int texture;
        /** Name of the thread of the render callback. */
        volatile String thread;
        /** Thread of the render callback. */
        volatile Thread glThread;
        /** Generation of the context seen by the render callback. */
        volatile int generation;
        /** Surface width seen by the render callback. */
        volatile int surfaceWidth;
        /** Surface height seen by the render callback. */
        volatile int surfaceHeight;
        /** Effective screen mode seen by the render callback. */
        volatile ScreenMode screenMode;
        /** Name of the thread of the last focus change. */
        volatile String focusThread;
        /** Thread of the last lifecycle change. */
        volatile Thread lifecycleThread;
        /** Hardware keyboard capability of the platform. */
        HardwareKeyboard keyboard;
        /** State of the keyboard read by the render callback: {@code -1} until read, then {@code 1} if attached. */
        volatile int keyboardRead = -1;

        /**
         * Creates the game.
         */
        Game()
        {
            super();
        }

        /**
         * Creates the platform on an activity and starts the loop, on the main thread.
         *
         * @param activity The activity.
         */
        void start(GameActivity activity)
        {
            final AndroidLogSink sink = new AndroidLogSink();
            platform = new AndroidPlatform(activity, WIDTH, HEIGHT, request(), sink);
            context = platform.getCapability(GlContext.class);
            keyboard = platform.getCapability(HardwareKeyboard.class);
            backend = new GlRenderBackend(platform);
            platform.attach(backend);
            texture = backend.getTextureStore().create(2, 2, new int[]
            {
                COLORS[0], COLORS[1], COLORS[2], COLORS[3]
            });
            platform.addCloseListener(() -> closeRequests.incrementAndGet() > 1);
            platform.addFocusListener(hasFocus ->
            {
                focusThread = Thread.currentThread().getName();
                focused = hasFocus;
                if (!hasFocus)
                {
                    focusLost.incrementAndGet();
                }
            });
            platform.addLifecycleListener(foreground ->
            {
                lifecycleThread = Thread.currentThread();
                lifecycle.add(Boolean.valueOf(foreground));
            });
            loop = new GameLoop(LoopConfig.DEFAULT, new Log(sink), step ->
            {
                // Nothing moves.
            }, (alpha, delta) -> render());
            platform.start(loop, loop.getInbox());
        }

        /**
         * Presents the frame and reads it back, on the GL thread.
         */
        private void render()
        {
            commands.clear();
            commands.add(texture, 0, 0, 2, 2).scale(WIDTH / 2.0F, HEIGHT / 2.0F);
            backend.present(commands);
            confinement.check();
            glThread = Thread.currentThread();
            thread = glThread.getName();
            generation = context.getGeneration();
            surfaceWidth = platform.getSurfaceWidth();
            surfaceHeight = platform.getSurfaceHeight();
            screenMode = platform.getEffectiveResult().effective().screenMode();
            keyboardRead = keyboard.isAttached() ? 1 : 0;
            final PresentationGeometry geometry = platform.getPresentationGeometry();
            if (surface.length != surfaceWidth * surfaceHeight)
            {
                surface = new int[surfaceWidth * surfaceHeight];
            }
            backend.capture(FrameSource.SURFACE, surface);
            for (int i = 0; i < COLORS.length; i++)
            {
                final int x = geometry.x() + geometry.width() * (1 + 2 * (i % 2)) / 4;
                final int y = geometry.y() + geometry.height() * (1 + 2 * (i / 2)) / 4;
                quarters[i] = surface[y * surfaceWidth + x];
            }
            frames.incrementAndGet();
        }
    }
}
