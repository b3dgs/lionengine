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
package com.b3dgs.lionengine.editor.swing;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.editor.inspector.InspectorRow;
import com.b3dgs.lionengine.editor.inspector.RowKind;

/**
 * The texts of the rows of an inspector (desktop-editor.md, "Inspector model", ADR-0630): the name of a member in words
 * with the sign of its unit, its description with the name it has in the file, and what a structure holds.
 */
final class RowText
{
    /** The suffix of the accessible name of a member not written. */
    static final String DEFAULT = " (default)";
    /** The signs of the units. */
    private static final Map<Unit, String> UNITS = Map.of(Unit.METERS,
                                                          "m",
                                                          Unit.SECONDS,
                                                          "s",
                                                          Unit.METERS_PER_SECOND,
                                                          "m/s",
                                                          Unit.METERS_PER_SECOND_SQUARED,
                                                          "m/s²",
                                                          Unit.DEGREES,
                                                          "°",
                                                          Unit.PIXELS,
                                                          "px",
                                                          Unit.PIXELS_PER_SECOND,
                                                          "px/s",
                                                          Unit.TILES,
                                                          "tiles");
    /** The most values shown in the summary of a structure. */
    private static final int SUMMARY_VALUES = 3;
    /** The most characters of a value of a summary. */
    private static final int SUMMARY_LENGTH = 24;

    /**
     * Returns the label of a row.
     *
     * @param row The row.
     * @return Its name in words, then the sign of its unit, if any.
     */
    static String getLabel(InspectorRow row)
    {
        final String name = getWords(getLast(row));
        return row.getUnit() == Unit.NONE ? name : name + " (" + UNITS.get(row.getUnit()) + ')';
    }

    /**
     * Returns the name of a row after that of the row above it.
     *
     * @param row The row.
     * @return The last part of a path as {@code size.start}, the whole name of any other row.
     */
    private static String getLast(InspectorRow row)
    {
        final String name = row.getName();
        final InspectorRow parent = row.getParent();
        final boolean inside = parent != null && name.startsWith(parent.getName() + ".");
        return inside ? name.substring(parent.getName().length() + 1) : name;
    }

    /**
     * Returns the accessible name of a row.
     *
     * @param row The row.
     * @return Its label, and {@link #DEFAULT} for a member not written.
     */
    static String getAccessibleName(InspectorRow row)
    {
        return isDefault(row) ? getLabel(row) + DEFAULT : getLabel(row);
    }

    /**
     * Tells whether a row is a member that is not written.
     *
     * @param row The row.
     * @return {@code true} if it shows its default.
     */
    static boolean isDefault(InspectorRow row)
    {
        return row.getParameter() != null && row.isDefault();
    }

    /**
     * Returns the name of a member in words.
     *
     * @param name The name, as {@code halfWidth}.
     * @return The words, as {@code Half width}; the name itself when it is not made of letters and digits, as the id
     *         of a trait or the index of an element.
     */
    static String getWords(String name)
    {
        final StringBuilder words = new StringBuilder();
        boolean plain = !name.isEmpty() && Character.isLowerCase(name.charAt(0));
        for (int i = 0; i < name.length(); i++)
        {
            final char letter = name.charAt(i);
            plain = plain && Character.isLetterOrDigit(letter);
            if (Character.isUpperCase(letter))
            {
                words.append(' ');
            }
            words.append(i == 0 ? Character.toUpperCase(letter) : Character.toLowerCase(letter));
        }
        return plain ? words.toString() : name;
    }

    /**
     * Returns the tooltip of a row: its description, the hints of the checks across members and its name in the file.
     *
     * @param row The row.
     * @return The tooltip, {@code null} if empty.
     */
    static String getTooltip(InspectorRow row)
    {
        final StringBuilder tooltip = new StringBuilder(row.getDescription());
        if (row.getNotBelow() != null)
        {
            tooltip.append(" Not below ").append(row.getNotBelow()).append('.');
        }
        if (row.getSameCount() != null)
        {
            tooltip.append(" As many elements as ").append(row.getSameCount()).append('.');
        }
        final String text = tooltip.toString().trim();
        return text.isEmpty() ? null : text;
    }

    /**
     * Returns what a structure holds.
     *
     * @param row The row of a group, a list, a map, a union or a registered object.
     * @return The number of its elements, or its first values when they are texts and numbers.
     */
    static String getSummary(InspectorRow row)
    {
        final String text;
        if (row.getKind() == RowKind.LIST || row.getKind() == RowKind.MAP)
        {
            final int count = row.getRows().size();
            text = count == 1 ? "1 element" : count + " elements";
        }
        else
        {
            final List<String> values = new ArrayList<>();
            for (final InspectorRow child : row.getRows())
            {
                if (values.size() < SUMMARY_VALUES && isShort(child.getValue()))
                {
                    values.add(ValueText.label(child.getValue()));
                }
            }
            text = String.join(", ", values);
        }
        return text;
    }

    /**
     * Returns the text a search looks in.
     *
     * @param row The row.
     * @return Its label, its name in the file and its description.
     */
    static String getSearched(InspectorRow row)
    {
        return String.join(" ", getLabel(row), row.getName(), row.getDescription()).toLowerCase(Locale.ROOT);
    }

    /**
     * Tells whether a value fits in a summary.
     *
     * @param value The value, {@code null} for none.
     * @return {@code true} for a number and a short text.
     */
    private static boolean isShort(JsonValue value)
    {
        final JsonValue.Kind kind = value == null ? null : value.getKind();
        final boolean number = kind == JsonValue.Kind.LONG || kind == JsonValue.Kind.DOUBLE;
        return number || kind == JsonValue.Kind.STRING && value.asString().length() <= SUMMARY_LENGTH;
    }

    /**
     * Private constructor.
     */
    private RowText()
    {
        throw new UnsupportedOperationException();
    }
}
