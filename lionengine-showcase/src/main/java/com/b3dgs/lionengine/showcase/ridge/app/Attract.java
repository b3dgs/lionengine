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
package com.b3dgs.lionengine.showcase.ridge.app;

import com.b3dgs.lionengine.showcase.ridge.Command;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.app.save.Mode;

/**
 * The match of the computer against itself behind the menu, on the landscape chosen in it, started again with another
 * seed a moment after it ends.
 */
final class Attract
{
    /** Time the end of a match is shown, in seconds. */
    private static final double REST = 4.0;

    /** The game. */
    private final Game game;
    /** The match. */
    private final Bout bout;
    /** What nobody asks. */
    private final Command command = new Command();
    /** Seconds since the match is over. */
    private double over;

    /**
     * Creates the match, not started.
     *
     * @param game The game.
     */
    Attract(Game game)
    {
        super();

        this.game = game;
        bout = new Bout(game, false);
    }

    /**
     * Starts another match.
     */
    void start()
    {
        over = 0.0;
        final long seed = game.getRandom().nextLong();
        bout.start(seed, game.getSettings().getSetup(Mode.DEMO, seed), Hands.NONE);
    }

    /**
     * Plays a step.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        if (bout.getMatch().getPhase() == Phase.OVER)
        {
            over += stepSeconds;
        }
        if (over >= REST)
        {
            start();
        }
        bout.advance(stepSeconds, command);
    }

    /**
     * Draws the match, without its display and without the numbers of the damages, which would cover the menu.
     *
     * @param alpha The part of the step drawn, from {@code 0} to {@code 1}.
     */
    void render(double alpha)
    {
        game.getStage().render(game.getCommands(), game.getText(), alpha);
    }

    /**
     * Returns the match, for the tests.
     *
     * @return The match.
     */
    Match getMatch()
    {
        return bout.getMatch();
    }
}
