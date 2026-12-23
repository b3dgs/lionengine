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
package com.b3dgs.lionengine.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link ViewRectangle}: its components and the refused values (REQ-CAM-001, ADR-0091).
 */
final class ViewRectangleTest
{
    /**
     * Creates the test.
     */
    ViewRectangleTest()
    {
        super();
    }

    /**
     * The components are kept as given; negative edges are valid.
     */
    @Test
    void testComponents()
    {
        final ViewRectangle rectangle = new ViewRectangle(-2.5, 3.0, 20.0, 15.0);

        assertEquals(-2.5, rectangle.x());
        assertEquals(3.0, rectangle.y());
        assertEquals(20.0, rectangle.width());
        assertEquals(15.0, rectangle.height());
        assertEquals(new ViewRectangle(-2.5, 3.0, 20.0, 15.0), rectangle);
    }

    /**
     * An edge that is not finite is refused.
     *
     * @param edge The edge.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testRefusedEdge(double edge)
    {
        final IllegalArgumentException left = assertThrows(IllegalArgumentException.class,
                                                           () -> new ViewRectangle(edge, 0.0, 1.0, 1.0));
        final IllegalArgumentException bottom = assertThrows(IllegalArgumentException.class,
                                                             () -> new ViewRectangle(0.0, edge, 1.0, 1.0));

        assertEquals("View edge must be finite: " + edge + ", 0.0", left.getMessage());
        assertEquals("View edge must be finite: 0.0, " + edge, bottom.getMessage());
    }

    /**
     * A size that is not positive and finite is refused.
     *
     * @param size The size.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testRefusedSize(double size)
    {
        final IllegalArgumentException width = assertThrows(IllegalArgumentException.class,
                                                            () -> new ViewRectangle(0.0, 0.0, size, 1.0));
        final IllegalArgumentException height = assertThrows(IllegalArgumentException.class,
                                                             () -> new ViewRectangle(0.0, 0.0, 1.0, size));

        assertEquals("View size not positive and finite: " + size + ", 1.0", width.getMessage());
        assertEquals("View size not positive and finite: 1.0, " + size, height.getMessage());
    }
}
