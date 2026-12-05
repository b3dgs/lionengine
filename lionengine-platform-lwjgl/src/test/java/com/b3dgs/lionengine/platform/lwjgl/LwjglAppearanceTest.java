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
package com.b3dgs.lionengine.platform.lwjgl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowAppearanceContract;
import com.b3dgs.lionengine.platform.WindowIcon;

/**
 * Binds {@link WindowAppearanceContract} to {@link LwjglAppearance}, and tests what it applies to a window: what
 * changed, once (REQ-PLATFORM-003, ADR-0139).
 */
final class LwjglAppearanceTest extends WindowAppearanceContract
{
    /** Window handle of the tests. */
    private static final long WINDOW = 7L;

    @Override
    protected WindowAppearance createAppearance()
    {
        return new LwjglAppearance();
    }

    /**
     * The engine icon is applied first, the title only once set, and each value is applied once (ADR-0186).
     */
    @Test
    void testApply()
    {
        final LwjglAppearance appearance = new LwjglAppearance();
        final FakeGlfw glfw = new FakeGlfw();

        appearance.apply(glfw, WINDOW);
        assertEquals(0, glfw.getTitleCalls());
        assertEquals(1, glfw.getIconCalls());
        assertArrayEquals(WindowIcon.getEngineIcon().getPixels(), glfw.getIcon().getPixels());

        appearance.setTitle("Fox Hop");
        appearance.setIcon(new WindowIcon(1, 1, new int[]
        {
            0xFF010203
        }));
        appearance.apply(glfw, WINDOW);
        appearance.apply(glfw, WINDOW);

        assertEquals("Fox Hop", glfw.getTitle());
        assertEquals(1, glfw.getTitleCalls());
        assertEquals(2, glfw.getIconCalls());
        assertEquals(0xFF010203, glfw.getIcon().getPixels()[0]);

        appearance.setTitle("Fox Hop 2");
        appearance.apply(glfw, WINDOW);

        assertEquals("Fox Hop 2", glfw.getTitle());
        assertEquals(2, glfw.getTitleCalls());
        assertEquals(2, glfw.getIconCalls());
    }
}
