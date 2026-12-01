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
package com.b3dgs.lionengine.render.libretro;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The {@code key = value} lines of a preset, with their line, and their typed values (ADR-0135).
 *
 * <p>
 * An empty line is skipped, and so is a line starting with {@code #}, a comment, except {@code #reference} and
 * {@code #include}, which are refused. Any other line is a key, {@code =}, then a value: either a quoted text, or a
 * word, either one followed by nothing or by a {@code #} comment. A key given twice and a malformed line are refused,
 * naming the line. Values: integers in decimal, numbers as {@link Float#parseFloat(String)} reads them, booleans
 * {@code true}, {@code false}, {@code 1} or {@code 0}.
 * </p>
 */
final class LibretroEntries
{
    /** A line of a key and a value: key, quoted value, word value. */
    private static final Pattern ENTRY = Pattern.compile("^[ \\t]*([^= \\t]+)[ \\t]*=[ \\t]*"
                                                         + "(?:\"([^\"]*)\"|([^ \\t\"#]+))[ \\t]*(?:#.*)?$");
    /** A refused directive. */
    private static final Pattern DIRECTIVE = Pattern.compile("^[ \\t]*#[ \\t]*(reference|include)\\b");
    /** Start of a comment. */
    private static final String COMMENT = "#";
    /** Group of the quoted value. */
    private static final int QUOTED = 2;
    /** Group of the word value. */
    private static final int WORD = 3;
    /** Values read as {@code true}. */
    private static final Set<String> TRUE = Set.of("true", "1");
    /** Values read as {@code false}. */
    private static final Set<String> FALSE = Set.of("false", "0");
    /** Error of a malformed line. */
    private static final String ERROR_LINE = "Malformed line, key = value expected";
    /** Error of a refused directive. */
    private static final String ERROR_DIRECTIVE = "Unsupported directive: #";
    /** Error of a key given twice. */
    private static final String ERROR_TWICE = "Key given twice: ";
    /** Error of a missing key. */
    private static final String ERROR_MISSING = "Missing key: ";
    /** Error of an invalid integer. */
    private static final String ERROR_INTEGER = "Integer expected: ";
    /** Error of an invalid number. */
    private static final String ERROR_NUMBER = "Number expected: ";
    /** Error of an invalid boolean. */
    private static final String ERROR_BOOLEAN = "Boolean expected, true, false, 1 or 0: ";
    /** Separator of a key and its value in a message. */
    private static final String EQUALS = " = ";

    /** The file. */
    private final ResourceKey file;
    /** Number of lines of the file. */
    private final int lines;
    /** Values by key. */
    private final Map<String, String> values = new LinkedHashMap<>();
    /** Lines by key, from {@code 1}. */
    private final Map<String, Integer> numbers = new LinkedHashMap<>();

    /**
     * Reads the entries of the lines of a preset.
     *
     * @param file The file.
     * @param text The lines.
     * @throws LibretroException If a line is malformed or refused, or a key is given twice.
     */
    LibretroEntries(ResourceKey file, List<String> text)
    {
        this.file = file;
        lines = text.size();
        for (int i = 0; i < text.size(); i++)
        {
            final String line = text.get(i);
            final Matcher directive = DIRECTIVE.matcher(line);
            if (directive.find())
            {
                throw new LibretroException(ERROR_DIRECTIVE + directive.group(1), file, i + 1);
            }
            final String trimmed = line.trim();
            if (!trimmed.isEmpty() && !trimmed.startsWith(COMMENT))
            {
                add(line, i + 1);
            }
        }
    }

    /**
     * Adds the entry of a line.
     *
     * @param line The line.
     * @param number The line, from {@code 1}.
     * @throws LibretroException If the line is malformed or its key is given twice.
     */
    private void add(String line, int number)
    {
        final Matcher entry = ENTRY.matcher(line);
        if (!entry.matches())
        {
            throw new LibretroException(ERROR_LINE, file, number);
        }
        final String key = entry.group(1);
        if (values.containsKey(key))
        {
            throw new LibretroException(ERROR_TWICE + key, file, number);
        }
        final String quoted = entry.group(QUOTED);
        values.put(key, quoted == null ? entry.group(WORD) : quoted);
        numbers.put(key, Integer.valueOf(number));
    }

    /**
     * Returns the file.
     *
     * @return The file.
     */
    ResourceKey getFile()
    {
        return file;
    }

    /**
     * Returns the keys.
     *
     * @return The keys, in the order of their lines.
     */
    Set<String> getKeys()
    {
        return values.keySet();
    }

    /**
     * Tells whether a key is given.
     *
     * @param key The key.
     * @return {@code true} if a line gives it.
     */
    boolean has(String key)
    {
        return values.containsKey(key);
    }

    /**
     * Returns the line of a key.
     *
     * @param key The key.
     * @return The line, from {@code 1}; the last line for a key not given, where it is missing.
     */
    int getLine(String key)
    {
        final Integer line = numbers.get(key);
        return line == null ? Math.max(1, lines) : line.intValue();
    }

    /**
     * Returns the text of a key.
     *
     * @param key The key.
     * @return The text, {@code null} if the key is not given.
     */
    String getText(String key)
    {
        return values.get(key);
    }

    /**
     * Returns the text of a required key.
     *
     * @param key The key.
     * @return The text.
     * @throws LibretroException If the key is not given.
     */
    String getRequired(String key)
    {
        final String text = values.get(key);
        if (text == null)
        {
            throw new LibretroException(ERROR_MISSING + key, file, getLine(key));
        }
        return text;
    }

    /**
     * Returns the integer of a key.
     *
     * @param key The key.
     * @param defaultValue The value of a key not given.
     * @return The integer.
     * @throws LibretroException If the text is not an integer.
     */
    int getInteger(String key, int defaultValue)
    {
        final String text = values.get(key);
        try
        {
            return text == null ? defaultValue : Integer.parseInt(text);
        }
        catch (final NumberFormatException exception)
        {
            throw fail(ERROR_INTEGER, key, exception);
        }
    }

    /**
     * Returns the number of a key.
     *
     * @param key The key, given.
     * @return The number.
     * @throws LibretroException If the text is not a number.
     */
    float getNumber(String key)
    {
        try
        {
            return Float.parseFloat(getRequired(key));
        }
        catch (final NumberFormatException exception)
        {
            throw fail(ERROR_NUMBER, key, exception);
        }
    }

    /**
     * Returns the boolean of a key.
     *
     * @param key The key.
     * @return The boolean, {@code false} for a key not given.
     * @throws LibretroException If the text is not a boolean.
     */
    boolean getBoolean(String key)
    {
        final String text = values.get(key);
        final boolean value = text != null && TRUE.contains(text);
        if (text != null && !value && !FALSE.contains(text))
        {
            throw fail(ERROR_BOOLEAN, key, null);
        }
        return value;
    }

    /**
     * Creates the exception of a refused entry.
     *
     * @param message The description of the problem, followed by the entry.
     * @param key The key.
     * @param cause The underlying failure, {@code null} if none.
     * @return The exception.
     */
    LibretroException fail(String message, String key, Throwable cause)
    {
        return new LibretroException(message + key + EQUALS + values.get(key), file, getLine(key), cause);
    }
}
