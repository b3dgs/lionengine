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
package com.b3dgs.lionengine.graphics.truetype;

import java.io.ByteArrayOutputStream;

/**
 * Bytes of a font table written by the tests, big-endian.
 */
final class FontBytes
{
    /** The bytes written. */
    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();

    /**
     * Writes bytes.
     *
     * @param values The values.
     * @return These bytes.
     */
    FontBytes bytes(int... values)
    {
        for (final int value : values)
        {
            bytes.write(value);
        }
        return this;
    }

    /**
     * Writes numbers of 16 bits.
     *
     * @param values The values.
     * @return These bytes.
     */
    FontBytes shorts(int... values)
    {
        for (final int value : values)
        {
            bytes(value >> 8, value);
        }
        return this;
    }

    /**
     * Writes numbers of 32 bits.
     *
     * @param values The values.
     * @return These bytes.
     */
    FontBytes ints(int... values)
    {
        for (final int value : values)
        {
            shorts(value >> 16, value);
        }
        return this;
    }

    /**
     * Writes a text.
     *
     * @param text The text, ASCII.
     * @return These bytes.
     */
    FontBytes text(String text)
    {
        for (int i = 0; i < text.length(); i++)
        {
            bytes(text.charAt(i));
        }
        return this;
    }

    /**
     * Writes bytes already made.
     *
     * @param values The bytes.
     * @return These bytes.
     */
    FontBytes add(byte[] values)
    {
        bytes.writeBytes(values);
        return this;
    }

    /**
     * Returns the number of bytes written.
     *
     * @return The number of bytes.
     */
    int size()
    {
        return bytes.size();
    }

    /**
     * Returns the bytes written.
     *
     * @return The bytes.
     */
    byte[] toBytes()
    {
        return bytes.toByteArray();
    }
}
