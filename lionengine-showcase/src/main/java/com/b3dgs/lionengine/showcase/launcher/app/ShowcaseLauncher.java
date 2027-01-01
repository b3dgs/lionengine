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
package com.b3dgs.lionengine.showcase.launcher.app;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import com.b3dgs.lionengine.showcase.DesktopLauncher;
import com.b3dgs.lionengine.showcase.GameIcon;
import com.b3dgs.lionengine.showcase.launcher.CatalogGame;

/**
 * The showcase on the desktop: shows the launcher, runs the game chosen in a window of its own, then shows the launcher
 * again, until the player leaves it (REQ-DOC-001, ADR-0634).
 *
 * @since 11.0.0
 */
public final class ShowcaseLauncher
{
    /**
     * Shows the launcher until the player chooses a game or leaves.
     *
     * @param arguments The launch arguments.
     * @return The game, {@code null} if the player left.
     */
    private static CatalogGame choose(String... arguments)
    {
        final AtomicReference<Game> launcher = new AtomicReference<>();
        DesktopLauncher.launch(arguments,
                               DesktopLauncher.createOptions(Game.TITLE,
                                                             Game.WIDTH,
                                                             Game.HEIGHT,
                                                             GameIcon.load(Game.class)),
                               context ->
                               {
                                   launcher.set(Game.create(context, List.of(CatalogGame.values())));
                                   launcher.get().setBrowser(DesktopBrowser::open);
                                   return launcher.get();
                               });
        return launcher.get().getChosen();
    }

    /**
     * Opens the launcher, on the LWJGL platform or, where OpenGL is not available or with
     * {@value DesktopLauncher#AWT_ARGUMENT}, on the AWT platform, and the games on the same one.
     *
     * @param arguments The launch arguments, given to each game: {@value DesktopLauncher#LWJGL_ARGUMENT} or
     *            {@value DesktopLauncher#AWT_ARGUMENT}, none for the default, and
     *            {@value DesktopLauncher#DEBUG_ARGUMENT}.
     * @throws IllegalArgumentException If an argument is none of the three.
     * @throws IllegalStateException If the environment has no display.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String... arguments)
    {
        CatalogGame chosen = choose(arguments);
        while (chosen != null)
        {
            DesktopGames.get(chosen).run(arguments);
            chosen = choose(arguments);
        }
    }

    /**
     * Private constructor.
     */
    private ShowcaseLauncher()
    {
        throw new UnsupportedOperationException();
    }
}
