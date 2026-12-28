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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

import javax.net.ServerSocketFactory;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.FakeWorkerPool;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.WorkerTask;

/**
 * Test {@link SocketWebSockets} against a scripted server on the loopback (REQ-NET-020, ADR-0561).
 */
final class SocketWebSocketTest
{
    /** A text of one character out of ASCII. */
    private static final String TEXT = "h\u00e9";
    /** Longest wait, in nanoseconds. */
    private static final long WAIT = 20_000_000_000L;
    /** Pause between two updates, in nanoseconds. */
    private static final long PAUSE = 1_000_000L;

    /**
     * Pool that starts a thread per task.
     */
    private static final class Threads implements WorkerPool
    {
        @Override
        public void submit(WorkerTask task)
        {
            final Thread thread = new Thread(task::execute);
            thread.setDaemon(true);
            thread.start();
        }

        @Override
        public int getWorkerCount()
        {
            return 1;
        }
    }

    /** What the listener heard. */
    private final List<String> events = new ArrayList<>();
    /** The size of the last binary message. */
    private int binarySize;
    /** What the listener does at the opening. */
    private Runnable onOpen = () ->
    {
        // Nothing.
    };
    /** The time added to the clock, in nanoseconds. */
    private long skipped;
    /** The server. */
    private ServerStub server;
    /** The connection. */
    private WebSocket socket;

    /**
     * Listener that writes what it hears.
     */
    private final class Recorder implements WebSocketListener
    {
        @Override
        public void onOpen()
        {
            events.add("open");
            onOpen.run();
        }

        @Override
        public void onText(String text)
        {
            events.add(text.length() > 100 ? "text of " + text.length() : text);
        }

        @Override
        public void onBinary(byte[] data)
        {
            binarySize = data.length;
            events.add("binary");
        }

        @Override
        public void onClosed(int code, String reason)
        {
            events.add("closed " + code + (code == WebSocket.LOST ? "" : " " + reason));
        }
    }

    /**
     * Releases everything.
     *
     * @throws IOException If impossible.
     */
    @AfterEach
    void close() throws IOException
    {
        if (socket != null)
        {
            socket.close();
        }
        if (server != null)
        {
            server.close();
        }
    }

    /**
     * Opens a connection.
     *
     * @param config The configuration.
     * @param workers The workers.
     */
    private void open(WebSocketConfig config, WorkerPool workers)
    {
        socket = new SocketWebSockets(workers, null, () -> System.nanoTime() + skipped).open(config, new Recorder());
        assertEquals(WebSocketState.CONNECTING, socket.getState());
    }

    /**
     * Starts a server and connects to it.
     *
     * @param script The script of the server.
     * @throws IOException If impossible.
     */
    private void open(ServerStub.Script script) throws IOException
    {
        server = new ServerStub(ServerSocketFactory.getDefault(), script);
        open(new WebSocketConfig("ws://127.0.0.1:" + server.getPort() + "/a?b=c").withMaxMessage(200_000),
             new FakeWorkerPool(0));
    }

    /**
     * Updates until a condition.
     *
     * @param condition The condition.
     */
    private void await(BooleanSupplier condition)
    {
        final long start = System.nanoTime();
        while (!condition.getAsBoolean())
        {
            assertTrue(System.nanoTime() - start < WAIT, () -> "Heard only " + events);
            socket.update();
            LockSupport.parkNanos(PAUSE);
        }
    }

    /**
     * Updates until the end.
     */
    private void awaitClosed()
    {
        await(() -> socket.getState() == WebSocketState.CLOSED);
    }

    /**
     * A server that does something wrong once accepted ends the connection.
     *
     * @param script What it does.
     * @param code The code the listener and the server get.
     * @throws Exception If the server failed.
     */
    private void assertEnded(ServerStub.Script script, int code) throws Exception
    {
        events.clear();
        open(stub ->
        {
            stub.accept("");
            script.play(stub);
            final byte[] goodbye = stub.read(Opcode.CLOSE);
            assertArrayEquals(Goodbye.encode(code), goodbye);
        });
        awaitClosed();
        server.join();
        close();
        assertEquals("closed " + code, events.get(events.size() - 1).substring(0, 11));
    }

