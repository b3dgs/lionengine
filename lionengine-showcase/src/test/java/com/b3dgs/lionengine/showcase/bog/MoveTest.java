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
package com.b3dgs.lionengine.showcase.bog;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of the group moves (ADR-0272, "Movement and group moves", ADR-0283): 40 units sent across each map arrive at
 * their destinations, none ever inside a blocked cell, the same positions in two runs.
 */
final class MoveTest
{
    /** Units of the group. */
    private static final int GROUP = 40;
    /** Longest move, in steps (two minutes). */
    private static final int STEPS = 7200;

    /** The maps. */
    private final Fixtures fixtures = new Fixtures();

    /**
     * Releases the maps.
     */
    @AfterEach
    void close()
    {
        fixtures.close();
    }

    /**
     * Result of a run.
     *
     * @param positions The positions of the group at the end, {@code x, y} pairs.
     * @param restStep The step at which every unit was at rest, {@code -1} if never.
     * @param blockedSteps The steps at which a unit stood in a blocked cell.
     * @param farthest The largest distance of a unit to its destination when it came to rest, in meters.
     */
    private record Run(double[] positions, int restStep, int blockedSteps, double farthest)
    {
        // Result of a run.
    }

    /**
     * Sends a group from a block of cells to a point and runs until it rests.
     *
     * @param level The map.
     * @param left The column of the block.
     * @param bottom The row of the block.
     * @param width The width of the block.
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     * @return The run.
     */
    private static Run run(Level level, int left, int bottom, int width, double x, double y)
    {
        final Match match = new Match(level, Faction.GOBLINS, Faction.SKELETONS, 3L);
        final long[] ids = new long[GROUP];
        int count = 0;
        for (int cell = 0; count < GROUP; cell++)
        {
            final int cx = left + cell % width;
            final int cy = bottom + cell / width;
            if (match.getGround().isPassable(cx, cy))
            {
                ids[count] = match.addUnit(Kind.GOBLIN_RAIDER, 1, cx + 0.5, cy + 0.5);
                count++;
            }
        }
        match.update(Fixtures.STEP);
        match.give(new Order(OrderType.MOVE, 1, ids, x, y));
        int restStep = -1;
        int blocked = 0;
        final double[] arrived = new double[GROUP];
        Arrays.fill(arrived, Double.NaN);
        for (int step = 0; step < STEPS && restStep < 0; step++)
        {
            match.update(Fixtures.STEP);
            boolean rest = true;
            boolean inside = false;
            for (int i = 0; i < GROUP; i++)
            {
                final Transformable position = match.getBoard().getPosition(ids[i]);
                inside |= match.getGround().isBlocked((int) Math.floor(position.getX()),
                                                      (int) Math.floor(position.getY()));
                final boolean idle = match.getMind(ids[i]) == Mind.IDLE;
                rest &= idle && !match.getBoard().getUnit(ids[i]).isWaiting();
                if (idle && Double.isNaN(arrived[i]) && step > 0)
                {
                    final Unit unit = match.getBoard().getUnit(ids[i]);
                    arrived[i] = Math.hypot(unit.getDestinationX() - position.getX(),
                                            unit.getDestinationY() - position.getY());
                }
            }
            if (inside)
            {
                blocked++;
            }
            if (rest)
            {
                restStep = step;
            }
        }
        final double[] positions = new double[GROUP * 2];
        double farthest = 0.0;
        for (int i = 0; i < GROUP; i++)
        {
            final Transformable position = match.getBoard().getPosition(ids[i]);
            positions[i * 2] = position.getX();
            positions[i * 2 + 1] = position.getY();
            farthest = Math.max(farthest, arrived[i]);
        }
        return new Run(positions, restStep, blocked, farthest);
    }

    /**
     * Checks a run and its repetition.
     *
     * @param first The run.
     * @param second The same run again.
     */
    private static void check(Run first, Run second)
    {
        assertTrue(first.restStep() > 0, "never at rest");
        assertEquals(0, first.blockedSteps());
        assertTrue(first.farthest() <= Paths.NEAR, () -> "far " + first.farthest());
        assertArrayEquals(first.positions(), second.positions());
        assertEquals(first.restStep(), second.restStep());
    }

    /**
     * Forty raiders cross the middle ford of Mire Crossing to the far bank.
     */
    @Test
    void testCrossing()
    {
        final Level level = fixtures.getMaps().getCrossing();
        check(run(level, 9, 9, 8, 42.0, 40.0), run(level, 9, 9, 8, 42.0, 40.0));
    }

    /**
     * Forty raiders cross the middle pass of Twin Barrows to the far side.
     */
    @Test
    void testBarrows()
    {
        final Level level = fixtures.getMaps().getBarrows();
        check(run(level, 8, 27, 6, 50.0, 31.0), run(level, 8, 27, 6, 50.0, 31.0));
    }
}
