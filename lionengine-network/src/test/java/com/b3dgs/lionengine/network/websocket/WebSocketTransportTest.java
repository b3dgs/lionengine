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
package com.b3dgs.lionengine.network.websocket;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

import javax.net.ServerSocketFactory;
import javax.net.ssl.SSLContext;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.Delivery;
import com.b3dgs.lionengine.network.MessageCodec;
import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkException;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Test {@link WebSocketTransport} and {@link WebSocketServerTransport} on the loopback: whole sessions, plain and
 * encrypted, then what a client that follows no rule cannot do (REQ-NET-021, ADR-0580).
 */
final class WebSocketTransportTest
{
    /** Longest wait, in nanoseconds. */
    private static final long WAIT = 20_000_000_000L;
    /** Pause between two updates, in nanoseconds. */
    private static final long PAUSE = 500_000L;
    /** Loopback address. */
    private static final String LOOPBACK = "127.0.0.1";
    /** Id of the game. */
    private static final String GAME = "test:web";
    /** Largest payload of the test. */
    private static final int PAYLOAD = UdpTransport.DEFAULT_MAX_PAYLOAD;
    /** Longest text. */
    private static final int MAX_TEXT = 8000;
    /** Request of a client. */
    private static final String REQUEST = """
        GET /game HTTP/1.1\r
        Host: a\r
        upgrade: WebSocket\r
        Connection: keep-alive\r
        Connection: Upgrade\r
        Sec-WebSocket-Version: 13\r
        """;
    /** Key of the example of the protocol. */
    private static final String KEY = "Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\n";
    /** A text. */
    private static final MessageType<String> TEXT = new MessageType<>("test:text", Delivery.RELIABLE, new Codec());

    /**
     * Codec of a text.
     */
    private static final class Codec implements MessageCodec<String>
    {
        @Override
        public void write(NetWriter writer, String message)
        {
            writer.writeString(message, MAX_TEXT);
        }

        @Override
        public String read(NetReader reader)
        {
            return reader.readString(MAX_TEXT);
        }
    }

    /** What to close. */
    private final List<AutoCloseable> opened = new ArrayList<>();
    /** The time added to the clock, in nanoseconds. */
    private long skipped;
    /** The time that stands still, {@code 0} while it goes on. */
    private long frozen;
    /** The time. */
    private final Clock clock = () -> frozen == 0L ? System.nanoTime() + skipped : frozen;
    /** The reader. */
    private final NetReader reader = new NetReader(PAYLOAD);

    /**
     * Closes everything.
     *
     * @throws Exception If impossible.
     */
    @AfterEach
    void close() throws Exception
    {
        for (int i = opened.size() - 1; i >= 0; i--)
        {
            opened.get(i).close();
        }
    }

    /**
     * Closes something after the test.
     *
     * @param <T> Its type.
     * @param closeable What to close.
     * @return The same.
     */
    private <T extends AutoCloseable> T keep(T closeable)
    {
        opened.add(closeable);
        return closeable;
    }

    /**
     * Opens a server on the loopback.
     *
     * @return The transport.
     */
    private WebSocketServerTransport listen()
    {
        return keep(WebSocketServerTransport.open(NetAddress.parse(LOOPBACK, 0), PAYLOAD, clock));
    }

    /**
     * Makes a client.
     *
     * @param port The port of the server.
     * @return The transport.
     */
    private WebSocketTransport client(int port)
    {
        return keep(new WebSocketTransport(new SocketWebSockets(new TestWorkers()),
                                           new WebSocketConfig("ws://" + LOOPBACK + ":" + port + "/game"),
                                           PAYLOAD,
                                           clock));
    }

    /**
     * Repeats until a condition.
     *
     * @param action The action.
     * @param condition The condition.
     */
    private static void await(Runnable action, BooleanSupplier condition)
    {
        final long start = System.nanoTime();
        while (!condition.getAsBoolean())
        {
            assertTrue(System.nanoTime() - start < WAIT, "Too long");
            action.run();
            LockSupport.parkNanos(PAUSE);
        }
    }

