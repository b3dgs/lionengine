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
package com.b3dgs.lionengine.scenery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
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
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * The wall-clock benchmark of {@link DepthLayer#render(CommandBuffer)} (REQ-DEPTH-002, ADR-0079, ADR-0250, ADR-0252):
 * the median time to project, cull, sort and write 2,000 objects that are all drawn, in a frame of 640 by 360 pixels,
 * in three cases. Steady: the objects do not move and the camera does, so the order is kept. Moving: every object
 * comes nearer at its own speed and goes back to the far end once it reaches the near one, so the order changes a
 * little at each frame. Reshuffled: every object takes another depth at each frame, the worst case of the sort.
 *
 * <p>
 * Tagged {@value #TAG}: the blocking build leaves it out; the {@code benchmark} profile runs it. The results are
 * written to the build output and to {@value #REPORT}; the budget of 0.5 ms (docs/testing.md, "Benchmarks with a
 * budget") is asserted for each case only when the system property {@value #BUDGET_PROPERTY} is {@code true}, which the
 * {@code benchmark} profile sets. Only the rendering is timed: moving the objects is the work of the game.
 * </p>
 */
@Tag(DepthLayerBenchmarkTest.TAG)
final class DepthLayerBenchmarkTest
{
    /** The JUnit tag of the benchmarks. */
    static final String TAG = "benchmark";
    /** The system property enabling the budget assertion. */
    static final String BUDGET_PROPERTY = "lionengine.benchmark.budget";
    /** The report file, relative to the module directory. */
    static final String REPORT = "target/benchmark-reports/depth-layer.md";
    /** The budget of a median rendering of 2,000 objects, in nanoseconds (0.5 ms, REQ-DEPTH-002). */
    private static final double BUDGET = 500_000.0;
    /** Key of the image: 16 by 32 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("images/pillar.png");
    /** Width of the frame. */
    private static final int WIDTH = 640;
    /** Height of the frame. */
    private static final int HEIGHT = 360;
    /** Width of the view in meters: 16 pixels per meter, the reference depth at 40 m. */
    private static final double VIEW = 40.0;
    /** Objects of the layer. */
    private static final int OBJECTS = 2000;
    /** Depth of the nearest object in meters: the reference depth, where every object of the row is in the frame. */
    private static final double NEAREST = 40.0;
    /** Depth between two objects in meters: the farthest object is at 1,039.5 m, under the far limit. */
    private static final double SPACING = 0.5;
    /** Warm-up frames. */
    private static final int WARMUP = 3000;
    /** Measured frames. */
    private static final int FRAMES = 5000;
    /** Nanoseconds per microsecond. */
    private static final double MICROS = 1000.0;
    /** Multiplier of the pseudo-random sequence of the reshuffled case (Knuth, MMIX). */
    private static final long MULTIPLIER = 6_364_136_223_846_793_005L;
    /** Increment of the pseudo-random sequence. */
    private static final long INCREMENT = 1_442_695_040_888_963_407L;
    /** End of a row of the report. */
    private static final String ROW = " |\n| ";

    /** The layer. */
    private DepthLayer layer;
    /** The handles of the objects. */
    private int[] handles;
    /** The state of the pseudo-random sequence. */
    private long seed = 1L;

    /**
     * Creates the test.
     */
    DepthLayerBenchmarkTest()
    {
        super();
    }

    /**
     * Measures and reports the rendering in the three cases, and asserts the budget when {@value #BUDGET_PROPERTY}
     * is set.
     *
     * @throws IOException If the report cannot be written.
     */
    @Test
    void testRender() throws IOException
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(16, 32, new int[16 * 32]).write());
        final ImageCache cache = new ImageCache(new Resources(provider), new RecordingBackend());
        final Image image = cache.load(IMAGE);
        final Sprite sprite = new Sprite(image);
        final Projection projection = new Projection(WIDTH, HEIGHT, VIEW);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, OBJECTS);
        layer = new DepthLayer(projection, OBJECTS);
        handles = new int[OBJECTS];
        for (int i = 0; i < OBJECTS; i++)
        {
            handles[i] = layer.add(sprite, x(i), 0.0, NEAREST + i * SPACING);
        }

        final double steady = median(commands, frame -> projection.setCamera(frame % 8 * 0.125, 0.0, 0.0));
        projection.setCamera(0.0, 0.0, 0.0);
        final double moving = median(commands, frame -> approach());
        final double reshuffled = median(commands, frame -> reshuffle());

        final String text = new StringBuilder(512).append("## Depth layer rendering (REQ-DEPTH-002, ADR-0252)\n\n")
                                                  .append("JVM ")
                                                  .append(Runtime.version())
                                                  .append("; ")
                                                  .append(WARMUP)
                                                  .append(" warm-up and ")
                                                  .append(FRAMES)
                                                  .append(" measured frames per case; ")
                                                  .append(OBJECTS)
                                                  .append(" objects, all drawn, in a frame of 640 × 360 pixels;")
                                                  .append(" budget of the median: 500 µs.\n\n")
                                                  .append("| Case | Median (µs) |\n|---|---|\n")
                                                  .append("| Steady (order kept) | ")
                                                  .append(format(steady / MICROS))
                                                  .append(ROW)
                                                  .append("Moving (order nearly kept) | ")
                                                  .append(format(moving / MICROS))
                                                  .append(ROW)
                                                  .append("Reshuffled (every depth changed) | ")
                                                  .append(format(reshuffled / MICROS))
                                                  .append(" |\n")
                                                  .toString();
        final Path path = Path.of(REPORT);
        Files.createDirectories(path.getParent());
        Files.writeString(path, text, StandardCharsets.UTF_8);
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        log.log(LogLevel.INFO, text);

        assertEquals(OBJECTS, layer.getDrawn());
        image.release();
        if (Boolean.getBoolean(BUDGET_PROPERTY))
        {
            assertTrue(steady <= BUDGET, () -> "Median steady rendering: " + steady + " ns");
            assertTrue(moving <= BUDGET, () -> "Median moving rendering: " + moving + " ns");
            assertTrue(reshuffled <= BUDGET, () -> "Median reshuffled rendering: " + reshuffled + " ns");
        }
    }

    /**
     * Returns the world X of an object: spread over 36 m about the axis, so that the whole row is in the frame from
     * the reference depth on.
     *
     * @param index The index of the object.
     * @return The world X in meters.
     */
    private static double x(int index)
    {
        return (index * 37 % 41 - 20) * 0.9;
    }

    /**
     * Moves every object nearer, each at its own speed, back to the far end once it passes the nearest depth.
     */
    private void approach()
    {
        for (int i = 0; i < OBJECTS; i++)
        {
            final int handle = handles[i];
            double z = layer.getZ(handle) - 0.01 - i % 7 * 0.01;
            if (z < NEAREST)
            {
                z += OBJECTS * SPACING;
            }
            layer.setPosition(handle, layer.getX(handle), 0.0, z);
        }
    }

    /**
     * Gives every object another depth, from a pseudo-random sequence.
     */
    private void reshuffle()
    {
        for (int i = 0; i < OBJECTS; i++)
        {
            seed = seed * MULTIPLIER + INCREMENT;
            final int handle = handles[i];
            layer.setPosition(handle, layer.getX(handle), 0.0, NEAREST + (seed >>> 33) % OBJECTS * SPACING);
        }
    }

    /**
     * Renders the frames and returns the median rendering time; what a frame changes before its rendering is not
     * timed. Every object must be drawn at every measured frame, so that no case times objects left out.
     *
     * @param commands The command buffer.
     * @param change The change of a frame, given its index, applied before its rendering.
     * @return The median rendering time in nanoseconds.
     */
    private double median(CommandBuffer commands, IntConsumer change)
    {
        for (int f = 0; f < WARMUP; f++)
        {
            change.accept(f);
            commands.clear();
            layer.render(commands);
        }
        final long[] durations = new long[FRAMES];
        long drawn = 0L;
        for (int f = 0; f < FRAMES; f++)
        {
            change.accept(f);
            commands.clear();
            final long start = System.nanoTime();
            layer.render(commands);
            durations[f] = System.nanoTime() - start;
            drawn += layer.getDrawn();
        }
        assertEquals((long) OBJECTS * FRAMES, drawn, "Every object is drawn at every measured frame");
        Arrays.sort(durations);
        return (durations[FRAMES / 2 - 1] + durations[FRAMES / 2]) / 2.0;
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
