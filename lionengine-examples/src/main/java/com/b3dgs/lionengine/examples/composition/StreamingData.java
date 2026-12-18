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
package com.b3dgs.lionengine.examples.composition;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.function.IntBinaryOperator;

import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngEncoder;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;

/**
 * The files of the two levels of {@link LevelStreamingExample}, written in memory: two levels of
 * {@value LevelStreamingExample#WIDTH} by {@value LevelStreamingExample#HEIGHT} cells, each over two tilesets of
 * {@value #TILES} tiles of {@value #CELL} pixels (a PNG image of 512 by 512 pixels each), with
 * {@value LevelStreamingExample#OBJECTS} runners; the first has an exit to the second.
 */
final class StreamingData
{
    /** The number of tiles of a tileset. */
    static final int TILES = 256;
    /** The side of a tile, in pixels. */
    static final int CELL = 32;
    /** The number of columns and rows of a tileset. */
    private static final int GRID = 16;
    /** The distance between two runners, in meters. */
    private static final double SPACING = 3.4;
    /** The first runner, in meters from the left of the level. */
    private static final double FIRST_RUNNER = 4.0;
    /** The number of speeds of the runners. */
    private static final int SPEEDS = 5;
    /** The rows of the ground, solid. */
    private static final int GROUND_ROWS = 2;
    /** The period of the scenery, in cells. */
    private static final int PERIOD = 4;
    /** The factors of the tiles of the scenery. */
    private static final int[] SCATTER = {7, 13};
    /** The multiplier of the generator of the pixels. */
    private static final int MULTIPLIER = 1_103_515_245;
    /** The increment of the generator of the pixels. */
    private static final int INCREMENT = 12_345;
    /** The opaque alpha. */
    private static final int OPAQUE = 0xFF000000;
    /** The shift that keeps the color of a generated pixel. */
    private static final int COLOR_SHIFT = 8;
    /** The separator of the cells of a row. */
    private static final String SPACE = " ";
    /** The end of the rows of a layer. */
    private static final String ROWS_END = "]},\n";
    /** The empty cell. */
    private static final String EMPTY = ".";
    /** The tilesets of the first layer of the levels. */
    private static final String[] GROUND = {"streaming/a.json", "streaming/c.json"};
    /** The tilesets of the second layer of the levels. */
    private static final String[] SCENERY = {"streaming/b.json", "streaming/d.json"};
    /** The exit of the first level, to the entry of the second. */
    private static final String EXIT = ", \"exits\": [{\"name\": \"door\", \"area\": [205.0, 2.0, 5.0, 10.0],"
                                       + " \"level\": \"streaming/second.json\", \"entry\": \"start\","
                                       + " \"transition\": \"SEAMLESS\"}]";

