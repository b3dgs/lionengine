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
 * Tests of {@link PlankCoverExample}: the plank hides the intruder until it falls, and the shot stops at the wall
 * (REQ-DYN-001, REQ-STD-015, REQ-DOC-001, ADR-0476).
 */
final class PlankCoverExampleTest
{
    /** Steps that let the plank fall. */
    private static final int FALL = 120;
    /** Tolerance of a contact, in meters: the slop of the solver. */
    private static final double SLOP = 0.02;

    /** The example. */
    private final PlankCoverExample cover = new PlankCoverExample();

    /**
     * Creates the test.
     */
    PlankCoverExampleTest()
    {
        super();
    }

    /**
     * The guard sees the plank, a rigid body, then the intruder, an object, once the plank lies on the ground.
     */
    @Test
    void testLook()
    {
        assertEquals(cover.getPlank(), cover.look());
        assertEquals(PlankCoverExample.PLANK_X - PlankCoverExample.HALF_THICKNESS, cover.getHit().getX(), SLOP);
        assertEquals(-1.0, cover.getHit().getNormalX(), SLOP);

        cover.push();
        for (int i = 0; i < FALL; i++)
        {
            cover.step();
        }

        assertEquals(cover.getIntruder(), cover.look());
        cover.getPosition(cover.getIntruder()).setPosition(PlankCoverExample.INTRUDER_X, -10.0);
        cover.step();
        assertEquals(cover.getWall(), cover.look());
        assertEquals(PlankCoverExample.WALL_X - PlankCoverExample.HALF_THICKNESS, cover.getHit().getX(), SLOP);
    }

    /**
     * A ball that moves two meters per step does not cross a wall of ten centimeters.
     */
    @Test
    void testShoot()
    {
        final long ball = cover.shoot();
        double farthest = 0.0;
        for (int i = 0; i < FALL; i++)
        {
            cover.step();
            farthest = Math.max(farthest, cover.getPosition(ball).getX());
        }

        final double contact = PlankCoverExample.WALL_X
                               - PlankCoverExample.HALF_THICKNESS
                               - PlankCoverExample.SHOT_RADIUS;
        assertEquals(contact, farthest, SLOP);
        assertTrue(cover.getPosition(ball).getX() < PlankCoverExample.WALL_X);
    }
}
