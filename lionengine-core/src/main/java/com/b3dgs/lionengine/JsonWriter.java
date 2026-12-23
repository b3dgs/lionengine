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
package com.b3dgs.lionengine;

import java.util.Arrays;

/**
 * Streaming JSON writer, the counterpart of {@link JsonReader} (ADR-0189, ADR-0190, REQ-SAVE-001).
 *
 * <p>
 * The game drives the writer value by value: {@link #beginObject()}, {@link #name(String)} then a value for each
 * member, {@link #endObject()}; {@link #beginArray()}, a value for each element, {@link #endArray()}; one root value
 * per document. No tree of values is built. Values: {@code long} (an {@code int} is written as a {@code long}),
 * {@code double}, {@code boolean}, string and {@code null}; {@link #value(JsonValue)} writes back a value read, with
 * everything it holds. Every call returns the writer, so that calls chain.
 * </p>
 *
 * <p>
 * The output is standard JSON (RFC 8259) in UTF-8 without a byte-order mark, which the strict reader reads back to
 * equal values: a {@code long} as {@link JsonValue.Kind#LONG}, a {@code double} as {@link JsonValue.Kind#DOUBLE}
 * with the same value ({@code -0.0} included), members in the order written. The layout is made for a file read by
 * people: two spaces of indentation per level, one member or element per line, {@code ": "} after a member name,
 * {@code \n} line ends and a final {@code \n}; an empty object is {@code {}} and an empty array {@code []}. A writer of
 * {@link #compact()} puts the same document on one line, without any space or line end between its tokens or after it
 * (ADR-0480), for a message of a protocol that carries one message per line. Strings escape {@code "} and {@code \},
 * write {@code \b}, {@code \f}, {@code \n}, {@code \r} and {@code \t} for those controls and
 * {@code \}{@code u00XX} with lower-case hexadecimal digits for the other characters below {@code U+0020}; every
 * other character, {@code /} included, is written as is. A {@code long} is written in decimal, a {@code double}
 * as {@link Double#toString(double)} gives it (always with a {@code .} or an {@code E}).
 * </p>
 *
 * <p>
 * A refused call writes nothing and leaves the writer as it was, so the document can go on. Refused with
 * {@link IllegalArgumentException}: a {@code null} name, string or value, a {@code double} that is {@code NaN} or
 * infinite, a name or string with a lone surrogate or longer than {@link JsonReader#DEFAULT_MAX_STRING_LENGTH}
 * characters. Refused with {@link IllegalStateException}: a name used twice in one object, a value without a name
 * inside an object, a name outside an object or right after another name, an end that does not match the open object or
 * array (or that follows a name without its value), a second root value, a nesting deeper than
 * {@link JsonReader#DEFAULT_MAX_DEPTH}, a document growing past {@link JsonReader#DEFAULT_MAX_DOCUMENT_SIZE} bytes, and
 * asking for the bytes of an unfinished document.
 * </p>
 *
 * <p>
 * {@link #toBytes()} gives the finished document as a new array owned by the caller; {@link #reset()} empties the
 * writer to write another document with the same buffer. Once the buffer is large enough, a reset writer allocates
 * nothing for names, {@code long} values, booleans, {@code null} and strings; a {@code double} allocates its text.
 * Names are kept by reference until their object ends, to refuse duplicates. Not thread-safe: one thread at a time.
 * </p>
 *
 * @since 11.0.0
 */