    /**
     * Texts and binary messages of every length go both ways, the parts of a message are gathered, a question is
     * answered in the middle, and the server leaves.
     *
     * @throws Exception If the server failed.
     */
    @Test
    void testMessages() throws Exception
    {
        final byte[] medium = "m".repeat(300).getBytes(StandardCharsets.UTF_8);
        open(stub ->
        {
            stub.accept("");
            stub.frame(0x81, new byte[0]);
            stub.frame(0x01, "a".getBytes(StandardCharsets.UTF_8));
            stub.frame(0x89, new byte[]{7});
            stub.frame(0x80, "b".getBytes(StandardCharsets.UTF_8));
            stub.frame(0x81, medium);
            stub.frame(0x82, new byte[150_000]);
            assertArrayEquals(TEXT.getBytes(StandardCharsets.UTF_8), stub.read(Opcode.TEXT));
            assertArrayEquals(new byte[]{2, 3}, stub.read(Opcode.BINARY));
            assertEquals(1000, stub.read(Opcode.BINARY).length);
            assertEquals(3_000_000, stub.read(Opcode.BINARY).length);
            assertArrayEquals(new byte[]{7}, stub.read(Opcode.PONG));
            stub.frame(0x88, new byte[]{0x0F, (byte) 0xA0, 'b', 'y', 'e'});
            assertArrayEquals(new byte[]{0x0F, (byte) 0xA0}, stub.read(Opcode.CLOSE));
            stub.readEnd();
        });
        assertFalse(socket.send(TEXT));
        onOpen = () ->
        {
            assertTrue(socket.send(TEXT));
            assertTrue(socket.send(new byte[]{1, 2, 3, 4}, 1, 2));
            assertTrue(socket.send(new byte[1000], 0, 1000));
            assertTrue(socket.send(new byte[3_000_000], 0, 3_000_000));
            assertTrue(socket.getBuffered() > 3_001_000);
            assertFalse(socket.send(new byte[WebSocket.MAX_BUFFERED], 0, WebSocket.MAX_BUFFERED));
        };
        awaitClosed();
        server.join();

        assertEquals(List.of("open", "", "ab", "text of 300", "binary", "closed 4000 bye"), events);
        assertEquals(150_000, binarySize);
        assertFalse(socket.send(TEXT));
        socket.close(WebSocket.NORMAL, "");
        socket.update();
        assertEquals(6, events.size());
        assertTrue(server.getRequest().startsWith("GET /a?b=c HTTP/1.1\r\nHost: 127.0.0.1:" + server.getPort()));
        assertFalse(server.getRequest().contains("Protocol"));
    }

    /**
     * The game leaves: what it sent goes first, what the server still sends is heard, then its answer.
     *
     * @throws Exception If the server failed.
     */
    @Test
    void testLeave() throws Exception
    {
        open(stub ->
        {
            stub.accept("");
            stub.read(Opcode.TEXT);
            assertArrayEquals(new byte[]{0x03, (byte) 0xE8, 'o', 'k'}, stub.read(Opcode.CLOSE));
            stub.frame(0x81, new byte[]{'z'});
            stub.frame(0x88, new byte[0]);
            stub.readEnd();
        });
        onOpen = () ->
        {
            socket.send(TEXT);
            socket.close(WebSocket.NORMAL, "ok");
            assertEquals(WebSocketState.CLOSING, socket.getState());
            assertFalse(socket.send(TEXT));
        };
        awaitClosed();
        server.join();

        assertEquals(List.of("open", "z", "closed 1005 "), events);
    }

