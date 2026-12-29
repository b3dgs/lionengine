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
package com.b3dgs.lionengine.network.secure;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.Discovery;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.PlayerInfo;
import com.b3dgs.lionengine.network.PlayerListener;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Test {@link SecureTransport} and {@link SecureServerTransport}: sessions over them, and what someone on the way or
 * elsewhere can do to them (REQ-NET-022, ADR-0613).
 */
final class SecureTransportTest
{
    /** Id of the game. */
    private static final String GAME = "test:secure";
    /** Name of the player, looked for on the wire. */
    private static final String PLAYER = "Annabelle";
    /** Authentication data, looked for on the wire. */
    private static final String SECRET = "open-sesame";
    /** A step, in nanoseconds. */
    private static final long STEP = TimeUnit.SECONDS.toNanos(1L) / 60L;
    /** Steps of a second. */
    private static final int SECOND = 60;
    /** Bytes of a datagram of these tests. */
    private static final int SIZE = 1200;

    /** Time, in nanoseconds. */
    private long now = 1_000L;
    /** The time. */
    private final Clock clock = () -> now;
    /** The network. */
    private final LoopbackNetwork network = new LoopbackNetwork();
    /** The key of the host. */
    private final HostKey key = HostKey.generate();
    /** What the server sends and receives. */
    private final Wiretap serverTap = new Wiretap(network.open(UdpTransport.DEFAULT_PORT));
    /** What the client sends and receives. */
    private final Wiretap clientTap = new Wiretap(network.open(UdpTransport.EPHEMERAL_PORT));
    /** Address of the server. */
    private final NetAddress address = serverTap.getLocalAddress();
    /** Address of the client. */
    private final NetAddress clientAddress = clientTap.getLocalAddress();
    /** Transport of the server. */
    private final SecureServerTransport serverEnd = new SecureServerTransport(serverTap, key, clock);
    /** Fingerprints the client was asked about. */
    private final List<String> asked = new ArrayList<>();
    /** {@code true} if the client trusts who it is asked about. */
    private boolean trust = true;
    /** Transport of the client. */
    private final SecureTransport clientEnd = new SecureTransport(clientTap, this::verify, clock);
    /** Reader of the tests. */
    private final NetReader reader = new NetReader(SIZE);

    /**
     * Closes the transports.
     */
    @AfterEach
    void close()
    {
        clientEnd.close();
        serverEnd.close();
    }

    /**
     * Answers for the player.
     *
     * @param server The server.
     * @param fingerprint The fingerprint.
     * @return {@link #trust}.
     */
    private boolean verify(NetAddress server, String fingerprint)
    {
        assertEquals(address, server);
        asked.add(fingerprint);
        return trust;
    }

    /**
     * Creates the server.
     *
     * @return The server, that keeps the authentication data it got.
     */
    private NetworkServer server()
    {
        return new NetworkServer(new ServerConfig("Server", GAME, 1), serverEnd, clock);
    }

    /**
     * Creates the client.
     *
     * @param transport Its transport.
     * @return The client.
     */
    private NetworkClient client(Transport transport)
    {
        final byte[] data = SECRET.getBytes(StandardCharsets.US_ASCII);
        return new NetworkClient(new ClientConfig(address, PLAYER, GAME, 1).withAuthData(data), transport, clock);
    }

    /**
     * Updates sessions.
     *
     * @param steps The steps.
     * @param server The server, or {@code null}.
     * @param client The client.
     */
    private void run(int steps, NetworkServer server, NetworkClient client)
    {
        for (int i = 0; i < steps; i++)
        {
            now += STEP;
            if (server != null)
            {
                server.update();
            }
            client.update();
        }
    }

    /**
     * Creates a datagram.
     *
     * @param text Its text.
     * @return The datagram.
     */
    private static NetWriter datagram(String text)
    {
        final NetWriter writer = new NetWriter(SIZE);
        writer.writeString(text, text.length());
        return writer;
    }

    /**
     * Reads every datagram that waits.
     *
     * @param transport The transport.
     * @return Their texts.
     */
    private List<String> receive(Transport transport)
    {
        final List<String> texts = new ArrayList<>();
        while (transport.poll(reader) != null)
        {
            texts.add(reader.readString(SIZE));
        }
        return texts;
    }

