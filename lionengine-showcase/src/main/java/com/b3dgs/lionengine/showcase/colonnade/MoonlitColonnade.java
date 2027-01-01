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
package com.b3dgs.lionengine.showcase.colonnade;

import com.b3dgs.lionengine.showcase.DesktopLauncher;
import com.b3dgs.lionengine.showcase.GameIcon;

/**
 * Moonlit Colonnade on the desktop: a window, the keyboard, a gamepad and the mouse, through the
 * {@link DesktopLauncher} of the showcase, with the icon of the demo (REQ-DOC-001, ADR-0304).
 *
 * <p>
 * The walk goes on by itself. The left and right arrows (or {@code A} and {@code D}) move the walker across the walk,
 * the up and down arrows (or {@code W} and {@code S}) change its speed, the left stick of a gamepad and the mouse, its
 * button held, do both, and the escape key ends the demo.
 * </p>
 *
 * @since 11.0.0
 */
public final class MoonlitColonnade
{
    /** Title of the window, the name of the demo. */
    public static final String TITLE = "Moonlit Colonnade";

    /**
     * Private constructor.
     */
    private MoonlitColonnade()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Opens the window and runs the demo, on the LWJGL platform or, where OpenGL is not available or with
     * {@value DesktopLauncher#AWT_ARGUMENT}, on the AWT platform (ADR-0138, ADR-0523). The demo keeps no settings.
     *
     * @param arguments The launch arguments: {@value DesktopLauncher#LWJGL_ARGUMENT} or
     *            {@value DesktopLauncher#AWT_ARGUMENT}, none for the default.
     * @throws IllegalArgumentException If an argument is neither of the two.
     * @throws IllegalStateException If the environment has no display.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String... arguments)
    {
        DesktopLauncher.launch(arguments,
                               DesktopLauncher.createOptions(TITLE,
                                                             Game.WIDTH,
                                                             Game.HEIGHT,
                                                             GameIcon.load(Game.class))
                                              .withStorage(null),
                               Game::create);
    }
}
