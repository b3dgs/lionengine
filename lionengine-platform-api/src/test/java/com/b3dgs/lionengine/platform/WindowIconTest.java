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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link WindowIcon}: the pixels are copied in and out, the size is checked, the engine icon is read from the
 * resources (REQ-PLATFORM-003, ADR-0139, ADR-0186).
 */
final class WindowIconTest
{
    /**
     * Creates the test.
     */
    WindowIconTest()
    {
        super();
    }

    /**
     * The pixels are copied when created and when read, and only {@code width * height} are kept.
     */
    @Test
    void testCopy()
    {
        final int[] source =
        {
            1, 2, 3, 4, 5
        };
        final WindowIcon icon = new WindowIcon(2, 2, source);

        source[0] = 99;
        final int[] read = icon.getPixels();
        read[1] = 99;

        assertEquals(2, icon.getWidth());
        assertEquals(2, icon.getHeight());
        assertArrayEquals(new int[]
        {
            1, 2, 3, 4
        }, icon.getPixels());
    }

    /**
     * A size that is not positive, missing or short pixels are refused.
     */
    @Test
    void testRefusals()
    {
        final int[] pixels = new int[4];

        assertThrows(IllegalArgumentException.class, () -> new WindowIcon(0, 2, pixels));
        assertThrows(IllegalArgumentException.class, () -> new WindowIcon(2, -1, pixels));
        assertThrows(IllegalArgumentException.class, () -> new WindowIcon(2, 2, null));
        assertThrows(IllegalArgumentException.class, () -> new WindowIcon(3, 2, pixels));
        assertThrows(IllegalArgumentException.class, () -> new WindowIcon(Integer.MAX_VALUE, Integer.MAX_VALUE, pixels));
    }

    /**
     * The engine icon is the 64 by 64 lion head: a transparent corner outside the rounded tile, the dark tile, the
     * orange mane; one instance (ADR-0186).
     */
    @Test
    void testEngineIcon()
    {
        final WindowIcon icon = WindowIcon.getEngineIcon();
        final int[] pixels = icon.getPixels();

        assertEquals(64, icon.getWidth());
        assertEquals(64, icon.getHeight());
        assertEquals(0, pixels[0] >>> 24);
        assertEquals(0xFF14110F, pixels[64 * 60 + 32]);
        assertEquals(0xFFFF9800, pixels[64 * 32 + 32]);
        assertSame(icon, WindowIcon.getEngineIcon());
    }
}
