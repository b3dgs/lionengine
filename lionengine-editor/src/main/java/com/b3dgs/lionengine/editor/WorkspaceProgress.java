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

/**
 * Follows the opening of a project: its data files are read and checked one by one, which takes a few seconds for a
 * large game.
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface WorkspaceProgress
{
    /**
     * Tells how far the opening is, on the thread that opens the project: before the first file, then after each.
     *
     * @param done The number of files checked, from 0 to the total.
     * @param total The number of files found in the folders of the project.
     * @since 11.0.0
     */
    void advance(int done, int total);
}
