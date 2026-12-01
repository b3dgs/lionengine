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

/**
 * One-way platforms of a tile map: an object jumps through a platform from below, lands on its top, then walks off
 * its end and falls back to the solid floor (REQ-MAP-009, REQ-STD-010, ADR-0083, ADR-0090, ADR-0130).
 *
 * <p>
 * The map is 12 by 6 tiles of 16 by 16 pixels, one meter each, over a tileset of two tiles: rock, {@code SOLID}, the
 * bottom row, and plank, {@code ONE_WAY}, the columns 3 to 8 of the row 3, whose top is at 4 m. A map built in code
 * sets the property with {@code Tileset.setCollision}; a map loaded from Tiled gets it from the tile property
 * {@code collision}, {@code "one-way"}. The standard {@code CollisionSystem} takes the map as its solid shapes and
 * {@code map::queryPlatforms} as its platforms ({@code setPlatformQuery}).
 * </p>
 *
 * <p>
 * The hero, a box of 0.5 m standing on the floor at {@code x = 5.5}, leaves the floor at {@value #JUMP_SPEED} m/s
 * under a gravity of {@value #GRAVITY} m/s²: it passes through the planks without being stopped, rises above them, and
 * lands on their top on its way down, grounded. After {@value #LAND_STEPS} steps it walks right at
 * {@value #WALK_SPEED} m/s: the plank does not stop it on the side either, so it walks off the end at 9 m and falls to
 * the floor. Headless, at 60 updates per second; nothing is rendered.
 * </p>
 *
 * @since 11.0.0
 */
public final class OneWayPlatformExample
{
    /** Key of the tileset image, in the game data: 32 by 16 pixels. */
    public static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/planks.png");
    /** Id of the tileset sheet. */
    public static final ResourceKey TILES = new ResourceKey("tiles/planks");
    /** The rock tile, solid. */
    public static final int ROCK = 0;
    /** The plank tile, a one-way platform. */
    public static final int PLANK = 1;
    /** Width of the map in tiles. */
    public static final int WIDTH = 12;
    /** Height of the map in tiles. */
    public static final int HEIGHT = 6;
    /** Row of the planks. */
    public static final int PLANK_ROW = 3;
    /** First column of the planks. */
    public static final int PLANK_FIRST = 3;
    /** Last column of the planks. */
    public static final int PLANK_LAST = 8;
    /** Step of the example, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** Gravity, in meters per second squared. */
    public static final double GRAVITY = -20.0;
    /** Vertical speed of the jump, in meters per second. */
    public static final double JUMP_SPEED = 12.0;
    /** Walking speed, in meters per second. */
    public static final double WALK_SPEED = 3.0;
    /** Side of the box of the hero, in meters. */
    public static final double SIZE = 0.5;
    /** Steps before the hero walks. */
    public static final int LAND_STEPS = 90;
    /** Steps of the walk. */
    public static final int WALK_STEPS = 120;

    /** Side of a tile, in pixels. */
    private static final int TILE_SIZE = 16;
    /** Horizontal start of the hero, in meters. */
    private static final double START_X = 5.5;

    /**
     * Private constructor.
     */
    private OneWayPlatformExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example.
     *
     * @param resources The resources, holding {@link #TILES_IMAGE}.
     * @param textures The textures of the render backend.
     * @return What the hero did.
     */
    public static Result run(Resources resources, TextureStore textures)
    {
        final SheetGroup scene = new SheetGroup(new ImageCache(resources, textures));
        scene.add(TILES, TILES_IMAGE, new SheetGrid(TILE_SIZE, TILE_SIZE));
        final TileMap map = new TileMap(scene, TILES, WIDTH, HEIGHT);
        map.getTileset().setCollision(ROCK, TileCollision.SOLID);
        map.getTileset().setCollision(PLANK, TileCollision.ONE_WAY);
        for (int tx = 0; tx < WIDTH; tx++)
        {
            map.set(tx, 0, ROCK);
        }
        for (int tx = PLANK_FIRST; tx <= PLANK_LAST; tx++)
        {
            map.set(tx, PLANK_ROW, PLANK);
        }

        final Planks planks = new Planks(map, START_X, 1.0 + SIZE / 2.0);
        double peak = planks.getY();
        for (int step = 0; step < LAND_STEPS; step++)
        {
            planks.step();
            peak = Math.max(peak, planks.getY());
        }
        final double landedY = planks.getY();
        final boolean landedGrounded = planks.isGrounded();

        planks.walk(WALK_SPEED);
        for (int step = 0; step < WALK_STEPS; step++)
        {
            planks.step();
        }
        final Result result = new Result(peak,
                                         landedY,
                                         landedGrounded,
                                         planks.getX(),
                                         planks.getY(),
                                         planks.isGrounded());
        map.close();
        scene.release();
        return result;
    }

    /**
     * What the hero did.
     *
     * @param peakY The highest center reached by the jump, in meters.
     * @param landedY The center after the landing, in meters.
     * @param landedGrounded {@code true} if grounded on the planks.
     * @param endX The center after the walk, in meters.
     * @param endY The center after the walk, in meters.
     * @param endGrounded {@code true} if grounded after the walk.
     */
    public record Result(double peakY,
                         double landedY,
                         boolean landedGrounded,
                         double endX,
                         double endY,
                         boolean endGrounded)
    {
        // Value type of the example.
    }
}