    /**
     * Polls until a datagram arrives.
     *
     * @param transport The transport.
     * @param others Those that poll too, for their connections to go on.
     * @return The sender.
     */
    private NetAddress receive(Transport transport, Transport... others)
    {
        final NetAddress[] sender = new NetAddress[1];
        final NetReader ignored = new NetReader(PAYLOAD);
        await(() ->
        {
            for (final Transport other : others)
            {
                other.poll(ignored);
            }
            sender[0] = transport.poll(reader);
        }, () -> sender[0] != null);
        return sender[0];
    }

    /**
     * Makes a datagram.
     *
     * @param value Its value.
     * @return The datagram.
     */
    private static NetWriter datagram(int value)
    {
        final NetWriter writer = new NetWriter(UdpTransport.HIGHEST_MAX_PAYLOAD);
        writer.writeInt(value);
        return writer;
    }

    /**
     * Connects a client that writes its bytes itself.
     *
     * @param server The server.
     * @param text What it sends first.
     * @return The channel, blocking.
     * @throws IOException If impossible.
     */
    private SocketChannel raw(Transport server, String text) throws IOException
    {
        skipped += WebSocketServerTransport.ACCEPT_PERIOD;
        final SocketChannel channel = keep(SocketChannel.open(new InetSocketAddress(LOOPBACK,
                                                                                    server.getLocalAddress().getPort())));
        channel.write(ByteBuffer.wrap(text.getBytes(StandardCharsets.ISO_8859_1)));
        return channel;
    }

    /**
     * Makes a masked frame.
     *
     * @param first The flags and the kind.
     * @param content The content, 125 bytes at most.
     * @return The bytes.
     */
    private static ByteBuffer frame(int first, int... content)
    {
        final int[] mask =
        {
            0x81, 2, 0xF3, 4
        };
        final ByteBuffer frame = ByteBuffer.allocate(6 + content.length);
        frame.put((byte) first).put((byte) (0x80 | content.length));
        for (final int value : mask)
        {
            frame.put((byte) value);
        }
        for (int i = 0; i < content.length; i++)
        {
            frame.put((byte) (content[i] ^ mask[i % 4]));
        }
        return frame.flip();
    }

    /**
     * Reads all a server sends until it ends the connection.
     *
     * @param server The server, polled meanwhile.
     * @param channel The channel.
     * @return The bytes, a character each.
     * @throws IOException If impossible.
     */
    private String readAll(Transport server, SocketChannel channel) throws IOException
    {
        channel.configureBlocking(false);
        final ByteBuffer buffer = ByteBuffer.allocate(4096);
        final long start = System.nanoTime();
        int read = 0;
        while (read >= 0)
        {
            assertTrue(System.nanoTime() - start < WAIT, "Not closed");
            assertNull(server.poll(reader));
            LockSupport.parkNanos(PAUSE);
            read = channel.read(buffer);
        }
        return new String(buffer.array(), 0, buffer.position(), StandardCharsets.ISO_8859_1);
    }

    /**
     * Plays a session: a join, texts of one and of several datagrams both ways, a leave.
     *
     * @param web The transport of the server over WebSocket.
     * @param client The transport of the client.
     */
    private void playSession(Transport web, Transport client)
    {
        final NetworkServer server = keep(new NetworkServer(new ServerConfig("Web", GAME, 1).withMessageTypes(TEXT),
                                                            UdpTransport.open(NetAddress.parse(LOOPBACK, 0), PAYLOAD),
                                                            clock));
        server.addTransport(web);
        final NetworkClient player = keep(new NetworkClient(new ClientConfig(WebSocketTransport.SERVER, "Ann", GAME, 1)
                                                                                                                       .withMessageTypes(TEXT),
                                                            client,
                                                            clock));
        final List<String> heard = new ArrayList<>();
        server.addMessageListener(TEXT, (sender, text) ->
        {
            heard.add(text);
            server.send(sender, TEXT, text + "!");
        });
        player.addMessageListener(TEXT, (sender, text) -> heard.add(text));
        final Runnable update = () ->
        {
            server.update();
            player.update();
        };
        player.connect();
        await(update, () -> player.getState() == ConnectionState.CONNECTED);
        final String large = "x".repeat(MAX_TEXT - 1);
        player.send(TEXT, "hello");
        player.send(TEXT, large);
        await(update, () -> heard.size() == 4);
        player.disconnect();
        await(server::update, () -> server.getConnectionCount() == 0);

        assertTrue(heard.containsAll(List.of("hello", "hello!", large, large + "!")));
        assertEquals(0, web.getSendFailures());
        assertEquals(0, client.getSendFailures());
        assertEquals(0, web.getOversizedDrops());
    }

