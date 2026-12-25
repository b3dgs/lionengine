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
package com.b3dgs.lionengine.showcase.fell.app;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.showcase.fell.Difficulty;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.MatchSettings;
import com.b3dgs.lionengine.showcase.fell.Phase;

/**
 * The duel that plays by itself behind the menu: two computer players in loadouts drawn at random, one round after the
 * other, without the sound of a blow: only the weather is heard, the one of the settings, and the far battle. A cut
 * or a special attack slows the time down as in a match. The hours of the stage run on from one duel to the next
 * (ADR-0504, ADR-0515, ADR-0516, ADR-0517).
 */
final class Attract
{
    /** Where the middle of the duel stands on the stage, in meters: in the free part of the frame, by the options. */
    static final double PLACE = 3.1;
    /** Half the ground of the duel, in meters: what is free beside the options shows it whole. */
    private static final double PITCH = 1.3;
    /** Time the winner stands over the fallen before the next duel, in seconds. */
    private static final double REST = 5.0;

    /** The game. */
    private final Game game;
    /** The duel. */
    private final Bout bout;

    /**
     * Creates the duel; {@link #start()} begins it.
     *
     * @param game The game.
     */
    Attract(Game game)
    {
        super();

        this.game = game;
        bout = new Bout(game, PLACE, PITCH);
    }

    /**
     * Begins a duel on a stage of its own hour, when the menu opens.
     */
    void start()
    {
        game.startStage(game.getRandom().nextLong());
        next();
    }

    /**
     * Brings the stage to the weather just chosen, the duel and the hour going on: the player sees what is chosen.
     */
    void applyWeather()
    {
        game.applyWeather();
    }

    /**
     * Begins the next duel, the stage as it is.
     */
    private void next()
    {
        final RandomSource random = game.getRandom();
        bout.start(new MatchSettings(Loadout.draw(random),
                                     Loadout.draw(random),
                                     Difficulty.HARD,
                                     Difficulty.HARD,
                                     1,
                                     random.nextLong()));
    }

    /**
     * Lets the stage live for one step, the duel still: a page that shows a soldier of its own takes its place.
     *
     * @param stepSeconds The step, in seconds.
     */
    void hold(double stepSeconds)
    {
        bout.hold(stepSeconds);
    }

    /**
     * Draws the stage without the duel.
     *
     * @param alpha The position of the frame between the last two steps, in {@code [0, 1]}.
     */
    void renderStage(double alpha)
    {
        bout.render(alpha, alpha, false);
    }

    /**
     * Advances the duel by one step.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        final Duel duel = bout.getDuel();
        if (duel.getPhase() == Phase.MATCH_END && duel.getPhaseTime() >= REST)
        {
            next();
        }
        bout.advance(stepSeconds);
        if (game.getFigures().isSevered())
        {
            game.getSlowMotion().cut();
        }
        else if (bout.isSpecialLanded())
        {
            game.getSlowMotion().strike();
        }
    }

    /**
     * Draws the duel, on the layers below the menu.
     *
     * @param alpha The position of the frame between the last two steps, in {@code [0, 1]}.
     */
    void render(double alpha)
    {
        bout.render(alpha, alpha);
    }

    /**
     * Returns the duel, for the tests.
     *
     * @return The duel.
     */
    Duel getDuel()
    {
        return bout.getDuel();
    }
}
