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
package com.b3dgs.lionengine.editor;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import com.b3dgs.lionengine.Checks;

/**
 * How the desktop editor shows the files of each format (desktop-editor.md, "Kinds of files", ADR-0630): the kind and
 * the name of the format, and the picture of its files. The formats of the engine are described by its extension; a
 * game describes its own in {@link EditorExtension#register(EditorRegistry)}, by
 * {@link EditorRegistry#getFormatData()}.
 *
 * <p>
 * A format does not need to be registered to be described: a file the editor only lists has a kind too. A format
 * nobody described is of the kind {@link FormatKind#DATA}, its name made from its identifier
 * ({@code game.best-times} is {@code Best times}); a format whose identifier ends by {@code .provenance} and a file
 * without a format are {@link FormatKind#TECHNICAL}.
 * </p>
 *
 * @since 11.0.0
 */
public final class FormatData
{
    /** The name of a file without a format. */
    public static final String NO_FORMAT = "No format";
    /** The end of the identifier of the format of a provenance record. */
    private static final String PROVENANCE = ".provenance";
    /** The argument of a format. */
    private static final String FORMAT = "Format";

    /**
     * Returns the name made from the identifier of a format.
     *
     * @param format The identifier.
     * @return Its text after the first {@code .}, in words, its first letter a capital.
     */
    private static String toLabel(String format)
    {
        final String words = format.substring(format.indexOf('.') + 1)
                                   .replace('.', ' ')
                                   .replace('-', ' ')
                                   .replace('_', ' ');
        return words.isEmpty() ? format : words.substring(0, 1).toUpperCase(Locale.ROOT) + words.substring(1);
    }

    /**
     * Creates the data, without any format described.
     *
     * @return The data.
     */
    static FormatData create()
    {
        return new FormatData();
    }

    /** The kinds, by format. */
    private final Map<String, FormatKind> kinds = new HashMap<>();
    /** The names, by format. */
    private final Map<String, String> labels = new HashMap<>();
    /** The finders of the pictures, by format. */
    private final Map<String, FileIconFinder> icons = new HashMap<>();

    /**
     * Creates the data, without any format described.
     */
    private FormatData()
    {
        super();
    }

    /**
     * Describes a format, in place of a former description.
     *
     * @param format The identifier of the format (never {@code null}).
     * @param kind The kind of its files (never {@code null}).
     * @param label The name of the format, in the singular, such as {@code Sprite sheet} (never {@code null} nor
     *            empty).
     * @throws IllegalArgumentException If an argument is {@code null} or the name is empty.
     */
    public void describe(String format, FormatKind kind, String label)
    {
        Checks.notNull(format, FORMAT);
        Checks.notNull(kind, "Format kind");
        Checks.notNull(label, "Format label");
        if (label.isBlank())
        {
            throw new IllegalArgumentException("Format label must not be empty: " + format);
        }
        kinds.put(format, kind);
        labels.put(format, label);
    }

    /**
     * Sets what finds the picture of the files of a format, in place of the former one.
     *
     * @param format The identifier of the format (never {@code null}).
     * @param finder The finder (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public void setIcon(String format, FileIconFinder finder)
    {
        Checks.notNull(format, FORMAT);
        Checks.notNull(finder, "Icon finder");
        icons.put(format, finder);
    }

    /**
     * Returns the kind of the files of a format.
     *
     * @param format The identifier of the format, {@code null} for a file without one.
     * @return The kind.
     */
    public FormatKind getKind(String format)
    {
        final FormatKind known = format == null ? null : kinds.get(format);
        final FormatKind kind;
        if (known != null)
        {
            kind = known;
        }
        else if (format == null || format.endsWith(PROVENANCE))
        {
            kind = FormatKind.TECHNICAL;
        }
        else
        {
            kind = FormatKind.DATA;
        }
        return kind;
    }

    /**
     * Returns the name of a format.
     *
     * @param format The identifier of the format, {@code null} for a file without one.
     * @return The name given, else the one made from the identifier; {@value #NO_FORMAT} without a format.
     */
    public String getLabel(String format)
    {
        final String label;
        if (format == null)
        {
            label = NO_FORMAT;
        }
        else
        {
            final String given = labels.get(format);
            label = given == null ? toLabel(format) : given;
        }
        return label;
    }

    /**
     * Returns what finds the picture of the files of a format.
     *
     * @param format The identifier of the format, {@code null} for a file without one.
     * @return The finder, {@code null} for none.
     */
    public FileIconFinder getIcon(String format)
    {
        return format == null ? null : icons.get(format);
    }
}
