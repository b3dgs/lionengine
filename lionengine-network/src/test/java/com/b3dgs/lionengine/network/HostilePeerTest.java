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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Regression tests of a server facing a hostile peer: a sender of port 0, a join from an address that never answers
 * (reflection and player slots), a player that floods the others with name and property changes, refusals and packets
 * without end; and the players not answered yet and the client that leaves a server (REQ-NET-005, REQ-NET-014,
 * ADR-0466).
 */
final class HostilePeerTest
{
    /** Longest wait for a real socket, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(5L);
    /** Steps of one second at 60 Hz. */
    private static final int SECOND = 60;
    /** Nonce of the raw requests. */
    private static final long NONCE = 0x0BAD_0000_0000_0001L;
    /** Players of the reflection test, besides the silent one. */
    private static final int PLAYERS = 8;
    /** Size of the raw connect request. */
    private static final int REQUEST = UdpTransport.DEFAULT_MAX_PAYLOAD;
    /** Requests of the flooding player per step. */
    private static final int FLOOD = 100;
    /** Latency of the victim of the flood, in seconds. */
    private static final double LATENCY = 0.05;

    /** Rig of the test. */
    private final SessionRig rig = new SessionRig();

    /**
     * Closes the rig.
     */
    @AfterEach
    void cleanUp()
    {
        rig.close();
    }

    /**
     * Runs steps and counts what a silent address receives.
     *
     * @param silent The transport of the silent address.
     * @param steps The number of steps.
     * @return The bytes received.
     */
    private int bytesReceived(Transport silent, int steps)
    {
        final NetReader reader = new NetReader(UdpTransport.HIGHEST_MAX_PAYLOAD);
        int bytes = 0;
        for (int i = 0; i < steps; i++)
        {
            rig.step();
            while (silent.poll(reader) != null)
            {
                bytes += reader.getSize();
            }
        }
        return bytes;
    }

