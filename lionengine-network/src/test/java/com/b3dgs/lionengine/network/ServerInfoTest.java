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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Test the information answers of {@link NetworkServer} over loopback: their content, their size and the padding of
 * the requests, the rate limit per address, and a request of another protocol version (REQ-NET-013, ADR-0039
 * sections 11 and 12, ADR-0110).
 */
final class ServerInfoTest
{
    /** Nonce of the requests. */
    private static final long NONCE = 0x1234_5678_9ABC_DEF0L;
    /** Another protocol version. */
    private static final int OTHER_VERSION = PacketCodec.PROTOCOL_VERSION + 1;
    /** Sequence of the requests. */
    private static final int SEQUENCE = 77;
    /** Steps of the rate limit interval: 6 steps are just over 0.1 s. */
    private static final int LIMIT_STEPS = 6;

    /**
     * Writes an information request of a protocol version, sealed with that version.
     *
     * @param version The protocol version.
     * @param size The size, padding included.
     * @return The writer of the request.
     */
    private static NetWriter foreignRequest(int version, int size)
    {
        final PacketCodec codec = new PacketCodec(PacketCodec.PROTOCOL_ID, version);
        final NetWriter writer = new NetWriter(UdpTransport.HIGHEST_MAX_PAYLOAD);
        final PacketHeader header = new PacketHeader();
        header.set(PacketType.INFO_REQUEST, 0L, SEQUENCE, AckWindow.INITIAL_ACK, 0);
        PacketCodec.begin(writer, header);
        writer.writeInt(version);
        writer.writeLong(NONCE);
        while (writer.getSize() < size)
        {
            writer.writeByte((byte) 0);
        }
        codec.seal(writer);
        return writer;
    }

    /** Rig. */
    private SessionRig rig;

