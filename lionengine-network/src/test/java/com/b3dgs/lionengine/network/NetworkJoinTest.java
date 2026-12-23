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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.Clock;

/**
 * Test the join of {@link NetworkServer} and {@link NetworkClient} over a loopback network on a controllable time:
 * acceptance, each refusal and the order of the checks, repeated answers, one connection per address, padding,
 * another protocol version, resending and the timeout of an attempt (REQ-NET-005, REQ-NET-014, ADR-0039 section 4,
 * ADR-0103).
 */
final class NetworkJoinTest
{
    /** Another protocol version. */
    private static final int OTHER_VERSION = PacketCodec.PROTOCOL_VERSION + 1;
    /** Nonce of the raw requests. */
    private static final long NONCE = 0x0123_4567_89AB_CDEFL;
    /** Another nonce. */
    private static final long OTHER_NONCE = 0x7654_3210_FEDC_BA98L;
    /** Steps of one second at 60 Hz. */
    private static final int SECOND = 60;
    /** A tenth of a second, in nanoseconds. */
    private static final long TENTH = 100_000_000L;

    /** Rig of the test. */
    private final SessionRig rig = new SessionRig(SessionRig.serverConfig().withMaxPlayers(2));

    /**
     * Closes the rig.
     */
    @AfterEach
    void cleanUp()
    {
        rig.close();
    }

    /**
     * A client joins in two steps, the challenge then the acceptance: connecting then connected, with the values of the acceptance.
     */
    @Test
    void testJoin()
    {
        rig.getServer().setTick(42);
        final EventLog log = new EventLog();
        final NetworkClient client = rig.join("Ann", log);

        assertEquals(List.of("CONNECTING", "CONNECTED"), log.getEvents());
        assertEquals(ConnectionState.CONNECTED, client.getState());
        assertEquals(1, client.getPlayerId());
        assertEquals(42, client.getAcceptTick());
        assertEquals(ServerConfig.DEFAULT_STEP_RATE, client.getStepRate());
        assertEquals(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, client.getSnapshotInterval());
        assertEquals(SessionRig.SERVER_NAME, client.getServerName());
        assertEquals(2, client.getStats().getConnectionAttempts());
        assertEquals(1, rig.getServer().getConnectionCount());
        assertEquals(1, rig.getServer().getStats(1).getConnectionAttempts());
        assertNull(rig.getServer().getStats(2));
        assertNull(rig.getServer().getStats(0));
    }

    /**
     * Player ids start at 1 and are never reused in a session.
     */
    @Test
    void testPlayerIds()
    {
        final NetworkClient ann = rig.join("Ann", new EventLog());
        final NetworkClient bob = rig.join("Bob", new EventLog());
        rig.close(ann);
        rig.step();
        final NetworkClient cid = rig.join("Cid", new EventLog());

        assertEquals(1, ann.getPlayerId());
        assertEquals(2, bob.getPlayerId());
        assertEquals(3, cid.getPlayerId());
        assertEquals(2, rig.getServer().getConnectionCount());
        assertNull(rig.getServer().getStats(1));
        assertNotNull(rig.getServer().getStats(3));
    }

    /**
     * Each check refuses alone with its reason, the client disconnected and the server unchanged.
     *
     * @param reason The reason.
     */
    @ParameterizedTest
    @EnumSource(value = RejectReason.class,
                names = {"PROTOCOL_MISMATCH", "RATE_LIMITED"},
                mode = EnumSource.Mode.EXCLUDE)
    void testRefusal(RejectReason reason)
    {
        final List<String> authenticated = new ArrayList<>();
        final ClientConfig config = prepare(reason, reason, authenticated);
        final EventLog log = new EventLog();
        final NetworkClient client = rig.client(config);
        client.addConnectionListener(log);
        client.connect();
        rig.run(SessionRig.JOIN_STEPS);

        final String text = reason == RejectReason.AUTH_FAILED ? " Wrong password" : "";

        assertEquals(List.of("CONNECTING", "DISCONNECTED " + reason + text), log.getEvents());
        assertEquals(ConnectionState.DISCONNECTED, client.getState());
        assertEquals(0, client.getPlayerId());
        final int connected;
        if (reason == RejectReason.SERVER_FULL)
        {
            connected = 2;
        }
        else if (reason == RejectReason.NAME_TAKEN)
        {
            connected = 1;
        }
        else
        {
            connected = 0;
        }
        assertEquals(connected, rig.getServer().getConnectionCount());
    }

