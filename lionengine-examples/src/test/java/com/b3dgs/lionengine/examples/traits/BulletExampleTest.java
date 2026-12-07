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
package com.b3dgs.lionengine.examples.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;

/**
 * Tests of {@link BulletExample}.
 */
final class BulletExampleTest
{
    /**
     * The swept shot hits its target (an enter at the second step, an exit at the third) and stops against the wall at
     * the third step, touching it; the plain shot misses its target and goes through the wall.
     */
    @Test
    void testShots()
    {
        final BulletExample range = new BulletExample();

        range.step();
        assertEquals(0, range.getSweptHits());

        range.step();
        assertEquals(1, range.getSweptHits());
        assertEquals(0, range.getSweptExits());

        range.step();
        assertEquals(1, range.getSweptExits());
        final double stop = range.getSweptX();
        assertEquals(BulletExample.WALL_LEFT - BulletExample.SHOT_SIZE / 2.0, stop, 1.0E-12);
        assertTrue(stop + BulletExample.SHOT_SIZE / 2.0 <= BulletExample.WALL_LEFT);
        assertEquals(0.0, range.getSweptVelocity());
        assertEquals(1, range.getWallContacts());

        range.step();
        assertEquals(stop, range.getSweptX());
        assertEquals(1, range.getWallContacts());
        assertEquals(0, range.getPlainHits());
        assertEquals(40.0, range.getPlainX(), 1.0E-9);
    }

    /**
     * The run logs the shots and ends with the swept shot against the wall and the plain one beyond it.
     */
    @Test
    void testRun()
    {
        final BulletExample range = BulletExample.run(new Log());

        assertEquals(1, range.getSweptHits());
        assertEquals(BulletExample.WALL_LEFT - BulletExample.SHOT_SIZE / 2.0, range.getSweptX(), 1.0E-12);
        assertEquals(0, range.getPlainHits());
        assertEquals(BulletExample.SHOT_SPEED * BulletExample.STEPS * BulletExample.STEP_SECONDS,
                     range.getPlainX(),
                     1.0E-9);
    }
}
