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
package com.b3dgs.lionengine.editor.view.level;

import com.b3dgs.lionengine.tilemap.TileClasses;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * The classes of tiles a front end offers to the brush ({@link BrushTools}): its palette, with the report of the last
 * stroke (ADR-0480). Thread: the one of the view.
 *
 * @since 11.0.0
 */
public interface ClassChoices
{
    /**
     * Shows the classes of a tileset; the selection is kept when they are the ones shown already.
     *
     * @param classes The classes (never {@code null}).
     * @param tileset The tileset, which draws a tile of each class (never {@code null}).
     */
    void show(TileClasses classes, Tileset tileset);

    /**
     * Returns the selected class.
     *
     * @return The index of the class, {@link com.b3dgs.lionengine.editor.LevelBrush#ANY} for any.
     */
    int getSelected();

    /**
     * Shows the cells the last stroke could not fill.
     *
     * @param text The report, empty for none (never {@code null}).
     */
    void setReport(String text);
}
