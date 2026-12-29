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
package com.b3dgs.lionengine.verification.web;

import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;
import java.util.Queue;
import java.util.function.BooleanSupplier;

import org.teavm.jso.JSBody;

import com.b3dgs.lionengine.AsyncHandle;
import com.b3dgs.lionengine.AsyncState;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxEvent;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.WorkerTask;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.Delivery;
import com.b3dgs.lionengine.network.MessageCodec;
import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.network.http.HttpClient;
import com.b3dgs.lionengine.network.http.HttpMethod;
import com.b3dgs.lionengine.network.http.HttpRequest;
import com.b3dgs.lionengine.network.http.HttpResponse;
import com.b3dgs.lionengine.network.web.BrowserWebSockets;
import com.b3dgs.lionengine.network.websocket.WebSocket;
import com.b3dgs.lionengine.network.websocket.WebSocketConfig;
import com.b3dgs.lionengine.network.websocket.WebSocketListener;
import com.b3dgs.lionengine.network.websocket.WebSocketState;
import com.b3dgs.lionengine.network.websocket.WebSocketTransport;

/**
 * Checks of the requests and of the WebSocket connections, with the server of the page, which sends back what it gets
 * (REQ-NET-019 to REQ-NET-021, ADR-0561, ADR-0580).
 */
final class NetworkChecks
{
    /** Text with a character of two bytes. */
    private static final String TEXT = "h\u00e9";
    /** Header sent back by the server. */
    private static final String HEADER = "X-Kind";
    /** Longest wait, in milliseconds. */
    private static final long WAIT = 10_000L;
    /** Id of the game of the session. */
    private static final String GAME = "check:web";
    /** Longest word of the session. */
    private static final int MAX_WORD = 16;
    /** A word of the session. */
    private static final MessageType<String> WORD = new MessageType<>("check:word", Delivery.RELIABLE, new WordCodec());

    /**
     * Codec of a word.
     */
    private static final class WordCodec implements MessageCodec<String>
    {
        @Override
        public void write(NetWriter writer, String message)
        {
            writer.writeString(message, MAX_WORD);
        }

        @Override
        public String read(NetReader reader)
        {
            return reader.readString(MAX_WORD);
        }
    }

    /**
     * Pool that starts a thread per task.
     */
    private static final class Threads implements WorkerPool
    {
        @Override
        public void submit(WorkerTask task)
        {
            new Thread(task::execute).start();
        }

        @Override
        public int getWorkerCount()
        {
            return 1;
        }
    }

    /**
     * Inbox without limit.
     */
    private static final class Events implements Inbox
    {
        /** The events. */
        private final Queue<InboxEvent> events = new ArrayDeque<>();

        @Override
        public boolean post(InboxEvent event)
        {
            return events.add(event);
        }

        @Override
        public void deliverAll()
        {
            while (!events.isEmpty())
            {
                events.remove().deliver();
            }
        }

        @Override
        public long getDroppedCount()
        {
            return 0L;
        }
    }

    /**
     * Sends a text then bytes, leaves when they are back, and writes what it hears.
     */
    private static final class Echo implements WebSocketListener
    {
        /** What it heard. */
        private final StringBuilder heard = new StringBuilder();
        /** The connection. */
        private WebSocket socket;

        @Override
        public void onOpen()
        {
            heard.append(socket.getProtocol());
            socket.send(TEXT);
            socket.send(new byte[]
            {
                1, -2, 3, 4
            }, 1, 2);
        }

        @Override
        public void onText(String text)
        {
            heard.append(' ').append(text);
        }

        @Override
        public void onBinary(byte[] data)
        {
            heard.append(' ').append(Arrays.toString(data));
            socket.close(WebSocket.FIRST_GAME_CODE, "bye");
        }

        @Override
        public void onClosed(int code, String reason)
        {
            heard.append(' ').append(code).append(' ').append(reason);
        }
    }

    /**
     * Returns the site of the page.
     *
     * @return The scheme, the host and the port.
     */
    @JSBody(script = "return location.origin;")
    private static native String getOrigin();

    /**
     * Runs the checks.
     *
     * @param list The results.
     */
    static void run(Checklist list)
    {
        list.run("request answered", NetworkChecks::request);
        list.run("content sent back", NetworkChecks::post);
        list.run("absent page answered", NetworkChecks::absent);
        list.run("absent server told", NetworkChecks::lost);
        list.run("WebSocket messages sent back", NetworkChecks::echo);
        list.run("WebSocket refused", NetworkChecks::refused);
        list.run("game session over WebSocket", NetworkChecks::session);
    }

    /**
     * Sends a request and waits for its end.
     *
     * @param request The request.
     * @return The handle, at its end.
     * @throws InterruptedException Never.
     */
    private static AsyncHandle<HttpResponse> send(HttpRequest request) throws InterruptedException
    {
        final Inbox inbox = new Events();
        final AsyncHandle<HttpResponse> handle = new HttpClient(new Threads(), inbox).send(request);
        await(() ->
        {
            inbox.deliverAll();
            return handle.getState() != AsyncState.PENDING;
        });
        return handle;
    }

    /**
     * Waits.
     *
     * @param condition The condition waited for.
     * @throws InterruptedException Never.
     */
    private static void await(BooleanSupplier condition) throws InterruptedException
    {
        final long start = System.currentTimeMillis();
        while (!condition.getAsBoolean())
        {
            require(System.currentTimeMillis() - start < WAIT, "too long");
            Thread.sleep(1L);
        }
    }

