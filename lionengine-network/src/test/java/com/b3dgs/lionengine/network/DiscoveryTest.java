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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Test {@link Discovery} on a controllable time: its arguments and duration bounds, the requests and their resending,
 * the servers found by broadcast and by address over loopback and on a fake LAN of several hosts, the answers kept per
 * address with their round trip, the answers dropped, and the allocation of an idle discovery (REQ-NET-013, ADR-0039
 * section 11, ADR-0110).
 */
final class DiscoveryTest
{
    /** Seed of the nonces of the discovery. */
    private static final long SEED = 42L;
    /** One step, in nanoseconds. */
    private static final long STEP = SessionRig.STEP;
    /** Steps of one second. */
    private static final int SECOND = 60;
    /** Precision of the comparisons of seconds. */
    private static final double EPSILON = 1e-9;
    /** Port of the servers. */
    private static final int PORT = UdpTransport.DEFAULT_PORT;

    /**
     * Writes an information answer.
     *
     * @param peer The peer that writes it.
     * @param nonce The nonce.
     * @param ack The sequence of the request answered.
     * @param version The protocol version written.
     * @return The writer, after the content.
     */
    private static NetWriter answer(RawPeer peer, long nonce, int ack, int version)
    {
        final NetWriter writer = peer.getBuffers().begin(PacketType.INFO_RESPONSE, 0L, 0, ack, 0);
        writer.writeLong(nonce);
        writer.writeInt(version);
        writer.writeString("Raw", ServerConfig.MAX_NAME_LENGTH);
        writer.writeString(SessionRig.GAME, ServerConfig.MAX_GAME_ID_LENGTH);
        writer.writeInt(SessionRig.VERSION);
        writer.writeInt(0);
        writer.writeVarInt(0);
        writer.writeVarInt(1);
        writer.writeBoolean(true);
        return writer;
    }

    /** Time. */
    private final ControllableNetworkTime time = new ControllableNetworkTime();
    /** Loopback network. */
    private final LoopbackNetwork network = new LoopbackNetwork();
    /** Servers. */
    private final List<NetworkServer> servers = new ArrayList<>();
    /** Discovery under test. */
    private Discovery discovery;

    /**
     * Creates the discovery on the loopback network.
     */
    @BeforeEach
    void before()
    {
        discovery = new Discovery(network.open(UdpTransport.EPHEMERAL_PORT), time, SessionRig.seeded(SEED));
    }

    /**
     * Closes the discovery and the servers.
     */
    @AfterEach
    void after()
    {
        discovery.close();
        for (final NetworkServer server : servers)
        {
            server.close();
        }
    }

    /**
     * Creates a server on a transport.
     *
     * @param name The server name.
     * @param transport The transport.
     * @return The server.
     */
    private NetworkServer server(String name, Transport transport)
    {
        final NetworkServer server = new NetworkServer(new ServerConfig(name, SessionRig.GAME, SessionRig.VERSION),
                                                       transport,
                                                       time);
        servers.add(server);
        return server;
    }

    /**
     * Runs steps: advances the time, updates the servers then the discovery.
     *
     * @param count The number of steps.
     */
    private void steps(int count)
    {
        for (int i = 0; i < count; i++)
        {
            time.advance(STEP);
            for (final NetworkServer server : servers)
            {
                server.update();
            }
            discovery.update();
        }
    }

