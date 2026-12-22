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
 * Test the reliable-ordered channel between sessions over a loopback network: messages delivered once and in order
 * both ways, the resend interval, the window of messages in flight, the queue and its overflow, the acknowledgements
 * sent at once, and the checks of the sending methods (REQ-NET-004, REQ-NET-006, REQ-NET-012, ADR-0039 section 3,
 * ADR-0106).
 */
final class ReliableChannelTest
{
    /** Messages sent each way. */
    private static final int MESSAGES = 200;
    /** Length factor of the messages, giving lengths from 0 to about 3,000 bytes. */
    private static final int LENGTH_FACTOR = 337;
    /** Largest length of the varied messages. */
    private static final int LENGTH_RANGE = 3001;
    /** Steps given to deliver everything. */
    private static final int DELIVERY_STEPS = 60;
    /** Steps of one resend interval of 0.1 s at 60 Hz. */
    private static final int RESEND_STEPS = 6;
    /** Resends observed. */
    private static final int RESENDS = 10;
    /** Messages queued beyond the window. */
    private static final int BEYOND_WINDOW = 300;
    /** Steps of about 1.2 s. */
    private static final int FROZEN_STEPS = 70;

    /**
     * Returns the length of a varied message.
     *
     * @param index The message index.
     * @return The length.
     */
    private static int length(int index)
    {
        return index * LENGTH_FACTOR % LENGTH_RANGE;
    }

    /**
     * Checks that a log holds the varied messages in order.
     *
     * @param log The log.
     * @param count The messages expected.
     */
    private static void assertVaried(MessageLog log, int count)
    {
        final List<byte[]> messages = log.of(MessageLog.RELIABLE);
        assertEquals(count, messages.size());
        for (int i = 0; i < count; i++)
        {
            assertArrayEquals(MessageLog.bytes(i, length(i)), messages.get(i));
        }
    }

    /** Rig of the test. */
    private final SessionRig rig = new SessionRig();
    /** Messages received by the server. */
    private final MessageLog serverLog = new MessageLog();
    /** Messages received by the client. */
    private final MessageLog clientLog = new MessageLog();
    /** Connection events of the client. */
    private final EventLog events = new EventLog();

    /**
     * Closes the rig.
     */
    @AfterEach
    void cleanUp()
    {
        rig.close();
    }

    /**
     * Joins a client, both sessions recording their messages.
     *
     * @return The connected client.
     */
    private NetworkClient join()
    {
        ByteChannels.listen(rig.getServer(), serverLog);
        final NetworkClient client = rig.join("Ann", events);
        ByteChannels.listen(client, clientLog);
        assertEquals(ConnectionState.CONNECTED, client.getState());
        return client;
    }

    /**
     * Messages of every size, fragmented or not, sent both ways in one burst, are delivered once and in order to the
     * right listener, with the player id of the sender; nothing is resent when the acknowledgements come in time.
     */
    @Test
    void testOrderedOnce()
    {
        final NetworkClient client = join();
        for (int i = 0; i < MESSAGES; i++)
        {
            ByteChannels.sendReliable(client, MessageLog.message(i, length(i)));
            ByteChannels.sendReliable(rig.getServer(), 1, MessageLog.message(i, length(i)));
        }
        rig.run(DELIVERY_STEPS);

        assertVaried(serverLog, MESSAGES);
        assertVaried(clientLog, MESSAGES);
        assertEquals(List.of(Integer.valueOf(1)), serverLog.senders().stream().distinct().toList());
        assertEquals(List.of(Integer.valueOf(0)), clientLog.senders().stream().distinct().toList());
        assertEquals(0, client.getStats().getResentMessages());
        assertEquals(0, rig.getServer().getStats(1).getResentMessages());
        assertEquals(0, client.getStats().getDrops(DropCause.MALFORMED));
    }

