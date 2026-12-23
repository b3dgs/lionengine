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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Test the session messages on the wire: the routing between session and game messages, the session stream, every
 * message of the server read by a client, and the messages that break the protocol on both sides, ending the
 * connection with {@link DisconnectReason#PROTOCOL_ERROR} (REQ-NET-007, REQ-NET-008, ADR-0108).
 */
final class PlayerProtocolTest
{
    /** Session token of a raw server. */
    private static final long TOKEN = 1L;
    /** First port of the raw peers. */
    private static final int FIRST_PORT = UdpTransport.DEFAULT_PORT + 10;
    /** Steps that deliver everything over a loopback network. */
    private static final int SETTLE = 3;
    /** A game message: its first byte is not a session kind. */
    private static final byte[] GAME =
    {
        (byte) Protocol.SESSION_KINDS, 7
    };
    /** A session kind no one sends. */
    private static final int UNKNOWN_KIND = Protocol.SESSION_KINDS - 1;
    /** An invalid disconnect reason code. */
    private static final int BAD_REASON = 9;
    /** An invalid boolean byte. */
    private static final int BAD_BOOLEAN = 2;
    /** Round trip of the tests, in microseconds. */
    private static final int MICROS = 2500;

    /**
     * Writes a message.
     */
    @FunctionalInterface
    private interface Content
    {
        /**
         * Writes the content.
         *
         * @param writer The writer.
         */
        void write(NetWriter writer);
    }

    /**
     * Returns the bytes of a message.
     *
     * @param content The content.
     * @return The bytes.
     */
    private static byte[] message(Content content)
    {
        final NetWriter writer = new NetWriter(SessionMessages.MAX_SIZE);
        content.write(writer);
        return Arrays.copyOf(writer.getBuffer(), writer.getSize());
    }

    /**
     * Writes a joined message field by field.
     *
     * @param writer The writer.
     * @param id The id.
     * @param name The name.
     * @param micros The round trip, in microseconds.
     * @param pairs The keys and values of the properties, alternated.
     */
    private static void joined(NetWriter writer, int id, String name, int micros, String... pairs)
    {
        joined(writer, id, name, micros, pairs.length / 2, pairs);
    }

    /**
     * Writes a joined message field by field, with a property count.
     *
     * @param writer The writer.
     * @param id The id.
     * @param name The name.
     * @param micros The round trip, in microseconds.
     * @param count The property count written.
     * @param pairs The keys and values of the properties, alternated.
     */
    private static void joined(NetWriter writer, int id, String name, int micros, int count, String... pairs)
    {
        writer.clear();
        writer.writeByte((byte) SessionMessages.JOINED);
        writer.writeVarInt(id);
        writer.writeString(name, Protocol.MAX_TEXT);
        writer.writeBoolean(false);
        writer.writeVarInt(micros);
        writer.writeVarInt(count);
        for (final String pair : pairs)
        {
            writer.writeString(pair, Protocol.MAX_TEXT);
        }
    }

    /**
     * Returns a joined message of a valid player without property.
     *
     * @param id The id.
     * @param name The name.
     * @return The bytes.
     */
    private static byte[] joined(int id, String name)
    {
        return message(writer -> joined(writer, id, name, 0));
    }

    /**
     * Returns the keys and values of properties.
     *
     * @param count The number of properties.
     * @return The pairs.
     */
    private static String[] properties(int count)
    {
        final String[] pairs = new String[count * 2];
        for (int i = 0; i < count; i++)
        {
            pairs[i * 2] = "k" + i;
            pairs[i * 2 + 1] = "v";
        }
        return pairs;
    }

    /**
     * Sends a reliable message alone in a {@code DATA} packet.
     *
     * @param peer The raw peer.
     * @param target The receiver.
     * @param token The session token.
     * @param sequence The packet sequence.
     * @param id The message id.
     * @param message The message.
     */
    private static void sendReliable(RawPeer peer, NetAddress target, long token, int sequence, int id, byte[] message)
    {
        final NetWriter writer = peer.begin(PacketType.DATA, token, sequence);
        Entries.beginReliable(writer, id, 0, 1, message.length);
        writer.writeBytes(message, 0, message.length);
        peer.send(target);
    }

    /**
     * Sends an unreliable message alone in a {@code DATA} packet, its stream sequence and the packet sequence equal.
     *
     * @param peer The raw peer.
     * @param target The receiver.
     * @param token The session token.
     * @param sequence The sequences.
     * @param stream The stream.
     * @param message The message.
     */
    private static void sendUnreliable(RawPeer peer,
                                       NetAddress target,
                                       long token,
                                       int sequence,
                                       int stream,
                                       byte[] message)
    {
        final NetWriter writer = peer.begin(PacketType.DATA, token, sequence);
        Entries.beginUnreliable(writer, stream, sequence, 0, 1, message.length);
        writer.writeBytes(message, 0, message.length);
        peer.send(target);
    }

    /** Rig. */
    private SessionRig rig;
    /** Next port of a raw peer. */
    private int nextPort = FIRST_PORT;

    /**
     * Creates the rig.
     */
    @BeforeEach
    void before()
    {
        rig = new SessionRig();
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
     * Joins a raw client to the server.
     *
     * @param peer The raw peer.
     * @param name The player name.
     * @return The session token.
     */
    private long rawJoin(RawPeer peer, String name)
    {
        peer.prove(rig.getServer(), rig.getAddress(), rig.clientConfig(name), nextPort, UdpTransport.DEFAULT_MAX_PAYLOAD);
        rig.step();
        final long token = peer.pollAccept().getToken();
        peer.answer(rig.getAddress(), token);
        rig.step();
        peer.drain();
        return token;
    }

    /**
     * Joins a client to a raw server, which accepts it as player 1.
     *
     * @param server The raw server.
     * @param log The listener of every event of the client.
     * @return The client, connected.
     */
    private NetworkClient joinRaw(RawPeer server, PlayerLog log)
    {
        final NetworkClient client = rig.client(new ClientConfig(server.getAddress(),
                                                                 "Ann",
                                                                 SessionRig.GAME,
                                                                 SessionRig.VERSION));
        client.addConnectionListener(log);
        client.addPlayerListener(log);
        client.connect();
        final Connection accepted = new Connection();
        accepted.setNonce(server.pollRequest().getNonce());
        accepted.accept(1, TOKEN, 0);
        SessionPacket.writeAccept(server.begin(PacketType.CONNECT_ACCEPT, 0L, 0),
                                  accepted,
                                  rig.getServer().getConfig(),
                                  "Raw server");
        server.send(server.getSender());
        rig.step();
        return client;
    }

    /**
     * Opens a raw peer on a new port.
     *
     * @return The peer.
     */
    private RawPeer openPeer()
    {
        final RawPeer peer = new RawPeer(rig.open(nextPort));
        nextPort++;
        return peer;
    }

    /**
     * The server routes the messages of a client: session messages read, game messages (an empty one included) and
     * game streams to the game listener, the session stream dropped.
     */
    @Test
    void testServerRouting()
    {
        final MessageLog log = new MessageLog();
        ByteChannels.listen(rig.getServer(), log);
        try (RawPeer peer = openPeer())
        {
            final long token = rawJoin(peer, "Raw");
            sendReliable(peer, rig.getAddress(), token, 0, 0, GAME);
            sendReliable(peer, rig.getAddress(), token, 1, 1, new byte[0]);
            sendReliable(peer,
                         rig.getAddress(),
                         token,
                         2,
                         2,
                         message(w -> SessionMessages.writeNameRequest(w, "Rawer")));
            sendUnreliable(peer, rig.getAddress(), token, 3, Protocol.SESSION_STREAM, GAME);
            sendUnreliable(peer, rig.getAddress(), token, 4, 3, GAME);
            rig.step();

            assertEquals(2, log.of(MessageLog.RELIABLE).size());
            assertArrayEquals(GAME, log.of(MessageLog.RELIABLE).get(0));
            assertEquals(0, log.of(MessageLog.RELIABLE).get(1).length);
            assertEquals(0, log.of(Protocol.SESSION_STREAM).size());
            assertEquals(1, log.of(3).size());
            assertEquals("Rawer", rig.getServer().getPlayers().get(0).getName());
            assertEquals(1, rig.getServer().getConnectionCount());
        }
    }

    /**
     * A client that sends a malformed session message, an unknown kind or a kind of the server is ended with
     * {@link DisconnectReason#PROTOCOL_ERROR}, sent to it and reported left to the others.
     */
    @Test
    void testServerProtocolErrors()
    {
        final List<byte[]> invalid = List.of(message(w -> w.writeByte((byte) UNKNOWN_KIND)),
                                             message(w -> SessionMessages.writeServerRenamed(w, "Name")),
                                             message(w ->
                                             {
                                                 SessionMessages.writeNameRequest(w, "Bob");
                                                 w.writeByte((byte) 0);
                                             }),
                                             message(w ->
                                             {
                                                 w.writeByte((byte) SessionMessages.NAME_REQUEST);
                                                 w.writeVarInt(SETTLE);
                                             }),
                                             message(w -> SessionMessages.writePropertyRequest(w, "Bad", "v")),
                                             message(w ->
                                             {
                                                 w.writeByte((byte) SessionMessages.PROPERTY_REQUEST);
                                                 w.writeString("team", PlayerInfo.MAX_KEY_LENGTH);
                                                 w.writeByte((byte) BAD_BOOLEAN);
                                             }));
        final PlayerLog ann = new PlayerLog();
        final NetworkClient client = rig.client(rig.clientConfig("Ann"));
        client.addPlayerListener(ann);
        client.connect();
        rig.run(SETTLE);
        for (int i = 0; i < invalid.size(); i++)
        {
            try (RawPeer peer = openPeer())
            {
                final long token = rawJoin(peer, "Raw" + i);
                final int id = rig.getServer().getPlayers().get(1).getId();
                sendReliable(peer, rig.getAddress(), token, 0, 0, invalid.get(i));
                rig.run(SETTLE);

                assertEquals(DisconnectReason.PROTOCOL_ERROR, peer.pollDisconnect().getDisconnectReason());
                assertEquals("left " + id + " PROTOCOL_ERROR", ann.last());
                assertEquals(1, rig.getServer().getConnectionCount());
            }
        }
    }

    /**
     * A client reads every message of the server: the list, its changes, the server name, the refusals, the round
     * trips (unknown players ignored, a cut message applied up to its cut), and routes the game messages.
     */
    @Test
    void testClientReading()
    {
        final PlayerLog log = new PlayerLog();
        final MessageLog game = new MessageLog();
        try (RawPeer server = openPeer())
        {
            final NetworkClient client = joinRaw(server, log);
            ByteChannels.listen(client, game);
            final NetAddress address = server.getSender();
            final PlayerInfo bob = new PlayerInfo(2, "Bob", true);
            bob.setRoundTrip(Protocol.fromMicros(MICROS));
            final List<byte[]> messages = List.of(message(w -> joined(w, 1, "Ann", 0, "team", "red")),
                                                  message(w -> SessionMessages.writeJoined(w, bob)),
                                                  message(w -> SessionMessages.writeProperty(w, 2, "ready", "yes")),
                                                  message(w -> SessionMessages.writeProperty(w, 1, "team", null)),
                                                  message(w ->
                                                  {
                                                      bob.setName("Robert");
                                                      SessionMessages.writeRenamed(w, bob);
                                                  }),
                                                  message(w -> SessionMessages.writeServerRenamed(w, "Renamed")),
                                                  message(w -> SessionMessages.writeNameRefused(w,
                                                                                               "Bob",
                                                                                               RejectReason.NAME_TAKEN)),
                                                  message(w -> SessionMessages.writePropertyRefused(w,
                                                                                                   "team",
                                                                                                   "red",
                                                                                                   "No")),
                                                  message(w -> SessionMessages.writePropertyRefused(w,
                                                                                                   "team",
                                                                                                   null,
                                                                                                   "")),
                                                  GAME);
            for (int i = 0; i < messages.size(); i++)
            {
                sendReliable(server, address, TOKEN, i, i, messages.get(i));
            }
            rig.step();

            assertEquals(List.of("CONNECTING",
                                 "CONNECTED",
                                 "joined 1 Ann",
                                 "joined 2 Bob host",
                                 "property 2 ready null yes",
                                 "property 1 team red null",
                                 "renamed 2 Bob Robert",
                                 "name refused Bob NAME_TAKEN",
                                 "property refused team red [No]",
                                 "property refused team null []"),
                         log.getEvents());
            assertEquals("1 Ann {} 2 Robert host {ready=yes;} ", PlayerLog.describe(client.getPlayers()));
            assertEquals("1=0.0 2=0.0025 ", PlayerLog.describeRoundTrips(client.getPlayers()));
            assertEquals("Renamed", client.getServerName());
            assertEquals(1, game.size());

            int sequence = messages.size();
            sendUnreliable(server, address, TOKEN, sequence, Protocol.SESSION_STREAM, message(w ->
            {
                w.writeVarInt(SETTLE);
                w.writeVarInt(1);
                w.writeVarInt(MICROS * 2);
                w.writeVarInt(BAD_REASON);
                w.writeVarInt(1);
                w.writeVarInt(2);
                w.writeVarInt(-1);
            }));
            sequence++;
            sendUnreliable(server, address, TOKEN, sequence, 4, GAME);
            rig.step();

            assertEquals("1=0.005 2=0.0025 ", PlayerLog.describeRoundTrips(client.getPlayers()));
            assertEquals(2, game.size());

            sequence++;
            sendUnreliable(server, address, TOKEN, sequence, Protocol.SESSION_STREAM, message(w ->
            {
                w.writeVarInt(2);
                w.writeVarInt(2);
                w.writeVarInt(MICROS);
            }));
            sequence++;
            sendReliable(server,
                         address,
                         TOKEN,
                         sequence,
                         messages.size(),
                         message(w -> SessionMessages.writeLeft(w, 2, DisconnectReason.KICKED, "AFK")));
            rig.step();

            assertEquals("left 2 KICKED AFK", log.last());
            assertEquals("1 Ann {} ", PlayerLog.describe(client.getPlayers()));
            assertEquals(ConnectionState.CONNECTED, client.getState());
            assertEquals(messages.size() + SETTLE, sequence);
        }
    }

    /**
     * A client that receives a session message breaking the protocol, or one that does not match its list, leaves
     * with {@link DisconnectReason#PROTOCOL_ERROR}.
     */
    @Test
    void testClientProtocolErrors()
    {
        final byte[] ann = joined(1, "Ann");
        final List<List<byte[]>> cases = new ArrayList<>();
        cases.add(List.of(message(w -> w.writeByte((byte) UNKNOWN_KIND))));
        cases.add(List.of(message(w -> SessionMessages.writeNameRequest(w, "x"))));
        cases.add(List.of(joined(0, "Zero")));
        cases.add(List.of(ann, joined(1, "Bob")));
        cases.add(List.of(joined(1, " Ann")));
        cases.add(List.of(message(w -> joined(w, 1, "Ann", 0, "a", "1", "a", "2"))));
        cases.add(List.of(message(w -> joined(w, 1, "Ann", 0, "Bad", "1"))));
        cases.add(List.of(message(w -> joined(w,
                                              1,
                                              "Ann",
                                              0,
                                              PlayerInfo.MAX_PROPERTIES + 1,
                                              properties(PlayerInfo.MAX_PROPERTIES + 1)))));
        cases.add(List.of(message(w -> joined(w, 1, "Ann", -1))));
        cases.add(List.of(message(w ->
        {
            joined(w, 1, "Ann", 0);
            w.writeByte((byte) 0);
        })));
        cases.add(List.of(message(w -> SessionMessages.writeLeft(w, BAD_REASON, DisconnectReason.QUIT, ""))));
        cases.add(List.of(ann, message(w ->
        {
            w.writeByte((byte) SessionMessages.LEFT);
            w.writeVarInt(1);
            w.writeByte((byte) BAD_REASON);
            w.writeString("", Protocol.MAX_TEXT);
        })));
        cases.add(List.of(message(w -> SessionMessages.writeRenamed(w, new PlayerInfo(1, "Bob", false)))));
        cases.add(List.of(ann, message(w -> SessionMessages.writeRenamed(w, new PlayerInfo(1, "", false)))));
        cases.add(List.of(message(w -> SessionMessages.writeProperty(w, 1, "team", "v"))));
        cases.add(List.of(ann, message(w -> SessionMessages.writeProperty(w, 1, "Bad", "v"))));
        cases.add(List.of(message(w -> joined(w, 1, "Ann", 0, properties(PlayerInfo.MAX_PROPERTIES))),
                          message(w -> SessionMessages.writeProperty(w, 1, "other", "v"))));
        cases.add(List.of(ann, message(w -> SessionMessages.writeProperty(w, 1, "team", null))));
        cases.add(List.of(message(w -> SessionMessages.writeServerRenamed(w, ""))));
        cases.add(List.of(message(w -> SessionMessages.writeNameRefused(w, "x", RejectReason.AUTH_FAILED))));
        cases.add(List.of(message(w -> SessionMessages.writePropertyRefused(w, "Bad", null, ""))));
        for (final List<byte[]> messages : cases)
        {
            final PlayerLog log = new PlayerLog();
            try (RawPeer server = openPeer())
            {
                final NetworkClient client = joinRaw(server, log);
                final NetAddress address = server.getSender();
                for (int i = 0; i < messages.size(); i++)
                {
                    sendReliable(server, address, TOKEN, i, i, messages.get(i));
                }
                rig.step();

                assertEquals("DISCONNECTED PROTOCOL_ERROR", log.last(), () -> "Case " + cases.indexOf(messages));
                assertEquals(0, client.getPlayers().size());
            }
        }
    }
}
