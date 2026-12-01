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

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.network.NetReader;

/**
 * Sets the replicated traits of the proxies to their value at the presentation tick, between the two buffered
 * snapshots around it (REQ-MP-008, ADR-0038 section 5, ADR-0123).
 *
 * <p>
 * <b>Presentation tick.</b> {@code P = newest + updates - delay}: the tick of the newest snapshot applied, plus the
 * client updates since it was applied, minus the delay in ticks, a fractional tick. {@code P} never decreases and is
 * kept in {@code [oldest, newest]}, {@code oldest} the oldest of the {@value #BUFFER} newest snapshots applied: a
 * larger delay is reached by holding, a smaller one by jumping forward, and without a newer snapshot {@code P} reaches
 * {@code newest} and the proxies hold its values.
 * </p>
 *
 * <p>
 * <b>Values.</b> {@code A} is the newest buffered snapshot at or before {@code P}, {@code B} the one after it; for each
 * proxy and each replicated trait it has:
 * </p>
 * <ul>
 * <li>held by {@code A}: the trait takes the value of {@code A}; when {@code P} is after {@code A} and {@code B} holds
 * the trait too, the codec then interpolates into it with the ratio {@code (P - A) / (B - A)} (a codec that does not
 * interpolate leaves the value of {@code A});</li>
 * <li>not held by {@code A}: the trait takes the value of the oldest buffered snapshot after {@code P} that holds it,
 * the newest one at least (it holds every trait of every proxy).</li>
 * </ul>
 *
 * <p>
 * A value is read from the bytes of the snapshot: at {@code P} equal to a snapshot tick, the proxies hold exactly the
 * values of that snapshot. A predicted object, without {@link NetProxy}, is not presented: it shows its predicted state
 * (ADR-0128). Allocates nothing once its arrays and its cursors fit the proxies and the snapshots.
 * </p>
 */
final class ProxyInterpolator
{
    /** Number of newest snapshots applied the interpolation uses. */
    static final int BUFFER = 32;
    /** The presentation tick before any snapshot. */
    static final double NO_TICK = ClientWorld.NO_SNAPSHOT;

    /** Initial number of pending proxies. */
    private static final int INITIAL_PENDING = 16;

    /** The replicated traits. */
    private final WorldTraits traits;
    /** The proxy markers. */
    private final TraitStorage<NetProxy> proxyMarks;
    /** The cursor on the older snapshot. */
    private final SnapshotCursor older;
    /** The cursor on the newer snapshot. */
    private final SnapshotCursor newer;
    /** The cursor on the snapshots after the newer one. */
    private final SnapshotCursor later;
    /** The index of each proxy whose traits are not all set, ascending. */
    private int[] pendingIndexes = new int[INITIAL_PENDING];
    /** The traits not set of each pending proxy. */
    private long[] pendingMasks = new long[INITIAL_PENDING];
    /** The number of pending proxies. */
    private int pending;
    /** The presentation tick. */
    private double tick = NO_TICK;
    /** The tick of the newest snapshot applied, {@link PlayerBaseline#NONE} before the first. */
    private int newest = PlayerBaseline.NONE;
    /** The client updates since the newest snapshot was applied. */
    private int updates;

    /**
     * Creates an interpolator.
     *
     * @param traits The replicated traits of the world.
     * @param proxyMarks The proxy markers of the world.
     * @param traitCount The number of replicated traits of the schema.
     */
    ProxyInterpolator(WorldTraits traits, TraitStorage<NetProxy> proxyMarks, int traitCount)
    {
        this.traits = traits;
        this.proxyMarks = proxyMarks;
        older = new SnapshotCursor(traitCount);
        newer = new SnapshotCursor(traitCount);
        later = new SnapshotCursor(traitCount);
    }

    /**
     * Records the application of a snapshot, the newest.
     *
     * @param snapshotTick The tick of the snapshot.
     */
    void applied(int snapshotTick)
    {
        newest = snapshotTick;
        updates = 0;
    }

    /**
     * Moves the presentation tick by one client update and sets the replicated traits of every proxy to their value at
     * it; nothing before the first snapshot applied.
     *
     * @param history The snapshots applied, the newest recorded by {@link #applied(int)}.
     * @param proxies The replicated objects of the world, by ascending network id; the predicted ones are skipped.
     * @param delayTicks The interpolation delay, in ticks, not negative.
     * @throws IllegalStateException If a codec reads a trait back wrongly.
     */
    void present(AppliedSnapshots history, ProxyMap proxies, double delayTicks)
    {
        if (newest != PlayerBaseline.NONE)
        {
            final double target = newest + (double) updates - delayTicks;
            if (updates < Integer.MAX_VALUE)
            {
                updates++;
            }
            final int oldest = history.getTick(oldestAge(history));
            tick = Math.clamp(Math.max(tick, target), oldest, newest);
            int age = 0;
            while (history.getTick(age) > tick)
            {
                age++;
            }
            final int from = history.getTick(age);
            older.start(history.get(age));
            final boolean between = tick > from;
            double ratio = 0.0;
            int after = age - 1;
            if (between)
            {
                ratio = (tick - from) / (history.getTick(after) - from);
                newer.start(history.get(after));
                after--;
            }
            pending = 0;
            for (int i = 0; i < proxies.size(); i++)
            {
                if (proxyMarks.has(proxies.getObject(i)))
                {
                    presentProxy(proxies, i, between, ratio);
                }
            }
            for (int laterAge = after; pending > 0 && laterAge >= 0; laterAge--)
            {
                presentLater(history.get(laterAge), proxies);
            }
        }
    }

