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

import java.nio.charset.StandardCharsets;

/**
 * Content hash of a session: the 32-bit FNV-1a hash compared by the server at the join (REQ-NET-005, REQ-NET-011,
 * ADR-0039 sections 4 and 8, ADR-0103, ADR-0109).
 *
 * <p>
 * Over the registered message types (ids, deliveries, order), then the extra content hash of the configuration as 4
 * big-endian bytes (ADR-0109). Computed the same way by the client from {@link ClientConfig} and by the server from
 * {@link ServerConfig}.
 * </p>
 */
final class ContentHash
{
    /** Offset basis of the 32-bit FNV-1a hash. */
    private static final int OFFSET_BASIS = 0x811C_9DC5;
    /** Prime of the 32-bit FNV-1a hash. */
    private static final int PRIME = 0x0100_0193;

    /**
     * Computes the content hash: the 32-bit FNV-1a hash of each type in registration order (the UTF-8 bytes of its id,
     * a {@code 0} byte, the position of its delivery as one byte), then of the 4 big-endian bytes of the extra content
     * hash; without type, the hash of the extra content hash alone (ADR-0103 decision 5, ADR-0109).
     *
     * @param types The registered message types.
     * @param extraContentHash The extra content hash of the configuration.
     * @return The content hash.
     */
    static int of(MessageTypes types, int extraContentHash)
    {
        int hash = OFFSET_BASIS;
        for (int i = 0; i < types.size(); i++)
        {
            for (final byte value : types.getId(i).getBytes(StandardCharsets.UTF_8))
            {
                hash = mix(hash, value);
            }
            hash = mix(hash, 0);
            hash = mix(hash, types.getDelivery(i).ordinal());
        }
        for (int i = NetWriter.INT_BYTES - 1; i >= 0; i--)
        {
            hash = mix(hash, extraContentHash >>> (i * NetWriter.BYTE_BITS));
        }
        return hash;
    }

    /**
     * Mixes one byte into a hash.
     *
     * @param hash The hash.
     * @param value The byte, its low 8 bits.
     * @return The hash.
     */
    private static int mix(int hash, int value)
    {
        return (hash ^ (value & NetWriter.BYTE_MASK)) * PRIME;
    }

    /**
     * Private constructor.
     */
    private ContentHash()
    {
        throw new UnsupportedOperationException();
    }
}
