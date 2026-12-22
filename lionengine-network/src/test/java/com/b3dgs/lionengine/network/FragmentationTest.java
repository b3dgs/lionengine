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
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test the fragmentation of the messages between sessions: every size up to 64 KiB for a reliable message and up to
 * 255 fragments for an unreliable one, at each datagram size, both ways; the datagram size of a connection taken from
 * the request of its client; a missing fragment (REQ-NET-004, ADR-0039 section 3, ADR-0106).
 */
final class FragmentationTest
{
    /** Port of the server. */
    private static final int PORT = UdpTransport.DEFAULT_PORT + 1;
    /** Steps given to deliver everything. */
    private static final int DELIVERY_STEPS = 30;
    /** Steps of one resend interval of 0.1 s at 60 Hz. */
    private static final int RESEND_STEPS = 6;
    /** Fragments of the messages of the missing fragment test. */
    private static final int FRAGMENTS = 3;

    /**
     * Returns the lengths of the reliable messages tested at a datagram size.
     *
     * @param payload The datagram size.
     * @return The lengths: empty, one byte, the largest whole message, the smallest fragmented one, two full fragments
     *         and one byte more, 64 KiB.
     */
    private static int[] reliableLengths(int payload)
    {
        final int whole = largestWhole(payload, true);
        final int fragment = Entries.reliableFragmentSize(payload);
        return new int[]
        {
            0, 1, whole, whole + 1, fragment * 2, fragment * 2 + 1, Protocol.MAX_RELIABLE_SIZE
        };
    }

    /**
     * Returns the lengths of the unreliable messages tested at a datagram size.
     *
     * @param payload The datagram size.
     * @return The lengths: empty, the largest whole message, the smallest fragmented one, 255 full fragments.
     */
    private static int[] unreliableLengths(int payload)
    {
        final int whole = largestWhole(payload, false);
        return new int[]
        {
            0, whole, whole + 1, Entries.unreliableFragmentSize(payload) * Protocol.MAX_FRAGMENTS
        };
    }

    /**
     * Returns the largest message whose whole entry fits a packet.
     *
     * @param payload The datagram size.
     * @param reliable {@code true} for a reliable message.
     * @return The length.
     */
    private static int largestWhole(int payload, boolean reliable)
    {
        int length = Entries.room(payload);
        while (bytes(reliable, length) > Entries.room(payload))
        {
            length--;
        }
        return length;
    }

    /**
     * Returns the bytes of a whole entry.
     *
     * @param reliable {@code true} for a reliable message.
     * @param length The length.
     * @return The bytes of the entry.
     */
    private static int bytes(boolean reliable, int length)
    {
        final int bytes;
        if (reliable)
        {
            bytes = Entries.reliableBytes(1, length);
        }
        else
        {
            bytes = Entries.unreliableBytes(1, length);
        }
        return bytes;
    }

    /** Time and network of the sessions. */
    private final SessionRig rig = new SessionRig();
    /** Messages received by the server. */
    private final MessageLog serverLog = new MessageLog();
    /** Messages received by the client. */
    private final MessageLog clientLog = new MessageLog();
    /** Server, on the largest datagram size. */
    private NetworkServer server;
    /** Client. */
    private NetworkClient client;
    /** Transport of the client. */
    private DroppingTransport transport;

    /**
     * Closes the sessions.
     */
    @AfterEach
    void cleanUp()
    {
        client.close();
        server.close();
        rig.close();
    }

    /**
     * Connects a client of a datagram size to a server on the largest one.
     *
     * @param payload The maximum payload of the client transport.
     */
    private void connect(int payload)
    {
        server = SessionRig.server(SessionRig.serverConfig(),
                                   rig.open(PORT, UdpTransport.HIGHEST_MAX_PAYLOAD),
                                   rig.getTime(),
                                   SessionRig.seeded(SessionRig.SERVER_SEED));
        ByteChannels.listen(server, serverLog);
        transport = new DroppingTransport(rig.open(UdpTransport.EPHEMERAL_PORT, payload));
        client = new NetworkClient(new ClientConfig(NetAddress.parse("100::", PORT),
                                                    "Ann",
                                                    SessionRig.GAME,
                                                    SessionRig.VERSION),
                                   transport,
                                   rig.getTime(),
                                   SessionRig.seeded(SessionRig.SERVER_SEED + 1L));
        ByteChannels.listen(client, clientLog);
        client.connect();
        run(SessionRig.JOIN_STEPS);
        server.update();
        assertEquals(ConnectionState.CONNECTED, client.getState());
    }

