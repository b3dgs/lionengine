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

import com.b3dgs.lionengine.platform.AbstractTextEntry;
import com.b3dgs.lionengine.platform.PresentationGeometry;

/**
 * Text entry of the LWJGL window (REQ-PLATFORM-010, ADR-0550): while it is started, GLFW gives the text the input
 * method composes, and shows its choices beside the caret; stopped, GLFW shows the composition itself. What the game
 * asks is applied between two frames. Window thread only.
 */
final class LwjglTextEntry extends AbstractTextEntry
{
    /** Whether the window follows the composition. */
    private boolean followed;
    /** Whether the caret of the window is not the last one. */
    private boolean caretMoved = true;
    /** Geometry the caret was placed with, {@code null} if none. */
    private PresentationGeometry placed;

    /**
     * Creates the entry, not started.
     */
    LwjglTextEntry()
    {
        super();
    }

    /**
     * Applies what the game asked to the window.
     *
     * @param glfw The GLFW functions.
     * @param window The window.
     * @param geometry The presentation geometry.
     * @param scaleX The device pixels per horizontal unit of the window.
     * @param scaleY The device pixels per vertical unit of the window.
     * @return {@code true} if the composition is no longer followed since the last call: what was composed is dropped.
     */
    boolean apply(Glfw glfw, long window, PresentationGeometry geometry, double scaleX, double scaleY)
    {
        final boolean started = isStarted();
        final boolean changed = started != followed;
        if (changed)
        {
            followed = started;
            glfw.setPreeditFollowed(window, started);
        }
        if (started && (caretMoved || !geometry.equals(placed)))
        {
            caretMoved = false;
            placed = geometry;
            glfw.setPreeditCaret(window,
                                 (int) (getCaretX(geometry) / scaleX),
                                 (int) (getCaretY(geometry) / scaleY),
                                 LwjglWindow.toUnits(getCaretHeight(geometry), scaleY));
        }
        return changed && !started;
    }

    @Override
    protected void onStarted()
    {
        // Applied before the next frame.
    }

    @Override
    protected void onStopped()
    {
        // Applied before the next frame.
    }

    @Override
    protected void onCaretMoved()
    {
        caretMoved = true;
    }
}