    /**
     * A session runs over WebSocket beside UDP.
     */
    @Test
    void testSession()
    {
        final WebSocketServerTransport web = listen();
        playSession(web, client(web.getLocalAddress().getPort()));
    }

    /**
     * A session runs encrypted.
     *
     * @param folder The folder of the certificate.
     * @throws Exception If impossible.
     */
    @Test
    void testSessionEncrypted(@TempDir Path folder) throws Exception
    {
        final SSLContext context = TestCertificate.create(folder);
        final TestWorkers workers = new TestWorkers();
        final WebSocketServerTransport web = WebSocketServerTransport.openSecure(NetAddress.parse(LOOPBACK, 0),
                                                                                 PAYLOAD,
                                                                                 clock,
                                                                                 context,
                                                                                 workers);
        final String url = "wss://localhost:" + web.getLocalAddress().getPort();
        final WebSocketTransport client = new WebSocketTransport(new SocketWebSockets(workers, context),
                                                                 new WebSocketConfig(url),
                                                                 PAYLOAD,
                                                                 clock);
        playSession(web, client);
    }

    /**
     * Datagrams sent before the opening arrive in order from one sender instance, which can be answered; the peers have
     * a name of their own.
     */
    @Test
    void testExchange()
    {
        final WebSocketServerTransport server = listen();
        final WebSocketTransport client = client(server.getLocalAddress().getPort());
        for (int i = 0; i < WebSocketTransport.MAX_WAITING + 1; i++)
        {
            client.send(datagram(i), WebSocketTransport.SERVER);
        }
        client.send(datagram(-1), client.getLocalAddress());
        assertEquals(1, client.getSendFailures());

        final NetAddress sender = receive(server, client);
        assertEquals(LOOPBACK, sender.getHost());
        assertNotEquals(0, sender.getPort());
        for (int i = 0; i < WebSocketTransport.MAX_WAITING; i++)
        {
            assertEquals(i, reader.readInt());
            if (i < WebSocketTransport.MAX_WAITING - 1)
            {
                assertSame(sender, receive(server, client));
            }
        }
        server.send(datagram(5), sender);
        server.send(datagram(6), NetAddress.parse(LOOPBACK, 9));
        assertEquals(WebSocketTransport.SERVER, receive(client));
        assertEquals(5, reader.readInt());
        assertNull(client.poll(reader));
        assertEquals(0, server.getSendFailures());
        assertEquals(PAYLOAD, client.getMaxPayload());
        assertEquals(PAYLOAD, server.getMaxPayload());
    }

    /**
     * A datagram larger than the maximum of its receiver is dropped and counted, on both sides.
     */
    @Test
    void testOversized()
    {
        final WebSocketServerTransport server = listen();
        final int large = UdpTransport.HIGHEST_MAX_PAYLOAD;
        final String url = "ws://" + LOOPBACK + ":" + server.getLocalAddress().getPort();
        final WebSocketTransport client = keep(new WebSocketTransport(new SocketWebSockets(new TestWorkers()),
                                                                      new WebSocketConfig(url),
                                                                      large,
                                                                      clock));
        final NetWriter whole = datagram(1);
        whole.writeBytes(new byte[large - Integer.BYTES], 0, large - Integer.BYTES);
        client.send(whole, WebSocketTransport.SERVER);
        client.send(datagram(2), WebSocketTransport.SERVER);
        final NetReader ignored = new NetReader(large);
        final NetAddress[] sender = new NetAddress[1];
        await(() ->
        {
            client.poll(ignored);
            sender[0] = server.poll(reader);
        }, () -> sender[0] != null);

        assertEquals(2, reader.readInt());
        assertEquals(1, server.getOversizedDrops());
        assertThrows(IllegalArgumentException.class, () -> server.send(whole, sender[0]));
        client.close();
        await(() -> server.poll(reader), () -> server.getConnectionCount() == 0);
        assertEquals(1, server.getOversizedDrops());
    }

