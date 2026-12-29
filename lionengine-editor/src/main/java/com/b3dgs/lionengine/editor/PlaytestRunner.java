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

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * The run of a playtest script (playtest-bots.md, "The run", ADR-0420): the play scene of the game built by its hook
 * on an off-screen {@link ViewPlatform} with the AWT renderer, at the logical frame of the registry; step {@code 0} the
 * state before the first update; then for each step the input of the timeline, one update, the probes read, the
 * expectations checked and the pictures of that step drawn; stopped after the steps of the script, once every
 * expectation is decided and no picture is left, or when the play ended.
 */
final class PlaytestRunner
{
    /** The registry, its logical frame and actions. */
    private final EditorRegistry registry;
    /** The hook of the game. */
    private final PlaytestGame game;
    /** The update rate of the game, in steps per second. */
    private final int rate;
    /** The probes of the game. */
    private final List<PlaytestProbe> probes;

    /**
     * Checks the update rate of a hook.
     *
     * @param game The hook (not {@code null}).
     * @return The rate, in steps per second.
     * @throws IllegalArgumentException If the rate is outside the range of {@link LoopConfig}.
     */
    static int checkRate(PlaytestGame game)
    {
        final int value = game.getUpdateRate();
        if (value < LoopConfig.MIN_UPDATE_RATE || value > LoopConfig.MAX_UPDATE_RATE)
        {
            throw new IllegalArgumentException("Update rate of the game out of range [" + LoopConfig.MIN_UPDATE_RATE
                                               + ", " + LoopConfig.MAX_UPDATE_RATE + "]: " + value);
        }
        return value;
    }

    /**
     * Creates a runner.
     *
     * @param registry The registry (not {@code null}).
     * @param game The hook of the game (not {@code null}).
     * @throws IllegalArgumentException If the update rate of the hook is out of range.
     */
    PlaytestRunner(EditorRegistry registry, PlaytestGame game)
    {
        this.registry = registry;
        this.game = game;
        rate = checkRate(game);
        probes = List.copyOf(game.getProbes());
    }

    /**
     * Runs a script.
     *
     * @param script The script, read against the registry (not {@code null}).
     * @param resources The resources the level is read with (not {@code null}).
     * @param pictures {@code true} to draw the pictures the script asks.
     * @return The result.
     * @throws IllegalArgumentException If the hook refuses the level.
     * @throws IllegalStateException If the game gives a value not of the type of its probe.
     * @throws com.b3dgs.lionengine.DefinitionException If the level or a file it names is refused.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file cannot be read.
     */
    PlaytestResult run(PlaytestScript script, Resources resources, boolean pictures)
    {
        final Log log = new Log();
        final ViewPlatform platform = new ViewPlatform(registry.getLogicalWidth(),
                                                       registry.getLogicalHeight(),
                                                       log.getSink());
        try
        {
            final AwtRenderBackend backend = new AwtRenderBackend(platform);
            platform.attach(backend);
            final PlaytestContext context = new PlaytestContext(new ResourceKey(script.level()),
                                                                resources,
                                                                script.seed(),
                                                                platform,
                                                                backend,
                                                                log);
            try (PlaytestRun run = game.start(context))
            {
                return new PlaytestSteps(registry,
                                         probes,
                                         rate,
                                         script,
                                         run,
                                         pictures ? script.frames() : List.of(),
                                         backend).run();
            }
        }
        finally
        {
            platform.close();
        }
    }
}
