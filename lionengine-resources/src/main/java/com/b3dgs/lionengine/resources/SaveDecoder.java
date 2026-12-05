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
package com.b3dgs.lionengine.resources;

/**
 * Decodes the content of a save read by {@link SaveStore#read(ResourceKey, SaveDecoder)}, in the game's own format
 * (ADR-0189, REQ-SAVE-005).
 *
 * <p>
 * {@code resources} deals in bytes only: a game that saves JSON decodes them with the JSON reader of {@code core} and
 * its typed configuration. A decoder refuses invalid content by throwing an unchecked exception of its own (for JSON,
 * the definition exception with the key, line, column and path): the store then tries the backup copy, and throws that
 * exception again when no copy can be decoded.
 * </p>
 *
 * @param <T> The type of the decoded value.
 * @since 11.0.0
 */
@FunctionalInterface
public interface SaveDecoder<T>
{
    /**
     * Decodes the whole content of a copy of a save.
     *
     * @param key The key read: the key of the save or the key of its backup, to name in an error.
     * @param data The whole content, a new array owned by the decoder.
     * @return The decoded value.
     */
    T decode(ResourceKey key, byte[] data);
}
