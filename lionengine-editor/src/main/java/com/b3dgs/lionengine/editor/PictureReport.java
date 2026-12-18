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

/**
 * What the import of a level from a picture wrote and left to review (REQ-EDIT-016, ADR-0438).
 *
 * @param level The level file written, or kept when the folder held one of the same bytes.
 * @param written The files written, none when the folder held them with the same bytes (unmodifiable).
 * @param width The width of the level, in cells.
 * @param height The height of the level, in cells.
 * @param notFound The cells no tile matched, left empty, by row from the top of the picture then by column
 *            (unmodifiable).
 * @since 11.0.0
 */
public record PictureReport(File level, List<File> written, int width, int height, List<PictureReport.Cell> notFound)
{
    /**
     * Creates a report.
     *
     * @param level The level file.
     * @param written The files written.
     * @param width The width of the level, in cells.
     * @param height The height of the level, in cells.
     * @param notFound The cells not found.
     * @throws IllegalArgumentException If the level or a list is {@code null}.
     * @since 11.0.0
     */
    public PictureReport
    {
        if (level == null || written == null || notFound == null)
        {
            throw new IllegalArgumentException("Report level, files and cells must not be null");
        }
        written = List.copyOf(written);
        notFound = List.copyOf(notFound);
    }

    /**
     * Tells whether some cells were not found.
     *
     * @return {@code true} if a cell matched no tile.
     * @since 11.0.0
     */
    public boolean hasNotFound()
    {
        return !notFound.isEmpty();
    }

    /**
     * A cell of the picture that matched no tile.
     *
     * @param tx The column of the cell in the level.
     * @param ty The row of the cell in the level, from the bottom.
     * @param x The left of the cell in the picture, in pixels.
     * @param y The top of the cell in the picture, in pixels.
     * @since 11.0.0
     */
    public record Cell(int tx, int ty, int x, int y)
    {
        // Value type.
    }
}
