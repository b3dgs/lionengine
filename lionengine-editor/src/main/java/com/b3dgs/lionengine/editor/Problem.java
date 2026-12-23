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

import java.io.File;

import com.b3dgs.lionengine.DefinitionException;

/**
 * A problem of a data file, as the command {@code validate} reports it (REQ-EDIT-010, ADR-0341 decisions 3 and 4,
 * ADR-0361): the file, the line and the column of the faulty value, its JSON path, the id and the parameter the engine
 * reader names, and the message without that location.
 *
 * <p>
 * The line and the column count from {@code 1}; both are {@link DefinitionException#UNKNOWN} when the reader gives no
 * location (a file that cannot be read, an error of a reader that names only a parameter). The path, the id and the
 * parameter are {@code null} when the reader does not give them.
 * </p>
 *
 * <p>
 * Immutable.
 * </p>
 *
 * @param file The file, as found under the folders of the project (never {@code null}).
 * @param line The line of the faulty value, {@link DefinitionException#UNKNOWN} if unknown (not negative).
 * @param column The column of the faulty value, {@link DefinitionException#UNKNOWN} if unknown (not negative).
 * @param path The JSON path of the faulty value, such as {@code $.drag}, {@code null} if not given.
 * @param id The id the reader names, such as a trait id, {@code null} if not given.
 * @param parameter The parameter the reader names, such as {@code drag}, {@code null} if not given.
 * @param message The message, without the location the engine appends to it (never {@code null}).
 * @since 11.0.0
 */
public record Problem(File file, int line, int column, String path, String id, String parameter, String message)
{
    /**
     * Creates a problem.
     *
     * @param file The file (never {@code null}).
     * @param line The line, {@link DefinitionException#UNKNOWN} if unknown (not negative).
     * @param column The column, {@link DefinitionException#UNKNOWN} if unknown (not negative).
     * @param path The JSON path, {@code null} if not given.
     * @param id The id, {@code null} if not given.
     * @param parameter The parameter, {@code null} if not given.
     * @param message The message (never {@code null}).
     * @throws IllegalArgumentException If the file or the message is {@code null}, or the line or the column is
     *             negative.
     */
    public Problem
    {
        if (file == null || message == null)
        {
            throw new IllegalArgumentException("Problem file and message must not be null");
        }
        if (line < 0 || column < 0)
        {
            throw new IllegalArgumentException("Problem line and column must not be negative: " + line + ':' + column);
        }
    }

    /**
     * Returns the problem of an error of the engine reader of a file.
     *
     * @param file The file.
     * @param error The error.
     * @return The problem, its message the description of the error ({@link Diagnostics#description}).
     */
    static Problem of(File file, DefinitionException error)
    {
        return new Problem(file,
                           error.getLine(),
                           error.getColumn(),
                           error.getPath(),
                           error.getId(),
                           error.getParameter(),
                           Diagnostics.description(error));
    }

    /**
     * Returns the problem of a file that cannot be read whole, located at its start.
     *
     * @param file The file.
     * @param message The message.
     * @return The problem, without location.
     */
    static Problem unlocated(File file, String message)
    {
        return new Problem(file, DefinitionException.UNKNOWN, DefinitionException.UNKNOWN, null, null, null, message);
    }

    /**
     * Describes an exception to the user.
     *
     * @param exception The exception (never {@code null}).
     * @return Its message, the name of its class if it has none.
     */
    public static String describe(Exception exception)
    {
        final String message = exception.getMessage();
        return message == null ? exception.getClass().getName() : message;
    }
}