public final class JsonWriter
{
    /** Error: a {@code null} member name. */
    static final String ERROR_NULL_NAME = "Name must not be null";
    /** Error: a {@code null} string value. */
    static final String ERROR_NULL_STRING = "String must not be null, use nullValue()";
    /** Error: a {@code null} value read from a document. */
    static final String ERROR_NULL_VALUE = "Value must not be null, use nullValue()";
    /** Error start: a {@code NaN} or infinite {@code double}. */
    static final String ERROR_NOT_FINITE = "NaN and Infinity are not allowed: ";
    /** Error start: a lone surrogate, followed by its index in the string. */
    static final String ERROR_SURROGATE = "Unpaired surrogate at index ";
    /** Error start: a string beyond the length limit. */
    static final String ERROR_STRING_LENGTH = "String longer than the limit of ";
    /** Error start: a name already used in the open object. */
    static final String ERROR_DUPLICATE_NAME = "Duplicate name: ";
    /** Error: a value inside an object without its member name. */
    static final String ERROR_NAME_EXPECTED = "Expected a member name";
    /** Error: a member name outside an object. */
    static final String ERROR_NAME_OUTSIDE_OBJECT = "Member name outside an object";
    /** Error: a member name, or the end of the object, right after a member name. */
    static final String ERROR_VALUE_EXPECTED = "Expected a value after the member name";
    /** Error: an end of object without an open object at the top. */
    static final String ERROR_END_OBJECT = "No open object to end";
    /** Error: an end of array without an open array at the top. */
    static final String ERROR_END_ARRAY = "No open array to end";
    /** Error: a value after the root value. */
    static final String ERROR_SECOND_ROOT = "Document already has its root value";
    /** Error start: a nesting beyond the depth limit. */
    static final String ERROR_DEPTH = "Nesting deeper than the limit of ";
    /** Error start: a document beyond the size limit. */
    static final String ERROR_DOCUMENT_SIZE = "Document larger than the limit of ";
    /** Error: the bytes of an unfinished document. */
    static final String ERROR_UNFINISHED = "Document not finished";
    /** Initial buffer capacity, in bytes; the buffer doubles when needed, up to the document size limit. */
    static final int INITIAL_CAPACITY = 1024;
    /** Initial capacity of the open member names, and of their hash table. */
    static final int INITIAL_NAMES = 16;

    /** End of the size error. */
    private static final String BYTES = " bytes";
    /** End of the string length error. */
    private static final String CHARACTERS = " characters";
    /** Literal {@code null}. */
    private static final String LITERAL_NULL = "null";
    /** Lower-case hexadecimal digits of {@code \}{@code u} escapes. */
    private static final String HEX_DIGITS = "0123456789abcdef";
    /** Characters written as a two-character escape. */
    private static final String ESCAPED = "\"\\\b\f\n\r\t";
    /** Escape letters of {@link #ESCAPED}, in the same order. */
    private static final String ESCAPE_LETTERS = "\"\\bfnrt";
    /** First character written as is in a string. */
    private static final char FIRST_PRINTABLE = 0x20;
    /** Largest character encoded in one UTF-8 byte. */
    private static final char LAST_ONE_BYTE = 0x7F;
    /** Largest character encoded in two UTF-8 bytes. */
    private static final char LAST_TWO_BYTES = 0x7FF;
    /** Bytes of a {@code \}{@code u00XX} escape. */
    private static final int UNICODE_ESCAPE_BYTES = 6;
    /** UTF-8 bytes of a character of the basic plane above {@link #LAST_TWO_BYTES}. */
    private static final int THREE_BYTES = 3;
    /** UTF-8 bytes of a supplementary character (a surrogate pair). */
    private static final int FOUR_BYTES = 4;
    /** Bits of one UTF-8 continuation byte. */
    private static final int CONTINUATION_BITS = 6;
    /** Payload mask of a continuation byte. */
    private static final int CONTINUATION_MASK = 0x3F;
    /** Marker of a continuation byte. */
    private static final int CONTINUATION = 0x80;
    /** Marker of the first byte of a two-byte sequence. */
    private static final int LEAD_TWO = 0xC0;
    /** Marker of the first byte of a three-byte sequence. */
    private static final int LEAD_THREE = 0xE0;
    /** Marker of the first byte of a four-byte sequence. */
    private static final int LEAD_FOUR = 0xF0;
    /** Shift of the high nibble of a byte. */
    private static final int NIBBLE_BITS = 4;
    /** Mask of a nibble. */
    private static final int NIBBLE_MASK = 0xF;
    /** Prefix of a {@code \}{@code u00XX} escape. */
    private static final String UNICODE_ESCAPE = "\\u00";
    /** Separator after a member name. */
    private static final String NAME_SEPARATOR = ": ";
    /** Separator after a member name in a compact document. */
    private static final String NAME_SEPARATOR_COMPACT = ":";
    /** Decimal radix. */
    private static final int DECIMAL_RADIX = 10;
    /** Spaces of indentation per level. */
    private static final int INDENT = 2;
    /** Shift of the hash spreading. */
    private static final int HASH_SPREAD = 16;

