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
 * What an import of a level did (level-format.md, "Import of Tiled and LDtk", {@link LevelImporter}): the level file,
 * the files it wrote and the lines left to review.
 *
 * @param level The level file in the folder: written, or already there with the same bytes.
 * @param written The files written, the tileset files first in the order of the tile layers, then the level; a file
 *            of the folder that already had the same bytes is not written again and not listed; unmodifiable.
 * @param review The lines left to review, each with the source file, then the tileset or the object and what it left
 *            out: a property no parameter of its definition names, a value its parameter refuses, a reference to
 *            another entity, the properties of an object that became a shape, the terrain rules of a Tiled wang set;
 *            empty when nothing is to review; unmodifiable.
 * @since 11.0.0
 */
public record ImportReport(File level, List<File> written, List<String> review)
{
    /**
     * Creates a report.
     *
     * @param level The level file (never {@code null}).
     * @param written The files written (never {@code null}); copied.
     * @param review The lines to review (never {@code null}); copied.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public ImportReport
    {
        Checks.notNull(level, "Report level");
        Checks.notNull(written, "Files");
        Checks.notNull(review, "Review");
        written = List.copyOf(written);
        review = List.copyOf(review);
    }

    /**
     * Tells whether the import left something to review.
     *
     * @return {@code true} if there is a line to review.
     * @since 11.0.0
     */
    public boolean hasReview()
    {
        return !review.isEmpty();
    }
}
