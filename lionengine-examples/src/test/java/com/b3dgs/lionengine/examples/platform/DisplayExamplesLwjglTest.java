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
package com.b3dgs.lionengine.examples.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;

/**
 * The display examples on the LWJGL platform in a real GLFW window (platform test, REQ-DISPLAY-002, REQ-DISPLAY-003,
 * REQ-DISPLAY-005, REQ-DISPLAY-011, ADR-0127): {@link WindowSizeExample} opens and resizes the window,
 * {@link ScreenModeExample} lists the three screen modes and goes full screen, {@link DisplayModeExample} lists the
 * video modes and requests the desktop one in full screen (so that the monitor of the machine keeps its mode), then the
 * window comes back at its size. Each step waits for the surface the window system gives; the loop runs on the test
 * thread, which created the platform.
 */
@Tag("platform")
@Tag("lwjgl")
final class DisplayExamplesLwjglTest
{
    /** Window size of the resize step. */
    private static final WindowSize SMALL = new WindowSize(640, 360);
    /** Frames given to the whole run. */
    private static final int MAX_FRAMES = 1200;

    /**
     * Creates the platform with the initial request of {@link WindowSizeExample}, or skips the test where GLFW cannot
     * start.
     *
     * @return The platform.
     */
    private static LwjglPlatform create()
    {
        try
        {
            return new LwjglPlatform(WindowSizeExample.WIDTH,
                                     WindowSizeExample.HEIGHT,
                                     WindowSizeExample.initialRequest(),
                                     new Log().getSink());
        }
        catch (final IllegalStateException exception)
        {
            return Assumptions.abort("GLFW cannot start here: " + exception.getMessage());
        }
    }

    /**
     * The examples change the window size, the screen mode and the display mode of the LWJGL platform, each result
     * reaching their listener at the frame boundary.
     */
    @Test
    void testExamples()
    {
        final LwjglPlatform platform = create();
        final DisplayMode desktop = platform.getEffectiveResult().effective().displayMode();
        final List<EffectiveResult> results = new ArrayList<>();
        assertEquals(List.of(ScreenMode.WINDOWED, ScreenMode.FULL_WINDOW, ScreenMode.FULL_SCREEN),
                     ScreenModeExample.listSupported(platform));
        assertFalse(DisplayModeExample.describe(platform).isEmpty());
        final int width = WindowSizeExample.WIDTH * WindowSizeExample.SCALE;
        final int height = WindowSizeExample.HEIGHT * WindowSizeExample.SCALE;
        final Step open = new Step(() ->
        {
            // The window opens at the size of the initial request.
        }, () -> isSurface(platform, width, height));
        final Step resize = new Step(() -> WindowSizeExample.resize(platform, SMALL, results::add),
                                     () -> isSurface(platform, SMALL.width(), SMALL.height()));
        final Step fullScreen = new Step(() -> ScreenModeExample.requestFullScreen(platform, results::add),
                                         () -> platform.getSurfaceWidth() >= desktop.width());
        final Step displayMode = new Step(() -> DisplayModeExample.requestDisplayMode(platform, desktop, results::add),
                                          () -> desktop.equals(platform.getEffectiveResult()
                                                                       .requested()
                                                                       .displayMode()));
        final ScriptDriver driver = new ScriptDriver(List.of(open, resize, fullScreen, displayMode, resize));

        platform.start(driver, driver.inbox);

        assertTrue(driver.done, "Steps run: " + driver.next + ", results: " + results);
        final EffectiveResult full = last(results, ScreenMode.FULL_SCREEN);
        assertEquals(desktop, full.effective().displayMode());
        assertFalse(full.degraded(), full.reason());
        final EffectiveResult windowed = results.get(results.size() - 1);
        assertEquals(ScreenMode.WINDOWED, windowed.effective().screenMode());
        assertEquals(SMALL, windowed.effective().windowSize());
        assertEquals(desktop, windowed.effective().displayMode());
        assertFalse(windowed.degraded(), windowed.reason());
    }

    /**
     * Tells whether the surface of the platform has a size.
     *
     * @param platform The platform.
     * @param width The width in device pixels.
     * @param height The height in device pixels.
     * @return {@code true} if it has.
     */
    private static boolean isSurface(LwjglPlatform platform, int width, int height)
    {
        return platform.getSurfaceWidth() == width && platform.getSurfaceHeight() == height;
    }

    /**
     * Returns the last result of a screen mode.
     *
     * @param results The results.
     * @param mode The effective screen mode.
     * @return The result.
     */
    private static EffectiveResult last(List<EffectiveResult> results, ScreenMode mode)
    {
        EffectiveResult found = null;
        for (final EffectiveResult result : results)
        {
            if (result.effective().screenMode() == mode)
            {
                found = result;
            }
        }
        assertNotNull(found, () -> "No " + mode + " in " + results);
        return found;
    }

    /**
     * A step of the script: an action, then a condition to wait for before the next step.
     *
     * @param action The action, run on the loop thread.
     * @param until The condition ending the step.
     */
    private record Step(Runnable action, BooleanSupplier until)
    {
        // Values only.
    }

    /**
     * Loop driver running the steps frame by frame, delivering the platform events before each frame, and stopping
     * after the last step or {@link #MAX_FRAMES} frames.
     */
    private static final class ScriptDriver implements LoopDriver
    {
        /** Inbox given to the platform. */
        private final InboxSpy inbox = new InboxSpy();
        /** Steps. */
        private final List<Step> steps;
        /** Index of the step waiting for its condition, its action run. */
        private int next;
        /** {@code true} once the action of the current step ran. */
        private boolean started;
        /** Frames run. */
        private int frames;
        /** {@code true} once every step ended. */
        private boolean done;
        /** {@code false} once stopped. */
        private boolean running = true;

        /**
         * Creates the driver.
         *
         * @param steps The steps.
         */
        ScriptDriver(List<Step> steps)
        {
            this.steps = steps;
        }

        @Override
        public void iterate()
        {
            inbox.deliverAll();
            frames++;
            if (next < steps.size())
            {
                final Step step = steps.get(next);
                if (!started)
                {
                    step.action().run();
                    started = true;
                }
                else if (step.until().getAsBoolean())
                {
                    next++;
                    started = false;
                }
            }
            done = next == steps.size();
            if (done || frames >= MAX_FRAMES)
            {
                running = false;
            }
        }

        @Override
        public boolean isRunning()
        {
            return running;
        }

        @Override
        public void pause()
        {
            // The window stays in the foreground.
        }

        @Override
        public void resume()
        {
            // The window stays in the foreground.
        }

        @Override
        public void dropLag()
        {
            // The driver measures no time.
        }

        @Override
        public void stop()
        {
            running = false;
        }

        @Override
        public void setTimeScale(double scale)
        {
            // No simulation.
        }
    }
}
