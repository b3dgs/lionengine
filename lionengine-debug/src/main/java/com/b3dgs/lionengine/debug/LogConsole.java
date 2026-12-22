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

import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.LogSink;

/**
 * Log sink keeping the last messages for the console of a debug overlay, then giving each message to the next sink
 * (ADR-0215, REQ-DEBUG-003).
 *
 * <p>
 * The game installs it in front of the sink of its log, so the messages still reach the console or the Android log:
 * {@code log.setSink(new LogConsole(log.getSink()))}. Each message becomes one line: its text, then, with an error,
 * {@code ": "}, the class name of the error and, when it has one, {@code ": "} and its message (no stack trace, which
 * the next sink writes); a control character becomes a space, and a line longer than {@link #getColumns()} characters
 * is cut. The console keeps the last {@link #getCapacity()} lines ({@value #DEFAULT_LINES} of
 * {@value #DEFAULT_COLUMNS} characters by default), the oldest one leaving when a line arrives in a full console.
 * Every level the log lets through is kept: the level of the log chooses what reaches the console.
 * </p>
 *
 * <p>
 * Thread-safe: the methods are synchronized, so the logs of the loading workers (each with its own {@code Log},
 * ADR-0019) may share the console with the runtime thread; the overlay copies its lines once per frame, in one call.
 * The next sink is called after the lock is released (ADR-0467), so a slow sink of a worker never makes the runtime
 * thread wait: threads that share the console may then call the next sink at the same time, in another order than the
 * lines kept, and it must accept that. Writing and reading allocate nothing: the lines are copied into arrays made by
 * the constructor.
 * </p>
 *
 * @since 11.0.0
 */
public final class LogConsole implements LogSink
{
    /** Default number of lines kept. */
    public static final int DEFAULT_LINES = 8;
    /** Default number of characters of a line. */
    public static final int DEFAULT_COLUMNS = 96;
    /** Largest number of lines kept. */
    public static final int MAX_LINES = 256;
    /** Largest number of characters of a line. */
    public static final int MAX_COLUMNS = 1024;

    /** Separator before the error class and before its message. */
    private static final String SEPARATOR = ": ";
    /** First character that is not a control character. */
    private static final char FIRST_PRINTABLE = ' ';
    /** The delete control character. */
    private static final char DELETE = (char) 0x7F;

    /**
     * Checks a size argument.
     *
     * @param value The value.
     * @param max The largest value.
     * @param name The name of the value, for the message.
     * @throws IllegalArgumentException If the value is outside [1, max].
     */
    private static void checkSize(int value, int max, String name)
    {
        if (value < 1 || value > max)
        {
            throw new IllegalArgumentException(name + " outside [1, " + max + "]: " + value);
        }
    }

    /** Characters of each line, a ring from {@link #first}. */
    private final char[][] lines;
    /** Length of each line. */
    private final int[] lengths;
    /** Level of each line. */
    private final LogLevel[] levels;
    /** Sink given each message after it is kept, {@code null} if none. */
    private final LogSink next;
    /** Number of lines kept. */
    private int count;
    /** Slot of the oldest line. */
    private int first;
    /** Slot of the line being written. */
    private int writing;

    /**
     * Creates a console of {@value #DEFAULT_LINES} lines of {@value #DEFAULT_COLUMNS} characters.
     *
     * @param next The sink given each message after it is kept, usually the previous sink of the log, {@code null} to
     *            keep the messages only.
     */
    public LogConsole(LogSink next)
    {
        this(DEFAULT_LINES, DEFAULT_COLUMNS, next);
    }

