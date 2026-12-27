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
package com.b3dgs.lionengine.examples.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Collections;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.FakeSafeArea;
import com.b3dgs.lionengine.platform.SafeArea;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Runs {@link SafeAreaExample} on a headless platform with and without the safe area, the frame shown 4 times larger
 * between two bars of 20 device pixels (REQ-DOC-001, ADR-0020).
 */
final class SafeAreaExampleTest
{
    /** Tolerance of the positions, in logical-frame pixels. */
    private static final double EPSILON = 1.0e-9;
    /** Vertical position of the button in the corner. */
    private static final double CORNER_Y = 88.0;

    /**
     * Creates the example on a started headless platform.
     *
     * @param area The safe area, {@code null} for none.
     * @return The example.
     */
    private static SafeAreaExample create(SafeArea area)
    {
        final HeadlessPlatform platform = new HeadlessPlatform(SafeAreaExample.WIDTH,
                                                               SafeAreaExample.HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  new WindowSize(680, 480),
                                                                                  ScalingPolicy.FIT,
                                                                                  Collections.emptyList()),
                                                               new Log().getSink());
        if (area != null)
        {
            platform.setCapability(SafeArea.class, area);
        }
        platform.start(new ManualLoopDriver(), new InboxSpy());
        return new SafeAreaExample(platform);
    }

    /**
     * Without the capability the button is in the corner of the frame.
     */
    @Test
    void testWithoutArea()
    {
        final SafeAreaExample example = create(null);

        assertEquals(0.0, example.getX(), EPSILON);
        assertEquals(CORNER_Y, example.getY(), EPSILON);
    }

    /**
     * The insets move the button by their part inside the frame, in logical-frame pixels.
     */
    @Test
    void testInsets()
    {
        final FakeSafeArea area = new FakeSafeArea();
        area.setInsets(60, 0, 60, 48);

        final SafeAreaExample example = create(area);

        assertEquals(10.0, example.getX(), EPSILON);
        assertEquals(CORNER_Y - 12.0, example.getY(), EPSILON);
    }

    /**
     * A change of the insets is followed at the next read; an inset that ends in the bar beside the frame moves
     * nothing.
     */
    @Test
    void testChange()
    {
        final FakeSafeArea area = new FakeSafeArea();
        final SafeAreaExample example = create(area);
        assertEquals(0.0, example.getX(), EPSILON);
        assertEquals(CORNER_Y, example.getY(), EPSILON);

        area.setInsets(100, 0, 0, 80);
        assertEquals(20.0, example.getX(), EPSILON);
        assertEquals(CORNER_Y - 20.0, example.getY(), EPSILON);
        area.setInsets(16, 0, 0, 0);

        assertEquals(0.0, example.getX(), EPSILON);
        assertEquals(CORNER_Y, example.getY(), EPSILON);
    }
}