    /**
     * Runs steps of both sessions.
     *
     * @param steps The steps.
     */
    private void run(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            rig.getTime().advance(SessionRig.STEP);
            server.update();
            client.update();
        }
    }

    /**
     * Reliable messages of every size, whole or fragmented, are delivered intact both ways at each datagram size; the
     * server sends at the datagram size of the client, never above what its transport receives.
     *
     * @param payload The maximum payload of the client transport.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        UdpTransport.LOWEST_MAX_PAYLOAD, UdpTransport.DEFAULT_MAX_PAYLOAD, UdpTransport.HIGHEST_MAX_PAYLOAD
    })
    void testReliableSizes(int payload)
    {
        connect(payload);
        final int[] lengths = reliableLengths(payload);
        for (int i = 0; i < lengths.length; i++)
        {
            ByteChannels.sendReliable(client, MessageLog.message(i, lengths[i]));
            ByteChannels.sendReliable(server, 1, MessageLog.message(i, lengths[i]));
        }
        run(DELIVERY_STEPS);

        assertMessages(lengths, serverLog.of(MessageLog.RELIABLE));
        assertMessages(lengths, clientLog.of(MessageLog.RELIABLE));
        assertEquals(0, transport.getOversizedDrops());
        assertEquals(0, client.getStats().getResentMessages());
    }

    /**
     * Unreliable messages of every size up to 255 fragments are delivered intact both ways at each datagram size; a
     * message over 255 fragments is refused at sending.
     *
     * @param payload The maximum payload of the client transport.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        UdpTransport.LOWEST_MAX_PAYLOAD, UdpTransport.DEFAULT_MAX_PAYLOAD, UdpTransport.HIGHEST_MAX_PAYLOAD
    })
    void testUnreliableSizes(int payload)
    {
        connect(payload);
        final int[] lengths = unreliableLengths(payload);
        for (int i = 0; i < lengths.length; i++)
        {
            ByteChannels.sendUnreliable(client, 0, MessageLog.message(i, lengths[i]));
            ByteChannels.sendUnreliable(server, 1, 0, MessageLog.message(i, lengths[i]));
            run(1);
        }
        run(1);

        assertMessages(lengths, serverLog.of(0));
        assertMessages(lengths, clientLog.of(0));
        assertEquals(0, transport.getOversizedDrops());

        final NetWriter tooLarge = MessageLog.message(0, lengths[lengths.length - 1] + 1);

        assertThrows(IllegalArgumentException.class, () -> ByteChannels.sendUnreliable(client, 0, tooLarge));
    }

    /**
     * An unreliable message missing a fragment is never delivered and the next one of its stream is; a reliable
     * message missing a fragment gets it resent and is delivered once, before the next one.
     */
    @Test
    void testMissingFragment()
    {
        connect(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final int length = Entries.unreliableFragmentSize(UdpTransport.DEFAULT_MAX_PAYLOAD) * FRAGMENTS;
        ByteChannels.sendUnreliable(client, 0, MessageLog.message(0, length));
        transport.drop(1, 1);
        run(1);
        ByteChannels.sendUnreliable(client, 0, MessageLog.message(1, length));
        run(2);

        assertEquals(1, serverLog.size());
        assertArrayEquals(MessageLog.bytes(1, length), serverLog.of(0).get(0));

        serverLog.clear();
        ByteChannels.sendReliable(client, MessageLog.message(0, length));
        ByteChannels.sendReliable(client, MessageLog.message(1, 1));
        transport.drop(1, 1);
        run(1);

        assertEquals(0, serverLog.size());

        run(RESEND_STEPS + 1);

        assertMessages(new int[]
        {
            length, 1
        }, serverLog.of(MessageLog.RELIABLE));
        assertEquals(1, client.getStats().getResentMessages());
    }

    /**
     * Checks received messages against the test messages of some lengths.
     *
     * @param lengths The lengths, the seed of each message being its index.
     * @param messages The messages received.
     */
    private static void assertMessages(int[] lengths, List<byte[]> messages)
    {
        assertEquals(lengths.length, messages.size());
        for (int i = 0; i < lengths.length; i++)
        {
            assertArrayEquals(MessageLog.bytes(i, lengths[i]), messages.get(i));
        }
    }
}
