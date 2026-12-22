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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.physics.Box;

/**
 * Tests of {@link Collidable}: reset state, accessors, validation, the circle shape, the layer and mask rule and the
 * world box (REQ-STD-005, REQ-STD-010, REQ-STD-014, ADR-0030, ADR-0034, ADR-0082, ADR-0210).
 */
final class CollidableTest
{
    /**
     * A new or reset collidable has a box of size zero on the position, the default layer, every mask layer, is
     * neither a trigger nor swept, and has no role.
     */
    @Test
    void testResetState()
    {
        final Collidable collidable = Collidable.TYPE.create();
        assertReset(collidable);
        collidable.setSize(1.0, 2.0);
        collidable.setOffset(0.5, -0.5);
        collidable.setLayer(4);
        collidable.setMask(2);
        collidable.setTrigger(true);
        collidable.setSwept(true);
        collidable.setRole(CollisionRole.SOLID);
        collidable.setRadius(0.75);
        collidable.setSize(1.0, 2.0);

        assertFalse(collidable.isCircle());
        assertEquals(0.0, collidable.getRadius());
        assertEquals(1.0, collidable.getWidth());
        assertEquals(2.0, collidable.getHeight());
        assertEquals(0.5, collidable.getOffsetX());
        assertEquals(-0.5, collidable.getOffsetY());
        assertEquals(4, collidable.getLayer());
        assertEquals(2, collidable.getMask());
        assertTrue(collidable.isTrigger());
        assertTrue(collidable.isSwept());
        assertEquals(CollisionRole.SOLID, collidable.getRole());

        Collidable.TYPE.reset(collidable);

        assertReset(collidable);
        assertReset(new Collidable());

        collidable.setRadius(0.5);
        Collidable.TYPE.reset(collidable);

        assertReset(collidable);
    }

    /**
     * A radius makes a circle whose width and height are twice the radius; a size makes a box again; the offset and
     * the other fields are kept.
     */
    @Test
    void testCircle()
    {
        final Collidable collidable = new Collidable();
        collidable.setOffset(0.5, -0.25);
        collidable.setLayer(4);

        collidable.setRadius(0.75);

        assertTrue(collidable.isCircle());
        assertEquals(0.75, collidable.getRadius());
        assertEquals(1.5, collidable.getWidth());
        assertEquals(1.5, collidable.getHeight());
        assertEquals(0.5, collidable.getOffsetX());
        assertEquals(4, collidable.getLayer());

        collidable.setRadius(0.0);

        assertTrue(collidable.isCircle());
        assertEquals(0.0, collidable.getWidth());

        collidable.setSize(1.0, 2.0);

        assertFalse(collidable.isCircle());
        assertEquals(0.0, collidable.getRadius());
        assertEquals(1.0, collidable.getWidth());
        assertEquals(2.0, collidable.getHeight());
    }

    /**
     * A radius negative or not finite, or whose double is not finite, is refused and leaves the shape unchanged.
     *
     * @param radius The radius.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-1", "-0.001", "NaN", "Infinity", "1.7976931348623157E308"
    })
    void testInvalidRadius(double radius)
    {
        final Collidable collidable = new Collidable();
        collidable.setSize(3.0, 4.0);

        assertThrows(IllegalArgumentException.class, () -> collidable.setRadius(radius));
        assertFalse(collidable.isCircle());
        assertEquals(3.0, collidable.getWidth());
        assertEquals(4.0, collidable.getHeight());

        collidable.setRadius(1.0);

        assertThrows(IllegalArgumentException.class, () -> collidable.setRadius(radius));
        assertTrue(collidable.isCircle());
        assertEquals(1.0, collidable.getRadius());
        assertEquals(2.0, collidable.getWidth());
    }

    /**
     * The factory reads a radius instead of a width and a height, and makes a circle.
     */
    @Test
    void testFactoryCircle()
    {
        final String text = "{\"radius\": 0.5, \"offsetY\": 0.25}";
        final Configuration parameters = new Configuration(new JsonReader().read(text, "test").asObject());
        final Collidable collidable = new Collidable();

        Collidable.FACTORY.read(parameters).initialize(collidable);

        assertTrue(collidable.isCircle());
        assertEquals(0.5, collidable.getRadius());
        assertEquals(1.0, collidable.getWidth());
        assertEquals(0.25, collidable.getOffsetY());
    }