    /**
     * The protocol of the server is one of those proposed.
     *
     * @throws Exception If the server failed.
     */
    @Test
    void testProtocol() throws Exception
    {
        server = new ServerStub(ServerSocketFactory.getDefault(), stub ->
        {
            stub.accept("Sec-WebSocket-Protocol: b\r\n");
            stub.readEnd();
        });
        open(new WebSocketConfig("ws://localhost:" + server.getPort()).withProtocols(List.of("a", "b")), new Threads());
        assertEquals("", socket.getProtocol());
        await(() -> socket.getState() == WebSocketState.OPEN);

        assertEquals("b", socket.getProtocol());
        assertEquals("a, b", server.getHeader("Sec-WebSocket-Protocol"));
        assertTrue(server.getRequest().startsWith("GET / HTTP"));
        socket.close();
        server.join();
        socket.update();
        assertEquals(List.of("open"), events);
    }

    /**
     * A server that does not follow the protocol is told so and left.
     *
     * @throws Exception If the server failed.
     */
    @Test
    void testFaults() throws Exception
    {
        assertEnded(stub -> stub.write(0xC1, 0), WebSocket.PROTOCOL_ERROR);
        assertEnded(stub -> stub.write(0x81, 0x80, 0, 0, 0, 0), WebSocket.PROTOCOL_ERROR);
        assertEnded(stub -> stub.write(0x80, 0), WebSocket.PROTOCOL_ERROR);
        assertEnded(stub -> stub.write(0x01, 0, 0x81, 0), WebSocket.PROTOCOL_ERROR);
        assertEnded(stub -> stub.write(0x83, 0), WebSocket.PROTOCOL_ERROR);
        assertEnded(stub -> stub.write(0x8B, 0), WebSocket.PROTOCOL_ERROR);
        assertEnded(stub -> stub.write(0x09, 0), WebSocket.PROTOCOL_ERROR);
        assertEnded(stub -> stub.write(0x89, 126, 0, 126), WebSocket.PROTOCOL_ERROR);
        assertEnded(stub -> stub.write(0x82, 127, 0xFF, 0, 0, 0, 0, 0, 0, 0), WebSocket.PROTOCOL_ERROR);
        assertEnded(stub -> stub.write(0x88, 1, 3), WebSocket.PROTOCOL_ERROR);
        assertEnded(stub -> stub.write(0x88, 2, 3, 0xED), WebSocket.PROTOCOL_ERROR);
        assertEnded(stub -> stub.write(0x81, 1, 0xC3), WebSocket.INVALID_DATA);
        assertEnded(stub -> stub.write(0x88, 3, 3, 0xE8, 0xC3), WebSocket.INVALID_DATA);
        assertEnded(stub -> stub.write(0x82, 127, 0, 0, 0, 0, 0, 3, 13, 65), WebSocket.TOO_LARGE);
    }

    /**
     * A server that does not accept is never open.
     *
     * @throws Exception If the server failed.
     */
    @Test
    void testRefused() throws Exception
    {
        final String accepted = "HTTP/1.1 101 OK\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n";
        final List<String> answers = List.of("HTTP/1.1 403 Forbidden\r\n\r\n",
                                             accepted + "\r\n",
                                             accepted + "Sec-WebSocket-Accept: wrong\r\n\r\n",
                                             "HTTP/1.1 101 OK\r\nUpgrade: h2c\r\nConnection: Upgrade\r\n\r\n",
                                             "HTTP/1.1 101 OK\r\nUpgrade: websocket\r\n\r\n",
                                             "HTTP/1.1 101 OK\r\nnothing\r\n\r\n",
                                             "HTTP/1.1 101",
                                             "x".repeat(Handshake.MAX_ANSWER + 1));
        for (final String answer : answers)
        {
            open(stub ->
            {
                stub.readRequest();
                stub.write(answer);
            });
            awaitClosed();
            close();
        }
        for (final String header : List.of("Sec-WebSocket-Protocol: x\r\n", "Sec-WebSocket-Extensions: y\r\n"))
        {
            open(stub -> stub.accept(header));
            awaitClosed();
            close();
        }
        assertEquals(10, events.size());
        assertEquals(List.of("closed 1006"), events.stream().distinct().toList());
    }

