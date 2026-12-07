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
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * Builds a hill of slope tiles and reads the height of its floor under three points through the slope query of the
 * map (REQ-MAP-014, REQ-MAP-012, ADR-0229, ADR-0231, ADR-0240).
 *
 * <p>
 * The map is 8 by 3 tiles of 16 by 16 pixels over a tileset of three tiles: rock ({@link #ROCK}, solid) and the two
 * halves of a slope of 22.5 degrees, rising over two tiles: {@link #LOW} from the bottom of its cell to the middle,
 * {@link #HIGH} from the middle to the top ({@link Tileset#setSlope(int, double, double)}, heights in fractions of a
 * cell). The bottom row is rock; on it the hill rises over the cells {@code (2, 1)} and {@code (3, 1)} and falls over
 * {@code (4, 1)} and {@code (5, 1)}, the same two tiles placed with the horizontal flip, which swaps the heights of a
 * slope. A Tiled tileset gives the same tiles by the tile property {@code collision} {@code "slope"} with
 * {@code slope-left} and {@code slope-right}. The map is placed in the world at the origin {@code (0, 0)} with tiles of
 * 0.5 m, so the hill covers {@code [1, 3]} in meters and its top is at 1 m.
 * </p>
 *
 * <p>
 * In the update phase, the game queries the slopes of the hill row: four cells, each a {@link Slope} of its box and
 * its heights. Then it reads the floor under a point as a collision would: a thin vertical area at the point finds the
 * slopes whose cell it crosses (both cells at the edge of two), and the highest of their surfaces at the point,
 * {@link Slope#getSurfaceY(double)}, is the floor. This is the query the standard {@code CollisionSystem} makes to put
 * a mover on a slope (REQ-STD-018): a game gives it {@code map::querySlopes}. Headless; nothing is rendered.
 * </p>
 *
 * @since 11.0.0
 */
public final class SlopeTilesExample
{
    /** Key of the tileset image, in the game data: 48 by 16 pixels. */
    public static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/hill.png");
    /** Id of the tileset sheet. */
    public static final ResourceKey TILES = new ResourceKey("tiles/hill");
    /** The rock tile, solid. */
    public static final int ROCK = 0;
    /** The low half of the hill: its surface from the bottom of the cell to the middle. */
    public static final int LOW = 1;
    /** The high half of the hill: its surface from the middle of the cell to the top. */
    public static final int HIGH = 2;
    /** Width of the map in tiles. */
    public static final int WIDTH = 8;
    /** Height of the map in tiles. */
    public static final int HEIGHT = 3;
    /** Size of a tile in the world, in meters. */
    public static final double TILE_METERS = 0.5;
    /** The point on the rising side of the hill, in meters: the middle of the cell {@code (2, 1)}. */
    public static final double RISE_X = 1.25;
    /** The point at the top of the hill, in meters: the edge of the cells {@code (3, 1)} and {@code (4, 1)}. */
    public static final double TOP_X = 2.0;
    /** The point on the falling side of the hill, in meters: the middle of the cell {@code (5, 1)}. */
    public static final double FALL_X = 2.75;

    /** Size of a tile in pixels. */
    private static final int TILE_SIZE = 16;
    /** Column of the low half rising. */
    private static final int RISE_LOW = 2;
    /** Column of the high half rising. */
    private static final int RISE_HIGH = 3;
    /** Column of the high half falling, flipped. */
    private static final int FALL_HIGH = 4;
    /** Column of the low half falling, flipped. */
    private static final int FALL_LOW = 5;
    /** Width of the hill, in tiles. */
    private static final double HILL_TILES = 4.0;
    /** Height of a slope at the middle of its cell. */
    private static final double MIDDLE = 0.5;
    /** Width of the vertical area reading the floor under a point, in meters. */
    private static final double PROBE = 0.001;

    /**
     * Private constructor.
     */
    private SlopeTilesExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Builds the map, queries the slopes of the hill and reads its floor under three points, then releases the scene's
     * handle and closes the map.
     *
     * @param cache The image cache of the game, its resources holding {@link #TILES_IMAGE}.
     * @return The number of slopes of the hill and the height of the floor under the three points.
     */
    public static Result run(ImageCache cache)
    {
        final SheetGroup scene = new SheetGroup(cache);
        scene.add(TILES, TILES_IMAGE, new SheetGrid(TILE_SIZE, TILE_SIZE));
        final TileMap map = new TileMap(scene, TILES, WIDTH, HEIGHT);
        final Tileset tileset = map.getTileset();
        tileset.setCollision(ROCK, TileCollision.SOLID);
        tileset.setSlope(LOW, 0.0, MIDDLE);
        tileset.setSlope(HIGH, MIDDLE, 1.0);
        for (int tx = 0; tx < WIDTH; tx++)
        {
            map.set(tx, 0, ROCK);
        }
        map.set(RISE_LOW, 1, LOW);
        map.set(RISE_HIGH, 1, HIGH);
        map.set(FALL_HIGH, 1, HIGH, TileOrientation.FLIP_HORIZONTAL);
        map.set(FALL_LOW, 1, LOW, TileOrientation.FLIP_HORIZONTAL);
        map.setPlacement(0.0, 0.0, TILE_METERS);

        // Update phase: the caller owns the area and the result slopes, the query allocates nothing.
        final Box area = new Box(FALL_HIGH * TILE_METERS, 1.5 * TILE_METERS, HILL_TILES * TILE_METERS, TILE_METERS);
        final Slope[] results =
        {
            new Slope(), new Slope(), new Slope(), new Slope()
        };
        final int slopes = map.querySlopes(area, results);

        final Result result = new Result(slopes,
                                         floorAt(map, RISE_X, area, results),
                                         floorAt(map, TOP_X, area, results),
                                         floorAt(map, FALL_X, area, results));
        scene.release();
        map.close();
        return result;
    }

    /**
     * Reads the floor of the slopes under a point: the highest surface of the slopes whose cell a thin vertical area at
     * the point crosses.
     *
     * @param map The map.
     * @param x The horizontal coordinate of the point, in meters.
     * @param area The area, set to the vertical area at the point.
     * @param results The slopes receiving the found cells.
     * @return The height of the floor, in meters; negative infinity without slope under the point.
     */
    private static double floorAt(TileMap map, double x, Box area, Slope[] results)
    {
        area.set(x, HEIGHT * TILE_METERS / 2.0, PROBE, HEIGHT * TILE_METERS);
        final int count = Math.min(map.querySlopes(area, results), results.length);
        double floor = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < count; i++)
        {
            floor = Math.max(floor, results[i].getSurfaceY(x));
        }
        return floor;
    }

    /**
     * Result of the example.
     *
     * @param slopes The slopes of the hill row: its four cells.
     * @param rise The floor under {@link #RISE_X}, in meters: 0.625, a quarter of the way up the low half.
     * @param top The floor under {@link #TOP_X}, in meters: 1, the top of the hill.
     * @param fall The floor under {@link #FALL_X}, in meters: 0.625, the flipped low half mirroring the rise.
     * @since 11.0.0
     */
    public record Result(int slopes, double rise, double top, double fall)
    {
        // Value type of the example.
    }
}
