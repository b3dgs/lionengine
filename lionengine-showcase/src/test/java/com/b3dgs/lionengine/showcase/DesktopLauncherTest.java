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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.Test;

/**
 * Test the choice of the platform by the launch arguments of {@link DesktopLauncher} (REQ-DOC-001, ADR-0138, ADR-0523).
 */
final class DesktopLauncherTest
{
    /** An LWJGL platform that can run. */
    private static final BooleanSupplier AVAILABLE = () -> true;
    /** An LWJGL platform that cannot run. */
    private static final BooleanSupplier MISSING = () -> false;
    /** An LWJGL platform that must not be asked. */
    private static final BooleanSupplier UNASKED = () ->
    {
        throw new IllegalStateException("The launch arguments choose the platform");
    };

    /**
     * Without argument the LWJGL platform is chosen where it is available, the AWT one elsewhere.
     */
    @Test
    void testDefault()
    {
        assertTrue(DesktopLauncher.isLwjgl(AVAILABLE));
        assertFalse(DesktopLauncher.isLwjgl(MISSING));
    }

    /**
     * An argument chooses its platform without asking whether LWJGL is available, the last one named.
     */
    @Test
    void testArgument()
    {
        assertFalse(DesktopLauncher.isLwjgl(UNASKED, DesktopLauncher.AWT_ARGUMENT));
        assertTrue(DesktopLauncher.isLwjgl(UNASKED, DesktopLauncher.LWJGL_ARGUMENT));
        assertTrue(DesktopLauncher.isLwjgl(UNASKED, DesktopLauncher.AWT_ARGUMENT, DesktopLauncher.LWJGL_ARGUMENT));
        assertFalse(DesktopLauncher.isLwjgl(UNASKED, DesktopLauncher.LWJGL_ARGUMENT, DesktopLauncher.AWT_ARGUMENT));
    }

    /**
     * An unknown argument is refused with its name.
     */
    @Test
    void testUnknownArgument()
    {
        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> DesktopLauncher.isLwjgl(UNASKED, "--sdl"));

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
        assertTrue(DesktopLauncher.isLwjgl(AVAILABLE, DesktopLauncher.DEBUG_ARGUMENT));
        assertFalse(DesktopLauncher.isLwjgl(MISSING, DesktopLauncher.DEBUG_ARGUMENT));
        assertFalse(DesktopLauncher.isLwjgl(UNASKED, DesktopLauncher.DEBUG_ARGUMENT, DesktopLauncher.AWT_ARGUMENT));
    }
}
