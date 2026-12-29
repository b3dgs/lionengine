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
package com.b3dgs.lionengine.showcase.ridge;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Tests that a match is the same for the same seed and commands, that it starts again clean, and that its steps
 * allocate nothing.
 */
final class DeterminismTest
{
    /** Steps of a match played. */
    private static final int STEPS = 6000;
    /** Steps between two shots asked. */
    private static final int PACE = 97;

    /** The data. */
    private Fixtures fixtures;

    /**
     * Loads the data.
     */
    @BeforeEach
    void before()
    {
        fixtures = new Fixtures();
    }

    /**
     * Closes the data.
     */
    @AfterEach
    void after()
    {
        fixtures.close();
    }

    /**
     * Plays a step of a match with commands made of the number of the step: every crop, all angles, drives.
     *
     * @param match The match.
     * @param step The number of the step.
     */
    private void play(Match match, int step)
    {
        final Command command = fixtures.getCommand();
        command.clear();
        command.setDrive(step / PACE % 3 - 1);
        command.setTurn(step / PACE % 2);
        if (step % PACE == 0)
        {
            command.setCrop(Crop.get(step / PACE % Crop.COUNT));
            command.shoot(20.0 + step * 7 % 140, 0.3 + step % 7 / 10.0);
        }
        match.update(Fixtures.STEP, command);
    }

    /**
     * Plays a match and returns a number for its state at each step, the ground included.
     *
     * @param match The match, just started.
     * @return The numbers.
     */
    private long[] recordRun(Match match)
    {
        final long[] states = new long[STEPS];
        for (int i = 0; i < STEPS; i++)
        {
            play(match, i);
            states[i] = Fixtures.hash(match) * 31L + Fixtures.hashCells(match);
        }
        return states;
    }

    /**
     * Test that two matches of the same seed and commands hold the same state at every step, and another seed not.
     *
     * @param landscape The landscape.
     */
    @ParameterizedTest
    @EnumSource
    void testSame(Landscape landscape)
    {
        final long[] first = recordRun(fixtures.start(11L, landscape));
        final long[] other = recordRun(fixtures.start(12L, landscape));

        assertArrayEquals(first, recordRun(fixtures.start(11L, landscape)));
        assertNotEquals(first[STEPS - 1], other[STEPS - 1]);
    }

    /**
     * Test that a match started again after another one, on the same object, equals a fresh one, without objects left.
     */
    @Test
    void testRestart()
    {
        final long[] fresh = recordRun(fixtures.start(21L, Landscape.FIELDS));
        final Match match = fixtures.start(5L, Landscape.BLUFFS);
        recordRun(match);
        match.start(21L, Landscape.FIELDS, Seat.PLAYER, Seat.PLAYER, Skill.NORMAL);

        assertEquals(Phase.READY, match.getPhase());
        assertEquals(1, match.getTurn());
        assertEquals(0, match.getFlyingCount());
        assertEquals(Tuning.WATER_REST, match.getWater());
        assertEquals(3, match.getPouch(0).getCount(Crop.GRAPES));
        assertEquals(Tuning.CARTS, match.getField().getSite().space().getWorld().getObjectCount());
        assertArrayEquals(fresh, recordRun(match));
    }

    /**
     * Shoots the next crop from a cart still on the field, whatever the phase, the pouches left as they are.
     *
     * @param match The match.
     * @param shot The number of the shot.
     */
    private static void shoot(Match match, int shot)
    {
        final Cart cart = match.getCart(shot % Tuning.CARTS);
        if (cart.isAlive())
        {
            cart.setAngle(20.0 + shot * 31 % 140);
            match.getField().getShots().fire(cart, Crop.get(shot % Crop.COUNT), 0.5);
        }
    }

    /**
     * Test that the steps of a match allocate nothing: aims, drives, shots of every crop, blasts, falls and turns.
     */
    @Test
    void testAllocation()
    {
        final Match match = fixtures.start(21L, Landscape.FIELDS);
        final int[] counts = new int[2];
        final Runnable round = () ->
        {
            for (int i = 0; i < Crop.COUNT * PACE; i++)
            {
                for (int cart = 0; cart < Tuning.CARTS; cart++)
                {
                    match.getCart(cart).repair(Tuning.HEALTH);
                }
                play(match, counts[0]);
                counts[1] += Fixtures.count(match, EventKind.BLAST);
                if (counts[0] % PACE == PACE / 2)
                {
                    shoot(match, counts[0] / PACE);
                }
                counts[0]++;
            }
        };

        assertEquals(0L, AllocationMeasure.steadyState(round, 1L));
        assertTrue(counts[1] > Crop.COUNT, "Blasts " + counts[1]);
        assertTrue(match.getTurn() > 3);
    }
}
