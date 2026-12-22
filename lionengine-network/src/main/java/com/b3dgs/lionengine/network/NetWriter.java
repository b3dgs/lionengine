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
 * Writes wire values into a byte array allocated once at creation (REQ-NET-015, ADR-0039 section 9, ADR-0100,
 * ADR-0466).
 *
 * <p>
 * Every value is big-endian. Fixed sizes: a {@code byte}, a {@code boolean} (one byte, {@code 0} or {@code 1}), an
 * {@code int} (4 bytes), a {@code long} (8 bytes), a {@code float} (4 bytes) and a {@code double} (8 bytes) as their
 * exact IEEE 754 bits (raw bits: a NaN keeps its payload). A variable-length integer (varint) is unsigned LEB128: 7
 * bits per byte, the least significant group first, the high bit set on every byte but the last; an {@code int} takes
 * 1 to 5 bytes, a {@code long} 1 to 10, and a negative value written unsigned takes the longest form. The signed forms
 * map the value with zigzag first ({@code 0, -1, 1, -2, 2} to {@code 0, 1, 2, 3, 4}), so that a small negative value
 * stays short. A string is its UTF-8 byte count as an unsigned varint, followed by its UTF-8 bytes.
 * </p>
 *
 * <p>
 * A write that does not fit in the remaining capacity, or with an invalid argument, throws an
 * {@link IllegalArgumentException} and writes nothing: the content is larger than its packet or message allows
 * (ADR-0039 section 8). No write allocates. {@link NetReader} reads the values back. Runtime thread; not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class NetWriter
{
    /** Bytes of an {@code int}. */
    static final int INT_BYTES = 4;
    /** Bytes of a {@code long}. */
    static final int LONG_BYTES = 8;
    /** Bits of a byte. */
    static final int BYTE_BITS = 8;
    /** Mask of a byte. */
    static final int BYTE_MASK = 0xFF;
    /** Bits of a varint group. */
    static final int GROUP_BITS = 7;
    /** Mask of the value bits of a varint byte. */
    static final int GROUP_MASK = 0x7F;
    /** Bit of a varint byte telling that another byte follows. */
    static final int GROUP_MORE = 0x80;
    /** First code unit encoded on two UTF-8 bytes. */
    static final int UTF8_TWO_BYTES = 0x80;
    /** First code unit encoded on three UTF-8 bytes. */
    static final int UTF8_THREE_BYTES = 0x800;
    /** Bytes of a UTF-8 sequence of three bytes. */
    static final int UTF8_THREE = 3;
    /** Bytes of a UTF-8 sequence of four bytes, a supplementary code point (a surrogate pair). */
    static final int UTF8_FOUR = 4;
    /** Bits carried by a UTF-8 continuation byte. */
    static final int UTF8_CONTINUATION_BITS = 6;
    /** Mask of the bits carried by a UTF-8 continuation byte. */
    static final int UTF8_CONTINUATION_MASK = 0x3F;
    /** Marker of a UTF-8 continuation byte. */
    static final int UTF8_CONTINUATION = 0x80;
    /** Marker of the lead byte of a UTF-8 sequence of two bytes. */
    static final int UTF8_LEAD_TWO = 0xC0;
    /** Marker of the lead byte of a UTF-8 sequence of three bytes. */
    static final int UTF8_LEAD_THREE = 0xE0;
    /** Marker of the lead byte of a UTF-8 sequence of four bytes. */
    static final int UTF8_LEAD_FOUR = 0xF0;

    /** Shift of the sign bit of an {@code int}. */
    private static final int INT_SIGN_SHIFT = 31;
    /** Shift of the sign bit of a {@code long}. */
    private static final int LONG_SIGN_SHIFT = 63;
    /** Error message of an invalid capacity. */
    private static final String ERROR_CAPACITY = "Invalid capacity: ";
    /** Error message of a write past the capacity. */
    private static final String ERROR_OVERFLOW = "Write past the capacity: ";
    /** Error message of a missing array or of a range out of it. */
    private static final String ERROR_RANGE = "Missing array or range out of it: ";
    /** Error message of an invalid maximum length. */
    private static final String ERROR_MAX_LENGTH = "Invalid maximum length: ";
    /** Error message of a missing string. */
    private static final String ERROR_NULL = "Missing string";
    /** Error message of a string longer than its maximum. */
    private static final String ERROR_TOO_LONG = "String longer than its maximum: ";
    /** Error message of a string holding an unpaired surrogate. */
    private static final String ERROR_SURROGATE = "String with an unpaired surrogate";

    /**
     * Returns the bytes of an unsigned varint, as {@link #writeVarInt(int)} writes it, to compute the size of a message
     * before writing it.
     *
     * @param value The value, taken as unsigned.
     * @return The bytes, from {@code 1} to {@code 5}.
     */
    public static int varIntBytes(int value)
    {
        int bytes = 1;
        int rest = value >>> GROUP_BITS;
        while (rest != 0)
        {
            bytes++;
            rest >>>= GROUP_BITS;
        }
        return bytes;
    }

    /**
     * Returns the bytes of an unsigned varint of a {@code long}.
     *
     * @param value The value, taken as unsigned.
     * @return The bytes, from {@code 1} to {@code 10}.
     */
    static int varLongBytes(long value)
    {
        int bytes = 1;
        long rest = value >>> GROUP_BITS;
        while (rest != 0L)
        {
            bytes++;
            rest >>>= GROUP_BITS;
        }
        return bytes;
    }

    /**
     * Checks a range of an array.
     *
     * @param data The array.
     * @param offset The index of the first byte.
     * @param length The number of bytes.
     * @throws IllegalArgumentException If the array is {@code null} or the range is not inside it.
     */
    private static void checkRange(byte[] data, int offset, int length)
    {
        if (data == null || offset < 0 || length < 0 || offset > data.length - length)
        {
            throw new IllegalArgumentException(ERROR_RANGE + offset + ", " + length);
        }
    }

    /**
     * Maps a signed {@code int} with zigzag: {@code 0, -1, 1, -2} to {@code 0, 1, 2, 3}.
     *
     * @param value The signed value.
     * @return The unsigned value.
     */
    static int zigzag(int value)
    {
        return (value << 1) ^ (value >> INT_SIGN_SHIFT);
    }

    /**
     * Maps a signed {@code long} with zigzag: {@code 0, -1, 1, -2} to {@code 0, 1, 2, 3}.
     *
     * @param value The signed value.
     * @return The unsigned value.
     */
    static long zigzag(long value)
    {
        return (value << 1) ^ (value >> LONG_SIGN_SHIFT);
    }

    /**
     * Returns the UTF-8 byte count of a string.
     *
     * @param value The string (never {@code null}).
     * @return The byte count, or {@code -1} if the string holds an unpaired surrogate.
     */
    static long utf8Bytes(String value)
    {
        final int length = value.length();
        long bytes = 0L;
        int index = 0;
        while (index < length && bytes >= 0L)
        {
            final char c = value.charAt(index);
            if (c < UTF8_TWO_BYTES)
            {
                bytes++;
            }
            else if (c < UTF8_THREE_BYTES)
            {
                bytes += 2;
            }
            else if (!Character.isSurrogate(c))
            {
                bytes += UTF8_THREE;
            }
            else if (isSurrogatePair(value, index))
            {
                bytes += UTF8_FOUR;
                index++;
            }
            else
            {
                bytes = -1L;
            }
            index++;
        }
        return bytes;
    }

    /**
     * Tells whether a high surrogate followed by a low surrogate starts at an index.
     *
     * @param value The string.
     * @param index The index of the first code unit.
     * @return {@code true} for a surrogate pair.
     */
    private static boolean isSurrogatePair(String value, int index)
    {
        return Character.isHighSurrogate(value.charAt(index))
               && index + 1 < value.length()
               && Character.isLowSurrogate(value.charAt(index + 1));
    }

    /**
     * Returns a UTF-8 continuation byte.
     *
     * @param codePoint The code point.
     * @param group The group of 6 bits, {@code 0} for the lowest.
     * @return The continuation byte, in {@code [0x80, 0xBF]}.
     */
    private static int continuation(int codePoint, int group)
    {
        return UTF8_CONTINUATION | ((codePoint >> (UTF8_CONTINUATION_BITS * group)) & UTF8_CONTINUATION_MASK);
    }

    /** The bytes, allocated once. */
    private final byte[] buffer;
    /** Bytes written. */
    private int size;

    /**
     * Creates a writer, allocating its array.
     *
     * @param capacity The capacity, in bytes, at least {@code 1}.
     * @throws IllegalArgumentException If the capacity is less than {@code 1}.
     */
    public NetWriter(int capacity)
    {
        if (capacity < 1)
        {
            throw new IllegalArgumentException(ERROR_CAPACITY + capacity);
        }
        buffer = new byte[capacity];
    }

    /**
     * Returns the capacity.
     *
     * @return The capacity, in bytes.
     */
    public int getCapacity()
    {
        return buffer.length;
    }

    /**
     * Returns the bytes written since the creation or the last {@link #clear()}.
     *
     * @return The bytes written.
     */
    public int getSize()
    {
        return size;
    }

    /**
     * Returns the bytes that can still be written.
     *
     * @return The remaining bytes.
     */
    public int getRemaining()
    {
        return buffer.length - size;
    }

    /**
     * Forgets the bytes written, so that the next write starts at the beginning.
     */
    public void clear()
    {
        size = 0;
    }

    /**
     * Writes a byte.
     *
     * @param value The value.
     * @throws IllegalArgumentException If the byte does not fit.
     */
    public void writeByte(byte value)
    {
        ensure(1);
        put(value);
    }

    /**
     * Writes a boolean as one byte, {@code 1} for {@code true} and {@code 0} for {@code false}.
     *
     * @param value The value.
     * @throws IllegalArgumentException If the byte does not fit.
     */
    public void writeBoolean(boolean value)
    {
        ensure(1);
        put(Boolean.compare(value, false));
    }

    /**
     * Writes an {@code int} on 4 bytes.
     *
     * @param value The value.
     * @throws IllegalArgumentException If the bytes do not fit.
     */
    public void writeInt(int value)
    {
        ensure(INT_BYTES);
        putInt(size, value);
        size += INT_BYTES;
    }

    /**
     * Writes a {@code long} on 8 bytes.
     *
     * @param value The value.
     * @throws IllegalArgumentException If the bytes do not fit.
     */
    public void writeLong(long value)
    {
        ensure(LONG_BYTES);
        for (int i = LONG_BYTES - 1; i >= 0; i--)
        {
            put((int) (value >>> (i * BYTE_BITS)));
        }
    }

    /**
     * Writes an {@code int} as an unsigned varint: 1 byte up to {@code 127}, 5 bytes for a negative value.
     *
     * @param value The value, taken as unsigned.
     * @throws IllegalArgumentException If the bytes do not fit.
     */
    public void writeVarInt(int value)
    {
        ensure(varIntBytes(value));
        int rest = value;
        while ((rest & ~GROUP_MASK) != 0)
        {
            put((rest & GROUP_MASK) | GROUP_MORE);
            rest >>>= GROUP_BITS;
        }
        put(rest);
    }

    /**
     * Writes an {@code int} as a zigzag varint: 1 byte in {@code [-64, 63]}.
     *
     * @param value The value.
     * @throws IllegalArgumentException If the bytes do not fit.
     */
    public void writeSignedVarInt(int value)
    {
        writeVarInt(zigzag(value));
    }

    /**
     * Writes a {@code long} as an unsigned varint: 1 byte up to {@code 127}, 10 bytes for a negative value.
     *
     * @param value The value, taken as unsigned.
     * @throws IllegalArgumentException If the bytes do not fit.
     */
    public void writeVarLong(long value)
    {
        ensure(varLongBytes(value));
        long rest = value;
        while ((rest & ~GROUP_MASK) != 0L)
        {
            put((int) ((rest & GROUP_MASK) | GROUP_MORE));
            rest >>>= GROUP_BITS;
        }
        put((int) rest);
    }

    /**
     * Writes a {@code long} as a zigzag varint: 1 byte in {@code [-64, 63]}.
     *
     * @param value The value.
     * @throws IllegalArgumentException If the bytes do not fit.
     */
    public void writeSignedVarLong(long value)
    {
        writeVarLong(zigzag(value));
    }

    /**
     * Writes a {@code float} as its exact IEEE 754 bits on 4 bytes.
     *
     * @param value The value, NaN payloads included.
     * @throws IllegalArgumentException If the bytes do not fit.
     */
    public void writeFloat(float value)
    {
        writeInt(Float.floatToRawIntBits(value));
    }

    /**
     * Writes a {@code double} as its exact IEEE 754 bits on 8 bytes.
     *
     * @param value The value, NaN payloads included.
     * @throws IllegalArgumentException If the bytes do not fit.
     */
    public void writeDouble(double value)
    {
        writeLong(Double.doubleToRawLongBits(value));
    }

    /**
     * Writes a string: its UTF-8 byte count as an unsigned varint, then its UTF-8 bytes. The reader refuses a string
     * longer than the maximum it is given, so the same maximum is checked here.
     *
     * @param value The string (never {@code null}), without unpaired surrogate.
     * @param maxLength The maximum length, in UTF-16 code units ({@link String#length()}), not negative.
     * @throws IllegalArgumentException If the string is {@code null}, longer than {@code maxLength} or holds an
     *             unpaired surrogate, if {@code maxLength} is negative, or if the bytes do not fit.
     */
    public void writeString(String value, int maxLength)
    {
        if (maxLength < 0)
        {
            throw new IllegalArgumentException(ERROR_MAX_LENGTH + maxLength);
        }
        if (value == null)
        {
            throw new IllegalArgumentException(ERROR_NULL);
        }
        if (value.length() > maxLength)
        {
            throw new IllegalArgumentException(ERROR_TOO_LONG + value.length() + " > " + maxLength);
        }
        final long bytes = utf8Bytes(value);
        if (bytes < 0L)
        {
            throw new IllegalArgumentException(ERROR_SURROGATE);
        }
        final int count = (int) bytes;
        ensure(varIntBytes(count) + (long) count);
        writeVarInt(count);
        encode(value);
    }

    /**
     * Writes the low 16 bits of an {@code int} on 2 bytes: a sequence number or an acknowledgement.
     *
     * @param value The value, its low 16 bits written.
     * @throws IllegalArgumentException If the bytes do not fit.
     */
    void writeShort(int value)
    {
        ensure(2);
        put(value >>> BYTE_BITS);
        put(value);
    }

    /**
     * Writes bytes as they are, without their count: a codec whose reader cannot know it writes it before, with
     * {@link #writeVarInt(int)}. {@link NetReader#readBytes(byte[], int, int)} reads them back.
     *
     * @param data The bytes (never {@code null}), copied.
     * @param offset The index of the first byte in {@code data}.
     * @param length The number of bytes, not negative.
     * @throws IllegalArgumentException If {@code data} is {@code null}, the range is not inside it, or the bytes do not
     *             fit.
     */
    public void writeBytes(byte[] data, int offset, int length)
    {
        checkRange(data, offset, length);
        ensure(length);
        System.arraycopy(data, offset, buffer, size, length);
        size += length;
    }

    /**
     * Copies the bytes written so far, {@link #getSize()} of them, into an array, for a program that keeps the encoded
     * form of a value.
     *
     * @param target The array (never {@code null}).
     * @param offset The index in {@code target} of the first byte.
     * @throws IllegalArgumentException If {@code target} is {@code null} or the bytes do not fit in it from
     *             {@code offset}.
     */
    public void copyTo(byte[] target, int offset)
    {
        checkRange(target, offset, size);
        System.arraycopy(buffer, 0, target, offset, size);
    }

    /**
     * Replaces 4 bytes already written: the checksum of a packet, written last.
     *
     * @param index The index of the first byte, with {@code index + 4} at most the size.
     * @param value The value.
     */
    void setInt(int index, int value)
    {
        putInt(index, value);
    }

    /**
     * Returns the array, shared and not copied, for the packet checksum of the module.
     *
     * @return The array, valid from {@code 0} to the size.
     */
    byte[] getBuffer()
    {
        return buffer;
    }

    /**
     * Stores an {@code int} on 4 bytes.
     *
     * @param index The index of the first byte.
     * @param value The value.
     */
    private void putInt(int index, int value)
    {
        for (int i = 0; i < INT_BYTES; i++)
        {
            buffer[index + i] = (byte) (value >>> ((INT_BYTES - 1 - i) * BYTE_BITS));
        }
    }

    /**
     * Stores a byte at the size, which grows by one; the room was checked.
     *
     * @param value The byte, its low 8 bits stored.
     */
    private void put(int value)
    {
        buffer[size] = (byte) value;
        size++;
    }

    /**
     * Encodes the code units of a string checked by {@link #utf8Bytes(String)}.
     *
     * @param value The string, without unpaired surrogate, whose bytes fit.
     */
    private void encode(String value)
    {
        final int length = value.length();
        int index = 0;
        while (index < length)
        {
            final char c = value.charAt(index);
            if (c < UTF8_TWO_BYTES)
            {
                put(c);
            }
            else if (c < UTF8_THREE_BYTES)
            {
                put(UTF8_LEAD_TWO | (c >> UTF8_CONTINUATION_BITS));
                put(continuation(c, 0));
            }
            else if (Character.isSurrogate(c))
            {
                final int codePoint = Character.toCodePoint(c, value.charAt(index + 1));
                put(UTF8_LEAD_FOUR | (codePoint >> (UTF8_CONTINUATION_BITS * UTF8_THREE)));
                put(continuation(codePoint, 2));
                put(continuation(codePoint, 1));
                put(continuation(codePoint, 0));
                index++;
            }
            else
            {
                put(UTF8_LEAD_THREE | (c >> (UTF8_CONTINUATION_BITS * 2)));
                put(continuation(c, 1));
                put(continuation(c, 0));
            }
            index++;
        }
    }

    /**
     * Checks that bytes fit in the remaining capacity.
     *
     * @param bytes The bytes to write.
     * @throws IllegalArgumentException If they do not fit.
     */
    private void ensure(long bytes)
    {
        if (bytes > buffer.length - size)
        {
            throw new IllegalArgumentException(ERROR_OVERFLOW + bytes + " bytes at " + size + " of " + buffer.length);
        }
    }
}
