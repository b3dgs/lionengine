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
package com.b3dgs.lionengine.network;

/**
 * Packet sequence numbers: unsigned 16-bit values that wrap around (REQ-NET-003, ADR-0039 section 2, ADR-0100).
 *
 * <p>
 * {@code a} is newer than {@code b} when {@code (a - b) & 0xFFFF} is in {@code [1, 32767]}: {@code 0} is newer than
 * {@code 65535}, and of two values exactly {@code 32768} apart neither is newer. Only the low 16 bits of an argument
 * are used.
 * </p>
 */
final class Sequences
{
    /** Mask of a sequence number, also its largest value. */
    static final int MASK = 0xFFFF;
    /** Half of the sequence space: the first difference that is no longer newer. */
    static final int HALF = 0x8000;

    /**
     * Private constructor.
     */
    private Sequences()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Tells whether a sequence number is newer than another, with wrap-around.
     *
     * @param sequence The sequence number.
     * @param other The other sequence number.
     * @return {@code true} if {@code sequence} is newer than {@code other}.
     */
    static boolean isNewer(int sequence, int other)
    {
        final int difference = (sequence - other) & MASK;
        return difference != 0 && difference < HALF;
    }

    /**
     * Returns the sequence number after another, {@code 0} after {@code 65535}.
     *
     * @param sequence The sequence number.
     * @return The next one.
     */
    static int next(int sequence)
    {
        return (sequence + 1) & MASK;
    }
}
