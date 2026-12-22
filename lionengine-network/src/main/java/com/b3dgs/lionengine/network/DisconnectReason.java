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
package com.b3dgs.lionengine.network;

/**
 * Reason why a connection ended after it was accepted, or why a join attempt gave up (REQ-NET-006, ADR-0039 section
 * 5, ADR-0103).
 *
 * <p>
 * A side that ends a connection sends {@code DISCONNECT} three times with its reason, so that the peer learns it
 * without waiting for its own timeout. The wire code of a reason is its position from {@code 0}.
 * </p>
 *
 * @since 11.0.0
 */
public enum DisconnectReason
{
    /** The client left ({@link NetworkClient#disconnect()}, {@link NetworkClient#close()}). */
    QUIT,
    /** The server removed the player, with a text. */
    KICKED,
    /** The server stopped ({@link NetworkServer#close()}). */
    SERVER_SHUTDOWN,
    /**
     * No packet came from the peer for the timeout ({@link ServerConfig#getTimeout()},
     * {@link ClientConfig#getTimeout()}); also the end of a join attempt that got no answer.
     */
    TIMEOUT,
    /** The reliable send queue of the connection overflowed. */
    OVERFLOW,
    /** The peer broke the protocol. */
    PROTOCOL_ERROR;

    /** Reasons, by wire code. */
    private static final DisconnectReason[] REASONS = values();

    /**
     * Returns the reason of a wire code.
     *
     * @param code The wire code.
     * @return The reason, or {@code null} if the code is unknown.
     */
    static DisconnectReason fromCode(int code)
    {
        DisconnectReason reason = null;
        if (code >= 0 && code < REASONS.length)
        {
            reason = REASONS[code];
        }
        return reason;
    }

    /**
     * Returns the wire code.
     *
     * @return The code, the position of the reason from {@code 0}.
     */
    int getCode()
    {
        return ordinal();
    }
}
