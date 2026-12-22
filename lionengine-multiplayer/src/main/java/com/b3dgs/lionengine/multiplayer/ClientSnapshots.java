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
 * The snapshots of a client world: the newest one received, the complete form of a delta rebuilt from its baseline,
 * the snapshots applied kept as baselines, and the acknowledgement the client sends to the server (REQ-MP-006,
 * REQ-MP-008, ADR-0115, ADR-0118, ADR-0466).
 *
 * <p>
 * The acknowledgement is the tick of the newest snapshot applied; it is a reset before the first snapshot applied and
 * after a delta whose baseline is not kept, which is dropped and counted, until the next snapshot applied, so that the
 * server sends a complete snapshot next. The client world sends it at every update, with its input frames. A malformed
 * snapshot is told by {@link #isInvalid()} and forgotten by {@link #drop()}. Allocates nothing in steady state.
 * </p>
 */
final class ClientSnapshots
{
    /** The newest snapshot received. */
    private final SnapshotInbox inbox;
    /** The snapshots applied, in complete form. */
    private final AppliedSnapshots history = new AppliedSnapshots();
    /** The rebuilder of the deltas. */
    private final DeltaRebuilder rebuilder;
    /** The complete form of the last delta rebuilt. */
    private SnapshotMessage rebuilt = new SnapshotMessage();
    /** The snapshot given by {@link #next()}, {@code null} if none. */
    private SnapshotMessage taken;
    /** The deltas dropped because their baseline is not kept. */
    private int dropped;
    /** {@code true} once the rebuilder refused a delta. */
    private boolean invalid;
    /** The tick acknowledged, {@link PlayerBaseline#NONE} for a reset. */
    private int ack = PlayerBaseline.NONE;

    /**
     * Creates the snapshots of a client world.
     *
     * @param schema The schema.
     * @param epoch The world epoch of the client world, not negative.
     */
    ClientSnapshots(ReplicationSchema schema, int epoch)
    {
        inbox = new SnapshotInbox(epoch);
        rebuilder = new DeltaRebuilder(schema);
    }

    /**
     * Returns the inbox, the listener of the snapshot message type.
     *
     * @return The inbox.
     */
    SnapshotInbox getInbox()
    {
        return inbox;
    }

    /**
     * Returns the complete form of the newest snapshot received and not applied: the snapshot itself, or the delta
     * rebuilt from its baseline; a delta whose baseline is not kept is dropped and counted.
     *
     * @return The snapshot to apply, then to pass to {@link #applied(int)}, or {@code null} if none or if a snapshot
     *         received is malformed ({@link #isInvalid()}).
     */
    SnapshotMessage next()
    {
        SnapshotMessage complete = null;
        if (inbox.hasPending() && !inbox.isInvalid())
        {
            final SnapshotMessage pending = inbox.getPending();
            if (pending.isDelta())
            {
                complete = rebuild(pending);
            }
            else
            {
                complete = pending;
            }
        }
        taken = complete;
        return complete;
    }

    /**
     * Tells whether a snapshot received is malformed: its header, or a delta that does not match its baseline.
     *
     * @return {@code true} if one is, until {@link #drop()}.
     */
    boolean isInvalid()
    {
        return invalid || inbox.isInvalid();
    }

    /**
     * Forgets the snapshot received and not applied, malformed: the acknowledgement is a reset.
     */
    void drop()
    {
        invalid = false;
        taken = null;
        ack = PlayerBaseline.NONE;
        inbox.dropped();
    }

    /**
     * Records the snapshot given by {@link #next()} as applied: kept as a baseline, and acknowledged.
     *
     * @param tick The tick of the snapshot.
     */
    void applied(int tick)
    {
        inbox.applied();
        if (taken == rebuilt)
        {
            rebuilt = history.swap(tick, rebuilt);
        }
        else
        {
            history.copy(tick, taken);
        }
        taken = null;
        ack = tick;
    }

    /**
     * Returns the snapshots applied, the buffer of the interpolation.
     *
     * @return The snapshots applied, in complete form.
     */
    AppliedSnapshots getHistory()
    {
        return history;
    }

    /**
     * Returns the acknowledgement to send.
     *
     * @return The tick of the newest snapshot applied, or {@link PlayerBaseline#NONE} for a reset.
     */
    int getAck()
    {
        return ack;
    }

    /**
     * Returns the acknowledgement of the input frames carried by the snapshots received.
     *
     * @return The tick of the newest input frame the server took, or {@link PlayerBaseline#NONE} for none.
     */
    int getFrameAck()
    {
        return inbox.getFrameAck();
    }

    /**
     * Returns the input lead of the newest snapshot received that carried one.
     *
     * @return The lead, or {@link SnapshotMessage#NO_LEAD} if none arrived yet.
     */
    int getLead()
    {
        return inbox.getLead();
    }

    /**
     * Takes the input lead arrived since the previous call.
     *
     * @return The lead, or {@link SnapshotMessage#NO_LEAD} if none arrived since the previous call.
     */
    int takeLead()
    {
        return inbox.takeLead();
    }

    /**
     * Returns the deltas dropped because their baseline is not kept.
     *
     * @return The count.
     */
    int getDropped()
    {
        return dropped;
    }

    /**
     * Rebuilds the complete form of a delta, or drops it when its baseline is not kept.
     *
     * @param pending The delta.
     * @return The complete form, or {@code null} if dropped or invalid.
     */
    private SnapshotMessage rebuild(SnapshotMessage pending)
    {
        final SnapshotMessage baseline = history.find(pending.peekBaselineTick());
        SnapshotMessage complete = null;
        if (baseline == null)
        {
            dropped++;
            ack = PlayerBaseline.NONE;
            inbox.dropped();
        }
        else if (rebuilder.rebuild(pending, baseline, rebuilt))
        {
            complete = rebuilt;
        }
        else
        {
            invalid = true;
        }
        return complete;
    }
}