    /**
     * A client drops a message larger than its maximum, and a text.
     *
     * @throws Exception If the server failed.
     */
    @Test
    void testClientDrops() throws Exception
    {
        final ServerStub stub = keep(new ServerStub(ServerSocketFactory.getDefault(), server ->
        {
            server.accept("");
            server.read(Opcode.BINARY);
            server.frame(0x82, new byte[PAYLOAD + 1]);
            server.frame(0x81, new byte[]{'a'});
            server.frame(0x82, new byte[]{0, 0, 0, 9});
            server.read(Opcode.BINARY);
        }));
        final WebSocketTransport client = client(stub.getPort());
        client.send(datagram(1), WebSocketTransport.SERVER);
        assertEquals(WebSocketTransport.SERVER, receive(client));
        assertEquals(9, reader.readInt());
        assertEquals(1, client.getOversizedDrops());
        client.send(datagram(1), WebSocketTransport.SERVER);
        stub.join();
    }

    /**
     * A connection lost is opened again by a datagram, 1 s later.
     */
    @Test
    void testOpenedAgain()
    {
        final WebSocketServerTransport first = listen();
        final int port = first.getLocalAddress().getPort();
        final WebSocketTransport client = client(port);
        client.send(datagram(1), WebSocketTransport.SERVER);
        final NetAddress before = receive(first, client);
        first.close();
        first.close();
        assertThrows(IllegalStateException.class, () -> first.poll(reader));
        final WebSocketServerTransport second = keep(WebSocketServerTransport.open(port, PAYLOAD, clock));
        await(() ->
        {
            client.send(datagram(2), WebSocketTransport.SERVER);
            client.poll(reader);
        }, () -> client.getSocket() == null);
        client.send(datagram(3), WebSocketTransport.SERVER);
        assertNull(client.getSocket());

        skipped += 1_100_000_000L;
        client.send(datagram(4), WebSocketTransport.SERVER);
        assertNotEquals(before, receive(second, client));
        assertEquals(4, reader.readInt());
    }

    /**
     * What is no request of a WebSocket is answered so, or closed.
     *
     * @param request The request.
     * @throws IOException If impossible.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "GET / HTTP/1.1\r\nHost: a\r\n\r\n",
        REQUEST + "\r\n",
        REQUEST + "Sec-WebSocket-Key: short\r\n\r\n",
        "POST" + REQUEST + KEY + "\r\n",
        "GET / HTTP/1.1\r\nUpgrade: websocket\r\nConnection: close\r\nSec-WebSocket-Version: 13\r\n" + KEY + "\r\n",
        "GET / HTTP/1.1\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Version: 8\r\n" + KEY + "\r\n"
    })
    void testRequestRefused(String request) throws IOException
    {
        final WebSocketServerTransport server = listen();
        final String answer = readAll(server, raw(server, request));
        assertTrue(answer.startsWith("HTTP/1.1 426 Upgrade Required\r\n"), answer);
        assertTrue(answer.endsWith("\r\n\r\nWebSocket only"), answer);
        assertEquals(0, server.getConnectionCount());
    }

    /**
     * What is no HTTP request is closed without an answer.
     *
     * @throws IOException If impossible.
     */
    @Test
    void testNoRequest() throws IOException
    {
        final WebSocketServerTransport server = listen();
        assertEquals("", readAll(server, raw(server, "\r\nnothing\r\n\r\n")));
        assertNotNull(server.getFailure());
        final SocketChannel ended = raw(server, "GET");
        ended.shutdownOutput();
        assertEquals("", readAll(server, ended));
    }

    /**
     * A question is answered, a goodbye too, and a frame that breaks the protocol ends the connection with its code.
     *
     * @throws IOException If impossible.
     */
    @Test
    void testFrames() throws IOException
    {
        assertAnswer("\u008A\u0001\u0007\u0088\u0002\u0003\u00E8", frame(0x89, 7), frame(0x8A), frame(0x88, 3, 0xE8, 'a'));
        assertAnswer("\u0088\u0000", frame(0x88));
        assertAnswer("\u0088\u0002\u0003\u00EB", frame(0x81, 'a'));
        assertAnswer("\u0088\u0002\u0003\u00EA", ByteBuffer.wrap(new byte[]{(byte) 0x82, 1, 0, 0, 0, 0}));
        final ByteBuffer huge = ByteBuffer.allocate(14);
        huge.put((byte) 0x82).put((byte) 0xFF).putLong(65_537L).putInt(0).flip();
        assertAnswer("\u0088\u0002\u0003\u00F1", huge);
    }

