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
package com.b3dgs.lionengine.showcase.hollow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of the pool of short effects: an effect lives as long as its animation, and the oldest is replaced when the
 * pool is full (REQ-DOC-001, ADR-0183).
 */
final class EffectsTest
{
    /** Tolerance of the times, in seconds. */
    private static final double DELTA = 1.0e-9;
    /** Angle of an effect, in degrees. */
    private static final double ANGLE = 30.0;

    /** The effects. */
    private final Effects effects = new Effects();

    /**
     * Creates the test.
     */
    EffectsTest()
    {
        super();
    }

    /**
     * Counts the effects shown.
     *
     * @return The count.
     */
    private int active()
    {
        int count = 0;
        for (int i = 0; i < Effects.COUNT; i++)
        {
            count += effects.isActive(i) ? 1 : 0;
        }
        return count;
    }

    /**
     * An effect keeps what it was given, ages with the steps and ends with its animation, the trail of a swing first.
     */
    @Test
    void testLife()
    {
        assertEquals(0, active());
        effects.add(Effects.SLASH, 1.5, 2.5, ANGLE);
        effects.add(Effects.BLOOD, 3.0, 4.0, 0.0);

        assertTrue(effects.isActive(0));
        assertTrue(effects.isActive(1));
        assertEquals(Effects.SLASH, effects.getType(0));
        assertEquals(Effects.BLOOD, effects.getType(1));
        assertEquals(1.5, effects.getX(0), DELTA);
        assertEquals(2.5, effects.getY(0), DELTA);
        assertEquals(ANGLE, effects.getAngle(0), DELTA);
        assertEquals(0.0, effects.getAge(0), DELTA);

        effects.update(0.1);
        assertEquals(0.1, effects.getAge(0), DELTA);
        assertEquals(2, active());
        effects.update(0.1);
        assertFalse(effects.isActive(0));
        assertTrue(effects.isActive(1));
        effects.update(0.1);
        assertEquals(0, active());
    }

    /**
     * A bone effect lasts as long as a blood one, and the age of an effect that ended no longer moves.
     */
    @Test
    void testDurations()
    {
        effects.add(Effects.BONES, 0.0, 0.0, 0.0);
        effects.update(0.25);
        assertTrue(effects.isActive(0));
        effects.update(0.05);
        assertFalse(effects.isActive(0));
        final double age = effects.getAge(0);
        effects.update(1.0);
        assertEquals(age, effects.getAge(0), DELTA);
    }

    /**
     * Once the pool is full, the oldest effect is replaced by the newest.
     */
    @Test
    void testFull()
    {
        for (int i = 0; i < Effects.COUNT; i++)
        {
            effects.add(Effects.BLOOD, i, 0.0, 0.0);
        }
        assertEquals(Effects.COUNT, active());

        effects.add(Effects.BONES, -1.0, 0.0, 0.0);

        assertEquals(Effects.COUNT, active());
        assertEquals(-1.0, effects.getX(0), DELTA);
        assertEquals(Effects.BONES, effects.getType(0));
        assertEquals(1.0, effects.getX(1), DELTA);
    }

    /**
     * Clearing removes every effect and starts again from the first place of the pool.
     */
    @Test
    void testClear()
    {
        effects.add(Effects.SLASH, 1.0, 1.0, 0.0);
        effects.add(Effects.SLASH, 2.0, 2.0, 0.0);
        effects.clear();
        assertEquals(0, active());

        effects.add(Effects.BLOOD, 5.0, 5.0, 0.0);

        assertTrue(effects.isActive(0));
        assertEquals(5.0, effects.getX(0), DELTA);
        assertEquals(1, active());
    }
}
