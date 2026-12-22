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
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.MoverSide;

/**
 * A block hit from below, found by a tile contact listener (REQ-STD-012, ADR-0083, ADR-0136).
 *
 * <p>
 * The map is 8 by 6 tiles of one meter: a floor of rock and two blocks side by side at {@code (3, 3)} and
 * {@code (4, 3)}, a bonus and a brick, all solid. The hero of {@link OneWayPlatformExample} (the world of
 * {@link Planks}) jumps from the floor under the bonus block, a little to its right. The collision system pushes it
 * under the blocks and tells its {@code TileContactListener} the side, {@code CEILING}, and the shape that stopped it:
 * the cell nearest to the center of the hero, the bonus block, whose center gives the cell. The game turns that cell
 * into a used block; the hero falls back to the floor. Headless; nothing is rendered.
 * </p>
 *
 * @since 11.0.0
 */
public final class BlockHitExample
{
    /** Key of the tileset image, in the game data: 64 by 16 pixels. */
    public static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/blocks.png");
    /** Id of the tileset sheet. */
    public static final ResourceKey TILES = new ResourceKey("tiles/blocks");
    /** The rock tile. */
    public static final int ROCK = 0;
    /** The bonus block. */
    public static final int BONUS = 1;
    /** The used block. */
    public static final int USED = 2;
    /** The brick. */
    public static final int BRICK = 3;
    /** Column of the bonus block. */
    public static final int BONUS_X = 3;
    /** Row of the blocks. */
    public static final int BLOCK_ROW = 3;

    /** Side of a tile, in pixels. */
    private static final int TILE_SIZE = 16;
    /** Size of the map, in tiles. */
    private static final int SIZE = 8;
    /** Horizontal center of the hero, in meters: under the bonus block, right of its center. */
    private static final double HERO_X = 3.8;
    /** Steps played: one second. */
    private static final int STEPS = 60;

    /**
     * Private constructor.
     */
    private BlockHitExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example.
     *
     * @param resources The resources, holding {@link #TILES_IMAGE}.
     * @param textures The textures of the render backend.
     * @return What happened.
     */
    public static Result run(Resources resources, TextureStore textures)
    {
        final SheetGroup scene = new SheetGroup(new ImageCache(resources, textures));
        scene.add(TILES, TILES_IMAGE, new SheetGrid(TILE_SIZE, TILE_SIZE));
        final TileMap map = new TileMap(scene, TILES, SIZE, SIZE);
        for (int tile = ROCK; tile <= BRICK; tile++)
        {
            map.getTileset().setCollision(tile, TileCollision.SOLID);
        }
        for (int x = 0; x < SIZE; x++)
        {
            map.set(x, 0, ROCK);
        }
        map.set(BONUS_X, BLOCK_ROW, BONUS);
        map.set(BONUS_X + 1, BLOCK_ROW, BRICK);

        final Planks planks = new Planks(map, HERO_X, 1.0 + OneWayPlatformExample.SIZE / 2.0);
        final int[] hit =
        {
            -1, -1
        };
        planks.getCollision().addTileContactListener((object, side, shape) ->
        {
            if (side == MoverSide.CEILING)
            {
                hit[0] = (int) Math.floor(shape.getX());
                hit[1] = (int) Math.floor(shape.getY());
                map.set(hit[0], hit[1], USED);
            }
        });
        for (int step = 0; step < STEPS; step++)
        {
            planks.step();
        }
        final Result result = new Result(hit[0], hit[1], map.get(BONUS_X, BLOCK_ROW), planks.getY());
        map.close();
        scene.release();
        return result;
    }

    /**
     * What happened.
     *
     * @param hitX The column of the block hit, {@code -1} if none.
     * @param hitY The row of the block hit, {@code -1} if none.
     * @param bonusTile The tile of the bonus block after the hit.
     * @param heroY The center of the hero after one second, in meters.
     */
    public record Result(int hitX, int hitY, int bonusTile, double heroY)
    {
        // Value type of the example.
    }
}