    /**
     * An unknown host, a port nobody listens on and a server that hangs up are told.
     *
     * @throws Exception If the server failed.
     */
    @Test
    void testLost() throws Exception
    {
        open(new WebSocketConfig("ws://unknown.invalid/"), new Threads());
        awaitClosed();
        final int port;
        try (ServerSocket free = new ServerSocket(0, 1, InetAddress.getLoopbackAddress()))
        {
            port = free.getLocalPort();
        }
        open(new WebSocketConfig("ws://127.0.0.1:" + port), new Threads());
        awaitClosed();
        open(stub -> stub.accept(""));
        awaitClosed();

        assertEquals(List.of("closed 1006", "closed 1006", "open", "closed 1006"), events);
    }

    /**
     * A server that stays silent is given up: before its answer, after the goodbye, and after a question.
     *
     * @throws Exception If the server failed.
     */
    @Test
    void testSilence() throws Exception
    {
        open(ServerStub::readRequest);
        socket.update();
        skipped += seconds(WebSocketConfig.DEFAULT_TIMEOUT + 1.0);
        awaitClosed();
        close();

        open(stub ->
        {
            stub.accept("");
            stub.read(Opcode.CLOSE);
            stub.readEnd();
        });
        await(() -> socket.getState() == WebSocketState.OPEN);
        socket.close(WebSocket.LAST_GAME_CODE, "");
        socket.update();
        skipped += seconds(SocketWebSocket.CLOSE_TIMEOUT + 1.0);
        awaitClosed();
        server.join();
        close();

        open(stub ->
        {
            stub.accept("");
            stub.read(Opcode.PING);
            stub.frame(0x8A, new byte[0]);
            stub.frame(0x81, new byte[]{'p'});
            stub.read(Opcode.PING);
            stub.readEnd();
        });
        await(() -> socket.getState() == WebSocketState.OPEN);
        skipped += seconds(SocketWebSocket.SILENCE + 1.0);
        await(() -> events.contains("p"));
        assertEquals(WebSocketState.OPEN, socket.getState());
        skipped += seconds(SocketWebSocket.SILENCE + 1.0);
        socket.update();
        assertEquals(WebSocketState.OPEN, socket.getState());
        skipped += seconds(SocketWebSocket.SILENCE + 1.0);
        awaitClosed();
        server.join();

        assertEquals(List.of("closed 1006", "open", "closed 1006", "open", "p", "closed 1006"), events);
    }

    /**
     * Converts seconds.
     *
     * @param seconds The seconds.
     * @return The nanoseconds.
     */
    private static long seconds(double seconds)
    {
        return (long) (seconds * 1.0e9);
    }

    /**
     * A game that leaves before the opening hears its own code, and nothing after a release.
     *
     * @throws Exception If the server failed.
     */
    @Test
    void testLeaveBeforeOpening() throws Exception
    {
        open(ServerStub::readRequest);
        socket.close(WebSocket.FIRST_GAME_CODE, "late");
        socket.update();
        assertEquals(WebSocketState.CLOSED, socket.getState());
        close();
        open(ServerStub::readRequest);
        socket.close(WebSocket.FIRST_GAME_CODE, "late");
        socket.close();
        socket.update();

        assertEquals(List.of("closed 3000 late"), events);
        assertThrows(IllegalArgumentException.class, () -> socket.close(1001, ""));
        assertThrows(IllegalArgumentException.class, () -> socket.close(5000, ""));
        final String longReason = "r".repeat(WebSocket.MAX_REASON_BYTES + 1);
        assertThrows(IllegalArgumentException.class, () -> socket.close(WebSocket.NORMAL, longReason));
        assertThrows(IllegalArgumentException.class, () -> socket.close(WebSocket.NORMAL, null));
    }

