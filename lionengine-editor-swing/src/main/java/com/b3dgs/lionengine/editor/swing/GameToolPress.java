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
 * The pointer over a level, given to a tool of the game ({@link GameTool}).
 *
 * @param x The horizontal position, in meters of the level.
 * @param y The vertical position, in meters of the level, Y up.
 * @param tolerance The distance a point may be from a thing to pick it, in meters.
 * @param clicks The number of clicks of the press, {@code 2} for a double click.
 * @param free {@code true} with the menu shortcut key of the system held (Ctrl, Command on macOS): a tool reads it as
 *            "do not snap" or "remove".
 * @since 11.0.0
 */
public record GameToolPress(double x, double y, double tolerance, int clicks, boolean free)
{
    // Data only.
}
