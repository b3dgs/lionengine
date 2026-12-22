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
package com.b3dgs.lionengine.showcase.hollow.app;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.showcase.DesktopLauncher;

/**
 * Tests of the desktop launcher that run without a display: an unknown launch argument is refused before any window
 * opens, and the launcher cannot be created. The launch in a real window is tested by {@link LaunchTest}
 * (REQ-DOC-001, ADR-0138).
 */
final class GrimHollowTest
{
    /**
     * Creates the test.
     */
    GrimHollowTest()
    {
        super();
    }

    /**
     * An argument that is neither of the two platforms is refused, and says which one it was.
     */
    @Test
    void testUnknownArgument()
    {
        final IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
                                                              () -> GrimHollow.main("--vulkan"));

        assertTrue(refused.getMessage().contains("--vulkan"));
        assertTrue(refused.getMessage().contains(DesktopLauncher.AWT_ARGUMENT));
        assertTrue(refused.getMessage().contains(DesktopLauncher.LWJGL_ARGUMENT));
    }

    /**
     * The launcher is a function of the launch arguments, never an object.
     *
     * @throws ReflectiveOperationException If the constructor cannot be called.
     */
    @Test
    void testPrivateConstructor() throws ReflectiveOperationException
    {
        final Constructor<GrimHollow> constructor = GrimHollow.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final InvocationTargetException thrown = assertThrows(InvocationTargetException.class, constructor::newInstance);

        assertInstanceOf(UnsupportedOperationException.class, thrown.getCause());
    }
}
