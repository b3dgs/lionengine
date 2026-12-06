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
package com.b3dgs.lionengine.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.RandomSource;

/**
 * Tests of {@link ParticleRange}: the range of one value, the draws inside the range, the one number consumed per draw,
 * the sequence of a seed and the refused values (REQ-PART-002, ADR-0209).
 */
final class ParticleRangeTest
{
    /** Number of draws. */
    private static final int DRAWS = 1000;
    /** Tolerance of the comparisons. */
    private static final double EPSILON = 1.0e-12;

    /**
     * Creates the test.
     */
    ParticleRangeTest()
    {
        super();
    }

    /**
     * A range of one value has the same minimum and maximum.
     *
     * @param value The value.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        -3.5, 0.0, 0.25, 12.0
    })
    void testOf(double value)
    {
        final ParticleRange range = ParticleRange.of(value);

        assertEquals(value, range.min(), EPSILON);
        assertEquals(value, range.max(), EPSILON);
    }

    /**
     * The draws stay in the range, whatever the seed.
     *
     * @param seed The seed.
     */
    @ParameterizedTest
    @ValueSource(longs =
    {
        0L, 1L, 42L, -7L, 123456789L
    })
    void testDrawInRange(long seed)
    {
        final ParticleRange range = new ParticleRange(-2.0, 5.0);
        final RandomSource random = new RandomSource(seed);

        for (int i = 0; i < DRAWS; i++)
        {
            final double value = range.draw(random);

            assertTrue(value >= range.min() && value <= range.max(), () -> "Out of range: " + value);
        }
    }

    /**
     * A range of one value returns it, but still consumes one number of the source.
     */
    @Test
    void testDrawSingleValueConsumesOne()
    {
        final RandomSource random = new RandomSource(7L);
        final RandomSource expected = new RandomSource(7L);
        expected.nextDouble();

        final double value = ParticleRange.of(3.0).draw(random);

        assertEquals(3.0, value, EPSILON);
        assertEquals(expected.nextDouble(), random.nextDouble(), 0.0);
    }

    /**
     * The same seed gives the same draws.
     */
    @Test
    void testDrawSameSeed()
    {
        final ParticleRange range = new ParticleRange(10.0, 20.0);
        final RandomSource first = new RandomSource(99L);
        final RandomSource second = new RandomSource(99L);

        for (int i = 0; i < DRAWS; i++)
        {
            assertEquals(range.draw(first), range.draw(second), 0.0);
        }
    }

    /**
     * A value that is not finite is refused as a minimum.
     *
     * @param min The minimum.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testRefusedMin(double min)
    {
        assertThrows(IllegalArgumentException.class, () -> new ParticleRange(min, 1.0));
    }

    /**
     * A value that is not finite is refused as a maximum.
     *
     * @param max The maximum.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testRefusedMax(double max)
    {
        assertThrows(IllegalArgumentException.class, () -> new ParticleRange(0.0, max));
    }

    /**
     * A value that is not finite is refused by the range of one value.
     *
     * @param value The value.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.NaN, Double.POSITIVE_INFINITY
    })
    void testRefusedOf(double value)
    {
        assertThrows(IllegalArgumentException.class, () -> ParticleRange.of(value));
    }

    /**
     * A maximum below the minimum is refused.
     */
    @Test
    void testRefusedOrder()
    {
        assertThrows(IllegalArgumentException.class, () -> new ParticleRange(2.0, 1.0));
    }

    /**
     * A {@code null} random source is refused.
     */
    @Test
    void testRefusedNullRandom()
    {
        final ParticleRange range = ParticleRange.of(1.0);

        assertThrows(IllegalArgumentException.class, () -> range.draw(null));
    }
}
