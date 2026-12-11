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
package com.b3dgs.lionengine.edit.live;

/**
 * The front-end of the interface of an in-game editor, chosen by the game for its device (ADR-0335 decision 3,
 * ADR-0354).
 *
 * @since 11.0.0
 */
public enum LiveFrontEnd
{
    /**
     * A mouse: the panel inspector, every parameter of a page, rows of {@link LiveEditor#MOUSE_ROW} pixels.
     */
    MOUSE,
    /**
     * A finger: only the {@code basic} parameters of a page, rows of {@link LiveEditor#TOUCH_ROW} pixels for a finger.
     */
    TOUCH;
}