    /**
     * A TCP peer announcing port 0 with a valid connect request is dropped: the server goes on.
     *
     * @throws IOException If the raw connection fails.
     */
    @Test
    void testStreamPortZero() throws IOException
    {
        final Transport pipe = rig.open(UdpTransport.LOWEST_PORT);
        final NetReader request = new NetReader(REQUEST);
        try (RawPeer peer = new RawPeer(rig.open(0)))
        {
            peer.request(pipe.getLocalAddress(), rig.clientConfig("Eve"), NONCE, REQUEST);
        }
        pipe.poll(request);
        final StreamTransport transport = StreamTransport.open(NetAddress.parse("127.0.0.1", 0), REQUEST);
        final ByteBuffer bytes = ByteBuffer.allocate(REQUEST * 2);
        bytes.putShort((short) StreamConnection.MAGIC);
        bytes.putShort((short) 0);
        bytes.putShort((short) request.getSize());
        bytes.put(request.getBuffer(), 0, request.getSize());
        bytes.flip();

        final long start = System.nanoTime();
        boolean dropped = false;
        try (NetworkServer server = new NetworkServer(SessionRig.serverConfig(), transport, System::nanoTime);
             SocketChannel channel = SocketChannel.open(transport.getLocalAddress().getSocketAddress()))
        {
            channel.write(bytes);
            channel.configureBlocking(false);
            while (!dropped && System.nanoTime() - start < TIMEOUT)
            {
                server.update();
                dropped = channel.read(ByteBuffer.allocate(1)) < 0;
                LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(1L));
            }

            assertTrue(dropped);
            assertEquals(0, server.getConnectionCount());
        }
    }

    /**
     * A UDP datagram whose sender has port 0 has no sender to answer to: it is dropped.
     */
    @Test
    void testUdpPortZero()
    {
        try (UdpTransport transport = UdpTransport.open(NetAddress.parse("127.0.0.1", 0), REQUEST))
        {
            final NetAddress sender = transport.sender(new InetSocketAddress("127.0.0.1", 0));
            assertNull(sender);
        }
    }

    /**
     * An address that never answers its challenge, or its acceptance, receives fewer bytes than its request, whatever
     * the players, and its player is never told to anybody.
     *
     * @param proven {@code true} to answer the challenge and not the acceptance.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        false, true
    })
    void testSilentJoinIsNotAmplified(boolean proven)
    {
        for (int i = 0; i < PLAYERS; i++)
        {
            final NetworkClient client = rig.join("Player" + i, new EventLog());
            rig.step();
            for (int j = 0; j < PlayerInfo.MAX_PROPERTIES; j++)
            {
                rig.getServer().setProperty(client.getPlayerId(), "key" + j, "v".repeat(PlayerInfo.MAX_VALUE_LENGTH));
            }
        }
        rig.run(SECOND);
        final PlayerLog log = new PlayerLog();
        rig.getServer().addPlayerListener(log);
        final Transport silent = rig.open(0);
        final RawPeer peer = new RawPeer(silent);
        if (proven)
        {
            peer.prove(rig.getServer(), rig.getAddress(), rig.clientConfig("Eve"), NONCE, REQUEST);
        }
        else
        {
            peer.request(rig.getAddress(), rig.clientConfig("Eve"), NONCE, REQUEST);
        }

        final int bytes = bytesReceived(silent, 15 * SECOND);

        assertTrue(bytes > 0 && bytes <= REQUEST, "Bytes sent back: " + bytes);
        assertEquals(PLAYERS, rig.getServer().getPlayers().size());
        assertTrue(log.getEvents().isEmpty(), log.getEvents().toString());
    }

    /**
     * Joins that answer their challenge and never their acceptance hold the player slots for two seconds at most, also
     * when their requests are repeated.
     */
    @Test
    void testSilentJoinsHoldNoSlot()
    {
        final RawPeer[] peers = new RawPeer[ServerConfig.DEFAULT_MAX_PLAYERS];
        for (int i = 0; i < peers.length; i++)
        {
            peers[i] = new RawPeer(rig.open(0));
            peers[i].prove(rig.getServer(), rig.getAddress(), rig.clientConfig("Eve" + i), NONCE, REQUEST);
        }
        for (int step = 0; step < 2 * SECOND + 2; step++)
        {
            if (step % (SECOND / 2) == 0 && step < 2 * SECOND)
            {
                for (int i = 0; i < peers.length; i++)
                {
                    peers[i].request(rig.getAddress(), rig.clientConfig("Eve" + i), NONCE, REQUEST);
                }
            }
            rig.step();
        }

        final EventLog log = new EventLog();
        final NetworkClient client = rig.join("Ann", log);
        rig.run(2);

        assertEquals(ConnectionState.CONNECTED, client.getState(), log.getEvents().toString());
        assertEquals(1, rig.getServer().getPlayers().size());
    }

    /**
     * Requests from spoofed addresses, which never receive what the server answers, sent at every step in the name of
     * more addresses than the server has player slots, hold none: a client joins meanwhile (finding NET-2 of the
     * review, ADR-0474).
     */
    @Test
    void testSpoofedJoinsHoldNoSlot()
    {
        final RawPeer[] peers = new RawPeer[2 * ServerConfig.DEFAULT_MAX_PLAYERS];
        for (int i = 0; i < peers.length; i++)
        {
            peers[i] = new RawPeer(rig.open(0));
        }
        final EventLog log = new EventLog();
        final NetworkClient client = rig.client(rig.clientConfig("Ann"));
        client.addConnectionListener(log);
        for (int step = 0; step < SECOND; step++)
        {
            for (int i = 0; i < peers.length; i++)
            {
                peers[i].request(rig.getAddress(), rig.clientConfig("Eve" + i), NONCE + step, REQUEST);
            }
            rig.step();
            if (step == 1)
            {
                client.connect();
            }
        }

        assertEquals(ConnectionState.CONNECTED, client.getState(), log.getEvents().toString());
        assertEquals(1, rig.getServer().getPlayers().size());
    }

    /**
     * Runs a client that sends requests as fast as it can beside another one with latency.
     *
     * @param names {@code true} to flood with name requests, {@code false} with property requests.
     * @return The victim.
     */
    private NetworkClient flood(boolean names)
    {
        final NetworkConditions lag = new NetworkConditions(LATENCY, 0.0, 0.0, 0.0, 0.0, 1L);
        final NetworkClient victim = rig.client(rig.clientConfig("Victim"),
                                                new ConditionedTransport(rig.open(0), lag, rig.getTime()));
        victim.connect();
        final NetworkClient flooder = rig.client(rig.clientConfig("Eve"));
        flooder.connect();
        rig.run(SECOND);
        int sent = 0;
        for (int i = 0; i < 5 * SECOND; i++)
        {
            for (int j = 0; j < FLOOD && flooder.getState() == ConnectionState.CONNECTED; j++)
            {
                sent++;
                if (names)
                {
                    flooder.requestName("Eve" + sent);
                }
                else
                {
                    flooder.requestProperty("key", Integer.toString(sent));
                }
            }
            rig.step();
        }
        return victim;
    }

    /**
     * A player that floods property changes disconnects no other player.
     */
    @Test
    void testPropertyFlood()
    {
        assertEquals(ConnectionState.CONNECTED, flood(false).getState());
    }

    /**
     * A player that floods name changes disconnects no other player.
     */
    @Test
    void testNameFlood()
    {
        assertEquals(ConnectionState.CONNECTED, flood(true).getState());
    }

    /**
     * The requests over the limit are refused to their sender alone and the player keeps its last accepted values; a
     * second later, requests are accepted again.
     */
    @Test
    void testRequestLimit()
    {
        final PlayerLog log = new PlayerLog();
        final NetworkClient client = rig.join("Ann", new EventLog());
        rig.step();
        client.addPlayerListener(log);
        for (int i = 0; i < ServerConfig.DEFAULT_REQUEST_BURST - 1; i++)
        {
            client.requestProperty("key", Integer.toString(i));
        }
        client.requestName("Bob");
        client.requestName("Cid");
        client.requestProperty("key", "over");
        rig.run(2);

        final int last = ServerConfig.DEFAULT_REQUEST_BURST - 2;
        assertEquals("Bob", rig.getServer().getPlayers().get(0).getName());
        assertEquals(Integer.toString(last), rig.getServer().getPlayers().get(0).getProperty("key"));
        assertEquals("name refused Cid RATE_LIMITED", log.getEvents().get(log.getEvents().size() - 2));
        assertEquals("property refused key over []", log.last());

        rig.run(SECOND);
        log.clear();
        for (int i = 0; i < ServerConfig.DEFAULT_REQUEST_RATE; i++)
        {
            client.requestProperty("later", Integer.toString(i));
        }
        rig.run(2);

        final long refused = log.getEvents().stream().filter(event -> event.contains("refused")).count();
        assertEquals(0L, refused, log.getEvents().toString());
    }

    /**
     * The server remembers a bounded number of refusals, the oldest forgotten first, and forgets them after the
     * timeout.
     */
    @Test
    void testRejectionsBounded()
    {
        final ServerConfig config = SessionRig.serverConfig();
        final Admission admission = new Admission(config);
        final int[] authenticated = new int[1];
        admission.setAuthenticator((address, name, data) ->
        {
            authenticated[0]++;
            return "Wrong password";
        });
        final PacketBuffers buffers = new PacketBuffers();
        final Connections connections = new Connections(config.getMaxPlayers());
        for (int i = 0; i <= Protocol.REJECTIONS; i++)
        {
            assertFalse(admit(admission, buffers, connections, i, i));
        }

        assertEquals(Protocol.REJECTIONS, admission.getRejectionCount());
        assertEquals(Protocol.REJECTIONS + 1, authenticated[0]);

        assertFalse(admit(admission, buffers, connections, 1, Protocol.REJECTIONS));
        assertEquals(Protocol.REJECTIONS + 1, authenticated[0]);
        assertFalse(admit(admission, buffers, connections, 0, Protocol.REJECTIONS));
        assertEquals(Protocol.REJECTIONS + 2, authenticated[0]);

        final long timeout = Protocol.nanos(config.getTimeout());
        admission.expire(timeout + 2L);
        assertEquals(Protocol.REJECTIONS - 1, admission.getRejectionCount());
        admission.expire(timeout + Protocol.REJECTIONS);
        assertEquals(0, admission.getRejectionCount());
    }

    /**
     * Asks an admission about a request.
     *
     * @param admission The admission.
     * @param buffers The buffers of the request.
     * @param connections The connections.
     * @param sender The index of the sender, giving its port and its nonce.
     * @param now The time, in nanoseconds.
     * @return {@code true} if accepted.
     */
    private boolean admit(Admission admission, PacketBuffers buffers, Connections connections, int sender, long now)
    {
        final NetWriter writer = new NetWriter(REQUEST);
        JoinRequest.write(writer, rig.clientConfig("Eve"), sender + 1L, 0L, REQUEST);
        buffers.getReader().load(writer.getBuffer(), 0, writer.getSize());
        assertTrue(admission.read(buffers.getReader()));
        return admission.admit(rig.getAddress().withPort(UdpTransport.LOWEST_PORT + sender), connections, now);
    }

    /**
     * An update processes a bounded number of packets of a transport, the server as the client, and the next one those
     * left: nothing is lost.
     */
    @Test
    void testUpdateBounded()
    {
        final int extra = 10;
        final RawPeer peer = new RawPeer(rig.open(0));
        final NetworkClient client = rig.client(rig.clientConfig("Ann"));
        client.connect();
        for (int i = 0; i < Protocol.UPDATE_PACKETS + extra; i++)
        {
            peer.send(rig.getAddress(), PacketType.DATA, 1L, 0);
        }
        rig.step();

        // The connect request of the client is the first packet
        assertEquals(Protocol.UPDATE_PACKETS - 1, rig.getServer().getDrops(DropCause.ADDRESS));

        rig.step();

        assertEquals(Protocol.UPDATE_PACKETS + extra, rig.getServer().getDrops(DropCause.ADDRESS));
        assertEquals(ConnectionState.CONNECTED, client.getState());
    }

    /**
     * A client and a discovery bound the packets of an update too.
     */
    @Test
    void testClientUpdateBounded()
    {
        final RawPeer peer = new RawPeer(rig.open(0));
        final Transport clientEnd = rig.open(0);
        final NetworkClient client = rig.client(rig.clientConfig("Ann"), clientEnd);
        final Transport searchEnd = rig.open(0);
        try (Discovery discovery = new Discovery(searchEnd, rig.getTime()))
        {
            for (int i = 0; i <= Protocol.UPDATE_PACKETS; i++)
            {
                peer.send(clientEnd.getLocalAddress(), PacketType.DATA, 1L, 0);
                peer.send(searchEnd.getLocalAddress(), PacketType.DATA, 1L, 0);
            }
            client.update();
            discovery.update();

            assertEquals(Protocol.UPDATE_PACKETS, client.getStats().getDrops(DropCause.UNEXPECTED));
            assertEquals(Protocol.UPDATE_PACKETS, discovery.getDrops(DropCause.UNEXPECTED));

            client.update();
            discovery.update();

            assertEquals(Protocol.UPDATE_PACKETS + 1, client.getStats().getDrops(DropCause.UNEXPECTED));
            assertEquals(Protocol.UPDATE_PACKETS + 1, discovery.getDrops(DropCause.UNEXPECTED));
        }
    }

    /**
     * An accepted client not answered yet holds its name and its slot, against a join and against a renaming, hears of
     * a renaming of the server once it answers, and is told when the server closes.
     */
    @Test
    void testPendingJoin()
    {
        final NetworkClient ann = rig.join("Ann", new EventLog());
        final PlayerLog log = new PlayerLog();
        ann.addPlayerListener(log);
        final EventLog late = new EventLog();
        final NetworkClient bob = rig.client(rig.clientConfig("Bob"));
        bob.addConnectionListener(late);
        bob.connect();
        rig.getServer().update();
        final EventLog twin = new EventLog();
        final NetworkClient other = rig.client(rig.clientConfig("BOB"));
        other.addConnectionListener(twin);
        other.connect();
        bob.update();
        rig.getServer().update();
        ann.requestName("bob");
        rig.getServer().setServerName("Other");
        other.update();
        ann.update();
        rig.getServer().update();

        assertEquals(1, rig.getServer().getConnectionCount());
        assertNull(rig.getServer().getStats(2));

        rig.run(2);

        assertTrue(log.getEvents().contains("name refused bob NAME_TAKEN"), log.getEvents().toString());
        assertEquals("DISCONNECTED NAME_TAKEN", twin.last());
        assertEquals("CONNECTED", late.last());
        assertEquals("Other", bob.getServerName());
        assertEquals(2, rig.getServer().getConnectionCount());

        try (RawPeer peer = new RawPeer(rig.open(0)))
        {
            peer.prove(rig.getServer(), rig.getAddress(), rig.clientConfig("Eve"), NONCE, REQUEST);
            rig.getServer().update();
            peer.pollAccept();
            rig.getServer().close();

            assertEquals(DisconnectReason.SERVER_SHUTDOWN, peer.pollDisconnect().getDisconnectReason());
        }
        rig.setServerRunning(false);
    }

    /**
     * A name that UTF-8 cannot carry is refused where it is given: a server name at the configuration, a renaming of
     * the server at once.
     */
    @Test
    void testUnpairedSurrogateName()
    {
        final String name = "Name" + (char) 0xD800;
        final NetworkServer server = rig.getServer();

        assertThrows(IllegalArgumentException.class,
                     () -> new ServerConfig(name, SessionRig.GAME, SessionRig.VERSION));
        assertThrows(IllegalArgumentException.class, () -> server.setServerName(name));
    }

    /**
     * A client leaves the server and joins again with the same object; leaving during the delivery of a packet drops
     * the messages after the current one.
     */
    @Test
    void testDisconnectAndJoinAgain()
    {
        final EventLog log = new EventLog();
        final NetworkClient client = rig.join("Ann", log);
        rig.step();
        client.disconnect();
        client.disconnect();

        assertEquals("DISCONNECTED QUIT", log.last());
        assertEquals(0, client.getPlayers().size());

        rig.step();

        assertEquals(0, rig.getServer().getConnectionCount());

        client.addPlayerListener(new PlayerListener()
        {
            @Override
            public void onPropertyChanged(PlayerInfo player, String key, String previousValue)
            {
                client.disconnect(DisconnectReason.PROTOCOL_ERROR);
                client.connect();
            }
        });
        client.connect();
        rig.run(SessionRig.JOIN_STEPS + 1);
        final PlayerLog players = new PlayerLog();
        client.addPlayerListener(players);
        final PlayerLog atServer = new PlayerLog();
        rig.getServer().addPlayerListener(atServer);
        rig.getServer().setProperty(2, "key", "value");
        rig.getServer().setProperty(2, "key", "again");
        rig.run(1);

        assertEquals(List.of("property 2 key null value", "left 2 PROTOCOL_ERROR"), players.getEvents());

        rig.run(SessionRig.JOIN_STEPS + 1);

        assertTrue(atServer.getEvents().contains("left 2 PROTOCOL_ERROR"), atServer.getEvents().toString());
        assertEquals(ConnectionState.CONNECTED, client.getState());
        assertEquals(3, client.getPlayerId());

        client.disconnect();
        client.connect();
        client.disconnect(DisconnectReason.QUIT);

        assertEquals("DISCONNECTED QUIT", log.last());
        assertThrows(IllegalArgumentException.class, () -> client.disconnect(null));

        rig.close(client);

        assertThrows(IllegalStateException.class, client::disconnect);
    }
}
