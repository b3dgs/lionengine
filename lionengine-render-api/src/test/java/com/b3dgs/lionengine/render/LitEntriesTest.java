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

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Test {@link LitEntries} (ADR-0209, ADR-0256, ADR-0460, REQ-SPRITE-017).
 */
final class LitEntriesTest
{
    /** Side of the logical frame. */
    private static final int SIZE = 16;
    /** Texture and normal map of the entries. */
    private static final int TEXTURE = 1;

    /** Commands of the test. */
    private final CommandBuffer commands = new CommandBuffer(SIZE, SIZE, 4);
    /** Entries tested. */
    private final LitEntries lit = new LitEntries();

    /**
     * Tells whether the entry presented at a rank is one of the lit entries.
     *
     * @param rank The rank.
     * @return {@code true} if it is.
     */
    private boolean contains(int rank)
    {
        final RenderCommand command = new RenderCommand();
        commands.read(rank, command);
        return lit.contains(command);
    }

    /**
     * Reads the commands of the test.
     *
     * @return {@code true} if a lighting stage reads normals.
     */
    private boolean read()
    {
        lit.read(commands);
        return !lit.isEmpty();
    }

    /**
     * A frame has lit entries only with a lighting stage and an entry with a normal map up to its layer, not given a
     * line table.
     */
    @Test
    void testRead()
    {
        assertTrue(lit.isEmpty());
        assertThrows(IllegalArgumentException.class, () -> lit.read(null));
        assertFalse(read());

        commands.add(TEXTURE, 0, 0, 1, 1).layer(2).normalMap(TEXTURE);
        assertFalse(read());

        commands.lighting(1, 0);
        assertFalse(read());

        commands.lighting(2, 0);
        commands.lineScroll(3, new LineTable(SIZE));
        assertTrue(read());

        commands.clear();
        assertFalse(read());

        commands.lighting(2, 0);
        commands.add(TEXTURE, 0, 0, 1, 1);
        assertFalse(read());
        commands.add(TEXTURE, 0, 0, 1, 1).normalMap(TEXTURE).lines(new LineTable(SIZE), 1, WrapMode.REPEAT);
        assertFalse(read());
        commands.add(TEXTURE, 0, 0, 1, 1).normalMap(TEXTURE);
        assertTrue(read());
    }

    /**
     * The lit entries are those of the {@link BlendMode#NORMAL} mode up to the last lighting stage, whatever the order
     * the stages were added in, with or without a normal map.
     */
    @Test
    void testContains()
    {
        commands.add(TEXTURE, 0, 0, 1, 1);
        commands.add(TEXTURE, 0, 0, 1, 1).layer(1).blend(BlendMode.ADDITIVE);
        commands.add(TEXTURE, 0, 0, 1, 1).layer(5).normalMap(TEXTURE);
        commands.add(TEXTURE, 0, 0, 1, 1).layer(6).normalMap(TEXTURE);
        commands.lighting(5, 0);
        commands.lighting(-3, 0);
        assertFalse(contains(0));

        assertTrue(read());

        assertTrue(contains(0));
        assertFalse(contains(1));
        assertTrue(contains(2));
        assertFalse(contains(3));
    }

    /**
     * A read allocates nothing (REQ-PERF-001).
     */
    @Test
    void testAllocation()
    {
        commands.add(TEXTURE, 0, 0, 1, 1);
        commands.add(TEXTURE, 0, 0, 1, 1).normalMap(TEXTURE);
        commands.lighting(0, 0);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                lit.read(commands);
            }
        }, 0L);

        assertEquals(0L, allocated);
    }
}
