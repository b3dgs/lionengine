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
package com.b3dgs.lionengine.examples.composition;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.composition.LaunchOptions;

/**
 * Tests {@link WindowIconExample}: the options hold the image of the hero (REQ-DOC-001).
 */
final class WindowIconExampleTest
{
    /** Side of the image, in pixels. */
    private static final int SIDE = 16;

    /**
     * Creates the test.
     */
    WindowIconExampleTest()
    {
        super();
    }

    /**
     * The icon has the size of the image, and is drawn.
     */
    @Test
    void testIcon()
    {
        final LaunchOptions options = WindowIconExample.createOptions(PlatformGameExample.createResources());

        assertEquals(WindowIconExample.TITLE, options.title());
        assertEquals(SIDE, options.icon().getWidth());
        assertEquals(SIDE, options.icon().getHeight());
        assertEquals(0xFF, Arrays.stream(options.icon().getPixels()).map(pixel -> pixel >>> 24).max().orElse(0));
    }
}
