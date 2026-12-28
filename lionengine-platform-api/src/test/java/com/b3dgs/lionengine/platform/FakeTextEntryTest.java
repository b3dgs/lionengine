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
package com.b3dgs.lionengine.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link AbstractTextEntry} through {@link FakeTextEntry}, with the contract of a text entry
 * (REQ-PLATFORM-010, ADR-0550).
 */
class FakeTextEntryTest extends TextEntryContract
{
    @Override
    protected TextEntry createEntry()
    {
        return new FakeTextEntry();
    }

    /**
     * The platform is told each start, a stop only of a started entry, and a caret only when it moves.
     */
    @Test
    void testCalls()
    {
        final FakeTextEntry entry = new FakeTextEntry();
        entry.stop();
        entry.start();
        entry.start();
        entry.stop();
        entry.stop();
        entry.setCaret(0.0, 0.0, 0.0);
        entry.setCaret(1.0, 0.0, 0.0);
        entry.setCaret(1.0, 2.0, 0.0);
        entry.setCaret(1.0, 2.0, 3.0);
        entry.setCaret(1.0, 2.0, 3.0);

        assertEquals(2, entry.getStarts());
        assertEquals(1, entry.getStops());
        assertEquals(3, entry.getMoves());
    }

    /**
     * The caret is placed on the surface with the bars and the scale of the presentation.
     */
    @Test
    void testCaretOnSurface()
    {
        final FakeTextEntry entry = new FakeTextEntry();
        final PresentationGeometry geometry = new PresentationGeometry(10, 20, 640, 360, 2.0, 3.0);

        assertEquals(1, entry.getCaretHeight(geometry));
        entry.setCaret(5.0, 6.0, 7.0);
        assertEquals(20, entry.getCaretX(geometry));
        assertEquals(38, entry.getCaretY(geometry));
        assertEquals(21, entry.getCaretHeight(geometry));
    }

    /**
     * The height covered is the last one measured, never negative.
     */
    @Test
    void testCoveredHeight()
    {
        final FakeTextEntry entry = new FakeTextEntry();
        entry.setCoveredHeight(300);
        assertEquals(300, entry.getCoveredHeight());
        entry.setCoveredHeight(-1);
        assertEquals(0, entry.getCoveredHeight());
    }
}
