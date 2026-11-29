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
package com.b3dgs.lionengine.tilemap;

import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Loads a tile map from a resource, with its tileset (REQ-MAP-004, REQ-RES-004, REQ-RES-005, ADR-0009, ADR-0028,
 * ADR-0032, ADR-0088).
 *
 * <p>
 * The contract of every map format, checked by the loader suite of the {@code tilemap} test JAR (ADR-0045): an
 * implementation reads the map through the {@link com.b3dgs.lionengine.resources.Resources} given to its constructor,
 * puts the tileset sheet in the given {@link SheetGroup} under the tileset id of its format, or uses the sheet already
 * there under that id, so that several maps share one tileset, and returns a new {@link TileMap} of the cells of the
 * file, which holds its own handle on the group until it is closed (ADR-0086). The caller, normally the scene that
 * owns the group, owns the map and closes it.
 * </p>
 *
 * <p>
 * Errors: a missing or unreadable map, tileset or image raises the
 * {@link com.b3dgs.lionengine.resources.ResourceException} of its key; content that is not valid for the format raises
 * a {@link com.b3dgs.lionengine.DefinitionException} naming the file and the faulty value. The whole map is checked
 * before the sheet enters the group, so a failed load adds nothing to the group, holds no handle and leaves no image
 * cached; every stream opened is closed.
 * </p>
 *
 * <p>
 * Threads: {@link #load(SheetGroup, ResourceKey)} runs on the runtime thread, like the group (ADR-0018, ADR-0055).
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface TileMapLoader
{
    /**
     * Loads a map and its tileset.
     *
     * @param group The sheet group receiving the tileset sheet (never {@code null}); the caller keeps its own handle.
     * @param key The resource key of the map (never {@code null}).
     * @return The new map, open, holding its own handle on the group.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the group handle is released, if the image would exceed the limit of the cache,
     *             or if called on another thread than the owner of the cache.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the map, its tileset or its image is missing
     *             ({@code MISSING}) or cannot be read ({@code INACCESSIBLE}).
     * @throws com.b3dgs.lionengine.DefinitionException If the content is not valid for the format.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the tileset image cannot be decoded.
     */
    TileMap load(SheetGroup group, ResourceKey key);
}
