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

package com.b3dgs.lionengine.examples.physics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.physics.OrientedBox;

/**
 * Tests of {@link LineOfSightExample}: the view stopped by the pillar, the ball stopped by the walls
 * (REQ-PHYS-002, REQ-DOC-001, ADR-0210).
 */
final class LineOfSightExampleTest
{
    /** Tolerance of a computed value. */
    private static final double EPSILON = 1e-9;

    /**
     * Creates the test.
     */
    LineOfSightExampleTest()
    {
        super();
    }

    /**
     * The guard sees a target in the open and not one behind the pillar, whose left side stops the view.
     */
    @Test
    void testSees()
    {
        final LineOfSightExample room = new LineOfSightExample();

        assertTrue(room.sees(1.5, 2.5, 3.5, 2.5));
        assertTrue(room.sees(1.5, 1.5, 8.5, 1.5));
        assertFalse(room.sees(1.5, 2.5, 6.5, 2.5));
        assertEquals(4.0, room.getHit().getX());
        assertEquals(2.5, room.getHit().getY());
        assertEquals(-1.0, room.getHit().getNormalX());
        assertEquals(4.5, room.getWall().getX());
        assertEquals(2.5, room.getWall().getY());
        assertFalse(room.sees(1.5, 1.5, 6.5, 4.5));
        assertEquals(4.5, room.getWall().getX());
    }

    /**
     * A door across the way hides the target; opened along the view, or past its end, it does not.
     */
    @Test
    void testSeesPast()
    {
        final LineOfSightExample room = new LineOfSightExample();
        final OrientedBox door = new OrientedBox(5.0, 1.5, 0.5, 0.05, 90.0);

        assertFalse(room.seesPast(1.5, 1.5, 8.5, 1.5, door));
        assertEquals(4.95, room.getHit().getX(), EPSILON);
        door.setPose(5.0, 1.2, 0.0);
        assertTrue(room.seesPast(1.5, 1.5, 8.5, 1.5, door));
        door.setPose(5.0, 1.2, 60.0);
        assertFalse(room.seesPast(1.5, 1.5, 8.5, 1.5, door));
        assertFalse(room.seesPast(1.5, 2.5, 6.5, 2.5, door));
    }

    /**
     * A ball thrown 30 meters in one step stops against the right wall, its edge touching it; thrown up through the
     * pillar column, it stops under the pillar.
     */
    @Test
    void testThrowBall()
    {
        final LineOfSightExample room = new LineOfSightExample();

        assertTrue(room.throwBall(1.5, 1.5, 30.0, 0.0));
        assertEquals(9.0 - LineOfSightExample.BALL_RADIUS, room.getHit().getX(), EPSILON);
        assertEquals((8.75 - 1.5) / 30.0, room.getHit().getFraction(), EPSILON);
        assertEquals(-1.0, room.getHit().getNormalX(), EPSILON);
        assertEquals(9.5, room.getWall().getX());

        assertTrue(room.throwBall(4.5, 1.25, 0.0, 30.0));
        assertEquals(2.0 - LineOfSightExample.BALL_RADIUS, room.getHit().getY(), EPSILON);
        assertEquals(-1.0, room.getHit().getNormalY(), EPSILON);
        assertEquals(2.5, room.getWall().getY());

        assertFalse(room.throwBall(1.5, 1.5, 3.0, 0.0));
    }
}
