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
package com.b3dgs.lionengine.render.opengl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.Viewport;

/**
 * Tests of {@link GlQuads}: the vertices of an entry follow the transform of the AWT renderer, the color is four
 * unsigned bytes in memory order (ADR-0026, ADR-0114, REQ-PERF-002).
 */
final class GlQuadsTest
{
    /** Tolerance of a vertex value. */
    private static final float EPSILON = 1.0E-4F;
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 240;

    /**
     * Returns the positions of the four vertices of a quad.
     *
     * @param quads The quads.
     * @param quad The quad rank.
     * @return The positions: x and y of top-left, top-right, bottom-right, bottom-left.
     */
    private static float[] positions(GlQuads quads, int quad)
    {
        final int[] vertices = quads.getVertices();
        final float[] positions = new float[2 * GlQuads.VERTICES_PER_QUAD];
        for (int i = 0; i < GlQuads.VERTICES_PER_QUAD; i++)
        {
            final int offset = quad * GlQuads.WORDS_PER_QUAD + i * GlQuads.WORDS_PER_VERTEX;
            positions[2 * i] = Float.intBitsToFloat(vertices[offset]);
            positions[2 * i + 1] = Float.intBitsToFloat(vertices[offset + 1]);
        }
        return positions;
    }

    /**
     * Returns a {@code float} value of each vertex of a quad.
     *
     * @param quads The quads.
     * @param quad The quad rank.
     * @param offset The offset of the value in a vertex.
     * @return The value of each of the four vertices.
     */
    private static float[] values(GlQuads quads, int quad, int offset)
    {
        final float[] values = new float[GlQuads.VERTICES_PER_QUAD];
        for (int i = 0; i < values.length; i++)
        {
            values[i] = Float.intBitsToFloat(quads.getVertices()[quad * GlQuads.WORDS_PER_QUAD
                                                                 + i * GlQuads.WORDS_PER_VERTEX
                                                                 + offset]);
        }
        return values;
    }

    /**
     * Returns the bytes of a color word as they are stored in a byte order.
     *
     * @param word The word.
     * @param order The byte order.
     * @return The four bytes in memory order, unsigned.
     */
    private static int[] bytes(int word, ByteOrder order)
    {
        final ByteBuffer buffer = ByteBuffer.allocate(Integer.BYTES).order(order);
        buffer.putInt(0, word);
        final int[] bytes = new int[Integer.BYTES];
        for (int i = 0; i < bytes.length; i++)
        {
            bytes[i] = buffer.get(i) & 0xFF;
        }
        return bytes;
    }

    /**
     * Checks that the four vertices of a quad have a color, as stored in the native order.
     *
     * @param quads The quads.
     * @param quad The quad rank.
     * @param expected The red, green, blue and opacity bytes, in memory order.
     */
    private static void assertColor(GlQuads quads, int quad, int... expected)
    {
        for (int i = 0; i < GlQuads.VERTICES_PER_QUAD; i++)
        {
            final int word = quads.getVertices()[quad * GlQuads.WORDS_PER_QUAD
                                                 + i * GlQuads.WORDS_PER_VERTEX
                                                 + GlQuads.COLOR];
            assertArrayEquals(expected, bytes(word, ByteOrder.nativeOrder()), "Vertex " + i);
        }
    }

    /** Commands of the test. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 4);
    /** Quads of the test. */
    private final GlQuads quads = new GlQuads(2);

    /**
     * Reads the entry at a rank of the commands.
     *
     * @param rank The rank in drawing order.
     * @return The entry read.
     */
    private RenderCommand read(int rank)
    {
        final RenderCommand command = new RenderCommand();
        commands.read(rank, command);
        return command;
    }

    /**
     * The source rectangle is drawn at the position, with the texture coordinates of the rectangle and the default
     * color.
     */
    @Test
    void testPosition()
    {
        commands.add(1, 1, 0, 2, 2).position(10.0F, 20.0F);

        assertTrue(quads.add(read(0), 4, 2));

        assertEquals(1, quads.size());
        assertArrayEquals(new float[]
        {
            10.0F, 20.0F, 12.0F, 20.0F, 12.0F, 22.0F, 10.0F, 22.0F
        }, positions(quads, 0), EPSILON);
        assertArrayEquals(new float[]
        {
            0.25F, 0.75F, 0.75F, 0.25F
        }, values(quads, 0, 2), EPSILON);
        assertArrayEquals(new float[]
        {
            0.0F, 0.0F, 1.0F, 1.0F
        }, values(quads, 0, 3), EPSILON);
        assertColor(quads, 0, 255, 255, 255, 255);
    }

