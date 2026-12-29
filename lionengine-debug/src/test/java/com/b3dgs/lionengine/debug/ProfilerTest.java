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
package com.b3dgs.lionengine.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.World;

/**
 * Tests of {@link Profiler}, with a clock the test moves (REQ-DEBUG-006, ADR-0587).
 */
final class ProfilerTest
{
    /** Nanoseconds in a millisecond. */
    private static final long MILLI = 1_000_000L;
    /** Tolerance of the times, in seconds. */
    private static final double EPSILON = 1.0E-12;
    /** Frames of the window. */
    private static final int WINDOW = 3;
    /** Tolerance of the allocation measure, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 64L;
    /** The step of the worlds, in seconds. */
    private static final double STEP = 0.01;

    /** The clock, in nanoseconds. */
    private long now;
    /** The profiler. */
    private final Profiler profiler = new Profiler(() -> now, WINDOW);

    /**
     * Lets time pass.
     *
     * @param millis The time, in milliseconds.
     */
    private void pass(long millis)
    {
        now += millis * MILLI;
    }

    /**
     * Runs a section that holds no other.
     *
     * @param name The name.
     * @param millis The time it takes, in milliseconds.
     */
    private void section(String name, long millis)
    {
        profiler.begin(name);
        pass(millis);
        profiler.end();
    }

    /**
     * Returns the names of the sections, each after two spaces per section that holds it.
     *
     * @return The names, separated by commas.
     */
    private String tree()
    {
        final StringBuilder text = new StringBuilder();
        for (int i = 0; i < profiler.getCount(); i++)
        {
            text.append(i == 0 ? "" : ",").append("  ".repeat(profiler.getDepth(i))).append(profiler.getName(i));
        }
        return text.toString();
    }

    /**
     * The sections are read in the order of their tree, whatever the moment they are found, and a section holds the
     * time of those in it.
     */
    @Test
    void testTree()
    {
        profiler.begin("update");
        section("physics", 2L);
        pass(1L);
        section("ai", 3L);
        profiler.end();
        section("render", 4L);
        profiler.frame();
        profiler.begin("update");
        profiler.begin("physics");
        section("solver", 1L);
        profiler.end();
        section("sound", 1L);
        profiler.end();
        section("ai", 5L);
        profiler.frame();

        assertEquals("update,  physics,    solver,  ai,  sound,render,ai", tree());
        assertEquals(2, profiler.getFrames());
        assertEquals(0.004, profiler.getAverageSeconds(0), EPSILON);
        assertEquals(0.006, profiler.getMaxSeconds(0), EPSILON);
        assertEquals(0.0015, profiler.getAverageSeconds(1), EPSILON);
        assertEquals(1, profiler.getCalls(0));
        assertEquals(0, profiler.getCalls(5));
    }

    /**
     * The calls of a section in a frame add their times; the times are those of the frames ended, the oldest frame
     * leaving a full window.
     */
    @Test
    void testWindow()
    {
        section("step", 6L);
        section("step", 3L);
        assertEquals(0.0, profiler.getAverageSeconds(0), EPSILON);
        assertEquals(0, profiler.getFrames());
        profiler.frame();
        assertEquals(0.009, profiler.getAverageSeconds(0), EPSILON);
        assertEquals(2, profiler.getCalls(0));

        profiler.frame();
        assertEquals(0.0045, profiler.getAverageSeconds(0), EPSILON);
        section("step", 3L);
        profiler.frame();
        assertEquals(WINDOW, profiler.getFrames());
        assertEquals(0.004, profiler.getAverageSeconds(0), EPSILON);
        assertEquals(0.009, profiler.getMaxSeconds(0), EPSILON);

        profiler.frame();
        assertEquals(WINDOW, profiler.getFrames());
        assertEquals(0.001, profiler.getAverageSeconds(0), EPSILON);
        assertEquals(0.003, profiler.getMaxSeconds(0), EPSILON);
    }

    /**
     * Given to a world, the profiler measures each system in the section open, named by the game, or after its class,
     * a lambda after the class that writes it; two systems of one class are two sections.
     */
    @Test
    void testSystems()
    {
        final World world = new World();
        final GameSystem named = step -> pass(2L);
        world.addSystem(new Waiting(), 0);
        world.addSystem(new Waiting(), 1);
        world.addSystem(named, 2);
        world.addSystem(step -> section("inside", 5L), 3);
        profiler.setName(named, "old");
        profiler.setName(named, "gravity");
        world.setSystemListener(profiler);

        profiler.begin("update");
        world.update(STEP);
        profiler.end();
        profiler.frame();

        assertEquals("update,  ProfilerTest$Waiting,  ProfilerTest$Waiting,  gravity,  ProfilerTest,    inside",
                     tree());
        assertEquals(0.009, profiler.getAverageSeconds(0), EPSILON);
        assertEquals(0.001, profiler.getAverageSeconds(2), EPSILON);
        assertEquals(0.002, profiler.getAverageSeconds(3), EPSILON);
        assertEquals(0.005, profiler.getAverageSeconds(5), EPSILON);
    }

    /**
     * A system ends the sections it begins.
     */
    @Test
    void testSystemLeavesSectionOpen()
    {
        final World world = new World();
        world.addSystem(step -> profiler.begin("lost"), 0);
        world.setSystemListener(profiler);

        final Throwable failure = assertThrows(IllegalStateException.class, () -> world.update(STEP));
        assertEquals("Section still open: lost after the system ProfilerTest", failure.getMessage());
    }

