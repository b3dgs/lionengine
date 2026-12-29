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
package com.b3dgs.lionengine.ecs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link SystemListener} given to a world: told around each system that runs, in order, and of nothing else
 * (REQ-DEBUG-006, ADR-0587).
 */
final class SystemListenerTest
{
    /** The step of the tests, in seconds. */
    private static final double STEP = 0.01;

    /** The world. */
    private final World world = new World();
    /** The calls, in order. */
    private final List<String> calls = new ArrayList<>();
    /** The first system. */
    private final GameSystem first = step -> calls.add("first");
    /** The second system. */
    private final GameSystem second = step -> calls.add("second");
    /** The listener. */
    private final SystemListener listener = new SystemListener()
    {
        @Override
        public void onSystemStart(GameSystem system)
        {
            calls.add("start " + name(system));
        }

        @Override
        public void onSystemEnd(GameSystem system)
        {
            calls.add("end " + name(system));
        }
    };

    /**
     * Returns the name of a system of the test.
     *
     * @param system The system.
     * @return The name.
     */
    private String name(GameSystem system)
    {
        return system == first ? "1" : "2";
    }

    /**
     * The listener is told before and after each system, in the order they run; a disabled system is not told; no
     * listener is told any more once it is removed.
     */
    @Test
    void testOrder()
    {
        world.addSystem(second, 20);
        world.addSystem(first, 10);
        world.setSystemListener(listener);

        world.update(STEP);
        assertEquals(List.of("start 1", "first", "end 1", "start 2", "second", "end 2"), calls);

        calls.clear();
        world.setSystemEnabled(first, false);
        world.update(STEP);
        assertEquals(List.of("start 2", "second", "end 2"), calls);

        calls.clear();
        world.setSystemListener(null);
        world.update(STEP);
        assertEquals(List.of("second"), calls);
    }

    /**
     * The listener is not changed while the systems run.
     */
    @Test
    void testRefusedInsideUpdate()
    {
        world.addSystem(step -> world.setSystemListener(null), 0);

        assertThrows(IllegalStateException.class, () -> world.update(STEP));
    }

    /**
     * The end of a system that throws is not told, and the exception of a listener goes on like the one of a system.
     */
    @Test
    void testFailure()
    {
        final IllegalStateException failure = new IllegalStateException("system failure");
        world.addSystem(step ->
        {
            throw failure;
        }, 0);
        world.setSystemListener(listener);

        assertSame(failure, assertThrows(IllegalStateException.class, () -> world.update(STEP)));
        assertEquals(List.of("start 2"), calls);
        assertThrows(IllegalStateException.class, () -> world.setSystemListener(null));
        assertTrue(calls.size() == 1);
    }
}
