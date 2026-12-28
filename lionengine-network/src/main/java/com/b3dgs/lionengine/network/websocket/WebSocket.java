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

/**
 * A connection to a WebSocket server (RFC 6455), which carries whole messages in order both ways (REQ-NET-020,
 * ADR-0561).
 *
 * <p>
 * {@link WebSockets#open(WebSocketConfig, WebSocketListener)} makes one, {@link WebSocketState#CONNECTING}. The game
 * calls {@link #update()} once per step: it goes on with the connection, tells the listener what arrived and sends what
 * waits. Nothing blocks. It ends with {@link #close(int, String)}, which says goodbye to the server and is told by
 * {@link WebSocketListener#onClosed(int, String)}, or with {@link #close()}, which ends at once.
 * </p>
 *
 * <p>
 * Runtime thread; not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public interface WebSocket extends AutoCloseable
{
    /** Code of an ordinary end. */
    int NORMAL = 1000;
    /** Code of a peer that broke the protocol. */
    int PROTOCOL_ERROR = 1002;
    /** Code told when the server gave none. */
    int NO_CODE = 1005;
    /** Code told when the connection was lost, or never opened. */
    int LOST = 1006;
    /** Code of a text that is not UTF-8. */
    int INVALID_DATA = 1007;
    /** Code of a message above the limit. */
    int TOO_LARGE = 1009;
    /** First code a game may send beside {@link #NORMAL}. */
    int FIRST_GAME_CODE = 3000;
    /** Last code a game may send. */
    int LAST_GAME_CODE = 4999;
    /** Longest reason, in UTF-8 bytes. */
    int MAX_REASON_BYTES = 123;
    /** Largest size of the messages that wait to be sent, in bytes. */
    int MAX_BUFFERED = 16 * 1024 * 1024;

    /**
     * Goes on with the connection: tells the listener, then sends what waits. Does nothing once closed.
     */
    void update();

    /**
     * Sends a text.
     *
     * @param text The text (never {@code null}).
     * @return {@code true} if it is sent or waits to be; {@code false} if the connection is not
     *         {@link WebSocketState#OPEN}, or if too much waits ({@value #MAX_BUFFERED} bytes).
     * @throws IllegalArgumentException If {@code text} is {@code null}.
     */
    boolean send(String text);

    /**
     * Sends a binary message.
     *
     * @param data The array that holds the message, copied (never {@code null}).
     * @param offset The index of its first byte.
     * @param length The number of bytes.
     * @return {@code true} if it is sent or waits to be; {@code false} if the connection is not
     *         {@link WebSocketState#OPEN}, or if too much waits ({@value #MAX_BUFFERED} bytes).
     * @throws IllegalArgumentException If {@code data} is {@code null}.
     * @throws IndexOutOfBoundsException If the bytes are not in the array.
     */
    boolean send(byte[] data, int offset, int length);

    /**
     * Returns the state.
     *
     * @return The state.
     */
    WebSocketState getState();

    /**
     * Returns the protocol the server chose among those of the configuration.
     *
     * @return The name, empty if none or before the opening.
     */
    String getProtocol();

    /**
     * Returns the bytes that wait to be sent: a game that sends faster than its network carries sees it grow.
     *
     * @return The bytes, about.
     */
    int getBuffered();

    /**
     * Leaves the server: the messages sent before go first, then the goodbye. The listener hears the end once the
     * server answered, or after 5 s. A connection not open yet ends at the next update. Does nothing once closing or
     * closed.
     *
     * @param code {@link #NORMAL}, or a code of the game in
     *            {@code [}{@value #FIRST_GAME_CODE}{@code , }{@value #LAST_GAME_CODE}{@code ]}.
     * @param reason The reason, at most {@value #MAX_REASON_BYTES} bytes in UTF-8, empty for none.
     * @throws IllegalArgumentException If an argument is invalid.
     */
    void close(int code, String reason);

    /**
     * Ends at once and releases the socket; the listener hears nothing more. Idempotent.
     */
    @Override
    void close();
}
