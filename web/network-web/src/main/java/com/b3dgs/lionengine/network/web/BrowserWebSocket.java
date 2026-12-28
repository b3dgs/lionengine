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
package com.b3dgs.lionengine.network.web;

import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Objects;
import java.util.Queue;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.network.NetworkException;
import com.b3dgs.lionengine.network.websocket.WebSocket;
import com.b3dgs.lionengine.network.websocket.WebSocketConfig;
import com.b3dgs.lionengine.network.websocket.WebSocketListener;
import com.b3dgs.lionengine.network.websocket.WebSocketState;

/**
 * Connection of the browser, whose events wait for the updates.
 */
final class BrowserWebSocket implements WebSocket
{
    /** Longest wait for the goodbye of the server, in seconds. */
    static final double CLOSE_TIMEOUT = 5.0;
    /** Nanoseconds per second. */
    private static final double NANOS = 1_000_000_000.0;

    /**
     * What the browser told since the last update, in order. It is told between two turns of the page, never during an
     * update.
     */
    private final class Events implements SocketEvents
    {
        @Override
        public void onOpen()
        {
            add(BrowserWebSocket.this::open);
        }

        @Override
        public void onMessage(Object message)
        {
            add(() -> receive(message));
        }

        @Override
        public void onClose(int code, String reason)
        {
            add(() -> end(code, reason));
        }

        /**
         * Keeps an event, unless the game left the connection.
         *
         * @param event The event.
         */
        private void add(Runnable event)
        {
            if (socket != null)
            {
                events.add(event);
            }
        }
    }

    /** The events not handled. */
    private final Queue<Runnable> events = new ArrayDeque<>();
    /** The configuration. */
    private final WebSocketConfig config;
    /** The listener. */
    private final WebSocketListener listener;
    /** The time. */
    private final Clock clock;
    /** The connection of the browser, {@code null} once ended or if refused. */
    private Socket socket;
    /** The state. */
    private WebSocketState state = WebSocketState.CONNECTING;
    /** The protocol of the server. */
    private String protocol = "";
    /** The start of the opening or of the goodbye. */
    private long since;

    /**
     * Creates a connection and starts it.
     *
     * @param config The configuration.
     * @param listener The listener.
     * @param sockets Opens the connection of the browser.
     * @param clock The time.
     */
    BrowserWebSocket(WebSocketConfig config, WebSocketListener listener, Socket.Factory sockets, Clock clock)
    {
        super();
        this.config = config;
        this.listener = listener;
        this.clock = clock;
        since = clock.nanoTime();
        try
        {
            socket = sockets.open(config.getUrl(), config.getProtocols(), new Events());
        }
        catch (final NetworkException exception)
        {
            events.add(() -> end(LOST, exception.getMessage()));
        }
    }

    @Override
    public void update()
    {
        // An event may end the connection, which forgets the others.
        Runnable event = events.poll();
        while (event != null)
        {
            event.run();
            event = events.poll();
        }
        final double seconds = (clock.nanoTime() - since) / NANOS;
        if (state == WebSocketState.CONNECTING && seconds > config.getTimeout())
        {
            end(LOST, "No answer in " + config.getTimeout() + " s");
        }
        else if (state == WebSocketState.CLOSING && seconds > CLOSE_TIMEOUT)
        {
            end(LOST, "Goodbye without answer");
        }
    }

    @Override
    public boolean send(String text)
    {
        Checks.notNull(text, "Text");
        final boolean sent = accepts(text.getBytes(StandardCharsets.UTF_8).length);
        if (sent)
        {
            socket.send(text);
        }
        return sent;
    }

    @Override
    public boolean send(byte[] data, int offset, int length)
    {
        Checks.notNull(data, "Data");
        Objects.checkFromIndexSize(offset, length, data.length);
        final boolean sent = accepts(length);
        if (sent)
        {
            socket.send(Arrays.copyOfRange(data, offset, offset + length));
        }
        return sent;
    }

    @Override
    public WebSocketState getState()
    {
        return state;
    }

    @Override
    public String getProtocol()
    {
        return protocol;
    }

    @Override
    public int getBuffered()
    {
        return socket == null ? 0 : socket.getBuffered();
    }

    @Override
    public void close(int code, String reason)
    {
        if (code != NORMAL && (code < FIRST_GAME_CODE || code > LAST_GAME_CODE))
        {
            throw new IllegalArgumentException("Code neither ordinary nor of a game: " + code);
        }
        Checks.notNull(reason, "Reason");
        if (reason.getBytes(StandardCharsets.UTF_8).length > MAX_REASON_BYTES)
        {
            throw new IllegalArgumentException("Reason longer than " + MAX_REASON_BYTES + " bytes");
        }
        if (state == WebSocketState.CONNECTING)
        {
            release();
            state = WebSocketState.CONNECTING;
            events.add(() -> end(code, reason));
        }
        else if (state == WebSocketState.OPEN)
        {
            state = WebSocketState.CLOSING;
            since = clock.nanoTime();
            socket.close(code, reason);
        }
    }

    @Override
    public void close()
    {
        release();
    }

    /**
     * Leaves the connection of the browser and forgets its events.
     */
    private void release()
    {
        state = WebSocketState.CLOSED;
        events.clear();
        if (socket != null)
        {
            // Nothing happens if it already ended.
            socket.close(NORMAL, "");
            socket = null;
        }
    }

    /**
     * Tells whether a message can be sent.
     *
     * @param bytes Its size.
     * @return {@code true} if it can.
     */
    private boolean accepts(int bytes)
    {
        return state == WebSocketState.OPEN && bytes <= MAX_BUFFERED - getBuffered();
    }

    /**
     * Handles the opening.
     */
    private void open()
    {
        state = WebSocketState.OPEN;
        protocol = socket.getProtocol();
        listener.onOpen();
    }

    /**
     * Handles a message.
     *
     * @param message The text or the bytes.
     */
    private void receive(Object message)
    {
        final byte[] data = message instanceof final String text ? text.getBytes(StandardCharsets.UTF_8)
                                                                  : (byte[]) message;
        if (data.length > config.getMaxMessage())
        {
            end(TOO_LARGE, "Message larger than " + config.getMaxMessage() + " bytes");
        }
        else if (message instanceof final String text)
        {
            listener.onText(text);
        }
        else
        {
            listener.onBinary(data);
        }
    }

    /**
     * Ends and tells the listener.
     *
     * @param code The code.
     * @param reason The reason.
     */
    private void end(int code, String reason)
    {
        release();
        listener.onClosed(code, reason);
    }
}
