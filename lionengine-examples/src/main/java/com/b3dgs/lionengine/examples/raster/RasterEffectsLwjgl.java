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
package com.b3dgs.lionengine.examples.raster;

import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Shows the scene of {@link RasterEffectsExample} in a desktop window drawn with OpenGL, with the LWJGL platform and
 * the OpenGL renderer (REQ-RASTER-001 to REQ-RASTER-004, REQ-DOC-001, ADR-0124, ADR-0245, ADR-0249).
 *
 * <p>
 * The wiring of {@link RasterEffectsDesktop} on other desktop modules: the {@link LwjglPlatform} owns a GLFW window
 * with an OpenGL 2.1 context and runs the loop on the thread that starts it, which must be the main thread. The scene
 * is created before the start: the renderer keeps the pixels of each texture, the slots of each index map and the
 * colors of each line palette, and uploads them at their first use, once the context is current. The frames are those
 * of the AWT window, pixel for pixel. Close the window to stop.
 * </p>
 *
 * @since 11.0.0
 */
public final class RasterEffectsLwjgl
{
    /**
     * Private constructor.
     */
    private RasterEffectsLwjgl()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the game on the calling thread, which must be the main thread: a platform with its renderer attached, the
     * scene and the loop, ready to run on that thread.
     *
     * @param log The log of the game.
     * @return The game.
     * @throws IllegalStateException If GLFW cannot start (no display, natives missing, on macOS a JVM without
     *             {@code -XstartOnFirstThread}).
     */
    public static RasterEffectsDesktop.Game create(Log log)
    {
        final LwjglPlatform platform = new LwjglPlatform(RasterEffectsExample.WIDTH,
                                                         RasterEffectsExample.HEIGHT,
                                                         new DisplayRequest(ScreenMode.WINDOWED,
                                                                            null,
                                                                            null,
                                                                            ScalingPolicy.FIT,
                                                                            List.of()),
                                                         log.getSink());
        final GlRenderBackend backend = new GlRenderBackend(platform, new Resources());
        platform.attach(backend);
        return RasterEffectsDesktop.Game.wire(platform, backend, System::nanoTime, log);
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
