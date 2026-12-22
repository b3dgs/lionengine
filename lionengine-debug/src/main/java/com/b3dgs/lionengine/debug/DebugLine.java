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
package com.b3dgs.lionengine.debug;

/**
 * A line of the game in a {@link DebugOverlay}: a few values the developer follows while playing, such as the state of
 * the player or the number of objects (REQ-DEBUG-001, ADR-0467).
 *
 * <p>
 * Added with {@link DebugOverlay#addLine(DebugLine)} and asked for its text at each drawing of a shown overlay, on the
 * runtime thread, so that a hidden overlay costs nothing.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface DebugLine
{
    /**
     * Writes the text of the line. Appends without allocating: numbers and texts, no concatenation.
     *
     * @param target The builder of the overlay, empty, to append the text to (never {@code null}); it must not be kept.
     */
    void write(StringBuilder target);
}
