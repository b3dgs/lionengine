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
package com.b3dgs.lionengine.resources;

import com.b3dgs.lionengine.Checks;

/**
 * The argument checks and the folder rules shared by the providers and the types that read them (ADR-0007, ADR-0457).
 */
final class KeySpace
{
    /** Separator of the segments of a path. */
    static final String SEPARATOR = "/";

    /**
     * Returns the start of the paths of the keys under a folder of the key space.
     *
     * @param folder The folder: {@code ""} for the root, otherwise a path following the rules of {@link ResourceKey}.
     * @return {@code ""} for the root, otherwise the folder followed by the separator.
     * @throws IllegalArgumentException If {@code folder} is {@code null} or not a valid path.
     */
    static String toPrefix(String folder)
    {
        Checks.notNull(folder, "Folder");
        if (folder.isEmpty())
        {
            return "";
        }
        return new ResourceKey(folder).path() + SEPARATOR;
    }

    /**
     * Private constructor: static functions only.
     */
    private KeySpace()
    {
        super();
    }
}
