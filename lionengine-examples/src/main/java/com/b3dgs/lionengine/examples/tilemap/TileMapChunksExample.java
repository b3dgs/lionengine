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
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMapChunks;

/**
 * Renders a scrolling tile map with cached chunks: one render command per chunk of the view instead of one per tile
 * (REQ-MAP-005, REQ-DOC-001, ADR-0158).
 *
 * <p>
 * The map is the one of {@link TileMapRenderExample}: 100 by 20 tiles of 16 by 16 pixels, a ground row and platforms,
 * seen through a view of 160 by 96 pixels. The scene creates a {@link TileMapChunks} once, with the texture store of
 * the render backend, chunks of {@link #CHUNK_TILES} tiles on each side and at most {@link #MAX_CHUNKS} chunks kept:
 * a view shows two chunk columns, three when it straddles a boundary, and one chunk row, so the limit leaves room to
 * scroll. Each frame it calls {@link TileMapChunks#render(CommandBuffer, int, int, int, int)} in place of
 * {@link TileMap#render(CommandBuffer, int, int, int, int)}, with the same rectangle: the picture is the same, drawn
 * by two commands where the map adds sixteen. Changing a tile needs nothing more: its chunk is baked again at the next
 * frame. Closing the map closes its chunks and releases their textures.
 * </p>
 *
 * <p>
 * Chunks cost memory, 8 bytes per pixel of each baked chunk (here 128 by 128 pixels, 128 KiB a chunk), and a bake at
 * the first frame that shows a chunk: use them when a view shows many tiles, and keep the plain rendering otherwise.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileMapChunksExample
{
    /** Side of a chunk, in tiles: 128 pixels. */
    public static final int CHUNK_TILES = 8;
    /** Largest number of chunks kept. */
    public static final int MAX_CHUNKS = 8;

    /** Size of a tile in pixels. */
    private static final int TILE_SIZE = 16;
    /** Row of the platforms. */
    private static final int PLATFORM_ROW = 2;
    /** Length of a platform in tiles. */
    private static final int PLATFORM_LENGTH = 4;
    /** Distance between two platforms, in tiles. */
    private static final int PLATFORM_PERIOD = 10;
    /** First column of the first platform. */
    private static final int PLATFORM_START = 3;
    /** Initial capacity of the command buffer. */
    private static final int CAPACITY = 8;

    /**
     * Private constructor.
     */
    private TileMapChunksExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the map and its chunks, renders one frame of the scrolled view, changes a tile and renders again, then
     * releases the scene's handle and closes the map, which closes the chunks.
     *
     * @param resources The resources holding {@link TileMapRenderExample#TILES_IMAGE}.
     * @param textures The texture store of the render backend.
     * @return The values of the frames.
     */
    public static Result run(Resources resources, TextureStore textures)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        final SheetGroup scene = new SheetGroup(cache);
        scene.add(TileMapRenderExample.TILES,
                  TileMapRenderExample.TILES_IMAGE,
                  new SheetGrid(TILE_SIZE, TILE_SIZE));
        final TileMap map = new TileMap(scene,
                                        TileMapRenderExample.TILES,
                                        TileMapRenderExample.WIDTH,
                                        TileMapRenderExample.HEIGHT);
        for (int tx = 0; tx < TileMapRenderExample.WIDTH; tx++)
        {
            map.set(tx, 0, TileMapRenderExample.GROUND);
            if (tx % PLATFORM_PERIOD >= PLATFORM_START && tx % PLATFORM_PERIOD < PLATFORM_START + PLATFORM_LENGTH)
            {
                map.set(tx, PLATFORM_ROW, TileMapRenderExample.PLATFORM);
            }
        }
        map.setLayer(TileMapRenderExample.LAYER);

        // Once, with the scene: the chunks of the map, baked as the view meets them.
        final TileMapChunks chunks = TileMapChunks.create(map, textures, CHUNK_TILES, MAX_CHUNKS);

        // Each frame: the same rectangle as TileMap.render.
        final CommandBuffer commands = new CommandBuffer(TileMapRenderExample.VIEW_WIDTH,
                                                         TileMapRenderExample.VIEW_HEIGHT,
                                                         CAPACITY);
        commands.clear();
        chunks.render(commands,
                      TileMapRenderExample.SCROLL_X,
                      0,
                      TileMapRenderExample.VIEW_WIDTH,
                      TileMapRenderExample.VIEW_HEIGHT);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        final int firstTexture = command.getTexture();

        // A tile changes in the update phase: the next frame bakes its chunk again.
        map.clear(PLATFORM_START, PLATFORM_ROW);
        commands.clear();
        chunks.render(commands,
                      TileMapRenderExample.SCROLL_X,
                      0,
                      TileMapRenderExample.VIEW_WIDTH,
                      TileMapRenderExample.VIEW_HEIGHT);

        commands.readEntry(0, command);
        final Result result = new Result(commands.size(),
                                         chunks.getBakedCount(),
                                         command.getX(),
                                         command.getY(),
                                         command.getSourceWidth(),
                                         command.getTexture() != firstTexture);
        scene.release();
        map.close();
        return result;
    }

    /**
     * Result of the example.
     *
     * @param commands The number of render commands of a frame: the chunks of the view.
     * @param baked The number of chunks baked.
     * @param firstX The horizontal position of the first chunk, relative to the view.
     * @param firstY The vertical position of the top edge of the first chunk, relative to the view, Y down.
     * @param chunkWidth The width of the first chunk, in pixels.
     * @param bakedAgain {@code true} if the chunk of the changed tile got a new texture.
     * @since 11.0.0
     */
    public record Result(int commands, int baked, float firstX, float firstY, int chunkWidth, boolean bakedAgain)
    {
        // Value type of the example.
    }
}
