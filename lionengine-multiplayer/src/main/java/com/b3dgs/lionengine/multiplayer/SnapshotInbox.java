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

import com.b3dgs.lionengine.network.MessageListener;

/**
 * Keeps the newest snapshot a client received and has not applied yet, complete or delta (REQ-MP-008, ADR-0038 section
 * 3, ADR-0113, ADR-0115).
 *
 * <p>
 * A snapshot older than or as old as the one kept or the one applied last is ignored, so that a late or duplicated
 * snapshot never replaces a newer one. A snapshot whose header is malformed is remembered, so that the client world
 * leaves the server at its next update rather than inside the session (ADR-0466). The acknowledgement of the input
 * frames of every snapshot received is kept, the newest only (ADR-0118), and so is the input lead of the newest
 * snapshot that carries one, a late or duplicated snapshot never replacing it (ADR-0125). A snapshot of another world
 * epoch than the one of its client world is dropped whole, its acknowledgement and lead included, and counted
 * (ADR-0130). Receiving allocates nothing.
 * </p>
 */
final class SnapshotInbox implements MessageListener<SnapshotMessage>
{
    /** The tick of no snapshot. */
    private static final long NONE = -1L;

    /** The world epoch of the client world. */
    private final int epoch;
    /** The snapshot kept. */
    private final SnapshotMessage pending = new SnapshotMessage();
    /** The tick of the snapshot kept, {@link #NONE} if none. */
    private long pendingTick = NONE;
    /** The tick of the snapshot applied last, {@link #NONE} if none. */
    private long appliedTick = NONE;
    /** The tick of the newest input frame acknowledged, {@link PlayerBaseline#NONE} for none. */
    private int frameAck = PlayerBaseline.NONE;
    /** The tick of the newest snapshot that carried an input lead, {@link #NONE} if none. */
    private long leadTick = NONE;
    /** The input lead of that snapshot, {@link SnapshotMessage#NO_LEAD} if none. */
    private int lead = SnapshotMessage.NO_LEAD;
    /** {@code true} if the lead was not taken since it arrived. */
    private boolean freshLead;
    /** {@code true} once a malformed snapshot arrived. */
    private boolean invalid;
    /** The snapshots of another world epoch, dropped. */
    private int foreign;

    /**
     * Creates an empty inbox.
     *
     * @param epoch The world epoch of the client world, not negative.
     */
    SnapshotInbox(int epoch)
    {
        super();
        this.epoch = epoch;
    }

    @Override
    public void onMessage(int senderId, SnapshotMessage message)
    {
        if (message.getEpoch() == epoch)
        {
            receive(message);
        }
        else
        {
            foreign++;
        }
    }

    /**
     * Returns the snapshots of another world epoch, dropped.
     *
     * @return The count since the creation.
     */
    int getForeign()
    {
        return foreign;
    }

    /**
     * Receives a snapshot of the world epoch of the client world.
     *
     * @param message The snapshot.
     */
    private void receive(SnapshotMessage message)
    {
        final long tick = message.peekTick();
        frameAck = Math.max(frameAck, message.getFrameAck());
        if (tick == SnapshotMessage.INVALID)
        {
            invalid = true;
        }
        else
        {
            if (tick > pendingTick && tick > appliedTick)
            {
                pending.copyFrom(message);
                pendingTick = tick;
            }
            if (tick > leadTick && message.getLead() != SnapshotMessage.NO_LEAD)
            {
                leadTick = tick;
                lead = message.getLead();
                freshLead = true;
            }
        }
    }

    /**
     * Returns the input lead of the newest snapshot received that carried one.
     *
     * @return The lead, or {@link SnapshotMessage#NO_LEAD} if none arrived yet.
     */
    int getLead()
    {
        return lead;
    }

    /**
     * Takes the input lead arrived since the previous call.
     *
     * @return The lead of the newest snapshot received that carried one, if it arrived since the previous call, or
     *         {@link SnapshotMessage#NO_LEAD}.
     */
    int takeLead()
    {
        int taken = SnapshotMessage.NO_LEAD;
        if (freshLead)
        {
            taken = lead;
            freshLead = false;
        }
        return taken;
    }

    /**
     * Returns the acknowledgement of the input frames: the newest a snapshot received carried.
     *
     * @return The tick of the newest input frame the server took, or {@link PlayerBaseline#NONE} for none.
     */
    int getFrameAck()
    {
        return frameAck;
    }

    /**
     * Tells whether a malformed snapshot arrived.
     *
     * @return {@code true} if one did since the last {@link #dropped()}.
     */
    boolean isInvalid()
    {
        return invalid;
    }

    /**
     * Tells whether a snapshot waits.
     *
     * @return {@code true} if one is kept.
     */
    boolean hasPending()
    {
        return pendingTick != NONE;
    }

    /**
     * Returns the snapshot kept.
     *
     * @return The snapshot.
     */
    SnapshotMessage getPending()
    {
        return pending;
    }

    /**
     * Marks the snapshot kept as applied.
     */
    void applied()
    {
        appliedTick = pendingTick;
        pendingTick = NONE;
    }

    /**
     * Forgets the snapshot kept without applying it: a delta whose baseline is not kept, or a malformed snapshot. A
     * snapshot newer than the one applied last is kept again.
     */
    void dropped()
    {
        pendingTick = NONE;
        invalid = false;
    }
}
