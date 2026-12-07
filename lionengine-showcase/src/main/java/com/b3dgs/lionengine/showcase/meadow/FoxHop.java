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
package com.b3dgs.lionengine.showcase.meadow;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.showcase.DesktopLauncher;
import com.b3dgs.lionengine.showcase.GameIcon;
import com.b3dgs.lionengine.showcase.JdkAllocationCounter;

/**
 * Fox Hop on the desktop: a window, the keyboard and the mouse, and Java Sound, through the {@link DesktopLauncher} of
 * the showcase (REQ-DOC-001).
 *
 * @since 11.0.0
 */
public final class FoxHop
{
    /** Title of the window, the name of the game (as the label of its Android activity). */
    public static final String TITLE = "Fox Hop";

    /**
     * Private constructor.
     */
    private FoxHop()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Opens the window and runs the game, on the AWT platform or, with {@value DesktopLauncher#LWJGL_ARGUMENT}, on the
     * LWJGL platform (ADR-0138). A Java 25 launch entry point.
     *
     * <p>
     * With {@value DesktopLauncher#DEBUG_ARGUMENT} the game is a development build: {@code F3} shows and hides the
     * debug overlay (frame times, draw calls, memory, collision boxes, log console; ADR-0215) over the play scene.
     * Without it the key does nothing and the overlay is never created.
     * </p>
     *
     * @param arguments The launch arguments: {@value DesktopLauncher#AWT_ARGUMENT} (the default) or
     *            {@value DesktopLauncher#LWJGL_ARGUMENT}, and {@value DesktopLauncher#DEBUG_ARGUMENT}.
     * @throws IllegalArgumentException If an argument is none of the three.
     * @throws IllegalStateException If the environment has no display.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String... arguments)
    {
        final boolean debug = DesktopLauncher.isDebug(arguments);
        DesktopLauncher.launch(arguments,
                               Game.WIDTH,
                               Game.HEIGHT,
                               TITLE,
                               GameIcon.load(Game.class),
                               (platform, renderer, log) -> create(platform, renderer, System::nanoTime, log, debug));
    }

    /**
     * Creates the game and, for a development build, gives it its debug tools, hidden until {@code F3}, with the
     * allocation counter of the JDK.
     *
     * @param platform The platform, not started.
     * @param renderer The render backend of the platform.
     * @param clock The clock of the loop.
     * @param log The log of the game; a development build puts its console in front of its sink.
     * @param debug {@code true} for a development build.
     * @return The game.
     */
    static Game create(Platform platform, RenderBackend renderer, Clock clock, Log log, boolean debug)
    {
        final Game game = Game.create(platform, renderer, clock, log);
        if (debug)
        {
            game.setProbe(new DebugProbe(game, renderer, log, new JdkAllocationCounter()));
        }
        return game;
    }
}
