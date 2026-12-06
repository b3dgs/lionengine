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

package com.b3dgs.lionengine.physics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests of {@link RayHit}: default values, setting, copying and validation (REQ-PHYS-002, ADR-0210).
 */
final class RayHitTest
{
    /**
     * A new hit is at the fraction zero, at the origin with a zero normal.
     */
    @Test
    void testDefault()
    {
        final RayHit hit = new RayHit();

        assertEquals(0.0, hit.getFraction());
        assertEquals(0.0, hit.getX());
        assertEquals(0.0, hit.getY());
        assertEquals(0.0, hit.getNormalX());
        assertEquals(0.0, hit.getNormalY());
    }

    /**
     * Setting and copying keep the values.
     */
    @Test
    void testSet()
    {
        final RayHit hit = new RayHit();
        hit.set(0.25, 1.0, -2.0, 0.0, -1.0);
        final RayHit copy = new RayHit();
        copy.set(hit);

        assertEquals(0.25, copy.getFraction());
        assertEquals(1.0, copy.getX());
        assertEquals(-2.0, copy.getY());
        assertEquals(0.0, copy.getNormalX());
        assertEquals(-1.0, copy.getNormalY());
        assertEquals("RayHit[fraction=0.25, x=1.0, y=-2.0, normalX=0.0, normalY=-1.0]", copy.toString());
    }

    /**
     * A fraction outside [0, 1] and values that are not finite are refused, the hit unchanged.
     *
     * @param fraction The fraction.
     * @param x The point X.
     * @param y The point Y.
     * @param normalX The normal X.
     * @param normalY The normal Y.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-0.1, 0, 0, 0, 0", "1.1, 0, 0, 0, 0", "NaN, 0, 0, 0, 0", "0.5, Infinity, 0, 0, 0", "0.5, 0, NaN, 0, 0",
        "0.5, 0, 0, NaN, 0", "0.5, 0, 0, 0, -Infinity"
    })
    void testRefused(double fraction, double x, double y, double normalX, double normalY)
    {
        final RayHit hit = new RayHit();
        hit.set(1.0, 2.0, 3.0, 1.0, 0.0);

        assertThrows(IllegalArgumentException.class, () -> hit.set(fraction, x, y, normalX, normalY));
        assertEquals(1.0, hit.getFraction());
        assertEquals(2.0, hit.getX());
        assertEquals(3.0, hit.getY());
        assertEquals(1.0, hit.getNormalX());
        assertEquals(0.0, hit.getNormalY());
    }

    /**
     * A {@code null} hit to copy is refused.
     */
    @Test
    void testNull()
    {
        final RayHit hit = new RayHit();

        assertThrows(IllegalArgumentException.class, () -> hit.set(null));
    }
}
