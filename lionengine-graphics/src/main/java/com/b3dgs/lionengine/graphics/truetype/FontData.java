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

import com.b3dgs.lionengine.DefinitionException;

/**
 * A part of a font file, read as big-endian numbers at offsets from its start. Every read is checked: one outside the
 * part is a {@link DefinitionException} with the file and the table, so that a cut or invalid file never gives another
 * error.
 */
final class FontData
{
    /** Bits of a byte. */
    private static final int BYTE_BITS = 8;
    /** Bits of two bytes. */
    private static final int SHORT_BITS = 16;
    /** Mask of a byte. */
    private static final int BYTE_MASK = 0xFF;
    /** Mask of two bytes. */
    private static final int SHORT_MASK = 0xFFFF;
    /** Bytes of a number of 32 bits. */
    private static final int INT_BYTES = 4;

    /** The file. */
    private final byte[] bytes;
    /** The source of the file, for the errors. */
    private final String source;
    /** The table, for the errors. */
    private final String table;
    /** The offset of the part in the file. */
    private final int start;
    /** The number of bytes of the part. */
    private final int length;

    /**
     * Creates the part that is the whole file.
     *
     * @param bytes The file.
     * @param source The source of the file, for the errors.
     */
    FontData(byte[] bytes, String source)
    {
        this(bytes, source, null, 0, bytes.length);
    }

    /**
     * Creates a part.
     *
     * @param bytes The file.
     * @param source The source of the file, for the errors.
     * @param table The table, for the errors.
     * @param start The offset of the part in the file.
     * @param length The number of bytes of the part.
     */
    private FontData(byte[] bytes, String source, String table, int start, int length)
    {
        super();

        this.bytes = bytes;
        this.source = source;
        this.table = table;
        this.start = start;
        this.length = length;
    }

    /**
     * Returns a table of the file.
     *
     * @param tag The tag of the table, for the errors.
     * @param offset The offset of the table from the start of this part.
     * @param size The number of bytes of the table.
     * @return The table.
     */
    FontData getTable(String tag, int offset, int size)
    {
        final FontData data = new FontData(bytes, source, tag, start, length);
        data.check(offset, size);
        return new FontData(bytes, source, tag, start + offset, size);
    }

    /**
     * Returns the rest of this part from an offset, whose own offsets start there.
     *
     * @param offset The offset, inside the part.
     * @return The rest.
     */
    FontData getRest(int offset)
    {
        check(offset, 0);
        return new FontData(bytes, source, table, start + offset, length - offset);
    }

    /**
     * Returns the number of bytes.
     *
     * @return The number of bytes of the part.
     */
    int getLength()
    {
        return length;
    }

    /**
     * Reads a byte.
     *
     * @param offset The offset.
     * @return The value, from {@code 0} to {@code 255}.
     */
    int getByte(int offset)
    {
        check(offset, 1);
        return bytes[start + offset] & BYTE_MASK;
    }

    /**
     * Reads an unsigned number of 16 bits.
     *
     * @param offset The offset.
     * @return The value, from {@code 0} to {@code 65535}.
     */
    int getUnsigned(int offset)
    {
        check(offset, 2);
        final int at = start + offset;
        return (bytes[at] & BYTE_MASK) << BYTE_BITS | bytes[at + 1] & BYTE_MASK;
    }

    /**
     * Reads a signed number of 16 bits.
     *
     * @param offset The offset.
     * @return The value, from {@code -32768} to {@code 32767}.
     */
    int getSigned(int offset)
    {
        return (short) getUnsigned(offset);
    }

    /**
     * Reads the 32 bits at an offset.
     *
     * @param offset The offset.
     * @return The bits.
     */
    int getInt(int offset)
    {
        check(offset, INT_BYTES);
        return getUnsigned(offset) << SHORT_BITS | getUnsigned(offset + 2) & SHORT_MASK;
    }

    /**
     * Reads an offset or a size of 32 bits.
     *
     * @param offset The offset.
     * @return The value, zero or positive.
     */
    int getSize(int offset)
    {
        final int value = getInt(offset);
        if (value < 0)
        {
            throw error("Size over 2 GiB");
        }
        return value;
    }

    /**
     * Creates the error of this part.
     *
     * @param message The message.
     * @return The error, whose path is the table.
     */
    DefinitionException error(String message)
    {
        return new DefinitionException(message, source, 1, 1, table);
    }

    /**
     * Checks that bytes are inside the part.
     *
     * @param offset The offset of the first one.
     * @param count The number of bytes.
     */
    private void check(int offset, int count)
    {
        if (offset < 0 || count < 0 || offset > length - count)
        {
            throw error("Font data cut or invalid: " + count + " bytes at " + offset + " of " + length);
        }
    }
}
