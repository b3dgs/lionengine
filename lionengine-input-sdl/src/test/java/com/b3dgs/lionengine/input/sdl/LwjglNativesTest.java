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
package com.b3dgs.lionengine.input.sdl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.opentest4j.TestAbortedException;

/**
 * Test {@link LwjglNatives}: the natives are found on every system LWJGL publishes them for, so that the tests that
 * assume them are skipped on Linux x86 only (ADR-0395).
 */
final class LwjglNativesTest
{
    /**
     * Creates the test.
     */
    LwjglNativesTest()
    {
        super();
    }

    /**
     * The natives are shipped unless the system is Linux on a 32-bit x86 processor, read from the system properties
     * and not from LWJGL: a wrong path would fail here on a system that has its natives, instead of skipping tests.
     */
    @Test
    void testShipped()
    {
        final String system = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        final String architecture = System.getProperty("os.arch").toLowerCase(Locale.ROOT);
        final boolean linuxX86 = system.contains("linux")
                                 && ("i386".equals(architecture) || "i686".equals(architecture)
                                     || "x86".equals(architecture));

        assertEquals(Boolean.valueOf(!linuxX86), Boolean.valueOf(LwjglNatives.isShipped()), LwjglNatives.getPath());
        assertTrue(LwjglNatives.getPath().contains("/org/lwjgl/"));
    }

    /**
     * The assumption skips the test where the natives are not shipped, and does nothing elsewhere.
     */
    @Test
    void testAssume()
    {
        if (LwjglNatives.isShipped())
        {
            LwjglNatives.assume();
        }
        else
        {
            assertThrows(TestAbortedException.class, LwjglNatives::assume);
        }
    }
}
