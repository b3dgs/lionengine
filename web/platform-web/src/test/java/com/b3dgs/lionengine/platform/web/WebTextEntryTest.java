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
package com.b3dgs.lionengine.platform.web;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.TextEntry;
import com.b3dgs.lionengine.platform.TextEntryContract;

/**
 * Binds {@link TextEntryContract} to {@link WebTextEntry}, and tests what it applies to the page (REQ-PLATFORM-010,
 * ADR-0550).
 */
final class WebTextEntryTest extends TextEntryContract
{
    /** Geometry of a canvas twice the size of the logical frame. */
    private static final PresentationGeometry DOUBLE = new PresentationGeometry(0, 0, 640, 480, 2.0, 2.0);
    /** Geometry of a canvas of the size of the logical frame. */
    private static final PresentationGeometry SIMPLE = new PresentationGeometry(0, 0, 320, 240, 1.0, 1.0);

    @Override
    protected TextEntry createEntry()
    {
        return new WebTextEntry();
    }

    /**
     * Each start and stop is applied once, at the next frame, with the caret when it or the canvas changed.
     */
    @Test
    void testApply()
    {
        final WebTextEntry entry = new WebTextEntry();
        final FakePage page = new FakePage(640, 480, true);

        entry.setCaret(3.0, 4.0, 5.0);
        entry.apply(page, DOUBLE);
        assertEquals("", page.takeCalls());

        entry.start();
        entry.apply(page, DOUBLE);
        entry.apply(page, DOUBLE);
        assertEquals("caret 6 8 10;text true;", page.takeCalls());

        entry.start();
        entry.apply(page, SIMPLE);
        assertEquals("caret 3 4 5;text true;", page.takeCalls());

        entry.stop();
        entry.apply(page, SIMPLE);
        entry.apply(page, SIMPLE);
        assertEquals("text false;", page.takeCalls());
    }

    /**
     * What covers the canvas is counted while the entry is started.
     */
    @Test
    void testCovered()
    {
        final WebTextEntry entry = new WebTextEntry();
        final FakePage page = new FakePage(640, 480, true);
        page.setCovered(200);

        entry.apply(page, DOUBLE);
        assertEquals(0, entry.getCoveredHeight());
        entry.start();
        entry.apply(page, DOUBLE);
        assertEquals(200, entry.getCoveredHeight());
        entry.stop();
        entry.apply(page, DOUBLE);
        assertEquals(0, entry.getCoveredHeight());
    }
}
