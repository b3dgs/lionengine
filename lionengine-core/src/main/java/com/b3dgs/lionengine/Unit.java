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
package com.b3dgs.lionengine;

/**
 * Unit of a numeric {@link Parameter}: one of the units every part of the engine uses (how-the-engine-works.md,
 * section 10), declared by the schema of a factory, never converted (ADR-0331, REQ-EDIT-002).
 *
 * <p>
 * A value is read in the unit its parameter declares: a parameter in {@link #METERS} gives meters. The unit documents
 * the value for an editor and for the JSON Schema of a format; it changes nothing when reading.
 * </p>
 *
 * @since 11.0.0
 */
public enum Unit
{
    /** No unit: a count, a factor, a bit set, a text. */
    NONE,
    /** Meters: a position, a size, a distance. */
    METERS,
    /** Seconds: a time, a duration. */
    SECONDS,
    /** Meters per second: a speed. */
    METERS_PER_SECOND,
    /** Meters per second squared: an acceleration, gravity (negative: down). */
    METERS_PER_SECOND_SQUARED,
    /** Degrees: an angle, counter-clockwise, 0 pointing right. */
    DEGREES,
    /** Pixels: a position or a size in an image or on the screen. */
    PIXELS,
    /** Pixels per second: a speed on the screen, such as the drift of a background layer. */
    PIXELS_PER_SECOND,
    /** Tiles: a whole number of tiles of a map, counted from the bottom-left. */
    TILES
}
