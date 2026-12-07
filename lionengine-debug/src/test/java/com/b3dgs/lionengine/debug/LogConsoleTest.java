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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.LogSink;

/**
 * Test of {@link LogConsole}.
 */
final class LogConsoleTest
{
    /** Messages written by the threads of the concurrency test. */
    private static final int MESSAGES = 2000;
    /** Tolerance of the allocation measure, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 64L;

    /**
     * Returns the text of a line.
     *
     * @param console The console.
     * @param index The index of the line.
     * @return Its text.
     */
    private static String line(LogConsole console, int index)
    {
        final StringBuilder text = new StringBuilder();
        console.appendLine(index, text);
        return text.toString();
    }

    /**
     * The messages are kept, the oldest first, with their levels, and given unchanged to the next sink.
     */
    @Test
    void testWrite()
    {
        final List<String> forwarded = new ArrayList<>();
        final LogSink next = (level, message, error) -> forwarded.add(level + " " + message + " " + error);
        final LogConsole console = new LogConsole(next);
        final Log log = new Log(console);
        log.setLevel(LogLevel.DEBUG);

        log.log(LogLevel.INFO, "Loaded:", 3);
        log.log(LogLevel.WARNING, "Slow");

        assertEquals(LogConsole.DEFAULT_LINES, console.getCapacity());
        assertEquals(LogConsole.DEFAULT_COLUMNS, console.getColumns());
        assertSame(next, console.getNext());
        assertEquals(2, console.getLineCount());
        assertEquals("Loaded: 3", line(console, 0));
        assertEquals(LogLevel.INFO, console.getLevel(0));
        assertEquals("Slow", line(console, 1));
        assertEquals(LogLevel.WARNING, console.getLevel(1));
        assertEquals(List.of("INFO Loaded: 3 null", "WARNING Slow null"), forwarded);
    }

    /**
     * An error adds its class name and its message, if any; control characters become spaces; a long line is cut.
     */
    @Test
    void testFormat()
    {
        final LogConsole console = new LogConsole(4, 24, null);

        console.write(LogLevel.ERROR, "Read", new IllegalStateException("bad"));
        console.write(LogLevel.ERROR, "Read", new IllegalStateException());
        console.write(LogLevel.INFO, "a\tb\nc" + (char) 0x7F, null);
        console.write(LogLevel.INFO, "0123456789012345678901234567890", null);

        assertNull(console.getNext());
        assertEquals("Read: java.lang.IllegalS", line(console, 0));
        assertEquals("a b c ", line(console, 2));
        assertEquals("012345678901234567890123", line(console, 3));
        final LogConsole wide = new LogConsole(1, LogConsole.MAX_COLUMNS, null);
        wide.write(LogLevel.ERROR, "Read", new IllegalStateException("bad"));
        assertEquals("Read: java.lang.IllegalStateException: bad", line(wide, 0));
        wide.write(LogLevel.ERROR, "Read", new IllegalStateException());
        assertEquals("Read: java.lang.IllegalStateException", line(wide, 0));
    }

    /**
     * The oldest line leaves a full console; clearing forgets every line.
     */
    @Test
    void testRing()
    {
        final LogConsole console = new LogConsole(2, LogConsole.DEFAULT_COLUMNS, null);
        console.write(LogLevel.INFO, "one", null);
        console.write(LogLevel.WARNING, "two", null);
        console.write(LogLevel.ERROR, "three", null);

        assertEquals(2, console.getLineCount());
        assertEquals("two", line(console, 0));
        assertEquals(LogLevel.ERROR, console.getLevel(1));
        assertEquals("three", line(console, 1));

        console.clear();
        assertEquals(0, console.getLineCount());
        console.write(LogLevel.INFO, "four", null);
        assertEquals("four", line(console, 0));
    }

    /**
     * Invalid sizes, arguments and indexes are refused.
     */
    @Test
    void testInvalid()
    {
        assertThrows(IllegalArgumentException.class, () -> new LogConsole(0, 1, null));
        assertThrows(IllegalArgumentException.class, () -> new LogConsole(LogConsole.MAX_LINES + 1, 1, null));
        assertThrows(IllegalArgumentException.class, () -> new LogConsole(1, 0, null));
        assertThrows(IllegalArgumentException.class, () -> new LogConsole(1, LogConsole.MAX_COLUMNS + 1, null));
        final LogConsole console = new LogConsole(null);
        assertThrows(IllegalArgumentException.class, () -> console.write(null, "text", null));
        assertThrows(IllegalArgumentException.class, () -> console.write(LogLevel.INFO, null, null));
        assertEquals(0, console.getLineCount());
        final StringBuilder text = new StringBuilder();
        assertThrows(IllegalArgumentException.class, () -> console.appendLine(0, text));
        assertThrows(IllegalArgumentException.class, () -> console.getLevel(-1));
        console.write(LogLevel.INFO, "text", null);
        assertThrows(IllegalArgumentException.class, () -> console.appendLine(0, null));
    }

    /**
     * Two threads logging at once leave a full console of whole lines.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testThreads() throws InterruptedException
    {
        final LogConsole console = new LogConsole(null);
        final Thread worker = new Thread(() ->
        {
            final Log log = new Log(console);
            for (int i = 0; i < MESSAGES; i++)
            {
                log.log(LogLevel.WARNING, "worker", i);
            }
        });
        worker.start();
        final Log log = new Log(console);
        for (int i = 0; i < MESSAGES; i++)
        {
            log.log(LogLevel.WARNING, "runtime", i);
        }
        worker.join();

        assertEquals(console.getCapacity(), console.getLineCount());
        for (int i = 0; i < console.getLineCount(); i++)
        {
            final String text = line(console, i);
            assertTrue(text.matches("(worker|runtime) \\d+"), text);
        }
    }

    /**
     * Logging to the console allocates nothing.
     */
    @Test
    void testWriteAllocatesNothing()
    {
        final LogConsole console = new LogConsole(null);
        final Log log = new Log(console);
        final StringBuilder text = new StringBuilder(LogConsole.DEFAULT_COLUMNS);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < MESSAGES; i++)
            {
                log.log(LogLevel.WARNING, "Value:", i);
                text.setLength(0);
                console.appendLine(console.getLineCount() - 1, text);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
