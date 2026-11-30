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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Test that the steady state of the unreliable channel allocates nothing: a server and two connected clients updated
 * every step, each client sending an input frame every step, the server sending each client a snapshot of three
 * fragments every three steps, the listeners reading them, over a loopback network and under simulated conditions
 * (REQ-NET-004, REQ-NET-016, ADR-0106).
 *
 * <p>
 * Measured with the shared steady-state measure of the core test JAR ({@link AllocationMeasure}) over rounds of
 * {@value #STEPS} steps.
 * </p>
 */
final class ChannelAllocationTest
{
    /** Steps per measure. */
    private static final int STEPS = 10_000;
    /** Bytes tolerated, for the counter itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Steps given to the clients to join, 10 s. */
    private static final int JOIN_STEPS = 600;
    /** Length of an input frame. */
    private static final int FRAME = 24;
    /** Length of a snapshot, three fragments at the default datagram size. */
    private static final int SNAPSHOT = 3000;
    /** Steps between two snapshots. */
    private static final int SNAPSHOT_STEPS = 3;
    /** Stream of the input frames. */
    private static final int FRAMES = 0;
    /** Stream of the snapshots. */
    private static final int SNAPSHOTS = 1;
    /** Conditions of the conditioned measure. */
    private static final NetworkConditions CONDITIONS = new NetworkConditions(0.05, 0.01, 0.1, 0.05, 0.05, 7L);

    /** Rig of the measure. */
    private SessionRig rig;
    /** First client. */
    private NetworkClient ann;
    /** Second client. */
    private NetworkClient bob;
    /** Input frame. */
    private final NetWriter frame = MessageLog.message(1, FRAME);
    /** Snapshot. */
    private final NetWriter snapshot = MessageLog.message(2, SNAPSHOT);
    /** Listener reading every message. */
    private final Reader reader = new Reader();
    /** Step counter. */
    private int step;

    /**
     * Joins two clients to the server of a rig, every session reading its messages.
     *
     * @param conditions The conditions, or {@code null}.
     */
    private void start(NetworkConditions conditions)
    {
        rig = new SessionRig(SessionRig.serverConfig(), conditions);
        ByteChannels.listen(rig.getServer(), reader);
        ann = rig.client(rig.clientConfig("Ann"));
        bob = rig.client(rig.clientConfig("Bob"));
        ByteChannels.listen(ann, reader);
        ByteChannels.listen(bob, reader);
        ann.connect();
        bob.connect();
        rig.run(JOIN_STEPS);
    }

    /**
     * Measures the allocation of the steady state.
     *
     * @return The bytes allocated by the smallest measured round.
     */
    private long measureSteadyState()
    {
        return AllocationMeasure.steadyState(this::round, ALLOCATION_TOLERANCE);
    }

    /**
     * Runs one round of steps, sending the messages of each.
     */
    private void round()
    {
        for (int i = 0; i < STEPS; i++)
        {
            ByteChannels.sendUnreliable(ann, FRAMES, frame);
            ByteChannels.sendUnreliable(bob, FRAMES, frame);
            if (step % SNAPSHOT_STEPS == 0)
            {
                ByteChannels.sendUnreliable(rig.getServer(), ann.getPlayerId(), SNAPSHOTS, snapshot);
                ByteChannels.sendUnreliable(rig.getServer(), bob.getPlayerId(), SNAPSHOTS, snapshot);
            }
            step++;
            rig.step();
        }
    }

    /**
     * Over a loopback network, the unreliable channel allocates nothing in steady state.
     */
    @Test
    void testLoopback()
    {
        start(null);
        try
        {
            final long allocated = measureSteadyState();

            assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
            assertEquals(2, rig.getServer().getConnectionCount());
            assertTrue(reader.snapshots > 0);
            assertTrue(reader.frames > 0);
            assertTrue(reader.bytes > 0L);
        }
        finally
        {
            rig.close();
        }
    }

    /**
     * Under loss, jitter, duplication and reordering, the unreliable channel allocates nothing in steady state,
     * incomplete snapshots and stale messages included.
     */
    @Test
    void testConditioned()
    {
        start(CONDITIONS);
        try
        {
            final long allocated = measureSteadyState();

            assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
            assertEquals(2, rig.getServer().getConnectionCount());
            assertTrue(reader.snapshots > 0);
            assertTrue(reader.frames > 0);
        }
        finally
        {
            rig.close();
        }
    }

    /**
     * Listener that reads every byte of the messages, without allocation.
     */
    private static final class Reader implements ChannelListener
    {
        /** Snapshots received. */
        private int snapshots;
        /** Frames received. */
        private int frames;
        /** Bytes read. */
        private long bytes;

        /**
         * Creates the listener.
         */
        Reader()
        {
            super();
        }

        @Override
        public void onReliable(int senderId, NetReader message)
        {
            read(message);
        }

        @Override
        public void onUnreliable(int senderId, int stream, NetReader message)
        {
            if (stream == SNAPSHOTS)
            {
                snapshots++;
            }
            else
            {
                frames++;
            }
            read(message);
        }

        /**
         * Reads every byte of a message.
         *
         * @param message The message.
         */
        private void read(NetReader message)
        {
            while (message.getRemaining() > 0)
            {
                message.readByte();
                bytes++;
            }
        }
    }
}
