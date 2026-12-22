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
 * Type of a packet, the fifth byte of its header (REQ-NET-003, ADR-0039 section 2, ADR-0100, ADR-0474).
 *
 * <p>
 * The wire code of a type is its position in this list, the order of ADR-0039, from {@code 0}: the constants are
 * never reordered, a new type is added last with a new protocol version.
 * </p>
 */
enum PacketType
{
    /** Asks a server for its information, padded to 512 bytes (ADR-0110). */
    INFO_REQUEST,
    /** Information of a server. */
    INFO_RESPONSE,
    /** Asks to join, padded to the maximum datagram size. */
    CONNECT_REQUEST,
    /** Join accepted, with the session token. */
    CONNECT_ACCEPT,
    /** Join refused, with its reason. */
    CONNECT_REJECT,
    /** Entries of the channels of a connection, or a keepalive when empty. */
    DATA,
    /** Leaving, with its reason. */
    DISCONNECT,
    /** Asks the sender of a connect request to send it again with a cookie (protocol version 2, ADR-0474). */
    CONNECT_CHALLENGE;

    /** The types by code. */
    private static final PacketType[] TYPES = values();

    /**
     * Returns the type of a wire code.
     *
     * @param code The code, the unsigned value of the type byte.
     * @return The type, or {@code null} if the code is unknown.
     */
    static PacketType fromCode(int code)
    {
        PacketType type = null;
        if (code >= 0 && code < TYPES.length)
        {
            type = TYPES[code];
        }
        return type;
    }

    /**
     * Returns the wire code.
     *
     * @return The code, from {@code 0}.
     */
    int getCode()
    {
        return ordinal();
    }
}
