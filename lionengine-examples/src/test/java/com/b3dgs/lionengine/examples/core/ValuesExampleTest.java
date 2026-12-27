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
package com.b3dgs.lionengine.examples.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Runs {@link ValuesExample}: the gauge reaches the life of the hero and stops on it, its color follows, and the cloud
 * stays in the sky (REQ-DOC-001).
 */
final class ValuesExampleTest
{
    /** Tolerance of a position. */
    private static final double EPSILON = 1.0e-9;

    /**
     * Creates the test.
     */
    ValuesExampleTest()
    {
        super();
    }

    /**
     * A hit makes the gauge go down step by step, drawn between two steps, onto the life exactly.
     */
    @Test
    void testGauge()
    {
        final ValuesExample game = new ValuesExample();
        assertEquals(0xFF000000 | ValuesExample.FULL, game.getColor(1.0));

        game.setLife(0.25);
        game.update();
        assertEquals(1.0, game.getGauge(0.0));
        assertEquals(0.995, game.getGauge(0.5), EPSILON);
        assertEquals(0.99, game.getGauge(1.0), EPSILON);
        for (int i = 0; i < 100; i++)
        {
            game.update();
        }
        assertEquals(0.25, game.getGauge(0.5));

        game.setLife(0.0);
        for (int i = 0; i < 100; i++)
        {
            game.update();
        }
        assertEquals(0xFF000000 | ValuesExample.EMPTY, game.getColor(1.0));
    }

    /**
     * The cloud leaves by the left of the sky and comes back by its right.
     */
    @Test
    void testCloud()
    {
        final ValuesExample game = new ValuesExample();
        game.update();
        assertEquals(ValuesExample.SKY - 0.5, game.getCloud(), EPSILON);
        for (int i = 0; i < 10_000; i++)
        {
            game.update();
            assertTrue(game.getCloud() >= 0.0 && game.getCloud() < ValuesExample.SKY);
        }
    }
}
