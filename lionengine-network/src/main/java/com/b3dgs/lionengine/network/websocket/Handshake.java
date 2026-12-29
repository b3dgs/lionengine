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
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * The HTTP request that asks a server for a WebSocket, and its answer (RFC 6455, section 4).
 */
final class Handshake
{
    /** End of a line. */
    private static final String LINE = "\r\n";
    /** End of the headers. */
    private static final String END = LINE + LINE;
    /** Text the server adds to the key, given by the protocol. */
    private static final String SALT = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
    /** Start of an answer that accepts. */
    private static final String ACCEPTED = "HTTP/1.1 101";
    /** Name of the header, and its value in the other one, that change the protocol of the connection. */
    static final String UPGRADE = "upgrade";
    /** Name of the header of the rules of the connection. */
    static final String CONNECTION = "connection";
    /** Name of the protocol. */
    static final String WEBSOCKET = "websocket";
    /** Size of the key, in bytes. */
    private static final int KEY_SIZE = 16;

    /** The configuration. */
    private final WebSocketConfig config;
    /** The key of this connection. */
    private final String key;
    /** The answer received until now. */
    private final Headers answer = new Headers();

    /**
     * Creates a request.
     *
     * @param config The configuration.
     * @param random The source of the key.
     */
    Handshake(WebSocketConfig config, SecureRandom random)
    {
        this.config = config;
        final byte[] bytes = new byte[KEY_SIZE];
        random.nextBytes(bytes);
        key = Base64.getEncoder().encodeToString(bytes);
    }

    /**
     * Returns the request.
     *
     * @return The bytes to send.
     */
    byte[] getRequest()
    {
        final StringBuilder request = new StringBuilder("GET ").append(config.getResource())
                                                              .append(" HTTP/1.1\r\nHost: ")
                                                              .append(config.getAuthority())
                                                              .append("\r\nUpgrade: websocket\r\nConnection: Upgrade")
                                                              .append("\r\nSec-WebSocket-Version: 13")
                                                              .append("\r\nSec-WebSocket-Key: ")
                                                              .append(key);
        if (!config.getProtocols().isEmpty())
        {
            request.append("\r\nSec-WebSocket-Protocol: ").append(String.join(", ", config.getProtocols()));
        }
        return request.append(END).toString().getBytes(StandardCharsets.US_ASCII);
    }

    /**
     * Reads the answer, and leaves what follows it.
     *
     * @param input The bytes received, in read mode.
     * @return {@code true} once the answer is whole.
     * @throws WebSocketFault If it is too long.
     */
    boolean read(ByteBuffer input) throws WebSocketFault
    {
        return answer.read(input);
    }

    /**
     * Checks the answer.
     *
     * @return The protocol the server chose, empty if none.
     * @throws WebSocketFault If the server refused, or does not follow the protocol.
     */
    String check() throws WebSocketFault
    {
        if (!answer.getStart().startsWith(ACCEPTED))
        {
            throw new WebSocketFault(WebSocket.LOST, "Refused by the server: " + answer.getStart());
        }
        require(WEBSOCKET.equalsIgnoreCase(answer.get(UPGRADE)), UPGRADE);
        require(answer.hasValue(CONNECTION, UPGRADE), CONNECTION);
        require(accept(key).equals(answer.get("sec-websocket-accept")), "key");
        require(answer.get("sec-websocket-extensions") == null, "extension");
        final String protocol = answer.get("sec-websocket-protocol");
        require(protocol == null || config.getProtocols().contains(protocol), "protocol");
        return protocol == null ? "" : protocol;
    }

    /**
     * Returns what a server answers to a key.
     *
     * @param key The key.
     * @return The answer.
     */
    @SuppressWarnings("java:S4790")
    static String accept(String key)
    {
        try
        {
            // The digest the protocol asks for: it proves the server understood, and protects nothing.
            final MessageDigest digest = MessageDigest.getInstance("SHA-1");
            return Base64.getEncoder().encodeToString(digest.digest((key + SALT).getBytes(StandardCharsets.US_ASCII)));
        }
        catch (final NoSuchAlgorithmException exception)
        {
            throw new IllegalStateException(exception);
        }
    }

    /**
     * Checks a rule of the protocol.
     *
     * @param valid {@code true} if followed.
     * @param name What is checked.
     * @throws WebSocketFault If not followed.
     */
    private static void require(boolean valid, String name) throws WebSocketFault
    {
        if (!valid)
        {
            throw new WebSocketFault(WebSocket.LOST, "Not a WebSocket server, invalid " + name);
        }
    }
}
