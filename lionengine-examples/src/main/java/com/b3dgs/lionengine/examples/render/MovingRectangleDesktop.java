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
import com.b3dgs.lionengine.launcher.awt.AwtLauncher;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Shows {@link MovingRectangle} in a desktop window, with the AWT platform and renderer: the shortest game, launched by
 * {@link AwtLauncher} (REQ-PLATFORM-001, REQ-FE-003, REQ-DOC-001, ADR-0487).
 *
 * <p>
 * The game gives its options and the factory of its first scene; the launcher opens the window, runs the loop and
 * releases everything once the window is closed. The scene presents a logical frame of 320 by 240 pixels, scaled to the
 * window with {@code FIT} scaling. {@link MovingRectangleLwjgl} launches the same options and factory with OpenGL.
 * Resize the window to see the scaling; close it to stop the game.
 * </p>
 *
 * @since 11.0.0
 */
public final class MovingRectangleDesktop
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 320;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 240;

    // #region hello-launcher
    /**
     * Opens the window and runs the game until the window is closed.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        AwtLauncher.launch(createOptions(), MovingRectangleDesktop::createScene);
    }

    /**
     * Creates the options of the game: its title, its logical frame and its icon, the usual ones for the rest.
     *
     * @return The options.
     */
    public static LaunchOptions createOptions()
    {
        return LaunchOptions.of(ExampleWindow.TITLE, WIDTH, HEIGHT).withIcon(ExampleWindow.createIcon());
    }

    /**
     * Creates the first scene of the game, the same on every front-end.
     *
     * @param context What the launcher gives the game.
     * @return The scene.
     */
    public static Scene createScene(GameContext context)
    {
        return new MovingRectangle(context.getRenderer().getTextureStore(),
                                   context.getWiring().getCommands(),
                                   WIDTH,
                                   HEIGHT);
    }
    // #endregion hello-launcher

    /**
     * Private constructor.
     */
    private MovingRectangleDesktop()
    {
        throw new UnsupportedOperationException();
    }
}
