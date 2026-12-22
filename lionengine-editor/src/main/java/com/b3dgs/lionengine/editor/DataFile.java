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

import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * A data file given to a {@link FormatReader}: its parsed root and, for a reader that opens the file itself through
 * the resources, the resources of its folder and its key in them.
 *
 * <p>
 * The {@code root} was read by the strict {@link com.b3dgs.lionengine.JsonReader} of {@code core} with the
 * {@code source} as its source name, so its values give the line, the column and the JSON path of an error. The
 * {@code resources} read the folder of the file, in which {@code key} is its name: a reader that loads the file through
 * them reads the same bytes.
 * </p>
 *
 * <p>
 * Immutable.
 * </p>
 *
 * @param source The name of the file in the reports of the command, as given on its command line (never
 *            {@code null}).
 * @param root The root value of the file (never {@code null}).
 * @param resources The resources of the folder of the file (never {@code null}).
 * @param key The key of the file in the resources (never {@code null}).
 * @param folder The folder on the disk these resources read, for a reader that looks for other files of the project
 *            (ADR-0469); {@code null} when not known, a content checked without its project.
 * @since 11.0.0
 */
public record DataFile(String source, JsonValue root, Resources resources, ResourceKey key, File folder)
{
    /**
     * Creates a data file.
     *
     * @param source The name of the file in the reports of the command (never {@code null}).
     * @param root The root value of the file (never {@code null}).
     * @param resources The resources of the folder of the file (never {@code null}).
     * @param key The key of the file in the resources (never {@code null}).
     * @param folder The folder on the disk these resources read, {@code null} when not known.
     * @throws IllegalArgumentException If an argument other than the folder is {@code null}.
     */
    public DataFile
    {
        if (source == null || root == null || resources == null || key == null)
        {
            throw new IllegalArgumentException("Data file source, root, resources and key must not be null");
        }
    }
}