    /**
     * Creates an empty writer that puts its document on one line: no space nor line end between the tokens, none after
     * the document. The document holds the same values as one of {@link #JsonWriter()}, and no line end at all, since a
     * string escapes its own.
     *
     * @return The writer, compact for all its documents ({@link #reset()} keeps the layout).
     */
    public static JsonWriter compact()
    {
        return new JsonWriter(false);
    }

    /**
     * Returns the UTF-8 length of a string with its escapes, without its quotes, and checks it.
     *
     * @param text The string.
     * @return The number of bytes.
     * @throws IllegalArgumentException If the string is too long or has a lone surrogate.
     */
    static int encodedLength(String text)
    {
        final int length = text.length();
        if (length > JsonReader.DEFAULT_MAX_STRING_LENGTH)
        {
            throw new IllegalArgumentException(ERROR_STRING_LENGTH
                                               + JsonReader.DEFAULT_MAX_STRING_LENGTH
                                               + CHARACTERS);
        }
        int bytes = 0;
        int i = 0;
        while (i < length)
        {
            final char c = text.charAt(i);
            if (Character.isSurrogate(c))
            {
                checkPair(text, i);
                bytes += FOUR_BYTES;
                i += 2;
            }
            else
            {
                bytes += charLength(c);
                i++;
            }
        }
        return bytes;
    }

    /**
     * Checks that a surrogate starts a valid pair.
     *
     * @param text The string.
     * @param index The index of the surrogate.
     * @throws IllegalArgumentException If the surrogate is not a high surrogate followed by a low one.
     */
    private static void checkPair(String text, int index)
    {
        final boolean high = Character.isHighSurrogate(text.charAt(index));
        if (!high || index + 1 == text.length() || !Character.isLowSurrogate(text.charAt(index + 1)))
        {
            throw new IllegalArgumentException(ERROR_SURROGATE + index);
        }
    }

    /**
     * Returns the number of bytes written for a character that is not a surrogate.
     *
     * @param c The character.
     * @return The number of bytes, escape included.
     */
    private static int charLength(char c)
    {
        final int bytes;
        if (ESCAPED.indexOf(c) >= 0)
        {
            bytes = 2;
        }
        else if (c < FIRST_PRINTABLE)
        {
            bytes = UNICODE_ESCAPE_BYTES;
        }
        else if (c <= LAST_ONE_BYTE)
        {
            bytes = 1;
        }
        else if (c <= LAST_TWO_BYTES)
        {
            bytes = 2;
        }
        else
        {
            bytes = THREE_BYTES;
        }
        return bytes;
    }

    /**
     * Returns the number of characters of a {@code long} in decimal, sign included.
     *
     * @param value The value.
     * @return The number of characters.
     */
    private static int decimalLength(long value)
    {
        int length = 1;
        long rest = value;
        if (value < 0L)
        {
            length++;
        }
        while (rest <= -DECIMAL_RADIX || rest >= DECIMAL_RADIX)
        {
            rest /= DECIMAL_RADIX;
            length++;
        }
        return length;
    }

    /**
     * Returns the hash of a name, spread over the low bits.
     *
     * @param name The name.
     * @return The hash.
     */
    private static int hash(String name)
    {
        final int h = name.hashCode();
        return h ^ h >>> HASH_SPREAD;
    }

