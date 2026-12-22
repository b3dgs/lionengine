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
package com.b3dgs.lionengine.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link Viewport}: its rectangle and its zoom (ADR-0021, ADR-0351, REQ-SPRITE-018).
 */
final class ViewportTest
{
    /**
     * A viewport keeps its rectangle, which may start outside the frame.
     */
    @Test
    void testValid()
    {
        final Viewport viewport = new Viewport(-8, 16, 160, 90);

        assertEquals(-8, viewport.x());
        assertEquals(16, viewport.y());
        assertEquals(160, viewport.width());
        assertEquals(90, viewport.height());
        assertEquals(Viewport.NO_ZOOM, viewport.zoom());
    }

    /**
     * A viewport keeps its zoom; one without zoom equals one with the zoom {@code 1}.
     */
    @Test
    void testZoom()
    {
        final Viewport viewport = new Viewport(4, 8, 160, 90, 0.75F);

        assertEquals(0.75F, viewport.zoom());
        assertEquals(1.0F, Viewport.NO_ZOOM);
        assertEquals(new Viewport(4, 8, 160, 90), new Viewport(4, 8, 160, 90, 1.0F));
        assertNotEquals(new Viewport(4, 8, 160, 90), viewport);
    }

    /**
     * Zooms that are not finite and strictly positive are rejected.
     *
     * @param zoom The zoom.
     */
    @ParameterizedTest
    @ValueSource(floats =
    {
        0.0F, -0.0F, -1.0F, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY
    })
    void testInvalidZoom(float zoom)
    {
        assertThrows(IllegalArgumentException.class, () -> new Viewport(0, 0, 1, 1, zoom));
    }

    /**
     * Sizes that are not positive are rejected.
     *
     * @param width The width.
     * @param height The height.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 1", "1, 0", "-1, 1", "1, -1"
    })
    void testInvalidSize(int width, int height)
    {
        assertThrows(IllegalArgumentException.class, () -> new Viewport(0, 0, width, height));
    }

    /**
     * A viewport whose right or bottom edge passes the largest coordinate is rejected, one that ends there is kept
     * (ADR-0460).
     */
    @Test
    void testFarEdges()
    {
        final Viewport largest = new Viewport(10, 20, Integer.MAX_VALUE - 10, Integer.MAX_VALUE - 20);

        assertEquals(Integer.MAX_VALUE, largest.x() + largest.width());
        assertEquals(Integer.MAX_VALUE, largest.y() + largest.height());
        assertThrows(IllegalArgumentException.class, () -> new Viewport(10, 0, Integer.MAX_VALUE, 1));
        assertThrows(IllegalArgumentException.class, () -> new Viewport(0, 1, 1, Integer.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> new Viewport(Integer.MAX_VALUE, 0, 1, 1, 2.0F));
        assertEquals(Integer.MIN_VALUE, new Viewport(Integer.MIN_VALUE, 0, Integer.MAX_VALUE, 1).x());
    }
}