    /**
     * An encrypted connection checks the certificate and the name of the server, and carries large messages.
     *
     * @param folder The folder of the certificate.
     * @throws Exception If the server failed.
     */
    @Test
    void testEncrypted(@TempDir Path folder) throws Exception
    {
        final File file = folder.resolve("server.p12").toFile();
        final Process process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "keytool").toString(),
                                                   "-genkeypair", "-alias", "server", "-keyalg", "EC", "-dname",
                                                   "CN=localhost", "-ext", "san=dns:localhost", "-storetype", "PKCS12",
                                                   "-keystore", file.getPath(), "-storepass", "secret").start();
        assertEquals(0, process.waitFor());
        final char[] password = "secret".toCharArray();
        final KeyStore store = KeyStore.getInstance("PKCS12");
        try (FileInputStream input = new FileInputStream(file))
        {
            store.load(input, password);
        }
        final KeyManagerFactory keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        keys.init(store, password);
        final TrustManagerFactory trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(store);
        final SSLContext context = SSLContext.getInstance("TLS");
        context.init(keys.getKeyManagers(), trust.getTrustManagers(), null);

        server = new ServerStub(context.getServerSocketFactory(), stub ->
        {
            stub.accept("");
            final byte[] content = stub.read(Opcode.BINARY);
            stub.frame(0x82, content);
            stub.frame(0x88, new byte[]{0x03, (byte) 0xE8});
            stub.read(Opcode.CLOSE);
            stub.readEnd();
        });
        onOpen = () -> assertTrue(socket.send(new byte[900_000], 0, 900_000));
        socket = new SocketWebSockets(new Threads(), context).open(url("localhost"), new Recorder());
        awaitClosed();
        server.join();
        assertEquals(List.of("open", "binary", "closed 1000 "), events);
        assertEquals(900_000, binarySize);
        close();

        // The name of the certificate is not this one, then the certificate is not known by the system.
        events.clear();
        server = new ServerStub(context.getServerSocketFactory(), stub -> stub.accept(""));
        socket = new SocketWebSockets(new Threads(), context).open(url("127.0.0.1"), new Recorder());
        awaitClosed();
        close();
        server = new ServerStub(context.getServerSocketFactory(), stub -> stub.accept(""));
        socket = new SocketWebSockets(new Threads()).open(url("localhost"), new Recorder());
        awaitClosed();
        assertEquals(List.of("closed 1006", "closed 1006"), events);
    }

    /**
     * Returns the encrypted address of the server.
     *
     * @param host The host.
     * @return The configuration.
     */
    private WebSocketConfig url(String host)
    {
        return new WebSocketConfig("wss://" + host + ":" + server.getPort() + "/");
    }

    /**
     * The addresses and the options are checked.
     */
    @Test
    void testConfig()
    {
        for (final String address : List.of("http://a", "ws:///a", "ws://a/#b", "ws://u@a/", "ws://a b", "a"))
        {
            assertThrows(IllegalArgumentException.class, () -> new WebSocketConfig(address));
        }
        final WebSocketConfig config = new WebSocketConfig("wss://[::1]/p?key=1");
        assertEquals("::1", config.getHost());
        assertEquals("[::1]", config.getAuthority());
        assertEquals(443, config.getPort());
        assertEquals(80, new WebSocketConfig("ws://a").getPort());
        assertEquals("/p?key=1", config.getResource());
        assertEquals("wss://[::1]/p?key=1", config.getUrl());
        assertEquals("wss://[::1]/p", config.toString());
        assertEquals(WebSocketConfig.DEFAULT_MAX_MESSAGE, config.getMaxMessage());
        assertEquals(3.0, config.withTimeout(3.0).getTimeout());
        assertThrows(IllegalArgumentException.class, () -> config.withTimeout(61.0));
        assertThrows(IllegalArgumentException.class, () -> config.withMaxMessage(0));
        final List<String> twice = List.of("a", "a");
        assertThrows(IllegalArgumentException.class, () -> config.withProtocols(twice));
        final List<String> invalid = List.of("a,b");
        assertThrows(IllegalArgumentException.class, () -> config.withProtocols(invalid));
        // The answer of the example of the protocol.
        assertEquals("s3pPLMBiTxaQ9kYGzzhZRbK+xOo=", Handshake.accept("dGhlIHNhbXBsZSBub25jZQ=="));
        assertNotNull(new SocketWebSockets(new FakeWorkerPool(0)));
    }
}
