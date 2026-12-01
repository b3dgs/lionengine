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

import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.NetworkClient;

/**
 * The snapshots of a client world: the newest one received, the complete form of a delta rebuilt from its baseline,
 * the snapshots applied kept as baselines, and the acknowledgements sent to the server (REQ-MP-006, REQ-MP-008,
 * ADR-0114).
 *
 * <p>
 * After each snapshot applied, the next update sends its tick to the server; a client world sends a reset at its first
 * update and after a delta whose baseline it does not keep, which is dropped and counted, so that the server sends a
 * complete snapshot next. Both are sent only while the client is connected. Allocates nothing in steady state.
 * </p>
 */
final class ClientSnapshots
{
    /** The newest snapshot received. */
    private final SnapshotInbox inbox = new SnapshotInbox();
    /** The snapshots applied, in complete form. */
    private final AppliedSnapshots history = new AppliedSnapshots();
    /** The acknowledgement sent. */
    private final SnapshotAck ack = new SnapshotAck();
    /** The rebuilder of the deltas. */
    private final DeltaRebuilder rebuilder;
    /** The complete form of the last delta rebuilt. */
    private SnapshotMessage rebuilt = new SnapshotMessage();
    /** The snapshot given by {@link #next()}, {@code null} if none. */
    private SnapshotMessage taken;
    /** The deltas dropped because their baseline is not kept. */
    private int dropped;
    /** {@code true} if the acknowledgement of a snapshot applied is to be sent. */
    private boolean acknowledged;
    /** {@code true} if a reset is to be sent. */
    private boolean reset = true;

    /**
     * Creates the snapshots of a client world.
     *
     * @param schema The schema.
     */
    ClientSnapshots(ReplicationSchema schema)
    {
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
     * @return The snapshot to apply, then to pass to {@link #applied(int)}, or {@code null} if none.
     * @throws IllegalStateException If a delta is invalid.
     */
    SnapshotMessage next()
    {
        SnapshotMessage complete = null;
        if (inbox.hasPending())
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
     * Records the snapshot given by {@link #next()} as applied: kept as a baseline, its acknowledgement due.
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
        ack.set(tick);
        acknowledged = true;
        reset = false;
    }

    /**
     * Sends the acknowledgement due, or the reset due, if the client is connected.
     *
     * @param client The session.
     * @param type The message type of the acknowledgements.
     */
    void acknowledge(NetworkClient client, MessageType<SnapshotAck> type)
    {
        if (client.getState() == ConnectionState.CONNECTED && (acknowledged || reset))
        {
            if (!acknowledged)
            {
                ack.set(SnapshotAck.RESET);
            }
            client.send(type, ack);
            acknowledged = false;
            reset = false;
        }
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
     * @return The complete form, or {@code null} if dropped.
     * @throws IllegalStateException If the delta is invalid.
     */
    private SnapshotMessage rebuild(SnapshotMessage pending)
    {
        final SnapshotMessage baseline = history.find(pending.peekBaselineTick());
        SnapshotMessage complete = null;
        if (baseline == null)
        {
            dropped++;
            reset = true;
            inbox.dropped();
        }
        else if (rebuilder.rebuild(pending, baseline, rebuilt))
        {
            complete = rebuilt;
        }
        else
        {
            throw new IllegalStateException("Invalid delta snapshot from the server: " + pending.getLength()
                                            + " bytes");
        }
        return complete;
    }
}
