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
 * Tests of {@link EntryTriangles}: the triangles of an entry are placed as its rectangle is, cut at the edges of the
 * texture, or are those of its mesh, with the tint and the opacity in the colors of the vertices (REQ-SPRITE-020,
 * REQ-SPRITE-021, ADR-0581, ADR-0582).
 */
final class EntryTrianglesTest
{
    /** Tolerance of the places. */
    private static final float EPSILON = 1.0e-4F;

    /** Commands of the tests. */
    private final CommandBuffer commands = new CommandBuffer(320, 240, 2);
    /** Entry read. */
    private final RenderCommand command = new RenderCommand();
    /** Triangles read. */
    private final EntryTriangles triangles = new EntryTriangles();

    /**
     * Reads the last entry on a texture of 16 by 8 pixels.
     */
    private void read()
    {
        commands.readEntry(commands.size() - 1, command);
        triangles.read(command, 16, 8);
    }

    /**
     * Checks a vertex.
     *
     * @param vertex The vertex.
     * @param x The expected horizontal place.
     * @param y The expected vertical place.
     * @param u The expected horizontal point of the picture.
     * @param v The expected vertical point of the picture.
     */
    private void assertVertex(int vertex, float x, float y, float u, float v)
    {
        assertEquals(x, triangles.getX(vertex), EPSILON);
        assertEquals(y, triangles.getY(vertex), EPSILON);
        assertEquals(u, triangles.getU(vertex), EPSILON);
        assertEquals(v, triangles.getV(vertex), EPSILON);
    }

    /**
     * A rectangle turns about its pivot, scaled, as a rotated entry does.
     */
    @Test
    void testRectangle()
    {
        commands.add(1, 4, 0, 8, 8)
                .position(100.0F, 50.0F)
                .pivot(8.0F, 8.0F)
                .scale(2.0F, 1.0F)
                .rotation(90.0F)
                .tint(0xFF80FF00)
                .alpha(0.5F);
        read();

        assertEquals(2, triangles.getTriangleCount());
        assertEquals(0, triangles.getVertex(0, 0));
        assertEquals(3, triangles.getVertex(1, 1));
        assertVertex(2, 100.0F, 50.0F, 8.0F, 8.0F);
        assertVertex(0, 92.0F, 66.0F, 0.0F, 0.0F);
        assertVertex(1, 92.0F, 50.0F, 8.0F, 0.0F);
        assertEquals(0x8080FF00, triangles.getColor(0));
    }

    /**
     * The part of a rectangle outside its texture is not drawn, nothing is left of one fully outside.
     */
    @Test
    void testCut()
    {
        commands.add(1, -2, 4, 8, 8).position(10.0F, 20.0F);
        read();
        assertEquals(2, triangles.getTriangleCount());
        assertVertex(0, 12.0F, 20.0F, 2.0F, 0.0F);
        assertVertex(2, 18.0F, 24.0F, 8.0F, 4.0F);

        commands.add(1, 16, 0, 8, 8);
        read();
        assertEquals(0, triangles.getTriangleCount());
    }

    /**
     * A mesh keeps its vertices outside the rectangle, with the colors multiplied by the tint of the entry.
     */
    @Test
    void testMesh()
    {
        final Mesh mesh = Mesh.grid(2, 1, 16, 8);
        mesh.setPosition(5, 20.0, 12.0);
        mesh.setPicture(5, 32.0, 8.0);
        mesh.setColor(5, 0x80FF8000);
        commands.add(1, 0, 0, 16, 8).position(1.0F, 2.0F).scale(-1.0F, 2.0F).mesh(mesh, WrapMode.REPEAT).tint(0xFF808080);
        read();

        assertEquals(4, triangles.getTriangleCount());
        assertEquals(mesh.getVertex(3, 2), triangles.getVertex(3, 2));
        assertVertex(5, -19.0F, 26.0F, 32.0F, 8.0F);
        assertEquals(0x80804000, triangles.getColor(5));
        assertEquals(0xFF808080, triangles.getColor(0));
        assertThrows(IllegalArgumentException.class, () -> triangles.read(null, 1, 1));
    }
}
