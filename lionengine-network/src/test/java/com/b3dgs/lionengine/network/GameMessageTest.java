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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Test the game messages between sessions over a loopback network: registration and content hash at the join, routing
 * to the server, to one player, to everyone and to everyone but one, the listeners, the size limits both ways, the
 * argument and state checks, and the invalid messages that end a connection (REQ-NET-011, ADR-0039 section 8,
 * ADR-0109).
 */
final class GameMessageTest
{
    /** Steps that deliver everything over a loopback network. */
    private static final int SETTLE = 3;
    /** Largest reliable message. */
    private static final int MAX_RELIABLE = 65_536;
    /** Largest unreliable message at the default datagram size of 1,200 bytes. */
    private static final int MAX_UNRELIABLE = 1173;
    /** Largest unreliable message at the lowest datagram size of 512 bytes. */
    private static final int MAX_UNRELIABLE_LOWEST = 485;

    /** Rig. */
    private SessionRig rig;
    /** Server. */
    private NetworkServer server;
    /** Messages of the server. */
    private TestMessages serverLog;
    /** Ann, player 1. */
    private NetworkClient ann;
    /** Messages of Ann. */
    private TestMessages annLog;
    /** Bob, player 2. */
    private NetworkClient bob;
    /** Messages of Bob. */
    private TestMessages bobLog;
    /** Messages of Cat. */
    private TestMessages catLog;

    /**
     * Joins Ann, Bob and Cat to a server, every session registering the types of the tests and listening to them.
     */
    @BeforeEach
    void before()
    {
        rig = new SessionRig(SessionRig.serverConfig().withMessageTypes(TestMessages.all()));
        server = rig.getServer();
        serverLog = new TestMessages().listen(server);
        annLog = new TestMessages();
        ann = join(rig.clientConfig("Ann").withMessageTypes(TestMessages.all()), annLog);
        bobLog = new TestMessages();
        bob = join(rig.clientConfig("Bob").withMessageTypes(TestMessages.all()), bobLog);
        catLog = new TestMessages();
        join(rig.clientConfig("Cat").withMessageTypes(TestMessages.all()), catLog);
    }

    /**
     * Closes the rig.
     */
    @AfterEach
    void after()
    {
        rig.close();
    }

    /**
     * Joins a client and lets its list arrive.
     *
     * @param config The configuration.
     * @param log The record of its messages, or {@code null} for none.
     * @return The client.
     */
    private NetworkClient join(ClientConfig config, TestMessages log)
    {
        final NetworkClient client = rig.client(config);
        if (log != null)
        {
            log.listen(client);
        }
        client.connect();
        rig.run(SETTLE);
        return client;
    }

    /**
     * Joins a client on its own transport.
     *
     * @param name The player name.
     * @param maxPayload The maximum payload of its transport.
     * @param log The record of its messages.
     * @return The client.
     */
    private NetworkClient join(String name, int maxPayload, TestMessages log)
    {
        final ClientConfig config = rig.clientConfig(name).withMessageTypes(TestMessages.all());
        final NetworkClient client = rig.client(config, rig.open(UdpTransport.EPHEMERAL_PORT, maxPayload));
        log.listen(client);
        client.connect();
        rig.run(SETTLE);
        return client;
    }

    /**
     * Joins a client whose state is recorded, to check how its connection ends.
     *
     * @param types The types of the client.
     * @param log The record of its state.
     * @return The client.
     */
    private NetworkClient joinWatched(MessageType<?>[] types, EventLog log)
    {
        final NetworkClient client = rig.client(rig.clientConfig("Dan").withMessageTypes(types));
        client.addConnectionListener(log);
        client.connect();
        rig.run(SETTLE);
        return client;
    }

    /**
     * Relays the position of a player to the others.
     *
     * @param senderId The player.
     * @param position The position.
     */
    private void relay(int senderId, TestMessages.Position position)
    {
        server.sendToAllExcept(senderId, TestMessages.POSITION, position);
    }

    /**
     * A client sends messages of every type to the server, which receives them with the player id of the sender, the
     * reliable ones in order.
     */
    @Test
    void testClientToServer()
    {
        ann.send(TestMessages.TEXT, "hello");
        ann.send(TestMessages.POSITION, new TestMessages.Position(3, -4));
        ann.send(TestMessages.COUNT, Integer.valueOf(7));
        bob.send(TestMessages.BLOB, TestMessages.bytes(10));
        bob.send(TestMessages.PING, TestMessages.bytes(20));
        rig.run(SETTLE);

        assertEquals(List.of("1 position 3,-4", "1 text hello", "1 count 7", "2 bytes 20", "2 bytes 10"),
                     serverLog.getReceived());
        assertTrue(annLog.getReceived().isEmpty());
    }

