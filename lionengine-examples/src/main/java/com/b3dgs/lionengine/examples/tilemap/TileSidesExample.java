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

import java.util.List;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * A box crossing the three slopes, a wall solid on its left only and a ceiling solid underneath only, its ground probed
 * at every step (REQ-MAP-021 to REQ-MAP-023, REQ-STD-023, ADR-0423).
 *
 * <p>
 * The map is {@value #WIDTH} by {@value #HEIGHT} tiles of 16 by 16 pixels, one meter each, over a tileset of eight
 * tiles: rock ({@link #ROCK}, solid), the slope of 1:1 ({@link #RISE}, {@code (0, 1)}), the two halves of the slope of
 * 1:2 ({@link #LOW}, {@code (0, 0.5)}, and {@link #HIGH}, {@code (0.5, 1)}), the two cells of the slope of 2:1
 * ({@link #STEEP}, {@code (0, 2)}, its line clipped at the top of its cell, and {@link #STEEP_TOP}, {@code (-1, 1)},
 * without floor on its left half), set by {@link Tileset#setSlope(int, double, double)}; a wall solid on its left side
 * only ({@link #WALL}) and a ceiling solid on its bottom side only ({@link #CEILING}), set by
 * {@link Tileset#setSides(int, int)}. The bottom row is rock, its top at 1 m. From the left: the 1:1 slope rises over
 * the cell {@code (3, 1)} onto a block of rock, the 1:2 slope falls over {@code (5, 1)} and {@code (6, 1)} (flipped),
 * the cell {@code (7, 0)} has the own mark {@link #HURT} (a {@code TileMarks}), the 2:1 slope rises over the column
 * {@code 8} to a block of rock two tiles high and falls over the column {@code 10} (flipped), the wall stands at
 * {@code (13, 1)} and the ceiling at {@code (15, 2)}. The standard {@code CollisionSystem} takes the map as its solid
 * shapes, {@code map::querySlopes} as its slopes, {@code map::querySides} as its sided cells and the marks as its mark
 * query; a {@code GroundProbe} reads the ground under the two feet of the box.
 * </p>
 *
 * <p>
 * The box, of {@value #SIZE} m, under a gravity of {@value #GRAVITY} m/s², starts above the ceiling at
 * {@code x = }{@value #START_X} and falls through it (its top is not solid) onto the floor; it jumps at
 * {@value #JUMP_SPEED} m/s and its head stops under the ceiling (its bottom is solid); it walks left at
 * {@value #WALK_SPEED} m/s through the wall (entered by its right side, not solid), down and up the three slopes
 * without leaving the ground, to {@code x = }{@value #TURN_X}; then it walks back right, over the slopes again, until
 * the left side of the wall stops it. Each change of the ground under its feet is printed, one line: its position, the
 * kind of floor under its left and right feet, and their marks. Headless; nothing is rendered.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileSidesExample
{
    /** Key of the tileset image, in the game data: 128 by 16 pixels. */
    public static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/sides.png");
    /** Id of the tileset sheet. */
    public static final ResourceKey TILES = new ResourceKey("tiles/sides");
    /** The rock tile, solid. */
    public static final int ROCK = 0;
    /** The slope of 1:1, from the bottom of its cell at the left to the top at the right. */
    public static final int RISE = 1;
    /** The low half of the slope of 1:2. */
    public static final int LOW = 2;
    /** The high half of the slope of 1:2. */
    public static final int HIGH = 3;
    /** The low cell of the slope of 2:1, {@code (0, 2)}: rising over its left half, flat on its right half. */
    public static final int STEEP = 4;
    /** The high cell of the slope of 2:1, {@code (-1, 1)}: without floor on its left half, rising on its right half. */
    public static final int STEEP_TOP = 5;
    /** The wall, solid on its left side only. */
    public static final int WALL = 6;
    /** The ceiling, solid on its bottom side only. */
    public static final int CEILING = 7;
    /** The mark of a hurting cell, the mark {@code 0}. */
    public static final int HURT = 1;
    /** Width of the map in tiles. */
    public static final int WIDTH = 18;
    /** Height of the map in tiles. */
    public static final int HEIGHT = 5;
    /** Gravity, in meters per second squared. */
    public static final double GRAVITY = -20.0;
    /** Walking speed, in meters per second. */
    public static final double WALK_SPEED = 3.0;
    /** Jumping speed, in meters per second: 0.9 m high without the ceiling. */
    public static final double JUMP_SPEED = 6.0;
    /** Side of the box, in meters. */
    public static final double SIZE = 0.5;
    /** Where the box starts, under the ceiling, in meters. */
    public static final double START_X = 15.5;
    /** Where the box starts, above the ceiling, in meters. */
    public static final double START_BOTTOM = 3.25;
    /** Where the box turns back, in meters. */
    public static final double TURN_X = 1.5;
    /** Top of the floor, in meters. */
    public static final double FLOOR = 1.0;
    /** Bottom of the ceiling, in meters. */
    public static final double CEILING_BOTTOM = 2.0;
    /** Left of the wall, in meters. */
    public static final double WALL_LEFT = 13.0;

    /** Side of a tile, in pixels. */
    private static final int TILE_SIZE = 16;
    /** Column of the slope of 1:1. */
    private static final int RISE_COLUMN = 3;
    /** Column of the block of rock after the slope of 1:1. */
    private static final int BLOCK_COLUMN = 4;
    /** Column of the high half of the slope of 1:2. */
    private static final int HIGH_COLUMN = 5;
    /** Column of the low half of the slope of 1:2. */
    private static final int LOW_COLUMN = 6;
    /** Column of the hurting cell. */
    private static final int HURT_COLUMN = 7;
    /** Column of the rising slope of 2:1. */
    private static final int STEEP_COLUMN = 8;
    /** Column of the block of rock of the slope of 2:1. */
    private static final int TOP_COLUMN = 9;
    /** Column of the falling slope of 2:1. */
    private static final int FALL_COLUMN = 10;
    /** Row of the high cells of the slope of 2:1 and of the ceiling. */
    private static final int HIGH_ROW = 2;
    /** Height of the slope of 1:2 at the edge of its halves. */
    private static final double MIDDLE = 0.5;
    /** Most steps of a phase, a guard against a box stuck. */
    private static final int MAX_STEPS = 10_000;

    /**
     * Private constructor.
     */
    private TileSidesExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Builds the level, moves the box through it, then closes the map and releases the scene's handle.
     *
     * @param resources The resources, holding {@link #TILES_IMAGE}.
     * @param textures The textures of the render backend.
     * @param stepSeconds The step of the game, in seconds, positive.
     * @return What the box did.
     */
    public static Result run(Resources resources, TextureStore textures, double stepSeconds)
    {
        final SheetGroup scene = new SheetGroup(new ImageCache(resources, textures));
        scene.add(TILES, TILES_IMAGE, new SheetGrid(TILE_SIZE, TILE_SIZE));
        final TileMap map = new TileMap(scene, TILES, WIDTH, HEIGHT);
        build(map);
        final SideWalker box = new SideWalker(map, HURT_COLUMN, START_X, START_BOTTOM);
        int guard = 0;
        while (!box.isGrounded() && guard++ < MAX_STEPS)
        {
            box.step(stepSeconds);
        }
        final double landed = box.getBottom();
        box.resetTop();
        box.jump(JUMP_SPEED);
        box.step(stepSeconds);
        guard = 0;
        while (!box.isGrounded() && guard++ < MAX_STEPS)
        {
            box.step(stepSeconds);
        }
        final double jumpTop = box.getTop() - landed;
        box.startCounting();
        box.walk(-WALK_SPEED);
        while (box.getX() > TURN_X && guard++ < MAX_STEPS)
        {
            box.step(stepSeconds);
        }
        box.walk(WALK_SPEED);
        while (box.getSpeed() > 0.0 && guard++ < MAX_STEPS)
        {
            box.step(stepSeconds);
        }
        final Result result = new Result(landed,
                                         jumpTop,
                                         box.getAirborne(),
                                         box.getStops(),
                                         box.getTop(),
                                         box.getX(),
                                         box.getLines());
        map.close();
        scene.release();
        return result;
    }

    /**
     * Sets the tiles of the tileset and fills the map.
     *
     * @param map The map.
     */
    private static void build(TileMap map)
    {
        final Tileset tileset = map.getTileset();
        tileset.setCollision(ROCK, TileCollision.SOLID);
        tileset.setSlope(RISE, 0.0, 1.0);
        tileset.setSlope(LOW, 0.0, MIDDLE);
        tileset.setSlope(HIGH, MIDDLE, 1.0);
        tileset.setSlope(STEEP, 0.0, 2.0);
        tileset.setSlope(STEEP_TOP, -1.0, 1.0);
        tileset.setSides(WALL, TileSides.LEFT);
        tileset.setSides(CEILING, TileSides.BOTTOM);
        for (int tx = 0; tx < WIDTH; tx++)
        {
            map.set(tx, 0, ROCK);
        }
        map.set(RISE_COLUMN, 1, RISE);
        map.set(BLOCK_COLUMN, 1, ROCK);
        map.set(HIGH_COLUMN, 1, HIGH, TileOrientation.FLIP_HORIZONTAL);
        map.set(LOW_COLUMN, 1, LOW, TileOrientation.FLIP_HORIZONTAL);
        map.set(STEEP_COLUMN, 1, STEEP);
        map.set(STEEP_COLUMN, HIGH_ROW, STEEP_TOP);
        map.set(TOP_COLUMN, 1, ROCK);
        map.set(TOP_COLUMN, HIGH_ROW, ROCK);
        map.set(FALL_COLUMN, 1, STEEP, TileOrientation.FLIP_HORIZONTAL);
        map.set(FALL_COLUMN, HIGH_ROW, STEEP_TOP, TileOrientation.FLIP_HORIZONTAL);
        map.set((int) WALL_LEFT, 1, WALL);
        map.set((int) START_X, HIGH_ROW, CEILING);
    }

    /**
     * What the box did.
     *
     * @param landed The bottom of the box once fallen through the ceiling, in meters: the floor, 1 m.
     * @param jumpTop How high its jump rose, in meters: its head stopped under the ceiling, 0.5 m.
     * @param airborne The steps of its walks after which it was not grounded: {@code 0}.
     * @param stops The steps of its walks that changed its walking speed: {@code 1}, the wall at the end.
     * @param top The highest its feet reached on its walks, in meters: the top of the slope of 2:1, 3 m.
     * @param endX Its center at the end, in meters: against the left side of the wall.
     * @param lines The ground printed at each change, one line.
     * @since 11.0.0
     */
    public record Result(double landed,
                         double jumpTop,
                         int airborne,
                         int stops,
                         double top,
                         double endX,
                         List<String> lines)
    {
        /**
         * Creates a result, the lines copied.
         *
         * @param landed The bottom of the box once fallen through the ceiling, in meters.
         * @param jumpTop How high its jump rose, in meters.
         * @param airborne The steps of its walks after which it was not grounded.
         * @param stops The steps of its walks that changed its walking speed.
         * @param top The highest its feet reached on its walks, in meters.
         * @param endX Its center at the end, in meters.
         * @param lines The ground printed at each change.
         */
        public Result
        {
            lines = List.copyOf(lines);
        }
    }
}
