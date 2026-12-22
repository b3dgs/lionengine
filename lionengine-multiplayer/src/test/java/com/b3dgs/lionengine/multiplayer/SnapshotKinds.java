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
 * Counts the complete and delta snapshots a client session receives and keeps the size of the largest, without
 * allocation: a second listener of the snapshot message type in the tests (ADR-0115).
 */
final class SnapshotKinds implements MessageListener<SnapshotMessage>
{
    /** Copy of the last complete snapshot received. */
    private final SnapshotMessage lastComplete = new SnapshotMessage();
    /** Complete snapshots received. */
    private int complete;
    /** Delta snapshots received. */
    private int delta;
    /** Size of the largest snapshot received, in bytes. */
    private int largest;
    /** Size of the largest delta received, in bytes. */
    private int largestDelta;
    /** Size of the last snapshot received, in bytes. */
    private int last;

    /**
     * Creates an empty count.
     */
    SnapshotKinds()
    {
        super();
    }

    @Override
    public void onMessage(int senderId, SnapshotMessage message)
    {
        if (message.isDelta())
        {
            delta++;
            largestDelta = Math.max(largestDelta, message.getLength());
        }
        else
        {
            complete++;
            lastComplete.copyFrom(message);
        }
        largest = Math.max(largest, message.getLength());
        last = message.getLength();
    }

    /**
     * Returns the size of the last snapshot received.
     *
     * @return The size, in bytes.
     */
    int getLast()
    {
        return last;
    }

    /**
     * Returns the last complete snapshot received.
     *
     * @return The copy kept, empty before the first one.
     */
    SnapshotMessage getLastComplete()
    {
        return lastComplete;
    }

    /**
     * Returns the complete snapshots received.
     *
     * @return The count.
     */
    int getComplete()
    {
        return complete;
    }

    /**
     * Returns the delta snapshots received.
     *
     * @return The count.
     */
    int getDelta()
    {
        return delta;
    }

    /**
     * Returns the size of the largest snapshot received.
     *
     * @return The size, in bytes.
     */
    int getLargest()
    {
        return largest;
    }

    /**
     * Returns the size of the largest delta received.
     *
     * @return The size, in bytes.
     */
    int getLargestDelta()
    {
        return largestDelta;
    }
}