    /**
     * With every check from one reason on failing, the reason is the first of them: the checks run in order, and the
     * authenticator is called only when every other check passed.
     *
     * @param reason The first failing reason.
     */
    @ParameterizedTest
    @EnumSource(value = RejectReason.class,
                names = {"PROTOCOL_MISMATCH", "RATE_LIMITED"},
                mode = EnumSource.Mode.EXCLUDE)
    void testOrder(RejectReason reason)
    {
        final List<String> authenticated = new ArrayList<>();
        final ClientConfig config = prepare(reason, RejectReason.AUTH_FAILED, authenticated);
        final EventLog log = new EventLog();
        final NetworkClient client = rig.client(config);
        client.addConnectionListener(log);
        client.connect();
        rig.run(SessionRig.JOIN_STEPS);

        assertTrue(log.last().startsWith("DISCONNECTED " + reason), log.last());
        assertEquals(reason == RejectReason.AUTH_FAILED ? 1 : 0, authenticated.size());
    }

    /**
     * Several valid names of other cases are not taken; names are trimmed and compared ignoring case.
     *
     * @param name The name of the second player, the first being "Ann".
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "ann", "  ANN  ", "Ann"
    })
    void testNameTakenIgnoringCase(String name)
    {
        rig.join("Ann", new EventLog());
        final EventLog log = new EventLog();
        rig.join(name, log);

        assertEquals("DISCONNECTED NAME_TAKEN", log.last());
    }

    /**
     * A name is trimmed: 24 characters around spaces are valid, and the server keeps the trimmed name.
     */
    @Test
    void testNameTrimmed()
    {
        final EventLog log = new EventLog();
        rig.join("  " + "n".repeat(ServerConfig.MAX_NAME_LENGTH) + "  ", log);
        final EventLog other = new EventLog();
        rig.join("N".repeat(ServerConfig.MAX_NAME_LENGTH), other);

        assertEquals("CONNECTED", log.last());
        assertEquals("DISCONNECTED NAME_TAKEN", other.last());
    }

    /**
     * The authenticator receives the address of the client, the trimmed name and the authentication data.
     */
    @Test
    void testAuthenticatorArguments()
    {
        final List<String> calls = new ArrayList<>();
        rig.getServer().setAuthenticator((sender, name, data) ->
        {
            final byte[] bytes = new byte[data.getSize()];
            for (int i = 0; i < bytes.length; i++)
            {
                bytes[i] = data.readByte();
            }
            calls.add(sender.getPort() + " " + name + " " + Arrays.toString(bytes));
            return null;
        });
        final NetworkClient client = rig.client(rig.clientConfig(" Ann ").withAuthData(new byte[]
        {
            1, 2, 3
        }));
        client.connect();
        rig.run(SessionRig.JOIN_STEPS);

        assertEquals(ConnectionState.CONNECTED, client.getState());
        assertEquals(List.of(LoopbackNetwork.FIRST_EPHEMERAL + " Ann [1, 2, 3]"), calls);
    }

    /**
     * A refusal text longer than 128 characters is a fault of the authenticator.
     */
    @Test
    void testRefusalTextTooLong()
    {
        rig.getServer().setAuthenticator((sender, name, data) -> "x".repeat(Protocol.MAX_TEXT + 1));
        rig.client(rig.clientConfig("Ann")).connect();
        final NetworkServer server = rig.getServer();
        rig.step();
        rig.getTime().advance(SessionRig.STEP);

        assertThrows(IllegalStateException.class, server::update);
    }

    /**
     * A refusal text of 128 characters reaches the client.
     */
    @Test
    void testRefusalTextLongest()
    {
        final String text = "y".repeat(Protocol.MAX_TEXT);
        rig.getServer().setAuthenticator((sender, name, data) -> text);
        final EventLog log = new EventLog();
        rig.join("Ann", log);

        assertEquals("DISCONNECTED AUTH_FAILED " + text, log.last());
    }

