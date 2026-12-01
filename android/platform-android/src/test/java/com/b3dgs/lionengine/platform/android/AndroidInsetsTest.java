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
package com.b3dgs.lionengine.platform.android;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.platform.ScreenMode;

/**
 * Test the insets of the window on the JVM: the margins of the surface in each screen mode and the window size of the
 * windowed screen mode (REQ-DISPLAY-001, REQ-DISPLAY-011, ADR-0144).
 */
final class AndroidInsetsTest
{
    /** Status bar at the top and navigation bar at the bottom of a portrait phone. */
    private static final int[] BARS =
    {
        0, 63, 0, 126
    };
    /** Camera hole at the top, deeper than the status bar. */
    private static final int[] CUTOUT =
    {
        0, 80, 0, 0
    };

    /**
     * Creates the test.
     */
    AndroidInsetsTest()
    {
        super();
    }

    /**
     * The windowed screen mode keeps the surface inside the bars and the cutout, the others inside the cutout only.
     */
    @Test
    void testMargins()
    {
        final AndroidInsets insets = new AndroidInsets(BARS, CUTOUT);

        assertEquals(0, insets.getMargin(ScreenMode.WINDOWED, AndroidInsets.LEFT));
        assertEquals(80, insets.getMargin(ScreenMode.WINDOWED, AndroidInsets.TOP));
        assertEquals(126, insets.getMargin(ScreenMode.WINDOWED, AndroidInsets.BOTTOM));
        assertEquals(80, insets.getMargin(ScreenMode.FULL_WINDOW, AndroidInsets.TOP));
        assertEquals(0, insets.getMargin(ScreenMode.FULL_WINDOW, AndroidInsets.BOTTOM));
        assertEquals(80, insets.getMargin(ScreenMode.FULL_SCREEN, AndroidInsets.TOP));
        assertEquals(0, insets.getMargin(ScreenMode.FULL_SCREEN, AndroidInsets.RIGHT));
        for (int side = 0; side < AndroidInsets.SIDES; side++)
        {
            assertEquals(0, AndroidInsets.NONE.getMargin(ScreenMode.WINDOWED, side));
        }
    }

    /**
     * The window size of the windowed screen mode is the space less its margins, whatever the screen mode, at least one
     * pixel; the arrays given are copied.
     */
    @Test
    void testWindowSize()
    {
        final int[] bars = BARS.clone();
        final AndroidInsets insets = new AndroidInsets(bars, CUTOUT);
        bars[AndroidInsets.TOP] = 500;

        assertEquals(1080, insets.getWindowWidth(1080));
        assertEquals(2400 - 80 - 126, insets.getWindowHeight(2400));
        assertEquals(1, insets.getWindowHeight(100));
        assertEquals(1, new AndroidInsets(new int[]
        {
            600, 0, 600, 0
        }, new int[AndroidInsets.SIDES]).getWindowWidth(1080));
    }

    /**
     * Arrays of another length than four and negative insets are refused.
     */
    @Test
    void testInvalid()
    {
        final int[] three = new int[3];
        final int[] four = new int[AndroidInsets.SIDES];
        final int[] negative =
        {
            0, -1, 0, 0
        };
        assertThrows(IllegalArgumentException.class, () -> new AndroidInsets(three, four));
        assertThrows(IllegalArgumentException.class, () -> new AndroidInsets(four, three));
        assertThrows(IllegalArgumentException.class, () -> new AndroidInsets(negative, four));
        assertThrows(IllegalArgumentException.class, () -> new AndroidInsets(four, negative));
    }
}
