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
package com.b3dgs.lionengine.platform;

/**
 * Text entry of a test, which counts what the game asks. Published in the {@code platform-api} test JAR; the test sets
 * the height covered with {@link #setCoveredHeight(int)}.
 *
 * @since 11.0.0
 */
public final class FakeTextEntry extends AbstractTextEntry
{
    /** Number of starts asked. */
    private int starts;
    /** Number of stops. */
    private int stops;
    /** Number of moves of the caret. */
    private int moves;

    /**
     * Creates the entry, not started.
     */
    public FakeTextEntry()
    {
        super();
    }

    /**
     * Returns the number of times the game started the entry.
     *
     * @return The number, a start of a started entry included.
     */
    public int getStarts()
    {
        return starts;
    }

    /**
     * Returns the number of times the game stopped the started entry.
     *
     * @return The number.
     */
    public int getStops()
    {
        return stops;
    }

    /**
     * Returns the number of times the caret moved.
     *
     * @return The number, the same place given again excluded.
     */
    public int getMoves()
    {
        return moves;
    }

    @Override
    protected void onStarted()
    {
        starts++;
    }

    @Override
    protected void onStopped()
    {
        stops++;
    }

    @Override
    protected void onCaretMoved()
    {
        moves++;
    }
}