    /**
     * The server sends to one player, to everyone, and to everyone but one; each client receives what is for it, with
     * the server as sender.
     */
    @Test
    void testRouting()
    {
        server.send(bob.getPlayerId(), TestMessages.TEXT, "one");
        server.sendToAll(TestMessages.TEXT, "all");
        server.sendToAllExcept(ann.getPlayerId(), TestMessages.TEXT, "others");
        server.sendToAllExcept(PlayerInfo.SERVER_ID, TestMessages.TEXT, "none excluded");
        server.sendToAllExcept(99, TestMessages.POSITION, new TestMessages.Position(1, 2));
        rig.run(SETTLE);

        assertEquals(List.of("0 position 1,2", "0 text all", "0 text none excluded"), annLog.getReceived());
        assertEquals(List.of("0 position 1,2", "0 text one", "0 text all", "0 text others", "0 text none excluded"),
                     bobLog.getReceived());
        assertEquals(List.of("0 position 1,2", "0 text all", "0 text others", "0 text none excluded"),
                     catLog.getReceived());
        assertTrue(serverLog.getReceived().isEmpty());
    }

    /**
     * The server relays the message of a player to the others from its listener.
     */
    @Test
    void testRelay()
    {
        server.addMessageListener(TestMessages.POSITION, this::relay);
        bob.send(TestMessages.POSITION, new TestMessages.Position(5, 6));
        rig.run(SETTLE);

        assertEquals(List.of("2 position 5,6"), serverLog.getReceived());
        assertEquals(List.of("0 position 5,6"), annLog.getReceived());
        assertTrue(bobLog.getReceived().isEmpty());
        assertEquals(List.of("0 position 5,6"), catLog.getReceived());
    }

    /**
     * Reliable game messages and player events reach a client in the order of the server.
     */
    @Test
    void testOrderWithPlayerEvents()
    {
        final List<String> order = new ArrayList<>();
        ann.addPlayerListener(new PlayerListener()
        {
            @Override
            public void onPropertyChanged(PlayerInfo player, String key, String previousValue)
            {
                order.add(key + "=" + player.getProperty(key));
            }
        });
        ann.addMessageListener(TestMessages.TEXT, (sender, text) -> order.add(text));

        server.sendToAll(TestMessages.TEXT, "before");
        server.setProperty(bob.getPlayerId(), "team", "red");
        server.sendToAll(TestMessages.TEXT, "after");
        rig.run(SETTLE);

        assertEquals(List.of("before", "team=red", "after"), order);
    }

    /**
     * Every listener of a type receives each message, in registration order, read for it by the codec; a listener
     * registered or removed during a delivery takes effect from the next message.
     */
    @Test
    void testListeners()
    {
        final List<String> order = new ArrayList<>();
        final MessageListener<String> late = (sender, text) -> order.add("late " + text);
        final MessageListener<String> second = (sender, text) -> order.add("second " + text);
        final MessageListener<String> first = (sender, text) ->
        {
            order.add("first " + text);
            if ("add".equals(text))
            {
                server.addMessageListener(TestMessages.TEXT, late);
            }
            else if ("remove".equals(text))
            {
                server.removeMessageListener(TestMessages.TEXT, second);
            }
        };
        server.addMessageListener(TestMessages.TEXT, first);
        server.addMessageListener(TestMessages.TEXT, second);

        ann.send(TestMessages.TEXT, "add");
        ann.send(TestMessages.TEXT, "remove");
        ann.send(TestMessages.TEXT, "end");
        rig.run(SETTLE);

        assertEquals(List.of("first add",
                             "second add",
                             "first remove",
                             "second remove",
                             "late remove",
                             "first end",
                             "late end"),
                     order);
    }

    /**
     * The registration of a listener checks its type and its listener.
     */
    @Test
    void testListenerChecks()
    {
        final MessageType<String> other = new MessageType<>("test:other",
                                                            Delivery.RELIABLE,
                                                            TestMessages.TEXT.codec());
        final MessageListener<String> listener = (sender, text) -> serverLog.onText(sender, text);
        final MessageListener<String> none = null;
        server.addMessageListener(TestMessages.TEXT, listener);

        assertThrows(IllegalArgumentException.class, () -> server.addMessageListener(other, listener));
        assertThrows(IllegalArgumentException.class, () -> server.addMessageListener(null, listener));
        assertThrows(IllegalArgumentException.class, () -> server.addMessageListener(TestMessages.TEXT, none));
        assertThrows(IllegalArgumentException.class, () -> server.addMessageListener(TestMessages.TEXT, listener));
        assertThrows(IllegalArgumentException.class, () -> server.removeMessageListener(other, listener));
        assertThrows(IllegalArgumentException.class, () -> ann.addMessageListener(other, listener));
        assertThrows(IllegalArgumentException.class, () -> ann.removeMessageListener(TestMessages.TEXT, listener));
        assertThrows(IllegalArgumentException.class, () -> ann.removeMessageListener(TestMessages.TEXT, none));

        server.removeMessageListener(TestMessages.TEXT, listener);
        assertThrows(IllegalArgumentException.class, () -> server.removeMessageListener(TestMessages.TEXT, listener));
    }

