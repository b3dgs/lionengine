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
 * Cause of a dropped received packet, counted by {@link PacketCodec} (REQ-NET-003, ADR-0039 section 2, ADR-0100).
 *
 * <p>
 * A token or an address that matches no connection is a later cause, counted by the connection batch.
 * </p>
 */
enum DropCause
{
    /** Shorter than the header. */
    TRUNCATED,
    /** Wrong checksum: corrupted, cut after the header, or of another game or protocol version. */
    CHECKSUM,
    /** Unknown packet type. */
    UNKNOWN_TYPE,
    /** Content read past its end or holding a value out of its range. */
    MALFORMED
}
