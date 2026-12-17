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

import java.util.List;

import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * The playtest hook of a game (playtest-bots.md decision 1, ADR-0420): what a game gives the editor so that the
 * command {@code playtest} runs one of its levels headless, at the fixed step, with the input of a script.
 *
 * <p>
 * The editor builds no scene of a game: the launcher of a game that can be playtested gives its hook to the registry
 * ({@link EditorRegistry#setPlaytest(PlaytestGame)}), beside its formats and actions. The hook declares the values a
 * script can read, its probes, and starts a run of a level on a platform and a render backend the editor gives.
 * </p>
 *
 * <p>
 * Called on the thread of the command, one run at a time.
 * </p>
 *
 * @since 11.0.0
 */
public interface PlaytestGame
{
    /**
     * Returns the update rate of the game: the number of fixed steps of its loop per second (reference-checks.md
     * batch 1, ADR-0432). A step of a script is one step of the game at this rate; the editor never reads the wall
     * clock, so the rate only scales the limits of a script and is written in the report.
     *
     * <p>
     * The default is {@link LoopConfig#DEFAULT_UPDATE_RATE}, 60 steps per second; a game whose loop runs at another
     * rate overrides it. A rate outside [{@link LoopConfig#MIN_UPDATE_RATE}, {@link LoopConfig#MAX_UPDATE_RATE}]
     * refuses the run (exit code {@code 2}).
     * </p>
     *
     * @return The steps per second of the game's loop.
     * @since 11.0.0
     */
    default int getUpdateRate()
    {
        return LoopConfig.DEFAULT_UPDATE_RATE;
    }

    /**
     * Returns the probes of the game: the values a script reads after each step. The probe {@value PlaytestProbe#ENDED}
     * is the editor's, from {@link PlaytestRun#isEnded()}, and is never declared here.
     *
     * @return The probes, with distinct names (never {@code null}, without {@code null}).
     */
    List<PlaytestProbe> getProbes();

    /**
     * Builds the play scene of the game at a level, as the game starts it after its menu, ready for its first step.
     * The random sources the play depends on are reseeded with the seed of the context, when it gives one.
     *
     * @param context The level, the resources, the seed, the platform and the render backend of the run (never
     *            {@code null}).
     * @return The run, closed by the editor at its end.
     * @throws IllegalArgumentException If the level cannot be played by the game.
     * @throws com.b3dgs.lionengine.DefinitionException If the level or a file it names is refused.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file cannot be read.
     */
    PlaytestRun start(PlaytestContext context);
}
