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
package com.b3dgs.lionengine.editor.swing;

/**
 * The tools of the level tab (level-format.md "The level tab", decision 22, ADR-0389): what a press, a drag and a
 * release of the left button do in the view. Each gesture is one group of the level document, applied through the
 * workspace at the release.
 */
enum LevelTool
{
    /** Paints the selected tile with its orientation in each cell the drag crosses. */
    PAINT("Paint"),
    /** Empties each cell the drag crosses. */
    ERASE("Erase"),
    /** Paints the selected tile in every cell of the rectangle from the press to the release. */
    FILL("Fill"),
    /** Selects the tile and the orientation of the cell pressed. */
    PICK("Pick");

    /** The label shown. */
    private final String label;

    /**
     * Creates a tool.
     *
     * @param label The label shown.
     */
    LevelTool(String label)
    {
        this.label = label;
    }

    @Override
    public String toString()
    {
        return label;
    }
}
