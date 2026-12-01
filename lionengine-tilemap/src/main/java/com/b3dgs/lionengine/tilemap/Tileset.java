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

import java.util.Arrays;

import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The tileset of a {@link TileMap}: the sprite sheet whose cells are its tiles, and the map's own handle on the sheet
 * group that holds it, the auto-tiling rules and the collision property of its tiles (REQ-MAP-001, REQ-MAP-006,
 * REQ-MAP-008, REQ-SHEET-001, REQ-RES-003, ADR-0028, ADR-0032, ADR-0086, ADR-0089, ADR-0090).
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
 * Auto-tiling: the tileset holds the {@link AutoTileRules} that {@link TileMap#destroy(int, int)} applies to the
 * neighbors of a destroyed cell, {@link AutoTileRules#NONE} by default (no neighbor changes). The Tiled loader sets
 * the rules named by the tileset property {@code autotile}; a map built in code receives them with
 * {@link #setAutoTileRules(AutoTileRules)} (ADR-0032).
 * </p>
 *
 * <p>
 * Collision: each tile has a {@link TileCollision}, {@link TileCollision#EMPTY} by default. The shape query of the map
 * ({@link TileMap#query(com.b3dgs.lionengine.physics.Box, com.b3dgs.lionengine.physics.Box[])}) finds the cells whose
 * tile is {@link TileCollision#SOLID}, its platform query
 * ({@link TileMap#queryPlatforms(com.b3dgs.lionengine.physics.Box, com.b3dgs.lionengine.physics.Box[])}) the cells
 * whose tile is {@link TileCollision#ONE_WAY}, so a change of a cell changes its collision at once, and a change of the
 * property of a tile ({@link #setCollision(int, TileCollision)}) changes every cell holding that tile from the next
 * query on, with no notification (the tile-changed listener reports cells). The Tiled loader sets the property from
 * the tile property {@code collision} (ADR-0032, ADR-0090, ADR-0130).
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
    /** Detail of the number of tiles in a message. */
    private static final String TILES = " (tiles: ";

    /** The id of the sheet in its group. */
    private final ResourceKey id;
    /** The sheet whose cells are the tiles. */
    private final SpriteSheet sheet;
    /** The map's handle on the group of the sheet, released when the map closes. */
    private final SheetGroup group;
    /** The auto-tiling rules, checked against the tiles. */
    private AutoTileRules autoTileRules = AutoTileRules.NONE;
    /** The collision property of each tile, indexed by tile. */
    private final TileCollision[] collisions;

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
        collisions = new TileCollision[sheet.getCellCount()];
        Arrays.fill(collisions, TileCollision.EMPTY);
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
     * Returns the auto-tiling rules applied to the neighbors of a destroyed cell.
     *
     * @return The rules, {@link AutoTileRules#NONE} by default.
     * @throws IllegalStateException If the map is closed.
     */
    public AutoTileRules getAutoTileRules()
    {
        checkOpen();
        return autoTileRules;
    }

    /**
     * Sets the auto-tiling rules applied to the neighbors of a destroyed cell, in the update phase; the next
     * {@link TileMap#destroy(int, int)} uses them.
     *
     * @param rules The rules (never {@code null}; {@link AutoTileRules#NONE} for none), each tile below
     *            {@link #getTileCount()}.
     * @throws IllegalArgumentException If {@code rules} is {@code null} or gives a tile outside the tileset; nothing is
     *             changed.
     * @throws IllegalStateException If the map is closed.
     */
    public void setAutoTileRules(AutoTileRules rules)
    {
        checkOpen();
        if (rules == null)
        {
            throw new IllegalArgumentException("Auto-tiling rules are null");
        }
        final int count = sheet.getCellCount();
        if (rules.getMaxTile() >= count)
        {
            throw new IllegalArgumentException("Auto-tiling tile outside the tileset: "
                                               + rules.getMaxTile()
                                               + TILES
                                               + count
                                               + ')');
        }
        autoTileRules = rules;
    }

    /**
     * Returns the collision property of a tile. Allocates nothing.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @return The collision property, {@link TileCollision#EMPTY} unless set.
     * @throws IllegalArgumentException If the tile is not a tile of the tileset ({@link TileMap#EMPTY} included).
     * @throws IllegalStateException If the map is closed.
     */
    public TileCollision getCollision(int tile)
    {
        checkOpen();
        return collisions[checkTile(tile)];
    }

    /**
     * Sets the collision property of a tile, in the update phase: every cell of the map holding the tile is found by
     * the next shape query as the property says. Nothing is notified. Allocates nothing.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @param collision The collision property (never {@code null}).
     * @throws IllegalArgumentException If the tile is not a tile of the tileset ({@link TileMap#EMPTY} included) or
     *             the property is {@code null}; nothing is changed.
     * @throws IllegalStateException If the map is closed.
     */
    public void setCollision(int tile, TileCollision collision)
    {
        checkOpen();
        checkTile(tile);
        if (collision == null)
        {
            throw new IllegalArgumentException("Tile collision is null");
        }
        collisions[tile] = collision;
    }

    /**
     * Returns the collision property of a tile without the checks, for the shape queries of the map.
     *
     * @param tile The tile, a tile of the tileset.
     * @return The collision property.
     */
    TileCollision getCollisionUnchecked(int tile)
    {
        return collisions[tile];
    }

    /**
     * Returns the auto-tiling rules without the check of an open map, for {@link TileMap#destroy(int, int)}.
     *
     * @return The rules.
     */
    AutoTileRules getRules()
    {
        return autoTileRules;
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
     * Checks that a value is a tile of the tileset.
     *
     * @param tile The value.
     * @return The tile.
     * @throws IllegalArgumentException If the value is not a tile of the tileset.
     */
    private int checkTile(int tile)
    {
        if (tile < 0 || tile >= collisions.length)
        {
            throw new IllegalArgumentException("Tile outside the tileset: "
                                               + tile
                                               + TILES
                                               + collisions.length
                                               + ')');
        }
        return tile;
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
