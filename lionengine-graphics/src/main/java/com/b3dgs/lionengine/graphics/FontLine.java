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
package com.b3dgs.lionengine.graphics;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;

/**
 * One line of a BMFont text file, read by {@link FontDefinition}: a tag followed by {@code key=value} pairs separated
 * by spaces or tabs (REQ-TEXT-002, ADR-0195).
 *
 * <p>
 * A value is quoted ({@code "..."}, no escape, spaces allowed inside) or a run of characters up to the next space or
 * tab. Columns count the characters of the line from {@code 1}. The errors give the source, the line, the column of the
 * faulty value (of the tag for a missing key) and the path {@code <tag>.<key>}.
 * </p>
 */
final class FontLine
{
    /** Separator of a key and its value. */
    private static final char EQUALS = '=';
    /** Quote of a value. */
    private static final char QUOTE = '"';
    /** Sign of a negative number. */
    private static final char MINUS = '-';
    /** Separator of the path. */
    private static final char DOT = '.';
    /** Base of the numbers. */
    private static final int RADIX = 10;
    /** Largest magnitude of a negative {@code int}. */
    private static final long MAX_MAGNITUDE = -(long) Integer.MIN_VALUE;
    /** Initial capacity of the pairs. */
    private static final int CAPACITY = 16;
    /** Error message of a token that is not a pair. */
    private static final String ERROR_PAIR = "Not a key=value pair: ";
    /** Error message of an unterminated quote. */
    private static final String ERROR_QUOTE = "Unterminated quote";
    /** Error message of a key given twice. */
    private static final String ERROR_TWICE = "Key given twice";
    /** Error message of a missing key. */
    private static final String ERROR_MISSING = "Missing key";
    /** Error message of a value that is not a whole number. */
    private static final String ERROR_NUMBER = "Not a whole number: ";

    /**
     * Tells whether a character separates the tokens of a line.
     *
     * @param character The character.
     * @return {@code true} for a space or a tab.
     */
    static boolean isBlank(char character)
    {
        return character == ' ' || character == '\t';
    }

    /**
     * Returns the index of the first character that is not a space or a tab.
     *
     * @param text The text.
     * @param start The first index.
     * @param end The last index (excluded).
     * @return The index, {@code end} if none.
     */
    static int skipBlanks(String text, int start, int end)
    {
        int index = start;
        while (index < end && isBlank(text.charAt(index)))
        {
            index++;
        }
        return index;
    }

    /**
     * Returns the magnitude of a number written in decimal digits.
     *
     * @param value The value.
     * @param first The index of the first digit.
     * @return The magnitude, {@code -1} if the value has no digit there, a character that is not a decimal digit, or
     *         more digits than an {@code int} holds.
     */
    private static long magnitude(String value, int first)
    {
        long magnitude = first < value.length() ? 0L : -1L;
        for (int i = first; magnitude >= 0L && i < value.length(); i++)
        {
            final int digit = value.charAt(i) - '0';
            if (digit < 0 || digit >= RADIX || magnitude > MAX_MAGNITUDE)
            {
                magnitude = -1L;
            }
            else
            {
                magnitude = magnitude * RADIX + digit;
            }
        }
        return magnitude;
    }

    /**
     * Returns the index of the first space or tab.
     *
     * @param text The text.
     * @param start The first index.
     * @param end The last index (excluded).
     * @return The index, {@code end} if none.
     */
    private static int endOfRun(String text, int start, int end)
    {
        int index = start;
        while (index < end && !isBlank(text.charAt(index)))
        {
            index++;
        }
        return index;
    }

    /** The source of the file, for the errors. */
    private final String source;
    /** The number of the line, from {@code 1}. */
    private final int line;
    /** The text of the file. */
    private final String text;
    /** The index of the first character of the line in the text. */
    private final int start;
    /** The index after the last character of the line in the text, line break excluded. */
    private final int end;
    /** The tag. */
    private final String tag;
    /** The index of the tag in the text. */
    private final int tagIndex;
    /** The keys, in the order of the line. */
    private final List<String> keys = new ArrayList<>();
    /** The values, in the order of the keys. */
    private final List<String> values = new ArrayList<>();
    /** The index of each value in the text, in the order of the keys. */
    private int[] valueIndices = new int[CAPACITY];

    /**
     * Reads the tag of a line that is not blank.
     *
     * @param source The source of the file, for the errors.
     * @param line The number of the line, from {@code 1}.
     * @param text The text of the file.
     * @param start The index of the first character of the line.
     * @param end The index after the last character of the line, line break excluded.
     */
    FontLine(String source, int line, String text, int start, int end)
    {
        super();

        this.source = source;
        this.line = line;
        this.text = text;
        this.start = start;
        this.end = end;
        tagIndex = skipBlanks(text, start, end);
        tag = text.substring(tagIndex, endOfRun(text, tagIndex, end));
    }

    /**
     * Returns the tag.
     *
     * @return The tag, the first word of the line.
     */
    String getTag()
    {
        return tag;
    }

