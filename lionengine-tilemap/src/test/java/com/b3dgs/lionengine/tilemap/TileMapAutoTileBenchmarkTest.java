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

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * The wall-clock benchmark of the auto-tiling of a whole map, {@link TileMap#autoTile()} (REQ-MAP-016, REQ-MAP-018,
 * ADR-0079, ADR-0275, ADR-0318): the median time over a map of 256 by 256 cells with the 47 shape rules of
 * {@link BlobTiles}, then with the two terrains of {@link TerrainTiles}, from a seeded random layer (most cells change)
 * and from the same map already auto-tiled (no cell changes), with a listener that counts.
 *
 * <p>
 * Tagged {@value TileMapRenderBenchmarkTest#TAG}: the blocking build leaves it out; the {@code benchmark} profile runs
 * it, in the non-blocking trend job of the CI. The results are written to the build output, to {@value #REPORT} and
 * to {@value #REPORT_TERRAINS}; no document states a time budget, so nothing is asserted on time (ADR-0275,
 * ADR-0318).
 * </p>
 */
@Tag(TileMapRenderBenchmarkTest.TAG)
final class TileMapAutoTileBenchmarkTest
{
    /** The report file, relative to the module directory. */
    static final String REPORT = "target/benchmark-reports/tilemap-autotile.md";
    /** The report file of the terrains, relative to the module directory. */
    static final String REPORT_TERRAINS = "target/benchmark-reports/tilemap-terrains.md";
    /** Key of the tileset image: 8 by 6 pixels, 48 tiles of 1 pixel. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/blob.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/blob.tsj");
    /** Side of the map, in cells. */
    private static final int SIDE = 256;
    /** Warm-up runs. */
    private static final int WARMUP = 200;
    /** Measured runs. */
    private static final int RUNS = 400;
    /** Nanoseconds per millisecond. */
    private static final double MILLIS = 1_000_000.0;

    /**
     * Creates the test.
     */
    TileMapAutoTileBenchmarkTest()
    {
        super();
    }

    /**
     * Measures and reports the time of a whole map auto-tiled, from a random layer and from a tiled map.
     *
     * @throws IOException If the report cannot be written.
     */
    @Test
    void testAutoTile() throws IOException
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(8, 6, new int[BlobTiles.TILE_COUNT]).write());
        final SheetGroup group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        final TileMap map = new TileMap(group, TILES, SIDE, SIDE);
        final int[][] layer = BlobTiles.randomLayer(new RandomSource(SIDE), SIDE, SIDE);
        for (int ty = 0; ty < SIDE; ty++)
        {
            for (int tx = 0; tx < SIDE; tx++)
            {
                map.set(tx, ty, layer[ty][tx]);
            }
        }
        map.getTileset().setAutoTileRules(BlobTiles.createRules());
        final long[] notified = new long[1];
        map.setTileChangedListener((tx, ty, oldTile, newTile) -> notified[0]++);
        final int[] random = map.getCells().clone();

        final double fromRandom = median(map, random);
        final long changes = notified[0] / (WARMUP + RUNS);
        final double fromTiled = median(map, null);

        final String text = new StringBuilder(512).append("## Tile map auto-tiling (REQ-MAP-016, ADR-0275)\n\n")
                                                  .append("JVM ")
                                                  .append(Runtime.version())
                                                  .append("; ")
                                                  .append(WARMUP)
                                                  .append(" warm-up and ")
                                                  .append(RUNS)
                                                  .append(" measured runs of autoTile() on a map of 256 × 256 cells")
                                                  .append(" with the 47 shape rules and a counting listener; reported,")
                                                  .append(" not asserted.\n\n")
                                                  .append("| Map | Changed cells | Median (ms) |\n|---|---|---|\n")
                                                  .append("| Random layer | ")
                                                  .append(changes)
                                                  .append(" | ")
                                                  .append(format(fromRandom / MILLIS))
                                                  .append(" |\n| Already auto-tiled | 0 | ")
                                                  .append(format(fromTiled / MILLIS))
                                                  .append(" |\n")
                                                  .toString();
        final Path path = Path.of(REPORT);
        Files.createDirectories(path.getParent());
        Files.writeString(path, text, StandardCharsets.UTF_8);
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        log.log(LogLevel.INFO, text);

        assertEquals(BlobTiles.reference(layer)[SIDE / 2][SIDE / 2], map.get(SIDE / 2, SIDE / 2));
        map.close();
        group.release();
    }

    /**
     * Measures and reports the time of a whole map of two terrains auto-tiled, the mud joining the water, from a
     * random layer of empty cells, grass, mud and water and from a tiled map.
     *
     * @throws IOException If the report cannot be written.
     */
    @Test
    void testTerrains() throws IOException
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(16, 8, new int[TerrainTiles.TILE_COUNT]).write());
        final SheetGroup group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        final TileMap map = new TileMap(group, TILES, SIDE, SIDE);
        final int[][] layer = TerrainTiles.randomLayer(new RandomSource(SIDE), SIDE, SIDE);
        for (int ty = 0; ty < SIDE; ty++)
        {
            for (int tx = 0; tx < SIDE; tx++)
            {
                map.set(tx, ty, layer[ty][tx]);
            }
        }
        map.getTileset().setAutoTileRules(TerrainTiles.createRules(true, false));
        final long[] notified = new long[1];
        map.setTileChangedListener((tx, ty, oldTile, newTile) -> notified[0]++);
        final int[] random = map.getCells().clone();

        final double fromRandom = median(map, random);
        final long changes = notified[0] / (WARMUP + RUNS);
        final double fromTiled = median(map, null);

        final String text = new StringBuilder(512).append("## Tile map terrains (REQ-MAP-018, ADR-0318)\n\n")
                                                  .append("JVM ")
                                                  .append(Runtime.version())
                                                  .append("; ")
                                                  .append(WARMUP)
                                                  .append(" warm-up and ")
                                                  .append(RUNS)
                                                  .append(" measured runs of autoTile() on a map of 256 × 256 cells")
                                                  .append(" with two terrains of 47 shape rules each, the mud joining")
                                                  .append(" the water, and a counting listener; reported, not")
                                                  .append(" asserted.\n\n")
                                                  .append("| Map | Changed cells | Median (ms) |\n|---|---|---|\n")
                                                  .append("| Random layer | ")
                                                  .append(changes)
                                                  .append(" | ")
                                                  .append(format(fromRandom / MILLIS))
                                                  .append(" |\n| Already auto-tiled | 0 | ")
                                                  .append(format(fromTiled / MILLIS))
                                                  .append(" |\n")
                                                  .toString();
        final Path path = Path.of(REPORT_TERRAINS);
        Files.createDirectories(path.getParent());
        Files.writeString(path, text, StandardCharsets.UTF_8);
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        log.log(LogLevel.INFO, text);

        assertEquals(TerrainTiles.reference(layer, true, false)[SIDE / 2][SIDE / 2], map.get(SIDE / 2, SIDE / 2));
        map.close();
        group.release();
    }

    /**
     * Runs the auto-tiling and returns its median time.
     *
     * @param map The map.
     * @param restored The cells restored before each run, outside the measure, or {@code null} to keep the map.
     * @return The median time in nanoseconds.
     */
    private static double median(TileMap map, int[] restored)
    {
        final long[] durations = new long[RUNS];
        for (int r = 0; r < WARMUP + RUNS; r++)
        {
            if (restored != null)
            {
                System.arraycopy(restored, 0, map.getCells(), 0, restored.length);
            }
            final long start = System.nanoTime();
            map.autoTile();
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
}
