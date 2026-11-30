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

import java.util.Arrays;

/**
 * Wire data of the tests: bytes from their hexadecimal form, strings from their UTF-16 code units (unpaired
 * surrogates included), the bytes written by a writer.
 */
final class WireData
{
    /** A supplementary character: two UTF-16 code units, four UTF-8 bytes. */
    static final String SMILE = text(0xD83D, 0xDE00);

    /**
     * Private constructor.
     */
    private WireData()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the bytes written.
     *
     * @param writer The writer.
     * @return A copy of the bytes written.
     */
    static byte[] written(NetWriter writer)
    {
        return Arrays.copyOf(writer.getBuffer(), writer.getSize());
    }

    /**
     * Returns bytes from their unsigned values.
     *
     * @param values The unsigned values.
     * @return The bytes.
     */
    static byte[] bytes(int... values)
    {
        final byte[] bytes = new byte[values.length];
        for (int i = 0; i < values.length; i++)
        {
            bytes[i] = (byte) values[i];
        }
        return bytes;
    }

    /**
     * Returns bytes from their hexadecimal form.
     *
     * @param hex The bytes, two hexadecimal digits each.
     * @return The bytes.
     */
    static byte[] hex(String hex)
    {
        final byte[] bytes = new byte[hex.length() / 2];
        for (int i = 0; i < bytes.length; i++)
        {
            bytes[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return bytes;
    }

    /**
     * Returns a string from its UTF-16 code units, unpaired surrogates included.
     *
     * @param units The code units.
     * @return The string.
     */
    static String text(int... units)
    {
        final char[] chars = new char[units.length];
        for (int i = 0; i < units.length; i++)
        {
            chars[i] = (char) units[i];
        }
        return new String(chars);
    }

    /**
     * Returns a string from its UTF-16 code units in hexadecimal, separated by spaces.
     *
     * @param units The code units, for example {@code "0061 D83D"}.
     * @return The string.
     */
    static String text(String units)
    {
        final String[] parts = units.split(" ");
        final int[] values = new int[parts.length];
        for (int i = 0; i < parts.length; i++)
        {
            values[i] = Integer.parseInt(parts[i], 16);
        }
        return text(values);
    }
}
