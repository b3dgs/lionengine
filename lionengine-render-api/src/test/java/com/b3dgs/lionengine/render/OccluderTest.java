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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link Occluder}: the edges given are the ones read, an outline keeps its solid on the right whatever the
 * order of its points, the arrays grow, and a value that no renderer can use is refused (REQ-SPRITE-023, ADR-0603).
 */
final class OccluderTest
{
    /**
     * Checks an edge.
     *
     * @param occluder The shape.
     * @param edge The edge.
     * @param expected The expected start then end.
     */
    private static void check(Occluder occluder, int edge, float... expected)
    {
        assertEquals(expected[0], occluder.getStartX(edge));
        assertEquals(expected[1], occluder.getStartY(edge));
        assertEquals(expected[2], occluder.getEndX(edge));
        assertEquals(expected[3], occluder.getEndY(edge));
    }

    /**
     * A line and a face keep their ends in the order given, beyond the capacity too, and a cleared shape is built
     * again.
     */
    @Test
    void testEdges()
    {
        final Occluder occluder = new Occluder();
        assertEquals(0, occluder.getEdgeCount());
        for (int i = 0; i < 20; i++)
        {
            occluder.addLine(i, i + 1.0, i + 2.0, i + 3.0);
            occluder.addFace(-i, 1.0, 2.0, 3.0);
        }

        assertEquals(40, occluder.getEdgeCount());
        check(occluder, 0, 0.0F, 1.0F, 2.0F, 3.0F);
        check(occluder, 38, 19.0F, 20.0F, 21.0F, 22.0F);
        check(occluder, 39, -19.0F, 1.0F, 2.0F, 3.0F);
        assertEquals(Occluder.LINE, occluder.getOutline(38));
        assertEquals(Occluder.FACE, occluder.getOutline(39));

        occluder.clear();
        assertEquals(0, occluder.getEdgeCount());
        occluder.addOutline(0.0, 0.0, 1.0, 0.0, 0.0, 1.0);
        assertEquals(3, occluder.getEdgeCount());
        assertEquals(0, occluder.getOutline(0));
    }

    /**
     * A rectangle goes round with its inside on the right of each side, and so does an outline given either way.
     */
    @Test
    void testOutline()
    {
        final Occluder rectangle = Occluder.rectangle(-2.0, 1.0, 5.0, 4.0);
        assertEquals(4, rectangle.getEdgeCount());
        check(rectangle, 0, -2.0F, 1.0F, 3.0F, 1.0F);
        check(rectangle, 1, 3.0F, 1.0F, 3.0F, 5.0F);
        check(rectangle, 2, 3.0F, 5.0F, -2.0F, 5.0F);
        check(rectangle, 3, -2.0F, 5.0F, -2.0F, 1.0F);

        final Occluder outlines = new Occluder();
        outlines.addOutline(0.0, 0.0, 4.0, 0.0, 0.0, 4.0);
        outlines.addOutline(0.0, 4.0, 4.0, 0.0, 0.0, 0.0);
        check(outlines, 0, 0.0F, 0.0F, 4.0F, 0.0F);
        check(outlines, 1, 4.0F, 0.0F, 0.0F, 4.0F);
        check(outlines, 3, 4.0F, 0.0F, 0.0F, 4.0F);
        check(outlines, 4, 0.0F, 0.0F, 4.0F, 0.0F);
        assertEquals(1, outlines.getOutline(3));
    }

    /**
     * The inside of a concave outline is found, and that of one outline does not depend on the others.
     */
    @Test
    void testInside()
    {
        final Occluder occluder = new Occluder();
        occluder.addOutline(20.0, 20.0, 30.0, 20.0, 30.0, 30.0);
        // A letter U open at the top.
        occluder.addOutline(0.0, 0.0, 2.0, 0.0, 2.0, 6.0, 6.0, 6.0, 6.0, 0.0, 8.0, 0.0, 8.0, 8.0, 0.0, 8.0);

        assertTrue(occluder.isInside(3, 1.0, 3.0));
        assertTrue(occluder.isInside(3, 7.0, 3.0));
        assertTrue(occluder.isInside(3, 4.0, 7.0));
        assertFalse(occluder.isInside(3, 4.0, 3.0));
        assertFalse(occluder.isInside(3, 9.0, 3.0));
        assertFalse(occluder.isInside(3, 28.0, 22.0));
        assertTrue(occluder.isInside(0, 28.0, 22.0));
    }

    /**
     * A size that is not positive, a place that is not finite, an incomplete outline and an edge that does not exist
     * are refused, and nothing is added.
     */
    @Test
    void testRefusals()
    {
        final Occluder occluder = new Occluder();

        assertThrows(IllegalArgumentException.class, () -> Occluder.rectangle(0.0, 0.0, 0.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> Occluder.rectangle(0.0, 0.0, 1.0, -1.0));
        assertThrows(IllegalArgumentException.class, () -> Occluder.rectangle(Double.NaN, 0.0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> occluder.addOutline((double[]) null));
        assertThrows(IllegalArgumentException.class, () -> occluder.addOutline(0.0, 0.0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> occluder.addOutline(0.0, 0.0, 1.0, 1.0, 2.0, 0.0, 3.0));
        assertThrows(IllegalArgumentException.class,
                     () -> occluder.addOutline(0.0, 0.0, 1.0, 1.0, 2.0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> occluder.addLine(0.0, Double.NaN, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class,
                     () -> occluder.addFace(0.0, 0.0, Double.POSITIVE_INFINITY, 1.0));
        assertEquals(0, occluder.getEdgeCount());

        occluder.addLine(0.0, 0.0, 1.0, 1.0);
        assertThrows(IndexOutOfBoundsException.class, () -> occluder.getStartX(1));
        assertThrows(IndexOutOfBoundsException.class, () -> occluder.getStartY(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> occluder.getEndX(1));
        assertThrows(IndexOutOfBoundsException.class, () -> occluder.getEndY(1));
    }
}
