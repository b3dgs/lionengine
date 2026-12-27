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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of {@link Transformable} and {@link Transformable#TYPE}.
 */
final class TransformableTest
{
    /**
     * A new instance has every field at zero; the setters change only their fields.
     */
    @Test
    void testFields()
    {
        final Transformable transformable = Transformable.TYPE.create();
        assertState(transformable, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0);

        transformable.setPosition(1.5, -2.5);
        assertState(transformable, 1.5, -2.5, 0.0, 0.0, 0.0, 0.0);
        transformable.setSize(2.0, 3.0);
        assertState(transformable, 1.5, -2.5, 2.0, 3.0, 0.0, 0.0);
        transformable.setPreviousPosition(-1.0, 4.0);
        assertState(transformable, 1.5, -2.5, 2.0, 3.0, -1.0, 4.0);
    }

    /**
     * A size that is negative or not finite is refused, on each side, and changes nothing.
     *
     * @param value The value refused.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        -1.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testSizeRefused(double value)
    {
        final Transformable transformable = new Transformable();
        transformable.setSize(2.0, 0.0);

        assertThrows(IllegalArgumentException.class, () -> transformable.setSize(value, 1.0));
        assertThrows(IllegalArgumentException.class, () -> transformable.setSize(1.0, value));
        assertState(transformable, 0.0, 0.0, 2.0, 0.0, 0.0, 0.0);
    }

    /**
     * The capture copies the position into the previous position; the translation moves the position only.
     */
    @Test
    void testCaptureAndTranslate()
    {
        final Transformable transformable = new Transformable();
        transformable.setPosition(1.0, 2.0);
        transformable.capture();
        transformable.translate(0.5, -0.25);

        assertState(transformable, 1.5, 1.75, 0.0, 0.0, 1.0, 2.0);
    }

    /**
     * The reset gives back the state of a new instance; each creation is a new instance.
     */
    @Test
    void testReset()
    {
        final Transformable transformable = Transformable.TYPE.create();
        transformable.setPosition(1.0, 2.0);
        transformable.setSize(3.0, 4.0);
        transformable.setPreviousPosition(5.0, 6.0);
        Transformable.TYPE.reset(transformable);

        assertState(transformable, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
        assertNotSame(transformable, Transformable.TYPE.create());
    }

    /**
     * Checks every field.
     *
     * @param transformable The trait.
     * @param x The expected horizontal position.
     * @param y The expected vertical position.
     * @param width The expected width.
     * @param height The expected height.
     * @param previousX The expected previous horizontal position.
     * @param previousY The expected previous vertical position.
     */
    static void assertState(Transformable transformable,
                            double x,
                            double y,
                            double width,
                            double height,
                            double previousX,
                            double previousY)
    {
        assertEquals(x, transformable.getX());
        assertEquals(y, transformable.getY());
        assertEquals(width, transformable.getWidth());
        assertEquals(height, transformable.getHeight());
        assertEquals(previousX, transformable.getPreviousX());
        assertEquals(previousY, transformable.getPreviousY());
    }

    /**
     * A placed object is at its place at the start and at the end of the step, wherever it was.
     */
    @Test
    void testPlace()
    {
        final Transformable transformable = new Transformable();
        transformable.setPosition(1.0, 2.0);

        transformable.place(-3.5, 4.25);

        assertEquals(-3.5, transformable.getX());
        assertEquals(4.25, transformable.getY());
        assertEquals(-3.5, transformable.getPreviousX());
        assertEquals(4.25, transformable.getPreviousY());
    }

    /**
     * The position of a frame is exactly the previous one at {@code 0} and the current one at {@code 1}, and between
     * them otherwise, for values whose difference rounds.
     */
    @Test
    void testInterpolated()
    {
        final Transformable transformable = new Transformable();
        transformable.place(0.1, -1.0E16);
        transformable.setPosition(1.0E16, 0.3);

        assertEquals(0.1, transformable.getX(0.0));
        assertEquals(-1.0E16, transformable.getY(0.0));
        assertEquals(1.0E16, transformable.getX(1.0));
        assertEquals(0.3, transformable.getY(1.0));

        transformable.place(2.0, 4.0);
        transformable.setPosition(3.0, 0.0);

        assertEquals(2.25, transformable.getX(0.25));
        assertEquals(3.0, transformable.getY(0.25));
    }

    /**
     * A position that is not finite is refused, and nothing is changed.
     */
    @Test
    void testNotFinite()
    {
        final Transformable transformable = new Transformable();
        transformable.place(1.0, 2.0);

        assertThrows(IllegalArgumentException.class, () -> transformable.setPosition(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> transformable.setPosition(0.0, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> transformable.place(Double.NEGATIVE_INFINITY, 0.0));
        assertThrows(IllegalArgumentException.class, () -> transformable.setPreviousPosition(Double.NaN, 3.0));
        assertThrows(IllegalArgumentException.class,
                     () -> transformable.setPreviousPosition(3.0, Double.NEGATIVE_INFINITY));

        assertEquals(1.0, transformable.getX());
        assertEquals(2.0, transformable.getY());
        assertEquals(1.0, transformable.getPreviousX());
        assertEquals(2.0, transformable.getPreviousY());
    }
}
