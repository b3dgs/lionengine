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

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.function.IntConsumer;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.RenderStage;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * The wall-clock benchmark of the line table on the AWT renderer (ADR-0256, ADR-0259, ADR-0079, REQ-FLOOR-003,
 * REQ-RASTER-002): the plane of the perspective floor and the line scroll, at 640 by 360 pixels, the logical size of
 * the showcase games.
 *
 * <p>
 * The plane: an image of {@value #IMAGE_WIDTH} by {@value #ROWS} texels drawn through a line table over {@value #ROWS}
 * rows of the frame, its scales from {@code 0.5} at the far edge to {@code 2} at the near edge, the table of another
 * scroll at each frame, by the loop of {@link AwtLines}; against the same image drawn unscaled over the same rows by
 * Java2D, as the entries a parallax layer adds: one per copy of the image across the frame, scrolled too. The budgets
 * of {@code docs/features/perspective-floor.md}: the frame of the plane costs at most {@value #BUDGET_MS} ms as a
 * median, and no more than the frame of the unscaled image, for an opaque image (a floor), for one with a fifth of
 * its texels transparent in wide parts (clouds) and for one whose transparent texels are scattered in narrow parts,
 * which a processor predicts badly. The three images are drawn in turn from the warm-up on, so that the loops are
 * measured as a game that draws a floor and clouds runs them. The plane drawn with a tint, by the general loop, is
 * reported too. Three more planes are held to the 0.2 ms: the opaque image walked backward, an image 16 texels wide,
 * whose walk passes its end every few pixels, and the opaque plane in a frame with normals and a lighting stage,
 * where it also covers the normals, for what it adds to that frame.
 * </p>
 *
 * <p>
 * The line scroll: a stage over the whole frame run by {@link AwtLineScroll}, each line shifted by its own offset;
 * against the least work the shift of a line asks (ADR-0280): the move in place of the part of each row that stays
 * and the fill of the columns it uncovers with the edge pixel, in a plain loop. The budget of
 * {@code docs/features/raster-effects.md}: a line scroll costs no more than one row copy and one edge fill per shifted
 * line, and one more copy of the viewport when its lines show other lines, measured against one copy of the frame
 * and one row copy per line from it, made with the arrays the stage uses, so that both use the same memory. The time
 * of each row copied to its row of another array of the size of the frame, and of a stage whose lines are walked
 * with a step, each pixel read from a copy of its line, are reported too.
 * </p>
 *
 * <p>
 * The rounds of the drawings compared are interleaved: the times reported are those of the best round of each drawing,
 * and two drawings are compared by the median of the ratios of their paired rounds, so that a disturbance of the
 * machine during a round does not decide the comparison. Tagged {@value #TAG}: the blocking build leaves it out; the
 * {@code benchmark} profile runs it, in the non-blocking trend job of the CI. The results are written to the build
 * output and to {@value #REPORT}; the budgets are asserted only when the system property {@value #BUDGET_PROPERTY} is
 * {@code true}, which the {@code benchmark} profile sets, and the classes are not instrumented for coverage, whose
 * probes slow the loops written in Java and not those of Java2D or of the array copies. A comparison is reported as
 * missed beyond {@value #MISS_PERCENT} %: the two costs are within the variation of a run on a shared machine.
 * </p>
 */
@Tag(AwtLinesBenchmarkTest.TAG)
final class AwtLinesBenchmarkTest
{
    /** The JUnit tag of the benchmarks. */
    static final String TAG = "benchmark";
    /** The system property enabling the budget assertion. */
    static final String BUDGET_PROPERTY = "lionengine.benchmark.budget";
    /** The report file, relative to the module directory. */
    static final String REPORT = "target/benchmark-reports/awt-lines.md";
    /** The report file of the line scroll, relative to the module directory. */
    static final String REPORT_SCROLL = "target/benchmark-reports/awt-line-scroll.md";
    /** Logical frame width in pixels. */
    private static final int WIDTH = 640;
    /** Logical frame height in pixels. */
    private static final int HEIGHT = 360;
    /** Width of the image of the plane in texels. */
    private static final int IMAGE_WIDTH = 256;
    /** Rows of the plane and of its image. */
    private static final int ROWS = 96;
    /** Top line of the plane in the frame. */
    private static final int TOP = HEIGHT - ROWS;
    /** Scale of the far edge of the plane. */
    private static final double SCALE_TOP = 0.5;
    /** Scale of the near edge of the plane. */
    private static final double SCALE_BOTTOM = 2.0;
    /** Scroll added at each frame, in pixels. */
    private static final double SCROLL_STEP = 3.25;
    /** Budget of the frame of the plane, in milliseconds. */
    private static final double BUDGET_MS = 0.2;
    /** Rounds drawn before the measure, of each drawing. */
    private static final int WARM_UP_ROUNDS = 8;
    /** Frames of a measured round. */
    private static final int FRAMES = 400;
    /** Measured rounds of each drawing, interleaved. */
    private static final int ROUNDS = 9;
    /** Share of the compared time above which a budget is reported as missed, in percent. */
    private static final int MISS_PERCENT = 20;
    /** Width of the narrow image, whose walk passes its end every few pixels, in texels. */
    private static final int NARROW_WIDTH = 16;
    /** Tint of the plane drawn by the general loop. */
    private static final int TINT = 0xFFC0D0E0;
    /** Largest offset of a line of the line scroll, in pixels. */
    private static final int AMPLITUDE = 12;
    /** Images of the plane, by their name in the report. */
    private static final String[] IMAGES =
    {
        "opaque", "a fifth transparent, in parts of 24 texels", "a fifth transparent, in parts of 3 texels"
    };
    /** Width of the transparent parts of each image in texels, {@code 0} for none. */
    private static final int[] RUNS =
    {
        0, 24, 3
    };
    /** Nanoseconds per millisecond. */
    private static final double MILLISECOND = 1_000_000.0;

    /**
     * Tells whether the line classes are instrumented for coverage: the coverage agent adds them a synthetic method.
     *
     * @return {@code true} if they are.
     */
    private static boolean isInstrumented()
    {
        boolean instrumented = false;
        for (final Method method : AwtLines.class.getDeclaredMethods())
        {
            instrumented = instrumented || method.isSynthetic() && method.getName().startsWith("$jacoco");
        }
        return instrumented;
    }

    /**
     * Creates the pixels of an image of the plane.
     *
     * @param run The width of its transparent parts in texels, a fifth of its texels: {@code 0} for an opaque image.
     * @return The pixels.
     */
    private static int[] image(int run)
    {
        final int[] pixels = new int[IMAGE_WIDTH * ROWS];
        for (int i = 0; i < pixels.length; i++)
        {
            final int x = i % IMAGE_WIDTH;
            final int y = i / IMAGE_WIDTH;
            final boolean transparent = run > 0 && (x / run + y * 2 / run) % 5 == 0;
            pixels[i] = transparent ? 0 : 0xFF000000 | (x ^ y) << 16 | (x * 3 + y & 0xFF) << 8 | y * 2;
        }
        return pixels;
    }

    /**
     * Writes the table of the plane at a scroll, by the model of the perspective floor (ADR-0256, decision 16).
     *
     * @param table The table, of {@value #ROWS} lines.
     * @param scroll The scroll in pixels.
     */
    private static void write(LineTable table, double scroll)
    {
        final double loops = scroll / (IMAGE_WIDTH * SCALE_BOTTOM);
        final double phase = (loops - Math.floor(loops)) * IMAGE_WIDTH;
        for (int row = 0; row < ROWS; row++)
        {
            final double scale = SCALE_TOP + (SCALE_BOTTOM - SCALE_TOP) * (row + 0.5) / ROWS;
            final double first = (0.5 - WIDTH / 2.0) / scale + phase;
            final double wrapped = first - Math.floor(first / IMAGE_WIDTH) * IMAGE_WIDTH;
            table.set(row, row, (int) Math.floor(wrapped * LineTable.ONE), (int) Math.round(LineTable.ONE / scale));
        }
    }

    /**
     * Writes the table of the plane at a scroll, walked backward: the same starts, the steps negated.
     *
     * @param table The table, of {@value #ROWS} lines.
     * @param scroll The scroll in pixels.
     */
    private static void writeBackward(LineTable table, double scroll)
    {
        write(table, scroll);
        for (int row = 0; row < ROWS; row++)
        {
            table.set(row, row, table.getStart(row), -table.getStep(row));
        }
    }

    /**
     * Measures the frames of planes the budget of 0.2 ms also covers, and appends their rows to the report: the
     * opaque image walked backward, an image 16 texels wide, whose walk passes its end every few pixels, and the
     * opaque plane in a frame with normals, under a lighting stage of one pixel, where it also covers the normals.
     *
     * @param report The report.
     * @return {@code true} if each plane costs at most the budget: its frame, or for the lit frame what the plane
     *         adds to it.
     */
    private static boolean measureOthers(StringBuilder report)
    {
        final AwtTextures textures = new AwtTextures();
        final AwtFrame frame = new AwtFrame(WIDTH, HEIGHT, new AwtFilters(WIDTH, HEIGHT), new AwtShapes());
        final LineTable table = new LineTable(ROWS);
        final LineTable reversed = new LineTable(ROWS);
        final int texture = textures.create(IMAGE_WIDTH, ROWS, image(0));
        final int narrow = textures.create(NARROW_WIDTH, ROWS, Arrays.copyOf(image(0), NARROW_WIDTH * ROWS));
        final CommandBuffer[] commands = new CommandBuffer[4];
        for (int i = 0; i < commands.length; i++)
        {
            commands[i] = new CommandBuffer(WIDTH, HEIGHT, 4);
        }
        commands[0].add(texture, 0, 0, IMAGE_WIDTH, ROWS).position(0.0F, TOP).lines(reversed, WIDTH, WrapMode.REPEAT);
        commands[1].add(narrow, 0, 0, NARROW_WIDTH, ROWS).position(0.0F, TOP).lines(table, WIDTH, WrapMode.REPEAT);
        for (int i = 2; i < commands.length; i++)
        {
            commands[i].add(texture, 0, 0, 1, 1).normalMap(texture);
            commands[i].setViewport(new Viewport(0, 0, 1, 1));
            commands[i].lighting(0, 0xFFFFFF);
            commands[i].resetViewport();
        }
        commands[3].add(texture, 0, 0, IMAGE_WIDTH, ROWS).position(0.0F, TOP).lines(table, WIDTH, WrapMode.REPEAT);
        final IntConsumer scroll = f ->
        {
            write(table, f * SCROLL_STEP);
            writeBackward(reversed, f * SCROLL_STEP);
        };
        final long[] durations = new long[FRAMES];
        final double[][] rounds = new double[commands.length][ROUNDS];
        for (int round = -WARM_UP_ROUNDS; round < ROUNDS; round++)
        {
            for (int i = 0; i < commands.length; i++)
            {
                rounds[i][Math.max(round, 0)] = round(frame, commands[i], textures, durations, scroll);
            }
        }
        final double[] best = new double[commands.length];
        Arrays.setAll(best, i -> lowest(rounds[i]) / MILLISECOND);
        report.append("\n| Plane walked backward (ms) | Plane of an image 16 texels wide (ms) ")
              .append("| Lit frame without the plane (ms) | Lit frame with the plane (ms) |\n|---|---|---|---|\n")
              .append(String.format(Locale.ROOT,
                                    "| %.3f | %.3f | %.3f | %.3f |%n",
                                    Double.valueOf(best[0]),
                                    Double.valueOf(best[1]),
                                    Double.valueOf(best[2]),
                                    Double.valueOf(best[3])));
        return best[0] <= BUDGET_MS && best[1] <= BUDGET_MS && best[3] - best[2] <= BUDGET_MS;
    }

    /**
     * Fills the commands of the image drawn unscaled over the rows of the plane, as a parallax layer adds them: one
     * entry per copy of the image from the first one that reaches the frame.
     *
     * @param commands The commands, cleared here.
     * @param texture The texture of the image.
     * @param scroll The scroll in pixels.
     */
    private static void unscaled(CommandBuffer commands, int texture, double scroll)
    {
        commands.clear();
        final int left = (int) Math.floor(-scroll);
        for (int x = Math.floorMod(left, IMAGE_WIDTH) - IMAGE_WIDTH; x < WIDTH; x += IMAGE_WIDTH)
        {
            commands.add(texture, 0, 0, IMAGE_WIDTH, ROWS).position((float) x, (float) TOP);
        }
    }

    /**
     * Draws a round of frames and returns the median frame time.
     *
     * @param frame The frame.
     * @param commands The commands.
     * @param textures The textures.
     * @param durations The durations of the frames of a round, written here.
     * @param prepare What changes before each frame, outside its measure: called with the rank of the frame.
     * @return The median time of a frame in nanoseconds.
     */
    private static double round(AwtFrame frame,
                                CommandBuffer commands,
                                AwtTextures textures,
                                long[] durations,
                                IntConsumer prepare)
    {
        for (int i = 0; i < durations.length; i++)
        {
            prepare.accept(i);
            final long start = System.nanoTime();
            frame.draw(commands, textures);
            durations[i] = System.nanoTime() - start;
        }
        Arrays.sort(durations);
        return (double) durations[durations.length / 2];
    }

    /**
     * Runs a round of a work and returns its median time.
     *
     * @param durations The durations of the runs of a round, written here.
     * @param work The work measured, called with the rank of the run.
     * @return The median time of a run in nanoseconds.
     */
    private static double round(long[] durations, IntConsumer work)
    {
        for (int i = 0; i < durations.length; i++)
        {
            final long start = System.nanoTime();
            work.accept(i);
            durations[i] = System.nanoTime() - start;
        }
        Arrays.sort(durations);
        return (double) durations[durations.length / 2];
    }

    /**
     * Returns the lowest of the values: the round the machine disturbed the least.
     *
     * @param values The values.
     * @return The lowest value.
     */
    private static double lowest(double[] values)
    {
        final double[] sorted = values.clone();
        Arrays.sort(sorted);
        return sorted[0];
    }

    /**
     * Returns the median of the ratios of the paired rounds of two drawings.
     *
     * @param measured The rounds of the drawing measured.
     * @param compared The rounds of the drawing it is compared with.
     * @return The cost of the first over the cost of the second.
     */
    private static double ratio(double[] measured, double[] compared)
    {
        final double[] ratios = new double[measured.length];
        for (int i = 0; i < ratios.length; i++)
        {
            ratios[i] = measured[i] / compared[i];
        }
        Arrays.sort(ratios);
        return ratios[ratios.length / 2];
    }

    /**
     * Writes a report to its file and to the build output.
     *
     * @param file The report file.
     * @param text The report.
     * @throws IOException If the report cannot be written.
     */
    private static void publish(String file, String text) throws IOException
    {
        final Path path = Path.of(file);
        Files.createDirectories(path.getParent());
        Files.writeString(path, text, StandardCharsets.UTF_8);
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        log.log(LogLevel.INFO, text);
    }

    /**
     * Measures the frames of the plane and of its image drawn unscaled, for each image, and appends their rows to the
     * report. The images are drawn in turn from the warm-up on, as a game that draws a floor and clouds draws them:
     * the loops are measured as compiled for every kind of texel, not for the one of a single image.
     *
     * @param report The report.
     * @return {@code true} if the frame of each plane meets its budgets.
     */
    private static boolean measurePlanes(StringBuilder report)
    {
        final AwtTextures textures = new AwtTextures();
        final AwtFrame frame = new AwtFrame(WIDTH, HEIGHT, new AwtFilters(WIDTH, HEIGHT), new AwtShapes());
        final AwtFrame java2d = new AwtFrame(WIDTH, HEIGHT, new AwtFilters(WIDTH, HEIGHT), new AwtShapes());
        // The reference of the budget is the image drawn by Java2D (ADR-0256), not by the loop of AwtScaled (ADR-0300).
        java2d.setEntryLoop(false);
        final LineTable table = new LineTable(ROWS);
        final CommandBuffer empty = new CommandBuffer(WIDTH, HEIGHT, 4);
        final int[] texture = new int[IMAGES.length];
        final CommandBuffer[] plane = new CommandBuffer[IMAGES.length];
        final CommandBuffer[] tinted = new CommandBuffer[IMAGES.length];
        final CommandBuffer[] unscaled = new CommandBuffer[IMAGES.length];
        for (int i = 0; i < IMAGES.length; i++)
        {
            texture[i] = textures.create(IMAGE_WIDTH, ROWS, image(RUNS[i]));
            plane[i] = new CommandBuffer(WIDTH, HEIGHT, 4);
            plane[i].add(texture[i], 0, 0, IMAGE_WIDTH, ROWS).position(0.0F, TOP).lines(table, WIDTH, WrapMode.REPEAT);
            tinted[i] = new CommandBuffer(WIDTH, HEIGHT, 4);
            tinted[i].add(texture[i], 0, 0, IMAGE_WIDTH, ROWS)
                     .position(0.0F, TOP)
                     .tint(TINT)
                     .lines(table, WIDTH, WrapMode.REPEAT);
            unscaled[i] = new CommandBuffer(WIDTH, HEIGHT, 8);
        }
        final IntConsumer scroll = f -> write(table, f * SCROLL_STEP);
        final IntConsumer nothing = f ->
        {
            // Nothing changes between the frames.
        };
        final long[] durations = new long[FRAMES];
        final double[][][] rounds = new double[IMAGES.length][4][ROUNDS];
        for (int round = -WARM_UP_ROUNDS; round < ROUNDS; round++)
        {
            final int rank = Math.max(round, 0);
            for (int i = 0; i < IMAGES.length; i++)
            {
                final int image = i;
                final IntConsumer scrollUnscaled = f -> unscaled(unscaled[image], texture[image], f * SCROLL_STEP);
                rounds[i][0][rank] = round(frame, empty, textures, durations, nothing);
                rounds[i][1][rank] = round(frame, plane[i], textures, durations, scroll);
                rounds[i][2][rank] = round(java2d, unscaled[i], textures, durations, scrollUnscaled);
                rounds[i][3][rank] = round(frame, tinted[i], textures, durations, scroll);
            }
        }
        boolean met = true;
        for (int i = 0; i < IMAGES.length; i++)
        {
            final double ratio = ratio(rounds[i][1], rounds[i][2]);
            final double best = lowest(rounds[i][1]) / MILLISECOND;
            report.append(String.format(Locale.ROOT,
                                        "| %s | %.3f | %.3f | %.3f | %.2f | %.3f |%n",
                                        IMAGES[i],
                                        Double.valueOf(lowest(rounds[i][0]) / MILLISECOND),
                                        Double.valueOf(best),
                                        Double.valueOf(lowest(rounds[i][2]) / MILLISECOND),
                                        Double.valueOf(ratio),
                                        Double.valueOf(lowest(rounds[i][3]) / MILLISECOND)));
            met = met && best <= BUDGET_MS && ratio * 100.0 <= 100 + MISS_PERCENT;
        }
        return met;
    }

    /**
     * Measures and reports the plane, and asserts its budgets when {@value #BUDGET_PROPERTY} is set and the classes
     * are not instrumented.
     *
     * @throws IOException If the report cannot be written.
     */
    @Test
    void testPlane() throws IOException
    {
        final StringBuilder report = new StringBuilder(1024);
        report.append("## AWT plane of the perspective floor (ADR-0256, REQ-FLOOR-003)\n\n")
              .append("Median frame time of the best of ")
              .append(ROUNDS)
              .append(" interleaved rounds of ")
              .append(FRAMES)
              .append(" frames, after ")
              .append(WARM_UP_ROUNDS * FRAMES)
              .append(" warm-up frames of each drawing of each image, at 640 x 360 pixels: an image of 256 x 96 ")
              .append("texels drawn over 96 rows, its scales from 0.5 to 2, scrolled at each frame, the three images ")
              .append("drawn in turn. Budgets: the frame of the plane at most ")
              .append(BUDGET_MS)
              .append(" ms, and no more than the frame of the image drawn unscaled by Java2D (reported as missed ")
              .append("beyond ")
              .append(MISS_PERCENT)
              .append(" %). Coverage instrumentation: ")
              .append(isInstrumented() ? "on, the budgets are not asserted" : "off")
              .append(".\n\n")
              .append("| Image | Empty frame (ms) | Plane (ms) | Unscaled, Java2D (ms) | Plane / unscaled, paired ")
              .append("| Plane with a tint (ms) |\n")
              .append("|---|---|---|---|---|---|\n");
        final boolean compared = measurePlanes(report);
        final boolean met = measureOthers(report) && compared;
        final String text = report.append('\n').toString();
        publish(REPORT, text);

        assertTrue(text.contains("opaque"));
        if (Boolean.getBoolean(BUDGET_PROPERTY) && !isInstrumented())
        {
            assertTrue(met, () -> "A plane misses its budget:\n" + text);
        }
    }

    /**
     * Measures and reports the line scroll, and asserts its budget when {@value #BUDGET_PROPERTY} is set and the
     * classes are not instrumented.
     *
     * @throws IOException If the report cannot be written.
     */
    @Test
    void testLineScroll() throws IOException
    {
        final BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        final int[] pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        Arrays.setAll(pixels, i -> i * 31);
        final int[] other = new int[WIDTH * HEIGHT];
        final int[] copy = new int[WIDTH * HEIGHT];
        final int[] offsets = new int[HEIGHT];
        final LineTable shifted = new LineTable(HEIGHT);
        final LineTable mapped = new LineTable(HEIGHT);
        final LineTable walked = new LineTable(HEIGHT);
        for (int y = 0; y < HEIGHT; y++)
        {
            final int offset = y % (2 * AMPLITUDE + 1) - AMPLITUDE;
            offsets[y] = offset == 0 ? -1 : offset;
            final int start = -offsets[y] * LineTable.ONE;
            shifted.set(y, y, start, LineTable.ONE);
            mapped.set(y, HEIGHT - 1 - y, start, LineTable.ONE);
            walked.set(y, y, start, LineTable.ONE - 16);
        }
        final LineTable[] tables =
        {
            shifted, mapped, walked
        };
        final RenderStage[] stages = new RenderStage[tables.length];
        final AwtLineScroll[] scrolls = new AwtLineScroll[tables.length];
        for (int i = 0; i < tables.length; i++)
        {
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            commands.lineScroll(0, tables[i]);
            stages[i] = new RenderStage();
            commands.readStage(0, stages[i]);
            scrolls[i] = new AwtLineScroll(WIDTH, HEIGHT);
        }
        final IntConsumer moves = i -> moves(pixels, offsets);
        final IntConsumer copies = i ->
        {
            System.arraycopy(pixels, 0, copy, 0, pixels.length);
            for (int y = 0; y < HEIGHT; y++)
            {
                System.arraycopy(copy, (HEIGHT - 1 - y) * WIDTH, pixels, y * WIDTH, WIDTH);
            }
        };
        final IntConsumer apart = i ->
        {
            for (int y = 0; y < HEIGHT; y++)
            {
                System.arraycopy(pixels, y * WIDTH, other, y * WIDTH, WIDTH);
            }
        };
        final long[] durations = new long[FRAMES];
        final double[][] rounds = new double[6][ROUNDS];
        for (int i = -WARM_UP_ROUNDS; i < ROUNDS; i++)
        {
            final int rank = Math.max(i, 0);
            rounds[0][rank] = round(durations, moves);
            rounds[1][rank] = round(durations, j -> scrolls[0].run(stages[0], image, copy));
            rounds[2][rank] = round(durations, copies);
            rounds[3][rank] = round(durations, j -> scrolls[1].run(stages[1], image, copy));
            rounds[4][rank] = round(durations, apart);
            rounds[5][rank] = round(durations, j -> scrolls[2].run(stages[2], image, copy));
        }
        final double shiftRatio = ratio(rounds[1], rounds[0]);
        final double mapRatio = ratio(rounds[3], rounds[2]);
        final String text = new StringBuilder(1024)
            .append("## AWT line scroll (ADR-0245, ADR-0256, REQ-RASTER-002)\n\n")
            .append("Median time of the best of ")
            .append(ROUNDS)
            .append(" interleaved rounds of ")
            .append(FRAMES)
            .append(" runs, at 640 x 360 pixels, every line shifted by its own offset of 1 to ")
            .append(AMPLITUDE)
            .append(" pixels. Budget: no more than one row copy and one edge fill per shifted line, the move of the ")
            .append("part of each row that stays, in place, and the fill of the columns it uncovers (ADR-0280); and, ")
            .append("when the lines show other lines, no more than one copy of the ")
            .append("viewport and one row copy per line from it (reported as missed beyond ")
            .append(MISS_PERCENT)
            .append(" %). Coverage instrumentation: ")
            .append(isInstrumented() ? "on, the budget is not asserted" : "off")
            .append(".\n\n")
            .append("| Row moves and edge fills in place (ms) | Line scroll (ms) | Line scroll / row moves, paired ")
            .append("| Viewport copy and row copies (ms) | Line scroll with rows (ms) | With rows / copies, paired ")
            .append("| Each row copied to its row of another array (ms) | Lines walked with a step (ms) |\n")
            .append("|---|---|---|---|---|---|---|---|\n")
            .append(String.format(Locale.ROOT,
                                  "| %.3f | %.3f | %.2f | %.3f | %.3f | %.2f | %.3f | %.3f |%n%n",
                                  Double.valueOf(lowest(rounds[0]) / MILLISECOND),
                                  Double.valueOf(lowest(rounds[1]) / MILLISECOND),
                                  Double.valueOf(shiftRatio),
                                  Double.valueOf(lowest(rounds[2]) / MILLISECOND),
                                  Double.valueOf(lowest(rounds[3]) / MILLISECOND),
                                  Double.valueOf(mapRatio),
                                  Double.valueOf(lowest(rounds[4]) / MILLISECOND),
                                  Double.valueOf(lowest(rounds[5]) / MILLISECOND)))
            .toString();
        publish(REPORT_SCROLL, text);

        assertTrue(text.contains("Line scroll"));
        if (Boolean.getBoolean(BUDGET_PROPERTY) && !isInstrumented())
        {
            final boolean met = shiftRatio * 100.0 <= 100 + MISS_PERCENT && mapRatio * 100.0 <= 100 + MISS_PERCENT;
            assertTrue(met, () -> "A line scroll costs more than its row copies:\n" + text);
        }
    }

    /**
     * Moves the part of each row that stays under a shift, in place, and fills the columns it uncovers with the edge
     * pixel of the row: one row copy and one fill in a plain loop per shifted line and nothing else, the least a line
     * scroll in place does (REQ-RASTER-002, ADR-0280).
     *
     * @param pixels The pixels of the frame.
     * @param offsets The offset of each line in pixels, positive to the right, never {@code 0}.
     */
    private static void moves(int[] pixels, int[] offsets)
    {
        for (int y = 0; y < HEIGHT; y++)
        {
            final int offset = offsets[y];
            final int start = y * WIDTH;
            if (offset > 0)
            {
                final int first = pixels[start];
                System.arraycopy(pixels, start, pixels, start + offset, WIDTH - offset);
                for (int i = start + 1; i < start + offset; i++)
                {
                    pixels[i] = first;
                }
            }
            else
            {
                final int end = start + WIDTH - 1;
                final int last = pixels[end];
                System.arraycopy(pixels, start - offset, pixels, start, WIDTH + offset);
                for (int i = end + offset + 1; i < end; i++)
                {
                    pixels[i] = last;
                }
            }
        }
    }
}
