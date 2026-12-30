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
package com.b3dgs.lionengine.ui;

/**
 * The four directions of the focus navigation, held by the game from its keys, a D-pad or a stick it reads as a
 * direction (REQ-UI-001, REQ-UI-002, ADR-0198 decisions 2 and 3).
 *
 * <p>
 * Along the axis of a page ({@link Page.Axis}), {@link #UP} and {@link #LEFT} go to the previous focusable widget,
 * {@link #DOWN} and {@link #RIGHT} to the next one; across the axis, a direction goes to the focused widget. A link
 * set on a widget for a direction ({@link Page#link(Widget, Direction, Widget)}) overrides both. On a mirrored screen
 * ({@link UiScreen#setMirror(int)}), the game still gives what the player holds, and the page and its widgets read
 * {@link #LEFT} for a {@link #RIGHT} held and the reverse, so that the focus goes where the player points.
 * </p>
 *
 * @since 11.0.0
 */
public enum Direction
{
    /** Up: the previous widget of a vertical page. */
    UP,
    /** Down: the next widget of a vertical page. */
    DOWN,
    /** Left: the previous widget of a horizontal page. */
    LEFT,
    /** Right: the next widget of a horizontal page. */
    RIGHT
}
