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
package com.b3dgs.lionengine.examples.tilemap;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Finds the solid tiles of a map through its shape query, destroys one and queries again (REQ-MAP-008, REQ-MAP-002,
 * ADR-0028, ADR-0032, ADR-0090).
 *
 * <p>
 * The map is 8 by 3 tiles of 16 by 16 pixels over a tileset of two tiles: rock, solid, and grass, empty in collision
 * (a decoration the objects walk through). The bottom row is rock; a grass tile lies on it at {@code (2, 1)}. A map
 * built in code sets the collision of its tiles with {@code Tileset.setCollision}; a map loaded from Tiled gets it from
 * the tile property {@code collision}, {@code "empty"} or {@code "solid"}. The map is placed in the world at the
 * origin {@code (-4, 0)} with tiles of 0.5 m, so it covers {@code [-4, 0] x [0, 1.5]} in meters, while rendering stays
 * in pixels.
 * </p>
 *
 * <p>
 * In the update phase, the game queries the area {@code [-3, -2] x [0, 1]}, the cells {@code (2, 0)}, {@code (3, 0)},
 * {@code (2, 1)} and {@code (3, 1)}: the query writes the two rock boxes, the grass and the empty cell having no box.
 * It destroys the rock {@code (3, 0)}; the next query finds the one rock left, at once. This is the query the standard
 * {@code CollisionSystem} makes to push its objects out of the tiles (ADR-0083): a game gives it the map as its shape
 * query. Headless; nothing is rendered.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileCollisionExample
{
    /** Key of the tileset image, in the game data: 32 by 16 pixels. */
    public static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/rock.png");
    /** Id of the tileset sheet. */
    public static final ResourceKey TILES = new ResourceKey("tiles/rock");
    /** The rock tile, solid. */
    public static final int ROCK = 0;
    /** The grass tile, empty in collision. */
    public static final int GRASS = 1;
    /** Width of the map in tiles. */
    public static final int WIDTH = 8;
    /** Height of the map in tiles. */
    public static final int HEIGHT = 3;
    /** Horizontal world coordinate of the left edge of the map, in meters. */
    public static final double ORIGIN_X = -4.0;
    /** Size of a tile in the world, in meters. */
    public static final double TILE_METERS = 0.5;
    /** Column of the destroyed rock. */
    public static final int DESTROYED = 3;

    /** Size of a tile in pixels. */
    private static final int TILE_SIZE = 16;
    /** Column of the grass tile. */
    private static final int GRASS_COLUMN = 2;
    /** Size of the queried area, in meters: two tiles. */
    private static final double AREA = 2.0 * TILE_METERS;

    /**
     * Private constructor.
     */
    private TileCollisionExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Builds the map, queries its solid tiles, destroys one and queries again, then releases the scene's handle and
     * closes the map.
     *
     * @param resources The resources holding {@link #TILES_IMAGE}.
     * @param textures The texture store of the render backend.
     * @return The counts and the first box of each query.
     */
    public static Result run(Resources resources, TextureStore textures)
    {
        final SheetGroup scene = new SheetGroup(new ImageCache(resources, textures));
        scene.add(TILES, TILES_IMAGE, new SheetGrid(TILE_SIZE, TILE_SIZE));
        // #region tile-collision-map
        final TileMap map = new TileMap(scene, TILES, WIDTH, HEIGHT);
        map.getTileset().setCollision(ROCK, TileCollision.SOLID);
        for (int tx = 0; tx < WIDTH; tx++)
        {
            map.set(tx, 0, ROCK);
        }
        map.set(GRASS_COLUMN, 1, GRASS);
        map.setPlacement(ORIGIN_X, 0.0, TILE_METERS);
        // #endregion tile-collision-map

        // Update phase: the caller owns the area and the result boxes, the query allocates nothing.
        // #region tile-collision-query
        final Box area = new Box(ORIGIN_X + (GRASS_COLUMN + 1) * TILE_METERS, AREA / 2.0, AREA, AREA);
        final Box[] results =
        {
            new Box(), new Box(), new Box(), new Box()
        };
        final int before = map.query(area, results);
        // #endregion tile-collision-query
        final Box first = new Box();
        first.set(results[0]);

        map.destroy(DESTROYED, 0);
        final int after = map.query(area, results);

        final Result result = new Result(before, first, after, results[0]);
        scene.release();
        map.close();
        return result;
    }

    /**
     * Result of the example.
     *
     * @param before The solid tiles found before the destruction: the two rocks.
     * @param firstBefore The first box found before: the rock {@code (2, 0)}, centered on {@code (-2.75, 0.25)}.
     * @param after The solid tiles found after the destruction: the one rock left.
     * @param firstAfter The first box found after: the rock {@code (2, 0)} again.
     * @since 11.0.0
     */
    public record Result(int before, Box firstBefore, int after, Box firstAfter)
    {
        // Value type of the example.
    }
}
