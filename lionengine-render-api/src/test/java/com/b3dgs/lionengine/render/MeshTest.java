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
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link Mesh}: the vertices and the triangles given are the ones read, the arrays grow, a grid covers its
 * rectangle, and a value that no renderer can draw is refused (REQ-SPRITE-021, ADR-0582).
 */
final class MeshTest
{
    /**
     * The vertices keep their place, their point of the picture and their color, beyond the capacity too.
     */
    @Test
    void testVertices()
    {
        final Mesh mesh = new Mesh(1, 1);
        for (int i = 0; i < 5; i++)
        {
            assertEquals(i, mesh.addVertex(i, i + 0.5, i * 2.0, i * 3.0));
        }
        mesh.setPosition(1, -4.0, 6.0);
        mesh.setPicture(2, 7.0, 8.0);
        mesh.setColor(3, 0x80102030);

        assertEquals(5, mesh.getVertexCount());
        assertEquals(-4.0F, mesh.getX(1));
        assertEquals(6.0F, mesh.getY(1));
        assertEquals(2.0F, mesh.getU(1));
        assertEquals(3.0F, mesh.getV(1));
        assertEquals(2.5F, mesh.getY(2));
        assertEquals(7.0F, mesh.getU(2));
        assertEquals(8.0F, mesh.getV(2));
        assertEquals(CommandBuffer.NO_TINT, mesh.getColor(2));
        assertEquals(0x80102030, mesh.getColor(3));
    }

    /**
     * The triangles keep their corners beyond the capacity, and a cleared mesh is built again.
     */
    @Test
    void testTriangles()
    {
        final Mesh mesh = Mesh.grid(1, 1, 4, 4);
        mesh.addTriangle(3, 2, 1);

        assertEquals(3, mesh.getTriangleCount());
        assertEquals(3, mesh.getVertex(2, 0));
        assertEquals(2, mesh.getVertex(2, 1));
        assertEquals(1, mesh.getVertex(2, 2));

        mesh.clear();
        assertEquals(0, mesh.getVertexCount());
        assertEquals(0, mesh.getTriangleCount());
        assertEquals(0, mesh.addVertex(1.0, 2.0, 3.0, 4.0));
        assertThrows(IndexOutOfBoundsException.class, () -> mesh.addTriangle(0, 1, 0));
    }

    /**
     * The triangles of a grid cover its rectangle once: their areas add up to it, all turning the same way.
     */
    @Test
    void testGrid()
    {
        final Mesh mesh = Mesh.grid(3, 2, 30, 8);
        double area = 0.0;
        for (int triangle = 0; triangle < mesh.getTriangleCount(); triangle++)
        {
            final int first = mesh.getVertex(triangle, 0);
            final int second = mesh.getVertex(triangle, 1);
            final int third = mesh.getVertex(triangle, 2);
            final double twice = (mesh.getX(second) - mesh.getX(first)) * (mesh.getY(third) - mesh.getY(first))
                                 - (mesh.getX(third) - mesh.getX(first)) * (mesh.getY(second) - mesh.getY(first));
            assertEquals(40.0, twice, 1.0e-3);
            area += twice / 2.0;
        }

        assertEquals(12, mesh.getVertexCount());
        assertEquals(12, mesh.getTriangleCount());
        assertEquals(240.0, area, 1.0e-3);
        assertEquals(10.0F, mesh.getX(5));
        assertEquals(4.0F, mesh.getY(5));
        assertEquals(10.0F, mesh.getU(5));
        assertEquals(4.0F, mesh.getV(5));
    }

    /**
     * An empty size, a value that is not finite and a vertex outside the mesh are refused.
     */
    @Test
    void testRefusals()
    {
        final Mesh mesh = Mesh.grid(1, 1, 2, 2);

        assertThrows(IllegalArgumentException.class, () -> new Mesh(0, 1));
        assertThrows(IllegalArgumentException.class, () -> new Mesh(1, 0));
        assertThrows(IllegalArgumentException.class, () -> Mesh.grid(0, 1, 2, 2));
        assertThrows(IllegalArgumentException.class, () -> Mesh.grid(1, 1, 2, 0));
        assertThrows(IllegalArgumentException.class, () -> mesh.addVertex(Double.NaN, 0.0, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class,
                     () -> mesh.setPicture(0, 0.0, Double.POSITIVE_INFINITY));
        assertThrows(IndexOutOfBoundsException.class, () -> mesh.setPosition(4, 0.0, 0.0));
        assertThrows(IndexOutOfBoundsException.class, () -> mesh.getX(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> mesh.getVertex(2, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> mesh.getVertex(-1, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> mesh.getVertex(0, 3));
        assertThrows(IndexOutOfBoundsException.class, () -> mesh.getVertex(0, -1));
    }
}