    /**
     * Makes the link: hello, cookie, hello, answer, then the first datagram.
     */
    private void link()
    {
        clientEnd.send(datagram("start"), address);
        for (int i = 0; i < 2; i++)
        {
            assertEquals(List.of(), receive(serverEnd));
            assertEquals(List.of(), receive(clientEnd));
        }
        assertEquals(SecureState.SECURED, clientEnd.getState());
        assertEquals(List.of("start"), receive(serverEnd));
    }

    /**
     * A session runs as over the transport below, the chat both ways; nothing of it can be read on the way, neither the
     * names, the authentication data nor the chat, while the server gets them.
     */
    @Test
    void testSession()
    {
        final List<String> data = new ArrayList<>();
        final List<String> chat = new ArrayList<>();
        try (NetworkServer server = server();
             NetworkClient client = client(clientEnd))
        {
            server.setAuthenticator((from, name, auth) ->
            {
                final byte[] bytes = new byte[auth.getRemaining()];
                auth.readBytes(bytes, 0, bytes.length);
                data.add(name + ' ' + new String(bytes, StandardCharsets.US_ASCII));
                return null;
            });
            server.addChatListener(event -> chat.add(event.getText()));
            client.addChatListener(event -> chat.add(event.getText()));
            client.connect();
            run(SECOND, server, client);

            assertEquals(ConnectionState.CONNECTED, client.getState());

            client.sendChat(0, "attack-at-dawn");
            server.sendChat(0, "retreat-at-dusk");
            run(SECOND, server, client);

            assertEquals(List.of(PLAYER + ' ' + SECRET), data);
            assertTrue(chat.contains("attack-at-dawn") && chat.contains("retreat-at-dusk"), chat::toString);
            assertEquals(List.of(key.getFingerprint()), asked);
            assertEquals(key.getFingerprint(), clientEnd.getFingerprint());
            assertEquals(0, clientEnd.getDrops() + serverEnd.getDrops());
        }
        for (final Wiretap tap : List.of(serverTap, clientTap))
        {
            assertTrue(tap.sent.size() > SECOND / 10, () -> "Datagrams " + tap.sent.size());
            for (final String text : List.of(PLAYER, SECRET, "attack-at-dawn", "retreat-at-dusk", GAME, "Server"))
            {
                assertFalse(tap.hasSeen(text), text);
            }
        }
    }

    /**
     * A host that is not the one the player wants gets nothing but the handshake; once trusted, the next join works
     * with the same transport.
     */
    @Test
    void testRefusedHost()
    {
        trust = false;
        try (NetworkServer server = server();
             NetworkClient client = client(clientEnd))
        {
            client.connect();
            run(SECOND / 2, server, client);

            assertEquals(SecureState.REFUSED, clientEnd.getState());
            assertEquals(key.getFingerprint(), clientEnd.getFingerprint());
            assertEquals(1, asked.size());

            run(2 * SECOND, server, client);
            assertEquals(SecureState.REFUSED, clientEnd.getState());
            assertTrue(asked.size() > 1 && asked.size() <= 3, asked::toString);
            assertEquals(clientTap.sent.size(), clientTap.ofKind(Wire.HELLO).size());

            client.disconnect();
            trust = true;
            run(2 * SECOND, server, client);
            client.connect();
            run(SECOND, server, client);

            assertEquals(ConnectionState.CONNECTED, client.getState());
            assertEquals(SecureState.SECURED, clientEnd.getState());
        }
    }

    /**
     * Someone who answers in the place of the host has another key, which the client that knows the host refuses.
     */
    @Test
    void testImpostor()
    {
        final HostVerifier known = HostVerifier.trusting(HostKey.generate().getFingerprint());
        final Wiretap tap = new Wiretap(network.open(0));
        try (NetworkServer server = server();
             SecureTransport transport = new SecureTransport(tap, known, clock);
             NetworkClient client = client(transport))
        {
            client.connect();
            run(11 * SECOND, server, client);

            assertEquals(ConnectionState.DISCONNECTED, client.getState());
            assertEquals(SecureState.REFUSED, transport.getState());
            assertTrue(tap.ofKind(Wire.DATA).isEmpty());
        }
    }