    /**
     * Sending checks the type, the message, the player and the state of the session.
     */
    @Test
    void testSendChecks()
    {
        final MessageType<String> other = new MessageType<>("test:other",
                                                            Delivery.RELIABLE,
                                                            TestMessages.TEXT.codec());
        final int annId = ann.getPlayerId();

        assertThrows(IllegalArgumentException.class, () -> server.send(annId, other, "x"));
        assertThrows(IllegalArgumentException.class, () -> server.send(annId, TestMessages.TEXT, null));
        assertThrows(IllegalArgumentException.class, () -> server.send(99, TestMessages.TEXT, "x"));
        assertThrows(IllegalArgumentException.class, () -> server.sendToAll(other, "x"));
        assertThrows(IllegalArgumentException.class, () -> server.sendToAllExcept(annId, TestMessages.TEXT, null));
        assertThrows(IllegalArgumentException.class, () -> ann.send(other, "x"));
        assertThrows(IllegalArgumentException.class, () -> ann.send(TestMessages.POSITION, null));
        assertThrows(IllegalArgumentException.class, () -> ann.send(null, "x"));

        final NetworkClient idle = rig.client(rig.clientConfig("Eve").withMessageTypes(TestMessages.all()));
        assertThrows(IllegalStateException.class, () -> idle.send(TestMessages.TEXT, "x"));
        rig.close(ann);
        assertThrows(IllegalStateException.class, () -> ann.send(TestMessages.TEXT, "x"));
        server.close();
        assertThrows(IllegalStateException.class, () -> server.send(annId, TestMessages.TEXT, "x"));
        assertThrows(IllegalStateException.class, () -> server.sendToAll(TestMessages.TEXT, "x"));
        assertThrows(IllegalStateException.class, () -> server.sendToAllExcept(annId, TestMessages.TEXT, "x"));
        assertTrue(serverLog.getReceived().isEmpty());
    }

    /**
     * A reliable message of 65,536 bytes travels both ways; one more byte is refused at sending, nothing being queued.
     */
    @Test
    void testReliableLimit()
    {
        final byte[] largest = TestMessages.bytes(MAX_RELIABLE);
        final byte[] tooLarge = TestMessages.bytes(MAX_RELIABLE + 1);
        final int bobId = bob.getPlayerId();

        ann.send(TestMessages.BLOB, largest);
        server.send(bobId, TestMessages.BLOB, largest);
        assertThrows(IllegalArgumentException.class, () -> ann.send(TestMessages.BLOB, tooLarge));
        assertThrows(IllegalArgumentException.class, () -> server.send(bobId, TestMessages.BLOB, tooLarge));
        assertThrows(IllegalArgumentException.class, () -> server.sendToAll(TestMessages.BLOB, tooLarge));
        ann.send(TestMessages.TEXT, "next");
        server.send(bobId, TestMessages.TEXT, "next");
        rig.run(SETTLE * 4);

        assertEquals(List.of("1 bytes 65536", "1 text next"), serverLog.getReceived());
        assertEquals(List.of("0 bytes 65536", "0 text next"), bobLog.getReceived());
        assertTrue(annLog.getReceived().isEmpty());
        assertTrue(catLog.getReceived().isEmpty());
    }

