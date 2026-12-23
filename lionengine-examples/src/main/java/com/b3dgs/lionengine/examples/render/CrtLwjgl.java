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

import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.launcher.lwjgl.LwjglLauncher;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Shows {@link MovingRectangle} through the filters of {@link CrtExample} in a desktop window drawn with OpenGL: the
 * standard CRT tuned by the game and its interlace filter with a vertex stage, on the LWJGL platform and the OpenGL
 * renderer (REQ-FILTER-005, REQ-FILTER-006, REQ-DOC-001, ADR-0124, ADR-0131, ADR-0490).
 *
 * <p>
 * The game of {@link MovingRectangleDesktop}, launched by {@link LwjglLauncher}: its options ask for the chain
 * {@link CrtExample#CHAIN} in the first display request and give the resources of the shaders of the interlace,
 * {@link CrtExample#createResources()}, to the renderer; its factory registers the interlace and tunes the CRT before
 * it creates the scene. Launch it as {@link MovingRectangleLwjgl}: on the main thread, and on macOS with the JVM option
 * {@code -XstartOnFirstThread}.
 * </p>
 *
 * @since 11.0.0
 */
public final class CrtLwjgl
{
    /**
     * Opens the window and runs the game until the window is closed.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        LwjglLauncher.launch(createOptions(), CrtLwjgl::createScene);
    }

    /**
     * Creates the options of the game: those of {@link MovingRectangleDesktop}, with the chain of the example and the
     * files of its shaders.
     *
     * @return The options.
     */
    public static LaunchOptions createOptions()
    {
        final LaunchOptions options = MovingRectangleDesktop.createOptions();
        return options.withDisplay(options.display().withFilters(CrtExample.CHAIN))
                      .withShaders(CrtExample.createResources());
    }

    /**
     * Registers the filters on the renderer, which reads their shaders from the options, then creates the first scene.
     *
     * @param context What the launcher gives the game.
     * @return The scene.
     */
    public static Scene createScene(GameContext context)
    {
        CrtExample.register(context.getRenderer());
        return MovingRectangleDesktop.createScene(context);
    }

    /**
     * Private constructor.
     */
    private CrtLwjgl()
    {
        throw new UnsupportedOperationException();
    }
}
