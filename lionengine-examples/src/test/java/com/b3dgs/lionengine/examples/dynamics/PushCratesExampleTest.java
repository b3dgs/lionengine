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
package com.b3dgs.lionengine.examples.dynamics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link PushCratesExample}: the character standing on a pillar that topples, pushing a crate, stopped when
 * the crate meets a heavy one (REQ-DYN-005, REQ-DOC-001, ADR-0221, ADR-0257).
 */
final class PushCratesExampleTest
{
    /** Steps per second. */
    private static final int RATE = 60;
    /** Tolerance of a resting position, in meters: the slop of the solver. */
    private static final double REST = 0.01;
    /** Walk speed, in meters per second. */
    private static final double WALK = 2.0;

    /**
     * Creates the test.
     */
    PushCratesExampleTest()
    {
        super();
    }

    /**
     * The character lands on the leaning pillar and stands on it while it topples, then on it lying on the ground.
     */
    @Test
    void testStandOnToppledPillar()
    {
        final PushCratesExample example = new PushCratesExample();
        boolean ridden = false;

        for (int s = 0; s < 3 * RATE; s++)
        {
            example.step();
            ridden |= example.isHeroGrounded() && example.getHero().getY() > 1.0;
        }

        assertTrue(ridden, "Never stood on the leaning pillar");
        assertEquals(270.0, example.getPillarAngle(), 1.0);
        assertTrue(example.isHeroGrounded());
        assertEquals(example.getPillarTop(), example.getHero().getY(), REST);
        assertEquals(0.5, example.getPillarTop(), 2 * REST);
    }

    /**
     * Walking right, the character pushes the crate at its own speed until the crate meets the heavy crate, which does
     * not move: both crates stop, and so does the character, against the first one, its velocity zero at each step.
     */
    @Test
    void testPushUntilHeavyCrate()
    {
        final PushCratesExample example = new PushCratesExample();
        for (int s = 0; s < 2 * RATE; s++)
        {
            example.step();
        }
        example.setWalkSpeed(WALK);
        boolean pushed = false;
        int moving = 0;

        for (int s = 0; s < 8 * RATE; s++)
        {
            final double before = example.getCrate().getX();
            example.step();
            pushed |= example.getCrate().getX() > before + 0.02 && example.getHeroVelocityX() == WALK;
            if (s >= 6 * RATE && Double.compare(example.getHeroVelocityX(), 0.0) != 0)
            {
                moving++;
            }
        }

        assertTrue(pushed, "Never pushed the crate at walking speed");
        assertEquals(0, moving, "Steps where the character moved against the held crate");
        assertEquals(PushCratesExample.HEAVY_X - 1.0, example.getCrate().getX(), REST);
        assertEquals(PushCratesExample.HEAVY_X, example.getHeavyCrate().getX(), REST);
        assertEquals(0.0, example.getHeroVelocityX());
        assertEquals(example.getCrate().getX() - 0.75, example.getHero().getX(), REST);
        assertTrue(example.isHeroGrounded());
    }
}
