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
package com.b3dgs.lionengine.classlib.web.java.util;

import java.util.Objects;

/**
 * {@code java.util.StringJoiner} in the browser: the texts added, between a separator, inside a prefix and a suffix.
 *
 * @since 11.0.0
 */
public final class TStringJoiner
{
    /** Name of an argument. */
    private static final String SEPARATOR_NAME = "separator";

    /** Between two texts. */
    private final String separator;
    /** Before the first text. */
    private final String prefix;
    /** After the last text. */
    private final String suffix;
    /** Texts added with their separators, {@code null} until the first one. */
    private StringBuilder joined;
    /** Result while no text was added, {@code null} for the prefix and the suffix. */
    private String empty;

    /**
     * Creates a joiner without prefix and suffix.
     *
     * @param separator Between two texts.
     */
    public TStringJoiner(CharSequence separator)
    {
        this(separator, "", "");
    }

    /**
     * Creates a joiner.
     *
     * @param separator Between two texts.
     * @param prefix Before the first text.
     * @param suffix After the last text.
     */
    public TStringJoiner(CharSequence separator, CharSequence prefix, CharSequence suffix)
    {
        super();
        this.separator = Objects.requireNonNull(separator, SEPARATOR_NAME).toString();
        this.prefix = Objects.requireNonNull(prefix, "prefix").toString();
        this.suffix = Objects.requireNonNull(suffix, "suffix").toString();
    }

    /**
     * Sets the result of a joiner without text.
     *
     * @param value The result.
     * @return This joiner.
     */
    public TStringJoiner setEmptyValue(CharSequence value)
    {
        empty = Objects.requireNonNull(value, "value").toString();
        return this;
    }

    /**
     * Adds a text.
     *
     * @param text The text, {@code null} being added as {@code "null"}.
     * @return This joiner.
     */
    public TStringJoiner add(CharSequence text)
    {
        if (joined == null)
        {
            joined = new StringBuilder();
        }
        else
        {
            joined.append(separator);
        }
        joined.append(text);
        return this;
    }

    /**
     * Returns the length of the result.
     *
     * @return The length in characters.
     */
    public int length()
    {
        return toString().length();
    }

    @Override
    public String toString()
    {
        if (joined == null && empty != null)
        {
            return empty;
        }
        return prefix + (joined == null ? "" : joined) + suffix;
    }
}
