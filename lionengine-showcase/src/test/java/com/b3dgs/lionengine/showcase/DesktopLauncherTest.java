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
package com.b3dgs.lionengine.showcase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Test the choice of the platform by the launch arguments of {@link DesktopLauncher} (REQ-DOC-001, ADR-0138, ADR-0523).
 */
final class DesktopLauncherTest
{
    /**
     * Without argument no platform is named: the machine chooses.
     */
    @Test
    void testDefault()
    {
        assertEquals("", DesktopLauncher.getPlatform());
    }

    /**
     * An argument chooses its platform, the last one named.
     */
    @Test
    void testArgument()
    {
        final String awt = DesktopLauncher.AWT_ARGUMENT;
        final String lwjgl = DesktopLauncher.LWJGL_ARGUMENT;

        assertEquals(awt, DesktopLauncher.getPlatform(awt));
        assertEquals(lwjgl, DesktopLauncher.getPlatform(lwjgl));
        assertEquals(lwjgl, DesktopLauncher.getPlatform(awt, lwjgl));
        assertEquals(awt, DesktopLauncher.getPlatform(lwjgl, awt));
    }

    /**
     * An unknown argument is refused with its name.
     */
    @Test
    void testUnknownArgument()
    {
        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> DesktopLauncher.getPlatform("--sdl"));

        assertTrue(error.getMessage().endsWith("--sdl"), error.getMessage());
    }

    /**
     * Without {@code --debug} the game is not a development build; with it, wherever it stands, it is.
     */
    @Test
    void testDebug()
    {
        assertFalse(DesktopLauncher.isDebug());
        assertFalse(DesktopLauncher.isDebug(DesktopLauncher.LWJGL_ARGUMENT));
        assertTrue(DesktopLauncher.isDebug(DesktopLauncher.DEBUG_ARGUMENT));
        assertTrue(DesktopLauncher.isDebug(DesktopLauncher.LWJGL_ARGUMENT, DesktopLauncher.DEBUG_ARGUMENT));
    }

    /**
     * {@code --debug} does not change the platform and is not an unknown argument.
     */
    @Test
    void testDebugKeepsPlatform()
    {
        final String debug = DesktopLauncher.DEBUG_ARGUMENT;

        assertEquals("", DesktopLauncher.getPlatform(debug));
        assertEquals(DesktopLauncher.AWT_ARGUMENT, DesktopLauncher.getPlatform(debug, DesktopLauncher.AWT_ARGUMENT));
    }
}
