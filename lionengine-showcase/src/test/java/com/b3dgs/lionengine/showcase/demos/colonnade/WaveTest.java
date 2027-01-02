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
package com.b3dgs.lionengine.showcase.demos.colonnade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

import org.junit.jupiter.api.Test;

/**
 * Tests the wave of the slow motions of the demo: its values at the quarters of a turn, its period, and how close it
 * stays to a sine (ADR-0304).
 */
final class WaveTest
{
    /** Tolerance of the comparisons. */
    private static final double DELTA = 1.0e-12;

    /**
     * Creates the test.
     */
    WaveTest()
    {
        super();
    }

    /**
     * The wave is {@code 0}, {@code 1}, {@code 0} and {@code -1} at the quarters of a turn.
     */
    @Test
    void testQuarters()
    {
        assertEquals(0.0, Wave.at(0.0), DELTA);
        assertEquals(1.0, Wave.at(0.25), DELTA);
        assertEquals(0.0, Wave.at(0.5), DELTA);
        assertEquals(-1.0, Wave.at(0.75), DELTA);
    }

    /**
     * The wave repeats at each turn, for negative angles too.
     */
    @Test
    void testPeriod()
    {
        assertEquals(Wave.at(0.125), Wave.at(7.125), DELTA);
        assertEquals(Wave.at(0.875), Wave.at(-0.125), DELTA);
        assertEquals(-Wave.at(0.125), Wave.at(-0.125), DELTA);
    }

    /**
     * The wave stays within its range and close to a sine.
     */
    @Test
    void testCloseToSine()
    {
        for (int i = 0; i <= 1000; i++)
        {
            final double turns = i / 1000.0;
            final double value = Wave.at(turns);

            assertTrue(value >= -1.0 && value <= 1.0);
            assertEquals(Math.sin(turns * Math.PI * 2.0), value, 0.06);
        }
    }

    /**
     * The class holds a function only.
     *
     * @throws NoSuchMethodException If the constructor is missing.
     */
    @Test
    void testNoInstance() throws NoSuchMethodException
    {
        final Constructor<Wave> constructor = Wave.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final InvocationTargetException exception = assertThrows(InvocationTargetException.class,
                                                                 constructor::newInstance);
        assertInstanceOf(UnsupportedOperationException.class, exception.getCause());
    }
}
