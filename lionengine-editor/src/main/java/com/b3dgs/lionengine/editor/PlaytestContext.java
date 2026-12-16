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
package com.b3dgs.lionengine.editor;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * What the editor gives a {@link PlaytestGame} to start a run (playtest-bots.md, ADR-0420).
 *
 * <p>
 * The platform is off screen and not started: it has the logical frame of the registry and the {@code AwtSurface}
 * capability, and the backend is attached to it; a game that runs a loop starts the platform itself and drives it from
 * {@link PlaytestRun#step(com.b3dgs.lionengine.input.ActionFrame)}. The editor owns and closes the platform and the
 * backend. Immutable.
 * </p>
 *
 * @param level The key of the level file in the resources (never {@code null}).
 * @param resources The resources of the project, the level and the files it names read through them, in their state
 *            in the editor (never {@code null}).
 * @param seed The seed of the run, {@code null} to keep the game's own seed.
 * @param platform The platform of the run (never {@code null}).
 * @param backend The render backend of the run, attached to the platform (never {@code null}).
 * @param log The log of the run (never {@code null}).
 * @since 11.0.0
 */
public record PlaytestContext(ResourceKey level,
                              Resources resources,
                              Long seed,
                              Platform platform,
                              RenderBackend backend,
                              Log log)
{
    /**
     * Creates a context.
     *
     * @param level The key of the level file (never {@code null}).
     * @param resources The resources of the project (never {@code null}).
     * @param seed The seed of the run, {@code null} to keep the game's own seed.
     * @param platform The platform of the run (never {@code null}).
     * @param backend The render backend of the run (never {@code null}).
     * @param log The log of the run (never {@code null}).
     * @throws IllegalArgumentException If an argument but the seed is {@code null}.
     */
    public PlaytestContext
    {
        final boolean files = level == null || resources == null;
        if (files || platform == null || backend == null || log == null)
        {
            throw new IllegalArgumentException("Level, resources, platform, backend and log must not be null");
        }
    }
}
