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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.showcase.coast.Drives;
import com.b3dgs.lionengine.showcase.coast.Phase;
import com.b3dgs.lionengine.showcase.coast.Race;
import com.b3dgs.lionengine.showcase.coast.Tuning;

/**
 * Tests the road rolling behind the menu of Copper Coast: it drives by itself, on the road, without an end
 * (REQ-DOC-001, ADR-0455).
 */
final class AttractTest
{
    /** The game. */
    private CoastRig rig;

    /**
     * Creates the test.
     */
    AttractTest()
    {
        super();
    }

    /**
     * Starts the game.
     */
    @BeforeEach
    void start()
    {
        rig = new CoastRig(true);
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        rig.close();
    }

    /**
     * The menu shows the road: the backdrop, the road and the roadster under the menu, moving by itself.
     */
    @Test
    void testMenu()
    {
        final Race race = rig.getGame().getAttract().getRace();
        final double z = race.getZ();
        rig.frames(60);

        assertTrue(race.getZ() > z);
        assertFalse(rig.getDrawn(Backdrop.SKY_LAYER).isEmpty());
        assertEquals(1, rig.getDrawn(RoadView.ROAD_LAYER).size());
        assertEquals(1, rig.getDrawn(RoadView.CAR_LAYER).size());
    }

    /**
     * The drive stays on the road, below the top speed and without a clock, through the three stretches, then starts
     * again at the goal.
     */
    @Test
    void testLoop()
    {
        final Attract attract = new Attract(rig.getGame());
        final Race race = attract.getRace();
        final double clock = race.getClock();
        final double goal = race.getCourse().getGoal();
        double farthest = 0.0;
        double widest = 0.0;
        double fastest = 0.0;
        int crashes = 0;
        for (int i = 0; i < 30_000 && race.getZ() >= farthest; i++)
        {
            farthest = race.getZ();
            attract.update(Drives.STEP);
            widest = Math.max(widest, Math.abs(race.getX()));
            fastest = Math.max(fastest, race.getSpeed());
            crashes += race.getEvents() & Race.EVENT_CRASH;
        }

        assertTrue(race.getZ() < farthest, "Back to the start");
        assertEquals(goal, farthest, 2.0);
        assertTrue(widest < Tuning.OFF_ROAD);
        assertTrue(fastest < Tuning.MAX_SPEED);
        assertEquals(0, crashes);
        assertEquals(Phase.RACING, race.getPhase());
        assertEquals(clock, race.getClock());

        rig.getGame().getCommands().clear();
        attract.render(1.0);
        assertEquals(1, rig.getDrawn(RoadView.CAR_LAYER).size());
        attract.update(Drives.STEP);
        assertTrue(race.getSpeed() > 0.0);
    }
}