    /**
     * An unreliable message fits one datagram of each target: 1,173 bytes at 1,200, 485 at 512; a message too large
     * for one target of a broadcast is sent to none.
     */
    @Test
    void testUnreliableLimit()
    {
        final TestMessages smallLog = new TestMessages();
        final NetworkClient small = join("Dan", UdpTransport.LOWEST_MAX_PAYLOAD, smallLog);
        final int annId = ann.getPlayerId();
        final int smallId = small.getPlayerId();
        final byte[] largest = TestMessages.bytes(MAX_UNRELIABLE);
        final byte[] tooLarge = TestMessages.bytes(MAX_UNRELIABLE + 1);
        final byte[] largestLowest = TestMessages.bytes(MAX_UNRELIABLE_LOWEST);
        final byte[] tooLargeLowest = TestMessages.bytes(MAX_UNRELIABLE_LOWEST + 1);

        assertThrows(IllegalArgumentException.class, () -> server.send(annId, TestMessages.PING, tooLarge));
        assertThrows(IllegalArgumentException.class, () -> server.send(smallId, TestMessages.PING, tooLargeLowest));
        assertThrows(IllegalArgumentException.class, () -> server.sendToAll(TestMessages.PING, tooLargeLowest));
        assertThrows(IllegalArgumentException.class, () -> ann.send(TestMessages.PING, tooLarge));
        assertThrows(IllegalArgumentException.class, () -> small.send(TestMessages.PING, tooLargeLowest));
        server.send(annId, TestMessages.PING, largest);
        server.sendToAllExcept(smallId, TestMessages.PING, tooLargeLowest);
        server.sendToAll(TestMessages.PING, largestLowest);
        ann.send(TestMessages.PING, largest);
        small.send(TestMessages.PING, largestLowest);
        rig.run(SETTLE);

        assertEquals(List.of("1 bytes 1173", "4 bytes 485"), serverLog.getReceived());
        assertEquals(List.of("0 bytes 1173", "0 bytes 486", "0 bytes 485"), annLog.getReceived());
        assertEquals(List.of("0 bytes 486", "0 bytes 485"), bobLog.getReceived());
        assertEquals(List.of("0 bytes 485"), smallLog.getReceived());
    }

    /**
     * The largest unreliable message of a player follows the datagram size of its connection; an unknown player and a
     * closed server are refused.
     */
    @Test
    void testMaxUnreliableSize()
    {
        final TestMessages smallLog = new TestMessages();
        final NetworkClient small = join("Dan", UdpTransport.LOWEST_MAX_PAYLOAD, smallLog);
        final int annId = ann.getPlayerId();
        final int smallId = small.getPlayerId();

        assertEquals(MAX_UNRELIABLE, server.getMaxFragmentedSize(annId, 1));
        assertEquals(MAX_UNRELIABLE_LOWEST, server.getMaxFragmentedSize(smallId, 1));
        assertThrows(IllegalArgumentException.class, () -> server.getMaxFragmentedSize(0, 1));
        server.close();
        assertThrows(IllegalStateException.class, () -> server.getMaxFragmentedSize(annId, 1));
    }

    /**
     * A client whose types differ from those of the server (another order, a type missing, another delivery, none) is
     * refused with {@link RejectReason#CONTENT_MISMATCH}.
     */
    @Test
    void testContentMismatch()
    {
        final MessageType<?>[] all = TestMessages.all();
        final MessageType<?>[] reordered =
        {
            all[1], all[0], all[2], all[3], all[4]
        };
        final MessageType<?>[] missing =
        {
            all[0], all[1], all[2], all[3]
        };
        final MessageType<?>[] delivery =
        {
            all[0], new MessageType<>("test:position", Delivery.RELIABLE, TestMessages.POSITION.codec()), all[2],
            all[3], all[4]
        };
        final MessageType<?>[][] cases =
        {
            reordered, missing, delivery, new MessageType<?>[0]
        };
        for (final MessageType<?>[] types : cases)
        {
            final EventLog log = new EventLog();
            final NetworkClient client = joinWatched(types, log);

            assertEquals(List.of("CONNECTING", "DISCONNECTED CONTENT_MISMATCH"), log.getEvents());
            rig.close(client);
        }
        assertEquals(3, server.getConnectionCount());
    }

