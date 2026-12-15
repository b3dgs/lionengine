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
package com.b3dgs.lionengine.edit.session;

/**
 * A document the game has opened, as its hello describes it (ADR-0402).
 *
 * @param key The resource key of its file (never {@code null}).
 * @param format The name of its format (never {@code null}).
 * @param base The hash of the bytes the game opened, the base of its first change (never {@code null}).
 * @param hash The hash of the document now (never {@code null}).
 * @param revision The revision of the document now.
 * @since 11.0.0
 */
public record SessionDocument(String key, String format, String base, String hash, int revision)
{
    /**
     * Checks the values.
     *
     * @throws IllegalArgumentException If a value is {@code null} or the revision is negative.
     */
    public SessionDocument
    {
        final boolean names = key != null && format != null;
        if (!names || base == null || hash == null || revision < 0)
        {
            throw new IllegalArgumentException("Invalid document: " + key);
        }
    }
}