    /**
     * Reads the list of the files of the page.
     *
     * @return The type of the answer.
     * @throws Exception If it fails.
     */
    private static Object request() throws Exception
    {
        final HttpResponse response = send(HttpRequest.get(getOrigin() + "/assets/files.txt")).get();
        require(response.isSuccess(), "status " + response.getStatus());
        require(response.getText().contains("runner.png"), response.getText());
        return response.getHeader("Content-Type");
    }

    /**
     * Sends a content.
     *
     * @return The status.
     * @throws Exception If it fails.
     */
    private static Object post() throws Exception
    {
        final HttpResponse response = send(HttpRequest.post(getOrigin() + "/echo", "text/plain", TEXT)
                                                      .withHeader(HEADER, "score")).get();
        require(TEXT.equals(response.getText()), response.getText());
        require("score".equals(response.getHeader(HEADER)), "header " + response.getHeader(HEADER));
        final byte[] bytes =
        {
            0, -1, 127, -128
        };
        final HttpRequest binary = new HttpRequest(HttpMethod.POST, getOrigin() + "/echo").withContent("a/b", bytes);
        require(Arrays.equals(bytes, send(binary).get().getContent()), "other bytes");
        return response.getStatus();
    }

    /**
     * Reads a page the server does not have.
     *
     * @return The status.
     * @throws Exception If it fails.
     */
    private static Object absent() throws Exception
    {
        final HttpResponse response = send(HttpRequest.get(getOrigin() + "/absent")).get();
        require(response.getStatus() == 404, "status " + response.getStatus());
        require(response.getContent().length == response.getText().getBytes(StandardCharsets.UTF_8).length, "content");
        return response.getStatus();
    }

    /**
     * Asks a port nobody listens on.
     *
     * @return The error message.
     * @throws Exception If it fails.
     */
    private static Object lost() throws Exception
    {
        final AsyncHandle<HttpResponse> handle = send(HttpRequest.get("http://127.0.0.1:1/"));
        require(handle.getState() == AsyncState.FAILED, "state " + handle.getState());
        return handle.getFailure().getMessage();
    }

    /**
     * Exchanges messages.
     *
     * @return What was heard.
     * @throws Exception If it fails.
     */
    private static Object echo() throws Exception
    {
        final String heard = connect(getOrigin().replaceFirst("http", "ws") + "/socket");
        require(("echo " + TEXT + " [-2, 3] 3000 bye").equals(heard), heard);
        return heard;
    }

    /**
     * Asks a port nobody listens on.
     *
     * @return What was heard.
     * @throws Exception If it fails.
     */
    private static Object refused() throws Exception
    {
        final String heard = connect("ws://127.0.0.1:1/");
        require(heard.startsWith(" 1006"), heard);
        return heard;
    }

    /**
     * Opens an end of a session, which the server of the page gives the messages of the other end.
     *
     * @return The transport.
     */
    private static WebSocketTransport relay()
    {
        return new WebSocketTransport(new BrowserWebSockets(),
                                      new WebSocketConfig(getOrigin().replaceFirst("http", "ws") + "/relay"),
                                      UdpTransport.DEFAULT_MAX_PAYLOAD,
                                      System::nanoTime);
    }

    /**
     * Plays a session: a client joins, says something, is answered, leaves.
     *
     * @return What both heard.
     * @throws Exception If it fails.
     */
    private static Object session() throws Exception
    {
        final Transport serverSide = relay();
        final NetWriter first = new NetWriter(1);
        first.writeByte((byte) 0);
        // A server only answers: this datagram, which no session reads, opens its connection.
        serverSide.send(first, WebSocketTransport.SERVER);
        final StringBuilder heard = new StringBuilder();
        final ClientConfig join = new ClientConfig(WebSocketTransport.SERVER, "Ann", GAME, 1);
        try (NetworkServer server = new NetworkServer(new ServerConfig("Page", GAME, 1).withMessageTypes(WORD),
                                                      serverSide,
                                                      System::nanoTime);
             NetworkClient client = new NetworkClient(join.withMessageTypes(WORD),
                                                      relay(),
                                                      System::nanoTime))
        {
            server.addMessageListener(WORD, (sender, text) -> server.send(sender, WORD, text + "!"));
            client.addMessageListener(WORD, (sender, text) -> heard.append(text));
            client.connect();
            await(() -> update(server, client) && client.getState() == ConnectionState.CONNECTED);
            client.send(WORD, TEXT);
            await(() -> update(server, client) && heard.length() > 0);
            client.disconnect();
            await(() -> update(server, client) && server.getConnectionCount() == 0);
        }
        require((TEXT + "!").equals(heard.toString()), heard.toString());
        return heard;
    }

    /**
     * Updates both ends of a session.
     *
     * @param server The server.
     * @param client The client.
     * @return {@code true}.
     */
    private static boolean update(NetworkServer server, NetworkClient client)
    {
        server.update();
        client.update();
        return true;
    }

    /**
     * Runs a connection until its end.
     *
     * @param url The address.
     * @return What was heard.
     * @throws Exception If it fails.
     */
    private static String connect(String url) throws Exception
    {
        final Echo listener = new Echo();
        listener.socket = new BrowserWebSockets().open(new WebSocketConfig(url).withProtocols(List.of("echo", "b")),
                                                       listener);
        await(() ->
        {
            listener.socket.update();
            return listener.socket.getState() == WebSocketState.CLOSED;
        });
        return listener.heard.toString();
    }

    /**
     * Fails unless a condition holds.
     *
     * @param condition The condition.
     * @param message What is wrong otherwise.
     */
    private static void require(boolean condition, String message)
    {
        if (!condition)
        {
            throw new IllegalStateException(message);
        }
    }

    /**
     * Private constructor.
     */
    private NetworkChecks()
    {
        super();
    }
}