    /**
     * Reads the {@code key=value} pairs after the tag.
     *
     * @throws DefinitionException If a token is not a pair, a quote is unterminated or a key is given twice.
     */
    void readPairs()
    {
        int index = skipBlanks(text, tagIndex + tag.length(), end);
        while (index < end)
        {
            index = skipBlanks(text, readPair(index), end);
        }
    }

    /**
     * Reads one pair.
     *
     * @param index The index of its key.
     * @return The index after its value.
     * @throws DefinitionException If the token is not a pair, its key is given twice or its quote is unterminated.
     */
    private int readPair(int index)
    {
        final int separator = findSeparator(index);
        final String key = text.substring(index, separator);
        final int valueIndex = separator + 1;
        if (indexOf(key) >= 0)
        {
            throw error(valueIndex, key, ERROR_TWICE);
        }
        final boolean quoted = valueIndex < end && text.charAt(valueIndex) == QUOTE;
        final String value;
        final int next;
        if (quoted)
        {
            final int close = text.indexOf(QUOTE, valueIndex + 1);
            if (close < 0 || close >= end)
            {
                throw error(valueIndex, key, ERROR_QUOTE);
            }
            value = text.substring(valueIndex + 1, close);
            next = close + 1;
        }
        else
        {
            next = endOfRun(text, valueIndex, end);
            value = text.substring(valueIndex, next);
        }
        add(key, value, valueIndex);
        return next;
    }

    /**
     * Returns the index of the {@code =} that ends a key.
     *
     * @param index The index of the key.
     * @return The index of its {@code =}.
     * @throws DefinitionException If the token has no {@code =} or an empty key.
     */
    private int findSeparator(int index)
    {
        int separator = index;
        while (separator < end && text.charAt(separator) != EQUALS && !isBlank(text.charAt(separator)))
        {
            separator++;
        }
        if (separator == index || separator == end || text.charAt(separator) != EQUALS)
        {
            final String token = text.substring(index, endOfRun(text, index, end));
            throw error(index, text.substring(index, separator), ERROR_PAIR + token);
        }
        return separator;
    }

    /**
     * Adds a pair.
     *
     * @param key The key.
     * @param value The value.
     * @param valueIndex The index of the value in the text.
     */
    private void add(String key, String value, int valueIndex)
    {
        final int count = keys.size();
        if (count == valueIndices.length)
        {
            valueIndices = Arrays.copyOf(valueIndices, count * 2);
        }
        valueIndices[count] = valueIndex;
        keys.add(key);
        values.add(value);
    }

    /**
     * Returns the position of a key.
     *
     * @param key The key.
     * @return The position in the line, {@code -1} if absent.
     */
    private int indexOf(String key)
    {
        final int count = keys.size();
        for (int i = 0; i < count; i++)
        {
            if (keys.get(i).equals(key))
            {
                return i;
            }
        }
        return -1;
    }

    /**
     * Tells whether a key is given.
     *
     * @param key The key.
     * @return {@code true} if the line gives it.
     */
    boolean has(String key)
    {
        return indexOf(key) >= 0;
    }

    /**
     * Returns the value of a required key.
     *
     * @param key The key.
     * @return The value, quotes removed.
     * @throws DefinitionException If the key is missing, located at the tag.
     */
    String getString(String key)
    {
        final int position = indexOf(key);
        if (position < 0)
        {
            throw error(tagIndex, key, ERROR_MISSING);
        }
        return values.get(position);
    }

    /**
     * Returns the value of a required key as a whole number.
     *
     * @param key The key.
     * @return The number.
     * @throws DefinitionException If the key is missing, located at the tag, or its value is not a whole number.
     */
    int getInt(String key)
    {
        final String value = getString(key);
        final boolean negative = !value.isEmpty() && value.charAt(0) == MINUS;
        final long magnitude = magnitude(value, negative ? 1 : 0);
        final long limit = negative ? MAX_MAGNITUDE : Integer.MAX_VALUE;
        if (magnitude < 0L || magnitude > limit)
        {
            throw error(key, ERROR_NUMBER + value);
        }
        return (int) (negative ? -magnitude : magnitude);
    }

    /**
     * Creates an error located at the value of a key, or at the tag if the key is not given.
     *
     * @param key The key.
     * @param message The description of the error.
     * @return The error, with the path {@code <tag>.<key>}.
     */
    DefinitionException error(String key, String message)
    {
        final int position = indexOf(key);
        final int index = position < 0 ? tagIndex : valueIndices[position];
        return error(index, key, message);
    }

    /**
     * Creates an error located at the tag.
     *
     * @param path The path of the error.
     * @param message The description of the error.
     * @return The error.
     */
    DefinitionException errorAtTag(String path, String message)
    {
        return new DefinitionException(message, source, line, tagIndex - start + 1, path);
    }

    /**
     * Creates an error.
     *
     * @param index The index of the faulty text.
     * @param key The key.
     * @param message The description of the error.
     * @return The error, with the path {@code <tag>.<key>}.
     */
    private DefinitionException error(int index, String key, String message)
    {
        return new DefinitionException(message, source, line, index - start + 1, tag + DOT + key);
    }
}
