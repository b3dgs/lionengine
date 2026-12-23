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

import java.util.function.Consumer;

import com.b3dgs.lionengine.examples.DrawnEntries;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Renders the visible part of a tile map that scrolls: one render command per visible tile, the bottom row of the map
 * at the bottom of the view (REQ-MAP-005, REQ-LOOP-006, ADR-0009, ADR-0029, ADR-0087).
 *
 * <p>
 * The map is 100 by 20 tiles of 16 by 16 pixels: a ground row at {@code y = 0} and a platform of four tiles on the
 * third row, every ten columns. The logical frame is 160 by 96 pixels, ten tiles by six. Each frame, the render code
 * clears the command buffer and calls {@link TileMap#render(CommandBuffer, int, int, int, int)} with the visible
 * rectangle of the map in map pixels: its left and bottom edges from the bottom-left corner of the map, Y up, and the
 * size of the view. Here the camera has scrolled {@link #SCROLL_X} pixels to the right, half a tile, and stands on the
 * ground ({@code y = 0}). The map draws only the non-empty tiles of the rectangle, plus one tile of margin on each side
 * (the default, {@link TileMap#setRenderMargin(int)}), on the layer {@link #LAYER} under the sprites; its cost does
 * not depend on the length of the map, and it never changes the map.
 * </p>
 *
 * <p>
 * The camera module gives the rectangle with its {@code CameraView}; a game rounds its position to whole pixels, so the
 * tiles join without seams.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileMapRenderExample
{
    /** Key of the tileset image, in the game data: 32 by 16 pixels. */
    public static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/ground.png");
    /** Id of the tileset sheet. */
    public static final ResourceKey TILES = new ResourceKey("tiles/ground");
    /** Tile of the ground: the first cell of the tileset. */
    public static final int GROUND = 0;
    /** Tile of the platform: the second cell of the tileset. */
    public static final int PLATFORM = 1;
    /** Width of the map in tiles. */
    public static final int WIDTH = 100;
    /** Height of the map in tiles. */
    public static final int HEIGHT = 20;
    /** Width of the logical frame in pixels. */
    public static final int VIEW_WIDTH = 160;
    /** Height of the logical frame in pixels. */
    public static final int VIEW_HEIGHT = 96;
    /** Horizontal scroll of the camera, in map pixels: half a tile. */
    public static final int SCROLL_X = 8;
    /** Layer of the map, under the sprites. */
    public static final int LAYER = -1;

    /** Size of a tile in pixels. */
    private static final int TILE_SIZE = 16;
    /** Row of the platforms, from {@code 0} at the bottom. */
    private static final int PLATFORM_ROW = 2;
    /** Length of a platform in tiles. */
    private static final int PLATFORM_LENGTH = 4;
    /** Distance between two platforms, in tiles. */
    private static final int PLATFORM_PERIOD = 10;
    /** First column of the first platform. */
    private static final int PLATFORM_START = 3;
    /** Initial capacity of the command buffer. */
    private static final int CAPACITY = 64;

    /**
     * Private constructor.
     */
    private TileMapRenderExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the map, renders one frame of the scrolled view, then releases the scene's handle and closes the map.
     *
     * @param resources The resources holding {@link #TILES_IMAGE}.
     * @param textures The texture store of the render backend.
     * @return The commands of the frame.
     */
    public static Result run(Resources resources, TextureStore textures)
    {
        return run(resources, textures, frame ->
        {
            // Nothing to present.
        });
    }

    /**
     * Creates the map, renders one frame of the scrolled view, gives it to the caller while the tileset image is still
     * loaded, then releases the scene's handle and closes the map.
     *
     * @param resources The resources holding {@link #TILES_IMAGE}.
     * @param textures The texture store of the render backend.
     * @param presenter Receives the commands of the frame, for example to present them on a backend.
     * @return The commands of the frame.
     */
    public static Result run(Resources resources, TextureStore textures, Consumer<CommandBuffer> presenter)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        final SheetGroup scene = new SheetGroup(cache);
        scene.add(TILES, TILES_IMAGE, new SheetGrid(TILE_SIZE, TILE_SIZE));
        // #region map-build
        final TileMap map = new TileMap(scene, TILES, WIDTH, HEIGHT);
        for (int tx = 0; tx < WIDTH; tx++)
        {
            map.set(tx, 0, GROUND);
            if (tx % PLATFORM_PERIOD >= PLATFORM_START && tx % PLATFORM_PERIOD < PLATFORM_START + PLATFORM_LENGTH)
            {
                map.set(tx, PLATFORM_ROW, PLATFORM);
            }
        }
        map.setLayer(LAYER);
        // #endregion map-build

        final CommandBuffer commands = new CommandBuffer(VIEW_WIDTH, VIEW_HEIGHT, CAPACITY);
        // #region map-render
        commands.clear();
        map.render(commands, SCROLL_X, 0, VIEW_WIDTH, VIEW_HEIGHT);
        // #endregion map-render
        presenter.accept(commands);

        final RenderCommand first = DrawnEntries.added(commands, 0);
        final Result result = new Result(commands.size(),
                                         first.getX(),
                                         first.getY(),
                                         first.getSourceX(),
                                         first.getLayer(),
                                         DrawnEntries.added(commands, commands.size() - 1).getY());
        scene.release();
        map.close();
        return result;
    }

    /**
     * Result of the example.
     *
     * @param commands The number of render commands of the frame: the visible tiles and the margin.
     * @param firstX The horizontal position of the first command, the left end of the platform row, relative to the
     *            view.
     * @param firstY The vertical position of the first command, relative to the view, Y down.
     * @param firstSourceX The left edge of the source rectangle of the first command, in the tileset image.
     * @param layer The layer of the commands.
     * @param groundY The vertical position of the ground row, the last commands, relative to the view, Y down.
     * @since 11.0.0
     */
    public record Result(int commands, float firstX, float firstY, int firstSourceX, int layer, float groundY)
    {
        // Value type of the example.
    }
}
