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
package com.b3dgs.lionengine.examples.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.FakeWorkerPool;
import com.b3dgs.lionengine.network.websocket.SocketWebSockets;
import com.b3dgs.lionengine.network.websocket.WebSocket;
import com.b3dgs.lionengine.network.websocket.WebSocketState;

/**
 * Test {@link WebSocketChatExample} with a fake connection, and with a server that is not there (REQ-NET-020, ADR-0561).
 */
final class WebSocketChatExampleTest
{
    /**
     * Connection whose server does nothing.
     */
    private static final class FakeSocket implements WebSocket
    {
        /** What was sent. */
        private final List<String> sent = new ArrayList<>();
        /** The state. */
        private WebSocketState state = WebSocketState.OPEN;

        @Override
        public void update()
        {
            sent.add("update");
        }

        @Override
        public boolean send(String text)
        {
            return sent.add(text);
        }

        @Override
        public boolean send(byte[] data, int offset, int length)
        {
            return false;
        }

        @Override
        public WebSocketState getState()
        {
            return state;
        }

        @Override
        public String getProtocol()
        {
            return "";
        }

        @Override
        public int getBuffered()
        {
            return 0;
        }

        @Override
        public void close(int code, String reason)
        {
            sent.add("bye " + code);
        }

        @Override
        public void close()
        {
            state = WebSocketState.CLOSED;
        }
    }

    /**
     * The name goes first, the texts are shown in order.
     */
    @Test
    void testChat()
    {
        final FakeSocket socket = new FakeSocket();
        final WebSocketChatExample chat = new WebSocketChatExample((config, listener) -> socket, "ws://a/chat", "Ann");
        chat.onOpen();
        assertTrue(chat.say("Hello"));
        chat.update();
        chat.onText("Bob: hi");
        chat.onBinary(new byte[1]);
        chat.leave();
        chat.onClosed(WebSocket.NORMAL, "");
        assertEquals(List.of("Ann", "Hello", "update", "bye 1000"), socket.sent);
        assertEquals(List.of("Bob: hi", "Left"), chat.getLines());
        assertFalse(chat.isEnded());
        chat.close();
        assertTrue(chat.isEnded());
    }

    /**
     * A server that is not there is told, and the game goes on.
     */
    @Test
    void testLost()
    {
        try (WebSocketChatExample chat = new WebSocketChatExample(new SocketWebSockets(new FakeWorkerPool(0)),
                                                                  "ws://unknown.invalid/", "Ann"))
        {
            assertFalse(chat.say("Hello"));
            chat.update();
            assertEquals(List.of("Connection lost"), chat.getLines());
        }
    }
}