    /** {@code true} for one member or element per line, {@code false} for a document on one line. */
    private final boolean indented;
    /** Written bytes, from 0 to {@link #size}. */
    private byte[] buffer = new byte[INITIAL_CAPACITY];
    /** Number of written bytes. */
    private int size;
    /** Number of open objects and arrays. */
    private int depth;
    /** {@code true} at a level that is an object, {@code false} for an array; index 0 is the root. */
    private final boolean[] objects = new boolean[JsonReader.DEFAULT_MAX_DEPTH + 1];
    /** Members or elements written at each level. */
    private final int[] counts = new int[JsonReader.DEFAULT_MAX_DEPTH + 1];
    /** Index in {@link #names} of the first name of the object at each level. */
    private final int[] nameStarts = new int[JsonReader.DEFAULT_MAX_DEPTH + 1];
    /** Names of the open objects, innermost last. */
    private String[] names = new String[INITIAL_NAMES];
    /** Index plus one of the previous name of the same hash bucket, {@code 0} for none. */
    private int[] nameNext = new int[INITIAL_NAMES];
    /** Hash buckets: index plus one of the newest name of each bucket, {@code 0} for none. */
    private int[] nameHeads = new int[INITIAL_NAMES];
    /** Number of names of the open objects. */
    private int nameCount;
    /** {@code true} after a member name, until its value. */
    private boolean pendingName;
    /** {@code true} once the root value is complete. */
    private boolean complete;

    /**
     * Creates an empty writer that puts one member or element per line.
     */
    public JsonWriter()
    {
        this(true);
    }

    /**
     * Creates an empty writer.
     *
     * @param indented {@code true} for one member or element per line, {@code false} for a document on one line.
     */
    private JsonWriter(boolean indented)
    {
        super();

        this.indented = indented;
    }

    /**
     * Begins an object, as the root value, a member value or an array element.
     *
     * @return This writer.
     * @throws IllegalStateException If a value is not allowed here, if the nesting would exceed
     *             {@link JsonReader#DEFAULT_MAX_DEPTH}, or if the document would exceed its size limit.
     */
    public JsonWriter beginObject()
    {
        return begin(true);
    }

    /**
     * Ends the innermost object.
     *
     * @return This writer.
     * @throws IllegalStateException If the innermost open value is not an object, if its last name has no value, or
     *             if the document would exceed its size limit.
     */
    public JsonWriter endObject()
    {
        if (depth == 0 || !objects[depth])
        {
            throw new IllegalStateException(ERROR_END_OBJECT);
        }
        if (pendingName)
        {
            throw new IllegalStateException(ERROR_VALUE_EXPECTED);
        }
        end('}');
        return this;
    }

    /**
     * Begins an array, as the root value, a member value or an array element.
     *
     * @return This writer.
     * @throws IllegalStateException If a value is not allowed here, if the nesting would exceed
     *             {@link JsonReader#DEFAULT_MAX_DEPTH}, or if the document would exceed its size limit.
     */
    public JsonWriter beginArray()
    {
        return begin(false);
    }

    /**
     * Ends the innermost array.
     *
     * @return This writer.
     * @throws IllegalStateException If the innermost open value is not an array, or if the document would exceed its
     *             size limit.
     */
    public JsonWriter endArray()
    {
        if (depth == 0 || objects[depth])
        {
            throw new IllegalStateException(ERROR_END_ARRAY);
        }
        end(']');
        return this;
    }

    /**
     * Writes a member name of the innermost object; its value comes next.
     *
     * @param name The member name (never {@code null}), unique in its object; kept by reference until its object
     *            ends.
     * @return This writer.
     * @throws IllegalArgumentException If the name is {@code null}, has a lone surrogate or is longer than
     *             {@link JsonReader#DEFAULT_MAX_STRING_LENGTH} characters.
     * @throws IllegalStateException If the innermost open value is not an object, if the previous name has no value,
     *             if the name is already used in this object, or if the document would exceed its size limit.
     */
    public JsonWriter name(String name)
    {
        if (name == null)
        {
            throw new IllegalArgumentException(ERROR_NULL_NAME);
        }
        if (depth == 0 || !objects[depth])
        {
            throw new IllegalStateException(ERROR_NAME_OUTSIDE_OBJECT);
        }
        if (pendingName)
        {
            throw new IllegalStateException(ERROR_VALUE_EXPECTED);
        }
        final int encoded = encodedLength(name);
        final int hash = hash(name);
        checkUnique(name, hash);
        final String separator = indented ? NAME_SEPARATOR : NAME_SEPARATOR_COMPACT;
        reserve(separatorLength() + encoded + 2 + separator.length());
        writeSeparator();
        writeString(name);
        writeAscii(separator);
        addName(name, hash);
        counts[depth]++;
        pendingName = true;
        return this;
    }