    /**
     * Returns the presentation tick.
     *
     * @return The tick, fractional, or {@link #NO_TICK} before the first snapshot applied.
     */
    double getTick()
    {
        return tick;
    }

    /**
     * Sets the traits of one proxy from the older and the newer snapshot, and records those neither holds.
     *
     * @param proxies The proxies.
     * @param index The index of the proxy.
     * @param between {@code true} if the presentation tick is after the older snapshot.
     * @param ratio The ratio between the older and the newer snapshot.
     */
    private void presentProxy(ProxyMap proxies, int index, boolean between, double ratio)
    {
        final int networkId = proxies.getNetworkId(index);
        final long objectId = proxies.getObject(index);
        older.seek(networkId);
        if (between)
        {
            newer.seek(networkId);
        }
        long missing = 0L;
        for (int rank = 0; rank < traits.size(); rank++)
        {
            if (traits.has(rank, objectId))
            {
                final boolean inNewer = between && newer.holds(networkId, rank);
                if (older.holds(networkId, rank))
                {
                    presentOlder(rank, objectId, inNewer, ratio);
                }
                else if (inNewer)
                {
                    read(newer, rank, objectId);
                }
                else
                {
                    missing |= 1L << rank;
                }
            }
        }
        if (missing != 0L)
        {
            addPending(index, missing);
        }
    }

    /**
     * Sets a trait held by the older snapshot: its value, then the interpolation if the newer one holds it too.
     *
     * @param rank The trait rank.
     * @param objectId The proxy.
     * @param inNewer {@code true} if the newer snapshot holds the trait.
     * @param ratio The ratio between the older and the newer snapshot.
     */
    private void presentOlder(int rank, long objectId, boolean inNewer, double ratio)
    {
        read(older, rank, objectId);
        if (inNewer)
        {
            final NetReader from = older.load(rank);
            traits.readFrom(rank, from);
            check(from, rank);
            final NetReader to = newer.load(rank);
            traits.readTo(rank, to);
            check(to, rank);
            traits.interpolate(rank, ratio, objectId);
        }
    }

    /**
     * Sets the pending traits a later snapshot holds, and keeps pending those it does not.
     *
     * @param snapshot The later snapshot.
     * @param proxies The proxies.
     */
    private void presentLater(SnapshotMessage snapshot, ProxyMap proxies)
    {
        later.start(snapshot);
        int kept = 0;
        for (int i = 0; i < pending; i++)
        {
            final int index = pendingIndexes[i];
            final int networkId = proxies.getNetworkId(index);
            final long objectId = proxies.getObject(index);
            later.seek(networkId);
            long missing = pendingMasks[i];
            for (int rank = 0; rank < traits.size(); rank++)
            {
                if ((missing & 1L << rank) != 0L && later.holds(networkId, rank))
                {
                    read(later, rank, objectId);
                    missing &= ~(1L << rank);
                }
            }
            if (missing != 0L)
            {
                pendingIndexes[kept] = index;
                pendingMasks[kept] = missing;
                kept++;
            }
        }
        pending = kept;
    }

    /**
     * Reads a trait of the current object of a cursor into the trait of a proxy.
     *
     * @param cursor The cursor.
     * @param rank The trait rank.
     * @param objectId The proxy, with the trait.
     * @throws IllegalStateException If the codec reads the trait back wrongly.
     */
    private void read(SnapshotCursor cursor, int rank, long objectId)
    {
        final NetReader reader = cursor.load(rank);
        traits.read(rank, reader, objectId);
        check(reader, rank);
    }

    /**
     * Checks that a codec read every byte of a trait and accepted it.
     *
     * @param reader The reader of the trait, read.
     * @param rank The trait rank.
     * @throws IllegalStateException If the codec read more or fewer bytes, or refused the value.
     */
    private void check(NetReader reader, int rank)
    {
        if (reader.hasFailed() || reader.getRemaining() != 0)
        {
            throw new IllegalStateException("Codec of " + traits.getId(rank) + " read back a trait wrongly");
        }
    }

    /**
     * Records a pending proxy.
     *
     * @param index The index of the proxy.
     * @param missing The traits not set.
     */
    private void addPending(int index, long missing)
    {
        if (pending == pendingIndexes.length)
        {
            final int[] indexes = new int[pending * 2];
            final long[] masks = new long[pending * 2];
            System.arraycopy(pendingIndexes, 0, indexes, 0, pending);
            System.arraycopy(pendingMasks, 0, masks, 0, pending);
            pendingIndexes = indexes;
            pendingMasks = masks;
        }
        pendingIndexes[pending] = index;
        pendingMasks[pending] = missing;
        pending++;
    }

    /**
     * Returns the age of the oldest snapshot of the buffer.
     *
     * @param history The snapshots applied, one at least.
     * @return The age, in {@code [0, }{@value #BUFFER}{@code )}.
     */
    private static int oldestAge(AppliedSnapshots history)
    {
        int age = 0;
        while (age + 1 < BUFFER && history.getTick(age + 1) != PlayerBaseline.NONE)
        {
            age++;
        }
        return age;
    }
}
