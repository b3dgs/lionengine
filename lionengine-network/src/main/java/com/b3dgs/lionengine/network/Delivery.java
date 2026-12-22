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
 * Delivery of a game message type (REQ-NET-011, ADR-0039 section 8, ADR-0109).
 *
 * <p>
 * The position of a constant from {@code 0} is part of the content hash ({@link ServerConfig#getContentHash()}), so
 * that the order of the constants is frozen within a protocol version.
 * </p>
 *
 * @since 11.0.0
 */
public enum Delivery
{
    /**
     * Reliable and ordered: each message arrives once, in the order of sending among the reliable messages of the
     * session (the player events included); at most 65,536 bytes written by the codec.
     */
    RELIABLE,
    /**
     * Unreliable and sequenced: a message may be lost, and a message older than the last one delivered of its type is
     * dropped; at most one datagram (the datagram size of the connection less 27 bytes: 1,173 bytes at the default
     * 1,200).
     */
    UNRELIABLE,
    /**
     * Unreliable and sequenced like {@link #UNRELIABLE}, cut into fragments when larger than one datagram: at most
     * {@value Protocol#MAX_FRAGMENTS} fragments of the target connection and 65,536 bytes written by the codec (the 64
     * KiB bound comes first at every datagram size: 56 fragments at the default 1,200, 136 at the lowest 512). The
     * message is lost whole when one of its fragments is lost; its type shares the stream ranks of the unreliable types
     * (ADR-0115).
     */
    UNRELIABLE_FRAGMENTED;
}
