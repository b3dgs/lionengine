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
package com.b3dgs.lionengine.editor.swing.ground;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

import com.b3dgs.lionengine.editor.swing.ToolBench;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * A small world drawn by the test: grounds with a border, floors, slopes of a cell and of half a cell, a flower and a
 * bush that stand on them, and banks of clouds in a tileset of their own. Its maps hold what the tools learn.
 */
final class GroundWorld
{
    /** The level of the tests: two grounds, one with a flower, and room around them. */
    static final String LEVEL = "levels/play.json";
    /** The level of the clouds. */
    static final String SKY = "levels/sky.json";
    /** The tileset of the grounds. */
    static final ResourceKey GROUNDS = new ResourceKey("tiles/ground.json");
    /** The level of the ropes: a floor, a slope and nothing else. */
    static final String ROPES_LEVEL = "levels/rope-play.json";
    /** The tileset of the ropes, the tiles of the grounds in a file of its own. */
    static final ResourceKey ROPES = new ResourceKey("tiles/rope.json");
    /** The tileset of the clouds. */
    static final ResourceKey CLOUDS = new ResourceKey("tiles/cloud.json");
    /** The width of a map, cells. */
    static final int WIDTH = 64;
    /** The height of a map, cells. */
    static final int HEIGHT = 20;

    /** The top of a ground, between two others. */
    static final int TOP = 0;
    /** Its left end. */
    static final int TOP_LEFT = 1;
    /** Its right end. */
    static final int TOP_RIGHT = 2;
    /** The plain inside. */
    static final int INSIDE = 3;
    /** The left side. */
    static final int LEFT = 4;
    /** The right side. */
    static final int RIGHT = 5;
    /** The bottom. */
    static final int BOTTOM = 6;
    /** The left end of the bottom. */
    static final int BOTTOM_LEFT = 7;
    /** The right end of the bottom. */
    static final int BOTTOM_RIGHT = 8;
    /** A slope of a cell, up to the right. */
    static final int UP = 9;
    /** A slope of a cell, down to the right. */
    static final int DOWN = 10;
    /** The low half of a slope of half a cell, up to the right; the high half follows. */
    static final int GENTLE_UP = 11;
    /** The high half of a slope of half a cell, down to the right; the low half follows. */
    static final int GENTLE_DOWN = 13;
    /** The top of a ground with the foot of the flower. */
    static final int FLOWER_FOOT = 15;
    /** The flower over it. */
    static final int FLOWER = 16;
    /** The left part of the bush; the right one follows. */
    static final int BUSH = 17;
    /** A rope that hangs level. */
    static final int ROPE = 19;
    /** A rope that goes up to the right, a cell for a column. */
    static final int ROPE_UP = 20;
    /** The part of a stump that stands on a slope up to the right. */
    static final int STUMP = 21;
    /** The tile of the slope at its right, which holds the rest of it. */
    static final int STUMP_ROOT = 22;
    /** A spike, the same one on each slope. */
    static final int SPIKE = 23;
    /** A cell without a tile. */
    static final int NONE = -1;

    /** The side of a tile, pixels. */
    private static final int SIZE = 16;
    /** The tiles in a row of the picture. */
    private static final int COLUMNS = 8;
    /** The rows of the picture. */
    private static final int ROWS = 3;
    /** The sky of the clouds. */
    private static final int BLUE = 0;

    /** The cells of the map being made, from the bottom. */
    private final int[][] cells = new int[HEIGHT][WIDTH];

    /**
     * Create an empty map.
     *
     * @param value What fills it.
     */
    private GroundWorld(int value)
    {
        super();
        Arrays.stream(cells).forEach(row -> Arrays.fill(row, value));
    }

    /**
     * Write the world.
     *
     * @param folder The data folder.
     * @throws IOException If a file cannot be written.
     */
    static void write(Path folder) throws IOException
    {
        Files.createDirectories(folder.resolve("tiles"));
        Files.createDirectories(folder.resolve("levels"));
        ImageIO.write(drawGrounds(), "png", folder.resolve("tiles/ground.png").toFile());
        ImageIO.write(drawClouds(), "png", folder.resolve("tiles/cloud.png").toFile());
        writeText(folder, GROUNDS, describe("ground", describeGrounds()));
        writeText(folder, ROPES, describe("ground", describeGrounds()));
        writeText(folder, CLOUDS, describe("cloud", ""));
        writeText(folder, new ResourceKey("levels/ropes.json"), createRopes().describe(ROPES));
        writeText(folder, new ResourceKey(ROPES_LEVEL), createRopeLevel().describe(ROPES));
        writeText(folder, new ResourceKey("levels/one.json"), createFirst().describe(GROUNDS));
        writeText(folder, new ResourceKey("levels/two.json"), createSecond().describe(GROUNDS));
        writeText(folder, new ResourceKey("levels/hills.json"), createHills().describe(GROUNDS));
        writeText(folder, new ResourceKey(LEVEL), createLevel().describe(GROUNDS));
        writeText(folder, new ResourceKey(SKY), createSky().describe(CLOUDS));
    }

