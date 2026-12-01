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
package com.b3dgs.lionengine.examples.render;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.FakeWindowAppearance;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Tests of {@link ExampleWindow}: the title and the icon reach a platform that has a window, and a platform without one
 * is left alone (REQ-PLATFORM-003, REQ-DOC-001).
 */
final class ExampleWindowTest
{
    /**
     * Creates the test.
     */
    ExampleWindowTest()
    {
        super();
    }

    /**
     * Creates a headless platform.
     *
     * @return The platform.
     */
    private static HeadlessPlatform create()
    {
        return new HeadlessPlatform(MovingRectangleDesktop.WIDTH,
                                    MovingRectangleDesktop.HEIGHT,
                                    new DisplayRequest(ScreenMode.WINDOWED,
                                                       null,
                                                       null,
                                                       ScalingPolicy.FIT,
                                                       List.of()),
                                    new Log().getSink());
    }

    /**
     * The title and a 32 by 32 icon with a dark border are set.
     */
    @Test
    void testApply()
    {
        final HeadlessPlatform platform = create();
        final FakeWindowAppearance appearance = new FakeWindowAppearance();
        platform.setCapability(WindowAppearance.class, appearance);

        ExampleWindow.apply(platform);

        assertEquals(ExampleWindow.TITLE, appearance.getTitle());
        assertEquals(ExampleWindow.ICON_SIDE, appearance.getIcon().getWidth());
        assertEquals(0xFF202020, appearance.getIcon().getPixels()[0]);
        assertEquals(0xFFF0C030, appearance.getIcon().getPixels()[ExampleWindow.ICON_SIDE * 8 + 8]);
    }

    /**
     * A platform without the capability is left alone.
     */
    @Test
    void testWithoutWindow()
    {
        assertDoesNotThrow(() -> ExampleWindow.apply(create()));
    }
}