    /**
     * Sends frames and checks all the server answers after its acceptance.
     *
     * @param expected The bytes expected, a character each.
     * @param frames The frames.
     * @throws IOException If impossible.
     */
    private void assertAnswer(String expected, ByteBuffer... frames) throws IOException
    {
        final WebSocketServerTransport server = listen();
        final SocketChannel channel = raw(server, REQUEST + KEY + "\r\n");
        for (final ByteBuffer frame : frames)
        {
            channel.write(frame);
        }
        final String answer = readAll(server, channel);
        final int end = answer.indexOf("\r\n\r\n") + 4;
        assertTrue(answer.substring(0, end).contains("Sec-WebSocket-Accept: s3pPLMBiTxaQ9kYGzzhZRbK+xOo=\r\n"), answer);
        assertArrayEquals(expected.toCharArray(), answer.substring(end).toCharArray());
    }

    /**
     * A client that sends no request, then one that is silent, are closed.
     *
     * @throws IOException If impossible.
     */
    @Test
    void testSilence() throws IOException
    {
        final WebSocketServerTransport server = listen();
        final SocketChannel slow = raw(server, "GET");
        await(() -> server.poll(reader), () -> server.getConnectionCount() == 1);
        skipped += WebSocketPeer.OPENING + 1L;
        assertEquals("", readAll(server, slow));

        final SocketChannel silent = raw(server, REQUEST + KEY + "\r\n");
        silent.write(frame(0x82, 1));
        assertNotNull(receive(server));
        skipped += WebSocketPeer.SILENCE - WAIT;
        assertNull(server.poll(reader));
        assertEquals(1, server.getConnectionCount());
        skipped += WAIT + 1L;
        assertTrue(readAll(server, silent).startsWith("HTTP/1.1 101"));
    }

    /**
     * A new connection takes the place of the oldest that was never used; when all are, it is closed.
     *
     * @throws IOException If impossible.
     */
    @Test
    void testBounds() throws IOException
    {
        final WebSocketServerTransport server = listen();
        final SocketChannel unused = raw(server, REQUEST + KEY + "\r\n");
        await(() -> server.poll(reader), () -> server.getConnectionCount() == 1);
        for (int i = 0; i < WebSocketServerTransport.MAX_CONNECTIONS; i++)
        {
            raw(server, REQUEST + KEY + "\r\n").write(frame(0x82, i));
            assertNotNull(receive(server));
        }
        assertEquals(WebSocketServerTransport.MAX_CONNECTIONS, server.getConnectionCount());
        assertTrue(readAll(server, unused).startsWith("HTTP/1.1 101"));

        final SocketChannel refused = raw(server, "");
        assertEquals("", readAll(server, refused));
        assertEquals(WebSocketServerTransport.MAX_CONNECTIONS, server.getConnectionCount());
    }

    /**
     * What a client does not read is not kept beyond a limit.
     *
     * @throws IOException If impossible.
     */
    @Test
    void testFull() throws IOException
    {
        final WebSocketServerTransport server = listen();
        final SocketChannel channel = raw(server, REQUEST + KEY + "\r\n");
        channel.write(frame(0x82, 1));
        final NetAddress sender = receive(server);
        final NetWriter whole = new NetWriter(PAYLOAD);
        whole.writeBytes(new byte[PAYLOAD], 0, PAYLOAD);
        for (int i = 0; i < 100_000 && server.getSendFailures() == 0; i++)
        {
            server.send(whole, sender);
        }
        assertEquals(1, server.getSendFailures());
        assertEquals(1, server.getConnectionCount());
        // A question without room for its answer is left without one.
        channel.write(frame(0x89, 1));
        channel.write(frame(0x82, 3));
        assertNotNull(receive(server));
        assertEquals(3, reader.readByte());
    }