    /**
     * A client that sends an invalid game message (unknown type, empty, refused by the codec, bytes left, a reliable
     * message over 65,536 bytes, an unknown stream) is ended with {@link DisconnectReason#PROTOCOL_ERROR}; the other
     * players stay.
     */
    @Test
    void testInvalidFromClient()
    {
        final NetWriter unknown = new NetWriter(1);
        unknown.writeVarInt(Protocol.SESSION_KINDS + 3);
        final NetWriter empty = new NetWriter(1);
        final NetWriter refused = new NetWriter(2);
        refused.writeVarInt(Protocol.SESSION_KINDS + 2);
        refused.writeSignedVarInt(-1);
        final NetWriter left = new NetWriter(3);
        left.writeVarInt(Protocol.SESSION_KINDS + 2);
        left.writeSignedVarInt(1);
        left.writeByte((byte) 0);
        final NetWriter over = new NetWriter(MAX_RELIABLE + 2);
        over.writeVarInt(Protocol.SESSION_KINDS + 1);
        over.writeBytes(TestMessages.bytes(MAX_RELIABLE + 1), 0, MAX_RELIABLE + 1);
        final NetWriter[] cases =
        {
            unknown, empty, refused, left, over
        };
        for (final NetWriter message : cases)
        {
            final EventLog log = new EventLog();
            final NetworkClient client = joinWatched(TestMessages.all(), log);
            ByteChannels.sendReliable(client, message);
            rig.run(SETTLE * 4);

            assertEquals(List.of("CONNECTING", "CONNECTED", "DISCONNECTED PROTOCOL_ERROR"), log.getEvents());
            rig.close(client);
        }
        final EventLog log = new EventLog();
        final NetworkClient client = joinWatched(TestMessages.all(), log);
        ByteChannels.sendUnreliable(client, 2, unknown);
        rig.run(SETTLE);

        assertEquals(List.of("CONNECTING", "CONNECTED", "DISCONNECTED PROTOCOL_ERROR"), log.getEvents());
        assertEquals(3, server.getConnectionCount());
        assertTrue(serverLog.getReceived().isEmpty());
    }

    /**
     * A server that sends an invalid game message is left with {@link DisconnectReason#PROTOCOL_ERROR}.
     */
    @Test
    void testInvalidFromServer()
    {
        final EventLog log = new EventLog();
        final NetworkClient client = joinWatched(TestMessages.all(), log);
        new TestMessages().listen(client);
        final NetWriter refused = new NetWriter(2);
        refused.writeVarInt(Protocol.SESSION_KINDS + 2);
        refused.writeSignedVarInt(-1);
        ByteChannels.sendReliable(server, client.getPlayerId(), refused);
        rig.run(SETTLE);

        assertEquals(List.of("CONNECTING", "CONNECTED", "DISCONNECTED PROTOCOL_ERROR"), log.getEvents());

        final EventLog other = new EventLog();
        final NetworkClient second = joinWatched(TestMessages.all(), other);
        ByteChannels.sendUnreliable(server, second.getPlayerId(), 2, refused);
        rig.run(SETTLE);

        assertEquals(List.of("CONNECTING", "CONNECTED", "DISCONNECTED PROTOCOL_ERROR"), other.getEvents());
        assertTrue(annLog.getReceived().isEmpty());
    }

    /**
     * A message of a type without listener is dropped without being read.
     */
    @Test
    void testWithoutListener()
    {
        final EventLog log = new EventLog();
        final NetworkClient client = joinWatched(TestMessages.all(), log);
        final NetWriter refused = new NetWriter(2);
        refused.writeVarInt(Protocol.SESSION_KINDS + 2);
        refused.writeSignedVarInt(-1);
        ByteChannels.sendReliable(server, client.getPlayerId(), refused);
        client.send(TestMessages.TEXT, "seen");
        rig.run(SETTLE);

        assertEquals(List.of("CONNECTING", "CONNECTED"), log.getEvents());
        assertEquals(List.of("4 text seen"), serverLog.getReceived());
    }

    /**
     * A listener that kicks the sender stops the delivery of its messages, the next listeners and messages included.
     */
    @Test
    void testKickInListener()
    {
        final List<String> order = new ArrayList<>();
        server.addMessageListener(TestMessages.TEXT, (sender, text) ->
        {
            order.add("kick " + text);
            server.kick(sender, "spam");
        });
        server.addMessageListener(TestMessages.TEXT, (sender, text) -> order.add("next " + text));
        ann.send(TestMessages.TEXT, "a");
        ann.send(TestMessages.TEXT, "b");
        bob.send(TestMessages.COUNT, Integer.valueOf(1));
        rig.run(SETTLE);

        assertEquals(List.of("kick a"), order);
        assertEquals(List.of("1 text a", "2 count 1"), serverLog.getReceived());
        assertEquals(2, server.getConnectionCount());
    }

    /**
     * A listener that closes its client stops the delivery.
     */
    @Test
    void testCloseInListener()
    {
        final List<String> order = new ArrayList<>();
        bob.addMessageListener(TestMessages.TEXT, (sender, text) ->
        {
            order.add("close " + text);
            rig.close(bob);
        });
        bob.addMessageListener(TestMessages.TEXT, (sender, text) -> order.add("next " + text));
        server.send(bob.getPlayerId(), TestMessages.TEXT, "a");
        server.send(bob.getPlayerId(), TestMessages.TEXT, "b");
        rig.run(SETTLE);

        assertEquals(List.of("close a"), order);
        assertEquals(List.of("0 text a"), bobLog.getReceived());
    }
}
