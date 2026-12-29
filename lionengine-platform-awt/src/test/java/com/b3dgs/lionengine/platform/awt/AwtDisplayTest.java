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
package com.b3dgs.lionengine.platform.awt;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Insets;
import java.awt.Rectangle;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.platform.DisplayMode;

/**
 * Test the conversions of {@link AwtDisplay} and of the window size of {@link AwtWindow}, without display (ADR-0022,
 * ADR-0102); the resolution of a request is tested on the shared display state of {@code platform-api}.
 */
final class AwtDisplayTest
{
    /** Display mode of the monitor. */
    private static final DisplayMode MODE = new DisplayMode(1920, 1080, 60, 32);

    /**
     * The largest window content is the usable area less the decorations, in device pixels (ADR-0102).
     */
    @Test
    void testMaxContent()
    {
        final Rectangle usable = new Rectangle(0, 0, 1920, 1040);
        final Insets decorations = new Insets(30, 4, 4, 4);
        assertEquals(1912, AwtWindow.getMaxContent(usable, decorations, 1.0, true));
        assertEquals(1006, AwtWindow.getMaxContent(usable, decorations, 1.0, false));
        assertEquals(2868, AwtWindow.getMaxContent(usable, decorations, 1.5, true));
        assertEquals(1, AwtWindow.getMaxContent(new Rectangle(0, 0, 4, 4), decorations, 1.0, false));
    }

    /**
     * AWT's unknown refresh rate and multiple bit depth become {@link DisplayMode#UNKNOWN}.
     */
    @Test
    void testConvert()
    {
        assertEquals(new DisplayMode(800, 600, DisplayMode.UNKNOWN, DisplayMode.UNKNOWN),
                     AwtDisplay.convert(new java.awt.DisplayMode(800,
                                                                 600,
                                                                 java.awt.DisplayMode.BIT_DEPTH_MULTI,
                                                                 java.awt.DisplayMode.REFRESH_RATE_UNKNOWN)));
        assertEquals(MODE, AwtDisplay.convert(new java.awt.DisplayMode(1920, 1080, 32, 60)));
    }

    /**
     * The modes of the monitor are offered as they are; a Retina display of macOS, whose current mode is in points,
     * offers its desktop mode only, in device pixels (ADR-0572).
     */
    @Test
    void testModes()
    {
        final java.awt.DisplayMode[] listed =
        {
            new java.awt.DisplayMode(800, 600, 32, 60), new java.awt.DisplayMode(1440, 900, 32, 60)
        };
        final DisplayMode points = AwtDisplay.convert(listed[1]);
        assertEquals(List.of(AwtDisplay.convert(listed[0]), points), AwtDisplay.getModes(listed, points, 1.0));
        assertEquals(List.of(points), AwtDisplay.getModes(new java.awt.DisplayMode[0], points, 1.0));

        final double scale = AwtDisplay.getPointScale("Mac OS X", 2.0);
        final DisplayMode desktop = AwtDisplay.scale(points, scale);
        assertEquals(new DisplayMode(2880, 1800, 60, 32), desktop);
        assertEquals(List.of(desktop), AwtDisplay.getModes(listed, desktop, scale));
        assertEquals(1.0, AwtDisplay.getPointScale("Windows 11", 2.0));
    }
}
