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
package com.b3dgs.lionengine.multiplayer;

import java.nio.charset.StandardCharsets;

/**
 * The 32-bit FNV-1a hash of the registrations of a schema, fed byte by byte (REQ-MP-005, ADR-0113).
 */
final class SchemaHash
{
    /** First value of an FNV-1a hash of 32 bits. */
    static final int OFFSET_BASIS = 0x811C_9DC5;
    /** Kind byte of a replicated trait. */
    static final int TRAIT = 1;
    /** Kind byte of an object type. */
    static final int OBJECT_TYPE = 2;
    /** Kind byte of a predicted object type. */
    static final int PREDICTED_TYPE = 3;
    /** Kind byte of a digital action. */
    static final int DIGITAL_ACTION = 4;
    /** Kind byte of an analog action. */
    static final int ANALOG_ACTION = 5;
    /** Prime of an FNV-1a hash of 32 bits. */
    private static final int PRIME = 0x0100_0193;

    /** Current value. */
    private int value = OFFSET_BASIS;

    /**
     * Creates a hash at its first value.
     */
    SchemaHash()
    {
        super();
    }

    /**
     * Adds a byte.
     *
     * @param data The byte, its low 8 bits.
     */
    void add(int data)
    {
        value ^= data & 0xFF;
        value *= PRIME;
    }

    /**
     * Adds a name: its UTF-8 bytes, then a {@code 0} byte.
     *
     * @param name The id of a type or the name of an action.
     */
    void addName(String name)
    {
        final byte[] bytes = name.getBytes(StandardCharsets.UTF_8);
        for (final byte data : bytes)
        {
            add(data);
        }
        add(0);
    }

    /**
     * Returns the hash.
     *
     * @return The hash of the bytes added.
     */
    int get()
    {
        return value;
    }
}
