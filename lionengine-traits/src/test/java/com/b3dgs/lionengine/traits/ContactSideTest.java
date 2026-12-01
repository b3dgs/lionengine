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
package com.b3dgs.lionengine.traits;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of {@link ContactSide}: each side from the previous boxes, the tolerance, the corner counted as a landing,
 * the offsets, and the refused arguments (REQ-STD-013, ADR-0135).
 */
final class ContactSideTest
{
    /**
     * Creates the test.
     */
    ContactSideTest()
    {
        super();
    }

    /**
     * Returns a position, the previous one given, the current one moved by a step.
     *
     * @param x The previous center X, in meters.
     * @param y The previous center Y, in meters.
     * @return The position.
     */
    private static Transformable at(double x, double y)
    {
        final Transformable transformable = new Transformable();
        transformable.setPreviousPosition(x, y);
        transformable.setPosition(x + 0.3, y - 0.3);
        return transformable;
    }

    /**
     * Returns a box of one meter.
     *
     * @return The box.
     */
    private static Collidable box()
    {
        final Collidable collidable = new Collidable();
        collidable.setSize(1.0, 1.0);
        return collidable;
    }

    /**
     * The side of the first object from the previous boxes, the second one at {@code (0, 0)}.
     *
     * @param x The previous center X of the first object.
     * @param y The previous center Y of the first object.
     * @param tolerance The tolerance.
     * @param expected The side.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.0, 1.0, 0.0, ABOVE",
        "0.0, 0.9, 0.0, INSIDE",
        "0.0, 0.8, 0.25, ABOVE",
        "0.0, -1.0, 0.0, BELOW",
        "-1.0, 0.0, 0.0, LEFT",
        "1.0, 0.5, 0.0, RIGHT",
        "1.0, 1.0, 0.0, ABOVE",
        "-1.0, -1.0, 0.0, BELOW",
        "0.5, 0.5, 0.0, INSIDE",
        "0.8, 0.0, 0.25, RIGHT"
    })
    void testSides(double x, double y, double tolerance, ContactSide expected)
    {
        assertSame(expected, ContactSide.of(at(x, y), box(), at(0.0, 0.0), box(), tolerance));
    }

    /**
     * The offsets of the boxes count.
     */
    @Test
    void testOffsets()
    {
        final Collidable lifted = box();
        lifted.setOffset(0.0, 0.5);

        assertSame(ContactSide.INSIDE, ContactSide.of(at(0.0, 1.0), box(), at(0.0, 0.0), lifted, 0.0));
        assertSame(ContactSide.ABOVE, ContactSide.of(at(0.0, 1.5), box(), at(0.0, 0.0), lifted, 0.0));
    }

    /**
     * A {@code null} argument and a negative or not finite tolerance are refused.
     *
     * @param tolerance The tolerance.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        -0.1, Double.NaN, Double.POSITIVE_INFINITY
    })
    void testRefused(double tolerance)
    {
        final Transformable position = at(0.0, 0.0);
        final Collidable collidable = box();
        assertThrows(IllegalArgumentException.class,
                     () -> ContactSide.of(position, collidable, position, collidable, tolerance));
        assertThrows(IllegalArgumentException.class, () -> ContactSide.of(null, collidable, position, collidable, 0.0));
        assertThrows(IllegalArgumentException.class, () -> ContactSide.of(position, null, position, collidable, 0.0));
        assertThrows(IllegalArgumentException.class, () -> ContactSide.of(position, collidable, null, collidable, 0.0));
        assertThrows(IllegalArgumentException.class, () -> ContactSide.of(position, collidable, position, null, 0.0));
    }
}