    /**
     * Open a level of the world.
     *
     * @param folder The data folder.
     * @param level The key of the level.
     * @return The tab.
     * @throws IOException If it cannot be read.
     */
    static ToolBench open(Path folder, String level) throws IOException
    {
        return ToolBench.open(folder, level, SIZE);
    }

    /**
     * Learn a tileset.
     *
     * @param library The grounds.
     * @param bench The tab.
     * @param tileset The tileset.
     * @return What is learnt.
     * @throws IOException If it cannot be read.
     */
    static GroundSet learn(GroundLibrary library, ToolBench bench, ResourceKey tileset) throws IOException
    {
        return library.learn(GroundLibrary.getSources(bench.getWorkspace()), tileset);
    }

    /**
     * Get cells of the ground of a level.
     *
     * @param bench The tab.
     * @param x The first column.
     * @param y The row.
     * @param count The columns.
     * @return The tiles.
     */
    static int[] getRow(ToolBench bench, int x, int y, int count)
    {
        final TileLayer layer = (TileLayer) bench.getLevel().layers().get(0);
        return IntStream.range(x, x + count).map(tx -> layer.getTile(tx, y)).toArray();
    }

    /**
     * Wait for what the event thread does, ten seconds at most.
     *
     * @param done Tells whether it is done.
     * @throws Exception If it never is.
     */
    static void waitFor(BooleanSupplier done) throws Exception
    {
        final long end = System.nanoTime() + 10_000_000_000L;
        final boolean[] seen = new boolean[1];
        while (!seen[0] && System.nanoTime() < end)
        {
            LockSupport.parkNanos(10_000_000L);
            SwingUtilities.invokeAndWait(() -> seen[0] = done.getAsBoolean());
        }
        assertTrue(seen[0], "Done in time");
    }