    /**
     * A client without encryption is not heard by an encrypted server, nor the reverse: each gives up.
     */
    @Test
    void testOneSideInTheClear()
    {
        try (NetworkServer server = server();
             NetworkClient client = client(network.open(0)))
        {
            client.connect();
            run(11 * SECOND, server, client);

            assertEquals(ConnectionState.DISCONNECTED, client.getState());
            assertEquals(0, server.getConnectionCount());
            assertTrue(serverEnd.getDrops() > 0);
        }
        final Transport clear = network.open(19881);
        try (NetworkServer server = new NetworkServer(new ServerConfig("Clear", GAME, 1), clear, clock);
             SecureTransport transport = new SecureTransport(network.open(0), (from, print) -> true, clock);
             NetworkClient client = new NetworkClient(new ClientConfig(clear.getLocalAddress(), PLAYER, GAME, 1),
                                                      transport,
                                                      clock))
        {
            client.connect();
            run(11 * SECOND, server, client);

            assertEquals(ConnectionState.DISCONNECTED, client.getState());
            assertNotEquals(SecureState.SECURED, transport.getState());
        }
    }

    /**
     * Who searches for a server finds an encrypted one, its information being in the clear.
     */
    @Test
    void testDiscovery()
    {
        try (NetworkServer server = server();
             Discovery discovery = new Discovery(network.open(0), clock))
        {
            discovery.start();
            discovery.query(address);
            for (int i = 0; i < SECOND / 2; i++)
            {
                now += STEP;
                server.update();
                discovery.update();
            }

            assertEquals(1, discovery.getServers().size());
            assertEquals("Server", discovery.getServers().get(0).getServerName());
        }
    }

    /**
     * A session holds on a network that delays, loses, repeats and reorders.
     */
    @Test
    void testBadNetwork()
    {
        final NetworkConditions conditions = new NetworkConditions(0.05, 0.02, 0.1, 0.1, 0.1, 3L);
        final LoopbackNetwork lan = new LoopbackNetwork();
        final Transport below = new ConditionedTransport(lan.open(UdpTransport.DEFAULT_PORT), conditions, clock);
        final Transport away = new ConditionedTransport(lan.open(0), conditions, clock);
        final List<String> chat = new ArrayList<>();
        final List<String> expected = new ArrayList<>();
        try (NetworkServer server = new NetworkServer(new ServerConfig("Server", GAME, 1),
                                                      new SecureServerTransport(below, key, clock),
                                                      clock);
             SecureTransport transport = new SecureTransport(away, (from, print) -> true, clock);
             NetworkClient client = client(transport))
        {
            client.addChatListener(event -> chat.add(event.getText()));
            client.connect();
            run(4 * SECOND, server, client);

            assertEquals(ConnectionState.CONNECTED, client.getState());

            for (int i = 0; i < 20; i++)
            {
                expected.add("text " + i);
                server.sendChat(0, "text " + i);
                run(10, server, client);
            }
            run(2 * SECOND, server, client);

            assertEquals(expected, chat);
            assertTrue(transport.getDrops() > 0, "No copy was refused");
        }
    }

    /**
     * A datagram changed on the way, in any part, is dropped and counted; the next one comes.
     *
     * @param index The byte changed.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 3, 4, 5, 12, 13, 20, 33
    })
    void testChanged(int index)
    {
        link();
        clientTap.change = bytes ->
        {
            bytes[index] ^= 0x20;
            return bytes;
        };
        clientEnd.send(datagram("four"), address);

        assertEquals(List.of(), receive(serverEnd));
        assertEquals(1, serverEnd.getDrops());

        clientTap.change = bytes -> bytes;
        clientEnd.send(datagram("five"), address);

        assertEquals(List.of("five"), receive(serverEnd));
    }

    /**
     * A copy of an encrypted datagram is dropped, whichever way it goes, and one of the client is not an answer.
     */
    @Test
    void testCopies()
    {
        link();
        serverEnd.send(datagram("reply"), clientAddress);

        assertEquals(List.of("reply"), receive(clientEnd));

        serverTap.injector = clientAddress;
        serverTap.injected.addAll(clientTap.ofKind(Wire.DATA));
        serverTap.injected.addAll(serverTap.ofKind(Wire.DATA));
        clientTap.injector = address;
        clientTap.injected.addAll(serverTap.ofKind(Wire.DATA));
        clientTap.injected.addAll(clientTap.ofKind(Wire.DATA));

        assertEquals(List.of(), receive(serverEnd));
        assertEquals(List.of(), receive(clientEnd));
        assertEquals(2, serverEnd.getDrops());
        assertEquals(2, clientEnd.getDrops());
    }

