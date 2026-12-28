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
 * The captures of the last {@value #SIZE} snapshot ticks of a server world, the current one included: the baselines of
 * the deltas (REQ-MP-006, ADR-0038 section 3, ADR-0115).
 *
 * <p>
 * The capture of a tick lives in the slot of its snapshot number ({@code tick / interval}) modulo {@value #SIZE}, so
 * that a new capture replaces the one taken {@value #SIZE} snapshots before. A capture is created at the first use of
 * its slot (a warm-up cost).
 * </p>
 */
final class SnapshotHistory
{
    /** Number of captures kept, the current one included. */
    static final int SIZE = 64;

    /** The captures, by slot, {@code null} until used. */
    private final Capture[] captures = new Capture[SIZE];
    /** The snapshot interval, in ticks. */
    private final int interval;
    /** The tick of the newest capture, {@link Capture#NO_TICK} before the first. */
    private int newest = Capture.NO_TICK;
    /** The tick from which every capture up to the newest is kept, {@link Capture#NO_TICK} before the first. */
    private int oldest = Capture.NO_TICK;

    /**
     * Creates an empty history.
     *
     * @param interval The snapshot interval, in ticks, at least {@code 1}.
     */
    SnapshotHistory(int interval)
    {
        this.interval = interval;
    }

    /**
     * Returns the slot of a snapshot tick.
     *
     * @param tick The tick, a multiple of the interval, not negative.
     * @return The slot, in {@code [0, }{@value #SIZE}{@code )}.
     */
    int slotOf(int tick)
    {
        return Math.floorMod(tick / interval, SIZE);
    }

    /**
     * Starts the capture of a tick in its slot, replacing the capture held there.
     *
     * @param tick The tick, a multiple of the interval, not negative.
     * @return The capture, started.
     */
    Capture start(int tick)
    {
        final int slot = slotOf(tick);
        if (captures[slot] == null)
        {
            captures[slot] = new Capture();
        }
        final Capture capture = captures[slot];
        capture.start(tick);
        if (newest == Capture.NO_TICK || tick != newest + interval)
        {
            oldest = tick;
        }
        newest = tick;
        oldest = Math.max(oldest, tick - (SIZE - 1) * interval);
        return capture;
    }

    /**
     * Finds the capture of a tick.
     *
     * @param tick The tick, any value.
     * @return The capture, or {@code null} if the tick is negative, not a snapshot tick or no longer kept.
     */
    Capture find(int tick)
    {
        Capture found = null;
        if (tick >= 0 && tick % interval == 0)
        {
            final Capture capture = captures[slotOf(tick)];
            if (capture != null && capture.getTick() == tick)
            {
                found = capture;
            }
        }
        return found;
    }

    /**
     * Returns a capture kept, of a tick from {@link #getOldest()} to {@link #getNewest()}.
     *
     * @param tick The tick, a multiple of the interval.
     * @return The capture.
     * @throws IllegalStateException If it is not kept.
     */
    Capture get(int tick)
    {
        final Capture capture = find(tick);
        if (capture == null)
        {
            throw new IllegalStateException("No capture of tick " + tick);
        }
        return capture;
    }

    /**
     * Returns the snapshot interval.
     *
     * @return The ticks between two captures.
     */
    int getInterval()
    {
        return interval;
    }

    /**
     * Returns the tick of the newest capture.
     *
     * @return The tick, or {@link Capture#NO_TICK} before the first.
     */
    int getNewest()
    {
        return newest;
    }

    /**
     * Returns the tick of the oldest capture followed by every other up to the newest: a tick without capture, while
     * the server had no player, starts a new run.
     *
     * @return The tick, or {@link Capture#NO_TICK} before the first capture.
     */
    int getOldest()
    {
        return oldest;
    }
}
