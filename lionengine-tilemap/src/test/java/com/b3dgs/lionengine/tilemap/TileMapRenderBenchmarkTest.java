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
package com.b3dgs.lionengine.tilemap;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * The wall-clock benchmark of the viewport rendering of {@link TileMap} (REQ-MAP-005, ADR-0028, ADR-0079, ADR-0087):
 * the median render time of the same rectangle of 320 by 240 pixels over full maps of 100 by 100 and 1000 by 1000
 * tiles of 16 pixels, and their ratio, which stays near {@code 1} since the cost does not depend on the map size.
 *
 * <p>
 * Tagged {@value #TAG}: the blocking build leaves it out; the {@code benchmark} profile runs it, in the non-blocking
 * trend job of the CI. The results are written to the build output and to {@value #REPORT}; no document states a time
 * budget, so nothing is asserted on time (ADR-0087). The equal command counts are asserted by
 * {@code TileMapRenderTest} in every build.
 * </p>
 */
@Tag(TileMapRenderBenchmarkTest.TAG)
final class TileMapRenderBenchmarkTest
{
    /** The JUnit tag of the benchmarks. */
    static final String TAG = "benchmark";
    /** The report file, relative to the module directory. */
    static final String REPORT = "target/benchmark-reports/tilemap-render.md";
    /** Key of the tileset image: 64 by 64 pixels, 16 tiles of 16 by 16 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/ground.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/ground.tsj");
    /** Size of a tile in pixels. */
    private static final int TILE = 16;
    /** Size of the tileset image in pixels. */
    private static final int IMAGE_SIZE = 64;
    /** Number of tiles of the tileset. */
    private static final int TILE_COUNT = 16;
    /** Side of the small map, in tiles. */
    private static final int SMALL = 100;
    /** Side of the large map, in tiles. */
    private static final int LARGE = 1000;
    /** Width of the rendered rectangle in pixels. */
    private static final int VIEW_WIDTH = 320;
    /** Height of the rendered rectangle in pixels. */
    private static final int VIEW_HEIGHT = 240;
    /**
     * Commands of a frame: the rectangle starts inside a tile, so it covers 21 columns by 16 rows, 23 by 18 with the
     * margin.
     */
    private static final int COMMANDS = 23 * 18;
    /** Warm-up frames. */
    private static final int WARMUP = 5000;
    /** Measured frames. */
    private static final int FRAMES = 10_000;
    /** Nanoseconds per microsecond. */
    private static final double MICROS = 1000.0;

    /**
     * Creates the test.
     */
    TileMapRenderBenchmarkTest()
    {
        super();
    }

    /**
     * Measures and reports the render time of the same rectangle on both maps.
     *
     * @throws IOException If the report cannot be written.
     */
    @Test
    void testRender() throws IOException
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(IMAGE_SIZE, IMAGE_SIZE, new int[IMAGE_SIZE * IMAGE_SIZE]).write());
        final ImageCache cache = new ImageCache(new Resources(provider), new RecordingBackend());
        final SheetGroup group = new SheetGroup(cache);
        group.add(TILES, IMAGE, new SheetGrid(TILE, TILE));
        final TileMap small = filled(group, SMALL);
        final TileMap large = filled(group, LARGE);
        final CommandBuffer commands = new CommandBuffer(VIEW_WIDTH, VIEW_HEIGHT, COMMANDS);

        final double smallMedian = median(small, commands);
        final double largeMedian = median(large, commands);

        final String text = new StringBuilder(512).append("## Tile map rendering (REQ-MAP-005, ADR-0087)\n\n")
                                                  .append("JVM ")
                                                  .append(Runtime.version())
                                                  .append("; ")
                                                  .append(WARMUP)
                                                  .append(" warm-up and ")
                                                  .append(FRAMES)
                                                  .append(" measured frames; a rectangle of 320 × 240 pixels in the")
                                                  .append(" middle of a full map of 16-pixel tiles, ")
                                                  .append(COMMANDS)
                                                  .append(" commands per frame with the default margin; reported, ")
                                                  .append("not asserted.\n\n")
                                                  .append("| Map (tiles) | Median (µs) |\n|---|---|\n| 100 × 100 | ")
                                                  .append(format(smallMedian / MICROS))
                                                  .append(" |\n| 1000 × 1000 | ")
                                                  .append(format(largeMedian / MICROS))
                                                  .append(" |\n\nMedian ratio 1000 × 1000 / 100 × 100: ")
                                                  .append(format(largeMedian / smallMedian))
                                                  .append(".\n")
                                                  .toString();
        final Path path = Path.of(REPORT);
        Files.createDirectories(path.getParent());
        Files.writeString(path, text, StandardCharsets.UTF_8);
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        log.log(LogLevel.INFO, text);

        assertEquals(COMMANDS, commands.size());
        small.close();
        large.close();
        group.release();
    }

    /**
     * Creates a square map with every cell set.
     *
     * @param group The sheet group of the tileset.
     * @param side The side in tiles.
     * @return The map.
     */
    private static TileMap filled(SheetGroup group, int side)
    {
        final TileMap map = new TileMap(group, TILES, side, side);
        for (int ty = 0; ty < side; ty++)
        {
            for (int tx = 0; tx < side; tx++)
            {
                map.set(tx, ty, (tx + ty) % TILE_COUNT);
            }
        }
        return map;
    }

    /**
     * Renders the frames and returns the median frame time: a rectangle in the middle of the map, starting inside a
     * tile and moving by one pixel per frame over eight pixels.
     *
     * @param map The map.
     * @param commands The command buffer.
     * @return The median render time in nanoseconds.
     */
    private static double median(TileMap map, CommandBuffer commands)
    {
        final int center = map.getWidth() * TILE / 2 + 1;
        for (int f = 0; f < WARMUP; f++)
        {
            commands.clear();
            map.render(commands, center + f % 8, center, VIEW_WIDTH, VIEW_HEIGHT);
        }
        final long[] durations = new long[FRAMES];
        for (int f = 0; f < FRAMES; f++)
        {
            commands.clear();
            final long start = System.nanoTime();
            map.render(commands, center + f % 8, center, VIEW_WIDTH, VIEW_HEIGHT);
            durations[f] = System.nanoTime() - start;
        }
        Arrays.sort(durations);
        return (durations[FRAMES / 2 - 1] + durations[FRAMES / 2]) / 2.0;
    }

    /**
     * Formats a value with one decimal.
     *
     * @param value The value.
     * @return The text.
     */
    private static String format(double value)
    {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
