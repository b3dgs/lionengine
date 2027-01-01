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
package com.b3dgs.lionengine.audio.javasound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of the {@link LineFill}: what the line holds, and how it grows when the line runs dry (ADR-0632).
 */
final class LineFillTest
{
    /** Bytes of a buffer. */
    private static final int BUFFER = 100;
    /** Bytes held at first. */
    private static final int HELD = 300;
    /** Most bytes held. */
    private static final int MOST = 800;

    /** The fill. */
    private final LineFill fill = new LineFill(BUFFER, HELD, MOST);

    /**
     * Creates the test.
     */
    LineFillTest()
    {
        super();
    }

    /**
     * Writes the first buffers, until the line is settled.
     */
    private void settle()
    {
        for (int i = 0; i < LineFill.SETTLING; i++)
        {
            fill.checkDry(BUFFER);
        }
    }

    /**
     * Fills the line then lets it run dry.
     */
    private void runDry()
    {
        assertFalse(fill.hasRoom(MOST));
        fill.checkDry(0);
    }

    /**
     * There is room for a buffer up to what is held.
     */
    @Test
    void testRoom()
    {
        assertTrue(fill.hasRoom(0));
        assertTrue(fill.hasRoom(HELD - BUFFER));
        assertFalse(fill.hasRoom(HELD - BUFFER + 1));
    }

    /**
     * The line holds more each time it ran dry, up to its size.
     */
    @Test
    void testGrows()
    {
        settle();
        runDry();
        assertEquals(HELD + LineFill.GROWTH * BUFFER, fill.getHeld());
        runDry();
        runDry();
        assertEquals(MOST, fill.getHeld());
    }

    /**
     * The silence before the line is filled, at the start or after it ran dry, and a line that still holds something
     * change nothing.
     */
    @Test
    void testKept()
    {
        settle();
        fill.checkDry(0);
        assertTrue(fill.hasRoom(0));
        fill.checkDry(0);
        assertFalse(fill.hasRoom(HELD));
        fill.checkDry(1);
        assertEquals(HELD, fill.getHeld());

        fill.checkDry(0);
        fill.checkDry(0);
        assertEquals(HELD + LineFill.GROWTH * BUFFER, fill.getHeld());
    }

    /**
     * The first buffers, which a device that starts takes faster than it plays them, change nothing.
     */
    @Test
    void testSettles()
    {
        for (int i = 0; i < LineFill.SETTLING; i++)
        {
            runDry();
        }
        assertEquals(HELD, fill.getHeld());
        runDry();
        assertEquals(HELD + LineFill.GROWTH * BUFFER, fill.getHeld());
    }

    /**
     * A line smaller than asked holds its size at most.
     */
    @Test
    void testSmallLine()
    {
        assertEquals(BUFFER, new LineFill(BUFFER, HELD, BUFFER).getHeld());
    }
}
