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
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The HTTP request that asks a server for a WebSocket, and its answer (RFC 6455, section 4).
 */
final class Handshake
{
    /** Largest answer, in bytes. */
    static final int MAX_ANSWER = 16_384;
    /** End of a line. */
    private static final String LINE = "\r\n";
    /** The lines of an answer. */
    private static final Pattern LINES = Pattern.compile(LINE);
    /** End of the headers. */
    private static final String END = LINE + LINE;
    /** Text the server adds to the key, given by the protocol. */
    private static final String SALT = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
    /** Start of an answer that accepts. */
    private static final String ACCEPTED = "HTTP/1.1 101";
    /** Name of the header, and its value in the other one, that change the protocol of the connection. */
    private static final String UPGRADE = "upgrade";
    /** Name of the header of the rules of the connection. */
    private static final String CONNECTION = "connection";
    /** Size of the key, in bytes. */
    private static final int KEY_SIZE = 16;

    /** The configuration. */
    private final WebSocketConfig config;
    /** The key of this connection. */
    private final String key;
    /** The answer received until now. */
    private final StringBuilder answer = new StringBuilder();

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
        boolean whole = false;
        while (!whole && input.hasRemaining())
        {
            // A header is in ISO 8859-1, whose bytes are the first characters.
            answer.append((char) Byte.toUnsignedInt(input.get()));
            final int start = answer.length() - END.length();
            whole = start >= 0 && answer.indexOf(END, start) >= 0;
        }
        if (answer.length() > MAX_ANSWER)
        {
            throw new WebSocketFault(WebSocket.LOST, "Answer of the server too long");
        }
        return whole;
    }

    /**
     * Checks the answer.
     *
     * @return The protocol the server chose, empty if none.
     * @throws WebSocketFault If the server refused, or does not follow the protocol.
     */
    String check() throws WebSocketFault
    {
        final String[] lines = LINES.split(answer);
        if (!lines[0].startsWith(ACCEPTED))
        {
            throw new WebSocketFault(WebSocket.LOST, "Refused by the server: " + lines[0]);
        }
        final Map<String, String> headers = new HashMap<>();
        for (int i = 1; i < lines.length; i++)
        {
            final int separator = lines[i].indexOf(':');
            require(separator > 0, lines[i]);
            headers.put(lines[i].substring(0, separator).toLowerCase(Locale.ROOT),
                        lines[i].substring(separator + 1).trim());
        }
        require("websocket".equalsIgnoreCase(headers.get(UPGRADE)), UPGRADE);
        require(hasUpgrade(headers.get(CONNECTION)), CONNECTION);
        require(accept(key).equals(headers.get("sec-websocket-accept")), "key");
        require(!headers.containsKey("sec-websocket-extensions"), "extension");
        final String protocol = headers.get("sec-websocket-protocol");
        require(protocol == null || config.getProtocols().contains(protocol), "protocol");
        return protocol == null ? "" : protocol;
    }

    /**
     * Tells whether the header of the connection announces the change of protocol.
     *
     * @param connection The values of the header, separated by commas, {@code null} without it.
     * @return {@code true} if announced.
     */
    private static boolean hasUpgrade(String connection)
    {
        boolean found = false;
        for (final String value : String.valueOf(connection).split(","))
        {
            found = found || UPGRADE.equalsIgnoreCase(value.trim());
        }
        return found;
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
