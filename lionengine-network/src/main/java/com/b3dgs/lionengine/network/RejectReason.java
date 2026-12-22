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
 * Reason why a server refused a connect request, the first check that failed, in the order of the constants, or a name
 * request of a player (REQ-NET-005, REQ-NET-009, ADR-0039 section 4, ADR-0103, ADR-0466).
 *
 * <p>
 * The wire code of a reason is its position from {@code 0}; {@link #PROTOCOL_MISMATCH} keeps the code {@code 0} in
 * every protocol version, so that a server can tell a client of another version that it cannot join.
 * </p>
 *
 * @since 11.0.0
 */
public enum RejectReason
{
    /** The client speaks another protocol version. */
    PROTOCOL_MISMATCH,
    /** The client runs another game id or another game version. */
    GAME_MISMATCH,
    /** The content hash differs: other message types or another extra content hash (a replication schema). */
    CONTENT_MISMATCH,
    /** The server does not accept new players at the moment ({@link NetworkServer#setJoinable(boolean)}). */
    NOT_JOINABLE,
    /** The server already has its maximum number of players ({@link ServerConfig#getMaxPlayers()}). */
    SERVER_FULL,
    /** The name is empty or longer than 24 characters after trimming, or holds a control character. */
    NAME_INVALID,
    /** Another player has the same name, ignoring case. */
    NAME_TAKEN,
    /** The {@link Authenticator} of the server refused the authentication data. */
    AUTH_FAILED,
    /**
     * The player asks for more changes than the server allows ({@link ServerConfig#withRequestLimit(int, int)}): the
     * refusal of a name request only, never of a join (ADR-0466).
     */
    RATE_LIMITED;

    /** Reasons, by wire code. */
    private static final RejectReason[] REASONS = values();

    /**
     * Returns the reason of a wire code.
     *
     * @param code The wire code.
     * @return The reason, or {@code null} if the code is unknown.
     */
    static RejectReason fromCode(int code)
    {
        RejectReason reason = null;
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
