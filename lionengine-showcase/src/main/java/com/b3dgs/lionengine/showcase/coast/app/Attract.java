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
package com.b3dgs.lionengine.showcase.coast.app;

import com.b3dgs.lionengine.showcase.coast.Pilot;
import com.b3dgs.lionengine.showcase.coast.Race;
import com.b3dgs.lionengine.showcase.coast.Traffic;

/**
 * The road rolling by itself behind the menu: a drive without a clock or an end, steered by the {@link Pilot}
 * (ADR-0455).
 *
 * <p>
 * It has its own run, its own backdrop and its own view, so that the menu shows the game itself: the same road, the
 * same traffic and the same pictures as a run, at a quiet speed. It goes back to the start line at the goal.
 * </p>
 */
final class Attract
{
    /** Speed of the drive, in meters per second. */
    private static final double CRUISE = 46.0;

    /** The game. */
    private final Game game;
    /** The drive. */
    private final Race race = new Race();
    /** The driver. */
    private final Pilot pilot = new Pilot();
    /** What lies behind the road. */
    private final Backdrop backdrop;
    /** The drawing of the road. */
    private final RoadView view;

    /**
     * Creates the attract mode.
     *
     * @param game The game.
     */
    Attract(Game game)
    {
        this.game = game;
        backdrop = new Backdrop(game.getAssets());
        view = new RoadView(game.getAssets(), game.getCommands(), race, Traffic.CAPACITY);
        race.startCruise();
    }

    /**
     * Advances the drive by one update step.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        pilot.update(race);
        final boolean brake = pilot.isBrake();
        race.update(pilot.getSteer(), !brake && race.getSpeed() < CRUISE, brake, false, stepSeconds);
        backdrop.update(race, stepSeconds);
    }

    /**
     * Draws the road on the layers below the menu.
     *
     * @param alpha The position of the frame between the last two steps, in {@code [0, 1]}.
     */
    void render(double alpha)
    {
        backdrop.render(game.getCommands(), race.getStage(), alpha);
        view.render(alpha, true);
    }

    /**
     * Returns the drive, for the tests.
     *
     * @return The run.
     */
    Race getRace()
    {
        return race;
    }
}
