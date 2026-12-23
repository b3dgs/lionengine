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

/**
 * Test the unreliable-sequenced channel between sessions: streams numbered by the session, newest wins per stream with
 * wrap-around, each message sent once, the messages of each player (REQ-NET-004, ADR-0039 section 3, ADR-0106).
 */
final class UnreliableChannelTest
{
    /** Highest stream id of the game, the last stream being the session's. */
    private static final int LAST_STREAM = Protocol.GAME_STREAMS - 1;
    /** Sequence of a raw message. */
    private static final int SEQUENCE = 5;
    /** Steps given to deliver everything. */
    private static final int DELIVERY_STEPS = 12;

    /**
     * Writes an unreliable entry of one byte.
     *
     * @param writer The writer of the packet.
     * @param stream The stream id.
     * @param sequence The stream sequence.
     * @param value The byte.
     */
    private static void entry(NetWriter writer, int stream, int sequence, int value)
    {
        Entries.beginUnreliable(writer, stream, sequence, 0, 1, 1);
        writer.writeByte((byte) value);
    }

    /** Rig of the test. */
    private final SessionRig rig = new SessionRig();
    /** Messages received by the server. */
    private final MessageLog serverLog = new MessageLog();

    /**
     * Closes the rig.
     */
    @AfterEach
    void cleanUp()
    {
        rig.close();
    }

    /**
     * Messages on several streams, interleaved, are all delivered in order with their stream: each stream numbers its
     * own messages.
     */
    @Test
    void testStreams()
    {
        ByteChannels.listen(rig.getServer(), serverLog);
        final NetworkClient client = rig.join("Ann", new EventLog());
        for (int i = 0; i < DELIVERY_STEPS; i++)
        {
            ByteChannels.sendUnreliable(client, 0, MessageLog.message(i, 1));
            ByteChannels.sendUnreliable(client, LAST_STREAM, MessageLog.message(i, 2));
            ByteChannels.sendUnreliable(client, LAST_STREAM, MessageLog.message(i + DELIVERY_STEPS, 2));
        }
        rig.step();
        rig.step();

        final List<byte[]> first = serverLog.of(0);
        final List<byte[]> last = serverLog.of(LAST_STREAM);
        assertEquals(DELIVERY_STEPS, first.size());
        assertEquals(DELIVERY_STEPS * 2, last.size());
        for (int i = 0; i < DELIVERY_STEPS; i++)
        {
            assertArrayEquals(MessageLog.bytes(i, 1), first.get(i));
            assertArrayEquals(MessageLog.bytes(i, 2), last.get(i * 2));
            assertArrayEquals(MessageLog.bytes(i + DELIVERY_STEPS, 2), last.get(i * 2 + 1));
        }
        final NetWriter message = MessageLog.message(0, 1);

        assertThrows(IllegalArgumentException.class, () -> ByteChannels.sendUnreliable(client, -1, message));
        assertThrows(IllegalArgumentException.class, () -> ByteChannels.sendUnreliable(client, Protocol.SESSION_STREAM, message));
        assertThrows(IllegalArgumentException.class, () -> ByteChannels.sendUnreliable(client, Protocol.STREAMS, message));
        assertThrows(IllegalArgumentException.class, () -> ByteChannels.sendUnreliable(client, 0, null));
    }

    /**
     * Newest wins: a message not newer than the last delivered one of its stream is dropped, another stream is not
     * affected, and the sequence wraps after 65535 (a newer one is at most 32767 ahead).
     */
    @Test
    void testNewestWins()
    {
        ByteChannels.listen(rig.getServer(), serverLog);
        try (RawPeer peer = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT)))
        {
            final NetAddress server = rig.getAddress();
            peer.prove(rig.getServer(), server, rig.clientConfig("Ann"), 1L, UdpTransport.DEFAULT_MAX_PAYLOAD);
            rig.step();
            final long token = peer.pollAccept().getToken();

            NetWriter writer = peer.begin(PacketType.DATA, token, 0);
            entry(writer, 0, SEQUENCE, 1);
            entry(writer, 0, SEQUENCE, 2);
            entry(writer, 0, SEQUENCE - 1, 3);
            entry(writer, 1, SEQUENCE - 1, 4);
            peer.send(server);
            final int far = SEQUENCE + Sequences.HALF - 1;
            writer = peer.begin(PacketType.DATA, token, 1);
            entry(writer, 0, far, 5);
            entry(writer, 0, (far + Sequences.HALF - 1) & Sequences.MASK, 6);
            entry(writer, 0, far, 7);
            peer.send(server);
            rig.step();

            assertEquals(List.of(Integer.valueOf(1), Integer.valueOf(5), Integer.valueOf(6)),
                         values(serverLog.of(0)));
            assertEquals(List.of(Integer.valueOf(4)), values(serverLog.of(1)));
        }
    }

    /**
     * An unreliable message is sent once: lost, it is never delivered nor resent; the server sends each player its
     * own messages.
     */
    @Test
    void testSentOnceToEachPlayer()
    {
        final MessageLog annLog = new MessageLog();
        final MessageLog bobLog = new MessageLog();
        final DroppingTransport transport = new DroppingTransport(rig.open(UdpTransport.EPHEMERAL_PORT));
        final NetworkClient ann = rig.client(rig.clientConfig("Ann"), transport);
        ByteChannels.listen(ann, annLog);
        ann.connect();
        final NetworkClient bob = rig.join("Bob", new EventLog());
        ByteChannels.listen(bob, bobLog);
        ByteChannels.listen(rig.getServer(), serverLog);

        assertEquals(2, rig.getServer().getConnectionCount());

        ByteChannels.sendUnreliable(rig.getServer(), 1, 0, MessageLog.message(1, 1));
        ByteChannels.sendUnreliable(rig.getServer(), 2, 0, MessageLog.message(2, 1));
        ByteChannels.sendUnreliable(ann, 0, MessageLog.message(0, 1));
        transport.drop(0, 1);
        rig.run(DELIVERY_STEPS);

        assertEquals(0, serverLog.size());
        assertEquals(List.of(Integer.valueOf(MessageLog.bytes(1, 1)[0])), values(annLog.of(0)));
        assertEquals(List.of(Integer.valueOf(MessageLog.bytes(2, 1)[0])), values(bobLog.of(0)));
        assertEquals(0, ann.getStats().getResentMessages());
    }

    /**
     * Returns the first byte of each message.
     *
     * @param messages The messages.
     * @return Their first bytes.
     */
    private static List<Integer> values(List<byte[]> messages)
    {
        return messages.stream().map(message -> Integer.valueOf(message[0])).toList();
    }
}
