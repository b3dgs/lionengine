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
 * Kinds of frames (RFC 6455, section 5.2).
 */
final class Opcode
{
    /** Next part of a message. */
    static final int CONTINUATION = 0;
    /** Text. */
    static final int TEXT = 1;
    /** Bytes. */
    static final int BINARY = 2;
    /** Goodbye: the first kind that carries no message. */
    static final int CLOSE = 8;
    /** Question whether the peer is there. */
    static final int PING = 9;
    /** Answer to a question. */
    static final int PONG = 10;

    /**
     * Private constructor.
     */
    private Opcode()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Tells whether a frame carries no message.
     *
     * @param opcode The kind.
     * @return {@code true} for a goodbye, a question or an answer.
     */
    static boolean isControl(int opcode)
    {
        return opcode >= CLOSE;
    }
}
