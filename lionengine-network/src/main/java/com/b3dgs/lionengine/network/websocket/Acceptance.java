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

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/**
 * The HTTP request of a client that asks this side for a WebSocket, and the answer to it (RFC 6455, section 4.2).
 */
final class Acceptance
{
    /** Characters of a key: 16 bytes in base 64. */
    private static final int KEY_LENGTH = 24;
    /** Name of the header of the key. */
    private static final String KEY = "sec-websocket-key";
    /** The version of the protocol. */
    private static final String VERSION = "13";
    /** The answer that accepts, before the proof. */
    private static final String ACCEPTED = """
        HTTP/1.1 101 Switching Protocols\r
        Upgrade: websocket\r
        Connection: Upgrade\r
        Sec-WebSocket-Accept:\s""";
    /** The end of the answer that accepts. */
    private static final String END = "\r\n\r\n";
    /** The answer to any other request, such as that of a browser that opens the address as a page. */
    private static final String REFUSED = """
        HTTP/1.1 426 Upgrade Required\r
        Upgrade: websocket\r
        Connection: Upgrade, close\r
        Sec-WebSocket-Version: 13\r
        Content-Type: text/plain\r
        Content-Length: 14\r
        \r
        WebSocket only""";

    /** The request. */
    private final Headers request = new Headers();

    /**
     * Creates an acceptance, which waits for its request.
     */
    Acceptance()
    {
        super();
    }

    /**
     * Reads the request, and leaves what follows it.
     *
     * @param input The bytes received, in read mode.
     * @return {@code true} once the request is whole.
     * @throws WebSocketFault If it is too long, or no HTTP request.
     */
    boolean read(ByteBuffer input) throws WebSocketFault
    {
        return request.read(input);
    }

    /**
     * Tells whether the request asks for a WebSocket.
     *
     * @return {@code true} if accepted.
     */
    boolean isAccepted()
    {
        final String key = request.get(KEY);
        final boolean asked = request.getStart().startsWith("GET ")
                              && Handshake.WEBSOCKET.equalsIgnoreCase(request.get(Handshake.UPGRADE))
                              && request.hasValue(Handshake.CONNECTION, Handshake.UPGRADE);
        final boolean valid = key != null && key.length() == KEY_LENGTH;
        return asked && valid && VERSION.equals(request.get("sec-websocket-version"));
    }

    /**
     * Returns the answer to the request.
     *
     * @return The bytes to send.
     */
    byte[] getAnswer()
    {
        final String answer = isAccepted() ? ACCEPTED + Handshake.accept(request.get(KEY)) + END : REFUSED;
        return answer.getBytes(StandardCharsets.US_ASCII);
    }
}
