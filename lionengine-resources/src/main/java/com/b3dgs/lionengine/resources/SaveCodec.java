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
 * Decodes and encodes the content of a save, in the game's own format: the {@link SaveDecoder} of its reads with the
 * encoder of its writes (ADR-0481, REQ-SAVE-005).
 *
 * <p>
 * Given to the saved document of {@code composition}, which reads a file at the start and writes it when it changed.
 * The bytes of two equal values must be equal, since a document that did not change is not written: write the members
 * in a fixed order. For JSON, the encoder is the JSON writer of {@code core}, each member written by the parameter that
 * reads it.
 * </p>
 *
 * @param <T> The type of the value.
 * @since 11.0.0
 */
public interface SaveCodec<T> extends SaveDecoder<T>
{
    /**
     * Encodes a value as the whole content of a save. Runtime thread only.
     *
     * @param value The value (never {@code null}).
     * @return The whole content, a new array.
     */
    byte[] encode(T value);
}