    /**
     * An encrypted datagram sent from another address is dropped, and a client that hears someone else too.
     */
    @Test
    void testAnotherAddress()
    {
        link();
        final NetAddress elsewhere = NetAddress.parse("192.0.2.7", 2000);
        clientTap.change = bytes ->
        {
            serverTap.injected.add(bytes);
            return null;
        };
        serverTap.injector = elsewhere;
        clientEnd.send(datagram("moved"), address);

        assertEquals(List.of(), receive(serverEnd));

        clientTap.injector = elsewhere;
        clientTap.injected.add(new byte[SIZE]);

        assertEquals(List.of(), receive(clientEnd));
        assertEquals(1, serverEnd.getDrops());
        assertEquals(1, clientEnd.getDrops());
    }

    /**
     * Copies of the messages of a handshake that ended change nothing to the session in use.
     */
    @Test
    void testOldHandshake()
    {
        link();
        final List<byte[]> hellos = clientTap.ofKind(Wire.HELLO);
        serverTap.injector = clientAddress;
        serverTap.injected.addAll(hellos);
        clientTap.injector = address;
        clientTap.injected.addAll(serverTap.ofKind(Wire.ANSWER));
        clientTap.injected.addAll(serverTap.ofKind(Wire.RETRY));

        assertEquals(List.of(), receive(serverEnd));
        assertEquals(List.of(), receive(clientEnd));

        clientEnd.send(datagram("still"), address);

        assertEquals(List.of("still"), receive(serverEnd));
        assertEquals(1, serverEnd.getPeerCount());
    }

    /**
     * A handshake holds when each of its messages is lost once.
     */
    @Test
    void testLostHandshake()
    {
        final int[] lost = new int[2];
        clientTap.change = bytes -> lost[0]++ % 2 == 0 ? null : bytes;
        serverTap.change = bytes -> lost[1]++ % 2 == 0 ? null : bytes;
        clientEnd.send(datagram("lost"), address);
        clientEnd.send(datagram("last"), address);

        assertEquals(SecureState.CONNECTING, clientEnd.getState());

        final List<String> received = new ArrayList<>();
        for (int i = 0; i < 4 * SECOND && received.isEmpty(); i++)
        {
            now += STEP;
            received.addAll(receive(serverEnd));
            receive(clientEnd);
            if (clientEnd.getState() == SecureState.SECURED)
            {
                clientEnd.send(datagram("last"), address);
            }
        }

        assertEquals("last", received.get(0));
        assertEquals(1, asked.size());
    }

    /**
     * An answer forged on the way does not end the handshake: the one of the host still does.
     */
    @Test
    void testForgedAnswer()
    {
        clientEnd.send(datagram("start"), address);
        receive(serverEnd);
        receive(clientEnd);
        receive(serverEnd);
        final byte[] forged = serverTap.ofKind(Wire.ANSWER).get(0).clone();
        forged[100] ^= 1;
        clientTap.injector = address;
        clientTap.injected.add(forged);
        receive(clientEnd);

        assertEquals(SecureState.SECURED, clientEnd.getState());
        assertEquals(1, clientEnd.getDrops());
    }

    /**
     * A server that was started again, and knows its clients no more, is joined again without another transport.
     */
    @Test
    void testServerStartedAgain()
    {
        link();
        serverEnd.close();
        final Transport again = network.open(UdpTransport.DEFAULT_PORT);
        try (SecureServerTransport other = new SecureServerTransport(again, key, clock))
        {
            clientEnd.send(datagram("one"), address);

            assertEquals(List.of(), receive(other));

            now += TimeUnit.SECONDS.toNanos(3L);
            clientEnd.send(datagram("two"), address);
            for (int i = 0; i < 2; i++)
            {
                receive(other);
                receive(clientEnd);
            }
            clientEnd.send(datagram("three"), address);

            assertEquals(List.of("three"), receive(other));
        }
    }

    /**
     * Someone on the way, who writes from the address of a player and reads what is sent to it, gets no session of
     * their own there: the one of the player stays, and what the server sends is never encrypted for another.
     */
    @Test
    void testTakenAddress()
    {
        link();
        now += TimeUnit.SECONDS.toNanos(10L);
        final byte[] hello = Curve.encode(Curve.generate().getPublic());
        final Wiretap forger = new Wiretap(network.open(0));
        final Wire wire = new Wire(forger);
        wire.sendHello(1L, 0L, hello, address);
        inject(forger);
        final byte[] retry = serverTap.ofKind(Wire.RETRY).get(1);
        wire.sendHello(1L, ByteBuffer.wrap(retry).getLong(retry.length - Long.BYTES), hello, address);
        final int answers = serverTap.ofKind(Wire.ANSWER).size();
        inject(forger);

        assertEquals(answers, serverTap.ofKind(Wire.ANSWER).size());
        assertEquals(1, serverEnd.getDrops());

        serverEnd.send(datagram("private"), clientAddress);

        assertEquals(List.of("private"), receive(clientEnd));
        wire.close();
    }

