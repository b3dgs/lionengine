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
package com.b3dgs.lionengine.graphics;

/**
 * Horizontal alignment of a text drawn by a {@link BitmapFont}: which point of the text the given position is
 * (REQ-SPRITE-011, ADR-0111).
 *
 * @since 11.0.0
 */
public enum TextAlign
{
    /** The position is the left edge of the text. */
    LEFT,
    /** The position is the horizontal center of the text. */
    CENTER,
    /** The position is the right edge of the text. */
    RIGHT
}
