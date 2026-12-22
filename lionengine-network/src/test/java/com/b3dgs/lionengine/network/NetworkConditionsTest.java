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
package com.b3dgs.lionengine.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link NetworkConditions} and {@link ControllableNetworkTime}: accepted and refused values (REQ-NET-002,
 * REQ-NET-017, ADR-0101).
 */
final class NetworkConditionsTest
{
    /**
     * Durations from {@code 0} and probabilities at both ends are kept.
     */
    @Test
    void testAccepted()
    {
        final NetworkConditions conditions = new NetworkConditions(0.1, 0.0, 1.0, 0.0, 0.5, -3L);

        assertEquals(0.1, conditions.latency(), 0.0);
        assertEquals(0.0, conditions.jitter(), 0.0);
        assertEquals(1.0, conditions.loss(), 0.0);
        assertEquals(0.0, conditions.duplication(), 0.0);
        assertEquals(0.5, conditions.reordering(), 0.0);
        assertEquals(-3L, conditions.seed());
    }

    /**
     * A negative or non-finite duration is refused, as latency and as jitter.
     *
     * @param value The duration.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        -0.001, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testDurationRefused(double value)
    {
        assertThrows(IllegalArgumentException.class, () -> new NetworkConditions(value, 0.0, 0.0, 0.0, 0.0, 0L));
        assertThrows(IllegalArgumentException.class, () -> new NetworkConditions(0.0, value, 0.0, 0.0, 0.0, 0L));
    }

    /**
     * A probability out of {@code [0, 1]} or NaN is refused, as loss, duplication and reordering.
     *
     * @param value The probability.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        -0.001, 1.001, Double.NaN, Double.POSITIVE_INFINITY
    })
    void testRatioRefused(double value)
    {
        assertThrows(IllegalArgumentException.class, () -> new NetworkConditions(0.0, 0.0, value, 0.0, 0.0, 0L));
        assertThrows(IllegalArgumentException.class, () -> new NetworkConditions(0.0, 0.0, 0.0, value, 0.0, 0L));
        assertThrows(IllegalArgumentException.class, () -> new NetworkConditions(0.0, 0.0, 0.0, 0.0, value, 0L));
    }

    /**
     * The controllable time starts where asked, moves forward only, in nanoseconds or seconds, and may wrap.
     */
    @Test
    void testControllableTime()
    {
        final ControllableNetworkTime time = new ControllableNetworkTime(Long.MAX_VALUE);
        assertEquals(Long.MAX_VALUE, time.nanoTime());

        time.advance(1L);
        assertEquals(Long.MIN_VALUE, time.nanoTime());
        time.advanceSeconds(0.5);
        assertEquals(Long.MIN_VALUE + 500_000_000L, time.nanoTime());
        assertEquals(0L, new ControllableNetworkTime().nanoTime());
        assertThrows(IllegalArgumentException.class, () -> time.advance(-1L));
    }

    /**
     * Each copy changes the values it names and keeps the others.
     */
    @Test
    void testCopies()
    {
        final NetworkConditions conditions = NetworkConditions.PERFECT.withLatency(0.05, 0.01)
                                                                      .withLoss(0.1)
                                                                      .withDuplication(0.2)
                                                                      .withReordering(0.3)
                                                                      .withSeed(42L);

        assertEquals(new NetworkConditions(0.05, 0.01, 0.1, 0.2, 0.3, 42L), conditions);
        assertEquals(0.0, NetworkConditions.PERFECT.latency());
        assertEquals(0.0, NetworkConditions.PERFECT.jitter());
        assertEquals(0.0, NetworkConditions.PERFECT.loss());
        assertEquals(0.0, NetworkConditions.PERFECT.duplication());
        assertEquals(0.0, NetworkConditions.PERFECT.reordering());
        assertEquals(0L, NetworkConditions.PERFECT.seed());
        assertThrows(IllegalArgumentException.class, () -> conditions.withLatency(-1.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> conditions.withLoss(2.0));
        assertThrows(IllegalArgumentException.class, () -> conditions.withDuplication(2.0));
        assertThrows(IllegalArgumentException.class, () -> conditions.withReordering(2.0));
    }
}
