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

import java.util.Arrays;

/**
 * The last {@value #SIZE} snapshots a client world applied, each in its complete form: the baselines the deltas of the
 * server refer to (REQ-MP-006, ADR-0115).
 *
 * <p>
 * The server uses as baseline only a snapshot this client acknowledged, so applied, and still among its own
 * {@value #SIZE} last captures, so that the baseline of a delta is among the snapshots kept here unless this world is
 * newer than the acknowledgement. The messages grow to the largest snapshot they held (a warm-up cost).
 * </p>
 */
final class AppliedSnapshots
{
    /** Number of snapshots kept. */
    static final int SIZE = SnapshotHistory.SIZE;

    /** Initial capacity of a message, in bytes. */
    private static final int INITIAL_BYTES = 2048;

    /** The snapshots, oldest replaced first. */
    private final SnapshotMessage[] messages = new SnapshotMessage[SIZE];
    /** The tick of each snapshot, {@link PlayerBaseline#NONE} if none. */
    private final int[] ticks = new int[SIZE];
    /** The index of the next snapshot replaced. */
    private int next;

    /**
     * Creates an empty history.
     */
    AppliedSnapshots()
    {
        Arrays.fill(ticks, PlayerBaseline.NONE);
    }

    /**
     * Finds a snapshot applied.
     *
     * @param tick The tick.
     * @return The snapshot, in complete form, or {@code null} if not kept.
     */
    SnapshotMessage find(long tick)
    {
        SnapshotMessage found = null;
        for (int i = 0; found == null && i < SIZE; i++)
        {
            if (ticks[i] != PlayerBaseline.NONE && ticks[i] == tick)
            {
                found = messages[i];
            }
        }
        return found;
    }

    /**
     * Returns the tick of a snapshot applied, by age: applied ticks only increase in a client world, so the age orders
     * the snapshots from the newest.
     *
     * @param age The age, in {@code [0, }{@value #SIZE}{@code )}, {@code 0} for the newest.
     * @return The tick, or {@link PlayerBaseline#NONE} if no snapshot is kept at this age.
     */
    int getTick(int age)
    {
        return ticks[indexOf(age)];
    }

    /**
     * Returns a snapshot applied, by age.
     *
     * @param age The age, in {@code [0, }{@value #SIZE}{@code )}, {@code 0} for the newest.
     * @return The snapshot, in complete form, or {@code null} if none is kept at this age.
     */
    SnapshotMessage get(int age)
    {
        final int index = indexOf(age);
        SnapshotMessage found = null;
        if (ticks[index] != PlayerBaseline.NONE)
        {
            found = messages[index];
        }
        return found;
    }

    /**
     * Keeps a copy of a snapshot applied, replacing the oldest.
     *
     * @param tick The tick.
     * @param complete The snapshot, in complete form.
     */
    void copy(int tick, SnapshotMessage complete)
    {
        if (messages[next] == null)
        {
            messages[next] = new SnapshotMessage(INITIAL_BYTES);
        }
        messages[next].copyFrom(complete);
        ticks[next] = tick;
        next = (next + 1) % SIZE;
    }

    /**
     * Keeps a snapshot applied, replacing the oldest, without copy: the message is taken and the one replaced is given
     * back.
     *
     * @param tick The tick.
     * @param complete The snapshot, in complete form, taken by the history.
     * @return The message replaced, to reuse, or a new one.
     */
    SnapshotMessage swap(int tick, SnapshotMessage complete)
    {
        SnapshotMessage replaced = messages[next];
        if (replaced == null)
        {
            replaced = new SnapshotMessage(INITIAL_BYTES);
        }
        messages[next] = complete;
        ticks[next] = tick;
        next = (next + 1) % SIZE;
        return replaced;
    }

    /**
     * Returns the index of a snapshot by age.
     *
     * @param age The age, {@code 0} for the newest.
     * @return The index.
     */
    private int indexOf(int age)
    {
        return Math.floorMod(next - 1 - age, SIZE);
    }
}
