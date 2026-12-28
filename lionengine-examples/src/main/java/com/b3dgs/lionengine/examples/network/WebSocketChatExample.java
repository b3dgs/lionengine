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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.network.websocket.WebSocket;
import com.b3dgs.lionengine.network.websocket.WebSocketConfig;
import com.b3dgs.lionengine.network.websocket.WebSocketListener;
import com.b3dgs.lionengine.network.websocket.WebSocketState;
import com.b3dgs.lionengine.network.websocket.WebSockets;

/**
 * Chat with a WebSocket server (REQ-NET-020, ADR-0561): the player gives its name at the opening, then each message is
 * a text.
 *
 * <p>
 * The launcher of the platform gives the {@link WebSockets}: {@code new SocketWebSockets(workers)} on the desktop and
 * Android, {@code new BrowserWebSockets()} in a web page. The chat is the same everywhere.
 * </p>
 *
 * @since 11.0.0
 */
public final class WebSocketChatExample implements WebSocketListener, AutoCloseable
{
    /** The connection. */
    private final WebSocket socket;
    /** The name of the player. */
    private final String name;
    /** The lines shown. */
    private final List<String> lines = new ArrayList<>();

    /**
     * Joins the chat.
     *
     * @param sockets Opens the connection (never {@code null}).
     * @param url The address, {@code wss://} for a server on the Internet (never {@code null}).
     * @param name The name of the player (never {@code null}).
     */
    public WebSocketChatExample(WebSockets sockets, String url, String name)
    {
        this.name = Checks.notNull(name, "Name");
        socket = sockets.open(new WebSocketConfig(url), this);
    }

    /**
     * Goes on with the connection: once per step.
     */
    public void update()
    {
        socket.update();
    }

    /**
     * Says something.
     *
     * @param text The text.
     * @return {@code false} if the chat is not open.
     */
    public boolean say(String text)
    {
        return socket.send(text);
    }

    /**
     * Leaves, and hears the goodbye of the server in the next updates.
     */
    public void leave()
    {
        socket.close(WebSocket.NORMAL, "");
    }

    /**
     * Returns the lines shown.
     *
     * @return The lines, unmodifiable.
     */
    public List<String> getLines()
    {
        return Collections.unmodifiableList(lines);
    }

    /**
     * Tells whether the chat ended.
     *
     * @return {@code true} once ended.
     */
    public boolean isEnded()
    {
        return socket.getState() == WebSocketState.CLOSED;
    }

    @Override
    public void onOpen()
    {
        socket.send(name);
    }

    @Override
    public void onText(String text)
    {
        lines.add(text);
    }

    @Override
    public void onBinary(byte[] data)
    {
        // This server only sends texts.
    }

    @Override
    public void onClosed(int code, String reason)
    {
        lines.add(code == WebSocket.LOST ? "Connection lost" : "Left");
    }

    /**
     * Ends at once: the scene of the chat is left.
     */
    @Override
    public void close()
    {
        socket.close();
    }
}
