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

/**
 * The placeholders of a text of a {@link StringTable}: their check when the table is built, and the formatting of a
 * text into a builder (REQ-L10N-003, ADR-0200).
 *
 * <p>
 * A text may hold {@code {0}} to {@code {9}}, replaced by the argument of that index; a plural text may also hold
 * {@code {n}}, replaced by the count in decimal digits; <code>{{</code> and <code>}}</code> write one brace. Any
 * other brace is refused when the table is built. Formatting allocates nothing but what the builder needs to grow.
 * </p>
 */
final class StringPattern
{
    /** Opening brace. */
    private static final char OPEN = '{';
    /** Closing brace. */
    private static final char CLOSE = '}';
    /** Name of the count placeholder. */
    private static final char COUNT = 'n';
    /** Bit of the count in a set of placeholders, after the bits of the arguments {@code 0} to {@code 9}. */
    private static final int COUNT_BIT = 10;
    /** Length of a placeholder: a brace, a name and a brace. */
    private static final int PLACEHOLDER_LENGTH = 3;

    /**
     * Checks the placeholders of a text.
     *
     * @param text The text (never {@code null}).
     * @param plural Whether the text is a form of a plural entry, which may hold {@code {n}}.
     * @return The description of the first error, {@code null} if the text is valid.
     */
    static String check(String text, boolean plural)
    {
        final int length = text.length();
        String error = null;
        int i = 0;
        while (i < length && error == null)
        {
            final char c = text.charAt(i);
            if (isDoubled(text, i, c))
            {
                i += 2;
            }
            else if (c == CLOSE)
            {
                error = "Unmatched } at index " + i + " (write }} for a brace)";
            }
            else if (c == OPEN && !isPlaceholder(text, i, plural))
            {
                error = "Invalid placeholder at index " + i + " (expected {0} to {9}" + (plural ? ", {n}" : "")
                        + " or {{)";
            }
            else if (c == OPEN)
            {
                i += PLACEHOLDER_LENGTH;
            }
            else
            {
                i++;
            }
        }
        return error;
    }

    /**
     * Appends a checked text to a builder, its placeholders replaced.
     *
     * @param target The builder (never {@code null}).
     * @param text The checked text.
     * @param count The count written for {@code {n}}.
     * @param arguments The arguments written for {@code {0}} to {@code {9}} (never {@code null}).
     * @return The builder.
     * @throws IllegalArgumentException If a placeholder names an argument that is absent or {@code null}; what was
     *             appended before it stays.
     */
    static StringBuilder append(StringBuilder target, String text, long count, CharSequence[] arguments)
    {
        final int length = text.length();
        int start = 0;
        int i = 0;
        while (i < length)
        {
            final char c = text.charAt(i);
            if (c == OPEN || c == CLOSE)
            {
                target.append(text, start, i);
                if (isDoubled(text, i, c))
                {
                    target.append(c);
                    i += 2;
                }
                else
                {
                    appendPlaceholder(target, text.charAt(i + 1), count, arguments);
                    i += PLACEHOLDER_LENGTH;
                }
                start = i;
            }
            else
            {
                i++;
            }
        }
        return target.append(text, start, length);
    }

    /**
     * Finds the placeholders of a checked text; a doubled brace is none.
     *
     * @param text The checked text.
     * @return The set of placeholders: bit {@code i} for the argument {@code i}, bit {@value #COUNT_BIT} for the
     *         count.
     */
    static int findPlaceholders(String text)
    {
        final int length = text.length();
        int placeholders = 0;
        int i = 0;
        while (i < length)
        {
            final char c = text.charAt(i);
            if (isDoubled(text, i, c))
            {
                i += 2;
            }
            else if (c == OPEN)
            {
                final char name = text.charAt(i + 1);
                placeholders |= 1 << (name == COUNT ? COUNT_BIT : name - '0');
                i += PLACEHOLDER_LENGTH;
            }
            else
            {
                i++;
            }
        }
        return placeholders;
    }

    /**
     * Writes a set of placeholders, for a message.
     *
     * @param placeholders The set, from {@link #findPlaceholders(String)}.
     * @return The placeholders as a text writes them, separated by a space, {@code none} for an empty set.
     */
    static String describePlaceholders(int placeholders)
    {
        final StringBuilder text = new StringBuilder();
        boolean empty = true;
        for (int i = 0; i <= COUNT_BIT; i++)
        {
            if ((placeholders & 1 << i) != 0)
            {
                if (!empty)
                {
                    text.append(' ');
                }
                text.append(OPEN).append(i == COUNT_BIT ? COUNT : (char) ('0' + i)).append(CLOSE);
                empty = false;
            }
        }
        if (empty)
        {
            text.append("none");
        }
        return text.toString();
    }

    /**
     * Appends the value of one placeholder.
     *
     * @param target The builder.
     * @param name The name of the placeholder: {@code n} or a digit.
     * @param count The count.
     * @param arguments The arguments.
     * @throws IllegalArgumentException If the argument is absent or {@code null}.
     */
    private static void appendPlaceholder(StringBuilder target, char name, long count, CharSequence[] arguments)
    {
        if (name == COUNT)
        {
            target.append(count);
            return;
        }
        final int index = name - '0';
        if (index >= arguments.length || arguments[index] == null)
        {
            throw new IllegalArgumentException("Missing argument {" + name + "}: " + arguments.length + " given");
        }
        target.append(arguments[index]);
    }

    /**
     * Tells whether a brace is doubled at an index.
     *
     * @param text The text.
     * @param index The index of the character.
     * @param c The character at the index.
     * @return {@code true} if the character is a brace followed by the same brace.
     */
    private static boolean isDoubled(String text, int index, char c)
    {
        final boolean brace = c == OPEN || c == CLOSE;
        return brace && index + 1 < text.length() && text.charAt(index + 1) == c;
    }

    /**
     * Tells whether a valid placeholder starts at an index.
     *
     * @param text The text.
     * @param index The index of its opening brace.
     * @param plural Whether {@code {n}} is allowed.
     * @return {@code true} if a placeholder starts there.
     */
    private static boolean isPlaceholder(String text, int index, boolean plural)
    {
        if (index + 2 >= text.length() || text.charAt(index + 2) != CLOSE)
        {
            return false;
        }
        final char name = text.charAt(index + 1);
        final boolean digit = name >= '0' && name <= '9';
        return digit || plural && name == COUNT;
    }

    /**
     * Private constructor.
     */
    private StringPattern()
    {
        throw new UnsupportedOperationException();
    }
}
