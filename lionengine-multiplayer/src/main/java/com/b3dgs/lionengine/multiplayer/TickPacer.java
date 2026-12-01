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
 * The tick alignment of a client world: the client tick it starts at or jumps to, and the number of world ticks each
 * update runs, from the input lead the server reports (REQ-MP-010, ADR-0038 section 7, ADR-0125).
 *
 * <p>
 * The destination tick, at an update that applies a snapshot once a round trip is measured, is the tick of that
 * snapshot, plus one, plus the round trip in ticks rounded up, plus the target lead. The client tick starts there, and
 * jumps there when it is more than {@value #JUMP_DISTANCE} ticks away from it; after a jump, the leads that arrive
 * during one round trip plus two snapshot intervals are ignored, since they measure frames sent before it.
 * </p>
 *
 * <p>
 * Pacing, at the other updates once the tick started: with a lead arrived since the previous update, an update runs
 * {@code 2} world ticks when the lead is below {@value #LOW_LEAD}, {@code 0} when it is above the target plus
 * {@value #HIGH_MARGIN}, {@code 1} otherwise, and at most one update in {@value #SPACING} runs other than {@code 1}
 * tick. Allocates nothing.
 * </p>
 */
final class TickPacer
{
    /** The default target input lead, in ticks. */
    static final int DEFAULT_TARGET = 2;
    /** The largest target input lead, in ticks. */
    static final int MAX_TARGET = 10;
    /** Updates from one adjustment to the next, at least. */
    static final int SPACING = 10;
    /** Ticks away from the destination beyond which the client tick jumps. */
    static final int JUMP_DISTANCE = 60;
    /** Lead below which an update runs two ticks. */
    static final int LOW_LEAD = 1;
    /** Ticks above the target beyond which an update runs no tick. */
    static final int HIGH_MARGIN = 3;

    /** The target input lead, in ticks. */
    private int target = DEFAULT_TARGET;
    /** The updates since the last adjustment or jump. */
    private int sinceAdjustment = SPACING;
    /** The updates left during which the leads are ignored, after a jump. */
    private int ignored;
    /** The updates that ran two ticks. */
    private int doubles;
    /** The updates that ran no tick. */
    private int skipped;
    /** The jumps. */
    private int jumps;

    /**
     * Creates the alignment of a client world, at the default target.
     */
    TickPacer()
    {
        super();
    }

    /**
     * Returns the round trip in ticks, rounded up.
     *
     * @param roundTrip The round trip, in seconds.
     * @param stepRate The step rate, in Hz.
     * @return The ticks.
     */
    static int toTicks(double roundTrip, int stepRate)
    {
        return (int) Math.ceil(roundTrip * stepRate);
    }

    /**
     * Sets the target input lead.
     *
     * @param ticks The lead, in {@code [0, }{@value #MAX_TARGET}{@code ]}.
     * @throws IllegalArgumentException If out of range.
     */
    void setTarget(int ticks)
    {
        if (ticks < 0 || ticks > MAX_TARGET)
        {
            throw new IllegalArgumentException("Target input lead out of [0, " + MAX_TARGET + "]: " + ticks);
        }
        target = ticks;
    }

    /**
     * Returns the target input lead.
     *
     * @return The lead, in ticks.
     */
    int getTarget()
    {
        return target;
    }

    /**
     * Returns the destination tick of the client at a snapshot just applied.
     *
     * @param snapshotTick The tick of the snapshot.
     * @param roundTripTicks The round trip, in ticks rounded up.
     * @return The tick of the snapshot plus one, plus the round trip, plus the target.
     */
    int destination(int snapshotTick, int roundTripTicks)
    {
        return snapshotTick + 1 + roundTripTicks + target;
    }

    /**
     * Tells whether the client tick jumps to its destination, and records the jump.
     *
     * @param tick The client tick.
     * @param destination The destination tick.
     * @param roundTripTicks The round trip, in ticks rounded up.
     * @param snapshotInterval The snapshot interval of the session, in ticks.
     * @return {@code true} if it is more than {@value #JUMP_DISTANCE} ticks away and jumps.
     */
    boolean jump(int tick, int destination, int roundTripTicks, int snapshotInterval)
    {
        final boolean far = Math.abs((long) destination - tick) > JUMP_DISTANCE;
        if (far)
        {
            jumps++;
            sinceAdjustment = 1;
            ignored = roundTripTicks + 2 * snapshotInterval;
        }
        return far;
    }

    /**
     * Returns the number of world ticks the update runs, once the client tick started, and records an adjustment.
     *
     * @param lead The input lead arrived since the previous update, or {@link SnapshotMessage#NO_LEAD} if none.
     * @return {@code 2}, {@code 1} or {@code 0}.
     */
    int next(int lead)
    {
        int ticks = 1;
        if (ignored > 0)
        {
            ignored--;
        }
        else if (sinceAdjustment >= SPACING && lead != SnapshotMessage.NO_LEAD)
        {
            ticks = pace(lead);
        }
        if (ticks == 1)
        {
            sinceAdjustment = Math.min(sinceAdjustment + 1, SPACING);
        }
        else
        {
            sinceAdjustment = 1;
        }
        return ticks;
    }

    /**
     * Returns the updates that ran two ticks.
     *
     * @return The count.
     */
    int getDoubles()
    {
        return doubles;
    }

    /**
     * Returns the updates that ran no tick.
     *
     * @return The count.
     */
    int getSkipped()
    {
        return skipped;
    }

    /**
     * Returns the jumps.
     *
     * @return The count.
     */
    int getJumps()
    {
        return jumps;
    }

    /**
     * Decides the ticks of an update from a lead.
     *
     * @param lead The lead.
     * @return {@code 2} below {@value #LOW_LEAD}, {@code 0} above the target plus {@value #HIGH_MARGIN}, else
     *         {@code 1}.
     */
    private int pace(int lead)
    {
        int ticks = 1;
        if (lead < LOW_LEAD)
        {
            ticks = 2;
            doubles++;
        }
        else if (lead > target + HIGH_MARGIN)
        {
            ticks = 0;
            skipped++;
        }
        return ticks;
    }
}