    /**
     * A message not acknowledged is sent again once every 0.1 s, each copy counted as resent; once acknowledged it is
     * delivered once and no longer sent.
     */
    @Test
    void testResendInterval()
    {
        final NetworkClient client = join();
        rig.setServerRunning(false);
        ByteChannels.sendReliable(client, MessageLog.message(0, 1));
        rig.run(RESENDS * RESEND_STEPS + 1);

        assertEquals(RESENDS, client.getStats().getResentMessages());

        rig.run(RESEND_STEPS - 1);

        assertEquals(RESENDS, client.getStats().getResentMessages());

        rig.setServerRunning(true);
        rig.run(RESEND_STEPS * 2);

        assertEquals(RESENDS, client.getStats().getResentMessages());
        assertEquals(1, serverLog.size());
    }

    /**
     * Only the first 256 messages from the oldest one not acknowledged are in flight; the next ones leave once the
     * first are acknowledged.
     */
    @Test
    void testWindow()
    {
        final NetworkClient client = join();
        rig.setServerRunning(false);
        for (int i = 0; i < BEYOND_WINDOW; i++)
        {
            ByteChannels.sendReliable(client, MessageLog.message(i, 1));
        }
        rig.step();
        rig.setServerRunning(true);
        rig.step();

        assertEquals(Protocol.RELIABLE_WINDOW, serverLog.size());

        rig.step();

        assertEquals(BEYOND_WINDOW, serverLog.size());
        for (int i = 0; i < BEYOND_WINDOW; i++)
        {
            assertArrayEquals(MessageLog.bytes(i, 1), serverLog.of(MessageLog.RELIABLE).get(i));
        }
    }

    /**
     * 1,024 messages not acknowledged fit the queue; one more overflows it: the next update of the client sends
     * {@code DISCONNECT} with {@link DisconnectReason#OVERFLOW} and reports it, the messages sent meanwhile being
     * discarded; the server ends the connection when it receives the leave.
     */
    @Test
    void testClientOverflow()
    {
        final NetworkClient client = join();
        rig.setServerRunning(false);
        for (int i = 0; i < Protocol.RELIABLE_QUEUE; i++)
        {
            ByteChannels.sendReliable(client, MessageLog.message(i, 1));
        }
        rig.step();

        assertEquals(ConnectionState.CONNECTED, client.getState());

        ByteChannels.sendReliable(client, MessageLog.message(0, 1));
        ByteChannels.sendReliable(client, MessageLog.message(0, 1));
        ByteChannels.sendUnreliable(client, 0, MessageLog.message(0, 1));

        assertEquals(ConnectionState.CONNECTED, client.getState());

        rig.step();

        assertEquals("DISCONNECTED OVERFLOW", events.last());

        rig.setServerRunning(true);
        rig.step();

        assertEquals(Protocol.RELIABLE_WINDOW, serverLog.size());
        assertEquals(0, rig.getServer().getConnectionCount());
    }

