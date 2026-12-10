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

import com.b3dgs.lionengine.platform.SystemCursor;

/**
 * The system cursor over the content of the GLFW window (REQ-PLATFORM-004, ADR-0272, ADR-0277).
 *
 * <p>
 * GLFW windows are used on the thread that runs the loop only, so the value given by another thread, or before the
 * window exists, is kept and applied by {@link #apply(Glfw, long)}, which the platform calls on the loop thread when
 * the window opens and at each frame boundary: hidden, the input mode {@code GLFW_CURSOR} of the window becomes
 * {@code GLFW_CURSOR_HIDDEN}; shown, {@code GLFW_CURSOR_NORMAL}, the mode of a new window. The window stays the same
 * across the screen modes, and so does its cursor mode. While the {@link LwjglPointerCapture} holds the cursor
 * ({@code GLFW_CURSOR_DISABLED}, ADR-0306), a change is kept and applied once it is released. Thread-safe.
 * </p>
 */
final class LwjglCursor implements SystemCursor
{
    /** Visible flag. */
    private boolean visible = true;
    /** {@code true} if the value differs from the one applied to the window. */
    private boolean changed;

    /**
     * Creates a visible cursor.
     */
    LwjglCursor()
    {
        super();
    }

    /**
     * Applies the value if it changed since the last call; called on the thread that runs the loop.
     *
     * @param glfw The GLFW binding.
     * @param window The window.
     */
    synchronized void apply(Glfw glfw, long window)
    {
        if (changed)
        {
            changed = false;
            glfw.setCursorVisible(window, visible);
        }
    }

    @Override
    public synchronized void setVisible(boolean visible)
    {
        if (visible != this.visible)
        {
            this.visible = visible;
            changed = !changed;
        }
    }

    @Override
    public synchronized boolean isVisible()
    {
        return visible;
    }
}
