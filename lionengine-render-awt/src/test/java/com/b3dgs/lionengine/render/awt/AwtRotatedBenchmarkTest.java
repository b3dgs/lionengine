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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The wall-clock benchmark of the rotated entries on the AWT renderer (ADR-0302, ADR-0079, REQ-PERF-001): the median
 * time of a frame of 200 rotated sprites drawn by the loop of {@link AwtScaled} and, for the comparison, by Java2D,
 * which transforms them with its native loops, on a logical frame of 640 by 360 pixels.
 *
 * <p>
 * The sprites are those of {@link AwtScaledBenchmarkTest}, 48 by 96 pixels, a quarter of their texels transparent and
 * a translucent rim, at their own size, each turned by its own angle around its center, spread over the frame at
 * fractional positions, some of them partly outside. It is measured as it is, with a tint and an opacity on every
 * other sprite, and with every other sprite in the additive blend mode. The bound decided by the owner (ADR-0302):
 * the frame drawn by the loop, on the median, without tint, costs no more than the same frame drawn by Java2D.
 * </p>
 *
 * <p>
 * Tagged {@value AwtScaledBenchmarkTest#TAG}: the blocking build leaves it out; the {@code benchmark} profile runs it,
 * with escape analysis as in a game, in the non-blocking trend job of the CI. The results are written to the build
 * output and to {@value #REPORT}; the bound is asserted only when the system property
 * {@value AwtScaledBenchmarkTest#BUDGET_PROPERTY} is {@code true}, which the {@code benchmark} profile sets, and the
 * classes are not instrumented for coverage. The rounds of the drawings are interleaved and the time reported is the
 * one of the best round of each.
 * </p>
 */
@Tag(AwtScaledBenchmarkTest.TAG)
final class AwtRotatedBenchmarkTest
{
    /** The report file, relative to the module directory. */
    static final String REPORT = "target/benchmark-reports/awt-rotated.md";
    /** Logical frame width. */
    private static final int WIDTH = 640;
    /** Logical frame height. */
    private static final int HEIGHT = 360;
    /** Sprites of the scene. */
    private static final int SPRITES = 200;
    /** Columns of the positions of the sprites. */
    private static final int COLUMNS = 37;
    /** Rows of the positions of the sprites. */
    private static final int ROWS = 23;
    /** Rounds drawn before the measure, of each drawing. */
    private static final int WARM_UP_ROUNDS = 8;
    /** Frames of a measured round. */
    private static final int FRAMES = 400;
    /** Measured rounds of each drawing, interleaved. */
    private static final int ROUNDS = 9;
    /** Drawings measured: plain, tinted and blended, each by the loop then by Java2D. */
    private static final int DRAWINGS = 6;
    /** Angle between the rotations of two sprites that follow each other, in degrees. */
    private static final float ANGLE_STEP = 37.3F;
    /** Nanoseconds per millisecond. */
    private static final double MILLISECOND = 1_000_000.0;

    /**
     * Fills the commands of the scene: rotated sprites at their own size over the frame, at fractional positions.
     *
     * @param commands The commands, of the logical frame size.
     * @param texture The texture of the sprite.
     * @param tinted {@code true} to tint and fade every other sprite.
     * @param blended {@code true} to draw every other sprite in the additive blend mode.
     */
    static void scene(CommandBuffer commands, int texture, boolean tinted, boolean blended)
    {
        for (int i = 0; i < SPRITES; i++)
        {
            final boolean other = i % 2 == 1;
            commands.add(texture, 0, 0, 48, 96)
                    .position(i * 17 % COLUMNS * (WIDTH + 24.0F) / COLUMNS + i % 4 * 0.25F,
                              i * 7 % ROWS * (HEIGHT + 48.0F) / ROWS + i % 3 * 0.375F)
                    .pivot(24.0F, 48.0F)
                    .rotation(i * ANGLE_STEP % 360.0F)
                    .tint(tinted && other ? 0xFFC0A080 : CommandBuffer.NO_TINT)
                    .alpha(tinted && other ? 0.75F : 1.0F)
                    .blend(blended && other ? BlendMode.ADDITIVE : BlendMode.NORMAL);
        }
    }

    /**
     * Measures and reports the scene, and asserts the bound when the budgets are asked and the classes are not
     * instrumented.
     *
     * @throws IOException If the report cannot be written.
     */
    @Test
    void testSprites() throws IOException
    {
        final AwtTextures textures = new AwtTextures();
        final AwtFrame looped = new AwtFrame(WIDTH, HEIGHT, new AwtFilters(WIDTH, HEIGHT), new AwtShapes());
        final AwtFrame java2d = new AwtFrame(WIDTH, HEIGHT, new AwtFilters(WIDTH, HEIGHT), new AwtShapes());
        java2d.setEntryLoop(false);
        final int texture = AwtScaledBenchmarkTest.sprite(textures);
        final CommandBuffer[] scenes =
        {
            new CommandBuffer(WIDTH, HEIGHT, SPRITES),
            new CommandBuffer(WIDTH, HEIGHT, SPRITES),
            new CommandBuffer(WIDTH, HEIGHT, SPRITES)
        };
        scene(scenes[0], texture, false, false);
        scene(scenes[1], texture, true, false);
        scene(scenes[2], texture, false, true);
        final long[] durations = new long[FRAMES];
        final double[][] rounds = new double[DRAWINGS][ROUNDS];
        for (int i = 0; i < WARM_UP_ROUNDS + ROUNDS; i++)
        {
            for (int drawing = 0; drawing < DRAWINGS; drawing++)
            {
                final AwtFrame frame = drawing % 2 == 0 ? looped : java2d;
                final double time = AwtScaledBenchmarkTest.round(frame, scenes[drawing / 2], textures, durations);
                if (i >= WARM_UP_ROUNDS)
                {
                    rounds[drawing][i - WARM_UP_ROUNDS] = time;
                }
            }
        }
        final double[] best = new double[DRAWINGS];
        for (int drawing = 0; drawing < DRAWINGS; drawing++)
        {
            best[drawing] = AwtScaledBenchmarkTest.lowest(rounds[drawing]) / MILLISECOND;
        }
        final boolean instrumented = AwtScaledBenchmarkTest.isInstrumented();
        final String text = new StringBuilder(512).append("## AWT rotated sprites (ADR-0302, REQ-PERF-001)\n\n")
                                                  .append("Median frame time of the best of ")
                                                  .append(ROUNDS)
                                                  .append(" interleaved rounds of ")
                                                  .append(FRAMES)
                                                  .append(" frames, after ")
                                                  .append(WARM_UP_ROUNDS * FRAMES)
                                                  .append(" warm-up frames; ")
                                                  .append(SPRITES)
                                                  .append(" rotated sprites of 48 x 96 pixels, frame of ")
                                                  .append("640 x 360. Bound: the loop without tint no slower than ")
                                                  .append("Java2D. Coverage instrumentation: ")
                                                  .append(instrumented ? "on, the bound is not asserted" : "off")
                                                  .append(".\n\n")
                                                  .append("| Sprites | Loop (ms) | Java2D (ms) | Loop, half tinted (ms) ")
                                                  .append("| Java2D, half tinted (ms) | Loop, half additive (ms) ")
                                                  .append("| Java2D, half additive (ms) |\n")
                                                  .append("|---|---|---|---|---|---|---|\n")
                                                  .append(String.format(Locale.ROOT,
                                                                        "| %d | %.3f | %.3f | %.3f | %.3f | %.3f | %.3f |%n",
                                                                        Integer.valueOf(SPRITES),
                                                                        Double.valueOf(best[0]),
                                                                        Double.valueOf(best[1]),
                                                                        Double.valueOf(best[2]),
                                                                        Double.valueOf(best[3]),
                                                                        Double.valueOf(best[4]),
                                                                        Double.valueOf(best[5])))
                                                  .toString();
        final Path path = Path.of(REPORT);
        Files.createDirectories(path.getParent());
        Files.writeString(path, text, StandardCharsets.UTF_8);
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        log.log(LogLevel.INFO, text);

        assertTrue(text.contains("| " + SPRITES + " |"));
        if (Boolean.getBoolean(AwtScaledBenchmarkTest.BUDGET_PROPERTY) && !instrumented)
        {
            assertTrue(best[0] <= best[1], () -> "200 rotated sprites cost more by the loop than by Java2D:\n" + text);
        }
    }
}