    /**
     * Gives the server the last datagram of someone as one of the client.
     *
     * @param forger The one who wrote it.
     */
    private void inject(Wiretap forger)
    {
        final List<byte[]> hellos = forger.ofKind(Wire.HELLO);
        serverTap.injector = clientAddress;
        serverTap.injected.add(hellos.get(hellos.size() - 1));
        receive(serverEnd);
    }

    /**
     * A server that was only late keeps its session, and the handshake asked meanwhile stops.
     */
    @Test
    void testLateServer()
    {
        link();
        now += TimeUnit.SECONDS.toNanos(4L);
        clientEnd.send(datagram("one"), address);
        final int hellos = clientTap.ofKind(Wire.HELLO).size();

        assertEquals(List.of("one"), receive(serverEnd));

        serverEnd.send(datagram("late"), clientAddress);

        assertEquals(List.of("late"), receive(clientEnd));

        now += TimeUnit.SECONDS.toNanos(1L);
        clientEnd.send(datagram("two"), address);

        assertEquals(List.of("two"), receive(serverEnd));
        assertEquals(1, asked.size());
        receive(clientEnd);
        assertTrue(clientTap.ofKind(Wire.HELLO).size() <= hellos + 1);
    }

    /**
     * An address that does not send back a cookie gets fewer bytes than it sent, and the server keeps nothing of it.
     */
    @Test
    void testNoAmplification()
    {
        clientEnd.send(datagram("start"), address);
        final byte[] hello = clientTap.sent.get(0);
        receive(serverEnd);

        assertEquals(Wire.HELLO_SIZE, hello.length);
        assertEquals(1, serverTap.sent.size());
        assertTrue(serverTap.sent.get(0).length < hello.length);
        assertEquals(0, serverEnd.getPeerCount());
        assertTrue(Wire.ANSWER_SIZE < Wire.HELLO_SIZE);
    }

    /**
     * Datagrams of any other form are dropped and counted by each side.
     */
    @Test
    void testMalformed()
    {
        link();
        final byte[] cutHello = Arrays.copyOf(clientTap.ofKind(Wire.HELLO).get(0), Wire.HELLO_SIZE - 1);
        final byte[] foreign = clientTap.ofKind(Wire.HELLO).get(1).clone();
        foreign[0]++;
        final byte[] cutData = Arrays.copyOf(clientTap.ofKind(Wire.DATA).get(0), 20);
        final byte[] shortRequest = new byte[UdpTransport.LOWEST_MAX_PAYLOAD - 1];
        final byte[] unknown = new byte[SIZE];
        unknown[Integer.BYTES] = 99;
        final List<byte[]> datagrams = List.of(new byte[0],
                                               new byte[3],
                                               new byte[Integer.BYTES + 1],
                                               cutHello,
                                               foreign,
                                               cutData,
                                               shortRequest,
                                               unknown);
        serverTap.injector = clientAddress;
        serverTap.injected.addAll(datagrams);
        clientTap.injector = address;
        clientTap.injected.addAll(datagrams);

        assertEquals(List.of(), receive(serverEnd));
        assertEquals(List.of(), receive(clientEnd));
        assertEquals(datagrams.size(), serverEnd.getDrops());
        assertEquals(datagrams.size(), clientEnd.getDrops());
    }

    /**
     * A client that sends no key with a good cookie is dropped, and keeps no place.
     */
    @Test
    void testNoKey()
    {
        final Transport stranger = network.open(0);
        final Wire wire = new Wire(stranger);
        wire.sendHello(1L, 0L, new byte[Curve.PUBLIC_BYTES], address);
        receive(serverEnd);

        assertEquals(address, wire.receive());
        assertEquals(Wire.RETRY, wire.readKind());
        assertEquals(1L, wire.getReader().readLong());

        wire.sendHello(1L, wire.getReader().readLong(), new byte[Curve.PUBLIC_BYTES], address);
        receive(serverEnd);

        assertEquals(1, serverEnd.getDrops());
        assertEquals(0, serverEnd.getPeerCount());
        assertNull(wire.receive());
        wire.close();
    }

