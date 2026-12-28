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
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;

import com.b3dgs.lionengine.Checks;

/**
 * Content of the last frame of each side: a code, then a reason (RFC 6455, section 7.4), and the texts of the frames.
 */
final class Goodbye
{
    /** Bytes of a code. */
    static final int CODE = Short.BYTES;
    /** Code reserved by the protocol. */
    private static final int RESERVED = 1004;
    /** Last code of the protocol. */
    private static final int LAST_PROTOCOL_CODE = 1014;

    /**
     * Private constructor.
     */
    private Goodbye()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Checks the code and the reason of a game and makes a goodbye of them.
     *
     * @param code The code.
     * @param reason The reason.
     * @return The content of the frame.
     * @throws IllegalArgumentException If one is invalid.
     */
    static byte[] encode(int code, String reason)
    {
        if (code != WebSocket.NORMAL && (code < WebSocket.FIRST_GAME_CODE || code > WebSocket.LAST_GAME_CODE))
        {
            throw new IllegalArgumentException("Code neither ordinary nor of a game: " + code);
        }
        Checks.notNull(reason, "Reason");
        final byte[] text = reason.getBytes(StandardCharsets.UTF_8);
        if (text.length > WebSocket.MAX_REASON_BYTES)
        {
            throw new IllegalArgumentException("Reason longer than " + WebSocket.MAX_REASON_BYTES + " bytes");
        }
        return ByteBuffer.allocate(CODE + text.length).putShort((short) code).put(text).array();
    }

    /**
     * Makes a goodbye without reason.
     *
     * @param code The code.
     * @return The content of the frame.
     */
    static byte[] encode(int code)
    {
        return ByteBuffer.allocate(CODE).putShort((short) code).array();
    }

    /**
     * Reads the code of the server.
     *
     * @param content The content of the frame.
     * @return The code, {@link WebSocket#NO_CODE} without one.
     * @throws WebSocketFault If a server may not give it.
     */
    static int getCode(byte[] content) throws WebSocketFault
    {
        int code = WebSocket.NO_CODE;
        if (content.length > 0)
        {
            code = content.length < CODE ? 0 : Short.toUnsignedInt(ByteBuffer.wrap(content).getShort());
            if (!isCode(code))
            {
                throw new WebSocketFault(WebSocket.PROTOCOL_ERROR, "Invalid code: " + code);
            }
        }
        return code;
    }

    /**
     * Reads the reason of the server.
     *
     * @param content The content of the frame.
     * @return The reason, empty without one.
     * @throws WebSocketFault If it is not UTF-8.
     */
    static String getReason(byte[] content) throws WebSocketFault
    {
        return content.length > CODE ? decode(content, CODE) : "";
    }

    /**
     * Decodes a text.
     *
     * @param content The bytes.
     * @param offset The index of the first one.
     * @return The text.
     * @throws WebSocketFault If it is not UTF-8.
     */
    static String decode(byte[] content, int offset) throws WebSocketFault
    {
        try
        {
            final ByteBuffer bytes = ByteBuffer.wrap(content, offset, content.length - offset);
            return StandardCharsets.UTF_8.newDecoder().decode(bytes).toString();
        }
        catch (final CharacterCodingException exception)
        {
            throw (WebSocketFault) new WebSocketFault(WebSocket.INVALID_DATA, "Text not in UTF-8").initCause(exception);
        }
    }

    /**
     * Tells whether a server may give a code.
     *
     * @param code The code.
     * @return {@code true} if it may.
     */
    private static boolean isCode(int code)
    {
        final boolean told = code != RESERVED && code != WebSocket.NO_CODE && code != WebSocket.LOST;
        final boolean game = code >= WebSocket.FIRST_GAME_CODE && code <= WebSocket.LAST_GAME_CODE;
        return game || told && code >= WebSocket.NORMAL && code <= LAST_PROTOCOL_CODE;
    }
}
