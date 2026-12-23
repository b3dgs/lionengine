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

/**
 * The pointer over the level, as the gestures of the level tab read it ({@link LevelGesture}).
 *
 * @param tool The selected tool.
 * @param layer The index of the selected layer.
 * @param cell The column and the row under the pointer, from the bottom-left of the level, outside the level too.
 * @param x The horizontal position, in meters.
 * @param y The vertical position, in meters.
 * @param tolerance The distance the pointer may be from a shape or a point to pick it, in meters.
 * @param clicks The number of clicks of a press, {@code 2} for a double click.
 * @param free {@code true} with the menu shortcut key held: the positions do not snap, the brush paints a rectangle,
 *            the marks tool removes its mark.
 * @since 11.0.0
 */
public record LevelPress(LevelTool tool,
                         int layer,
                         TileCell cell,
                         double x,
                         double y,
                         double tolerance,
                         int clicks,
                         boolean free)
{
    // Data only.
}
