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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link TileSides} and {@link SidedBox} (REQ-MAP-021, ADR-0423).
 */
final class TileSidesTest
{
    /**
     * Creates the test.
     */
    TileSidesTest()
    {
        super();
    }

    /**
     * The four sides are four bits, the valid masks those of these bits only.
     */
    @Test
    void testMasks()
    {
        assertEquals(TileSides.ALL, TileSides.LEFT + TileSides.RIGHT + TileSides.TOP + TileSides.BOTTOM);
        assertTrue(TileSides.isValid(TileSides.NONE));
        assertTrue(TileSides.isValid(TileSides.ALL));
        assertFalse(TileSides.isValid(TileSides.ALL + 1));
        assertFalse(TileSides.isValid(-1));
    }

    /**
     * The horizontal flip swaps the left and the right sides and keeps the others.
     */
    @Test
    void testFlip()
    {
        assertEquals(TileSides.RIGHT, TileSides.flipHorizontal(TileSides.LEFT));
        assertEquals(TileSides.LEFT, TileSides.flipHorizontal(TileSides.RIGHT));
        assertEquals(TileSides.ALL, TileSides.flipHorizontal(TileSides.ALL));
        assertEquals(TileSides.TOP | TileSides.RIGHT, TileSides.flipHorizontal(TileSides.TOP | TileSides.LEFT));
        assertEquals(TileSides.BOTTOM, TileSides.flipHorizontal(TileSides.BOTTOM));
        assertEquals(TileSides.NONE, TileSides.flipHorizontal(TileSides.NONE));
    }

    /**
     * The class cannot be instantiated.
     *
     * @throws ReflectiveOperationException If the constructor cannot be reached.
     */
    @Test
    void testConstructor() throws ReflectiveOperationException
    {
        final Constructor<TileSides> constructor = TileSides.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final InvocationTargetException exception = assertThrows(InvocationTargetException.class,
                                                                 constructor::newInstance);
        assertTrue(exception.getCause() instanceof UnsupportedOperationException);
    }

    /**
     * A sided box has the bounds of a {@link Box} of the same place, its sides, and is copied and written into a box.
     */
    @Test
    void testSidedBox()
    {
        final SidedBox box = new SidedBox(2.5, 1.5, 1.0, 2.0, TileSides.LEFT | TileSides.TOP);

        assertEquals(2.0, box.getMinX());
        assertEquals(3.0, box.getMaxX());
        assertEquals(0.5, box.getMinY());
        assertEquals(2.5, box.getMaxY());
        assertEquals(1.0, box.getWidth());
        assertEquals(2.0, box.getHeight());
        assertTrue(box.has(TileSides.LEFT));
        assertTrue(box.has(TileSides.LEFT | TileSides.TOP));
        assertFalse(box.has(TileSides.RIGHT));
        assertFalse(box.has(TileSides.LEFT | TileSides.RIGHT));
        final SidedBox copy = new SidedBox();
        assertEquals(TileSides.NONE, copy.getSides());
        copy.set(box);
        assertEquals(box.toString(), copy.toString());
        final Box written = new Box();
        box.toBox(written);
        assertEquals(2.5, written.getX());
        assertEquals(1.5, written.getY());
        assertEquals(1.0, written.getWidth());
        assertEquals(2.0, written.getHeight());
        assertEquals("SidedBox[x=2.5, y=1.5, width=1.0, height=2.0, sides=5]", box.toString());
    }

    /**
     * The overlap of a sided box is the strict one of {@link Box}.
     */
    @Test
    void testOverlaps()
    {
        final SidedBox box = new SidedBox(0.5, 0.5, 1.0, 1.0, TileSides.BOTTOM);

        assertTrue(box.overlaps(new Box(0.5, 0.5, 0.1, 0.1)));
        assertFalse(box.overlaps(new Box(1.5, 0.5, 1.0, 1.0)));
        assertFalse(box.overlaps(new Box(0.5, 1.5, 1.0, 1.0)));
        assertTrue(box.overlaps(new Box(1.5, 0.5, 1.000001, 1.0)));
    }

    /**
     * A center not finite, a size negative or not finite, sides outside the mask and {@code null} arguments are
     * refused, the box left unchanged.
     */
    @Test
    void testInvalid()
    {
        final SidedBox box = new SidedBox(1.0, 2.0, 3.0, 4.0, TileSides.RIGHT);
        final Box area = null;

        assertThrows(IllegalArgumentException.class, () -> box.set(Double.NaN, 0.0, 1.0, 1.0, 0));
        assertThrows(IllegalArgumentException.class, () -> box.set(0.0, Double.POSITIVE_INFINITY, 1.0, 1.0, 0));
        assertThrows(IllegalArgumentException.class, () -> box.set(0.0, 0.0, -1.0, 1.0, 0));
        assertThrows(IllegalArgumentException.class, () -> box.set(0.0, 0.0, 1.0, Double.NaN, 0));
        assertEquals("Sides are not a mask of TileSides: 16",
                     assertThrows(IllegalArgumentException.class, () -> box.set(0.0, 0.0, 1.0, 1.0, 16)).getMessage());
        assertThrows(IllegalArgumentException.class, () -> new SidedBox(0.0, 0.0, 1.0, 1.0, -1));
        assertThrows(IllegalArgumentException.class, () -> box.set(null));
        assertThrows(IllegalArgumentException.class, () -> box.overlaps(area));
        assertThrows(IllegalArgumentException.class, () -> box.toBox(null));
        assertEquals(1.0, box.getX());
        assertEquals(2.0, box.getY());
        assertEquals(3.0, box.getWidth());
        assertEquals(4.0, box.getHeight());
        assertEquals(TileSides.RIGHT, box.getSides());
    }
}
