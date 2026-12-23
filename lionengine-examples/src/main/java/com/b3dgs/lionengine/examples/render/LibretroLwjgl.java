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
 * Shows {@link MovingRectangle} through the glow preset of {@link LibretroExample} in a desktop window drawn with
 * OpenGL: a filter of two passes loaded from libretro files, on the LWJGL platform and the OpenGL renderer
 * (REQ-FILTER-007, REQ-FILTER-008, REQ-DOC-001, ADR-0124, ADR-0135, ADR-0490).
 *
 * <p>
 * The game of {@link MovingRectangleDesktop}, launched by {@link LwjglLauncher}: its options ask for the chain
 * {@link LibretroExample#CHAIN} in the first display request and give the resources of the preset and its shader files,
 * {@link LibretroExample#createResources()}; its factory loads the preset from them and registers it on the renderer,
 * which reads the shader files from them too. Launch it as {@link MovingRectangleLwjgl}: on the main thread, and on
 * macOS with the JVM option {@code -XstartOnFirstThread}.
 * </p>
 *
 * @since 11.0.0
 */
public final class LibretroLwjgl
{
    /**
     * Opens the window and runs the game until the window is closed.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        LwjglLauncher.launch(createOptions(), LibretroLwjgl::createScene);
    }

    /**
     * Creates the options of the game: those of {@link MovingRectangleDesktop}, with the chain of the example and the
     * files of its preset.
     *
     * @return The options.
     */
    public static LaunchOptions createOptions()
    {
        final LaunchOptions options = MovingRectangleDesktop.createOptions();
        return options.withDisplay(options.display().withFilters(LibretroExample.CHAIN))
                      .withShaders(LibretroExample.createResources());
    }

    /**
     * Loads the preset from the resources of the options and registers it on the renderer, then creates the first
     * scene.
     *
     * @param context What the launcher gives the game.
     * @return The scene.
     */
    public static Scene createScene(GameContext context)
    {
        LibretroExample.register(context.getRenderer(), context.getOptions().shaders());
        return MovingRectangleDesktop.createScene(context);
    }

    /**
     * Private constructor.
     */
    private LibretroLwjgl()
    {
        throw new UnsupportedOperationException();
    }
}
