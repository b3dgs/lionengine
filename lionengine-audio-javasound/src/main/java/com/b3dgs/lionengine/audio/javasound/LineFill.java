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
package com.b3dgs.lionengine.audio.javasound;

/**
 * How much sound a line holds ahead of the device: as little as the machine bears (ADR-0632).
 *
 * <p>
 * Every frame held delays the sounds played now, and a line that runs dry is heard as a crack. The line starts with few
 * buffers and holds {@value #GROWTH} more each time it ran dry, up to its most: a machine whose threads are late finds
 * its own size. The silence before the line was first filled is not counted, nor the first {@value #SETTLING} buffers:
 * a device that starts takes the first ones faster than it plays them. Mixing thread only.
 * </p>
 */
final class LineFill
{
    /** The buffers held more each time the line ran dry. */
    static final int GROWTH = 2;
    /** The buffers written before the line is settled: running dry is not counted until then. */
    static final int SETTLING = 40;

    /** The bytes of a buffer. */
    private final int buffer;
    /** The most bytes held. */
    private final int most;
    /** The bytes held. */
    private int held;
    /** {@code true} once the line holds all it has to, until it runs dry. */
    private boolean filled;
    /** The buffers still to write before the line is settled. */
    private int unsettled = SETTLING;

    /**
     * Creates the fill of a line.
     *
     * @param buffer The bytes of a buffer.
     * @param held The bytes held at first.
     * @param most The most bytes held, the size of the line.
     */
    LineFill(int buffer, int held, int most)
    {
        super();

        this.buffer = buffer;
        this.most = most;
        this.held = Math.min(held, most);
    }

    /**
     * Notes what the line still holds as a buffer comes: nothing, once it was filled, tells that it ran dry.
     * Called once per buffer.
     *
     * @param queued The bytes not played yet.
     */
    void checkDry(int queued)
    {
        if (unsettled > 0)
        {
            unsettled--;
        }
        else if (filled && queued <= 0)
        {
            held = Math.min(most, held + GROWTH * buffer);
            filled = false;
        }
    }

    /**
     * Tells whether the line has room for the next buffer.
     *
     * @param queued The bytes not played yet.
     * @return {@code true} if a buffer more does not exceed what is held.
     */
    boolean hasRoom(int queued)
    {
        final boolean room = queued + buffer <= held;
        filled |= !room;
        return room;
    }

    /**
     * Returns what the line holds.
     *
     * @return The bytes.
     */
    int getHeld()
    {
        return held;
    }
}