    /**
     * In steady state the server allocates nothing for a datagram received and one sent.
     *
     * @throws IOException If impossible.
     */
    @Test
    void testAllocation() throws IOException
    {
        final WebSocketServerTransport server = listen();
        final SocketChannel channel = raw(server, REQUEST + KEY + "\r\n");
        final ByteBuffer sent = frame(0x82, 1, 2, 3, 4, 5, 6, 7, 8);
        final ByteBuffer read = ByteBuffer.allocateDirect(4096);
        final NetWriter answer = datagram(7);
        channel.write(sent);
        final NetAddress sender = receive(server);
        assertTrue(channel.read(read) > 0);
        // The time stops: no look for a new connection.
        frozen = clock.nanoTime();
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 2000; i++)
            {
                exchange(server, channel, sent, read, answer, sender);
            }
        }, 1024L);

        assertTrue(allocated <= 1024L, "Allocated " + allocated);
    }

    /**
     * Sends a frame, polls it, answers and reads the answer.
     *
     * @param server The server.
     * @param channel The channel of the client.
     * @param sent The frame.
     * @param read The buffer of the answer.
     * @param answer The answer.
     * @param sender The address of the client.
     */
    private void exchange(Transport server,
                          SocketChannel channel,
                          ByteBuffer sent,
                          ByteBuffer read,
                          NetWriter answer,
                          NetAddress sender)
    {
        try
        {
            sent.rewind();
            channel.write(sent);
            NetAddress from = null;
            while (from == null)
            {
                from = server.poll(reader);
            }
            server.send(answer, sender);
            read.clear();
            channel.read(read);
        }
        catch (final IOException exception)
        {
            throw new IllegalStateException(exception);
        }
    }

    /**
     * The arguments are checked, a port in use is refused, and a transport closed refuses its use.
     */
    @Test
    void testArguments()
    {
        final WebSockets sockets = new SocketWebSockets(new TestWorkers());
        final WebSocketConfig config = new WebSocketConfig("ws://a");
        final WebSocketConfig protocols = config.withProtocols(List.of("a"));
        assertThrows(IllegalArgumentException.class, () -> new WebSocketTransport(null, config, PAYLOAD, clock));
        assertThrows(IllegalArgumentException.class, () -> new WebSocketTransport(sockets, null, PAYLOAD, clock));
        assertThrows(IllegalArgumentException.class, () -> new WebSocketTransport(sockets, config, 511, clock));
        assertThrows(IllegalArgumentException.class, () -> new WebSocketTransport(sockets, config, 1473, clock));
        assertThrows(IllegalArgumentException.class, () -> new WebSocketTransport(sockets, config, PAYLOAD, null));
        assertThrows(IllegalArgumentException.class, () -> new WebSocketTransport(sockets, protocols, PAYLOAD, clock));
        assertThrows(IllegalArgumentException.class, () -> WebSocketServerTransport.open(80, PAYLOAD, clock));
        assertThrows(IllegalArgumentException.class, () -> WebSocketServerTransport.open(0, 1, clock));
        assertThrows(IllegalArgumentException.class, () -> WebSocketServerTransport.open(0, PAYLOAD, null));
        assertThrows(IllegalArgumentException.class, () -> WebSocketServerTransport.open(null, PAYLOAD, clock));
        final NetAddress used = listen().getLocalAddress();
        assertThrows(NetworkException.class, () -> WebSocketServerTransport.open(used, PAYLOAD, clock));

        final WebSocketTransport client = client(used.getPort());
        final NetWriter writer = datagram(1);
        final NetReader small = new NetReader(PAYLOAD - 1);
        final NetAddress zero = NetAddress.parse(LOOPBACK, 0);
        assertThrows(IllegalArgumentException.class, () -> client.send(null, WebSocketTransport.SERVER));
        assertThrows(IllegalArgumentException.class, () -> client.send(writer, null));
        assertThrows(IllegalArgumentException.class, () -> client.send(writer, zero));
        assertThrows(IllegalArgumentException.class, () -> client.poll(small));
        assertNull(client.poll(reader));
        assertNull(client.getSocket());
        client.close();
        client.close();
        assertThrows(IllegalStateException.class, () -> client.send(writer, WebSocketTransport.SERVER));
        assertThrows(IllegalStateException.class, () -> client.poll(reader));
        assertNotEquals(WebSocketTransport.SERVER, client.getLocalAddress());
    }
}
