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

/**
 * A data file of a project, as the command {@code validate} finds it (REQ-EDIT-010, ADR-0341 decision 3, ADR-0359):
 * its format and, when its engine reader refuses it, its problem.
 *
 * <p>
 * The format is the text of the {@code format} member of the root of the file
 * ({@link com.b3dgs.lionengine.Configuration#FORMAT}), {@code null} when the file is not valid JSON, its root is not an
 * object or it has no such text member. A file of a format the {@link EditorRegistry} does not know is listed and has
 * no problem: no reader checks it. A file with a problem cannot be opened as a document (desktop-editor.md, decision
 * 8).
 * </p>
 *
 * <p>
 * Immutable.
 * </p>
 *
 * @param file The file (never {@code null}).
 * @param format The format of the file, {@code null} if it has none ({@link #hasFormat()}).
 * @param problem The problem of the file, {@code null} if it has none ({@link #hasProblem()}).
 * @since 11.0.0
 */
public record ProjectFile(File file, String format, Problem problem)
{
    /**
     * Creates a data file of a project.
     *
     * @param file The file (never {@code null}).
     * @param format The format of the file, {@code null} if it has none.
     * @param problem The problem of the file, {@code null} if it has none.
     * @throws IllegalArgumentException If the file is {@code null}.
     */
    public ProjectFile
    {
        if (file == null)
        {
            throw new IllegalArgumentException("Project file must not be null");
        }
    }

    /**
     * Tells whether the file has a format.
     *
     * @return {@code true} if {@link #format()} is not {@code null}.
     */
    public boolean hasFormat()
    {
        return format != null;
    }

    /**
     * Tells whether the file has a problem.
     *
     * @return {@code true} if {@link #problem()} is not {@code null}.
     */
    public boolean hasProblem()
    {
        return problem != null;
    }
}