    /**
     * Writes a {@code long} value, in decimal; an {@code int} is written the same way.
     *
     * @param value The value.
     * @return This writer.
     * @throws IllegalStateException If a value is not allowed here, or if the document would exceed its size limit.
     */
    public JsonWriter value(long value)
    {
        final int length = decimalLength(value);
        reserveValue(length);
        writeValuePrefix();
        writeLong(value, length);
        valueWritten();
        return this;
    }

    /**
     * Writes a {@code double} value, as {@link Double#toString(double)} gives it; allocates that text.
     *
     * @param value The value, finite.
     * @return This writer.
     * @throws IllegalArgumentException If the value is {@code NaN} or infinite.
     * @throws IllegalStateException If a value is not allowed here, or if the document would exceed its size limit.
     */
    public JsonWriter value(double value)
    {
        if (!Double.isFinite(value))
        {
            throw new IllegalArgumentException(ERROR_NOT_FINITE + value);
        }
        return literal(Double.toString(value));
    }

    /**
     * Writes a {@code boolean} value.
     *
     * @param value The value.
     * @return This writer.
     * @throws IllegalStateException If a value is not allowed here, or if the document would exceed its size limit.
     */
    public JsonWriter value(boolean value)
    {
        return literal(Boolean.toString(value));
    }

