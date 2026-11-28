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
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The tileset of a {@link TileMap}: the sprite sheet whose cells are its tiles, and the map's own handle on the sheet
 * group that holds it (REQ-MAP-001, REQ-SHEET-001, REQ-RES-003, ADR-0028, ADR-0086).
 *
 * <p>
 * A tileset is created by its map and owned by it: the map acquires a handle on the {@link SheetGroup} of the sheet
 * when it is created and releases it when it is closed ({@link TileMap#close()}), so the images of the group stay
 * cached while the map is open, even once the scene released its own handle (ADR-0028, decision 5). The tileset never
 * owns image data: the cache and the group do.
 * </p>
 *
 * <p>
 * Tiles are the cells of the sheet, numbered row by row from the top-left cell of the image, starting at {@code 0}
 * ({@link SpriteSheet}); a tile of the map is one of these indices or {@link TileMap#EMPTY}. The sheet and its grid
 * never change.
 * </p>
 *
 * <p>
 * Once the map is closed, every call throws an {@link IllegalStateException}. Runtime thread only, like its map
 * (ADR-0018); the rule is documented, not checked (ADR-0055).
 * </p>
 *
 * @since 11.0.0
 */
public final class Tileset
{
    /** The id of the sheet in its group. */
    private final ResourceKey id;
    /** The sheet whose cells are the tiles. */
    private final SpriteSheet sheet;
    /** The map's handle on the group of the sheet, released when the map closes. */
    private final SheetGroup group;

    /**
     * Creates the tileset of a map.
     *
     * @param id The id of the sheet in its group.
     * @param sheet The sheet whose cells are the tiles.
     * @param group The map's own handle on the group of the sheet, released by {@link #release()}.
     */
    Tileset(ResourceKey id, SpriteSheet sheet, SheetGroup group)
    {
        super();

        this.id = id;
        this.sheet = sheet;
        this.group = group;
    }

    /**
     * Returns the id of the sheet in its group, the resource key the map refers to its tileset with (ADR-0007,
     * ADR-0028).
     *
     * @return The id of the sheet.
     * @throws IllegalStateException If the map is closed.
     */
    public ResourceKey getId()
    {
        checkOpen();
        return id;
    }

    /**
     * Returns the sprite sheet whose cells are the tiles.
     *
     * @return The sheet; its image stays cached while the map is open.
     * @throws IllegalStateException If the map is closed.
     */
    public SpriteSheet getSheet()
    {
        checkOpen();
        return sheet;
    }

    /**
     * Returns the number of tiles: the cells of the sheet, the tiles of the map being {@code 0} to this number minus
     * {@code 1}.
     *
     * @return The number of tiles, at least {@code 1}.
     * @throws IllegalStateException If the map is closed.
     */
    public int getTileCount()
    {
        checkOpen();
        return sheet.getCellCount();
    }

    /**
     * Releases the map's handle on the group; idempotent. The last release of the group releases its images.
     *
     * @throws IllegalStateException If called on another thread than the owner of the image cache; the handle stays
     *             acquired then.
     */
    void release()
    {
        group.release();
    }

    /**
     * Checks that the map is open.
     *
     * @throws IllegalStateException If the map is closed.
     */
    private void checkOpen()
    {
        if (group.isReleased())
        {
            throw new IllegalStateException(TileMap.ERROR_CLOSED);
        }
    }
}
