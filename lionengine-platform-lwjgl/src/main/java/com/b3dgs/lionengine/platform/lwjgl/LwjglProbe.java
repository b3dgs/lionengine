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

import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.LogSink;

/**
 * Check that the LWJGL platform can run here, before a game is created (ADR-0523, REQ-PLATFORM-002).
 *
 * <p>
 * The constructor of {@link LwjglPlatform} finds a missing display or missing natives, but a driver without the OpenGL
 * context the renderer needs is only found when the window opens, once the game is created. This check opens the same
 * window, never shown, then closes it and terminates GLFW.
 * </p>
 */
final class LwjglProbe
{
    /** Message of a system that cannot run the platform. */
    static final String UNAVAILABLE = "OpenGL window not available";
    /** Size of the hidden window, in screen coordinates. */
    private static final int SIZE = 64;

    /**
     * Opens and closes a hidden window with the context of the platform.
     *
     * @param glfw The GLFW functions, not initialized.
     * @param logSink The log sink, given the reason of a failure as a warning.
     * @return {@code true} if the window and its context were created.
     */
    static boolean isAvailable(Glfw glfw, LogSink logSink)
    {
        try
        {
            glfw.init();
            try
            {
                glfw.getVideoMode();
                glfw.destroyWindow(glfw.createWindow(SIZE, SIZE, null));
            }
            finally
            {
                glfw.terminate();
            }
            return true;
        }
        catch (final IllegalStateException | LinkageError exception)
        {
            // A linkage error: the OpenGL library of the system is missing.
            logSink.write(LogLevel.WARNING, UNAVAILABLE, exception);
            return false;
        }
    }

    /**
     * Private constructor.
     */
    private LwjglProbe()
    {
        throw new UnsupportedOperationException();
    }
}