    /**
     * Disabled or enabled, the profiler changes at the end of the frame, never inside a section, and keeps its window.
     */
    @Test
    void testEnabled()
    {
        profiler.begin("update");
        profiler.setEnabled(false);
        assertFalse(profiler.isEnabled());
        pass(1L);
        profiler.end();
        profiler.frame();
        assertEquals(0.001, profiler.getAverageSeconds(0), EPSILON);

        final World world = new World();
        world.addSystem(new Waiting(), 0);
        world.setSystemListener(profiler);
        profiler.begin("other");
        world.update(STEP);
        profiler.setEnabled(true);
        assertTrue(profiler.isEnabled());
        profiler.end();
        profiler.frame();
        assertEquals("update", tree());
        assertEquals(1, profiler.getFrames());

        section("other", 1L);
        profiler.frame();
        assertEquals("update,other", tree());
    }

    /**
     * Sections must be balanced, in the frame that runs them.
     */
    @Test
    void testUnbalanced()
    {
        assertThrows(IllegalStateException.class, profiler::end);
        profiler.begin("update");
        assertThrows(IllegalStateException.class, profiler::frame);
        assertThrows(IllegalStateException.class, profiler::clear);
        profiler.end();
        profiler.frame();
        assertEquals(1, profiler.getFrames());
    }

    /**
     * Clearing forgets the sections and the frames.
     */
    @Test
    void testClear()
    {
        section("update", 9L);
        profiler.frame();
        profiler.clear();
        assertEquals(0, profiler.getCount());
        assertEquals(0, profiler.getFrames());

        section("render", 1L);
        assertEquals(0.0, profiler.getMaxSeconds(0), EPSILON);
        profiler.frame();
        assertEquals("render", tree());
        assertEquals(0.001, profiler.getAverageSeconds(0), EPSILON);
    }

    /**
     * The text has a line per section, shifted by its depth, with its mean time, its longest time and its calls.
     */
    @Test
    void testWrite()
    {
        profiler.begin("update");
        now += 50_000L;
        section("physics", 1L);
        profiler.end();
        profiler.frame();
        section("update", 12L);
        section("update", 0L);
        profiler.frame();

        final StringBuilder text = new StringBuilder("> ");
        profiler.write(text);

        assertEquals("> update  6.53 ms  max 12.00 ms  x2\n  physics  0.50 ms  max 1.00 ms  x0\n", text.toString());
    }

    /**
     * The sections kept when there are too many are the longest ones, the first of two equal ones, whatever their
     * place.
     */
    @Test
    void testLongest()
    {
        section("a", 1L);
        section("b", 5L);
        section("c", 1L);
        section("d", 7L);
        profiler.frame();

        assertTrue(profiler.isAmongLongest(0, 3));
        assertTrue(profiler.isAmongLongest(1, 3));
        assertFalse(profiler.isAmongLongest(2, 3));
        assertTrue(profiler.isAmongLongest(3, 1));
        assertFalse(profiler.isAmongLongest(1, 1));
    }

    /**
     * Wrong arguments are refused.
     */
    @Test
    void testRefused()
    {
        final StringBuilder text = new StringBuilder();
        final GameSystem system = new Waiting();
        assertThrows(IllegalArgumentException.class, () -> new Profiler(null, 1));
        assertThrows(IllegalArgumentException.class, () -> new Profiler(() -> now, 0));
        assertThrows(IllegalArgumentException.class, () -> new Profiler(() -> now, FrameStats.MAX_FRAMES + 1));
        assertThrows(IllegalArgumentException.class, () -> profiler.begin(null));
        assertThrows(IllegalArgumentException.class, () -> profiler.setName(null, "name"));
        assertThrows(IllegalArgumentException.class, () -> profiler.setName(system, null));
        assertThrows(IllegalArgumentException.class, () -> profiler.write(null));
        assertThrows(IllegalArgumentException.class, () -> profiler.writeSection(null, 0));
        assertThrows(IllegalArgumentException.class, () -> profiler.writeSection(text, 0));
        assertThrows(IllegalArgumentException.class, () -> profiler.getName(-1));
    }

    /**
     * With the clock of the system, once each section was called, a measured frame of a world allocates nothing.
     */
    @Test
    void testAllocation()
    {
        final Profiler real = new Profiler();
        final World world = new World();
        world.addSystem(new Waiting(), 0);
        world.addSystem(new Waiting(), 1);
        world.setSystemListener(real);
        final Runnable frame = () ->
        {
            for (int i = 0; i < FrameStats.DEFAULT_FRAMES; i++)
            {
                real.begin("update");
                world.update(STEP);
                real.end();
                real.frame();
            }
        };

        final long bytes = AllocationMeasure.steadyState(frame, ALLOCATION_TOLERANCE);

        assertTrue(bytes <= ALLOCATION_TOLERANCE, () -> "Allocated: " + bytes);
        assertEquals(FrameStats.DEFAULT_FRAMES, real.getFrames());
        assertEquals(3, real.getCount());
    }

    /**
     * A system that takes one millisecond of the clock of the test.
     */
    private final class Waiting implements GameSystem
    {
        /**
         * Creates the system.
         */
        Waiting()
        {
            super();
        }

        @Override
        public void update(double stepSeconds)
        {
            pass(1L);
        }
    }
}
