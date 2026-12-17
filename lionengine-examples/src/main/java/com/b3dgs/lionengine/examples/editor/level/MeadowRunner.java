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
package com.b3dgs.lionengine.examples.editor.level;

import java.util.List;

import com.b3dgs.lionengine.editor.PlaytestContext;
import com.b3dgs.lionengine.editor.PlaytestGame;
import com.b3dgs.lionengine.editor.PlaytestProbe;
import com.b3dgs.lionengine.editor.PlaytestRun;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * The playtest hook of the example game: a runner on a level, its probes and the start of a run (playtest-bots.md,
 * ADR-0420). The level is read by the engine reader, its values kept as they are.
 */
final class MeadowRunner implements PlaytestGame
{
    /** The action that runs left. */
    static final Action RUN_LEFT_ACTION = PlaytestExample.digital(1, PlaytestExample.RUN_LEFT);
    /** The action that runs right. */
    static final Action RUN_RIGHT_ACTION = PlaytestExample.digital(2, PlaytestExample.RUN_RIGHT);
    /** The action that jumps. */
    static final Action JUMP_ACTION = PlaytestExample.digital(3, PlaytestExample.JUMP);
    /** The probe of the horizontal position. */
    static final String X = "x";
    /** The probe of the vertical position. */
    static final String Y = "y";
    /** The probe of the ground. */
    static final String GROUNDED = "grounded";
    /** The probe of the state. */
    static final String STATE = "state";
    /** The probe of a jump. */
    static final String JUMPED = "jump";
    /** The unit of a position. */
    private static final String METERS = "m";

    /** The probes of the game. */
    private static final List<PlaytestProbe> PROBES = List.of(
            PlaytestProbe.number(X, METERS, "The middle of the feet of the runner."),
            PlaytestProbe.number(Y, METERS, "The feet of the runner."),
            PlaytestProbe.bool(GROUNDED, "Whether the runner stands on a tile."),
            PlaytestProbe.text(STATE, "RUNNING, FELL in a gap or EXITED the level."),
            PlaytestProbe.event(JUMPED, "The runner jumped."));

    /** The update rate of the game, in steps per second. */
    private final int rate;

    /**
     * Creates the hook of a game that runs at 60 steps per second.
     */
    MeadowRunner()
    {
        this(LoopConfig.DEFAULT_UPDATE_RATE);
    }

    /**
     * Creates the hook of a game that runs at another rate.
     *
     * @param rate The update rate of the game, in steps per second.
     */
    MeadowRunner(int rate)
    {
        super();

        this.rate = rate;
    }

    @Override
    public int getUpdateRate()
    {
        return rate;
    }

    @Override
    public List<PlaytestProbe> getProbes()
    {
        return PROBES;
    }

    @Override
    public PlaytestRun start(PlaytestContext context)
    {
        final Level level = LevelReader.load(context.resources(),
                                              context.level(),
                                              LevelPreviewData.createProperties(),
                                              null);
        return new MeadowRun(level, context.backend(), rate);
    }
}
