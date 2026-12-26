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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.LogSink;

/**
 * Tests of {@link LwjglProbe} over a fake GLFW, without natives nor display (ADR-0523).
 */
final class LwjglProbeTest
{
    /** What was logged: the level, the message and the reason. */
    private final List<String> logged = new ArrayList<>();
    /** Log sink of the test. */
    private final LogSink sink = (level, message, error) ->
    {
        logged.add(level + " " + message + ": " + error.getMessage());
    };

    /**
     * A system that opens the window is available: nothing is logged, and GLFW is terminated.
     */
    @Test
    void testAvailable()
    {
        final FakeGlfw glfw = new FakeGlfw();

        assertTrue(LwjglProbe.isAvailable(glfw, sink));
        assertEquals(1, glfw.getInits());
        assertEquals(1, glfw.getTerminations());
        assertFalse(glfw.isOpen());
        assertEquals(List.of(), logged);
    }

    /**
     * Without display the platform is not available, and the reason is logged.
     */
    @Test
    void testNoDisplay()
    {
        final FakeGlfw glfw = new FakeGlfw();
        glfw.setInitFailure("No display");

        assertFalse(LwjglProbe.isAvailable(glfw, sink));
        assertEquals(List.of("WARNING " + LwjglProbe.UNAVAILABLE + ": No display"), logged);
    }

    /**
     * Without the OpenGL context the platform is not available, the reason is logged and GLFW is terminated.
     */
    @Test
    void testNoContext()
    {
        final FakeGlfw glfw = new FakeGlfw();
        glfw.setWindowFailure("The context is 1.1");

        assertFalse(LwjglProbe.isAvailable(glfw, sink));
        assertEquals(1, glfw.getTerminations());
        assertEquals(List.of("WARNING " + LwjglProbe.UNAVAILABLE + ": The context is 1.1"), logged);
    }

    /**
     * The log sink is needed.
     */
    @Test
    void testArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> LwjglPlatform.isAvailable(null));
    }
}
