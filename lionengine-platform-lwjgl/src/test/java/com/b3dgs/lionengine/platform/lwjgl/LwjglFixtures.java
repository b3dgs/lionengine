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
package com.b3dgs.lionengine.platform.lwjgl;

import java.util.List;
import java.util.concurrent.locks.LockSupport;

import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.ScalingPolicy;

/**
 * Shared values of the tests of the LWJGL platform.
 */
final class LwjglFixtures
{
    /** Time given to the window system to accept GLFW, in nanoseconds. */
    private static final long START_NANOS = 2_000_000_000L;
    /** Pause between two attempts to start GLFW, in nanoseconds. */
    private static final long RETRY_NANOS = 50_000_000L;

    /** Tag of the tests that need a display (docs/testing.md). */
    static final String PLATFORM = "platform";
    /** Log sink that ignores the messages. */
    static final LogSink SINK = (level, message, error) ->
    {
        // The tests read nothing from the log.
    };
    /** Windowed request with {@code FIT} scaling and no filter. */
    static final DisplayRequest WINDOWED = request(ScreenMode.WINDOWED);

    /**
     * Creates a request without display mode, window size nor filter.
     *
     * @param mode The screen mode.
     * @return The request.
     */
    static DisplayRequest request(ScreenMode mode)
    {
        return new DisplayRequest(mode, null, null, ScalingPolicy.FIT, List.of());
    }

    /**
     * Tells why GLFW does not start on this system: natives missing, no display, on macOS another thread than the
     * first one, another platform alive. It tries for a short while: under {@code xvfb-run} the X server resets when
     * its last client leaves, which the end of the previous test class is, and accepts no connection meanwhile, so a
     * single attempt can fail on a working display.
     *
     * @return The reason, empty if a real window can be opened.
     */
    static String getDisplayFailure()
    {
        final LwjglGlfw glfw = new LwjglGlfw();
        final long start = System.nanoTime();
        String failure;
        do
        {
            failure = "";
            try
            {
                glfw.init();
            }
            catch (final IllegalStateException exception)
            {
                failure = String.valueOf(exception.getMessage());
                LockSupport.parkNanos(RETRY_NANOS);
            }
        }
        while (!failure.isEmpty() && System.nanoTime() - start < START_NANOS);
        glfw.terminate();
        return failure;
    }

    /**
     * Private constructor.
     */
    private LwjglFixtures()
    {
        throw new AssertionError();
    }
}