    /**
     * Strangers have a bound: one handshake per 50 ms, 256 clients, a silent one giving its place and an active one
     * keeping it.
     */
    @Test
    void testBounds()
    {
        link();
        final List<Wire> strangers = new ArrayList<>();
        final byte[] hello = Curve.encode(Curve.generate().getPublic());
        for (int i = 0; i < SecurePeers.MAX; i++)
        {
            strangers.add(new Wire(network.open(0)));
        }
        now += 50_000_000L;
        greet(strangers.get(0), hello);
        greet(strangers.get(1), hello);

        assertEquals(2, serverEnd.getPeerCount());

        for (final Wire wire : strangers.subList(2, strangers.size()))
        {
            now += 50_000_000L;
            if (serverEnd.getPeerCount() < SecurePeers.MAX)
            {
                greet(wire, hello);
            }
        }
        assertEquals(SecurePeers.MAX, serverEnd.getPeerCount());

        final Wire late = new Wire(network.open(0));
        strangers.add(late);
        now += TimeUnit.SECONDS.toNanos(5L);
        clientEnd.send(datagram("here"), address);
        assertEquals(List.of("here"), receive(serverEnd));
        greet(late, hello);

        assertEquals(SecurePeers.MAX, serverEnd.getPeerCount());

        serverEnd.send(datagram("known"), clientAddress);
        assertEquals(List.of("known"), receive(clientEnd));

        now += TimeUnit.SECONDS.toNanos(50L);
        clientEnd.send(datagram("alive"), address);
        receive(serverEnd);
        now += TimeUnit.SECONDS.toNanos(20L);
        receive(serverEnd);

        assertEquals(1, serverEnd.getPeerCount());
        strangers.forEach(Wire::close);
    }

    /**
     * Makes a stranger ask a handshake with a good cookie.
     *
     * @param wire The stranger.
     * @param hello Its key.
     */
    private void greet(Wire wire, byte[] hello)
    {
        wire.sendHello(1L, 0L, hello, address);
        receive(serverEnd);
        long cookie = 0L;
        while (wire.receive() != null)
        {
            if (wire.readKind() == Wire.RETRY)
            {
                wire.getReader().readLong();
                cookie = wire.getReader().readLong();
            }
        }
        wire.sendHello(1L, cookie, hello, address);
        receive(serverEnd);
    }

    /**
     * A flood of refused datagrams does not hold an update.
     */
    @Test
    void testFlood()
    {
        link();
        clientEnd.send(datagram("after"), address);
        serverTap.injector = clientAddress;
        for (int i = 0; i < 3000; i++)
        {
            serverTap.injected.add(new byte[100]);
        }

        assertEquals(List.of(), receive(serverEnd));
        assertEquals(952, serverTap.injected.size());
        assertEquals(List.of("after"), receive(serverEnd));
    }

    /**
     * What is sent to an address without link is counted, and the transport below closed with its owner.
     */
    @Test
    void testServerSend()
    {
        serverEnd.send(datagram("nobody"), clientAddress);

        assertEquals(1, serverEnd.getSendFailures());
        assertTrue(serverTap.sent.isEmpty());
        assertEquals(address, serverEnd.getLocalAddress());
        assertEquals(clientAddress, clientEnd.getLocalAddress());
        assertEquals(0, serverEnd.getOversizedDrops() + clientEnd.getOversizedDrops() + clientEnd.getSendFailures());

        serverEnd.close();
        serverEnd.close();
        final NetWriter datagram = datagram("late");

        assertThrows(IllegalStateException.class, () -> serverEnd.send(datagram, clientAddress));
        assertThrows(IllegalStateException.class, () -> serverEnd.poll(reader));
        assertThrows(IllegalStateException.class, () -> serverTap.poll(reader));
    }

    /**
     * Another server is another link; the state goes back to idle when nobody answers.
     */
    @Test
    void testStates()
    {
        assertEquals(SecureState.IDLE, clientEnd.getState());
        assertEquals("", clientEnd.getFingerprint());
        link();
        clientEnd.send(datagram("elsewhere"), NetAddress.parse("192.0.2.9", 2000));

        assertEquals(SecureState.CONNECTING, clientEnd.getState());
        assertEquals("", clientEnd.getFingerprint());

        now += TimeUnit.SECONDS.toNanos(5L);
        receive(clientEnd);

        assertEquals(SecureState.IDLE, clientEnd.getState());
    }

