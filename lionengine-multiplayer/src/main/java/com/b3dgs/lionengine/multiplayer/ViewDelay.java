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
package com.b3dgs.lionengine.multiplayer;

/**
 * The view delay an input frame carries: how far behind the tick of the frame the proxies were shown when the client
 * sampled it, in {@code 1/}{@value #SCALE} of a tick over 16 bits (REQ-MP-018, ADR-0563).
 */
final class ViewDelay
{
    /** No view: the client showed no snapshot yet. */
    static final int NONE = 0xFFFF;
    /** The largest delay, just below 512 ticks; a longer one is sent as this one. */
    static final int MAX = NONE - 1;
    /** The units of one tick. */
    static final int SCALE = 128;
    /** The bytes of a delay in a message. */
    static final int BYTES = 2;

    /**
     * Encodes the view of a frame.
     *
     * @param frameTick The tick of the frame.
     * @param view The presentation tick the player saw, negative for none.
     * @return The delay, rounded to the nearest unit, in {@code [0, }{@value #MAX}{@code ]}, or {@link #NONE}.
     */
    static int encode(int frameTick, double view)
    {
        int delay = NONE;
        if (view >= 0.0)
        {
            delay = (int) Math.clamp(Math.round((frameTick - view) * SCALE), 0L, MAX);
        }
        return delay;
    }

    /**
     * Decodes a delay.
     *
     * @param delay The delay, not {@link #NONE}.
     * @return The delay in ticks.
     */
    static double decode(int delay)
    {
        return (double) delay / SCALE;
    }

    /**
     * Private constructor.
     */
    private ViewDelay()
    {
        throw new UnsupportedOperationException();
    }
}
