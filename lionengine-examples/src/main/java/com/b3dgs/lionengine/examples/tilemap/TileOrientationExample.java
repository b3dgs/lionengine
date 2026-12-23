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
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMapChunks;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * Draws the frame of a room from two tiles, a corner and an edge, each placed in the orientation its side needs: the
 * tileset is drawn once and turned (REQ-MAP-012, ADR-0229, ADR-0231).
 *
 * <p>
 * The map is 6 by 4 tiles of 16 by 16 pixels. The tileset holds the top-left corner of the frame ({@link #CORNER}) and
 * its top edge ({@link #EDGE}). The four corners are the same tile: upright at the top left, mirrored left to right at
 * the top right ({@link TileOrientation#FLIP_HORIZONTAL}), mirrored top to bottom at the bottom left
 * ({@link TileOrientation#FLIP_VERTICAL}), turned by 180 degrees at the bottom right
 * ({@link TileOrientation#ROTATE_180}). The edges are the other tile: upright on the top row, mirrored top to bottom on
 * the bottom row, turned by 90 degrees counter-clockwise on the left column ({@link TileOrientation#ROTATE_90}) and by
 * 90 degrees clockwise on the right one ({@link TileOrientation#ROTATE_270}).
 * {@link TileMap#set(int, int, int, int)} places a tile with its orientation, {@link TileMap#get(int, int)} still
 * returns the tile and {@link TileMap#getOrientation(int, int)} the orientation; the collision of a cell ignores it.
 * </p>
 *
 * <p>
 * The frame is drawn twice: tile by tile, where each oriented cell is one entry turned about the center of its tile,
 * and by cached chunks, which bake the cells turned into one texture (and their normals turned, with a normal map).
 * A level drawn in Tiled keeps its flipped and rotated tiles: the Tiled loader reads the flip flags into the
 * orientations. The diagonal flip, part of the quarter turns, needs square tiles.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileOrientationExample
{
    /** Key of the tileset image, in the game data: 32 by 16 pixels. */
    public static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/frame.png");
    /** Id of the tileset sheet. */
    public static final ResourceKey TILES = new ResourceKey("tiles/frame");
    /** Tile of the top-left corner of the frame: the first cell of the tileset. */
    public static final int CORNER = 0;
    /** Tile of the top edge of the frame: the second cell of the tileset. */
    public static final int EDGE = 1;
    /** Width of the map in tiles. */
    public static final int WIDTH = 6;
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

    /**
     * Private constructor.
     */
    private TileOrientationExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Builds the frame of the room.
     *
     * @param map The empty map.
     */
    private static void frame(TileMap map)
    {
        final int right = WIDTH - 1;
        final int top = HEIGHT - 1;
        map.set(0, top, CORNER, TileOrientation.NONE);
        map.set(right, top, CORNER, TileOrientation.FLIP_HORIZONTAL);
        map.set(0, 0, CORNER, TileOrientation.FLIP_VERTICAL);
        map.set(right, 0, CORNER, TileOrientation.ROTATE_180);
        for (int tx = 1; tx < right; tx++)
        {
            map.set(tx, top, EDGE);
            map.set(tx, 0, EDGE, TileOrientation.FLIP_VERTICAL);
        }
        for (int ty = 1; ty < top; ty++)
        {
            map.set(0, ty, EDGE, TileOrientation.ROTATE_90);
            map.set(right, ty, EDGE, TileOrientation.ROTATE_270);
        }
    }

    /**
     * Builds the frame, renders it tile by tile then by chunks, then closes the map and releases the scene's handle.
     *
     * @param resources The resources holding {@link #TILES_IMAGE}.
     * @param textures The texture store of the render backend.
     * @return What the frames hold.
     */
    public static Result run(Resources resources, TextureStore textures)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        final SheetGroup scene = new SheetGroup(cache);
        scene.add(TILES, TILES_IMAGE, new SheetGrid(TILE_SIZE, TILE_SIZE));
        final TileMap map = new TileMap(scene, TILES, WIDTH, HEIGHT);
        frame(map);

        final CommandBuffer commands = new CommandBuffer(VIEW_WIDTH, VIEW_HEIGHT, CAPACITY);
        commands.clear();
        map.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        final int tiles = commands.size();
        // The entries come from the top row down, each row from the left: the top-right corner is the sixth, the left
        // edge of the next row the seventh and its right edge the eighth.
        final float topRightScaleX = DrawnEntries.drawn(commands, WIDTH - 1).getScaleX();
        final float leftEdgeRotation = DrawnEntries.drawn(commands, WIDTH).getRotation();
        final float rightEdgeRotation = DrawnEntries.drawn(commands, WIDTH + 1).getRotation();

        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK_TILES, 1);
        commands.clear();
        chunks.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        final Result result = new Result(tiles,
                                         commands.size(),
                                         map.get(WIDTH - 1, 0),
                                         map.getOrientation(WIDTH - 1, 0),
                                         topRightScaleX,
                                         leftEdgeRotation,
                                         rightEdgeRotation);
        map.close();
        scene.release();
        return result;
    }

    /**
     * Result of the example.
     *
     * @param tiles The number of entries drawn tile by tile: one per cell of the frame.
     * @param chunks The number of entries drawn by chunks: one for the whole map.
     * @param bottomRightTile The tile of the bottom-right corner, read by {@link TileMap#get(int, int)}.
     * @param bottomRightOrientation The orientation of the bottom-right corner.
     * @param topRightScaleX The horizontal scale of the entry of the top-right corner: {@code -1}, mirrored.
     * @param leftEdgeRotation The rotation of the entry of the left edge below the top-left corner, in degrees
     *            counter-clockwise on screen.
     * @param rightEdgeRotation The rotation of the entry of the right edge below the top-right corner, in degrees
     *            counter-clockwise on screen.
     * @since 11.0.0
     */
    public record Result(int tiles,
                         int chunks,
                         int bottomRightTile,
                         int bottomRightOrientation,
                         float topRightScaleX,
                         float leftEdgeRotation,
                         float rightEdgeRotation)
    {
        // Value type of the example.
    }
}
