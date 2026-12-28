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
package com.b3dgs.lionengine.network.http;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AsyncHandle;
import com.b3dgs.lionengine.AsyncState;
import com.b3dgs.lionengine.FakeWorkerPool;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.network.NetworkException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Test {@link HttpClient}, {@link HttpRequest} and {@link HttpResponse} against a server of the JDK on the loopback
 * (REQ-NET-019, ADR-0561).
 */
final class HttpClientTest
{
    /** The inbox of the runtime thread. */
    private final InboxSpy inbox = new InboxSpy();
    /** The client, whose requests run on the test thread. */
    private final HttpClient client = new HttpClient(new FakeWorkerPool(0), inbox);
    /** The server. */
    private HttpServer server;
    /** The address of the server. */
    private String url;

    /**
     * Answers with what was asked: the method, the header, the type and the content.
     *
     * @param exchange The exchange.
     * @throws IOException If lost.
     */
    private static void echo(HttpExchange exchange) throws IOException
    {
        final String text = exchange.getRequestMethod()
                            + "|" + exchange.getRequestHeaders().getFirst("X-Key")
                            + "|" + exchange.getRequestHeaders().getFirst("Content-Type")
                            + "|" + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("X-Answer", "yes");
        answer(exchange, 200, text);
    }

    /**
     * Answers.
     *
     * @param exchange The exchange.
     * @param status The status.
     * @param text The content.
     * @throws IOException If lost.
     */
    private static void answer(HttpExchange exchange, int status, String text) throws IOException
    {
        final byte[] content = text.getBytes(StandardCharsets.UTF_8);
        final boolean head = "HEAD".equals(exchange.getRequestMethod());
        exchange.sendResponseHeaders(status, head || content.length == 0 ? -1 : content.length);
        if (!head)
        {
            exchange.getResponseBody().write(content);
        }
        exchange.close();
    }

