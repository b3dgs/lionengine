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
package com.b3dgs.lionengine.showcase.rally;

import com.b3dgs.lionengine.showcase.DesktopLauncher;
import com.b3dgs.lionengine.showcase.GameIcon;

/**
 * Neon Rally on the desktop: a window, the keyboard and the mouse, and Java Sound, through the
 * {@link DesktopLauncher} of the showcase, with the icon of the game (REQ-DOC-001).
 *
 * @since 11.0.0
 */
public final class NeonRally
{
    /** Title of the window, the name of the game (as the label of its Android activity). */
    public static final String TITLE = "Neon Rally";

    /**
     * Private constructor.
     */
    private NeonRally()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Opens the window and runs the game, on the AWT platform or, with {@value DesktopLauncher#LWJGL_ARGUMENT}, on the
     * LWJGL platform (ADR-0138). A Java 25 launch entry point.
     *
     * @param arguments The launch arguments: {@value DesktopLauncher#AWT_ARGUMENT} (the default) or
     *            {@value DesktopLauncher#LWJGL_ARGUMENT}.
     * @throws IllegalArgumentException If an argument is neither of the two.
     * @throws IllegalStateException If the environment has no display.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String... arguments)
    {
        DesktopLauncher.launch(arguments,
                               Game.WIDTH,
                               Game.HEIGHT,
                               TITLE,
                               GameIcon.load(Game.class),
                               (platform, renderer, log) -> Game.create(platform,
                                                                        renderer,
                                                                        System::nanoTime,
                                                                        log,
                                                                        System.nanoTime()));
    }
}
