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
package com.b3dgs.lionengine.render.awt;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The wall-clock benchmark of the raster of the AWT renderer (ADR-0245, ADR-0079, REQ-RASTER-005): the median time of
 * a frame of a tile layer drawn with a raster, by the loop of {@link AwtRaster}, against the same layer drawn without
 * one, by Java2D, at 320 by 256 and at 640 by 360 pixels. The rounds of the drawings are interleaved: the times
 * reported are those of the best round of each drawing, and the two drawings are compared by the median of the ratios
 * of their paired rounds, so that a disturbance of the machine during a round does not decide the comparison.
 *
 * <p>
 * The layer covers the frame with tiles of 16 by 16 pixels cut from a sheet of 16 source colors, a fifth of its texels
 * transparent, scrolled by half a tile so that its edge tiles are clipped. The budget of
 * {@code docs/features/raster-effects.md}: the layer with a raster costs no more than its Java2D drawing. Two more
 * measures are reported: the layer without raster drawn on the frame whose pixels the raster path has read, to show
 * that Java2D draws into it as fast as before, and the layer with a raster and a tint, drawn by the general path.
 * </p>
 *
 * <p>
 * Tagged {@value #TAG}: the blocking build leaves it out; the {@code benchmark} profile runs it, in the non-blocking
 * trend job of the CI. The results are written to the build output and to {@value #REPORT}; the budget is asserted
 * only when the system property {@value #BUDGET_PROPERTY} is {@code true}, which the {@code benchmark} profile sets,
 * and the classes are not instrumented for coverage: the probes of the coverage agent slow the loop of the raster,
 * written in Java, and not the loops of Java2D, so the comparison is made with {@code -Djacoco.skip=true}. The two
 * drawings cost the same within the variation of a run, which reaches 9 % either way on a shared machine: the
 * assertion fails beyond {@value #MISS_PERCENT} %, a miss no variation explains, and the report gives the ratio.
 * </p>
 */
@Tag(AwtRasterBenchmarkTest.TAG)
final class AwtRasterBenchmarkTest
{
    /** The JUnit tag of the benchmarks. */
    static final String TAG = "benchmark";
    /** The system property enabling the budget assertion. */
    static final String BUDGET_PROPERTY = "lionengine.benchmark.budget";
    /** The report file, relative to the module directory. */
    static final String REPORT = "target/benchmark-reports/awt-raster.md";
    /** Side of a tile in pixels. */
    private static final int TILE = 16;
    /** Side of the sheet in pixels: 16 tiles. */
    private static final int SHEET = 64;
    /** Source colors of the sheet. */
    private static final int COLORS = 16;
    /** Rounds drawn before the measure, of each drawing. */
    private static final int WARM_UP_ROUNDS = 8;
    /** Frames of a measured round. */
    private static final int FRAMES = 400;
    /** Measured rounds of each drawing, interleaved. */
    private static final int ROUNDS = 9;
    /** Share of the Java2D time above which the budget is reported as missed, in percent. */
    private static final int MISS_PERCENT = 20;
    /** Tint of the layer drawn by the general path. */
    private static final int TINT = 0xFFC0D0E0;
    /** Nanoseconds per millisecond. */
    private static final double MILLISECOND = 1_000_000.0;
    /** Logical frame sizes measured: width, height. */
    private static final int[][] SIZES =
    {
        {
            320, 256
        },
        {
            640, 360
        }
    };

    /**
     * Tells whether the raster class is instrumented for coverage: the coverage agent adds it a synthetic method.
     *
     * @return {@code true} if it is.
     */
    private static boolean isInstrumented()
    {
        boolean instrumented = false;
        for (final Method method : AwtRaster.class.getDeclaredMethods())
        {
            instrumented = instrumented || method.isSynthetic() && method.getName().startsWith("$jacoco");
        }
        return instrumented;
    }

    /**
     * Returns the source color of a texel of the sheet.
     *
     * @param x The column of the texel.
     * @param y The row of the texel.
     * @return The source color, in {@code [0, COLORS)}.
     */
    private static int color(int x, int y)
    {
        return (x / 3 + y / 2 * 3 + x * y) % COLORS;
    }

    /**
     * Tells whether a texel of the sheet is transparent: one in five.
     *
     * @param x The column of the texel.
     * @param y The row of the texel.
     * @return {@code true} if it is.
     */
    private static boolean isTransparent(int x, int y)
    {
        return (x * 7 + y * 13) % 5 == 0;
    }

    /**
     * Fills the commands of the tile layer.
     *
     * @param commands The commands, of the logical frame size.
     * @param size The logical frame size: width, height.
     * @param texture The texture of the sheet.
     * @param indexMap The index map of the sheet, {@link CommandBuffer#NO_RASTER} for none.
     * @param linePalette The line palette, {@link CommandBuffer#NO_RASTER} for none.
     * @param tint The tint of the tiles, {@link CommandBuffer#NO_TINT} for none.
     * @return The number of tiles.
     */
    private static int layer(CommandBuffer commands, int[] size, int texture, int indexMap, int linePalette, int tint)
    {
        final int columns = size[0] / TILE + 1;
        final int rows = size[1] / TILE + 1;
        for (int row = 0; row < rows; row++)
        {
            for (int column = 0; column < columns; column++)
            {
                final int tile = (column * 5 + row * 3) % (SHEET / TILE * (SHEET / TILE));
                commands.add(texture, tile % (SHEET / TILE) * TILE, tile / (SHEET / TILE) * TILE, TILE, TILE)
                        .position(column * TILE - TILE / 2.0F, row * TILE - TILE / 2.0F)
                        .tint(tint)
                        .raster(indexMap, linePalette);
            }
        }
        return columns * rows;
    }

    /**
     * Draws a round of frames and returns the median frame time.
     *
     * @param frame The frame.
     * @param commands The commands.
     * @param textures The textures.
     * @param durations The durations of the frames of a round, written here.
     * @return The median time of a frame in nanoseconds.
     */
    private static double round(AwtFrame frame, CommandBuffer commands, AwtTextures textures, long[] durations)
    {
        for (int i = 0; i < durations.length; i++)
        {
            final long start = System.nanoTime();
            frame.draw(commands, textures);
            durations[i] = System.nanoTime() - start;
        }
        Arrays.sort(durations);
        return (double) durations[durations.length / 2];
    }

    /**
     * Returns the lowest of the values: the round the machine disturbed the least.
     *
     * @param values The values, sorted here.
     * @return The lowest value.
     */
    private static double lowest(double[] values)
    {
        Arrays.sort(values);
        return values[0];
    }

    /**
     * Measures and reports the tile layer at each size, and asserts the budget when {@value #BUDGET_PROPERTY} is set
     * and the classes are not instrumented.
     *
     * @throws IOException If the report cannot be written.
     */
    @Test
    void testTileLayer() throws IOException
    {
        final StringBuilder report = new StringBuilder(512);
        report.append("## AWT raster of a tile layer (ADR-0245, REQ-RASTER-005)\n\n")
              .append("Median frame time of the best of ")
              .append(ROUNDS)
              .append(" interleaved rounds of ")
              .append(FRAMES)
              .append(" frames, after ")
              .append(WARM_UP_ROUNDS * FRAMES)
              .append(" warm-up frames; tiles of 16 x 16 pixels, 16 source colors, a fifth of the texels ")
              .append("transparent. Budget: the raster costs no more than Java2D (reported as missed beyond ")
              .append(MISS_PERCENT)
              .append(" %, the two costs being equal within the variation of a run). Coverage instrumentation: ")
              .append(isInstrumented() ? "on, the budget is not asserted" : "off")
              .append(".\n\n")
              .append("| Frame | Tiles | Java2D (ms) | Raster (ms) | Raster / Java2D, paired ")
              .append("| Java2D after a raster (ms) | Raster with a tint (ms) |\n")
              .append("|---|---|---|---|---|---|---|\n");
        boolean met = true;
        for (final int[] size : SIZES)
        {
            met = met && measure(size, report) * 100.0 <= 100 + MISS_PERCENT;
        }
        final String text = report.toString();
        final Path path = Path.of(REPORT);
        Files.createDirectories(path.getParent());
        Files.writeString(path, text, StandardCharsets.UTF_8);
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        log.log(LogLevel.INFO, text);

        assertTrue(text.contains("640 x 360"));
        if (Boolean.getBoolean(BUDGET_PROPERTY) && !isInstrumented())
        {
            assertTrue(met, () -> "A tile layer with a raster costs more than its Java2D drawing:\n" + text);
        }
    }

    /**
     * Measures the tile layer at a size and appends its row to the report.
     *
     * @param size The logical frame size: width, height.
     * @param report The report.
     * @return The cost of the raster over the cost of Java2D: the median of the ratios of their paired rounds.
     */
    private static double measure(int[] size, StringBuilder report)
    {
        final AwtTextures textures = new AwtTextures();
        final AwtFrame java2d = new AwtFrame(size[0], size[1], new AwtFilters(size[0], size[1]), new AwtShapes());
        final AwtFrame rastered = new AwtFrame(size[0], size[1], new AwtFilters(size[0], size[1]), new AwtShapes());
        final int[] sources = new int[COLORS];
        Arrays.setAll(sources, i -> 0xFF000000 | i * 16 << 16 | (255 - i * 9) << 8 | i * 5 + 40);
        final int[] pixels = new int[SHEET * SHEET];
        final byte[] slots = new byte[SHEET * SHEET];
        for (int i = 0; i < pixels.length; i++)
        {
            final int x = i % SHEET;
            final int y = i / SHEET;
            pixels[i] = isTransparent(x, y) ? 0 : sources[color(x, y)];
            slots[i] = (byte) (isTransparent(x, y) ? 0 : color(x, y) + 1);
        }
        final int[] colors = new int[COLORS * size[1]];
        Arrays.setAll(colors, i -> (i / COLORS * 255 / size[1]) << 16 | (i % COLORS * 16) << 8 | 0x40);
        final int texture = textures.create(SHEET, SHEET, pixels);
        final int indexMap = textures.createIndexMap(0, 0, SHEET, SHEET, COLORS, slots);
        final int linePalette = textures.createLinePalette(COLORS, size[1], colors);
        final CommandBuffer plain = new CommandBuffer(size[0], size[1], 1024);
        final CommandBuffer raster = new CommandBuffer(size[0], size[1], 1024);
        final CommandBuffer tinted = new CommandBuffer(size[0], size[1], 1024);
        final int none = CommandBuffer.NO_RASTER;
        final int tiles = layer(plain, size, texture, none, none, CommandBuffer.NO_TINT);
        layer(raster, size, texture, indexMap, linePalette, CommandBuffer.NO_TINT);
        layer(tinted, size, texture, indexMap, linePalette, TINT);
        final long[] durations = new long[FRAMES];
        for (int i = 0; i < WARM_UP_ROUNDS; i++)
        {
            round(java2d, plain, textures, durations);
            round(rastered, raster, textures, durations);
            round(rastered, plain, textures, durations);
            round(rastered, tinted, textures, durations);
        }
        final double[][] rounds = new double[4][ROUNDS];
        for (int i = 0; i < ROUNDS; i++)
        {
            rounds[0][i] = round(java2d, plain, textures, durations);
            rounds[1][i] = round(rastered, raster, textures, durations);
            rounds[2][i] = round(rastered, plain, textures, durations);
            rounds[3][i] = round(rastered, tinted, textures, durations);
        }
        final double[] ratios = new double[ROUNDS];
        for (int i = 0; i < ROUNDS; i++)
        {
            ratios[i] = rounds[1][i] / rounds[0][i];
        }
        Arrays.sort(ratios);
        final double ratio = ratios[ROUNDS / 2];
        final double[] medians =
        {
            lowest(rounds[0]), lowest(rounds[1]), lowest(rounds[2]), lowest(rounds[3])
        };
        report.append(String.format(Locale.ROOT,
                                    "| %d x %d | %d | %.3f | %.3f | %.2f | %.3f | %.3f |%n",
                                    Integer.valueOf(size[0]),
                                    Integer.valueOf(size[1]),
                                    Integer.valueOf(tiles),
                                    Double.valueOf(medians[0] / MILLISECOND),
                                    Double.valueOf(medians[1] / MILLISECOND),
                                    Double.valueOf(ratio),
                                    Double.valueOf(medians[2] / MILLISECOND),
                                    Double.valueOf(medians[3] / MILLISECOND)));
        return ratio;
    }
}
