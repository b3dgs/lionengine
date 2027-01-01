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

import com.b3dgs.lionengine.JsonValue;

/**
 * Finds the picture of a data file of a format (ADR-0630), given by a game to
 * {@link FormatData#setIcon(String, FileIconFinder)}: the desktop editor shows it in place of the icon of the kind.
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface FileIconFinder
{
    /**
     * Finds the picture of a file. Called on a background thread: it reads its argument and nothing else.
     *
     * @param root The root of the file, which its reader accepts (never {@code null}).
     * @return The picture, {@code null} for none.
     * @throws com.b3dgs.lionengine.DefinitionException If a member is not as expected: the file has no picture.
     */
    FileIcon find(JsonValue root);
}