    /**
     * Creates the rig.
     */
    @BeforeEach
    void before()
    {
        rig = new SessionRig(SessionRig.serverConfig().withMaxPlayers(8));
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
     * A request is answered with the information of the server, its nonce and its sequence; the answer follows the
     * players, the joinable state and the name.
     */
    @Test
    void testAnswer()
    {
        rig.join("Ann", new EventLog());
        try (RawPeer peer = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT)))
        {
            peer.info(rig.getAddress(), NONCE, SEQUENCE, Protocol.INFO_REQUEST_SIZE);
            rig.step();

            InfoPacket info = peer.pollInfo();
            final PacketHeader header = peer.getBuffers().getHeader();
            assertEquals(0L, header.getToken());
            assertEquals(0, header.getSequence());
            assertEquals(SEQUENCE, header.getAck());
            assertEquals(0, header.getAckBits());
            assertEquals(NONCE, info.getNonce());
            assertEquals(PacketCodec.PROTOCOL_VERSION, info.getProtocolVersion());
            assertEquals(SessionRig.SERVER_NAME, info.getServerName());
            assertEquals(SessionRig.GAME, info.getGameId());
            assertEquals(SessionRig.VERSION, info.getGameVersion());
            assertEquals(rig.getServer().getConfig().getContentHash(), info.getContentHash());
            assertEquals(1, info.getPlayerCount());
            assertEquals(8, info.getMaxPlayers());
            assertTrue(info.isJoinable());

            rig.getServer().setJoinable(false);
            rig.getServer().setServerName("Renamed");
            rig.run(LIMIT_STEPS);
            peer.info(rig.getAddress(), NONCE + 1L, 0, Protocol.INFO_REQUEST_SIZE);
            rig.step();

            info = peer.pollInfo();
            assertEquals(NONCE + 1L, info.getNonce());
            assertEquals("Renamed", info.getServerName());
            assertFalse(info.isJoinable());
            assertNull(peer.poll());
        }
    }

    /**
     * A request shorter than 512 bytes or with a token is dropped; the largest answer fits 512 bytes.
     */
    @Test
    void testPadding()
    {
        final String name = "€".repeat(ServerConfig.MAX_NAME_LENGTH);
        final String game = "a:" + "b".repeat(ServerConfig.MAX_GAME_ID_LENGTH - 2);
        final ServerConfig config = new ServerConfig(name, game, 1).withMaxPlayers(ServerConfig.HIGHEST_MAX_PLAYERS);
        rig.close();
        rig = new SessionRig(config);
        try (RawPeer peer = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT)))
        {
            peer.info(rig.getAddress(), NONCE, 0, Protocol.INFO_REQUEST_SIZE - 1);
            final NetWriter token = peer.begin(PacketType.INFO_REQUEST, 1L, 0);
            InfoPacket.writeRequest(token, NONCE);
            peer.send(rig.getAddress());
            final NetWriter version = peer.begin(PacketType.INFO_REQUEST, 0L, 0);
            InfoPacket.writeRequest(version, NONCE);
            version.setInt(Protocol.VERSION_OFFSET, OTHER_VERSION);
            peer.send(rig.getAddress());
            rig.step();

            assertNull(peer.poll());
            assertEquals(2, rig.getServer().getDrops(DropCause.MALFORMED));
            assertEquals(1, rig.getServer().getDrops(DropCause.TOKEN));

            peer.info(rig.getAddress(), NONCE, 0, Protocol.INFO_REQUEST_SIZE);
            rig.step();

            final InfoPacket info = peer.pollInfo();
            assertEquals(182, peer.getBuffers().getReader().getSize());
            assertEquals(name, info.getServerName());
            assertEquals(game, info.getGameId());
            assertEquals(ServerConfig.HIGHEST_MAX_PLAYERS, info.getMaxPlayers());
        }
    }

    /**
     * An address is answered at most once per 0.1 s; another address is answered at once; the drops of a connected
     * sender are counted in its statistics.
     */
    @Test
    void testRateLimit()
    {
        try (RawPeer peer = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT));
             RawPeer other = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT)))
        {
            peer.info(rig.getAddress(), NONCE, 0, Protocol.INFO_REQUEST_SIZE);
            peer.info(rig.getAddress(), NONCE, 1, Protocol.INFO_REQUEST_SIZE);
            other.info(rig.getAddress(), NONCE, 0, Protocol.INFO_REQUEST_SIZE);
            rig.step();

            assertEquals(1, peer.drain());
            assertEquals(1, other.drain());
            assertEquals(1, rig.getServer().getDrops(DropCause.LIMIT));

            rig.run(LIMIT_STEPS - 2);
            peer.info(rig.getAddress(), NONCE, 2, Protocol.INFO_REQUEST_SIZE);
            rig.step();
            assertEquals(0, peer.drain());
            assertEquals(2, rig.getServer().getDrops(DropCause.LIMIT));

            rig.run(LIMIT_STEPS);
            peer.info(rig.getAddress(), NONCE, 3, Protocol.INFO_REQUEST_SIZE);
            rig.step();
            assertEquals(1, peer.drain());

            peer.prove(rig.getServer(), rig.getAddress(), rig.clientConfig("Ann"), NONCE, Protocol.MIN_REQUEST);
            rig.step();
            peer.answer(rig.getAddress(), peer.pollAccept().getToken());
            rig.run(LIMIT_STEPS);
            peer.info(rig.getAddress(), NONCE, 4, Protocol.INFO_REQUEST_SIZE);
            peer.info(rig.getAddress(), NONCE, 5, Protocol.INFO_REQUEST_SIZE);
            rig.step();
            assertEquals(1, rig.getServer().getStats(1).getDrops(DropCause.LIMIT));
            assertEquals(2, rig.getServer().getDrops(DropCause.LIMIT));
        }
    }

    /**
     * The server keeps the answer times of 256 addresses: a new address is then limited until they expire.
     */
    @Test
    void testRateLimitAddresses()
    {
        final List<RawPeer> peers = new ArrayList<>();
        for (int i = 0; i <= Protocol.INFO_ADDRESSES; i++)
        {
            final RawPeer peer = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT));
            peers.add(peer);
            peer.info(rig.getAddress(), NONCE, i, Protocol.INFO_REQUEST_SIZE);
        }
        rig.step();

        int answered = 0;
        for (final RawPeer peer : peers)
        {
            answered += peer.drain();
        }
        assertEquals(Protocol.INFO_ADDRESSES, answered);
        assertEquals(1, rig.getServer().getDrops(DropCause.LIMIT));

        final RawPeer last = peers.get(Protocol.INFO_ADDRESSES);
        rig.run(LIMIT_STEPS);
        last.info(rig.getAddress(), NONCE, 0, Protocol.INFO_REQUEST_SIZE);
        rig.step();
        assertEquals(1, last.drain());
    }

    /**
     * A request of another protocol version is answered with the frozen layout sealed with its version, under the same
     * rate limit; one not padded or corrupted is dropped for its checksum.
     */
    @Test
    void testForeignVersion()
    {
        try (RawPeer peer = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT)))
        {
            final Transport transport = rig.open(UdpTransport.EPHEMERAL_PORT);
            transport.send(foreignRequest(OTHER_VERSION, Protocol.INFO_REQUEST_SIZE - 1), rig.getAddress());
            final NetWriter corrupted = foreignRequest(OTHER_VERSION, Protocol.INFO_REQUEST_SIZE);
            corrupted.setInt(Protocol.NONCE_OFFSET, 1);
            transport.send(corrupted, rig.getAddress());
            transport.send(foreignRequest(OTHER_VERSION, Protocol.INFO_REQUEST_SIZE), rig.getAddress());
            transport.send(foreignRequest(OTHER_VERSION, Protocol.INFO_REQUEST_SIZE), rig.getAddress());
            rig.step();

            assertEquals(2, rig.getServer().getDrops(DropCause.CHECKSUM));
            assertEquals(1, rig.getServer().getDrops(DropCause.LIMIT));
            final NetReader reader = new NetReader(UdpTransport.HIGHEST_MAX_PAYLOAD);
            assertEquals(rig.getAddress(), transport.poll(reader));
            assertNull(transport.poll(new NetReader(UdpTransport.HIGHEST_MAX_PAYLOAD)));
            final PacketHeader header = new PacketHeader();
            assertEquals(DropCause.CHECKSUM, new PacketCodec().open(reader, header));
            reader.load(reader.getBuffer(), 0, reader.getSize());
            assertNull(new PacketCodec(PacketCodec.PROTOCOL_ID, OTHER_VERSION).open(reader, header));
            assertEquals(PacketType.INFO_RESPONSE, header.getType());
            assertEquals(SEQUENCE, header.getAck());

            final InfoPacket info = new InfoPacket();
            assertNull(info.readResponse(reader));
            assertEquals(NONCE, info.getNonce());
            assertEquals(PacketCodec.PROTOCOL_VERSION, info.getProtocolVersion());
            assertEquals(SessionRig.SERVER_NAME, info.getServerName());
            transport.close();
            assertNull(peer.poll());
        }
    }

    /**
     * The server answers through the transport the request came from; the rate limit is per address, whatever the
     * transport.
     */
    @Test
    void testTransports()
    {
        final LoopbackNetwork local = new LoopbackNetwork();
        rig.getServer().addHostTransport(local.open(UdpTransport.DEFAULT_PORT));
        try (RawPeer lan = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT));
             RawPeer host = new RawPeer(local.open(UdpTransport.EPHEMERAL_PORT));
             RawPeer same = new RawPeer(local.open(lan.getAddress().getPort() + 1)))
        {
            lan.info(rig.getAddress(), NONCE, 0, Protocol.INFO_REQUEST_SIZE);
            same.info(rig.getAddress(), NONCE, 1, Protocol.INFO_REQUEST_SIZE);
            host.info(rig.getAddress(), NONCE, 2, Protocol.INFO_REQUEST_SIZE);
            rig.step();

            assertEquals(lan.getAddress(), host.getAddress());
            assertEquals(SessionRig.SERVER_NAME, lan.pollInfo().getServerName());
            assertEquals(rig.getAddress(), lan.getSender());
            assertEquals(NONCE, same.pollInfo().getNonce());
            assertNull(host.poll());
            assertEquals(1, rig.getServer().getDrops(DropCause.LIMIT));
        }
    }
    /**
     * Creates the information of an answer written by a server configuration.
     *
     * @param config The configuration.
     * @param version The protocol version written.
     * @param roundTrip The round trip, in seconds.
     * @return The information.
     */
    private static ServerInfo info(ServerConfig config, int version, double roundTrip)
    {
        final NetWriter writer = new NetWriter(Protocol.INFO_REQUEST_SIZE);
        InfoPacket.writeResponse(writer, NONCE, config, config.getServerName(), 2, true);
        writer.setInt(NetWriter.LONG_BYTES, version);
        final NetReader reader = new NetReader(Protocol.INFO_REQUEST_SIZE);
        reader.load(writer);
        final InfoPacket packet = new InfoPacket();
        assertNull(packet.readResponse(reader));
        return new ServerInfo(NetAddress.parse("192.0.2.1", UdpTransport.DEFAULT_PORT), packet, roundTrip);
    }

    /**
     * The information is a value: equal for equal values, with its hash code and a text.
     */
    @Test
    void testValue()
    {
        final ServerConfig config = SessionRig.serverConfig();
        final ServerInfo info = info(config, PacketCodec.PROTOCOL_VERSION, 0.25);
        final NetAddress address = info.getAddress();

        assertEquals(info, info(config, PacketCodec.PROTOCOL_VERSION, 0.25));
        assertEquals(info.hashCode(), info(config, PacketCodec.PROTOCOL_VERSION, 0.25).hashCode());
        assertNotEquals(info, info(config, PacketCodec.PROTOCOL_VERSION, 0.5));
        assertNotEquals(info, info(config, OTHER_VERSION, 0.25));
        assertNotEquals(info, info(config.withMaxPlayers(4), PacketCodec.PROTOCOL_VERSION, 0.25));
        assertNotEquals(info, info(config.withExtraContentHash(1), PacketCodec.PROTOCOL_VERSION, 0.25));
        assertNotEquals(info, info(new ServerConfig("Other", SessionRig.GAME, 3), PacketCodec.PROTOCOL_VERSION, 0.25));
        assertNotEquals(info,
                        info(new ServerConfig(SessionRig.SERVER_NAME, "a:b", 3), PacketCodec.PROTOCOL_VERSION, 0.25));
        assertNotEquals(info, info(new ServerConfig(SessionRig.SERVER_NAME, SessionRig.GAME, 4),
                                   PacketCodec.PROTOCOL_VERSION,
                                   0.25));
        assertNotEquals(info, (Object) address);
        assertEquals("Test server at 192.0.2.1:19880 (test:arena version 3, 2/16 players, 0.25 s)", info.toString());
        assertEquals(2, info.getPlayerCount());
        assertTrue(info.isJoinable());
    }

    /**
     * A client is compatible with the same protocol version, game id, game version and content hash.
     */
    @Test
    void testCompatible()
    {
        final ServerConfig config = SessionRig.serverConfig();
        final ServerInfo info = info(config, PacketCodec.PROTOCOL_VERSION, 0.25);
        final NetAddress address = info.getAddress();

        assertTrue(info.isCompatible(new ClientConfig(address, "Ann", SessionRig.GAME, SessionRig.VERSION)));
        assertFalse(info(config, OTHER_VERSION, 0.25).isCompatible(new ClientConfig(address,
                                                                        "Ann",
                                                                        SessionRig.GAME,
                                                                        SessionRig.VERSION)));
        assertFalse(info.isCompatible(new ClientConfig(address, "Ann", "a:b", SessionRig.VERSION)));
        assertFalse(info.isCompatible(new ClientConfig(address, "Ann", SessionRig.GAME, 4)));
        assertFalse(info.isCompatible(new ClientConfig(address, "Ann", SessionRig.GAME, SessionRig.VERSION)
                                                                                        .withExtraContentHash(1)));
        assertThrows(IllegalArgumentException.class, () -> info.isCompatible(null));
    }

    /**
     * An answer with a value out of its range is malformed.
     */
    @Test
    void testMalformedAnswer()
    {
        final InfoPacket packet = new InfoPacket();
        final NetReader reader = new NetReader(Protocol.INFO_REQUEST_SIZE);
        final int[][] cases =
        {
            {
                0, 1, 1
            },
            {
                1, 0, 1
            },
            {
                1, ServerConfig.HIGHEST_MAX_PLAYERS + 1, 1
            },
            {
                1, 1, 2
            },
            {
                1, 1, -1
            }
        };
        for (final int[] values : cases)
        {
            final NetWriter writer = new NetWriter(Protocol.INFO_REQUEST_SIZE);
            writer.writeLong(NONCE);
            writer.writeInt(values[0]);
            writer.writeString(SessionRig.SERVER_NAME, ServerConfig.MAX_NAME_LENGTH);
            writer.writeString(SessionRig.GAME, ServerConfig.MAX_GAME_ID_LENGTH);
            writer.writeInt(1);
            writer.writeInt(0);
            writer.writeVarInt(values[2]);
            writer.writeVarInt(values[1]);
            writer.writeBoolean(true);
            reader.load(writer);
            assertEquals(DropCause.MALFORMED, packet.readResponse(reader));
        }
        for (final String[] names : new String[][]
        {
            {
                " A", SessionRig.GAME
            },
            {
                "A", "ab"
            }
        })
        {
            final NetWriter writer = new NetWriter(Protocol.INFO_REQUEST_SIZE);
            writer.writeLong(NONCE);
            writer.writeInt(1);
            writer.writeString(names[0], ServerConfig.MAX_NAME_LENGTH);
            writer.writeString(names[1], ServerConfig.MAX_GAME_ID_LENGTH);
            writer.writeInt(1);
            writer.writeInt(0);
            writer.writeVarInt(0);
            writer.writeVarInt(1);
            writer.writeBoolean(true);
            reader.load(writer);
            assertEquals(DropCause.MALFORMED, packet.readResponse(reader));
        }
    }
}