    /**
     * The pivot is at the position and the quad is scaled around it.
     */
    @Test
    void testPivotAndScale()
    {
        commands.add(1, 0, 0, 4, 2).position(50.0F, 60.0F).pivot(2.0F, 1.0F).scale(2.0F, 3.0F);

        assertTrue(quads.add(read(0), 4, 2));

        assertArrayEquals(new float[]
        {
            46.0F, 57.0F, 54.0F, 57.0F, 54.0F, 63.0F, 46.0F, 63.0F
        }, positions(quads, 0), EPSILON);
    }

    /**
     * A negative scale mirrors the quad around the pivot.
     */
    @Test
    void testMirror()
    {
        commands.add(1, 0, 0, 4, 2).position(50.0F, 60.0F).scale(-1.0F, 1.0F);

        assertTrue(quads.add(read(0), 4, 2));

        assertArrayEquals(new float[]
        {
            50.0F, 60.0F, 46.0F, 60.0F, 46.0F, 62.0F, 50.0F, 62.0F
        }, positions(quads, 0), EPSILON);
    }

    /**
     * A rotation of 90 degrees turns the quad counter-clockwise on screen: its right edge goes up.
     */
    @Test
    void testRotation()
    {
        commands.add(1, 0, 0, 4, 2).position(10.0F, 10.0F).rotation(90.0F);

        assertTrue(quads.add(read(0), 4, 2));

        assertArrayEquals(new float[]
        {
            10.0F, 10.0F, 10.0F, 6.0F, 12.0F, 6.0F, 12.0F, 10.0F
        }, positions(quads, 0), EPSILON);
    }

    /**
     * An entry with no rotation gives exactly the vertices of the trigonometric path (cosine 1, sine 0): the values
     * are compared with no tolerance.
     */
    @Test
    void testNoRotationExact()
    {
        commands.add(1, 0, 0, 4, 2).position(10.5F, 20.25F).pivot(1.0F, 1.0F).scale(2.0F, 3.0F).rotation(0.0F);

        assertTrue(quads.add(read(0), 4, 2));

        assertArrayEquals(new float[]
        {
            8.5F, 17.25F, 16.5F, 17.25F, 16.5F, 23.25F, 8.5F, 23.25F
        }, positions(quads, 0), 0.0F);
    }

    /**
     * A rotation of 90 degrees is still rotated after the shortcut of the null rotation: a vertex moves off its
     * unrotated place.
     */
    @Test
    void testRotationNotShortcut()
    {
        commands.add(1, 0, 0, 4, 2).position(10.0F, 10.0F);
        commands.add(1, 0, 0, 4, 2).position(10.0F, 10.0F).rotation(90.0F);

        assertTrue(quads.add(read(0), 4, 2));
        assertTrue(quads.add(read(1), 4, 2));

        assertEquals(14.0F, positions(quads, 0)[2], 0.0F);
        assertEquals(10.0F, positions(quads, 1)[2], EPSILON);
        assertEquals(6.0F, positions(quads, 1)[3], EPSILON);
    }

    /**
     * The position is relative to the viewport of the entry.
     */
    @Test
    void testViewport()
    {
        commands.setViewport(new Viewport(5, 7, 100, 100));
        commands.add(1, 0, 0, 1, 1).position(1.0F, 2.0F);

        assertTrue(quads.add(read(0), 4, 2));

        assertArrayEquals(new float[]
        {
            6.0F, 9.0F, 7.0F, 9.0F, 7.0F, 10.0F, 6.0F, 10.0F
        }, positions(quads, 0), EPSILON);
    }

    /**
     * Under a zoomed viewport the position is scaled from the corner of the viewport and the scale of the entry is
     * multiplied by the zoom, its pivot included (ADR-0351, REQ-SPRITE-018).
     */
    @Test
    void testZoom()
    {
        commands.setViewport(new Viewport(5, 7, 100, 100, 1.5F));
        commands.add(1, 0, 0, 4, 2).position(10.0F, 20.0F).pivot(2.0F, 1.0F).scale(2.0F, -1.0F);

        assertTrue(quads.add(read(0), 4, 2));

        assertArrayEquals(new float[]
        {
            14.0F, 38.5F, 26.0F, 38.5F, 26.0F, 35.5F, 14.0F, 35.5F
        }, positions(quads, 0), 0.0F);
    }

    /**
     * Under a turned viewport the vertices are turned about its center after the zoom, opposite to the rotation: what is
     * at the right of the center goes under it (ADR-0557, REQ-SPRITE-019).
     */
    @Test
    void testViewportRotation()
    {
        commands.setViewport(new Viewport(5, 7, 100, 100, 2.0F), 90.0);
        commands.add(1, 0, 0, 4, 2).position(30.0F, 25.0F);

        assertTrue(quads.add(read(0), 4, 2));

        assertArrayEquals(new float[]
        {
            55.0F, 67.0F, 55.0F, 75.0F, 51.0F, 75.0F, 51.0F, 67.0F
        }, positions(quads, 0), EPSILON);
    }

