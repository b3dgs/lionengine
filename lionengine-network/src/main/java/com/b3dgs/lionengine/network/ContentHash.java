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
 * Content hash of a session: the 32-bit FNV-1a hash compared by the server at the join (REQ-NET-005, ADR-0039 section
 * 4, ADR-0103).
 *
 * <p>
 * Over the extra content hash of the configuration as 4 big-endian bytes; the registered message types (ids,
 * deliveries, order) are hashed before it from the batch of the game messages on. Computed the same way by the
 * client from {@link ClientConfig} and by the server from {@link ServerConfig}.
 * </p>
 */
final class ContentHash
{
    /** Offset basis of the 32-bit FNV-1a hash. */
    private static final int OFFSET_BASIS = 0x811C_9DC5;
    /** Prime of the 32-bit FNV-1a hash. */
    private static final int PRIME = 0x0100_0193;

    /**
     * Computes the content hash.
     *
     * @param extraContentHash The extra content hash of the configuration.
     * @return The 32-bit FNV-1a hash of its 4 big-endian bytes.
     */
    static int of(int extraContentHash)
    {
        int hash = OFFSET_BASIS;
        for (int i = NetWriter.INT_BYTES - 1; i >= 0; i--)
        {
            hash ^= (extraContentHash >>> (i * NetWriter.BYTE_BITS)) & NetWriter.BYTE_MASK;
            hash *= PRIME;
        }
        return hash;
    }

    /**
     * Private constructor.
     */
    private ContentHash()
    {
        throw new UnsupportedOperationException();
    }
}
