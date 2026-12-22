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
 * 32-bit FNV-1a hash fed value by value, for what a server and its clients must share: the content hash a server
 * compares at the join ({@link ServerConfig#getContentHash()}, REQ-NET-005, REQ-NET-011, ADR-0039 sections 4 and 8,
 * ADR-0103, ADR-0109), the hash of a replication schema of {@code multiplayer}, and the extra content hash of a game
 * ({@link ServerConfig#withExtraContentHash(int)}), such as the one of its rules or of its level (ADR-0474).
 *
 * <p>
 * The same values added in the same order give the same hash on every platform. It finds a difference between two
 * honest sides; it protects from nothing, since a content of any hash is easy to build. Any thread; not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class ContentHash
{
    /** Offset basis of the 32-bit FNV-1a hash. */
    private static final int OFFSET_BASIS = 0x811C_9DC5;
    /** Prime of the 32-bit FNV-1a hash. */
    private static final int PRIME = 0x0100_0193;

    /**
     * Computes the content hash of a configuration: each type in registration order (its id as
     * {@link #addText(String)}, the position of its delivery as one byte), then the extra content hash as
     * {@link #addInt(int)}; without type, the hash of the extra content hash alone (ADR-0103 decision 5, ADR-0109).
     *
     * @param types The registered message types.
     * @param extraContentHash The extra content hash of the configuration.
     * @return The content hash.
     */
    static int of(MessageTypes types, int extraContentHash)
    {
        final ContentHash hash = new ContentHash();
        for (int i = 0; i < types.size(); i++)
        {
            hash.addText(types.getId(i));
            hash.addByte(types.getDelivery(i).ordinal());
        }
        hash.addInt(extraContentHash);
        return hash.get();
    }

    /** Current value. */
    private int current = OFFSET_BASIS;

    /**
     * Creates the hash of nothing, the offset basis of FNV-1a ({@code 0x811C9DC5}).
     */
    public ContentHash()
    {
        super();
    }

    /**
     * Adds a byte.
     *
     * @param value The byte, its low 8 bits.
     */
    public void addByte(int value)
    {
        current = (current ^ (value & NetWriter.BYTE_MASK)) * PRIME;
    }

    /**
     * Adds an integer: its 4 bytes, big-endian.
     *
     * @param value The integer.
     */
    public void addInt(int value)
    {
        for (int i = NetWriter.INT_BYTES - 1; i >= 0; i--)
        {
            addByte(value >>> (i * NetWriter.BYTE_BITS));
        }
    }

    /**
     * Adds a text: its UTF-8 bytes, then a {@code 0} byte, so that two texts added in a row differ from their
     * concatenation.
     *
     * @param text The text, such as the id of a type.
     * @throws IllegalArgumentException If {@code text} is {@code null}.
     */
    public void addText(String text)
    {
        if (text == null)
        {
            throw new IllegalArgumentException("Missing text");
        }
        for (final byte value : text.getBytes(StandardCharsets.UTF_8))
        {
            addByte(value);
        }
        addByte(0);
    }

    /**
     * Returns the hash of what was added so far.
     *
     * @return The hash, any {@code int}.
     */
    public int get()
    {
        return current;
    }
}
