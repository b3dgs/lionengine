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
package com.b3dgs.lionengine.platform.ios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.LogLevel;

/**
 * Test the text of the messages on the JVM (REQ-CORE-006, ADR-0543).
 */
final class IosLogSinkTest
{
    /**
     * A message is led by the tag and its level, and its error follows with its stack trace.
     */
    @Test
    void testFormat()
    {
        assertEquals("lionengine WARNING: 100 % done", IosLogSink.format(LogLevel.WARNING, "100 % done", null));
        final String text = IosLogSink.format(LogLevel.ERROR, "Broken", new IllegalStateException("why"));
        assertTrue(text.startsWith("lionengine ERROR: Broken\njava.lang.IllegalStateException: why"), text);
        assertTrue(text.contains("testFormat"), text);
    }
}
