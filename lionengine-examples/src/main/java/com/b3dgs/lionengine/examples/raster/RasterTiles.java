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
package com.b3dgs.lionengine.examples.raster;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.graphics.RasterPaletteLoader;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMapChunks;

/**
 * The tile layer of the raster effects example: a tile map drawn by chunks, whose colors are replaced line by line
 * (REQ-RASTER-004, REQ-DOC-001, ADR-0245, ADR-0249).
 *
 * <p>
 * The art has one flat sky color and the colors of the land. The palette image gives them
 * {@value #SKY_BANDS} rows for the sky, from the top of the world down, and {@value #WATER_BANDS} rows for the water,
 * from its surface down. Setting the layer up takes three steps, once: the palette is loaded, the index map of the
 * tileset image is baked for it by the image cache (one byte per pixel, shared by every map drawn from the image), and
 * a line palette is created for the height of the frame; {@link TileMap#setRaster(IndexMap, LinePalette)} then draws
 * the map with them, chunks included.
 * </p>
 *
 * <p>
 * Each frame {@link #resolve(int, int)} writes the line program again and resolves it: the bands of the sky are given
 * as world lines after {@link LineProgram#setCameraY(int)}, so the gradient stays on the level when the camera moves,
 * and everything from the water line down takes the rows of the water. Nothing is baked, drawn twice or allocated for
 * it: a frame whose lines did not change costs one comparison per line.
 * </p>
 *
 * @since 11.0.0
 */
public final class RasterTiles
{
    /** Width of the map in tiles. */
    public static final int COLUMNS = 40;
    /** Height of the map in tiles. */
    public static final int ROWS = 20;
    /** Side of a tile in pixels. */
    public static final int TILE = 16;
    /** Height of the map in pixels: its world lines go from {@code 0}, its top, down to this one, excluded. */
    public static final int HEIGHT = ROWS * TILE;
    /** Width of the map in pixels. */
    public static final int WIDTH = COLUMNS * TILE;
    /** World line of the top of the sea floor. */
    public static final int FLOOR_LINE = HEIGHT - 4 * TILE;
    /** Number of bands of the sky gradient: the rows {@code 1} to {@code 12} of the palette. */
    public static final int SKY_BANDS = 12;
    /** Height of a band of the sky, in lines. */
    public static final int SKY_BAND = 20;
    /** Number of bands of the water: the rows {@code 13} to {@code 16} of the palette. */
    public static final int WATER_BANDS = 4;
    /** Height of a band of the water, in lines. */
    public static final int WATER_BAND = 12;
    /** Layer of the tiles. */
    public static final int LAYER = 0;

    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("raster/tiles");
    /** Tile of the sky. */
    private static final int SKY = 0;
    /** Tile of the rock. */
    private static final int ROCK = 1;
    /** Tile of the grass over rock. */
    private static final int GRASS = 2;
    /** Tile of the sand. */
    private static final int SAND = 3;
    /** Row of the sand, the top of the sea floor, from the bottom of the map. */
    private static final int SAND_ROW = 3;
    /** Rows of rock of the islands above the sea floor, column by column, the top one covered with grass. */
    private static final int[] ISLANDS =
    {
        0, 0, 2, 4, 5, 3, 0, 0, 0, 0, 0, 1, 2, 1, 0, 0, 0, 3, 5, 6,
        6, 4, 2, 0, 0, 0, 0, 0, 0, 2, 3, 0, 0, 0, 0, 4, 5, 5, 3, 0
    };
    /** Side of a chunk, in tiles: 128 pixels. */
    private static final int CHUNK_TILES = 8;
    /** Largest number of chunks kept: the frame shows at most four columns and three rows of them. */
    private static final int MAX_CHUNKS = 16;
    /** First row of the water in the palette. */
    private static final int WATER_FIRST = SKY_BANDS + 1;

    /** The sheets of the layer. */
    private final SheetGroup sheets;
    /** The map. */
    private final TileMap map;
    /** The chunks of the map. */
    private final TileMapChunks chunks;
    /** The index map of the tileset image. */
    private final IndexMap indexMap;
    /** The colors of the tiles on each line of the frame. */
    private final LinePalette palette;
    /** The row of the palette each line of the frame takes. */
    private final LineProgram program;