    /**
     * The queue counts fragments: as many 64 KiB messages as their fragments fit 1,024 places are queued, one more
     * overflows.
     */
    @Test
    void testOverflowCountsFragments()
    {
        final NetworkClient client = join();
        rig.setServerRunning(false);
        final int fragmentSize = Entries.reliableFragmentSize(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final int fragments = (Protocol.MAX_RELIABLE_SIZE + fragmentSize - 1) / fragmentSize;
        final NetWriter large = MessageLog.message(1, Protocol.MAX_RELIABLE_SIZE);
        for (int i = 0; i < Protocol.RELIABLE_QUEUE / fragments; i++)
        {
            ByteChannels.sendReliable(client, large);
        }
        rig.step();

        assertEquals(ConnectionState.CONNECTED, client.getState());

        ByteChannels.sendReliable(client, large);
        rig.step();

        assertEquals("DISCONNECTED OVERFLOW", events.last());
    }

    /**
     * On the server, an overflow ends the connection of the player at its next update, sending {@code DISCONNECT} with
     * {@link DisconnectReason#OVERFLOW}, which the client reports.
     */
    @Test
    void testServerOverflow()
    {
        final NetworkClient client = join();
        rig.freeze(client);
        for (int i = 0; i <= Protocol.RELIABLE_QUEUE; i++)
        {
            ByteChannels.sendReliable(rig.getServer(), 1, MessageLog.message(i, 1));
        }

        assertEquals(1, rig.getServer().getConnectionCount());

        rig.step();

        assertEquals(0, rig.getServer().getConnectionCount());

        client.update();

        assertEquals("DISCONNECTED OVERFLOW", events.last());
        assertEquals(0, clientLog.size());
        client.close();
    }

    /**
     * After 32 packets received without one sent back, an empty {@code DATA} packet acknowledges them at once, so that
     * a burst is acknowledged whole and none of it counts as lost.
     */
    @Test
    void testBurstAcknowledged()
    {
        final NetworkClient client = join();
        rig.freeze(client);
        for (int i = 0; i < FROZEN_STEPS; i++)
        {
            ByteChannels.sendUnreliable(rig.getServer(), 1, 0, MessageLog.message(i, 1));
            rig.step();
        }
        client.update();
        for (int i = 0; i <= RESEND_STEPS; i++)
        {
            rig.step();
            client.update();
        }

        assertEquals(FROZEN_STEPS, clientLog.size());
        assertEquals(0.0, rig.getServer().getStats(1).getPacketLoss());
        client.close();
    }

    /**
     * A reliable message is acknowledged in the update that receives it, without waiting for the keepalive interval.
     */
    @Test
    void testAcknowledgedAtOnce()
    {
        final RecordingTransport transport = new RecordingTransport(rig.open(UdpTransport.DEFAULT_PORT + 1),
                                                                    rig.getTime());
        try (NetworkServer server = SessionRig.server(SessionRig.serverConfig(),
                                                      transport,
                                                      rig.getTime(),
                                                      SessionRig.seeded(SessionRig.SERVER_SEED));
             NetworkClient client = new NetworkClient(new ClientConfig(transport.getLocalAddress(),
                                                                       "Ann",
                                                                       SessionRig.GAME,
                                                                       SessionRig.VERSION),
                                                      rig.open(UdpTransport.EPHEMERAL_PORT),
                                                      rig.getTime(),
                                                      SessionRig.seeded(SessionRig.SERVER_SEED + 1L)))
        {
            ByteChannels.listen(server, new MessageLog());
            client.connect();
            for (int i = 0; i < RESEND_STEPS / 2; i++)
            {
                rig.getTime().advance(SessionRig.STEP);
                server.update();
                client.update();
            }
            assertEquals(ConnectionState.CONNECTED, client.getState());

            ByteChannels.sendReliable(client, MessageLog.message(0, 1));
            client.update();
            transport.clear();
            rig.getTime().advance(SessionRig.STEP);
            server.update();

            assertEquals(List.of(Long.valueOf(rig.getTime().nanoTime())), transport.times(PacketType.DATA));
        }
    }

    /**
     * The sending methods check their arguments and the state of the session.
     */
    @Test
    void testSendChecks()
    {
        final NetworkClient client = join();
        final NetworkServer server = rig.getServer();
        final NetWriter tooLarge = MessageLog.message(0, Protocol.MAX_RELIABLE_SIZE + 1);
        final NetWriter message = MessageLog.message(0, 1);

        assertThrows(IllegalArgumentException.class, () -> ByteChannels.sendReliable(client, null));
        assertThrows(IllegalArgumentException.class, () -> ByteChannels.sendReliable(client, tooLarge));
        assertThrows(IllegalArgumentException.class, () -> ByteChannels.sendReliable(server, 1, null));
        assertThrows(IllegalArgumentException.class, () -> ByteChannels.sendReliable(server, 1, tooLarge));
        assertThrows(IllegalArgumentException.class, () -> ByteChannels.sendReliable(server, 2, message));
        assertThrows(IllegalArgumentException.class, () -> ByteChannels.sendUnreliable(server, 2, 0, message));

        ByteChannels.sendReliable(client, MessageLog.message(0, Protocol.MAX_RELIABLE_SIZE));
        rig.close(client);

        assertThrows(IllegalStateException.class, () -> ByteChannels.sendReliable(client, message));
        assertThrows(IllegalStateException.class, () -> ByteChannels.sendUnreliable(client, 0, message));

        final NetworkClient idle = rig.client(rig.clientConfig("Bob"));

        assertThrows(IllegalStateException.class, () -> ByteChannels.sendReliable(idle, message));

        server.close();

        assertThrows(IllegalStateException.class, () -> ByteChannels.sendReliable(server, 1, message));
    }

    /**
     * A peer that breaks the order of the reliable fragments is left with {@link DisconnectReason#PROTOCOL_ERROR}, on
     * either side; a malformed entry drops its packet only.
     */
    @Test
    void testProtocolError()
    {
        try (RawPeer peer = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT)))
        {
            final NetAddress server = rig.getAddress();
            peer.prove(rig.getServer(), server, rig.clientConfig("Ann"), 1L, UdpTransport.DEFAULT_MAX_PAYLOAD);
            rig.step();
            final long token = peer.pollAccept().getToken();
            peer.answer(server, token);
            rig.step();
            // The player list follows the answer in a DATA packet (ADR-0108)
            peer.drain();
            final int fragmentSize = Entries.reliableFragmentSize(UdpTransport.DEFAULT_MAX_PAYLOAD);

            peer.begin(PacketType.DATA, token, 0).writeByte((byte) (Entries.UNRELIABLE_FRAGMENT + 1));
            peer.send(server);
            rig.step();

            assertEquals(1, rig.getServer().getStats(1).getDrops(DropCause.MALFORMED));
            assertEquals(1, rig.getServer().getConnectionCount());

            final NetWriter writer = peer.begin(PacketType.DATA, token, 0);
            Entries.beginReliable(writer, 0, 1, 2, fragmentSize);
            writer.writeBytes(new byte[fragmentSize], 0, fragmentSize);
            peer.send(server);
            rig.step();

            assertEquals(0, rig.getServer().getConnectionCount());
            assertEquals(DisconnectReason.PROTOCOL_ERROR, peer.pollDisconnect().getDisconnectReason());
        }
    }

    /**
     * A server that sends a whole message inside a fragmented one is left with
     * {@link DisconnectReason#PROTOCOL_ERROR}, reported to the listeners and sent to it.
     */
    @Test
    void testClientProtocolError()
    {
        try (RawPeer server = new RawPeer(rig.open(UdpTransport.DEFAULT_PORT + 1)))
        {
            final NetworkClient client = rig.client(new ClientConfig(server.getAddress(),
                                                                     "Ann",
                                                                     SessionRig.GAME,
                                                                     SessionRig.VERSION));
            client.addConnectionListener(events);
            ByteChannels.listen(client, clientLog);
            client.connect();
            final long nonce = server.pollRequest().getNonce();
            final NetAddress address = server.getSender();
            final Connection accepted = new Connection();
            accepted.setNonce(nonce);
            accepted.accept(1, 1L, 0);
            SessionPacket.writeAccept(server.begin(PacketType.CONNECT_ACCEPT, 0L, 0),
                                      accepted,
                                      rig.getServer().getConfig(),
                                      rig.getServer().getServerName());
            server.send(address);
            rig.step();
            final int fragmentSize = Entries.reliableFragmentSize(UdpTransport.DEFAULT_MAX_PAYLOAD);

            final NetWriter writer = server.begin(PacketType.DATA, 1L, 0);
            Entries.beginReliable(writer, 0, 0, 2, fragmentSize);
            writer.writeBytes(new byte[fragmentSize], 0, fragmentSize);
            server.send(address);
            final NetWriter whole = server.begin(PacketType.DATA, 1L, 1);
            Entries.beginReliable(whole, 1, 0, 1, 1);
            whole.writeByte((byte) 1);
            server.send(address);
            rig.step();

            assertEquals("DISCONNECTED PROTOCOL_ERROR", events.last());
            assertEquals(0, clientLog.size());
            // The client answered the acceptance at once (ADR-0466)
            assertEquals(PacketType.DATA, server.poll());
            assertEquals(DisconnectReason.PROTOCOL_ERROR, server.pollDisconnect().getDisconnectReason());
        }
    }
}
