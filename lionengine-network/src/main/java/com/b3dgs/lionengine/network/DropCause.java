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
 * Cause of a received packet that was dropped and counted instead of being processed (REQ-NET-003, REQ-NET-012,
 * REQ-NET-013, REQ-NET-014, ADR-0039 sections 2, 4 and 11, ADR-0100, ADR-0103, ADR-0110).
 *
 * <p>
 * A received packet is checked in this order: its size, its checksum, its type, then, by the session, its sender,
 * its token or nonce, its sequence, and its content. Nothing is thrown into game code. The counts are read per
 * connection with {@link ConnectionStats#getDrops(DropCause)}, for the senders without a connection with
 * {@link NetworkServer#getDrops(DropCause)}, and for the answers to a discovery with
 * {@link Discovery#getDrops(DropCause)}.
 * </p>
 *
 * @since 11.0.0
 */
public enum DropCause
{
    /** Shorter than the 21-byte header. */
    TRUNCATED,
    /** Wrong checksum: corrupted, cut after the header, or of another game or protocol version. */
    CHECKSUM,
    /** Unknown packet type. */
    UNKNOWN_TYPE,
    /** Content read past its end, holding a value out of its range, or a connect or information request not padded. */
    MALFORMED,
    /** Session token, or nonce of a join, not the one of the connection of the sender. */
    TOKEN,
    /** Sender without a connection: unknown to the server, or not the server of a client. */
    ADDRESS,
    /** Sequence already received, or more than 32 older than the newest one received. */
    DUPLICATE,
    /** Packet type not expected in the state of the connection, such as data before the acceptance. */
    UNEXPECTED,
    /**
     * Over a limit of the receiver: an information request from an address answered less than 0.1 s before, or from
     * a new address while the server keeps the answer times of 256 addresses; an answer beyond the 256 servers a
     * {@link Discovery} keeps (ADR-0110).
     */
    LIMIT
}
