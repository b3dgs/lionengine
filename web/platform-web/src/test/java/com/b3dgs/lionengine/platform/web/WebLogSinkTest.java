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
package com.b3dgs.lionengine.platform.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.LogLevel;

/**
 * Test the text and the method of the console of each entry on the JVM (REQ-RT-011, ADR-0545).
 */
final class WebLogSinkTest
{
    /**
     * Each level has its method of the console.
     */
    @Test
    void testMethod()
    {
        assertEquals("error", WebLogSink.method(LogLevel.ERROR));
        assertEquals("warn", WebLogSink.method(LogLevel.WARNING));
        assertEquals("info", WebLogSink.method(LogLevel.INFO));
        assertEquals("debug", WebLogSink.method(LogLevel.DEBUG));
    }

    /**
     * The error comes after the message, with its stack.
     */
    @Test
    void testFormat()
    {
        assertEquals("lionengine: text", WebLogSink.format("text", null));
        final String text = WebLogSink.format("text", new IllegalStateException("cause"));
        assertTrue(text.startsWith("lionengine: text\njava.lang.IllegalStateException: cause"), text);
        assertTrue(text.contains("testFormat"), text);
    }
}
