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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * The wall-clock benchmark of the update of a map overview, {@link TileMapOverview#update()} (REQ-MAP-017, ADR-0079,
 * ADR-0281): the median time of an update of 256 by 256 cells with every cell changed since the previous one, over one
 * layer and over four layers (the bottom three full, the top one changed), with a texture store that keeps nothing.
 *
 * <p>
 * Tagged {@value TileMapRenderBenchmarkTest#TAG}: the blocking build leaves it out; the {@code benchmark} profile runs
 * it, in the non-blocking trend job of the CI. The results are written to the build output and to {@value #REPORT};
 * no document states a time budget, so nothing is asserted on time (ADR-0281).
 * </p>
 */
@Tag(TileMapRenderBenchmarkTest.TAG)
final class TileMapOverviewBenchmarkTest
{
    /** The report file, relative to the module directory. */
    static final String REPORT = "target/benchmark-reports/tilemap-overview.md";
    /** Key of the tileset image: 4 by 1 pixels, 4 tiles of 1 pixel. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/overview.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/overview.tsj");
    /** Side of the maps, in cells. */
    private static final int SIDE = 256;
    /** Layers of a level of the strategy showcase: ground, water, mountains and forest. */
    private static final int LAYERS = 4;
    /** Warm-up runs. */
    private static final int WARMUP = 200;
    /** Measured runs. */
    private static final int RUNS = 400;
    /** Nanoseconds per millisecond. */
    private static final double MILLIS = 1_000_000.0;

    /**
     * Creates the test.
     */
    TileMapOverviewBenchmarkTest()
    {
        super();
    }

    /**
     * Measures and reports the time of an update with every cell changed, over one and four layers.
     *
     * @throws IOException If the report cannot be written.
     */
    @Test
    void testUpdate() throws IOException
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(4, 1, new int[]
        {
            0xFF336622, 0xFF2244AA, 0x80776655, 0xFF115511
        }).write());
        final SheetGroup group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        final List<TileMap> maps = new ArrayList<>();
        for (int layer = 0; layer < LAYERS; layer++)
        {
            final TileMap map = new TileMap(group, TILES, SIDE, SIDE);
            for (int ty = 0; ty < SIDE; ty++)
            {
                for (int tx = 0; tx < SIDE; tx++)
                {
                    map.set(tx, ty, (tx + ty + layer) % LAYERS);
                }
            }
            maps.add(map);
        }
        final Store store = new Store();

        final TileMapOverview one = TileMapOverview.create(store, List.of(maps.get(LAYERS - 1)));
        final double single = median(one, maps.get(LAYERS - 1));
        final int updates = store.created;
        one.close();
        final TileMapOverview four = TileMapOverview.create(store, maps);
        final double layered = median(four, maps.get(LAYERS - 1));
        four.close();

        final String text = new StringBuilder(512).append("## Tile map overview update (REQ-MAP-017, ADR-0281)\n\n")
                                                  .append("JVM ")
                                                  .append(Runtime.version())
                                                  .append("; ")
                                                  .append(WARMUP)
                                                  .append(" warm-up and ")
                                                  .append(RUNS)
                                                  .append(" measured runs of update() on maps of 256 × 256 cells")
                                                  .append(" with every cell of the top map changed before each run;")
                                                  .append(" reported, not asserted.\n\n")
                                                  .append("| Layers | Median (ms) |\n|---|---|\n")
                                                  .append("| 1 | ")
                                                  .append(format(single / MILLIS))
                                                  .append(" |\n| ")
                                                  .append(LAYERS)
                                                  .append(" | ")
                                                  .append(format(layered / MILLIS))
                                                  .append(" |\n")
                                                  .toString();
        final Path path = Path.of(REPORT);
        Files.createDirectories(path.getParent());
        Files.writeString(path, text, StandardCharsets.UTF_8);
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        log.log(LogLevel.INFO, text);

        assertEquals(1 + WARMUP + RUNS, updates);
        for (int layer = 0; layer < LAYERS; layer++)
        {
            maps.get(layer).close();
        }
        group.release();
    }

    /**
     * Changes every cell of a map before each run, outside the measure, and returns the median time of the update.
     *
     * @param overview The overview.
     * @param map The changed map.
     * @return The median time in nanoseconds.
     */
    private static double median(TileMapOverview overview, TileMap map)
    {
        final long[] durations = new long[RUNS];
        for (int r = 0; r < WARMUP + RUNS; r++)
        {
            for (int ty = 0; ty < SIDE; ty++)
            {
                for (int tx = 0; tx < SIDE; tx++)
                {
                    map.set(tx, ty, (map.get(tx, ty) + 1) % LAYERS);
                }
            }
            final long start = System.nanoTime();
            overview.update();
            final long duration = System.nanoTime() - start;
            if (r >= WARMUP)
            {
                durations[r - WARMUP] = duration;
            }
        }
        Arrays.sort(durations);
        return (durations[RUNS / 2 - 1] + durations[RUNS / 2]) / 2.0;
    }

    /**
     * Formats a value with two decimals.
     *
     * @param value The value.
     * @return The text.
     */
    private static String format(double value)
    {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    /**
     * A texture store that keeps nothing, counting the textures created.
     */
    private static final class Store implements TextureStore
    {
        /** Number of textures created. */
        private int created;

        /**
         * Creates the store.
         */
        Store()
        {
            super();
        }

        @Override
        public int create(int width, int height, int[] argb)
        {
            created++;
            return created;
        }

        @Override
        public void prepare(int texture)
        {
            // Nothing to upload.
        }

        @Override
        public void release(int texture)
        {
            // Nothing kept.
        }
    }
}