    /**
     * Writes a string value.
     *
     * @param value The value (never {@code null}: {@link #nullValue()} writes {@code null}); not kept.
     * @return This writer.
     * @throws IllegalArgumentException If the value is {@code null}, has a lone surrogate or is longer than
     *             {@link JsonReader#DEFAULT_MAX_STRING_LENGTH} characters.
     * @throws IllegalStateException If a value is not allowed here, or if the document would exceed its size limit.
     */
    public JsonWriter value(String value)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(ERROR_NULL_STRING);
        }
        reserveValue(encodedLength(value) + 2);
        writeValuePrefix();
        writeString(value);
        valueWritten();
        return this;
    }

    /**
     * Writes a value read by {@link JsonReader}, an object or an array with everything it holds, members in their order
     * (ADR-0458). Read back, it is equal to the value given; its layout is the one of this writer. A value refused part
     * way, such as an object nested too deep here, writes nothing.
     *
     * @param value The value (never {@code null}: the JSON literal {@code null} is a {@link JsonNull}, or
     *            {@link #nullValue()}); its member names are kept by reference until their object ends.
     * @return This writer.
     * @throws IllegalArgumentException If the value is {@code null}, or a name or a string it holds is longer than
     *             {@link JsonReader#DEFAULT_MAX_STRING_LENGTH} characters.
     * @throws IllegalStateException If a value is not allowed here, if the nesting would exceed
     *             {@link JsonReader#DEFAULT_MAX_DEPTH}, or if the document would exceed its size limit.
     */
    public JsonWriter value(JsonValue value)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(ERROR_NULL_VALUE);
        }
        final int startSize = size;
        final int startDepth = depth;
        final int startCount = counts[depth];
        final int startNames = nameCount;
        final boolean startPending = pendingName;
        boolean written = false;
        try
        {
            write(value);
            written = true;
        }
        finally
        {
            if (!written)
            {
                while (nameCount > startNames)
                {
                    removeLastName();
                }
                size = startSize;
                depth = startDepth;
                counts[depth] = startCount;
                pendingName = startPending;
            }
        }
        return this;
    }

    /**
     * Writes a {@code null} value.
     *
     * @return This writer.
     * @throws IllegalStateException If a value is not allowed here, or if the document would exceed its size limit.
     */
    public JsonWriter nullValue()
    {
        return literal(LITERAL_NULL);
    }

    /**
     * Returns the finished document.
     *
     * @return A new array owned by the caller: the document in UTF-8 without a byte-order mark, ending with
     *         {@code \n} unless compact.
     * @throws IllegalStateException If the root value is not complete.
     */
    public byte[] toBytes()
    {
        if (!complete)
        {
            throw new IllegalStateException(ERROR_UNFINISHED);
        }
        return Arrays.copyOf(buffer, size);
    }

    /**
     * Empties the writer to write another document, keeping its buffer.
     */
    public void reset()
    {
        while (nameCount > 0)
        {
            removeLastName();
        }
        size = 0;
        depth = 0;
        pendingName = false;
        complete = false;
    }

    /**
     * Writes a value read, with everything it holds.
     *
     * @param value The value.
     * @throws IllegalArgumentException If a name or a string is too long.
     * @throws IllegalStateException If a value is not allowed here, or if the document would exceed a limit.
     */
    private void write(JsonValue value)
    {
        switch (value.getKind())
        {
            case OBJECT -> writeObject(value.asObject());
            case ARRAY -> writeArray(value.asArray());
            case STRING -> value(value.asString());
            case LONG -> value(value.asLong());
            case DOUBLE -> value(value.asDouble());
            case BOOLEAN -> value(value.asBoolean());
            default -> nullValue();
        }
    }

    /**
     * Writes an object read, with its members in their order.
     *
     * @param object The object.
     */
    private void writeObject(JsonObject object)
    {
        beginObject();
        final int count = object.size();
        for (int i = 0; i < count; i++)
        {
            name(object.getKey(i));
            write(object.getValue(i));
        }
        endObject();
    }

    /**
     * Writes an array read.
     *
     * @param array The array.
     */
    private void writeArray(JsonArray array)
    {
        beginArray();
        final int count = array.size();
        for (int i = 0; i < count; i++)
        {
            write(array.get(i));
        }
        endArray();
    }

    /**
     * Begins an object or an array.
     *
     * @param object {@code true} for an object, {@code false} for an array.
     * @return This writer.
     * @throws IllegalStateException If a value is not allowed here, if the nesting would exceed the limit, or if the
     *             document would exceed its size limit.
     */
    private JsonWriter begin(boolean object)
    {
        checkValueAllowed();
        if (depth == JsonReader.DEFAULT_MAX_DEPTH)
        {
            throw new IllegalStateException(ERROR_DEPTH + JsonReader.DEFAULT_MAX_DEPTH);
        }
        reserve(valuePrefixLength() + 1);
        writeValuePrefix();
        if (object)
        {
            writeByte('{');
        }
        else
        {
            writeByte('[');
        }
        if (depth > 0 && !objects[depth])
        {
            counts[depth]++;
        }
        pendingName = false;
        depth++;
        objects[depth] = object;
        counts[depth] = 0;
        nameStarts[depth] = nameCount;
        return this;
    }

    /**
     * Ends the innermost object or array.
     *
     * @param close The closing character.
     * @throws IllegalStateException If the document would exceed its size limit.
     */
    private void end(char close)
    {
        final boolean empty = counts[depth] == 0;
        int length = 1;
        if (!empty)
        {
            length += lineLength(depth - 1);
        }
        if (depth == 1)
        {
            length += lineLength(0);
        }
        reserve(length);
        if (!empty)
        {
            writeLine(depth - 1);
        }
        writeByte(close);
        while (nameCount > nameStarts[depth])
        {
            removeLastName();
        }
        depth--;
        if (depth == 0)
        {
            writeLine(0);
            complete = true;
        }
    }

    /**
     * Writes a literal value made of ASCII characters.
     *
     * @param text The literal.
     * @return This writer.
     * @throws IllegalStateException If a value is not allowed here, or if the document would exceed its size limit.
     */
    private JsonWriter literal(String text)
    {
        reserveValue(text.length());
        writeValuePrefix();
        writeAscii(text);
        valueWritten();
        return this;
    }

    /**
     * Checks that a value may come now.
     *
     * @throws IllegalStateException If the root value is complete, or if an object waits for a member name.
     */
    private void checkValueAllowed()
    {
        if (complete)
        {
            throw new IllegalStateException(ERROR_SECOND_ROOT);
        }
        if (depth > 0 && objects[depth] && !pendingName)
        {
            throw new IllegalStateException(ERROR_NAME_EXPECTED);
        }
    }

    /**
     * Checks that a scalar value may come now and that it fits.
     *
     * @param length The bytes of the value.
     * @throws IllegalStateException If a value is not allowed here, or if the document would exceed its size limit.
     */
    private void reserveValue(int length)
    {
        checkValueAllowed();
        int total = valuePrefixLength() + length;
        if (depth == 0)
        {
            total += lineLength(0);
        }
        reserve(total);
    }

    /**
     * Checks that the document stays within its size limit and grows the buffer for the next bytes.
     *
     * @param length The bytes about to be written.
     * @throws IllegalStateException If the document would exceed its size limit.
     */
    private void reserve(int length)
    {
        if (length > JsonReader.DEFAULT_MAX_DOCUMENT_SIZE - size)
        {
            throw new IllegalStateException(ERROR_DOCUMENT_SIZE + JsonReader.DEFAULT_MAX_DOCUMENT_SIZE + BYTES);
        }
        final int required = size + length;
        if (required > buffer.length)
        {
            final int doubled = (int) Math.min(buffer.length * 2L, JsonReader.DEFAULT_MAX_DOCUMENT_SIZE);
            buffer = Arrays.copyOf(buffer, Math.max(doubled, required));
        }
    }

    /**
     * Returns the bytes written before a value at the current position.
     *
     * @return The number of bytes.
     */
    private int valuePrefixLength()
    {
        final int length;
        if (depth == 0 || objects[depth])
        {
            length = 0;
        }
        else
        {
            length = separatorLength();
        }
        return length;
    }

    /**
     * Returns the bytes of the separator and indentation before a member or an element.
     *
     * @return The number of bytes.
     */
    private int separatorLength()
    {
        int length = lineLength(depth);
        if (counts[depth] > 0)
        {
            length++;
        }
        return length;
    }

    /**
     * Writes what comes before a value at the current position.
     */
    private void writeValuePrefix()
    {
        if (depth > 0 && !objects[depth])
        {
            writeSeparator();
        }
    }

    /**
     * Writes the separator and indentation before a member or an element.
     */
    private void writeSeparator()
    {
        if (counts[depth] > 0)
        {
            writeByte(',');
        }
        writeLine(depth);
    }

    /**
     * Returns the bytes of a line end and of the indentation of the next line.
     *
     * @param level The level of the next line.
     * @return The number of bytes, {@code 0} in a compact document.
     */
    private int lineLength(int level)
    {
        return indented ? 1 + level * INDENT : 0;
    }

    /**
     * Writes a line end and the indentation of the next line, nothing in a compact document.
     *
     * @param level The level of the next line.
     */
    private void writeLine(int level)
    {
        if (indented)
        {
            writeByte('\n');
            writeIndent(level);
        }
    }

    /**
     * Updates the state after a scalar value.
     */
    private void valueWritten()
    {
        if (depth == 0)
        {
            writeLine(0);
            complete = true;
        }
        else if (objects[depth])
        {
            pendingName = false;
        }
        else
        {
            counts[depth]++;
        }
    }

    /**
     * Checks that a name is not used yet in the innermost object.
     *
     * @param name The name.
     * @param hash The name hash.
     * @throws IllegalStateException If the name is already used.
     */
    private void checkUnique(String name, int hash)
    {
        final int start = nameStarts[depth];
        final int mask = nameHeads.length - 1;
        int index = nameHeads[hash & mask] - 1;
        while (index >= start)
        {
            if (names[index].equals(name))
            {
                throw new IllegalStateException(ERROR_DUPLICATE_NAME + name);
            }
            index = nameNext[index] - 1;
        }
    }

    /**
     * Adds a name of the innermost object.
     *
     * @param name The name.
     * @param hash The name hash.
     */
    private void addName(String name, int hash)
    {
        if (nameCount == names.length)
        {
            growNames();
        }
        final int mask = nameHeads.length - 1;
        final int bucket = hash & mask;
        names[nameCount] = name;
        nameNext[nameCount] = nameHeads[bucket];
        nameHeads[bucket] = nameCount + 1;
        nameCount++;
    }

    /**
     * Removes the newest name, which heads its bucket.
     */
    private void removeLastName()
    {
        nameCount--;
        final int mask = nameHeads.length - 1;
        nameHeads[hash(names[nameCount]) & mask] = nameNext[nameCount];
        names[nameCount] = null;
    }

    /**
     * Doubles the capacity of the names and rebuilds their hash table, oldest first, so each bucket stays from the
     * newest to the oldest.
     */
    private void growNames()
    {
        final int capacity = names.length * 2;
        final int mask = capacity - 1;
        names = Arrays.copyOf(names, capacity);
        nameNext = new int[capacity];
        nameHeads = new int[capacity];
        for (int i = 0; i < nameCount; i++)
        {
            final int bucket = hash(names[i]) & mask;
            nameNext[i] = nameHeads[bucket];
            nameHeads[bucket] = i + 1;
        }
    }

    /**
     * Writes one byte.
     *
     * @param value The byte, an ASCII character.
     */
    private void writeByte(int value)
    {
        buffer[size] = (byte) value;
        size++;
    }

    /**
     * Writes ASCII characters.
     *
     * @param text The characters.
     */
    private void writeAscii(String text)
    {
        final int length = text.length();
        for (int i = 0; i < length; i++)
        {
            writeByte(text.charAt(i));
        }
    }

    /**
     * Writes the indentation of a level.
     *
     * @param level The level.
     */
    private void writeIndent(int level)
    {
        final int spaces = level * INDENT;
        for (int i = 0; i < spaces; i++)
        {
            writeByte(' ');
        }
    }

    /**
     * Writes a {@code long} in decimal.
     *
     * @param value The value.
     * @param length The number of characters, from {@link #decimalLength(long)}.
     */
    private void writeLong(long value, int length)
    {
        long rest = value;
        if (value < 0L)
        {
            buffer[size] = '-';
        }
        else
        {
            rest = -rest;
        }
        int index = size + length - 1;
        do
        {
            final long next = rest / DECIMAL_RADIX;
            buffer[index] = (byte) ('0' + (int) (next * DECIMAL_RADIX - rest));
            rest = next;
            index--;
        }
        while (rest != 0L);
        size += length;
    }

    /**
     * Writes a checked string between quotes, with its escapes, in UTF-8.
     *
     * @param text The string, without lone surrogates.
     */
    private void writeString(String text)
    {
        writeByte('"');
        final int length = text.length();
        int i = 0;
        while (i < length)
        {
            final char c = text.charAt(i);
            if (Character.isHighSurrogate(c))
            {
                writeCodePoint(Character.toCodePoint(c, text.charAt(i + 1)));
                i += 2;
            }
            else
            {
                writeChar(c);
                i++;
            }
        }
        writeByte('"');
    }

    /**
     * Writes a character of the basic plane that is not a surrogate, escaped when needed.
     *
     * @param c The character.
     */
    private void writeChar(char c)
    {
        final int escape = ESCAPED.indexOf(c);
        if (escape >= 0)
        {
            writeByte('\\');
            writeByte(ESCAPE_LETTERS.charAt(escape));
        }
        else if (c < FIRST_PRINTABLE)
        {
            writeAscii(UNICODE_ESCAPE);
            writeByte(HEX_DIGITS.charAt(c >> NIBBLE_BITS));
            writeByte(HEX_DIGITS.charAt(c & NIBBLE_MASK));
        }
        else if (c <= LAST_ONE_BYTE)
        {
            writeByte(c);
        }
        else if (c <= LAST_TWO_BYTES)
        {
            writeByte(LEAD_TWO | c >> CONTINUATION_BITS);
            writeByte(CONTINUATION | c & CONTINUATION_MASK);
        }
        else
        {
            writeByte(LEAD_THREE | c >> CONTINUATION_BITS * 2);
            writeByte(CONTINUATION | c >> CONTINUATION_BITS & CONTINUATION_MASK);
            writeByte(CONTINUATION | c & CONTINUATION_MASK);
        }
    }

    /**
     * Writes a supplementary character in four UTF-8 bytes.
     *
     * @param codePoint The code point, above {@code U+FFFF}.
     */
    private void writeCodePoint(int codePoint)
    {
        writeByte(LEAD_FOUR | codePoint >> CONTINUATION_BITS * THREE_BYTES);
        writeByte(CONTINUATION | codePoint >> CONTINUATION_BITS * 2 & CONTINUATION_MASK);
        writeByte(CONTINUATION | codePoint >> CONTINUATION_BITS & CONTINUATION_MASK);
        writeByte(CONTINUATION | codePoint & CONTINUATION_MASK);
    }
}
