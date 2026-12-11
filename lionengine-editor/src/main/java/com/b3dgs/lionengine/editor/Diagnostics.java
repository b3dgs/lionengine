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

import com.b3dgs.lionengine.DefinitionException;

/**
 * Formats the report of an error of a data file (editor-command-line.md, "Outputs"):
 * {@code file:line:column: message (path P, id I, parameter N)}, the parts in parentheses given when the error has
 * them, the line and the column {@code 0} when unknown ({@link DefinitionException#UNKNOWN}).
 */
final class Diagnostics
{
    /** Separator of the location. */
    private static final char COLON = ':';
    /** Separator of the parts. */
    private static final String SEPARATOR = ", ";
    /** Opening of the parts. */
    private static final String OPEN = " (";

    /**
     * Returns the report line of an error.
     *
     * @param file The file, as given on the command line.
     * @param error The error.
     * @return The line, without line feed.
     */
    static String line(String file, DefinitionException error)
    {
        final StringBuilder text = new StringBuilder(file).append(COLON)
                                                          .append(error.getLine())
                                                          .append(COLON)
                                                          .append(error.getColumn())
                                                          .append(": ")
                                                          .append(description(error));
        final StringBuilder parts = new StringBuilder();
        append(parts, "path ", error.getPath());
        append(parts, "id ", error.getId());
        append(parts, "parameter ", error.getParameter());
        if (!parts.isEmpty())
        {
            text.append(OPEN).append(parts).append(')');
        }
        return text.toString();
    }

    /**
     * Returns the description of an error: its message without the location the engine appends to it, which the
     * report gives in its own places.
     *
     * @param error The error.
     * @return The description; the whole message if it does not end with the location of the error.
     */
    static String description(DefinitionException error)
    {
        final String message = error.getMessage();
        final StringBuilder suffix = new StringBuilder(OPEN);
        if (error.getSource() == null)
        {
            suffix.append(error.getId());
            appendPart(suffix, error.getParameter());
        }
        else
        {
            suffix.append(error.getSource())
                  .append(COLON)
                  .append(error.getLine())
                  .append(COLON)
                  .append(error.getColumn());
            appendPart(suffix, error.getPath());
            appendPart(suffix, error.getId());
            appendPart(suffix, error.getParameter());
        }
        final String location = suffix.append(')').toString();
        final String description;
        if (message.endsWith(location))
        {
            description = message.substring(0, message.length() - location.length());
        }
        else
        {
            description = message;
        }
        return description;
    }

    /**
     * Appends a labeled part of a report, if given.
     *
     * @param parts The parts being built.
     * @param label The label, with its trailing space.
     * @param value The value, nothing is appended if {@code null}.
     */
    private static void append(StringBuilder parts, String label, String value)
    {
        if (value != null)
        {
            if (!parts.isEmpty())
            {
                parts.append(SEPARATOR);
            }
            parts.append(label).append(value);
        }
    }

    /**
     * Appends a part of the location of the engine, if given.
     *
     * @param suffix The location being built.
     * @param part The part, nothing is appended if {@code null}.
     */
    private static void appendPart(StringBuilder suffix, String part)
    {
        if (part != null)
        {
            suffix.append(SEPARATOR).append(part);
        }
    }

    /**
     * Private constructor.
     */
    private Diagnostics()
    {
        throw new UnsupportedOperationException();
    }
}