    /**
     * Creates a console.
     *
     * @param lines The number of lines kept, in [1, {@value #MAX_LINES}].
     * @param columns The number of characters of a line, in [1, {@value #MAX_COLUMNS}].
     * @param next The sink given each message after it is kept, usually the previous sink of the log, {@code null} to
     *            keep the messages only.
     * @throws IllegalArgumentException If a size is outside its range.
     */
    public LogConsole(int lines, int columns, LogSink next)
    {
        checkSize(lines, MAX_LINES, "Lines");
        checkSize(columns, MAX_COLUMNS, "Columns");
        this.lines = new char[lines][columns];
        lengths = new int[lines];
        levels = new LogLevel[lines];
        this.next = next;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Keeps the message as the last line, then gives it to the next sink, if any, unchanged, without holding the lock
     * of the console.
     * </p>
     *
     * @throws IllegalArgumentException If {@code level} or {@code message} is {@code null}; nothing is kept then.
     */
    @Override
    public void write(LogLevel level, CharSequence message, Throwable error)
    {
        if (level == null || message == null)
        {
            throw new IllegalArgumentException("Level and message must not be null");
        }
        keep(level, message, error);
        if (next != null)
        {
            next.write(level, message, error);
        }
    }

    /**
     * Keeps a message as the last line, the oldest one leaving a full console.
     *
     * @param level The level.
     * @param message The message.
     * @param error The error, {@code null} if none.
     */
    private synchronized void keep(LogLevel level, CharSequence message, Throwable error)
    {
        writing = (first + count) % lines.length;
        if (count == lines.length)
        {
            first = (first + 1) % lines.length;
        }
        else
        {
            count++;
        }
        levels[writing] = level;
        lengths[writing] = 0;
        append(message);
        if (error != null)
        {
            append(SEPARATOR);
            append(error.getClass().getName());
            final String detail = error.getMessage();
            if (detail != null)
            {
                append(SEPARATOR);
                append(detail);
            }
        }
    }

    /**
     * Forgets every line.
     */
    public synchronized void clear()
    {
        count = 0;
        first = 0;
    }

    /**
     * Returns the number of lines kept at most.
     *
     * @return The capacity, in lines.
     */
    public int getCapacity()
    {
        return lines.length;
    }

    /**
     * Returns the number of characters of a line, beyond which a line is cut.
     *
     * @return The width of a line, in characters.
     */
    public int getColumns()
    {
        return lines[0].length;
    }

    /**
     * Returns the sink given each message after it is kept.
     *
     * @return The next sink, {@code null} if none.
     */
    public LogSink getNext()
    {
        return next;
    }

    /**
     * Returns the number of lines kept.
     *
     * @return The number of lines, from {@code 0} to {@link #getCapacity()}.
     */
    public synchronized int getLineCount()
    {
        return count;
    }

    /**
     * Returns the level of a line.
     *
     * @param index The index of the line: {@code 0} for the oldest, {@code getLineCount() - 1} for the last.
     * @return The level of its message.
     * @throws IllegalArgumentException If the index is outside [0, {@link #getLineCount()}).
     */
    public synchronized LogLevel getLevel(int index)
    {
        return levels[slot(index)];
    }

    /**
     * Appends the text of a line to a builder, which allocates nothing when its capacity holds it.
     *
     * @param index The index of the line: {@code 0} for the oldest, {@code getLineCount() - 1} for the last.
     * @param target The builder the text is appended to (never {@code null}).
     * @throws IllegalArgumentException If the index is outside [0, {@link #getLineCount()}) or {@code target} is
     *             {@code null}; nothing is appended then.
     */
    public synchronized void appendLine(int index, StringBuilder target)
    {
        if (target == null)
        {
            throw new IllegalArgumentException("Target must not be null");
        }
        final int slot = slot(index);
        target.append(lines[slot], 0, lengths[slot]);
    }

    /**
     * Copies the lines kept, the oldest first, with their levels, in one call: no line arrives between two of them.
     * Allocates nothing when the capacity of the builders holds the lines.
     *
     * @param texts The builders the texts are written into, emptied first, at most as many lines as builders.
     * @param target The levels of the lines, as many as the builders.
     * @return The number of lines copied.
     */
    synchronized int copy(StringBuilder[] texts, LogLevel[] target)
    {
        final int copied = Math.min(count, texts.length);
        for (int i = 0; i < copied; i++)
        {
            final int slot = slot(i);
            texts[i].setLength(0);
            texts[i].append(lines[slot], 0, lengths[slot]);
            target[i] = levels[slot];
        }
        return copied;
    }

    /**
     * Appends text to the line being written, control characters as spaces, up to the width of a line.
     *
     * @param text The text.
     */
    private void append(CharSequence text)
    {
        final char[] line = lines[writing];
        int length = lengths[writing];
        final int end = Math.min(text.length(), line.length - length);
        for (int i = 0; i < end; i++)
        {
            final char character = text.charAt(i);
            if (character < FIRST_PRINTABLE || character == DELETE)
            {
                line[length] = FIRST_PRINTABLE;
            }
            else
            {
                line[length] = character;
            }
            length++;
        }
        lengths[writing] = length;
    }

    /**
     * Returns the slot of a line.
     *
     * @param index The index of the line, {@code 0} for the oldest.
     * @return The slot in the ring.
     * @throws IllegalArgumentException If the index is outside [0, {@link #getLineCount()}).
     */
    private int slot(int index)
    {
        if (index < 0 || index >= count)
        {
            throw new IllegalArgumentException("Line outside [0, " + count + "): " + index);
        }
        return (first + index) % lines.length;
    }
}