    /**
     * The largest datagram goes through whole; a larger one, and wrong arguments, are refused.
     */
    @Test
    void testPayload()
    {
        link();
        assertEquals(SIZE - 29, clientEnd.getMaxPayload());
        assertEquals(clientEnd.getMaxPayload(), serverEnd.getMaxPayload());

        final byte[] content = new byte[clientEnd.getMaxPayload()];
        new SplittableRandom(1L).nextBytes(content);
        final NetWriter full = new NetWriter(SIZE);
        full.writeBytes(content, 0, content.length);
        clientEnd.send(full, address);

        assertEquals(clientAddress, serverEnd.poll(reader));
        final byte[] received = new byte[content.length];
        reader.readBytes(received, 0, received.length);
        assertEquals(0, reader.getRemaining());
        assertArrayEquals(content, received);

        full.writeByte((byte) 0);
        final NetWriter small = datagram("small");
        final NetAddress noPort = NetAddress.parse("192.0.2.1", 0);
        final NetReader narrow = new NetReader(100);

        assertThrows(IllegalArgumentException.class, () -> clientEnd.send(full, address));
        assertThrows(IllegalArgumentException.class, () -> clientEnd.send(null, address));
        assertThrows(IllegalArgumentException.class, () -> clientEnd.send(small, null));
        assertThrows(IllegalArgumentException.class, () -> clientEnd.send(small, noPort));
        assertThrows(IllegalArgumentException.class, () -> clientEnd.poll(null));
        assertThrows(IllegalArgumentException.class, () -> clientEnd.poll(narrow));
    }

    /**
     * The transports refuse missing arguments, and a transport whose datagrams are too small for a session.
     */
    @Test
    void testConstructors()
    {
        final HostVerifier verifier = (from, print) -> true;
        final Transport small = network.open(0, 540);
        final Transport least = network.open(0, 541);

        assertEquals(UdpTransport.LOWEST_MAX_PAYLOAD, new SecureTransport(least, verifier, clock).getMaxPayload());
        assertThrows(IllegalArgumentException.class, () -> new SecureTransport(small, verifier, clock));
        assertThrows(IllegalArgumentException.class, () -> new SecureTransport(null, verifier, clock));
        assertThrows(IllegalArgumentException.class, () -> new SecureTransport(least, null, clock));
        assertThrows(IllegalArgumentException.class, () -> new SecureTransport(least, verifier, null));
        assertThrows(IllegalArgumentException.class, () -> new SecureServerTransport(least, null, clock));
        assertThrows(IllegalArgumentException.class, () -> new SecureServerTransport(least, key, null));
    }

    /**
     * A session over real sockets of this machine: the join, then the leave the server hears.
     */
    @Test
    void testUdp()
    {
        final List<DisconnectReason> left = new ArrayList<>();
        final Transport below = UdpTransport.open(NetAddress.parse("127.0.0.1", 0), SIZE);
        try (NetworkServer server = new NetworkServer(new ServerConfig("Server", GAME, 1),
                                                      new SecureServerTransport(below, key, clock),
                                                      clock))
        {
            final Transport away = UdpTransport.open(NetAddress.parse("127.0.0.1", 0), SIZE);
            final HostVerifier known = HostVerifier.trusting(key.getFingerprint());
            final ClientConfig config = new ClientConfig(below.getLocalAddress(), PLAYER, GAME, 1);
            server.addPlayerListener(new PlayerListener()
            {
                @Override
                public void onPlayerLeft(PlayerInfo player, DisconnectReason reason, String text)
                {
                    left.add(reason);
                }
            });
            try (NetworkClient client = new NetworkClient(config, new SecureTransport(away, known, clock), clock))
            {
                client.connect();
                for (int i = 0; i < 600 && server.getConnectionCount() == 0; i++)
                {
                    pause();
                    run(1, server, client);
                }
                run(2, server, client);
                assertEquals(ConnectionState.CONNECTED, client.getState());
            }
            for (int i = 0; i < 600 && left.isEmpty(); i++)
            {
                pause();
                now += STEP;
                server.update();
            }
        }
        assertEquals(List.of(DisconnectReason.QUIT), left);
    }

    /**
     * Lets the sockets deliver.
     */
    private static void pause()
    {
        LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(1L));
    }
}
