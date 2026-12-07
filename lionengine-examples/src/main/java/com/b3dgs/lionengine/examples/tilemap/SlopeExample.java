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
import com.b3dgs.lionengine.tilemap.TileOrientation;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * A character walking over a hill of slope tiles: up a slope of 45 degrees onto a plateau, down a slope of 22.5
 * degrees, then back, never stopped and grounded at every step (REQ-STD-018, REQ-MAP-014, ADR-0229, ADR-0240,
 * ADR-0263).
 *
 * <p>
 * The map is 12 by 4 tiles of 16 by 16 pixels, one meter each, over a tileset of four tiles: rock ({@link #ROCK},
 * solid), a slope of 45 degrees ({@link #RISE}, its surface from the bottom of its cell at the left to the top at the
 * right) and the two halves of a slope of 22.5 degrees ({@link #LOW} and {@link #HIGH}), set by
 * {@link Tileset#setSlope(int, double, double)}. The bottom row is rock, its top at 1 m; on it, the hill rises over the
 * cell {@code (3, 1)}, its plateau of rock covers {@code (4, 1)} and {@code (5, 1)}, its top at 2 m, and it falls over
 * {@code (6, 1)} and {@code (7, 1)}, the two halves placed with the horizontal flip. The standard
 * {@code CollisionSystem} takes the map as its solid shapes and {@code map::querySlopes} as its slopes
 * ({@code setSlopeQuery}).
 * </p>
 *
 * <p>
 * The hiker, a box of {@value #SIZE} m standing on the floor at {@code x = 1}, under a gravity of {@value #GRAVITY}
 * m/s², walks right at {@value #WALK_SPEED} m/s to {@code x = 10}, then back to {@code x = 1}. The collision meets the
 * slopes by the middle of the bottom of its box: it climbs the slope of 45 degrees, steps onto the plateau (a solid
 * shape at most half its width above its feet), snaps down the slope of 22.5 degrees without leaving the ground, and
 * the same way back. The example counts the steps it was not grounded and the steps it was stopped: none at 30, 60 or
 * 120 steps per second. Headless; nothing is rendered.
 * </p>
 *
 * @since 11.0.0
 */
public final class SlopeExample
{
    /** Key of the tileset image, in the game data: 64 by 16 pixels. */
    public static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/slopes.png");
    /** Id of the tileset sheet. */
    public static final ResourceKey TILES = new ResourceKey("tiles/slopes");
    /** The rock tile, solid. */
    public static final int ROCK = 0;
    /** The slope of 45 degrees: its surface from the bottom of the cell at the left to the top at the right. */
    public static final int RISE = 1;
    /** The low half of the slope of 22.5 degrees: its surface from the bottom of the cell to the middle. */
    public static final int LOW = 2;
    /** The high half of the slope of 22.5 degrees: its surface from the middle of the cell to the top. */
    public static final int HIGH = 3;
    /** Width of the map in tiles. */
    public static final int WIDTH = 12;
    /** Height of the map in tiles. */
    public static final int HEIGHT = 4;
    /** Gravity, in meters per second squared. */
    public static final double GRAVITY = -20.0;
    /** Walking speed, in meters per second. */
    public static final double WALK_SPEED = 3.0;
    /** Side of the box of the hiker, in meters. */
    public static final double SIZE = 0.5;
    /** Where the hiker starts and ends, in meters. */
    public static final double START_X = 1.0;
    /** Where the hiker turns back, in meters. */
    public static final double TURN_X = 10.0;
    /** Top of the floor, in meters. */
    public static final double FLOOR = 1.0;

    /** Side of a tile, in pixels. */
    private static final int TILE_SIZE = 16;
    /** Column of the slope of 45 degrees. */
    private static final int RISE_COLUMN = 3;
    /** First column of the plateau. */
    private static final int PLATEAU_FIRST = 4;
    /** Last column of the plateau. */
    private static final int PLATEAU_LAST = 5;
    /** Column of the high half falling, flipped. */
    private static final int FALL_HIGH = 6;
    /** Column of the low half falling, flipped. */
    private static final int FALL_LOW = 7;
    /** Height of the slope of 22.5 degrees at the edge of its halves. */
    private static final double MIDDLE = 0.5;

    /**
     * Private constructor.
     */
    private SlopeExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Builds the hill, walks the hiker over it and back, then closes the map and releases the scene's handle.
     *
     * @param resources The resources, holding {@link #TILES_IMAGE}.
     * @param textures The textures of the render backend.
     * @param stepSeconds The step of the game, in seconds, positive.
     * @return What the hiker did.
     */
    public static Result run(Resources resources, TextureStore textures, double stepSeconds)
    {
        final SheetGroup scene = new SheetGroup(new ImageCache(resources, textures));
        scene.add(TILES, TILES_IMAGE, new SheetGrid(TILE_SIZE, TILE_SIZE));
        final TileMap map = new TileMap(scene, TILES, WIDTH, HEIGHT);
        final Tileset tileset = map.getTileset();
        tileset.setCollision(ROCK, TileCollision.SOLID);
        tileset.setSlope(RISE, 0.0, 1.0);
        tileset.setSlope(LOW, 0.0, MIDDLE);
        tileset.setSlope(HIGH, MIDDLE, 1.0);
        for (int tx = 0; tx < WIDTH; tx++)
        {
            map.set(tx, 0, ROCK);
        }
        map.set(RISE_COLUMN, 1, RISE);
        for (int tx = PLATEAU_FIRST; tx <= PLATEAU_LAST; tx++)
        {
            map.set(tx, 1, ROCK);
        }
        map.set(FALL_HIGH, 1, HIGH, TileOrientation.FLIP_HORIZONTAL);
        map.set(FALL_LOW, 1, LOW, TileOrientation.FLIP_HORIZONTAL);

        final Hiker hiker = new Hiker(map, START_X, FLOOR);
        hiker.walk(WALK_SPEED);
        while (hiker.getX() < TURN_X)
        {
            hiker.step(stepSeconds);
        }
        hiker.walk(-WALK_SPEED);
        while (hiker.getX() > START_X)
        {
            hiker.step(stepSeconds);
        }
        final Result result = new Result(hiker.getSteps(),
                                         hiker.getAirborne(),
                                         hiker.getStops(),
                                         hiker.getTop(),
                                         hiker.getX());
        map.close();
        scene.release();
        return result;
    }

    /**
     * What the hiker did.
     *
     * @param steps The steps walked.
     * @param airborne The steps after which it was not grounded: {@code 0}.
     * @param stops The steps that changed its walking speed (a wall would stop it): {@code 0}.
     * @param top The highest its feet reached, in meters: the plateau, 2 m.
     * @param endX Its center at the end, in meters, at or left of {@link #START_X}.
     * @since 11.0.0
     */
    public record Result(int steps, int airborne, int stops, double top, double endX)
    {
        // Value type of the example.
    }
}
