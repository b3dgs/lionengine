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
package com.b3dgs.lionengine.showcase;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.runtime.Clock;

/**
 * Creates what a launcher gives a game, for a play without a window (a test, the play of the desktop editor): the
 * platform, the renderer and the clock of the caller, without devices, sounds nor saves, which the caller attaches to
 * the game itself (ADR-0487).
 *
 * @since 11.0.0
 */
public final class GameContexts
{
    /**
     * Creates a context.
     *
     * @param platform The platform, not started.
     * @param renderer The render backend.
     * @param clock The clock of the loop.
     * @param log The log of the game.
     * @return The context.
     */
    public static GameContext create(Platform platform, RenderBackend renderer, Clock clock, Log log)
    {
        final LaunchOptions options = LaunchOptions.of("", platform.getLogicalWidth(), platform.getLogicalHeight());
        return new GameContext(options.withLog(log), platform, renderer, clock);
    }

    /**
     * Private constructor.
     */
    private GameContexts()
    {
        throw new UnsupportedOperationException();
    }
}
