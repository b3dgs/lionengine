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
package com.b3dgs.lionengine.examples.render;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Shows {@link MovingRectangle} through the glow preset of {@link LibretroExample} in a desktop window drawn with
 * OpenGL: a filter of two passes loaded from libretro files, on the LWJGL platform and the OpenGL renderer
 * (REQ-FILTER-007, REQ-FILTER-008, REQ-DOC-001, ADR-0124, ADR-0135).
 *
 * <p>
 * The game of {@link MovingRectangleLwjgl}, with the glow loaded and registered before the platform starts, and the
 * chain {@link LibretroExample#CHAIN} in the first display request. The preset and its shader files are read from the
 * classes through {@link LibretroExample#createResources()}, by the loader and by the renderer. Launch it as
 * {@link MovingRectangleLwjgl}: on the main thread, with the JVM options
 * {@code --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow}, and on macOS
 * {@code -XstartOnFirstThread}.
 * </p>
 *
 * @since 11.0.0
 */
public final class LibretroLwjgl
{
    /**
     * Private constructor.
     */
    private LibretroLwjgl()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the game on the calling thread, which must be the main thread: a platform requesting the chain of the
     * example, the renderer with the glow registered and attached, the scene and the loop, ready to run on that thread.
     *
     * @param log The log of the game.
     * @return The game.
     * @throws IllegalStateException If GLFW cannot start (no display, natives missing, on macOS a JVM without
     *             {@code -XstartOnFirstThread}).
     */
    public static MovingRectangleLwjgl.Game create(Log log)
    {
        final LwjglPlatform platform = new LwjglPlatform(MovingRectangleLwjgl.WIDTH,
                                                         MovingRectangleLwjgl.HEIGHT,
                                                         new DisplayRequest(ScreenMode.WINDOWED,
                                                                            null,
                                                                            null,
                                                                            ScalingPolicy.FIT,
                                                                            LibretroExample.CHAIN),
                                                         log.getSink());
        final Resources resources = LibretroExample.createResources();
        final GlRenderBackend renderer = new GlRenderBackend(platform, resources);
        LibretroExample.register(renderer, resources);
        platform.attach(renderer);
        return MovingRectangleLwjgl.Game.wire(platform, renderer, log);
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
