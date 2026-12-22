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
package com.b3dgs.lionengine.showcase.coast;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Test {@link Pilot}: it wins every difficulty, stays on the road and avoids the traffic.
 */
final class PilotTest
{
    /** Step duration, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Largest number of steps of a run. */
    private static final int LIMIT = 15_000;
    /** Steps of a drive without an end. */
    private static final int CRUISE = 10_000;
    /** Most vehicles touched in a run. */
    private static final int BUMPS = 5;

    /** Run. */
    private final Race race = new Race();
    /** Pilot under test. */
    private final Pilot pilot = new Pilot();
    /** Vehicles touched. */
    private int bumps;
    /** Roadside objects hit. */
    private int crashes;
    /** Farthest distance from the axis. */
    private double farthest;

    /**
     * Drives one step.
     */
    private void step()
    {
        pilot.update(race);
        race.update(pilot.getSteer(), !pilot.isBrake(), pilot.isBrake(), false, STEP);
        bumps += (race.getEvents() & Race.EVENT_BUMP) == 0 ? 0 : 1;
        crashes += (race.getEvents() & Race.EVENT_CRASH) == 0 ? 0 : 1;
        farthest = Math.max(farthest, Math.abs(race.getX()));
    }

    /**
     * Test that the pilot reaches the goal in time, on the road and without a crash.
     *
     * @param difficulty The difficulty.
     */
    @ParameterizedTest
    @EnumSource
    void testWin(Difficulty difficulty)
    {
        race.start(difficulty);
        for (int i = 0; i < LIMIT && race.getPhase() != Phase.GOAL && race.getPhase() != Phase.OVER; i++)
        {
            step();
        }

        assertEquals(Phase.GOAL, race.getPhase());
        assertTrue(race.getClock() > 0.0);
        assertEquals(0, crashes);
        assertTrue(bumps <= BUMPS, "bumps " + bumps);
        assertTrue(farthest <= Tuning.OFF_ROAD, "farthest " + farthest);
        assertTrue(race.getPasses() > 0);
    }

    /**
     * Test that the pilot drives behind the menu without an end and without a crash.
     */
    @Test
    void testCruise()
    {
        race.startCruise();
        int loops = 0;
        for (int i = 0; i < CRUISE; i++)
        {
            final double before = race.getZ();
            step();
            loops += race.getZ() < before - race.getCourse().getGoal() / 2.0 ? 1 : 0;
        }

        assertEquals(Phase.RACING, race.getPhase());
        assertEquals(0, crashes);
        assertTrue(loops > 0);
        assertTrue(farthest <= Tuning.OFF_ROAD, "farthest " + farthest);
    }

    /**
     * Test that the pilot brakes behind a vehicle when the traffic closes every lane, and not on a free road.
     */
    @Test
    void testBrake()
    {
        race.startCruise();
        final Traffic traffic = race.getTraffic();
        traffic.reset(0.0, 0.0, 1.0);
        while (race.getSpeed() < Tuning.TRAFFIC_SLOW * 2.0)
        {
            step();
        }

        assertFalse(pilot.isBrake());

        traffic.reset(race.getZ() + Tuning.CONTACT_LENGTH * 2.0, race.getZ() + Tuning.CONTACT_LENGTH * 4.0, 1.0);
        pilot.update(race);

        assertTrue(pilot.isBrake());
    }
}
