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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Test {@link DisplayModes}: the offered display modes and the search of the nearest one (ADR-0006, ADR-0061,
 * REQ-DISPLAY-003).
 */
final class DisplayModesTest
{
    /**
     * A display mode matches a request of the same size, and of the same refresh rate and bit depth where they are
     * known (ADR-0061).
     */
    @Test
    void testMatches()
    {
        final DisplayMode mode = new DisplayMode(1920, 1080, 60, 32);

        assertTrue(DisplayModes.matches(mode, mode));
        assertTrue(DisplayModes.matches(new DisplayMode(1920, 1080, 0, 0), mode));
        assertTrue(DisplayModes.matches(new DisplayMode(1920, 1080, 60, 0), mode));
        assertTrue(DisplayModes.matches(new DisplayMode(1920, 1080, 0, 32), mode));
        assertFalse(DisplayModes.matches(new DisplayMode(1920, 1080, 75, 0), mode));
        assertFalse(DisplayModes.matches(new DisplayMode(1920, 1080, 0, 16), mode));
        assertFalse(DisplayModes.matches(new DisplayMode(1920, 1000, 60, 32), mode));
        assertFalse(DisplayModes.matches(new DisplayMode(1900, 1080, 60, 32), mode));
        assertFalse(DisplayModes.matches(mode, new DisplayMode(1920, 1080, 0, 0)));
    }

    /**
     * The display modes are copied in order without duplicates; none is selected until they are set, and a request
     * without display mode keeps the current one (ADR-0061).
     */
    @Test
    void testDisplayModes()
    {
        final DisplayModes modes = new DisplayModes();
        final DisplayMode large = new DisplayMode(1920, 1080, 60, 32);
        final DisplayMode small = new DisplayMode(640, 480, 60, 32);
        final DisplayMode requested = new DisplayMode(800, 600, 60, 32);
        assertTrue(modes.get().isEmpty());
        assertEquals(large, modes.select(requested, large));

        final List<DisplayMode> given = new ArrayList<>(List.of(small, large, small));
        modes.set(given);
        given.clear();

        assertEquals(List.of(small, large), modes.get());
        final List<DisplayMode> listed = modes.get();
        assertThrows(UnsupportedOperationException.class, () -> listed.add(small));
        assertEquals(large, modes.select(null, large));
        assertEquals(small, modes.select(requested, large));
        assertThrows(IllegalArgumentException.class, () -> modes.set(null));
        final List<DisplayMode> empty = List.of();
        final List<DisplayMode> withNull = Collections.singletonList(null);
        assertThrows(IllegalArgumentException.class, () -> modes.set(empty));
        assertThrows(IllegalArgumentException.class, () -> modes.set(withNull));
    }

    /**
     * The selection takes the exact mode, then the nearest size, then the nearest refresh rate, then the nearest bit
     * depth, then the first offered; an unknown requested value is compared to the current mode's (ADR-0006,
     * ADR-0061).
     */
    @Test
    void testSelectDisplayMode()
    {
        final DisplayModes modes = new DisplayModes();
        final DisplayMode hd60 = new DisplayMode(1280, 720, 60, 32);
        final DisplayMode hd75 = new DisplayMode(1280, 720, 75, 32);
        final DisplayMode hd75low = new DisplayMode(1280, 720, 75, 16);
        final DisplayMode full = new DisplayMode(1920, 1080, 60, 32);
        final DisplayMode wide = new DisplayMode(1366, 768, 60, 32);
        modes.set(List.of(full, hd75low, hd75, hd60, wide));

        assertEquals(hd75, modes.select(hd75, full));
        assertEquals(hd60, modes.select(new DisplayMode(1280, 720, 0, 0), full));
        assertEquals(hd75, modes.select(new DisplayMode(1280, 720, 0, 0), hd75));
        assertEquals(hd75, modes.select(new DisplayMode(1280, 720, 72, 0), full));
        assertEquals(hd75low, modes.select(new DisplayMode(1280, 720, 75, 15), full));
        assertEquals(hd75low, modes.select(new DisplayMode(1280, 720, 75, 24), full));
        assertEquals(wide, modes.select(new DisplayMode(1360, 760, 60, 32), full));
        assertEquals(full, modes.select(new DisplayMode(3840, 2160, 60, 32), full));
        assertEquals(hd60, modes.select(new DisplayMode(640, 480, 60, 32), full));
    }
}
