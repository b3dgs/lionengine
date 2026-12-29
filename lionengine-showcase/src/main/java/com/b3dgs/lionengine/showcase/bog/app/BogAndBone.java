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
package com.b3dgs.lionengine.showcase.bog.app;

import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.showcase.DesktopLauncher;
import com.b3dgs.lionengine.showcase.GameIcon;

/**
 * Bog and Bone on the desktop: a window, the keyboard and the mouse, and Java Sound, through the
 * {@link DesktopLauncher} of the showcase (REQ-DOC-001); its host is joined from a web page too (ADR-0580).
 *
 * @since 11.0.0
 */
public final class BogAndBone
{
    /** Title of the window, the name of the game (as the label of its Android activity). */
    public static final String TITLE = "Bog and Bone";

    /**
     * Private constructor.
     */
    private BogAndBone()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the game, its host reached by the players in a web page too.
     *
     * @param context What the launcher gives.
     * @return The game.
     */
    private static Game create(GameContext context)
    {
        final Game game = Game.create(context);
        game.setLan(new WebHostLan(game.getLog(), game.getTime(), UdpTransport.DEFAULT_PORT));
        return game;
    }

    /**
     * Opens the window and runs the game, on the LWJGL platform or, where OpenGL is not available or with
     * {@value DesktopLauncher#AWT_ARGUMENT}, on the AWT platform (ADR-0138, ADR-0523).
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
                               DesktopLauncher.createOptions(TITLE, Game.WIDTH, Game.HEIGHT, GameIcon.load(Game.class)),
                               BogAndBone::create);
    }
}
