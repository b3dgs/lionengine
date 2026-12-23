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
import java.util.List;

import com.b3dgs.lionengine.Checks;

/**
 * A changed document whose file on the disk a save broke (ADR-0496): the problem the engine now finds in that file, and
 * the changed files to save too to remove it, as {@link SaveCheck#findBroken()} finds them.
 *
 * <p>
 * Immutable.
 * </p>
 *
 * @param problem The problem of the file on the disk, naming it (never {@code null}).
 * @param unsaved The files of the changed documents to save for the engine to accept the file, absolute and normalized,
 *            in opening order (never {@code null}); usually the file itself, empty when saving the changed documents
 *            would not repair it.
 * @since 11.0.0
 */
public record BrokenFile(Problem problem, List<File> unsaved)
{
    /**
     * Creates a broken file.
     *
     * @param problem The problem of the file on the disk (never {@code null}).
     * @param unsaved The files to save (never {@code null}, no {@code null} element); copied.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public BrokenFile
    {
        Checks.notNull(problem, "Problem");
        Checks.notNull(unsaved, "Unsaved files");
        unsaved = List.copyOf(unsaved);
    }
}
