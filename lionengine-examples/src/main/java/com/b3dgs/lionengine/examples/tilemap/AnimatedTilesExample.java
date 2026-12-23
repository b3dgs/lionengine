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

import com.b3dgs.lionengine.examples.DrawnEntries;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMapChunks;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * Animates a waterfall falling down a cliff: one tile of the tileset is given an animation, and every cell holding it
 * shows the same frame, advanced by the steps of the game (REQ-MAP-013, REQ-ANIM-003, ADR-0229, ADR-0236).
 *
 * <p>
 * The map is 5 by 4 tiles of 16 by 16 pixels: rock everywhere ({@link #ROCK}) but the middle column, the waterfall
 * ({@link #WATER}). The tileset holds the rock and three drawings of falling water; the first water tile is the one
 * placed, and its animation ({@link Tileset#setAnimation(int, Animation)}) shows the three drawings in turn, each for
 * {@link #FRAME_SECONDS} seconds, looping. {@link TileMap#update(double)}, called once per step of the loop in the
 * update phase with the step in seconds, advances the animation; rendering only draws the frame reached, and a paused
 * game, whose step is zero, keeps it. {@link TileMap#get(int, int)}, the collision and the listener still see the
 * placed tile. A Tiled tileset gives the same animation by the {@code animation} array of the tile, read by the
 * loader.
 * </p>
 *
 * <p>
 * The map is drawn twice: tile by tile, each water cell drawn as the current frame, and by cached chunks, which bake
 * the rock once, leave the water cells out of the texture and draw them over it each frame: a frame change bakes
 * nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class AnimatedTilesExample
{
    /** Key of the tileset image, in the game data: 64 by 16 pixels. */
    public static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/waterfall.png");
    /** Id of the tileset sheet. */
    public static final ResourceKey TILES = new ResourceKey("tiles/waterfall");
    /** Tile of the rock: the first cell of the tileset. */
    public static final int ROCK = 0;
    /** Tile of the waterfall, placed in the map, and the first frame of its animation: the second cell. */
    public static final int WATER = 1;
    /** Last frame of the animation of the waterfall: the fourth cell of the tileset. */
    public static final int WATER_LAST = 3;
    /** Duration of a frame of the waterfall, in seconds. */
    public static final double FRAME_SECONDS = 0.2;
    /** Steps of the loop per second. */
    public static final int STEPS_PER_SECOND = 60;
    /** Steps run by the example: half a second. */
    public static final int STEPS = 30;
    /** Width of the map in tiles. */
    public static final int WIDTH = 5;
    /** Height of the map in tiles. */
    public static final int HEIGHT = 4;
    /** Size of a tile in pixels. */
    public static final int TILE_SIZE = 16;

    /** Width of the view in pixels: the whole map. */
    private static final int VIEW_WIDTH = WIDTH * TILE_SIZE;
    /** Height of the view in pixels: the whole map. */
    private static final int VIEW_HEIGHT = HEIGHT * TILE_SIZE;
    /** Initial capacity of the command buffer. */
    private static final int CAPACITY = 32;
    /** Side of a chunk in tiles: the whole map in one chunk. */
    private static final int CHUNK_TILES = 8;
    /** Column of the waterfall. */
    private static final int FALL = WIDTH / 2;

    /**
     * Private constructor.
     */
    private AnimatedTilesExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Builds the cliff and its waterfall.
     *
     * @param map The empty map.
     */
    private static void cliff(TileMap map)
    {
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                map.set(tx, ty, tx == FALL ? WATER : ROCK);
            }
        }
    }

    /**
     * Returns the tile of the sheet whose cell is the source of an entry.
     *
     * @param sheet The sheet of the tileset.
     * @param command The entry.
     * @return The tile, {@link TileMap#EMPTY} if no cell matches.
     */
    private static int drawnTile(SpriteSheet sheet, RenderCommand command)
    {
        int drawn = TileMap.EMPTY;
        for (int tile = 0; tile < sheet.getCellCount() && drawn == TileMap.EMPTY; tile++)
        {
            final boolean column = sheet.getCellX(tile) == command.getSourceX();
            if (column && sheet.getCellY(tile) == command.getSourceY())
            {
                drawn = tile;
            }
        }
        return drawn;
    }

    /**
     * Builds the cliff, animates its waterfall, runs half a second of steps at 60 steps per second, renders the map
     * tile by tile then by chunks, then closes the map and releases the scene's handle.
     *
     * @param cache The image cache of the game, over resources holding {@link #TILES_IMAGE}.
     * @param textures The texture store of the render backend of the cache.
     * @return What the frames hold.
     */
    public static Result run(ImageCache cache, TextureStore textures)
    {
        final SheetGroup scene = new SheetGroup(cache);
        scene.add(TILES, TILES_IMAGE, new SheetGrid(TILE_SIZE, TILE_SIZE));
        final TileMap map = new TileMap(scene, TILES, WIDTH, HEIGHT);
        cliff(map);
        final Tileset tileset = map.getTileset();
        tileset.setAnimation(WATER, new Animation(new int[]
        {
            WATER, WATER + 1, WATER_LAST
        }, FRAME_SECONDS, AnimationLoop.LOOP));

        final CommandBuffer commands = new CommandBuffer(VIEW_WIDTH, VIEW_HEIGHT, CAPACITY);
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK_TILES, 1);
        chunks.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        // The entry of the chunk comes first; its texture is baked at this first frame.
        final int baked = DrawnEntries.added(commands, 0).getTexture();
        final double step = 1.0 / STEPS_PER_SECOND;
        for (int i = 0; i < STEPS; i++)
        {
            // The update phase of one step of the loop.
            map.update(step);
        }

        commands.clear();
        map.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        // The entries come from the top row down, each row from the left: the top cell of the waterfall is the third.
        final int shown = drawnTile(tileset.getSheet(), DrawnEntries.added(commands, FALL));
        final int tiles = commands.size();
        commands.clear();
        chunks.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        final Result result = new Result(tiles,
                                         commands.size(),
                                         DrawnEntries.added(commands, 0).getTexture() == baked,
                                         map.get(FALL, HEIGHT - 1),
                                         shown);
        map.close();
        scene.release();
        return result;
    }

    /**
     * Result of the example.
     *
     * @param tiles The number of entries drawn tile by tile: one per cell.
     * @param chunks The number of entries drawn by chunks: one for the whole map, then one per water cell over it.
     * @param sameChunkTexture Whether the chunk is drawn with the texture baked at the first frame: {@code true}, a
     *            frame change bakes nothing.
     * @param placedTile The tile of the top cell of the waterfall, read by {@link TileMap#get(int, int)}: the placed
     *            one, {@link #WATER}.
     * @param shownTile The tile drawn by the top cell of the waterfall after half a second: the third frame,
     *            {@link #WATER_LAST}.
     * @since 11.0.0
     */
    public record Result(int tiles, int chunks, boolean sameChunkTexture, int placedTile, int shownTile)
    {
        // Value type of the example.
    }
}