    /**
     * Starts the server.
     *
     * @throws IOException If impossible.
     */
    @BeforeEach
    void open() throws IOException
    {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/echo", HttpClientTest::echo);
        server.createContext("/missing", exchange -> answer(exchange, 404, "no \u00e9"));
        server.createContext("/empty", exchange -> answer(exchange, 500, ""));
        server.createContext("/moved", exchange ->
        {
            exchange.getResponseHeaders().set("Location", "/echo");
            answer(exchange, 302, "");
        });
        server.createContext("/silent", exchange ->
        {
            // Never answers: the client gives up.
        });
        server.start();
        url = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /**
     * Stops the server.
     */
    @AfterEach
    void close()
    {
        server.stop(0);
    }

    /**
     * Sends a request and waits for its end.
     *
     * @param request The request.
     * @return The handle, at its end.
     */
    private AsyncHandle<HttpResponse> send(HttpRequest request)
    {
        final AsyncHandle<HttpResponse> handle = client.send(request);
        assertEquals(AsyncState.PENDING, handle.getState());
        inbox.deliverAll();
        return handle;
    }

    /**
     * Each method carries its headers and its content.
     */
    @Test
    void testMethods()
    {
        final HttpResponse read = send(HttpRequest.get(url + "/echo?a=1").withHeader("X-Key", "k")).get();
        assertEquals(200, read.getStatus());
        assertTrue(read.isSuccess());
        assertEquals("GET|k|null|", read.getText());
        assertEquals("yes", read.getHeader("x-answer"));
        assertNull(read.getHeader("X-Other"));

        assertEquals("POST|null|" + HttpRequest.JSON + "|{\"n\":\"\u00e9\"}",
                     send(HttpRequest.post(url + "/echo", HttpRequest.JSON, "{\"n\":\"\u00e9\"}")).get().getText());
        final HttpRequest put = new HttpRequest(HttpMethod.PUT, url + "/echo").withContent("a/b", new byte[]{'z'});
        assertEquals("PUT|null|a/b|z", send(put).get().getText());
        assertTrue(send(new HttpRequest(HttpMethod.DELETE, url + "/echo")).get().getText().startsWith("DELETE|"));
        final HttpResponse head = send(new HttpRequest(HttpMethod.HEAD, url + "/echo")).get();
        assertEquals("yes", head.getHeader("X-Answer"));
        assertEquals(0, head.getContent().length);
    }

    /**
     * An error of the server is an answer, and a redirection is followed.
     */
    @Test
    void testStatus()
    {
        final HttpResponse missing = send(HttpRequest.get(url + "/missing")).get();
        assertEquals(404, missing.getStatus());
        assertFalse(missing.isSuccess());
        assertEquals("no \u00e9", missing.getText());

        final HttpResponse empty = send(HttpRequest.get(url + "/empty")).get();
        assertEquals(500, empty.getStatus());
        assertEquals("", empty.getText());

        assertTrue(send(HttpRequest.get(url + "/moved")).get().getText().startsWith("GET|"));
    }

    /**
     * A server that is not there, that is silent, that answers too much or without status fails the request.
     *
     * @throws Exception If the test is interrupted.
     */
    @Test
    void testFailures() throws Exception
    {
        assertFailed(HttpRequest.get(url + "/silent").withTimeout(0.2));
        assertFailed(HttpRequest.get(url + "/echo").withMaxBytes(5));
        try (ServerSocket other = new ServerSocket(0, 1, InetAddress.getLoopbackAddress()))
        {
            final Thread thread = new Thread(() -> answerWithoutStatus(other));
            thread.start();
            assertFailed(HttpRequest.get("http://127.0.0.1:" + other.getLocalPort()));
            thread.join();
        }
        server.stop(0);
        assertFailed(HttpRequest.get(url + "/echo?secret=1").withTimeout(2.0));
    }

    /**
     * Answers one request with a line that has no status.
     *
     * @param socket The server.
     */
    private static void answerWithoutStatus(ServerSocket socket)
    {
        try (Socket client = socket.accept())
        {
            client.getOutputStream().write("HTTP/1.1 none\r\n\r\n".getBytes(StandardCharsets.UTF_8));
            // Reads the request, so that the end of the socket does not cancel the answer.
            client.shutdownOutput();
            while (client.getInputStream().read() >= 0)
            {
                Thread.onSpinWait();
            }
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    /**
     * Checks that a request fails, without its query in the message.
     *
     * @param request The request.
     */
    private void assertFailed(HttpRequest request)
    {
        final AsyncHandle<HttpResponse> handle = send(request);

        assertEquals(AsyncState.FAILED, handle.getState());
        assertInstanceOf(NetworkException.class, handle.getFailure());
        assertFalse(handle.getFailure().getMessage().contains("secret"));
    }

    /**
     * Invalid requests are refused before they are sent.
     */
    @Test
    void testRefused()
    {
        for (final String address : List.of("ftp://a/b", "/path", "http:///x", "http://a b", "mailto:a@b"))
        {
            assertThrows(IllegalArgumentException.class, () -> HttpRequest.get(address));
        }
        assertThrows(IllegalArgumentException.class, () -> HttpRequest.get(null));
        final HttpRequest request = HttpRequest.get("HTTPS://example.org/a?b=c");
        final byte[] data = {1};
        assertThrows(IllegalArgumentException.class, () -> request.withHeader("a b", ""));
        assertThrows(IllegalArgumentException.class, () -> request.withHeader("a", "b\r\nc: d"));
        assertThrows(IllegalArgumentException.class, () -> request.withContent("a/b", data));
        assertThrows(IllegalArgumentException.class, () -> request.withTimeout(0.0));
        assertThrows(IllegalArgumentException.class, () -> request.withTimeout(301.0));
        assertThrows(IllegalArgumentException.class, () -> request.withMaxBytes(0));
        assertThrows(IllegalArgumentException.class, () -> client.send(null));
        assertEquals("HTTPS://example.org/a?b=c", request.getUrl());
        assertEquals(HttpMethod.GET, request.getMethod());
        assertEquals("GET HTTPS://example.org/a", request.toString());
    }

    /**
     * An answer is copied, so that a test of a game makes one.
     */
    @Test
    void testResponse()
    {
        final byte[] content = {'a'};
        final HttpResponse response = new HttpResponse(204, List.of("A", "1", "a", "2"), content);
        content[0] = 'b';

        assertArrayEquals(new byte[]{'a'}, response.getContent());
        assertEquals("1", response.getHeader("a"));
        final List<String> odd = List.of("A");
        assertThrows(IllegalArgumentException.class, () -> new HttpResponse(200, odd, content));
    }
}
