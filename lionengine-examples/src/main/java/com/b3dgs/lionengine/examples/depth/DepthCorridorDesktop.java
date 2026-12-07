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
package com.b3dgs.lionengine.examples.depth;

import com.b3dgs.lionengine.Log;

/**
 * Shows the corridor of pillars of {@link DepthCorridorExample}, walked by the camera on its own up to the door, then
 * faded to black and walked again, in a desktop window, with the AWT platform, renderer and keyboard (REQ-DEPTH-004,
 * REQ-DOC-001, ADR-0250, ADR-0254).
 *
 * <p>
 * The left and right arrows (or {@code A} and {@code D}) narrow and widen the corridor, page-down and page-up (or
 * {@code Q} and {@code E}) lower and raise the camera, the down and up arrows (or {@code S} and {@code W}) shorten and
 * lengthen the reference depth; the three values are drawn at the top of the frame. The wiring is that of {@link
 * DepthDesktop}. Close the window to stop.
 * </p>
 *
 * @since 11.0.0
 */
public final class DepthCorridorDesktop
{
    /**
     * Private constructor.
     */
    private DepthCorridorDesktop()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the game in a desktop window, ready to run.
     *
     * @param log The log of the game.
     * @return The game.
     * @throws IllegalStateException If the environment has no display.
     */
    public static DepthDesktop.Game create(Log log)
    {
        return DepthDesktop.create(log, DepthCorridorExample::new);
    }

    /**
     * Opens the window and runs the game until the window is closed. A Java 25 launch entry point, without arguments.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main()
    {
        create(new Log()).run();
    }
}