    /**
     * Creates the layer: the map with its sea floor and its islands, its chunks and its raster.
     *
     * @param resources The resources holding the files of {@link RasterArt}.
     * @param cache The image cache of the scene.
     * @param textures The texture store of the render backend.
     */
    public RasterTiles(Resources resources, ImageCache cache, TextureStore textures)
    {
        super();

        sheets = new SheetGroup(cache);
        sheets.add(TILES, RasterArt.TILES_IMAGE, new SheetGrid(TILE, TILE));
        map = new TileMap(sheets, TILES, COLUMNS, ROWS);
        for (int tx = 0; tx < COLUMNS; tx++)
        {
            fill(tx);
        }
        map.setLayer(LAYER);
        chunks = TileMapChunks.create(map, textures, CHUNK_TILES, MAX_CHUNKS);

        // Once: the palette, the index map of the tileset image for its source colors, the colors of each line.
        final RasterPalette colors = RasterPaletteLoader.load(resources, RasterArt.TILES_PALETTE);
        indexMap = cache.bakeIndexMap(map.getTileset().getSheet().getImage(), colors);
        palette = new LinePalette(textures, colors, RasterEffectsExample.HEIGHT);
        program = new LineProgram(RasterEffectsExample.HEIGHT);
        map.setRaster(indexMap, palette);
    }

    /**
     * Writes the colors of the lines of a frame: the sky by bands anchored to the world, the water from its surface.
     * Call it once per frame, before the present.
     *
     * @param cameraLine The world line shown by the top line of the frame.
     * @param waterLine The world line of the surface of the water.
     * @return {@code true} if the colors of at least one line changed since the last frame.
     */
    public boolean resolve(int cameraLine, int waterLine)
    {
        program.clear();
        program.setCameraY(cameraLine);
        // The sky: one row per band from the top of the world, the last one kept down to the water.
        program.bands(0, SKY_BAND, 1, SKY_BANDS);
        program.split(SKY_BANDS * SKY_BAND, SKY_BANDS);
        // The water: its deepest row from the surface down, then its bands over it from the surface.
        program.split(waterLine, WATER_FIRST + WATER_BANDS - 1);
        program.bands(waterLine, WATER_BAND, WATER_FIRST, WATER_BANDS);
        return palette.resolve(program);
    }

    /**
     * Adds the render commands of the part of the map a camera shows: one per chunk.
     *
     * @param commands The command buffer of the frame.
     * @param cameraX The world column shown by the left column of the viewport.
     * @param cameraLine The world line shown by the top line of the frame.
     * @param width The width of the viewport in pixels: the frame and its guard band (ADR-0452).
     */
    public void render(CommandBuffer commands, int cameraX, int cameraLine, int width)
    {
        chunks.render(commands,
                      cameraX,
                      HEIGHT - cameraLine - RasterEffectsExample.HEIGHT,
                      width,
                      RasterEffectsExample.HEIGHT);
    }

    /**
     * Returns the row of the palette a line of the frame takes, as the last {@link #resolve(int, int)} wrote it.
     *
     * @param line The frame line.
     * @return The row, {@code 1} to {@value #SKY_BANDS} for the sky, above for the water.
     */
    public int getRow(int line)
    {
        return program.getRow(line);
    }

    /**
     * Returns the line palette of the tiles.
     *
     * @return The colors of the tiles on each line of the frame.
     */
    public LinePalette getPalette()
    {
        return palette;
    }

    /**
     * Returns the map.
     *
     * @return The map.
     */
    public TileMap getMap()
    {
        return map;
    }

    /**
     * Closes the layer: the map with its chunks, then the line palette, the index map and the sheets, in the reverse
     * order of their creation.
     */
    public void close()
    {
        map.close();
        palette.close();
        indexMap.release();
        sheets.release();
    }

    /**
     * Fills a column of the map: rock under the sand of the sea floor, an island of rock covered with grass where the
     * column has one, the sky above.
     *
     * @param tx The column.
     */
    private void fill(int tx)
    {
        final int island = SAND_ROW + ISLANDS[tx];
        for (int ty = 0; ty < ROWS; ty++)
        {
            final int tile;
            if (ty > island)
            {
                tile = SKY;
            }
            else if (ty == island)
            {
                tile = ISLANDS[tx] > 0 ? GRASS : SAND;
            }
            else
            {
                tile = ROCK;
            }
            map.set(tx, ty, tile);
        }
    }
}