    /**
     * A repeated request gets the same acceptance, byte for byte, and counts as an attempt.
     */
    @Test
    void testRepeatedAcceptance()
    {
        try (RawPeer peer = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT)))
        {
            final ClientConfig config = rig.clientConfig("Ann");
            peer.prove(rig.getServer(), rig.getAddress(), config, NONCE, UdpTransport.DEFAULT_MAX_PAYLOAD);
            rig.step();
            final SessionPacket accept = peer.pollAccept();
            final byte[] first = Arrays.copyOf(peer.getBuffers().getReader().getBuffer(),
                                               peer.getBuffers().getReader().getSize());
            final long token = accept.getToken();

            assertEquals(NONCE, accept.getNonce());
            assertEquals(1, accept.getPlayerId());
            assertNotEquals(0L, token);
            // Nothing follows the acceptance before its answer, and its player is not there (ADR-0466)
            assertEquals(0, peer.drain());
            assertEquals(0, rig.getServer().getConnectionCount());

            rig.getServer().setTick(9);
            peer.request(rig.getAddress(), config, NONCE, UdpTransport.DEFAULT_MAX_PAYLOAD);
            rig.step();
            peer.pollAccept();
            final byte[] second = Arrays.copyOf(peer.getBuffers().getReader().getBuffer(),
                                                peer.getBuffers().getReader().getSize());

            assertArrayEquals(first, second);

            peer.answer(rig.getAddress(), token);
            rig.step();

            // The player list follows the answer in a DATA packet (ADR-0108)
            assertEquals(1, peer.drain());
            assertEquals(1, rig.getServer().getConnectionCount());
            assertEquals(2, rig.getServer().getStats(1).getConnectionAttempts());
        }
    }

    /**
     * A repeated refused request gets the same refusal while it is kept, even if the server changed; once the timeout
     * passed, it is checked again; a new nonce is checked again at once.
     */
    @Test
    void testRepeatedRefusal()
    {
        try (RawPeer peer = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT)))
        {
            final ClientConfig config = rig.clientConfig("Ann");
            rig.getServer().setJoinable(false);
            peer.prove(rig.getServer(), rig.getAddress(), config, NONCE, UdpTransport.DEFAULT_MAX_PAYLOAD);
            rig.step();

            assertEquals(RejectReason.NOT_JOINABLE, peer.pollReject().getRejectReason());

            rig.getServer().setJoinable(true);
            peer.request(rig.getAddress(), config, NONCE, UdpTransport.DEFAULT_MAX_PAYLOAD);
            rig.step();

            assertEquals(RejectReason.NOT_JOINABLE, peer.pollReject().getRejectReason());

            rig.getTime().advanceSeconds(ServerConfig.DEFAULT_TIMEOUT);
            rig.step();
            peer.prove(rig.getServer(), rig.getAddress(), config, NONCE, UdpTransport.DEFAULT_MAX_PAYLOAD);
            rig.step();

            assertEquals(1, peer.pollAccept().getPlayerId());
        }
    }

    /**
     * A refused request with another nonce is a new attempt, checked again.
     */
    @Test
    void testRefusalNewNonce()
    {
        try (RawPeer peer = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT)))
        {
            final ClientConfig config = rig.clientConfig("Ann");
            rig.getServer().setJoinable(false);
            peer.prove(rig.getServer(), rig.getAddress(), config, NONCE, UdpTransport.DEFAULT_MAX_PAYLOAD);
            rig.step();
            peer.pollReject();
            rig.getServer().setJoinable(true);
            peer.prove(rig.getServer(), rig.getAddress(), config, OTHER_NONCE, UdpTransport.DEFAULT_MAX_PAYLOAD);
            rig.step();

            assertEquals(OTHER_NONCE, peer.pollAccept().getNonce());
            assertTrue(rig.getServer().isJoinable());
        }
    }

    /**
     * One connection per address: a request with another nonce from a connected address is dropped and counted.
     */
    @Test
    void testOneConnectionPerAddress()
    {
        try (RawPeer peer = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT)))
        {
            peer.prove(rig.getServer(), rig.getAddress(), rig.clientConfig("Ann"), NONCE, UdpTransport.DEFAULT_MAX_PAYLOAD);
            rig.step();
            peer.answer(rig.getAddress(), peer.pollAccept().getToken());
            rig.step();
            peer.drain();
            peer.request(rig.getAddress(), rig.clientConfig("Bob"), OTHER_NONCE, UdpTransport.DEFAULT_MAX_PAYLOAD);
            rig.step();

            assertEquals(0, peer.drain());
            assertEquals(1, rig.getServer().getConnectionCount());
            assertEquals(1, rig.getServer().getStats(1).getDrops(DropCause.TOKEN));
        }
    }

    /**
     * A request is answered from 512 bytes; a shorter one is dropped as malformed, so that no answer is larger than
     * its request.
     */
    @Test
    void testPadding()
    {
        try (RawPeer peer = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT)))
        {
            final ClientConfig config = rig.clientConfig("Ann");
            peer.request(rig.getAddress(), config, NONCE, Protocol.MIN_REQUEST - 1);
            rig.step();

            assertEquals(0, peer.drain());
            assertEquals(1, rig.getServer().getDrops(DropCause.MALFORMED));

            peer.prove(rig.getServer(), rig.getAddress(), config, NONCE, Protocol.MIN_REQUEST);
            rig.step();

            assertEquals(NONCE, peer.pollAccept().getNonce());
            assertTrue(peer.getBuffers().getReader().getSize() < Protocol.MIN_REQUEST);
        }
    }

    /**
     * The longest refusal fits the smallest request: no amplification.
     */
    @Test
    void testRefusalSize()
    {
        final String text = "€".repeat(Protocol.MAX_TEXT);
        rig.getServer().setAuthenticator((sender, name, data) -> text);
        try (RawPeer peer = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT)))
        {
            peer.prove(rig.getServer(), rig.getAddress(), rig.clientConfig("Ann"), NONCE, Protocol.MIN_REQUEST);
            rig.step();

            assertEquals(text, peer.pollReject().getText());
            assertTrue(peer.getBuffers().getReader().getSize() <= Protocol.MIN_REQUEST);
        }
    }

    /**
     * A client pads its request to the maximum payload of its transport.
     *
     * @param maxPayload The maximum payload.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        UdpTransport.LOWEST_MAX_PAYLOAD, UdpTransport.DEFAULT_MAX_PAYLOAD, UdpTransport.HIGHEST_MAX_PAYLOAD
    })
    void testRequestPadded(int maxPayload)
    {
        final LoopbackNetwork network = new LoopbackNetwork();
        try (RawPeer server = new RawPeer(network.open(UdpTransport.DEFAULT_PORT, UdpTransport.HIGHEST_MAX_PAYLOAD));
             NetworkClient client = new NetworkClient(new ClientConfig(server.getAddress(),
                                                                       "Ann",
                                                                       SessionRig.GAME,
                                                                       SessionRig.VERSION),
                                                      network.open(UdpTransport.EPHEMERAL_PORT, maxPayload),
                                                      rig.getTime(),
                                                      SessionRig.seeded(2L)))
        {
            client.connect();
            final JoinRequest request = server.pollRequest();

            assertEquals(maxPayload, server.getBuffers().getReader().getSize());
            assertEquals(PacketCodec.PROTOCOL_VERSION, request.getVersion());
            assertEquals(SessionRig.GAME, request.getGameId());
            assertEquals(SessionRig.VERSION, request.getGameVersion());
            assertEquals(ContentHash.of(MessageTypes.NONE, 0), request.getContentHash());
            assertEquals("Ann", request.getPlayerName());
            assertEquals(0, request.getAuthData().getSize());
        }
    }

    /**
     * A request that does not fit the maximum payload of the transport is refused at the creation of the client.
     */
    @Test
    void testRequestTooLarge()
    {
        final ClientConfig config = rig.clientConfig("Ann").withAuthData(new byte[ClientConfig.MAX_AUTH_DATA]);
        final LoopbackNetwork network = new LoopbackNetwork();
        try (Transport transport = network.open(UdpTransport.EPHEMERAL_PORT, UdpTransport.LOWEST_MAX_PAYLOAD))
        {
            final Clock time = rig.getTime();

            assertThrows(IllegalArgumentException.class, () -> new NetworkClient(config, transport, time));
        }
    }

    /**
     * A request of another protocol version is refused with {@link RejectReason#PROTOCOL_MISMATCH}, sealed with that
     * version and echoing its nonce; with a wrong checksum or too short, it is dropped.
     */
    @Test
    void testProtocolMismatch()
    {
        final PacketCodec foreign = new PacketCodec(PacketCodec.PROTOCOL_ID, OTHER_VERSION);
        try (Transport transport = rig.open(UdpTransport.EPHEMERAL_PORT))
        {
            final NetWriter writer = foreignRequest(foreign, Protocol.MIN_REQUEST);
            transport.send(writer, rig.getAddress());
            rig.step();

            final NetReader reader = new NetReader(UdpTransport.HIGHEST_MAX_PAYLOAD);
            final PacketHeader header = new PacketHeader();

            assertNotNull(transport.poll(reader));
            assertEquals(DropCause.CHECKSUM, new PacketCodec().open(reader, header));
            reader.load(reader.getBuffer(), 0, reader.getSize());
            assertNull(foreign.open(reader, header));
            assertEquals(PacketType.CONNECT_REJECT, header.getType());
            assertEquals(NONCE, reader.readLong());
            assertEquals(RejectReason.PROTOCOL_MISMATCH.getCode(), reader.readByte());
            assertEquals("", reader.readString(Protocol.MAX_TEXT));
            assertEquals(0, rig.getServer().getDrops(DropCause.CHECKSUM));

            transport.send(foreignRequest(foreign, Protocol.MIN_REQUEST - 1), rig.getAddress());
            final NetWriter corrupted = foreignRequest(foreign, Protocol.MIN_REQUEST);
            corrupted.getBuffer()[Protocol.MIN_REQUEST - 1] = 1;
            transport.send(corrupted, rig.getAddress());
            rig.step();

            assertNull(transport.poll(reader));
            assertEquals(2, rig.getServer().getDrops(DropCause.CHECKSUM));
        }
    }

    /**
     * A client refused with {@link RejectReason#PROTOCOL_MISMATCH} by a server of another version reports it.
     */
    @Test
    void testProtocolMismatchClient()
    {
        try (RawPeer server = new RawPeer(rig.open(UdpTransport.DEFAULT_PORT + 1)))
        {
            final EventLog log = new EventLog();
            final NetworkClient client = rig.client(new ClientConfig(server.getAddress(),
                                                                     "Ann",
                                                                     SessionRig.GAME,
                                                                     SessionRig.VERSION));
            client.addConnectionListener(log);
            client.connect();
            final long nonce = server.pollRequest().getNonce();
            SessionPacket.writeReject(server.begin(PacketType.CONNECT_REJECT, 0L, 0),
                                      nonce,
                                      RejectReason.PROTOCOL_MISMATCH,
                                      "");
            server.send(server.getSender());
            rig.step();

            assertEquals("DISCONNECTED PROTOCOL_MISMATCH", log.last());
        }
    }

    /**
     * A request with a token, another version in its prefix, or malformed authentication data is dropped.
     */
    @Test
    void testMalformedRequests()
    {
        try (RawPeer peer = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT)))
        {
            final ClientConfig config = rig.clientConfig("Ann");
            JoinRequest.write(peer.begin(PacketType.CONNECT_REQUEST, 1L, 0), config, NONCE, 0L, Protocol.MIN_REQUEST);
            peer.send(rig.getAddress());

            final NetWriter wrongVersion = peer.begin(PacketType.CONNECT_REQUEST, 0L, 0);
            JoinRequest.write(wrongVersion, config, NONCE, 0L, Protocol.MIN_REQUEST);
            wrongVersion.setInt(Protocol.VERSION_OFFSET, OTHER_VERSION);
            peer.send(rig.getAddress());

            final NetWriter auth = peer.begin(PacketType.CONNECT_REQUEST, 0L, 0);
            auth.writeInt(PacketCodec.PROTOCOL_VERSION);
            auth.writeLong(NONCE);
            auth.writeLong(0L);
            auth.writeString(SessionRig.GAME, SessionRig.GAME.length());
            auth.writeInt(SessionRig.VERSION);
            auth.writeInt(ContentHash.of(MessageTypes.NONE, 0));
            auth.writeString("Ann", 3);
            auth.writeVarInt(ClientConfig.MAX_AUTH_DATA + 1);
            pad(auth, UdpTransport.DEFAULT_MAX_PAYLOAD);
            peer.send(rig.getAddress());

            peer.send(rig.getAddress(), PacketType.INFO_RESPONSE, 0L, 0);
            rig.step();

            assertEquals(0, peer.drain());
            assertEquals(1, rig.getServer().getDrops(DropCause.TOKEN));
            assertEquals(2, rig.getServer().getDrops(DropCause.MALFORMED));
            assertEquals(1, rig.getServer().getDrops(DropCause.UNEXPECTED));
            assertEquals(0, rig.getServer().getConnectionCount());
        }
    }

    /**
     * Without answer, the request is resent every 0.5 s and the attempt ends with {@link DisconnectReason#TIMEOUT}
     * after 10 s.
     */
    @Test
    void testResendAndTimeout()
    {
        try (RawPeer server = new RawPeer(rig.open(UdpTransport.DEFAULT_PORT + 1)))
        {
            final EventLog log = new EventLog();
            final NetworkClient client = rig.client(new ClientConfig(server.getAddress(),
                                                                     "Ann",
                                                                     SessionRig.GAME,
                                                                     SessionRig.VERSION));
            client.addConnectionListener(log);
            client.connect();
            final List<Long> times = new ArrayList<>();
            for (int tenth = 1; tenth <= 100; tenth++)
            {
                if (server.drain() > 0)
                {
                    times.add(Long.valueOf(rig.getTime().nanoTime()));
                }
                rig.getTime().advance(TENTH);
                client.update();
                if (tenth == 99)
                {
                    assertEquals(ConnectionState.CONNECTING, client.getState());
                }
            }

            assertEquals(20, times.size());
            for (int i = 0; i < times.size(); i++)
            {
                assertEquals(i * 5 * TENTH, times.get(i).longValue());
            }
            assertEquals(20, client.getStats().getConnectionAttempts());
            assertEquals(List.of("CONNECTING", "DISCONNECTED TIMEOUT"), log.getEvents());
            assertEquals(ConnectionState.DISCONNECTED, client.getState());
        }
    }

    /**
     * The timeout of an attempt follows the configuration.
     */
    @Test
    void testAttemptTimeoutConfigured()
    {
        try (RawPeer server = new RawPeer(rig.open(UdpTransport.DEFAULT_PORT + 1)))
        {
            final EventLog log = new EventLog();
            final NetworkClient client = rig.client(new ClientConfig(server.getAddress(),
                                                                     "Ann",
                                                                     SessionRig.GAME,
                                                                     SessionRig.VERSION).withTimeout(1.0));
            client.addConnectionListener(log);
            client.connect();
            rig.run(SECOND - 1);

            assertEquals(ConnectionState.CONNECTING, client.getState());

            rig.step();

            assertEquals("DISCONNECTED TIMEOUT", log.last());
            assertEquals(2, client.getStats().getConnectionAttempts());
        }
    }

    /**
     * Answers with another nonce, a token, or a malformed content are dropped; the attempt goes on until the right
     * answer.
     */
    @Test
    void testWrongAnswers()
    {
        try (RawPeer server = new RawPeer(rig.open(UdpTransport.DEFAULT_PORT + 1)))
        {
            final NetworkClient client = rig.client(new ClientConfig(server.getAddress(),
                                                                     "Ann",
                                                                     SessionRig.GAME,
                                                                     SessionRig.VERSION));
            client.connect();
            final long nonce = server.pollRequest().getNonce();
            final NetAddress address = server.getSender();
            final ServerConfig serverConfig = rig.getServer().getConfig();
            final Connection accepted = new Connection();
            accepted.setNonce(nonce + 1L);
            accepted.accept(1, 5L, 0);
            SessionPacket.writeAccept(server.begin(PacketType.CONNECT_ACCEPT, 0L, 0), accepted, serverConfig, serverConfig.getServerName());
            server.send(address);
            SessionPacket.writeReject(server.begin(PacketType.CONNECT_REJECT, 0L, 0),
                                      nonce + 1L,
                                      RejectReason.SERVER_FULL,
                                      "");
            server.send(address);
            accepted.setNonce(nonce);
            SessionPacket.writeAccept(server.begin(PacketType.CONNECT_ACCEPT, 9L, 0), accepted, serverConfig, serverConfig.getServerName());
            server.send(address);
            accepted.accept(0, 5L, 0);
            SessionPacket.writeAccept(server.begin(PacketType.CONNECT_ACCEPT, 0L, 0), accepted, serverConfig, serverConfig.getServerName());
            server.send(address);
            server.send(address, PacketType.DATA, 5L, 0);
            rig.step();

            assertEquals(ConnectionState.CONNECTING, client.getState());
            assertEquals(3, client.getStats().getDrops(DropCause.TOKEN));
            assertEquals(1, client.getStats().getDrops(DropCause.MALFORMED));
            assertEquals(1, client.getStats().getDrops(DropCause.UNEXPECTED));

            accepted.accept(4, 5L, 7);
            SessionPacket.writeAccept(server.begin(PacketType.CONNECT_ACCEPT, 0L, 0), accepted, serverConfig, serverConfig.getServerName());
            server.send(address);
            rig.step();

            assertEquals(ConnectionState.CONNECTED, client.getState());
            assertEquals(4, client.getPlayerId());
            assertEquals(7, client.getAcceptTick());
        }
    }

    /**
     * Writes a connect request of another protocol version: the frozen prefix, then padding.
     *
     * @param codec The codec of the other version.
     * @param size The size of the request.
     * @return The writer holding the sealed request.
     */
    private static NetWriter foreignRequest(PacketCodec codec, int size)
    {
        final NetWriter writer = new NetWriter(UdpTransport.HIGHEST_MAX_PAYLOAD);
        final PacketHeader header = new PacketHeader();
        header.set(PacketType.CONNECT_REQUEST, 0L, 0, AckWindow.INITIAL_ACK, 0);
        PacketCodec.begin(writer, header);
        writer.writeInt(OTHER_VERSION);
        writer.writeLong(NONCE);
        pad(writer, size);
        codec.seal(writer);
        return writer;
    }

    /**
     * Pads a writer with zeros.
     *
     * @param writer The writer.
     * @param size The size to reach.
     */
    private static void pad(NetWriter writer, int size)
    {
        while (writer.getSize() < size)
        {
            writer.writeByte((byte) 0);
        }
    }

    /**
     * Prepares the server and the client configuration so that every check from {@code first} to {@code last} fails,
     * the others passing.
     *
     * @param first The first failing reason.
     * @param last The last failing reason.
     * @param authenticated The calls of the authenticator, filled by it.
     * @return The client configuration.
     */
    private ClientConfig prepare(RejectReason first, RejectReason last, List<String> authenticated)
    {
        final NetworkServer server = rig.getServer();
        if (fails(RejectReason.SERVER_FULL, first, last) || fails(RejectReason.NAME_TAKEN, first, last))
        {
            rig.join("Ann", new EventLog());
        }
        if (fails(RejectReason.SERVER_FULL, first, last))
        {
            rig.join("Bob", new EventLog());
        }
        server.setAuthenticator((sender, name, data) ->
        {
            authenticated.add(name);
            return fails(RejectReason.AUTH_FAILED, first, last) ? "Wrong password" : null;
        });
        server.setJoinable(!fails(RejectReason.NOT_JOINABLE, first, last));
        String name = "Cid";
        if (fails(RejectReason.NAME_INVALID, first, last))
        {
            name = " \t ";
        }
        else if (fails(RejectReason.NAME_TAKEN, first, last))
        {
            name = "ANN";
        }
        ClientConfig config = new ClientConfig(rig.getAddress(),
                                               name,
                                               SessionRig.GAME,
                                               fails(RejectReason.GAME_MISMATCH, first, last) ? 4 : SessionRig.VERSION);
        if (fails(RejectReason.CONTENT_MISMATCH, first, last))
        {
            config = config.withExtraContentHash(7);
        }
        return config;
    }

    /**
     * Tells whether a check fails in a case.
     *
     * @param reason The check.
     * @param first The first failing reason.
     * @param last The last failing reason.
     * @return {@code true} if {@code reason} is in [{@code first}, {@code last}].
     */
    private static boolean fails(RejectReason reason, RejectReason first, RejectReason last)
    {
        return reason.compareTo(first) >= 0 && reason.compareTo(last) <= 0;
    }
}
