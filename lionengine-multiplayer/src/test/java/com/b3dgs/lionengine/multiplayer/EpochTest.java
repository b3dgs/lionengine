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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.ControllableNetworkTime;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Test the world epochs: a client world applies only the snapshots of its own epoch, across level changes in either
 * order (REQ-MP-015, ADR-0038 section 13, ADR-0130).
 */
final class EpochTest
{
    /** Steps of a phase: 30 steps, 10 snapshots at the default interval. */
    private static final int PHASE = 30;
    /** Snapshots sent in a phase. */
    private static final int SNAPSHOTS = 10;

    /**
     * Runs steps: the time, the server world, the client world.
     *
     * @param time The time.
     * @param server The server level.
     * @param client The client level.
     * @param steps The steps.
     */
    private static void steps(ControllableNetworkTime time, StandardLevel server, StandardLevel client, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            time.advance(StandardLevel.STEP_NANOS);
            server.server.update(StandardLevel.STEP);
            client.client.update(StandardLevel.STEP);
        }
    }

    /**
     * The inbox drops a snapshot of another epoch whole: its tick, its acknowledgement of the frames and its lead, a
     * malformed one included, and counts it.
     */
    @Test
    void testInbox()
    {
        final ClientWorldStats stats = new ClientWorldStats();
        final SnapshotInbox inbox = new SnapshotInbox(2, stats);
        final SnapshotMessage message = new SnapshotMessage(8);
        message.appendByte(SnapshotMessage.COMPLETE);
        message.appendVarInt(6);
        message.appendVarInt(0);
        message.setFrameAck(40);
        message.setLead(3);

        message.setEpoch(1);
        inbox.onMessage(0, message);
        assertEquals(1, stats.getForeignSnapshots());
        assertFalse(inbox.hasPending());
        assertEquals(PlayerBaseline.NONE, inbox.getFrameAck());
        assertEquals(SnapshotMessage.NO_LEAD, stats.getInputLead());

        final SnapshotMessage malformed = new SnapshotMessage(1);
        malformed.setEpoch(3);
        inbox.onMessage(0, malformed);
        assertEquals(2, stats.getForeignSnapshots());
        assertFalse(inbox.isInvalid());

        message.setEpoch(2);
        inbox.onMessage(0, message);
        assertEquals(2, stats.getForeignSnapshots());
        assertTrue(inbox.hasPending());
        assertEquals(40, inbox.getFrameAck());
        assertEquals(3, stats.getInputLead());
    }

    /**
     * A negative epoch is refused by both worlds; the default epoch is {@link ServerWorld#FIRST_EPOCH}.
     */
    @Test
    void testEpochArguments()
    {
        final LoopbackNetwork network = new LoopbackNetwork();
        final ControllableNetworkTime time = new ControllableNetworkTime();
        final Transport serverTransport = network.open(UdpTransport.DEFAULT_PORT);
        try (NetworkServer server = new NetworkServer(StandardLevel.serverConfig(), serverTransport, time);
             NetworkClient client = new NetworkClient(StandardLevel.clientConfig(serverTransport.getLocalAddress(),
                                                                                 "Player"),
                                                      network.open(UdpTransport.EPHEMERAL_PORT),
                                                      time))
        {
            final ReplicationSchema schema = StandardLevel.schema();
            final World serverWorld = new World();
            final World clientWorld = new World();
            assertThrows(IllegalArgumentException.class, () -> new ServerWorld(serverWorld, server, schema, -1));
            assertThrows(IllegalArgumentException.class, () -> new ClientWorld(clientWorld, client, schema, -1));
            assertEquals(ServerWorld.FIRST_EPOCH, new ServerWorld(serverWorld, server, schema).getEpoch());
            final ClientWorld first = new ClientWorld(clientWorld, client, schema);
            assertEquals(ServerWorld.FIRST_EPOCH, first.getEpoch());
            assertEquals(0, first.getStats().getForeignSnapshots());
            assertEquals(7, new ClientWorld(new World(), client, schema, 7).getEpoch());
        }
    }

    /**
     * Level changes in either order: a client world created before the server's next world drops the snapshots of the
     * previous one, and a client world still in the previous level drops those of the next one; each applies only its
     * own, and ends with the objects of its own server world.
     */
    @Test
    void testLevelChange()
    {
        final LoopbackNetwork network = new LoopbackNetwork();
        final ControllableNetworkTime time = new ControllableNetworkTime();
        final Transport serverTransport = network.open(UdpTransport.DEFAULT_PORT);
        try (NetworkServer server = new NetworkServer(StandardLevel.serverConfig(), serverTransport, time);
             NetworkClient client = new NetworkClient(StandardLevel.clientConfig(serverTransport.getLocalAddress(),
                                                                                 "Player"),
                                                      network.open(UdpTransport.EPHEMERAL_PORT),
                                                      time))
        {
            final StandardLevel server0 = level(server, 0);
            final StandardLevel client0 = level(client, 0);
            server0.create(StandardLevel.ROCK, 0, 1.0, 0.0);
            server0.create(StandardLevel.ROCK, 0, 2.0, 0.0);
            client.connect();
            steps(time, server0, client0, 120);
            assertEquals(ConnectionState.CONNECTED, client.getState());
            assertEquals(2.0, client0.clientX(2));
            assertEquals(0, client0.client.getStats().getForeignSnapshots());

            // The client changes level first: the snapshots of the previous world are dropped.
            client0.client.close();
            final StandardLevel client1 = level(client, 1);
            steps(time, server0, client1, PHASE);
            assertEquals(SNAPSHOTS, client1.client.getStats().getForeignSnapshots());
            assertEquals(ClientWorld.NO_SNAPSHOT, client1.client.getSnapshotTick());
            assertEquals(World.NO_OBJECT, client1.client.findObject(1));

            // Then the server: the client applies the snapshots of its epoch.
            server0.server.close();
            final StandardLevel server1 = level(server, 1);
            server1.create(StandardLevel.ROCK, 0, 5.0, 0.5);
            steps(time, server1, client1, PHASE);
            assertEquals(SNAPSHOTS, client1.client.getStats().getForeignSnapshots());
            assertEquals(server1.server.getTick() - 3, client1.client.getSnapshotTick());
            assertEquals(World.NO_OBJECT, client1.client.findObject(2));
            final int snapshotTick = client1.client.getSnapshotTick();

            // The server changes level first: the client still in the previous level drops the next one's snapshots.
            server1.server.close();
            final StandardLevel server2 = level(server, 2);
            server2.create(StandardLevel.ROCK, 0, -4.0, 0.0);
            server2.create(StandardLevel.ROCK, 0, -8.0, 0.0);
            steps(time, server2, client1, PHASE);
            assertEquals(2 * SNAPSHOTS, client1.client.getStats().getForeignSnapshots());
            assertEquals(snapshotTick, client1.client.getSnapshotTick());
            assertEquals(World.NO_OBJECT, client1.client.findObject(2));
            assertTrue(client1.clientX(1) > 5.0);

            client1.client.close();
            final StandardLevel client2 = level(client, 2);
            steps(time, server2, client2, PHASE);
            assertEquals(0, client2.client.getStats().getForeignSnapshots());
            assertEquals(-4.0, client2.clientX(1));
            assertEquals(-8.0, client2.clientX(2));
            assertEquals(0, client2.client.getStats().getDroppedSnapshots());
        }
    }

    /**
     * Creates the server level of an epoch.
     *
     * @param server The session.
     * @param epoch The epoch.
     * @return The level.
     */
    private static StandardLevel level(NetworkServer server, int epoch)
    {
        final StandardLevel level = new StandardLevel();
        return level.bind(new ServerWorld(level.world, server, level.schema, epoch));
    }

    /**
     * Creates the client level of an epoch.
     *
     * @param client The session.
     * @param epoch The epoch.
     * @return The level.
     */
    private static StandardLevel level(NetworkClient client, int epoch)
    {
        final StandardLevel level = new StandardLevel();
        return level.bind(new ClientWorld(level.world, client, level.schema, epoch));
    }
}
