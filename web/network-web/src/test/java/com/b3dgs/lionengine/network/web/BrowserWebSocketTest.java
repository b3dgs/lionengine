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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.network.NetworkException;
import com.b3dgs.lionengine.network.websocket.WebSocket;
import com.b3dgs.lionengine.network.websocket.WebSocketConfig;
import com.b3dgs.lionengine.network.websocket.WebSocketListener;
import com.b3dgs.lionengine.network.websocket.WebSocketState;

/**
 * Test the connection of the browser with a fake of it (REQ-NET-020, ADR-0561).
 */
final class BrowserWebSocketTest
{
    /** The configuration. */
    private static final WebSocketConfig CONFIG = new WebSocketConfig("ws://a/").withMaxMessage(4).withTimeout(2.0);

    /** What was asked of the browser. */
    private final List<String> asked = new ArrayList<>();
    /** What the listener heard. */
    private final List<String> heard = new ArrayList<>();
    /** The time, in nanoseconds. */
    private long time;
    /** The bytes that wait. */
    private int buffered;
    /** The events of the browser. */
    private SocketEvents events;

    /**
     * Fake of the browser.
     */
    private final class FakeSocket implements Socket
    {
        @Override
        public void send(String text)
        {
            asked.add(text);
        }

        @Override
        public void send(byte[] data)
        {
            asked.add("bytes " + data.length);
        }

        @Override
        public int getBuffered()
        {
            return buffered;
        }

        @Override
        public String getProtocol()
        {
            return "p";
        }

        @Override
        public void close(int code, String reason)
        {
            asked.add("close " + code + reason);
        }
    }

    /**
     * Writes what it hears.
     */
    private final class Recorder implements WebSocketListener
    {
        @Override
        public void onOpen()
        {
            heard.add("open");
        }

        @Override
        public void onText(String text)
        {
            heard.add(text);
        }

        @Override
        public void onBinary(byte[] data)
        {
            heard.add("bytes " + data.length);
        }

        @Override
        public void onClosed(int code, String reason)
        {
            heard.add("closed " + code + reason);
        }
    }

    /**
     * Starts a connection.
     *
     * @return The connection.
     */
    private WebSocket open()
    {
        asked.clear();
        heard.clear();
        return new BrowserWebSocket(CONFIG, new Recorder(), (url, protocols, listener) ->
        {
            events = listener;
            return new FakeSocket();
        }, () -> time);
    }

    /**
     * The messages wait for the update, go both ways, and end with the goodbye of the server.
     */
    @Test
    void testMessages()
    {
        final WebSocket socket = open();
        assertFalse(socket.send("a"));
        events.onOpen();
        events.onMessage("text");
        events.onMessage(new byte[3]);
        assertEquals(WebSocketState.CONNECTING, socket.getState());
        assertEquals("", socket.getProtocol());
        socket.update();

        assertEquals(WebSocketState.OPEN, socket.getState());
        assertEquals("p", socket.getProtocol());
        assertTrue(socket.send("a"));
        assertTrue(socket.send(new byte[4], 1, 2));
        buffered = WebSocket.MAX_BUFFERED;
        assertEquals(buffered, socket.getBuffered());
        assertFalse(socket.send("a"));
        events.onClose(4000, "x");
        socket.update();
        socket.update();
        assertEquals(WebSocketState.CLOSED, socket.getState());
        assertEquals(0, socket.getBuffered());
        assertEquals(List.of("a", "bytes 2", "close 1000"), asked);
        assertEquals(List.of("open", "text", "bytes 3", "closed 4000x"), heard);
    }

    /**
     * A message above the limit ends the connection, and nothing after it is heard.
     */
    @Test
    void testTooLarge()
    {
        final WebSocket socket = open();
        events.onOpen();
        events.onMessage("\u00e9\u00e9\u00e9");
        events.onMessage("a");
        socket.update();

        assertEquals(List.of("open", "closed 1009Message larger than 4 bytes"), heard);
    }

    /**
     * The game leaves once open, before the opening, and at once.
     */
    @Test
    void testLeave()
    {
        final WebSocket open = open();
        events.onOpen();
        open.update();
        open.close(3000, "r");
        assertEquals(WebSocketState.CLOSING, open.getState());
        assertFalse(open.send("a"));
        events.onMessage("late");
        events.onClose(3000, "r");
        open.update();
        assertEquals(List.of("open", "late", "closed 3000r"), heard);
        assertEquals("close 3000r", asked.get(0));

        final WebSocket early = open();
        events.onOpen();
        early.close(3000, "r");
        events.onClose(WebSocket.LOST, "");
        assertEquals(WebSocketState.CONNECTING, early.getState());
        early.update();
        assertEquals(List.of("closed 3000r"), heard);
        assertEquals(WebSocketState.CLOSED, early.getState());

        final WebSocket dropped = open();
        events.onOpen();
        dropped.close();
        events.onClose(WebSocket.LOST, "");
        dropped.close(WebSocket.NORMAL, "");
        dropped.update();
        assertEquals(List.of(), heard);
        assertEquals(List.of("close 1000"), asked);
    }

    /**
     * A silent server is given up, and an address the browser refuses is told.
     */
    @Test
    void testFailures()
    {
        final WebSocket silent = open();
        time += 2_000_000_000L;
        silent.update();
        assertEquals(List.of(), heard);
        time += 1L;
        silent.update();
        assertEquals(List.of("closed 1006No answer in 2.0 s"), heard);

        final WebSocket leaving = open();
        events.onOpen();
        leaving.update();
        leaving.close(WebSocket.NORMAL, "");
        time += 5_000_000_001L;
        leaving.update();
        assertEquals(List.of("open", "closed 1006Goodbye without answer"), heard);

        heard.clear();
        final WebSocket refused = new BrowserWebSocket(CONFIG, new Recorder(), (url, protocols, listener) ->
        {
            throw new NetworkException("no");
        }, () -> time);
        refused.update();
        assertEquals(List.of("closed 1006no"), heard);
    }

    /**
     * The arguments are checked as on the other platforms.
     */
    @Test
    void testRefused()
    {
        final WebSocket socket = open();
        final byte[] data = new byte[2];
        final String reason = "r".repeat(WebSocket.MAX_REASON_BYTES + 1);
        assertThrows(IllegalArgumentException.class, () -> socket.close(1001, ""));
        assertThrows(IllegalArgumentException.class, () -> socket.close(5000, ""));
        assertThrows(IllegalArgumentException.class, () -> socket.close(WebSocket.NORMAL, reason));
        assertThrows(IllegalArgumentException.class, () -> socket.send(null));
        assertThrows(IndexOutOfBoundsException.class, () -> socket.send(data, 1, 2));
        final BrowserWebSockets sockets = new BrowserWebSockets();
        final WebSocketListener listener = new Recorder();
        assertThrows(IllegalArgumentException.class, () -> sockets.open(null, listener));
        assertThrows(IllegalArgumentException.class, () -> sockets.open(CONFIG, null));
    }
}