    /**
     * A size negative or not finite, or an offset not finite, is refused and leaves the value unchanged.
     *
     * @param first The first value.
     * @param second The second value.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-1, 1", "1, -0.5", "NaN, 1", "1, NaN", "Infinity, 1", "1, Infinity"
    })
    void testInvalidSize(double first, double second)
    {
        final Collidable collidable = new Collidable();
        collidable.setSize(3.0, 4.0);

        assertThrows(IllegalArgumentException.class, () -> collidable.setSize(first, second));
        assertEquals(3.0, collidable.getWidth());
        assertEquals(4.0, collidable.getHeight());
    }

    /**
     * An offset not finite is refused and leaves the offset unchanged.
     *
     * @param first The first value.
     * @param second The second value.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "NaN, 0", "0, NaN", "Infinity, 0", "0, -Infinity"
    })
    void testInvalidOffset(double first, double second)
    {
        final Collidable collidable = new Collidable();
        collidable.setOffset(1.0, 2.0);

        assertThrows(IllegalArgumentException.class, () -> collidable.setOffset(first, second));
        assertEquals(1.0, collidable.getOffsetX());
        assertEquals(2.0, collidable.getOffsetY());
    }

    /**
     * Two collidables accept each other only if each mask includes the other's layer, the same in both directions.
     *
     * @param layerA The first layer.
     * @param maskA The first mask.
     * @param layerB The second layer.
     * @param maskB The second mask.
     * @param expected The expected result.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1, -1, 1, -1, true", "1, 2, 2, 1, true", "1, 2, 2, 2, false", "1, 1, 2, 1, false", "0, -1, 1, -1, false",
        "1, 0, 1, -1, false", "3, 4, 4, 2, true", "3, 4, 4, 8, false", "-2147483648, -2147483648, -2147483648, "
        + "-2147483648, true", "5, 3, 6, 1, true"
    })
    void testAccepts(int layerA, int maskA, int layerB, int maskB, boolean expected)
    {
        final Collidable a = new Collidable();
        a.setLayer(layerA);
        a.setMask(maskA);
        final Collidable b = new Collidable();
        b.setLayer(layerB);
        b.setMask(maskB);

        assertEquals(expected, a.accepts(b));
        assertEquals(expected, b.accepts(a));
    }

    /**
     * The world box is centered on the position plus the offset, with the collidable size; the bounding box for a
     * circle.
     */
    @Test
    void testToBox()
    {
        final Transformable transformable = new Transformable();
        transformable.setPosition(1.0, 2.0);
        transformable.setSize(9.0, 9.0);
        final Collidable collidable = new Collidable();
        collidable.setSize(0.5, 1.5);
        collidable.setOffset(-0.25, 0.75);
        final Box box = new Box();

        collidable.toBox(transformable, box);

        assertEquals(0.75, box.getX());
        assertEquals(2.75, box.getY());
        assertEquals(0.5, box.getWidth());
        assertEquals(1.5, box.getHeight());

        collidable.setRadius(0.5);
        collidable.toBox(transformable, box);

        assertEquals(0.25, box.getMinX());
        assertEquals(1.25, box.getMaxX());
        assertEquals(2.25, box.getMinY());
        assertEquals(3.25, box.getMaxY());

        transformable.setPosition(Double.MAX_VALUE, 0.0);
        collidable.setOffset(Double.MAX_VALUE, 0.0);
        assertThrows(IllegalArgumentException.class, () -> collidable.toBox(transformable, box));
        assertTrue(Double.isFinite(box.getX()));
    }

    /**
     * Checks the reset state.
     *
     * @param collidable The collidable.
     */
    private static void assertReset(Collidable collidable)
    {
        assertFalse(collidable.isCircle());
        assertEquals(0.0, collidable.getRadius());
        assertEquals(0.0, collidable.getWidth());
        assertEquals(0.0, collidable.getHeight());
        assertEquals(0.0, collidable.getOffsetX());
        assertEquals(0.0, collidable.getOffsetY());
        assertEquals(Collidable.DEFAULT_LAYER, collidable.getLayer());
        assertEquals(1, collidable.getLayer());
        assertEquals(Collidable.ALL_LAYERS, collidable.getMask());
        assertFalse(collidable.isTrigger());
        assertFalse(collidable.isSwept());
        assertEquals(CollisionRole.NONE, collidable.getRole());
    }

    /**
     * A {@code null} role is refused and leaves the role unchanged; the factory reads the role names in lower case.
     */
    @Test
    void testRole()
    {
        final Collidable collidable = new Collidable();
        collidable.setRole(CollisionRole.PLATFORM);

        assertThrows(IllegalArgumentException.class, () -> collidable.setRole(null));
        assertEquals(CollisionRole.PLATFORM, collidable.getRole());

        for (final CollisionRole role : CollisionRole.values())
        {
            final String name = role.name().toLowerCase(Locale.ROOT);
            final String text = "{\"width\": 1, \"height\": 1, \"role\": \"" + name + "\"}";
            final Configuration parameters = new Configuration(new JsonReader().read(text, "test").asObject());
            Collidable.FACTORY.read(parameters).initialize(collidable);

            assertEquals(role, collidable.getRole());
        }
    }
}
