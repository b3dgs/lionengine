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
 * Shows the scene of pillars and mountains of {@link DepthSceneExample}, walked by {@link DepthSceneWalk}, in a desktop
 * window drawn with OpenGL, with the LWJGL platform, the OpenGL renderer and the GLFW keyboard (REQ-DEPTH-002,
 * REQ-DEPTH-003, REQ-DOC-001, ADR-0124, ADR-0250, ADR-0254).
 *
 * <p>
 * The left and right arrows (or {@code A} and {@code D}) move the camera sideways, the up and down arrows (or {@code W}
 * and {@code S}) forward and back, page-up and page-down (or {@code E} and {@code Q}) up and down. The wiring is that
 * of {@link DepthLwjgl}. Close the window to stop. Launch it on the main thread with the JVM options {@code
 * --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow}, and on macOS {@code -XstartOnFirstThread},
 * without which GLFW refuses to start.
 * </p>
 *
 * @since 11.0.0
 */
public final class DepthSceneLwjgl
{
    /**
     * Private constructor.
     */
    private DepthSceneLwjgl()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the game on the calling thread, which must be the main thread, ready to run on that thread.
     *
     * @param log The log of the game.
     * @return The game.
     * @throws IllegalStateException If GLFW cannot start (no display, natives missing, on macOS a JVM without
     *             {@code -XstartOnFirstThread}).
     */
    public static DepthLwjgl.Game create(Log log)
    {
        return DepthLwjgl.create(log, (cache, textures, font) -> new DepthSceneWalk(cache));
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