    /**
     * Missing or out of range arguments and calls out of state are refused.
     */
    @Test
    void testArguments()
    {
        final Transport transport = network.open(UdpTransport.EPHEMERAL_PORT);
        assertThrows(IllegalArgumentException.class, () -> new Discovery(null, time));
        assertThrows(IllegalArgumentException.class, () -> new Discovery(transport, null));
        assertThrows(IllegalArgumentException.class, () -> new Discovery(transport, time, null));
        assertThrows(IllegalStateException.class, () -> discovery.broadcast(PORT));
        final NetAddress server = network.open(PORT).getLocalAddress();
        assertThrows(IllegalStateException.class, () -> discovery.query(server));
        assertThrows(IllegalArgumentException.class, () -> discovery.start(0.099));
        assertThrows(IllegalArgumentException.class, () -> discovery.start(10.001));
        assertThrows(IllegalArgumentException.class, () -> discovery.start(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> discovery.getDrops(null));
        assertFalse(discovery.isSearching());

        discovery.start(Discovery.LOWEST_DURATION);
        assertTrue(discovery.isSearching());
        discovery.start(Discovery.HIGHEST_DURATION);
        assertThrows(IllegalArgumentException.class, () -> discovery.broadcast(UdpTransport.LOWEST_PORT - 1));
        assertThrows(IllegalArgumentException.class, () -> discovery.broadcast(UdpTransport.HIGHEST_PORT + 1));
        assertThrows(IllegalArgumentException.class, () -> discovery.query(null));
        final NetAddress ephemeral = NetAddress.parse("192.0.2.1", 0);
        assertThrows(IllegalArgumentException.class, () -> discovery.query(ephemeral));
        for (int i = 0; i < Discovery.MAX_TARGETS; i++)
        {
            discovery.query(NetAddress.parse("192.0.2.1", UdpTransport.LOWEST_PORT + i));
        }
        discovery.query(NetAddress.parse("192.0.2.1", UdpTransport.LOWEST_PORT));
        assertThrows(IllegalStateException.class, () -> discovery.broadcast(PORT));

        discovery.close();
        discovery.close();
        assertFalse(discovery.isSearching());
        assertThrows(IllegalStateException.class, discovery::start);
        assertThrows(IllegalStateException.class, discovery::update);
        assertThrows(IllegalStateException.class, () -> discovery.broadcast(PORT));
        transport.close();
    }

    /**
     * A search ends at the first update once its duration elapsed: at the bounds and by default.
     */
    @Test
    void testDuration()
    {
        discovery.start(Discovery.LOWEST_DURATION);
        time.advance(Protocol.nanos(Discovery.LOWEST_DURATION) - 1L);
        discovery.update();
        assertTrue(discovery.isSearching());
        time.advance(1L);
        discovery.update();
        assertFalse(discovery.isSearching());

        discovery.start(Discovery.HIGHEST_DURATION);
        time.advance(Protocol.nanos(Discovery.HIGHEST_DURATION) - 1L);
        discovery.update();
        assertTrue(discovery.isSearching());
        time.advance(1L);
        discovery.update();
        assertFalse(discovery.isSearching());

        discovery.start();
        time.advance(Protocol.nanos(Discovery.DEFAULT_DURATION) - 1L);
        discovery.update();
        assertTrue(discovery.isSearching());
        time.advance(1L);
        discovery.update();
        assertFalse(discovery.isSearching());
    }

    /**
     * A target receives a request at once, then every 0.5 s until the end of the search, with an increasing sequence
     * and the nonce of the search, padded to 512 bytes; a target added twice is asked once.
     */
    @Test
    void testRequests()
    {
        discovery.close();
        final RecordingTransport recording = new RecordingTransport(network.open(UdpTransport.EPHEMERAL_PORT), time);
        discovery = new Discovery(recording, time, SessionRig.seeded(SEED));
        try (RawPeer peer = new RawPeer(network.open(PORT)))
        {
            discovery.start(2.0);
            discovery.query(peer.getAddress());
            discovery.query(peer.getAddress());
            steps(4 * SECOND);

            final List<Long> times = recording.times(PacketType.INFO_REQUEST);
            assertEquals(List.of(0L, 30 * STEP, 60 * STEP, 90 * STEP), times);
            long nonce = 0L;
            for (int i = 0; i < times.size(); i++)
            {
                final InfoPacket request = peer.pollInfoRequest();
                assertEquals(Protocol.INFO_REQUEST_SIZE, peer.getBuffers().getReader().getSize());
                assertEquals(i, peer.getBuffers().getHeader().getSequence());
                assertEquals(0L, peer.getBuffers().getHeader().getToken());
                assertEquals(PacketCodec.PROTOCOL_VERSION, request.getProtocolVersion());
                if (i == 0)
                {
                    nonce = request.getNonce();
                }
                assertEquals(nonce, request.getNonce());
            }
            assertNotEquals(0L, nonce);
        }
    }

    /**
     * A broadcast finds the server of a loopback network with its information and the round trip of one step.
     */
    @Test
    void testBroadcastLoopback()
    {
        final NetworkServer server = server("Alpha", network.open(PORT));
        server.setJoinable(false);
        discovery.start();
        discovery.broadcast(PORT);
        steps(SECOND);

        assertFalse(discovery.isSearching());
        assertEquals(1, discovery.getServers().size());
        final ServerInfo info = discovery.getServers().get(0);
        assertEquals("100::", info.getAddress().getHost());
        assertEquals(PORT, info.getAddress().getPort());
        assertEquals("Alpha", info.getServerName());
        assertEquals(SessionRig.GAME, info.getGameId());
        assertEquals(SessionRig.VERSION, info.getGameVersion());
        assertEquals(server.getConfig().getContentHash(), info.getContentHash());
        assertEquals(PacketCodec.PROTOCOL_VERSION, info.getProtocolVersion());
        assertEquals(0, info.getPlayerCount());
        assertEquals(ServerConfig.DEFAULT_MAX_PLAYERS, info.getMaxPlayers());
        assertFalse(info.isJoinable());
        assertEquals(Protocol.seconds(STEP), info.getRoundTrip(), EPSILON);
        assertEquals(0, discovery.getDrops(DropCause.UNEXPECTED));
    }

    /**
     * Several servers of a loopback network are found by their addresses in one search, in the order of their
     * answers (the order of the updates of the servers, not of the targets); a target without server gives nothing.
     */
    @Test
    void testQueries()
    {
        final List<Transport> transports = List.of(network.open(PORT), network.open(PORT + 1), network.open(PORT + 2));
        server("Alpha", transports.get(0));
        server("Beta", transports.get(1));
        server("Gamma", transports.get(2));
        discovery.start();
        for (int i = 2; i >= 0; i--)
        {
            discovery.query(transports.get(i).getLocalAddress());
        }
        discovery.query(NetAddress.parse("192.0.2.1", PORT));
        steps(SECOND);

        final List<ServerInfo> found = discovery.getServers();
        assertEquals(3, found.size());
        assertEquals("Alpha", found.get(0).getServerName());
        assertEquals("Beta", found.get(1).getServerName());
        assertEquals("Gamma", found.get(2).getServerName());
        assertEquals(PORT + 2, found.get(2).getAddress().getPort());
        assertThrows(UnsupportedOperationException.class, () -> found.remove(0));
        assertSame(found, discovery.getServers());
    }

    /**
     * A broadcast on a LAN of several hosts finds every server listening on its port, and only them.
     */
    @Test
    void testBroadcastLan()
    {
        discovery.close();
        final FakeLan lan = new FakeLan();
        server("Alpha", lan.open("10.0.0.1", PORT));
        server("Beta", lan.open("10.0.0.2", PORT));
        server("Gamma", lan.open("10.0.0.3", PORT));
        server("Other", lan.open("10.0.0.4", PORT + 1));
        discovery = new Discovery(lan.open("10.0.0.9", PORT), time, SessionRig.seeded(SEED));
        discovery.start();
        discovery.broadcast(PORT);
        steps(SECOND);

        final List<ServerInfo> found = discovery.getServers();
        assertEquals(3, found.size());
        assertEquals("Alpha", found.get(0).getServerName());
        assertEquals("10.0.0.1", found.get(0).getAddress().getHost());
        assertEquals("Beta", found.get(1).getServerName());
        assertEquals("10.0.0.2", found.get(1).getAddress().getHost());
        assertEquals("Gamma", found.get(2).getServerName());
        assertEquals("10.0.0.3", found.get(2).getAddress().getHost());
    }

    /**
     * A later answer of an address replaces its earlier one at the same place; a new search clears the servers and
     * drops the answers to the earlier one.
     */
    @Test
    void testKeepPerAddress()
    {
        final NetworkServer alpha = server("Alpha", network.open(PORT));
        final Transport beta = network.open(PORT + 1);
        server("Beta", beta);
        discovery.start();
        discovery.broadcast(PORT);
        discovery.query(beta.getLocalAddress());
        steps(1);
        assertEquals("Alpha", discovery.getServers().get(0).getServerName());

        alpha.setServerName("Renamed");
        steps(SECOND / 2 - 1);
        assertEquals("Alpha", discovery.getServers().get(0).getServerName());
        steps(1);
        assertEquals(2, discovery.getServers().size());
        assertEquals("Renamed", discovery.getServers().get(0).getServerName());
        assertEquals("Beta", discovery.getServers().get(1).getServerName());

        discovery.start();
        assertTrue(discovery.getServers().isEmpty());
        steps(1);
        assertTrue(discovery.getServers().isEmpty());
        assertEquals(0, discovery.getDrops(DropCause.TOKEN));
    }

    /**
     * The answers that do not answer the running search are dropped and counted: another nonce, a request never sent,
     * a token, another type, a malformed content, a corrupted packet, no search running.
     */
    @Test
    void testDrops()
    {
        try (RawPeer peer = new RawPeer(network.open(PORT)))
        {
            discovery.start(Discovery.HIGHEST_DURATION);
            discovery.query(NetAddress.parse("192.0.2.1", PORT));
            discovery.query(peer.getAddress());
            final long nonce = peer.pollInfoRequest().getNonce();
            final int sequence = peer.getBuffers().getHeader().getSequence();
            final NetAddress address = peer.getSender();
            assertEquals(1, sequence);

            answer(peer, nonce + 1L, sequence, 1);
            peer.send(address);
            answer(peer, nonce, sequence + 1, 1);
            peer.send(address);
            peer.getBuffers().begin(PacketType.INFO_RESPONSE, 1L, 0, sequence, 0);
            peer.send(address);
            peer.send(address, PacketType.CONNECT_ACCEPT, 0L, 0);
            answer(peer, nonce, sequence, 0);
            peer.send(address);
            answer(peer, nonce, sequence, 1);
            peer.sendUnsealed(address);
            steps(1);

            assertEquals(3, discovery.getDrops(DropCause.TOKEN));
            assertEquals(1, discovery.getDrops(DropCause.UNEXPECTED));
            assertEquals(1, discovery.getDrops(DropCause.MALFORMED));
            assertEquals(1, discovery.getDrops(DropCause.CHECKSUM));
            assertTrue(discovery.getServers().isEmpty());

            answer(peer, nonce, sequence, 1);
            peer.send(address);
            steps(1);
            assertEquals(1, discovery.getServers().size());
            assertEquals(Protocol.seconds(2 * STEP), discovery.getServers().get(0).getRoundTrip(), EPSILON);

            time.advance(Protocol.nanos(Discovery.HIGHEST_DURATION));
            discovery.update();
            assertFalse(discovery.isSearching());
            answer(peer, nonce, sequence, 1);
            peer.send(address);
            discovery.update();
            assertEquals(2, discovery.getDrops(DropCause.UNEXPECTED));
            assertEquals(1, discovery.getServers().size());
        }
    }

    /**
     * An answer of a server of a later protocol version, with values after the frozen layout, is kept and not
     * compatible.
     */
    @Test
    void testLaterProtocolVersion()
    {
        try (RawPeer peer = new RawPeer(network.open(PORT)))
        {
            discovery.start();
            discovery.query(peer.getAddress());
            final long nonce = peer.pollInfoRequest().getNonce();
            final NetWriter writer = answer(peer, nonce, 0, 2);
            writer.writeLong(-1L);
            peer.send(peer.getSender());
            steps(1);

            final ServerInfo info = discovery.getServers().get(0);
            assertEquals(2, info.getProtocolVersion());
            assertEquals("Raw", info.getServerName());
            assertFalse(info.isCompatible(new ClientConfig(info.getAddress(), "Ann", SessionRig.GAME, 3)));
        }
    }

    /**
     * A search keeps at most 256 servers, the answers beyond being dropped.
     */
    @Test
    void testMaxServers()
    {
        discovery.close();
        final FakeLan lan = new FakeLan();
        discovery = new Discovery(lan.open("10.0.0.1", PORT), time, SessionRig.seeded(SEED));
        final List<RawPeer> peers = new ArrayList<>();
        for (int i = 0; i <= Discovery.MAX_SERVERS; i++)
        {
            peers.add(new RawPeer(lan.open("10.1." + (i >> 8) + "." + (i & 0xFF), PORT)));
        }
        discovery.start();
        discovery.broadcast(PORT);
        for (final RawPeer peer : peers)
        {
            final long nonce = peer.pollInfoRequest().getNonce();
            answer(peer, nonce, peer.getBuffers().getHeader().getSequence(), 1);
            peer.send(peer.getSender());
        }
        steps(1);

        assertEquals(Discovery.MAX_SERVERS, discovery.getServers().size());
        assertEquals(1, discovery.getDrops(DropCause.LIMIT));
    }

    /**
     * An idle discovery allocates nothing per update.
     */
    @Test
    void testIdleAllocation()
    {
        assertEquals(0L, AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                time.advance(STEP);
                discovery.update();
            }
        }, 0L));
    }
}
