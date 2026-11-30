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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test the channels between a server and three clients over a loopback network under the conditions of the
 * integration test of the feature page (latency 0.1 s, jitter 0.02 s, loss 0.1, duplication 0.05, reordering 0.05,
 * fixed seeds): every reliable message, fragmented ones included, is delivered once and in order both ways; the
 * unreliable messages of a stream arrive in increasing order, newest wins (REQ-NET-004, REQ-NET-012, ADR-0039 section
 * 3, ADR-0106).
 */
final class ChannelConditionsTest
{
    /** Clients. */
    private static final int CLIENTS = 3;
    /** Reliable messages sent each way per client and step while sending. */
    private static final int PER_STEP = 3;
    /** Steps sending reliable messages. */
    private static final int SEND_STEPS = 100;
    /** Steps of the test, 20 s. */
    private static final int STEPS = 1200;
    /** Steps given to the clients to join, 10 s. */
    private static final int JOIN_STEPS = 600;
    /** Every this many messages, one of 64 KiB. */
    private static final int LARGE_EVERY = 60;
    /** Length factor of the other messages, giving lengths from 0 to about 3,000 bytes. */
    private static final int LENGTH_FACTOR = 337;
    /** Largest length of the varied messages. */
    private static final int LENGTH_RANGE = 3001;
    /** Seed offset of the messages of each player. */
    private static final int PLAYER_SEEDS = 100_000;
    /** Length of an input frame of a client. */
    private static final int FRAME = 20;
    /** Length of a snapshot of the server, three fragments. */
    private static final int SNAPSHOT = 3000;
    /** Steps between two snapshots. */
    private static final int SNAPSHOT_STEPS = 3;
    /** Stream of the input frames. */
    private static final int FRAMES = 0;
    /** Stream of the snapshots. */
    private static final int SNAPSHOTS = 1;
    /** Smallest ratio of unreliable messages delivered under 10 % loss. */
    private static final double DELIVERED = 0.5;

    /**
     * Returns the length of a reliable message.
     *
     * @param index The message index.
     * @return The length.
     */
    private static int length(int index)
    {
        final int length;
        if (index % LARGE_EVERY == LARGE_EVERY - 1)
        {
            length = Protocol.MAX_RELIABLE_SIZE;
        }
        else
        {
            length = index * LENGTH_FACTOR % LENGTH_RANGE;
        }
        return length;
    }

    /**
     * Writes an unreliable message starting with its index.
     *
     * @param writer The writer, cleared first.
     * @param index The index.
     * @param length The length.
     * @return The writer.
     */
    private static NetWriter indexed(NetWriter writer, int index, int length)
    {
        writer.clear();
        writer.writeInt(index);
        writer.writeBytes(new byte[length - NetWriter.INT_BYTES], 0, length - NetWriter.INT_BYTES);
        return writer;
    }

    /**
     * Checks the reliable messages of a player against the ones sent.
     *
     * @param player The player id, giving the seeds.
     * @param messages The messages received.
     */
    private static void assertReliable(int player, List<byte[]> messages)
    {
        assertEquals(SEND_STEPS * PER_STEP, messages.size());
        for (int i = 0; i < messages.size(); i++)
        {
            assertArrayEquals(MessageLog.bytes(player * PLAYER_SEEDS + i, length(i)), messages.get(i));
        }
    }

    /**
     * Checks that the unreliable messages of a stream arrived in increasing order, most of them.
     *
     * @param messages The messages received.
     * @param sent The messages sent.
     */
    private static void assertUnreliable(List<byte[]> messages, int sent)
    {
        int previous = -1;
        for (final byte[] message : messages)
        {
            final int index = PacketCodec.getInt(message, 0);
            assertTrue(index > previous, () -> "Index " + index + " after " + messages.size());
            previous = index;
        }
        assertTrue(messages.size() > sent * DELIVERED, () -> "Delivered " + messages.size() + " of " + sent);
    }

    /**
     * Every reliable message is delivered once and in order both ways, and the unreliable messages in increasing order,
     * for several seeds.
     *
     * @param seed The seed of the conditions.
     */
    @ParameterizedTest
    @ValueSource(longs =
    {
        11L, 12L, 13L
    })
    void testDelivery(long seed)
    {
        final NetworkConditions conditions = new NetworkConditions(0.1, 0.02, 0.1, 0.05, 0.05, seed);
        try (SessionRig rig = new SessionRig(SessionRig.serverConfig(), conditions))
        {
            final MessageLog serverLog = new MessageLog();
            ByteChannels.listen(rig.getServer(), serverLog);
            final List<NetworkClient> clients = new ArrayList<>();
            final List<MessageLog> logs = new ArrayList<>();
            for (int i = 0; i < CLIENTS; i++)
            {
                final NetworkClient client = rig.client(rig.clientConfig("Player" + i));
                final MessageLog log = new MessageLog();
                ByteChannels.listen(client, log);
                client.connect();
                clients.add(client);
                logs.add(log);
            }
            rig.run(JOIN_STEPS);
            final NetWriter writer = new NetWriter(SNAPSHOT);
            for (int step = 0; step < STEPS; step++)
            {
                for (int i = 0; i < CLIENTS; i++)
                {
                    send(rig.getServer(), clients.get(i), step, writer);
                }
                rig.step();
            }

            for (int i = 0; i < CLIENTS; i++)
            {
                final NetworkClient client = clients.get(i);
                final int player = client.getPlayerId();
                assertEquals(ConnectionState.CONNECTED, client.getState());
                assertReliable(player, serverLog.of(player, MessageLog.RELIABLE));
                assertReliable(player, logs.get(i).of(MessageLog.RELIABLE));
                assertUnreliable(serverLog.of(player, FRAMES), STEPS);
                assertUnreliable(logs.get(i).of(SNAPSHOTS), STEPS / SNAPSHOT_STEPS);
                assertTrue(client.getStats().getResentMessages() > 0);
                assertTrue(rig.getServer().getStats(player).getResentMessages() > 0);
            }
        }
    }

    /**
     * Sends the messages of a step between the server and a client.
     *
     * @param server The server.
     * @param client The client.
     * @param step The step.
     * @param writer The writer of the unreliable messages.
     */
    private static void send(NetworkServer server, NetworkClient client, int step, NetWriter writer)
    {
        final int player = client.getPlayerId();
        if (step < SEND_STEPS)
        {
            for (int j = 0; j < PER_STEP; j++)
            {
                final int index = step * PER_STEP + j;
                ByteChannels.sendReliable(client, MessageLog.message(player * PLAYER_SEEDS + index, length(index)));
                ByteChannels.sendReliable(server, player, MessageLog.message(player * PLAYER_SEEDS + index, length(index)));
            }
        }
        ByteChannels.sendUnreliable(client, FRAMES, indexed(writer, step, FRAME));
        if (step % SNAPSHOT_STEPS == 0)
        {
            ByteChannels.sendUnreliable(server, player, SNAPSHOTS, indexed(writer, step, SNAPSHOT));
        }
    }
}