    /**
     * Tiles side by side under a zoom that is not an integer share the same vertex values on their common edge, so they
     * meet without gap or overlap (ADR-0351).
     */
    @Test
    void testZoomTilesMeet()
    {
        commands.setViewport(new Viewport(3, 0, 300, 200, 0.75F));
        commands.add(1, 0, 0, 16, 16).position(16.0F, 0.0F);
        commands.add(1, 0, 0, 16, 16).position(32.0F, 16.0F);

        assertTrue(quads.add(read(0), 16, 16));
        assertTrue(quads.add(read(1), 16, 16));

        final float[] first = positions(quads, 0);
        final float[] second = positions(quads, 1);
        assertEquals(15.0F, first[0], 0.0F);
        assertEquals(first[2], second[0], 0.0F);
        assertEquals(first[5], second[1], 0.0F);
        assertEquals(27.0F, second[0], 0.0F);
        assertEquals(12.0F, second[1], 0.0F);
    }

    /**
     * Only the part of the source rectangle inside the texture is drawn, at its place; a rectangle outside draws
     * nothing.
     */
    @Test
    void testOutsideTexture()
    {
        commands.add(1, -1, -1, 4, 2);
        commands.add(1, 4, 0, 2, 2);

        assertTrue(quads.add(read(0), 4, 2));
        assertFalse(quads.add(read(1), 4, 2));

        assertEquals(1, quads.size());
        assertArrayEquals(new float[]
        {
            1.0F, 1.0F, 4.0F, 1.0F, 4.0F, 2.0F, 1.0F, 2.0F
        }, positions(quads, 0), EPSILON);
        assertArrayEquals(new float[]
        {
            0.0F, 0.75F, 0.75F, 0.0F
        }, values(quads, 0, 2), EPSILON);
        assertArrayEquals(new float[]
        {
            0.0F, 0.0F, 0.5F, 0.5F
        }, values(quads, 0, 3), EPSILON);
    }

    /**
     * The tint gives the color and, with the alpha, the opacity, as unsigned bytes.
     */
    @Test
    void testColor()
    {
        commands.add(1, 0, 0, 1, 1).tint(0x80FF4000).alpha(0.5F);

        assertTrue(quads.add(read(0), 4, 2));

        assertColor(quads, 0, 0xFF, 0x40, 0x00, 0x40);
    }

    /**
     * The opacity is the alpha of the tint times the alpha of the entry rounded to the nearest step: half of 255 is
     * 128, three quarters 191, nothing 0.
     */
    @Test
    void testOpacityRounded()
    {
        commands.add(1, 0, 0, 1, 1).tint(0xFF102030).alpha(0.5F);
        commands.add(1, 0, 0, 1, 1).tint(0xFF102030).alpha(0.75F);

        assertTrue(quads.add(read(0), 4, 2));
        assertTrue(quads.add(read(1), 4, 2));

        assertColor(quads, 0, 0x10, 0x20, 0x30, 128);
        assertColor(quads, 1, 0x10, 0x20, 0x30, 191);

        quads.clear();
        commands.add(1, 0, 0, 1, 1).tint(0xFF102030).alpha(0.0F);
        assertTrue(quads.add(read(2), 4, 2));
        assertColor(quads, 0, 0x10, 0x20, 0x30, 0);
    }

    /**
     * A color word holds red, green, blue and opacity in memory order in both byte orders.
     */
    @Test
    void testPack()
    {
        for (final ByteOrder order : new ByteOrder[]
        {
            ByteOrder.LITTLE_ENDIAN, ByteOrder.BIG_ENDIAN
        })
        {
            assertArrayEquals(new int[]
            {
                0x12, 0x34, 0x56, 0xFE
            }, bytes(GlQuads.pack(0x12, 0x34, 0x56, 0xFE, order), order), order.toString());
        }
    }

    /**
     * The quads are full at their capacity and empty after a clear.
     */
    @Test
    void testCapacity()
    {
        commands.add(1, 0, 0, 1, 1);
        commands.add(1, 0, 0, 1, 1).position(1.0F, 0.0F);
        assertFalse(quads.isFull());

        quads.add(read(0), 4, 2);
        quads.add(read(1), 4, 2);

        assertTrue(quads.isFull());
        assertEquals(1.0F, positions(quads, 1)[0], EPSILON);

        quads.clear();

        assertEquals(0, quads.size());
        assertFalse(quads.isFull());
    }

    /**
     * The indices of consecutive quads: two triangles each, over the four vertices of the quad (ADR-0460).
     */
    @Test
    void testIndices()
    {
        final short[] indices = new short[2 * GlQuads.INDICES_PER_QUAD];
        GlQuads.createIndices(2).get(indices);

        assertArrayEquals(new short[]
        {
            0, 1, 2, 2, 3, 0, 4, 5, 6, 6, 7, 4
        }, indices);
    }
}
