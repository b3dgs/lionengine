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
 * The wall-clock benchmark of the scaled entries of the AWT renderer (ADR-0253, ADR-0079, REQ-DEPTH-005): the median
 * time of a frame of 200 sprites spread in depth, drawn by the loop of {@link AwtScaled} and, for the comparison, by
 * Java2D, which drew them before, on a logical frame of 640 by 360 pixels.
 *
 * <p>
 * The scene is the one a depth layer writes for a corridor: sprites of 48 by 96 pixels, a quarter of their texels
 * transparent, standing on both sides at 3 meters of the axis, every half meter from 6 to 105.5 meters, drawn from
 * the farthest to the nearest with the scale {@code 20 / depth} (16 pixels a meter at 20 meters), their feet on the
 * floor 1.5 meters under the camera. It is measured as it is and with a depth cue, each sprite tinted and faded by
 * its distance. The budget of {@code docs/features/two-and-a-half-d.md}: 2 ms for the frame drawn by the loop, on the
 * median, without tint. {@code DepthRendererParityTest} of the examples draws the same scene, from its own copy, on
 * {@code render-awt} and on {@code render-opengl}.
 * </p>
 *
 * <p>
 * Tagged {@value #TAG}: the blocking build leaves it out; the {@code benchmark} profile runs it, in the non-blocking
 * trend job of the CI. The results are written to the build output and to {@value #REPORT}; the budget is asserted
 * only when the system property {@value #BUDGET_PROPERTY} is {@code true}, which the {@code benchmark} profile sets,
 * and the classes are not instrumented for coverage, whose probes slow the loop, written in Java, and not the loops
 * of Java2D. The rounds of the drawings are interleaved and the time reported is the one of the best round of each.
 * </p>
 */
@Tag(AwtScaledBenchmarkTest.TAG)
final class AwtScaledBenchmarkTest
{
    /** The JUnit tag of the benchmarks. */
    static final String TAG = "benchmark";
    /** The system property enabling the budget assertion. */
    static final String BUDGET_PROPERTY = "lionengine.benchmark.budget";
    /** The report file, relative to the module directory. */
    static final String REPORT = "target/benchmark-reports/awt-scaled.md";
    /** Logical frame width. */
    private static final int WIDTH = 640;
    /** Logical frame height. */
    private static final int HEIGHT = 360;
    /** Sprite width in pixels. */
    private static final int SPRITE_WIDTH = 48;
    /** Sprite height in pixels. */
    private static final int SPRITE_HEIGHT = 96;
    /** Sprites of the scene. */
    private static final int SPRITES = 200;
    /** Depth at which a sprite has its authored size, in meters. */
    private static final double REFERENCE_DEPTH = 20.0;
    /** Pixels of a meter at the reference depth. */
    private static final double PIXELS_PER_METER = 16.0;
    /** Depth of the nearest sprite, in meters. */
    private static final double NEAREST = 6.0;
    /** Depth between two sprites, in meters. */
    private static final double SPACING = 0.5;
    /** Distance of the sprites to the axis of the corridor, in meters. */
    private static final double SIDE = 3.0;
    /** Height of the camera over the floor, in meters. */
    private static final double CAMERA_HEIGHT = 1.5;
    /** Depth from which the depth cue changes a sprite, in meters. */
    private static final double CUE_START = 30.0;
    /** Depth at which the depth cue is the strongest, in meters. */
    private static final double CUE_END = 105.5;
    /** Color channel of the tint of the depth cue at its strongest. */
    private static final int CUE_CHANNEL = 0x60;
    /** Opacity of the depth cue at its strongest. */
    private static final double CUE_OPACITY = 0.25;
    /** Rounds drawn before the measure, of each drawing. */
    private static final int WARM_UP_ROUNDS = 8;
    /** Frames of a measured round. */
    private static final int FRAMES = 400;
    /** Measured rounds of each drawing, interleaved. */
    private static final int ROUNDS = 9;
    /** Budget of the frame drawn by the loop, in milliseconds. */
    private static final double BUDGET = 2.0;
    /** Nanoseconds per millisecond. */
    private static final double MILLISECOND = 1_000_000.0;

    /**
     * Tells whether the loop class is instrumented for coverage: the coverage agent adds it a synthetic method.
     *
     * @return {@code true} if it is.
     */
    static boolean isInstrumented()
    {
        boolean instrumented = false;
        for (final Method method : AwtScaled.class.getDeclaredMethods())
        {
            instrumented = instrumented || method.isSynthetic() && method.getName().startsWith("$jacoco");
        }
        return instrumented;
    }

    /**
     * Creates the texture of the sprite: a gradient, transparent outside an ellipse that leaves a quarter of its
     * texels out, with a translucent rim.
     *
     * @param textures The textures.
     * @return The texture handle.
     */
    static int sprite(AwtTextures textures)
    {
        final int[] pixels = new int[SPRITE_WIDTH * SPRITE_HEIGHT];
        for (int i = 0; i < pixels.length; i++)
        {
            final double x = (i % SPRITE_WIDTH + 0.5) / SPRITE_WIDTH * 2.0 - 1.0;
            final double y = (i / SPRITE_WIDTH + 0.5) / SPRITE_HEIGHT * 2.0 - 1.0;
            final double distance = x * x + y * y;
            final int color = (i % SPRITE_WIDTH * 5 & 0xFF) << 16 | (i / SPRITE_WIDTH * 2 & 0xFF) << 8 | 0x80;
            if (distance < 0.9)
            {
                pixels[i] = 0xFF000000 | color;
            }
            else if (distance < 0.97)
            {
                pixels[i] = 0x80000000 | color;
            }
        }
        return textures.create(SPRITE_WIDTH, SPRITE_HEIGHT, pixels);
    }

    /**
     * Fills the commands of the corridor, from the farthest sprite to the nearest.
     *
     * @param commands The commands, of the logical frame size.
     * @param texture The texture of the sprite.
     * @param cued {@code true} to tint and fade each sprite by its distance.
     */
    static void corridor(CommandBuffer commands, int texture, boolean cued)
    {
        for (int i = SPRITES - 1; i >= 0; i--)
        {
            final double depth = NEAREST + i * SPACING;
            final double scale = REFERENCE_DEPTH / depth;
            final double side = i % 2 == 0 ? -SIDE : SIDE;
            final double amount = cued ? Math.clamp((depth - CUE_START) / (CUE_END - CUE_START), 0.0, 1.0) : 0.0;
            final int channel = (int) Math.round(255.0 - amount * (255 - CUE_CHANNEL));
            commands.add(texture, 0, 0, SPRITE_WIDTH, SPRITE_HEIGHT)
                    .pivot(SPRITE_WIDTH / 2.0F, SPRITE_HEIGHT)
                    .position((float) (WIDTH / 2.0 + side * PIXELS_PER_METER * scale),
                              (float) (HEIGHT / 2.0 + CAMERA_HEIGHT * PIXELS_PER_METER * scale))
                    .scale((float) scale, (float) scale)
                    .tint(0xFF000000 | channel << 16 | channel << 8 | channel)
                    .alpha((float) (1.0 - amount * (1.0 - CUE_OPACITY)));
        }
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
    static double round(AwtFrame frame, CommandBuffer commands, AwtTextures textures, long[] durations)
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
    static double lowest(double[] values)
    {
        Arrays.sort(values);
        return values[0];
    }

    /**
     * Measures and reports the corridor, and asserts the budget when {@value #BUDGET_PROPERTY} is set and the classes
     * are not instrumented.
     *
     * @throws IOException If the report cannot be written.
     */
    @Test
    void testCorridor() throws IOException
    {
        final AwtTextures textures = new AwtTextures();
        final AwtFrame looped = new AwtFrame(WIDTH, HEIGHT, new AwtFilters(WIDTH, HEIGHT), new AwtShapes());
        final AwtFrame java2d = new AwtFrame(WIDTH, HEIGHT, new AwtFilters(WIDTH, HEIGHT), new AwtShapes());
        java2d.setEntryLoop(false);
        final int texture = sprite(textures);
        final CommandBuffer plain = new CommandBuffer(WIDTH, HEIGHT, SPRITES);
        final CommandBuffer cued = new CommandBuffer(WIDTH, HEIGHT, SPRITES);
        corridor(plain, texture, false);
        corridor(cued, texture, true);
        final long[] durations = new long[FRAMES];
        for (int i = 0; i < WARM_UP_ROUNDS; i++)
        {
            round(looped, plain, textures, durations);
            round(java2d, plain, textures, durations);
            round(looped, cued, textures, durations);
            round(java2d, cued, textures, durations);
        }
        final double[][] rounds = new double[4][ROUNDS];
        for (int i = 0; i < ROUNDS; i++)
        {
            rounds[0][i] = round(looped, plain, textures, durations);
            rounds[1][i] = round(java2d, plain, textures, durations);
            rounds[2][i] = round(looped, cued, textures, durations);
            rounds[3][i] = round(java2d, cued, textures, durations);
        }
        final double loop = lowest(rounds[0]) / MILLISECOND;
        final String text = new StringBuilder(512).append("## AWT scaled sprites (ADR-0253, REQ-DEPTH-005)\n\n")
                                                  .append("Median frame time of the best of ")
                                                  .append(ROUNDS)
                                                  .append(" interleaved rounds of ")
                                                  .append(FRAMES)
                                                  .append(" frames, after ")
                                                  .append(WARM_UP_ROUNDS * FRAMES)
                                                  .append(" warm-up frames; ")
                                                  .append(SPRITES)
                                                  .append(" sprites of 48 x 96 pixels spread in depth in a ")
                                                  .append("corridor, frame of 640 x 360. Budget: ")
                                                  .append(BUDGET)
                                                  .append(" ms for the loop without tint. Coverage instrumentation: ")
                                                  .append(isInstrumented() ? "on, the budget is not asserted" : "off")
                                                  .append(".\n\n")
                                                  .append("| Sprites | Loop (ms) | Java2D (ms) ")
                                                  .append("| Loop with a depth cue (ms) | Java2D with a depth cue (ms) |\n")
                                                  .append("|---|---|---|---|---|\n")
                                                  .append(String.format(Locale.ROOT,
                                                                        "| %d | %.3f | %.3f | %.3f | %.3f |%n",
                                                                        Integer.valueOf(SPRITES),
                                                                        Double.valueOf(loop),
                                                                        Double.valueOf(lowest(rounds[1]) / MILLISECOND),
                                                                        Double.valueOf(lowest(rounds[2]) / MILLISECOND),
                                                                        Double.valueOf(lowest(rounds[3]) / MILLISECOND)))
                                                  .toString();
        final Path path = Path.of(REPORT);
        Files.createDirectories(path.getParent());
        Files.writeString(path, text, StandardCharsets.UTF_8);
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        log.log(LogLevel.INFO, text);

        assertTrue(text.contains("| " + SPRITES + " |"));
        if (Boolean.getBoolean(BUDGET_PROPERTY) && !isInstrumented())
        {
            assertTrue(loop <= BUDGET, () -> "200 scaled sprites cost more than their budget:\n" + text);
        }
    }
}
