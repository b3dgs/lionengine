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
 * The characters a {@link TextField} takes from the player: digits only for a port number, no space for a login
 * (REQ-UI-009, ADR-0593).
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface TextFilter
{
    /**
     * Tells whether the field takes a character typed or pasted. A control character, a line break among them, is never
     * asked: a field takes none.
     *
     * @param codePoint The Unicode code point.
     * @return {@code true} to take it, {@code false} to leave it out.
     */
    boolean accepts(int codePoint);
}