    /**
     * Write a text.
     *
     * @param folder The data folder.
     * @param key The file.
     * @param text Its text.
     * @throws IOException If it cannot be written.
     */
    private static void writeText(Path folder, ResourceKey key, String text) throws IOException
    {
        Files.write(folder.resolve(key.path()), text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Describe a tileset.
     *
     * @param name Its name.
     * @param tiles Its tiles.
     * @return The text of its file.
     */
    private static String describe(String name, String tiles)
    {
        return """
            {"format": "lionengine.tileset", "version": 1, "image": "tiles/%s.png",
             "cellWidth": 16, "cellHeight": 16, "columns": 8, "rows": 3, "tiles": [%s]}
            """.formatted(name, tiles);
    }

    /**
     * Describe the collision of the grounds.
     *
     * @return The tiles.
     */
    private static String describeGrounds()
    {
        final String solid = IntStream.of(TOP,
                                          TOP_LEFT,
                                          TOP_RIGHT,
                                          INSIDE,
                                          LEFT,
                                          RIGHT,
                                          BOTTOM,
                                          BOTTOM_LEFT,
                                          BOTTOM_RIGHT,
                                          FLOWER_FOOT,
                                          ROPE)
                                      .mapToObj("{\"tile\": %d, \"collision\": \"solid\"}"::formatted)
                                      .collect(Collectors.joining(","));
        final double[][] slopes =
        {
            {
                UP, 0.0, 1.0
            },
            {
                DOWN, 1.0, 0.0
            },
            {
                ROPE_UP, 0.0, 1.0
            },
            {
                STUMP_ROOT, 0.0, 1.0
            },
            {
                GENTLE_UP, 0.0, 0.5
            },
            {
                GENTLE_UP + 1, 0.5, 1.0
            },
            {
                GENTLE_DOWN, 1.0, 0.5
            },
            {
                GENTLE_DOWN + 1, 0.5, 0.0
            }
        };
        return solid + Arrays.stream(slopes)
                             .map(one -> ",{\"tile\": %d, \"collision\": \"slope\", \"slopeLeft\": %s, \"slopeRight\": %s}"
                                 .formatted((int) one[0], one[1], one[2]))
                             .collect(Collectors.joining());
    }

    /**
     * Draw the tiles of the grounds: earth with a dark border at each side that meets the sky.
     *
     * @return The picture.
     */
    private static BufferedImage drawGrounds()
    {
        final BufferedImage image = new BufferedImage(COLUMNS * SIZE, ROWS * SIZE, BufferedImage.TYPE_INT_ARGB);
        drawBlock(image, TOP, 1.0, 1.0, "");
        drawBlock(image, TOP_LEFT, 1.0, 1.0, "L");
        drawBlock(image, TOP_RIGHT, 1.0, 1.0, "R");
        drawBlock(image, INSIDE, 2.0, 2.0, "");
        drawBlock(image, LEFT, 2.0, 2.0, "L");
        drawBlock(image, RIGHT, 2.0, 2.0, "R");
        drawBlock(image, BOTTOM, 2.0, 2.0, "B");
        drawBlock(image, BOTTOM_LEFT, 2.0, 2.0, "BL");
        drawBlock(image, BOTTOM_RIGHT, 2.0, 2.0, "BR");
        drawBlock(image, UP, 0.0, 1.0, "");
        drawBlock(image, DOWN, 1.0, 0.0, "");
        drawBlock(image, GENTLE_UP, 0.0, 0.5, "");
        drawBlock(image, GENTLE_UP + 1, 0.5, 1.0, "");
        drawBlock(image, GENTLE_DOWN, 1.0, 0.5, "");
        drawBlock(image, GENTLE_DOWN + 1, 0.5, 0.0, "");
        drawBlock(image, FLOWER_FOOT, 1.0, 1.0, "");
        drawBlock(image, STUMP_ROOT, 0.0, 1.0, "");
        final Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.RED);
        fill(graphics, FLOWER_FOOT, 7, 0, 2, 6);
        fill(graphics, FLOWER, 7, 6, 2, 10);
        fill(graphics, FLOWER, 4, 3, 8, 6);
        graphics.setColor(Color.MAGENTA);
        fill(graphics, BUSH, 4, 6, 12, 10);
        fill(graphics, BUSH + 1, 0, 6, 12, 10);
        graphics.setColor(Color.ORANGE);
        fill(graphics, STUMP, 6, 4, 10, 12);
        fill(graphics, STUMP_ROOT, 0, 4, 6, 12);
        fill(graphics, SPIKE, 7, 6, 3, 10);
        graphics.setColor(Color.GREEN);
        fill(graphics, ROPE, 0, 0, SIZE, 2);
        for (int i = 0; i < SIZE; i++)
        {
            fill(graphics, ROPE_UP, i, SIZE - 1 - i, 1, Math.min(2, i + 1));
        }
        graphics.dispose();
        return image;
    }

    /**
     * Draw the tiles of the clouds: the sky, the clouds, and a top that goes up, stays or goes down.
     *
     * @return The picture.
     */
    private static BufferedImage drawClouds()
    {
        final BufferedImage image = new BufferedImage(COLUMNS * SIZE, ROWS * SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int tile = BLUE; tile < 5; tile++)
        {
            for (int i = 0; i < SIZE * SIZE; i++)
            {
                final double side = (i % SIZE + 0.5) / SIZE;
                final double top = List.of(-1.0, 2.0, side, 1.0, 1.0 - side).get(tile);
                final boolean cloud = 1.0 - (i / SIZE + 0.5) / SIZE < top;
                image.setRGB(tile * SIZE + i % SIZE, i / SIZE, cloud ? 0xFFFFFFFF : 0xFF2040A0);
            }
        }
        return image;
    }

    /**
     * Fill a part of a tile.
     *
     * @param graphics The picture.
     * @param tile The tile.
     * @param x The left.
     * @param y The top.
     * @param width The width.
     * @param height The height.
     */
    private static void fill(Graphics2D graphics, int tile, int x, int y, int width, int height)
    {
        graphics.fillRect(tile % COLUMNS * SIZE + x, tile / COLUMNS * SIZE + y, width, height);
    }

    /**
     * Draw a tile of a ground.
     *
     * @param image The picture.
     * @param tile The tile.
     * @param left The height of the ground at the left, 2 when it goes on over the tile.
     * @param right The height at the right.
     * @param borders The sides with a border.
     */
    private static void drawBlock(BufferedImage image, int tile, double left, double right, String borders)
    {
        for (int i = 0; i < SIZE * SIZE; i++)
        {
            final int x = i % SIZE;
            final int y = i / SIZE;
            final double under = (left + (right - left) * (x + 0.5) / SIZE) * SIZE - (SIZE - y - 0.5);
            final boolean border = under < 3.0
                                   || borders.contains("L") && x < 2
                                   || borders.contains("R") && x >= SIZE - 2
                                   || borders.contains("B") && y >= SIZE - 2;
            if (under > 0.0)
            {
                image.setRGB(tile % COLUMNS * SIZE + x, tile / COLUMNS * SIZE + y, border ? 0xFF102010 : 0xFF805020);
            }
        }
    }

    /**
     * Put a ground that hangs.
     *
     * @param x Its first column.
     * @param y The row of its top.
     * @param width Its columns.
     * @param high Its rows.
     * @return The map.
     */
    private GroundWorld hang(int x, int y, int width, int high)
    {
        for (int i = 0; i < width; i++)
        {
            final int side;
            if (i == 0)
            {
                side = 1;
            }
            else
            {
                side = i == width - 1 ? 2 : 0;
            }
            for (int j = 0; j < high; j++)
            {
                final int[] tiles = List.of(new int[]
                {
                    INSIDE, LEFT, RIGHT
                }, new int[]
                {
                    TOP, TOP_LEFT, TOP_RIGHT
                }, new int[]
                {
                    BOTTOM, BOTTOM_LEFT, BOTTOM_RIGHT
                }).get(j == 0 ? 1 : j == high - 1 ? 2 : 0);
                cells[y - j][x + i] = tiles[side];
            }
        }
        return this;
    }

    /**
     * Put a ground that goes down to the bottom of the map.
     *
     * @param x Its first column.
     * @param y The row of its first top.
     * @param shape Its columns: an end {@code [ ]}, a floor {@code -}, slopes {@code / \ }, gentle ones {@code u U d D}.
     * @return The map.
     */
    private GroundWorld fill(int x, int y, String shape)
    {
        int top = y;
        for (int i = 0; i < shape.length(); i++)
        {
            final char kind = shape.charAt(i);
            top += kind == '/' || kind == 'u' ? 1 : 0;
            final int tile = List.of(TOP_LEFT, TOP_RIGHT, TOP, UP, DOWN, GENTLE_UP, GENTLE_UP + 1, GENTLE_DOWN, GENTLE_DOWN + 1)
                                 .get("[]-/\\uUdD".indexOf(kind));
            cells[top][x + i] = tile;
            for (int j = 0; j < top; j++)
            {
                cells[j][x + i] = tile == TOP_LEFT ? LEFT : tile == TOP_RIGHT ? RIGHT : INSIDE;
            }
            top -= kind == '\\' || kind == 'D' ? 1 : 0;
        }
        return this;
    }

    /**
     * Put a cell.
     *
     * @param x Its column.
     * @param y Its row.
     * @param value Its tile.
     * @return The map.
     */
    private GroundWorld put(int x, int y, int value)
    {
        cells[y][x] = value;
        return this;
    }

    /**
     * Put a flower on a floor.
     *
     * @param x Its column.
     * @param y The row of the floor.
     * @return The map.
     */
    private GroundWorld flower(int x, int y)
    {
        return put(x, y, FLOWER_FOOT).put(x, y + 1, FLOWER);
    }

    /**
     * Put a bush on a floor.
     *
     * @param x Its first column.
     * @param y The row of the floor.
     * @return The map.
     */
    private GroundWorld bush(int x, int y)
    {
        return put(x, y + 1, BUSH).put(x + 1, y + 1, BUSH + 1);
    }

    /**
     * Create the first map.
     *
     * @return The map.
     */
    private static GroundWorld createFirst()
    {
        return new GroundWorld(NONE).fill(2, 2, "[----//--\\\\---uU--dD----uUuU--dDdD---///--\\\\\\---]")
                                    .hang(4, 14, 9, 3)
                                    .hang(20, 15, 12, 4)
                                    .hang(40, 16, 6, 2)
                                    .flower(4, 2)
                                    .flower(24, 15)
                                    .bush(7, 14)
                                    .bush(27, 15);
    }

    /**
     * Create the second map.
     *
     * @return The map.
     */
    private static GroundWorld createSecond()
    {
        return new GroundWorld(NONE).fill(1, 3, "[---\\\\----uU---///----dD--]")
                                    .fill(36, 2, "[--/-\\--uUdD---/\\---]")
                                    .hang(5, 15, 14, 3)
                                    .hang(30, 14, 8, 4)
                                    .flower(9, 15)
                                    .flower(33, 14)
                                    .bush(13, 15)
                                    .bush(39, 2);
    }

    /**
     * Create a map of slopes.
     *
     * @return The map.
     */
    private static GroundWorld createHills()
    {
        return new GroundWorld(NONE).fill(1, 2, "[--/////--\\\\\\\\\\--uUuUuUuU---dDdDdDdD--/////--\\\\\\\\\\--]")
                                    .hang(4, 14, 9, 3)
                                    .hang(20, 15, 12, 4)
                                    .hang(40, 16, 6, 2);
    }

    /**
     * Put a stump on a slope up to the right.
     *
     * @param x Its column.
     * @param y The row of the slope there.
     * @return The map.
     */
    private GroundWorld stump(int x, int y)
    {
        return put(x, y + 1, STUMP).put(x + 1, y + 1, STUMP_ROOT);
    }

    /**
     * Put a rope.
     *
     * @param x Its first column.
     * @param y Its first row.
     * @param width Its columns.
     * @param rise The rows each column goes up, 0 or 1.
     * @return The map.
     */
    private GroundWorld rope(int x, int y, int width, int rise)
    {
        for (int i = 0; i < width; i++)
        {
            put(x + i, y + i * rise, rise == 0 ? ROPE : ROPE_UP);
        }
        return this;
    }

    /**
     * Create a map with ropes, and with stumps on its slopes.
     *
     * @return The map.
     */
    private static GroundWorld createRopes()
    {
        return new GroundWorld(NONE).fill(1, 1, "[-/////---\\\\\\\\\\---/////---\\\\\\\\\\---/////---\\\\\\\\\\--]")
                                    .stump(4, 3)
                                    .stump(6, 5)
                                    .stump(20, 3)
                                    .stump(36, 3)
                                    .put(3, 3, SPIKE)
                                    .put(23, 7, SPIKE)
                                    .put(39, 7, SPIKE)
                                    .put(35, 3, SPIKE)
                                    .put(12, 6, SPIKE)
                                    .put(14, 4, SPIKE)
                                    .put(28, 6, SPIKE)
                                    .put(30, 4, SPIKE)
                                    .hang(52, 3, 11, 3)
                                    .flower(57, 3)
                                    .rope(2, 10, 40, 0)
                                    .rope(44, 8, 11, 1)
                                    .rope(4, 12, 7, 1)
                                    .rope(20, 12, 7, 1);
    }

    /**
     * Create the level of the tests of the ropes.
     *
     * @return The map.
     */
    private static GroundWorld createRopeLevel()
    {
        return new GroundWorld(NONE).fill(1, 1, "[-----/////------]").flower(3, 1).stump(8, 3).rope(30, 6, 12, 0);
    }

    /**
     * Create the level of the tests.
     *
     * @return The map.
     */
    private static GroundWorld createLevel()
    {
        return new GroundWorld(NONE).hang(10, 10, 10, 3).hang(40, 10, 10, 3).flower(14, 10);
    }

    /**
     * Create the map of the clouds.
     *
     * @return The map.
     */
    private static GroundWorld createSky()
    {
        final GroundWorld map = new GroundWorld(BLUE);
        int top = 0;
        final String shape = "//--\\\\  //--\\--\\  /--//---\\\\--/--\\\\  //---\\--\\  /-\\/--\\   ";
        for (int i = 0; i < shape.length(); i++)
        {
            final char kind = shape.charAt(i);
            top += kind == '/' ? 1 : 0;
            for (int j = 0; j < top - 1; j++)
            {
                map.cells[j][i] = 1;
            }
            if (kind != ' ')
            {
                map.cells[top - 1][i] = 2 + "/-\\".indexOf(kind);
            }
            top -= kind == '\\' ? 1 : 0;
        }
        return map;
    }

    /**
     * Describe the map.
     *
     * @param tileset The tileset.
     * @return The text of the level.
     */
    private String describe(ResourceKey tileset)
    {
        final String rows = IntStream.range(0, HEIGHT)
                                     .mapToObj(y -> Arrays.stream(cells[y])
                                                          .mapToObj(one -> one < 0 ? "." : String.valueOf(one))
                                                          .collect(Collectors.joining(" ", "\"", "\"")))
                                     .collect(Collectors.joining(",\n"));
        return """
            {"format": "lionengine.level", "version": 1, "width": %d, "height": %d, "layers": [
              {"name": "ground", "tileset": "%s", "rows": [
            %s
              ]}]}
            """.formatted(WIDTH, HEIGHT, tileset.path(), rows);
    }
}
