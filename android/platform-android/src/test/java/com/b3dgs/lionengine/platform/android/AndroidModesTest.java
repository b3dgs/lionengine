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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.platform.DisplayMode;

/**
 * Test the display modes of an Android device on the JVM: the sizes turned to the orientation of the display, the
 * refresh rates rounded, the duplicates left out in the order of the system, and the identifier and exact rate the
 * window asks for each listed mode (REQ-DISPLAY-003, ADR-0061, ADR-0144).
 */
final class AndroidModesTest
{
    /** Tolerance of a float value. */
    private static final float EPSILON = 1.0E-6F;

    /**
     * Creates the test.
     */
    AndroidModesTest()
    {
        super();
    }

    /**
     * The modes of a phone, portrait as the system gives them, are listed in the landscape orientation of its display;
     * a rate of 59.94 Hz is rounded to 60 and the later 60 Hz mode of the same size is left out.
     */
    @Test
    void testTurned()
    {
        final AndroidModes modes = new AndroidModes(new int[]
        {
            1, 2, 3, 4
        }, new int[]
        {
            1080, 1080, 1080, 1440
        }, new int[]
        {
            2400, 2400, 2400, 3200
        }, new float[]
        {
            59.94F, 120.0F, 60.0F, 60.0F
        }, true);

        assertEquals(List.of(new DisplayMode(2400, 1080, 60, DisplayMode.UNKNOWN),
                             new DisplayMode(2400, 1080, 120, DisplayMode.UNKNOWN),
                             new DisplayMode(3200, 1440, 60, DisplayMode.UNKNOWN)),
                     modes.getModes());
        assertEquals(1, modes.getId(new DisplayMode(2400, 1080, 60, 0)));
        assertEquals(2, modes.getId(new DisplayMode(2400, 1080, 120, 0)));
        assertEquals(4, modes.getId(new DisplayMode(3200, 1440, 60, 0)));
        assertEquals(59.94F, modes.getRate(new DisplayMode(2400, 1080, 60, 0)), EPSILON);
        assertEquals(new DisplayMode(2400, 1080, 120, 0), modes.toMode(1080, 2400, 119.88F));
        assertThrows(UnsupportedOperationException.class, () -> modes.getModes().clear());
    }

    /**
     * A mode that is not listed has no identifier and no rate: the window asks for none.
     */
    @Test
    void testNotListed()
    {
        final AndroidModes modes = new AndroidModes(new int[]
        {
            7
        }, new int[]
        {
            800
        }, new int[]
        {
            480
        }, new float[]
        {
            60.0F
        }, false);

        assertEquals(List.of(new DisplayMode(800, 480, 60, 0)), modes.getModes());
        assertEquals(new DisplayMode(800, 480, 50, 0), modes.toMode(800, 480, 50.0F));
        assertEquals(AndroidModes.NO_ID, modes.getId(new DisplayMode(800, 480, 50, 0)));
        assertEquals(AndroidModes.NO_RATE, modes.getRate(new DisplayMode(480, 800, 60, 0)), EPSILON);
    }

    /**
     * Below API 23 the modes are the real size at each supported rate, without identifier.
     */
    @Test
    void testRefreshRatesOnly()
    {
        final AndroidModes modes = new AndroidModes(new int[2], new int[]
        {
            1280, 1280
        }, new int[]
        {
            720, 720
        }, new float[]
        {
            60.0F, 48.0F
        }, false);

        assertEquals(List.of(new DisplayMode(1280, 720, 60, 0), new DisplayMode(1280, 720, 48, 0)), modes.getModes());
        assertEquals(AndroidModes.NO_ID, modes.getId(new DisplayMode(1280, 720, 48, 0)));
        assertEquals(48.0F, modes.getRate(new DisplayMode(1280, 720, 48, 0)), EPSILON);
    }

    /**
     * The sizes are turned when the mode and the display are of different orientations, never for a square mode.
     */
    @Test
    void testIsTurned()
    {
        assertTrue(AndroidModes.isTurned(1080, 2400, 2400, 1080));
        assertTrue(AndroidModes.isTurned(2400, 1080, 1080, 2400));
        assertFalse(AndroidModes.isTurned(1080, 2400, 1080, 2400));
        assertFalse(AndroidModes.isTurned(1280, 720, 1280, 720));
        assertFalse(AndroidModes.isTurned(1000, 1000, 1200, 1000));
        assertTrue(AndroidModes.isTurned(1080, 2400, 2340, 1080));
    }

    /**
     * Arrays of different lengths, or empty, are refused.
     */
    @Test
    void testInvalid()
    {
        final int[] one = new int[1];
        final float[] rate = new float[1];
        final int[] none = new int[0];
        final int[] two = new int[2];
        assertThrows(IllegalArgumentException.class, () -> new AndroidModes(none, none, none, new float[0], false));
        assertThrows(IllegalArgumentException.class, () -> new AndroidModes(one, two, one, rate, false));
        assertThrows(IllegalArgumentException.class, () -> new AndroidModes(one, one, two, rate, false));
        assertThrows(IllegalArgumentException.class, () -> new AndroidModes(one, one, one, new float[2], false));
    }
}