    /**
     * Creates the resources of the two levels, their tilesets and their images.
     *
     * @return The resources over the files, written in memory.
     * @throws UncheckedIOException If a file cannot be written to memory.
     */
    static Resources createResources()
    {
        final MemoryProvider memory = new MemoryProvider();
        try
        {
            write(memory);
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
        return new Resources(memory);
    }

    /**
     * Writes the files of the two levels, their tilesets and their images.
     *
     * @param memory The provider the files are written to.
     * @throws IOException If a file cannot be written.
     */
    static void write(MemoryProvider memory) throws IOException
    {
        put(memory, LevelStreamingExample.FIRST, level(0, EXIT));
        put(memory, LevelStreamingExample.SECOND, level(1, ""));
        for (int i = 0; i < GROUND.length; i++)
        {
            writeTileset(memory, GROUND[i]);
            writeTileset(memory, SCENERY[i]);
        }
    }

    /**
     * Writes a tileset file and its image.
     *
     * @param memory The provider.
     * @param tileset The key of the tileset file.
     * @throws IOException If a file cannot be written.
     */
    private static void writeTileset(MemoryProvider memory, String tileset) throws IOException
    {
        final String image = tileset.replace(".json", ".png");
        put(memory, new ResourceKey(tileset), tileset(image));
        try (OutputStream output = memory.openWrite(new ResourceKey(image)))
        {
            new PngEncoder().encode(image(tileset.hashCode()), output);
        }
    }

    /**
     * Returns the text of a level.
     *
     * @param which The index of the tilesets of the level.
     * @param places The exits of the object layer, after its objects.
     * @return The text.
     */
    private static String level(int which, String places)
    {
        final StringBuilder text = new StringBuilder(32 * 1024);
        text.append("{\"format\": \"lionengine.level\", \"version\": 1, \"width\": ")
            .append(LevelStreamingExample.WIDTH)
            .append(", \"height\": ")
            .append(LevelStreamingExample.HEIGHT)
            .append(", \"layers\": [\n");
        layer(text, "ground", GROUND[which], (x, y) -> y < GROUND_ROWS ? 0 : -1);
        layer(text, "scenery", SCENERY[which], (x, y) -> isScenery(x, y) ? scatter(x, y) : -1);
        text.append("{\"name\": \"things\", \"objects\": [");
        for (int i = 0; i < LevelStreamingExample.OBJECTS; i++)
        {
            text.append(i > 0 ? ",\n" : "\n")
                .append("{\"id\": \"")
                .append(LevelSceneObjects.RUNNER)
                .append("\", \"x\": ")
                .append(FIRST_RUNNER + i * SPACING)
                .append(", \"y\": 2.0, \"values\": {\"speed\": ")
                .append(1.0 + i % SPEEDS)
                .append("}}");
        }
        text.append("], \"entries\": [{\"name\": \"start\", \"point\": [2.0, 3.0]}]").append(places).append("}]}");
        return text.toString();
    }

    /**
     * Tells whether a cell of the scenery holds a tile.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} above the ground, every fourth cell of a diagonal.
     */
    private static boolean isScenery(int x, int y)
    {
        return (x + y) % PERIOD == 0 && y >= GROUND_ROWS;
    }

    /**
     * Returns the tile of a cell of the scenery.
     *
     * @param x The column.
     * @param y The row.
     * @return The index of the tile.
     */
    private static int scatter(int x, int y)
    {
        return (x * SCATTER[0] + y * SCATTER[1]) % TILES;
    }

    /**
     * Appends a tile layer.
     *
     * @param text The text of the level.
     * @param name The name of the layer.
     * @param tileset The key of its tileset file.
     * @param tile The tile of a cell by its column and its row from the bottom, {@code -1} for an empty cell.
     */
    private static void layer(StringBuilder text, String name, String tileset, IntBinaryOperator tile)
    {
        text.append("{\"name\": \"").append(name).append("\", \"tileset\": \"").append(tileset);
        text.append("\", \"rows\": [");
        for (int y = 0; y < LevelStreamingExample.HEIGHT; y++)
        {
            text.append(y > 0 ? ",\n\"" : "\n\"");
            for (int x = 0; x < LevelStreamingExample.WIDTH; x++)
            {
                final int index = tile.applyAsInt(x, y);
                text.append(x > 0 ? SPACE : "").append(index < 0 ? EMPTY : Integer.toString(index));
            }
            text.append('"');
        }
        text.append(ROWS_END);
    }

    /**
     * Returns the text of a tileset file.
     *
     * @param image The key of its image.
     * @return The text.
     */
    private static String tileset(String image)
    {
        return "{\"format\": \"lionengine.tileset\", \"version\": 1, \"image\": \"" + image + "\", \"cellWidth\": "
               + CELL + ", \"cellHeight\": " + CELL + ", \"columns\": " + GRID + ", \"rows\": " + GRID
               + ", \"tiles\": [{\"tile\": 0, \"collision\": \"solid\"}]}";
    }

    /**
     * Returns the image of a tileset: a pattern that compresses badly, as a drawn image does.
     *
     * @param seed The seed of the pattern.
     * @return The pixels.
     */
    private static PixelBuffer image(int seed)
    {
        final int side = CELL * GRID;
        final PixelBuffer pixels = new PixelBuffer(side, side);
        int value = seed;
        for (int y = 0; y < side; y++)
        {
            for (int x = 0; x < side; x++)
            {
                value = value * MULTIPLIER + INCREMENT;
                pixels.setPixel(x, y, OPAQUE | value >>> COLOR_SHIFT);
            }
        }
        return pixels;
    }

    /**
     * Writes a text file.
     *
     * @param memory The provider.
     * @param key The key of the file.
     * @param text The text.
     * @throws IOException If the file cannot be written.
     */
    private static void put(MemoryProvider memory, ResourceKey key, String text) throws IOException
    {
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    /**
     * Private constructor.
     */
    private StreamingData()
    {
        throw new UnsupportedOperationException();
    }
}
