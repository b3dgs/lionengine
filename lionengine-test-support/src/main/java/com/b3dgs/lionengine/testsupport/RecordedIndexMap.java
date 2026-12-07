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
package com.b3dgs.lionengine.testsupport;

/**
 * Description of an index map created in the {@link RecordingBackend}, as given at its creation (ADR-0245,
 * REQ-RASTER-001); its slots are read with {@link RecordingBackend#getSlots(int)}.
 *
 * <p>
 * Immutable.
 * </p>
 *
 * @param x The left edge of its rectangle in texture pixels.
 * @param y The top edge of its rectangle in texture pixels.
 * @param width The width of its rectangle in pixels.
 * @param height The height of its rectangle in pixels.
 * @param colors The number of colors of the line palettes it is drawn with.
 * @since 11.0.0
 */
public record RecordedIndexMap(int x, int y, int width, int height, int colors)
{
    // Value type of the recording backend.
}
