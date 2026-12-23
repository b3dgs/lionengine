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
package com.b3dgs.lionengine.examples.floor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.scenery.PerspectiveLayer;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordedLineTable;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link PerspectiveFloorExample}: the entries of a frame in layer order and their line tables against the
 * model of the rows (perspective-floor.md), the keys and their limits, the drift, the values drawn, the release of the
 * textures, and, through the AWT renderer on a headless platform, the pixels of the floor (no jump in both directions,
 * the frame after the loop distance), then the absence of allocation (REQ-FLOOR-001, REQ-FLOOR-002, REQ-FLOOR-003,
 * REQ-DOC-001, ADR-0256, ADR-0289, ADR-0297).
 */
final class PerspectiveFloorExampleTest
{
    /** Width of the frame. */
    private static final int WIDTH = PerspectiveFloorExample.WIDTH;
    /** Height of the frame. */
    private static final int HEIGHT = PerspectiveFloorExample.HEIGHT;
    /** Step, a power of two so that the sums are exact: 64 steps make one second. */
    private static final double STEP = 1.0 / 64.0;
    /** Steps in one second. */
    private static final int SECOND = 64;
    /** Width of the images of the planes, in texels. */
    private static final int TEXELS = 256;
    /** Rows of the planes. */
    private static final int ROWS = 96;
    /** Positions of the period of a row, in 1/4096 of a texel. */
    private static final long PERIOD = (long) TEXELS * LineTable.ONE;
    /** Number of entries of the mountains at least: 640 pixels over an image 256 pixels wide. */
    private static final int MOUNTAINS_MIN = 3;
    /** Steps of a walk in the pixels of the floor. */
    private static final int WALK = 300;
    /** Rows of the floor read in the frames: the near edge, the middle and the far edge. */
    private static final int[] SAMPLES =
    {
        ROWS - 1, ROWS / 2, 0
    };
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 512L;
    /** Tolerance of a value moved by steps. */
    private static final double TOLERANCE = 1.0e-9;
    /** Step of 1/60 s, the step of a launcher. */
    private static final double STEP_60 = 1.0 / 60.0;
    /** Steps in one minute at {@link #STEP_60}. */
    private static final int MINUTE = 3600;
    /** Steps a key is held once the phase is built up. */
    private static final int HELD = 30;
    /** Times the motion of a step without key a step with a key may move a row. */
    private static final long LIMIT = 4L;
    /** Steps played after a frame to observe the speed of the planes. */
    private static final int SPEED_STEPS = 5;
    /** Width of the image of the mountains, in pixels. */
    private static final int MOUNTAINS_WIDTH = 256;
    /** Scroll of a step of half a second by itself, in pixels. */
    private static final double AUTO_STEP = PerspectiveFloorExample.AUTO_SPEED / 2.0;

    /**
     * Returns the column a pixel of the floor holds in the low bits of its channels.
     *
     * @param pixel The pixel, packed ARGB.
     * @return The column of the texel.
     */
    private static int column(int pixel)
    {
        return pixel >> 16 & 7 | (pixel >> 8 & 7) << 3 | (pixel & 3) << 6;
    }

    /**
     * Returns the scale of a row by the model of the page.
     *
     * @param top The scale of the far edge.
     * @param bottom The scale of the near edge.
     * @param row The row of the plane.
     * @return The scale.
     */
    private static double scale(double top, double bottom, int row)
    {
        return top + (bottom - top) * (row + 0.5) / ROWS;
    }

    /**
     * Wraps a value into a period.
     *
     * @param value The value.
     * @param period The period, positive.
     * @return The value in {@code [0, period)}.
     */
    private static double wrap(double value, double period)
    {
        return value - period * Math.floor(value / period);
    }

    /**
     * Returns the start of a row by the formula of the page, {@code u = ((0.5 - cx) / scale + phase) mod W} with
     * {@code phase = frac((scroll * near) / (W * bottom)) * W}, in 1/4096 of a texel.
     *
     * @param top The scale of the far edge.
     * @param bottom The scale of the near edge.
     * @param near The speed of the near edge.
     * @param scroll The scroll given to the plane.
     * @param row The row of the plane.
     * @return The start.
     */
    private static long formula(double top, double bottom, double near, double scroll, int row)
    {
        final double phase = wrap(scroll * near, TEXELS * bottom) / bottom;
        final double first = wrap((0.5 - WIDTH / 2.0) / scale(top, bottom, row) + phase, TEXELS);
        return (long) Math.floor(first * LineTable.ONE);
    }

    /**
     * Writes a value as the values do: the label and the value with two decimals, rounded half up.
     *
     * @param label The label.
     * @param value The value, positive and exact in binary.
     * @return The text.
     */
    private static String text(String label, double value)
    {
        return label + new BigDecimal(value).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /**
     * Returns the distance of two positions on the period of a row.
     *
     * @param first The first position.
     * @param second The second position.
     * @return The distance, in 1/4096 of a texel.
     */
    private static long distance(long first, long second)
    {
        final long difference = Math.floorMod(first - second, PERIOD);
        return Math.min(difference, PERIOD - difference);
    }

    /**
     * Creates the AWT renderer on a headless platform, as the desktop launcher wires it.
     *
     * @return The renderer.
     */
    private static AwtRenderBackend awt()
    {
        final HeadlessPlatform platform = new HeadlessPlatform(WIDTH,
                                                               HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.FIT,
                                                                                  Collections.emptyList()),
                                                               new Log().getSink());
        final Canvas canvas = new Canvas();
        platform.setCapability(AwtSurface.class, () -> canvas);
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        platform.attach(backend);
        return backend;
    }

    /** The backend that records the textures and the frames. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The input state. */
    private final InputState input = new InputState(FloorKeys.createBindings());
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, PerspectiveFloorDesktop.COMMANDS);
    /** The image cache of the example and of the models. */
    private ImageCache cache;
    /** The font. */
    private FloorFont font;
    /** The example. */
    private PerspectiveFloorExample example;
    /** Number checked, so that the frames are used. */
    private long sink;

    /**
     * Creates the test.
     */
    PerspectiveFloorExampleTest()
    {
        super();
    }

    /**
     * Creates the example over the packaged images and the font of the launchers.
     */
    @BeforeEach
    void prepare()
    {
        font = FloorFont.load(backend);
        cache = FloorArt.createCache(backend);
        example = new PerspectiveFloorExample(cache, font.font());
    }

    /**
     * Releases the example, closed a second time if the test closed it already (each image releases once), then the
     * font.
     */
    @AfterEach
    void release()
    {
        example.close();
        font.release();
    }

    /**
     * Runs steps with the keys as they are.
     *
     * @param steps The number of steps.
     */
    private void run(int steps)
    {
        run(steps, STEP);
    }

    /**
     * Runs steps of a given length with the keys as they are.
     *
     * @param steps The number of steps.
     * @param step The step, in seconds.
     */
    private void run(int steps, double step)
    {
        for (int i = 0; i < steps; i++)
        {
            input.advance();
            example.update(input, step);
        }
    }

    /**
     * Stops the drift of the clouds, so that the ceiling is a function of the scroll alone.
     */
    private void still()
    {
        example.getCeiling().setDrift(0.0);
    }

    /**
     * Renders and presents a frame at the end of the last step, and returns its entries.
     *
     * @return The entries of the frame, in presentation order.
     */
    private List<RecordedCommand> present()
    {
        return present(1.0);
    }

    /**
     * Renders and presents a frame at a part of the last step, and returns its entries.
     *
     * @param alpha The interpolation factor.
     * @return The entries of the frame, in presentation order.
     */
    private List<RecordedCommand> present(double alpha)
    {
        commands.clear();
        example.render(commands, alpha);
        backend.present(commands);
        return backend.getLastFrame();
    }

    /**
     * Returns the entry of the floor of a frame.
     *
     * @param frame The frame.
     * @return The entry, the last before the texts.
     */
    private RecordedCommand floorEntry(List<RecordedCommand> frame)
    {
        return frame.get(frame.size() - 1 - glyphs());
    }

    /**
     * Counts the rows of a plane of a frame whose start or step differs from the model: a fresh layer over the same
     * image given the scales, the factor and the scroll, and, for the near, middle and far rows, the formula of the
     * page.
     *
     * @param entry The entry of the plane.
     * @param ceiling {@code true} for the ceiling.
     * @param top The scale of the far edge the plane must show.
     * @param bottom The scale of the near edge the plane must show.
     * @param near The speed of the near edge the plane must show.
     * @param scroll The scroll the scene gives the plane.
     * @return The number of differences.
     */
    private int differing(RecordedCommand entry,
                          boolean ceiling,
                          double top,
                          double bottom,
                          double near,
                          double scroll)
    {
        final Image image = cache.load(ceiling ? FloorArt.CLOUDS : FloorArt.FLOOR);
        final PerspectiveLayer model = new PerspectiveLayer(image);
        model.setOrientation(ceiling ? PerspectiveLayer.Orientation.CEILING : PerspectiveLayer.Orientation.FLOOR);
        model.setScale(top, bottom);
        model.setFactor(near, 0.0);
        model.render(new CommandBuffer(WIDTH, HEIGHT, PerspectiveFloorDesktop.COMMANDS), scroll, 0.0, WIDTH, HEIGHT);
        image.release();
        final RecordedLineTable table = entry.getLineTable();
        int different = 0;
        for (int row = 0; row < ROWS; row++)
        {
            final int line = ceiling ? ROWS - 1 - row : row;
            if (distance(table.getStart(line), model.getRowStart(row)) > 1L
                || table.getStep(line) != model.getRowStep(row))
            {
                different++;
            }
        }
        for (final int row : SAMPLES)
        {
            final int line = ceiling ? ROWS - 1 - row : row;
            different += distance(table.getStart(line), formula(top, bottom, near, scroll, row)) > 1L ? 1 : 0;
        }
        return different;
    }

    /**
     * Counts the rows of a plane of a frame whose step differs from the model: a fresh layer over the same image given
     * the scales (the steps depend on neither the scroll nor the offset the layer keeps), and, for the near, middle
     * and far rows, {@code round(4096 / scale)} with the scale of the page.
     *
     * @param entry The entry of the plane.
     * @param ceiling {@code true} for the ceiling.
     * @param top The scale of the far edge the plane must show.
     * @param bottom The scale of the near edge the plane must show.
     * @return The number of differences.
     */
    private int stepsDiffering(RecordedCommand entry, boolean ceiling, double top, double bottom)
    {
        final Image image = cache.load(ceiling ? FloorArt.CLOUDS : FloorArt.FLOOR);
        final PerspectiveLayer model = new PerspectiveLayer(image);
        model.setOrientation(ceiling ? PerspectiveLayer.Orientation.CEILING : PerspectiveLayer.Orientation.FLOOR);
        model.setScale(top, bottom);
        model.render(new CommandBuffer(WIDTH, HEIGHT, PerspectiveFloorDesktop.COMMANDS), 0.0, 0.0, WIDTH, HEIGHT);
        image.release();
        final RecordedLineTable table = entry.getLineTable();
        int different = 0;
        for (int row = 0; row < ROWS; row++)
        {
            final int line = ceiling ? ROWS - 1 - row : row;
            different += table.getStep(line) == model.getRowStep(row) ? 0 : 1;
        }
        for (final int row : SAMPLES)
        {
            final int line = ceiling ? ROWS - 1 - row : row;
            different += table.getStep(line) == (int) Math.round(LineTable.ONE / scale(top, bottom, row)) ? 0 : 1;
        }
        return different;
    }

    /**
     * Returns the start of every line of an entry.
     *
     * @param entry The entry of a plane.
     * @return The starts, in 1/4096 of a texel, copied (the table of a layer is rewritten by its next render).
     */
    private static long[] allStarts(RecordedCommand entry)
    {
        final long[] starts = new long[ROWS];
        for (int line = 0; line < ROWS; line++)
        {
            starts[line] = entry.getLineTable().getStart(line);
        }
        return starts;
    }

    /**
     * Releases the keys that change a value, so that the scene scrolls by itself.
     */
    private void releaseValueKeys()
    {
        input.release(Key.Q);
        input.release(Key.W);
        input.release(Key.A);
        input.release(Key.S);
        input.release(Key.Z);
        input.release(Key.X);
    }

    /**
     * Checks that both planes of a frame show the values of the scene, where the layers keep an offset (the near scale
     * or the near factor changed at a scroll): the values are those expected, the step of every row is the model's
     * (and the formula's for the near, middle and far rows), and the speed of the planes is the expected one. The
     * speed is observed by releasing the keys of the values, playing {@link #SPEED_STEPS} more steps and rendering a
     * frame again: the start of every row of both planes moved by the scroll played times the speed of the near edge
     * over its scale. The ceiling must not drift (see {@link #still()}).
     *
     * @param frame The frame, rendered at the end of the last step.
     * @param top The scale of the far edge expected.
     * @param bottom The scale of the near edge expected.
     * @param near The speed of the near edge expected.
     */
    private void checkPlanes(List<RecordedCommand> frame, double top, double bottom, double near)
    {
        checkValues(top, bottom, near);
        assertEquals(0, stepsDiffering(frame.get(0), true, top, bottom));
        assertEquals(0, stepsDiffering(floorEntry(frame), false, top, bottom));
        final long[] ceilingBefore = allStarts(frame.get(0));
        final long[] floorBefore = allStarts(floorEntry(frame));
        final double scrollBefore = example.getScroll();

        releaseValueKeys();
        run(SPEED_STEPS);
        final List<RecordedCommand> after = present();
        final long moved = Math.round((example.getScroll() - scrollBefore) * near / bottom * LineTable.ONE);

        assertEquals(0, notMoved(ceilingBefore, allStarts(after.get(0)), moved));
        assertEquals(0, notMoved(floorBefore, allStarts(floorEntry(after)), moved));
    }

    /**
     * Checks that both planes of a frame show the values of the scene, where the layers keep no offset (the near scale
     * and the near factor never changed, only the far scale did): the values are those expected, and the tables those
     * of a fresh model given them and the scroll of the scene. The ceiling must not drift (see {@link #still()}).
     *
     * @param frame The frame, rendered at the end of the last step.
     * @param top The scale of the far edge expected.
     * @param bottom The scale of the near edge expected.
     * @param near The speed of the near edge expected.
     */
    private void checkPlain(List<RecordedCommand> frame, double top, double bottom, double near)
    {
        final double scroll = example.getScroll();

        checkValues(top, bottom, near);
        assertEquals(0, differing(frame.get(0), true, top, bottom, near, scroll));
        assertEquals(0, differing(floorEntry(frame), false, top, bottom, near, scroll));
    }

    /**
     * Checks the three values of the scene.
     *
     * @param top The scale of the far edge expected.
     * @param bottom The scale of the near edge expected.
     * @param near The speed of the near edge expected.
     */
    private void checkValues(double top, double bottom, double near)
    {
        assertEquals(top, example.getValues().getTop(), TOLERANCE);
        assertEquals(bottom, example.getValues().getBottom(), TOLERANCE);
        assertEquals(near, example.getValues().getNear(), TOLERANCE);
    }

    /**
     * Counts the rows of a plane of a frame that differ from a fresh model given the values of the scene and the plain
     * scroll: where a near scale or near factor changed at a scroll, a plane that keeps its place differs from it on
     * the rows, as one given the values with the plain setters would not.
     *
     * @param frame The frame, rendered at the end of the last step.
     * @param ceiling {@code true} for the ceiling, {@code false} for the floor.
     * @return The number of differences.
     */
    private int plainDiffering(List<RecordedCommand> frame, boolean ceiling)
    {
        final FloorValues values = example.getValues();
        return differing(ceiling ? frame.get(0) : floorEntry(frame),
                         ceiling,
                         values.getTop(),
                         values.getBottom(),
                         values.getNear(),
                         example.getScroll());
    }

    /**
     * Counts the mountains of a frame that are not where the scroll puts them: the first entry at the left of the
     * frame, at {@code floor(-position * 0.5)} modulo the width of the image, then one each width.
     *
     * @param frame The frame.
     * @param position The scroll of the frame.
     * @return The number of differences.
     */
    private int wrongMountains(List<RecordedCommand> frame, double position)
    {
        final int count = frame.size() - 2 - glyphs();
        final int left = (int) Math.floor(-position * PerspectiveFloorExample.MOUNTAINS_FACTOR);
        final float first = frame.get(1).getX();
        int different = first <= 0.0F && first > (float) -MOUNTAINS_WIDTH
                        && Math.floorMod((int) first, MOUNTAINS_WIDTH) == Math.floorMod(left, MOUNTAINS_WIDTH) ? 0 : 1;
        for (int i = 0; i < count; i++)
        {
            different += frame.get(1 + i).getX() == first + (float) (i * MOUNTAINS_WIDTH) ? 0 : 1;
        }
        return different;
    }

    /**
     * Returns the starts of the near, middle and far lines of an entry.
     *
     * @param entry The entry of a plane.
     * @return The starts, in 1/4096 of a texel, in the order of {@link #SAMPLES} (as lines of the floor).
     */
    private static long[] starts(RecordedCommand entry)
    {
        final long[] starts = new long[SAMPLES.length];
        for (int i = 0; i < SAMPLES.length; i++)
        {
            starts[i] = entry.getLineTable().getStart(SAMPLES[i]);
        }
        return starts;
    }

    /**
     * Counts the sampled lines that did not move by a number of texels between two frames.
     *
     * @param before The starts before.
     * @param after The starts after.
     * @param moved The expected move, in 1/4096 of a texel.
     * @return The number of lines that moved otherwise.
     */
    private static int notMoved(long[] before, long[] after, long moved)
    {
        int different = 0;
        for (int i = 0; i < before.length; i++)
        {
            different += distance(after[i] - before[i], moved) > 1L ? 1 : 0;
        }
        return different;
    }

    /**
     * Checks the table of a plane in the last frame against the model of the page: one line per row, the step of a
     * row {@code round(4096 / scale)}, the scale from the values.
     *
     * @param entry The entry of the plane.
     * @param ceiling {@code true} for the ceiling, whose line {@code j} shows the row {@code 95 - j}.
     */
    private void checkTable(RecordedCommand entry, boolean ceiling)
    {
        final RecordedLineTable table = entry.getLineTable();
        final PerspectiveLayer layer = ceiling ? example.getCeiling() : example.getFloor();
        final FloorValues values = example.getValues();
        assertEquals(ROWS, table.getLineCount());
        assertEquals(WIDTH, entry.getLineWidth());
        int different = 0;
        for (int row = 0; row < ROWS; row++)
        {
            final int line = ceiling ? ROWS - 1 - row : row;
            final double scale = scale(values.getTop(), values.getBottom(), row);
            if (table.getSourceRow(line) != row || table.getStep(line) != (int) Math.round(LineTable.ONE / scale)
                || table.getStart(line) != layer.getRowStart(row)
                || Math.abs(layer.getRowScale(row) - scale) > TOLERANCE)
            {
                different++;
            }
        }
        assertEquals(0, different);
    }

    /**
     * The frame holds, in layer order, the ceiling, the mountains, the floor and the texts, the planes through the
     * tables of their rows, the mountains and the texts as ordinary entries; closing releases every texture.
     */
    @Test
    void testFrame()
    {
        final List<RecordedCommand> frame = present();

        final RecordedCommand ceiling = frame.get(0);
        final RecordedCommand floor = frame.get(frame.size() - 1 - glyphs());
        assertEquals(PerspectiveFloorExample.CEILING_LAYER, ceiling.getLayer());
        assertNotNull(ceiling.getLineTable());
        assertEquals(0.0F, ceiling.getY());
        assertEquals(PerspectiveFloorExample.FLOOR_LAYER, floor.getLayer());
        assertNotNull(floor.getLineTable());
        assertEquals((float) PerspectiveFloorExample.FLOOR_TOP, floor.getY());
        for (int i = 1; i < frame.size() - 1 - glyphs(); i++)
        {
            assertEquals(PerspectiveFloorExample.MOUNTAINS_LAYER, frame.get(i).getLayer());
            assertNull(frame.get(i).getLineTable());
            assertEquals((float) PerspectiveFloorExample.MOUNTAINS_TOP, frame.get(i).getY());
        }
        assertTrue(frame.size() - 2 - glyphs() >= MOUNTAINS_MIN);
        for (int i = frame.size() - glyphs(); i < frame.size(); i++)
        {
            assertEquals(PerspectiveFloorExample.TEXT_LAYER, frame.get(i).getLayer());
            assertNull(frame.get(i).getLineTable());
        }
        checkTable(ceiling, true);
        checkTable(floor, false);

        example.close();

        assertFalse(backend.isAlive(ceiling.getTexture()));
        assertFalse(backend.isAlive(floor.getTexture()));
        assertFalse(backend.isAlive(frame.get(1).getTexture()));
        assertTrue(backend.isAlive(frame.get(frame.size() - 1).getTexture()));
    }

    /**
     * Returns the number of glyphs drawn in a frame: the characters of the four lines that are not spaces.
     *
     * @return The number of text entries.
     */
    private int glyphs()
    {
        final FloorValues values = example.getValues();
        int count = 0;
        for (final CharSequence text : new CharSequence[]
        {
            values.getTopText(), values.getBottomText(), values.getNearText(), PerspectiveFloorExample.HELP
        })
        {
            for (int i = 0; i < text.length(); i++)
            {
                count += text.charAt(i) == ' ' ? 0 : 1;
            }
        }
        return count;
    }

    /**
     * Holds {@code W} for a second: the scale of the far edge goes up by one, the table of the floor and of the ceiling
     * follow at the next frame, and the scale stays under the near one; {@code Q} brings it down to its lower limit.
     */
    @Test
    void testTop()
    {
        input.press(Key.W);
        run(SECOND);
        final List<RecordedCommand> frame = present();

        assertEquals(FloorValues.START_TOP + FloorValues.SCALE_RATE, example.getValues().getTop(), TOLERANCE);
        assertEquals("SCALE TOP 1.50", example.getValues().getTopText().toString());
        checkTable(frame.get(0), true);
        checkTable(frame.get(frame.size() - 1 - glyphs()), false);

        run(SECOND);
        assertEquals(FloorValues.START_BOTTOM, example.getValues().getTop(), TOLERANCE);
        input.release(Key.W);
        input.press(Key.Q);
        run(4 * SECOND);
        checkTable(present().get(0), true);

        assertEquals(FloorValues.MIN_SCALE, example.getValues().getTop(), TOLERANCE);
        assertEquals("SCALE TOP 0.50", example.getValues().getTopText().toString());
    }

    /**
     * Holds {@code S} then {@code A}: the scale of the near edge goes up to its limit, then down to the lowest scale,
     * the far scale following it down so that it never passes it; the tables follow.
     */
    @Test
    void testBottom()
    {
        input.press(Key.S);
        run(4 * SECOND);
        final List<RecordedCommand> frame = present();

        assertEquals(FloorValues.MAX_SCALE, example.getValues().getBottom(), TOLERANCE);
        assertEquals("SCALE BOTTOM 4.00", example.getValues().getBottomText().toString());
        checkTable(frame.get(0), true);
        checkTable(frame.get(frame.size() - 1 - glyphs()), false);

        input.release(Key.S);
        input.press(Key.W);
        run(4 * SECOND);
        input.release(Key.W);
        input.press(Key.A);
        run(8 * SECOND);
        final List<RecordedCommand> flat = present();

        assertEquals(FloorValues.MIN_SCALE, example.getValues().getBottom(), TOLERANCE);
        assertEquals(FloorValues.MIN_SCALE, example.getValues().getTop(), TOLERANCE);
        checkTable(flat.get(0), true);
        checkTable(flat.get(flat.size() - 1 - glyphs()), false);
        assertEquals(LineTable.ONE * 2, flat.get(0).getLineTable().getStep(0));
    }

    /**
     * Holds {@code X} then {@code Z}: the speed of the near edge goes up and down to its limits and is drawn.
     */
    @Test
    void testNear()
    {
        input.press(Key.X);
        run(SECOND / 2);

        assertEquals(FloorValues.START_NEAR + FloorValues.NEAR_RATE / 2.0, example.getValues().getNear(), TOLERANCE);
        assertEquals("NEAR FACTOR 1.50", example.getValues().getNearText().toString());

        run(8 * SECOND);

        assertEquals(FloorValues.MAX_NEAR, example.getValues().getNear(), TOLERANCE);
        input.release(Key.X);
        input.press(Key.Z);
        run(8 * SECOND);

        assertEquals(FloorValues.MIN_NEAR, example.getValues().getNear(), TOLERANCE);
        assertEquals("NEAR FACTOR 0.25", example.getValues().getNearText().toString());
    }

    /**
     * The clouds drift by themselves: with the scroll not followed, the start of every row of the ceiling moves by the
     * same part of a texel at each step, the drift over the scale of the near edge, to the right.
     */
    @Test
    void testDrift()
    {
        example.getCeiling().setFactor(0.0, 0.0);
        present();
        final int first = example.getCeiling().getRowStart(0);
        final int last = example.getCeiling().getRowStart(ROWS - 1);

        run(1);
        present();

        final long texel = (long) (PerspectiveFloorExample.DRIFT / FloorValues.START_BOTTOM * LineTable.ONE / SECOND);
        assertTrue(distance((long) example.getCeiling().getRowStart(0) - first, -texel) <= 1L);
        assertTrue(distance((long) example.getCeiling().getRowStart(ROWS - 1) - last, -texel) <= 1L);
    }

    /**
     * The values drawn are the current ones: after a change, the entries of the texts are those of the four lines
     * drawn by the font.
     */
    @Test
    void testValuesDrawn()
    {
        input.press(Key.W);
        input.press(Key.X);
        run(SECOND / 4);
        final List<RecordedCommand> frame = present();
        final CommandBuffer expected = new CommandBuffer(WIDTH, HEIGHT, PerspectiveFloorDesktop.COMMANDS);
        final String[] lines =
        {
            "SCALE TOP 0.75", "SCALE BOTTOM 2.00", "NEAR FACTOR 1.25", PerspectiveFloorExample.HELP
        };
        final int lineStep = font.font().getLineHeight() * PerspectiveFloorExample.TEXT_SCALE;
        for (int line = 0; line < lines.length; line++)
        {
            final int top = PerspectiveFloorExample.MOUNTAINS_TOP + PerspectiveFloorExample.TEXT_MARGIN;
            font.font()
                .draw(expected,
                      lines[line],
                      PerspectiveFloorExample.TEXT_MARGIN,
                      top + line * lineStep,
                      new TextStyle().scale(PerspectiveFloorExample.TEXT_SCALE).layer(PerspectiveFloorExample.TEXT_LAYER));
        }
        backend.present(expected);
        final List<RecordedCommand> drawn = backend.getLastFrame();

        assertEquals("SCALE TOP 0.75", example.getValues().getTopText().toString());
        assertEquals(drawn.size(), glyphs());
        for (int i = 0; i < drawn.size(); i++)
        {
            final RecordedCommand entry = frame.get(frame.size() - drawn.size() + i);
            assertEquals(drawn.get(i).getSourceX(), entry.getSourceX());
            assertEquals(drawn.get(i).getSourceY(), entry.getSourceY());
            assertEquals(drawn.get(i).getX(), entry.getX());
            assertEquals(drawn.get(i).getY(), entry.getY());
        }
    }

    /**
     * Holds {@code X} then {@code Z}: at each stop both planes show the new factor with the steps of the model and
     * move at the speed it gives, and differ on their rows from a fresh model at the plain scroll, as the planes of
     * the plain setters would not (the layers keep their place at the scroll of the change).
     */
    @Test
    void testNearReachesPlanes()
    {
        still();
        input.press(Key.X);
        run(SECOND / 2);
        final List<RecordedCommand> frame = present();
        assertNotEquals(0, plainDiffering(frame, true));
        assertNotEquals(0, plainDiffering(frame, false));
        checkPlanes(frame, FloorValues.START_TOP, FloorValues.START_BOTTOM, 1.5);

        input.press(Key.Z);
        run(SECOND);
        final List<RecordedCommand> second = present();
        assertNotEquals(0, plainDiffering(second, true));
        assertNotEquals(0, plainDiffering(second, false));
        checkPlanes(second, FloorValues.START_TOP, FloorValues.START_BOTTOM, 0.5);
    }

    /**
     * Holds {@code W} then {@code Q}: the far scale does not enter the phase, so both planes show the far scale the
     * keys give exactly as a fresh model at the plain scroll does.
     */
    @Test
    void testTopReachesPlanes()
    {
        still();
        input.press(Key.W);
        run(SECOND / 2);
        checkPlain(present(), 1.0, FloorValues.START_BOTTOM, FloorValues.START_NEAR);

        input.release(Key.W);
        input.press(Key.Q);
        run(SECOND / 4);
        checkPlain(present(), 0.75, FloorValues.START_BOTTOM, FloorValues.START_NEAR);
    }

    /**
     * Holds {@code S} then {@code A}: both planes show the near scale the keys give with the steps of the model and
     * the speed it gives, and differ on their rows from a fresh model at the plain scroll (the layers keep their
     * phase).
     */
    @Test
    void testBottomReachesPlanes()
    {
        still();
        input.press(Key.S);
        run(SECOND / 2);
        final List<RecordedCommand> frame = present();
        assertNotEquals(0, plainDiffering(frame, true));
        assertNotEquals(0, plainDiffering(frame, false));
        checkPlanes(frame, FloorValues.START_TOP, 2.5, FloorValues.START_NEAR);

        input.press(Key.A);
        run(SECOND);
        final List<RecordedCommand> second = present();
        assertNotEquals(0, plainDiffering(second, true));
        assertNotEquals(0, plainDiffering(second, false));
        checkPlanes(second, FloorValues.START_TOP, 1.5, FloorValues.START_NEAR);
    }

    /**
     * The floor, the ceiling and the mountains follow the scroll: ten steps later, the starts of both tables moved by
     * the scroll times the speed of the near edge over its scale, in texels, on every row, and the mountains by half
     * the scroll in pixels, one entry each width of their image.
     */
    @Test
    void testScrollFollowed()
    {
        still();
        run(SECOND);
        final List<RecordedCommand> first = present();
        final long[] ceilingBefore = starts(first.get(0));
        final long[] floorBefore = starts(floorEntry(first));
        final int mountains = first.size();
        final float x = first.get(1).getX();
        assertEquals(0, wrongMountains(first, example.getScroll()));

        run(10);
        final List<RecordedCommand> second = present();
        final long moved = (long) (10.0 * FloorValues.START_NEAR / FloorValues.START_BOTTOM * LineTable.ONE);

        assertEquals(0, notMoved(ceilingBefore, starts(second.get(0)), moved));
        assertEquals(0, notMoved(floorBefore, starts(floorEntry(second)), moved));
        assertEquals(0, wrongMountains(second, example.getScroll()));
        assertEquals(mountains, second.size());
        assertEquals(5, Math.floorMod((int) x - (int) second.get(1).getX(), MOUNTAINS_WIDTH));
    }

    /**
     * Mountains follow the scroll alone: with the floor keeping its phase (its rows differ from a fresh model at the
     * plain scroll after the near scale changed), the mountains stay where the scroll puts them.
     */
    @Test
    void testMountainsKeepScroll()
    {
        run(SECOND);
        input.press(Key.S);
        run(SECOND / 2);
        final List<RecordedCommand> frame = present();

        assertNotEquals(0, plainDiffering(frame, false));
        assertEquals(0, wrongMountains(frame, example.getScroll()));
    }

    /**
     * A frame rendered after a second step, of half a second, is drawn at the scroll of the middle of that step at
     * alpha 0.5 (tables of both planes, mountains), and at the scroll of its start, the end of the step before, at
     * alpha 0.
     */
    @Test
    void testInterpolation()
    {
        still();
        input.advance();
        example.update(input, 0.25);
        final double begin = example.getScroll();
        example.update(input, 0.5);
        final double end = example.getScroll();
        final double half = (begin + end) / 2.0;
        final List<RecordedCommand> start = present(0.0);
        final int startPlanes = differing(start.get(0), true, 0.5, 2.0, 1.0, begin)
                                + differing(floorEntry(start), false, 0.5, 2.0, 1.0, begin);
        final int startMountains = wrongMountains(start, begin);
        final List<RecordedCommand> middle = present(0.5);
        final int middlePlanes = differing(middle.get(0), true, 0.5, 2.0, 1.0, half)
                                 + differing(floorEntry(middle), false, 0.5, 2.0, 1.0, half);
        final int middleMountains = wrongMountains(middle, half);

        assertEquals(AUTO_STEP / 2.0, begin, 0.0);
        assertEquals(begin + AUTO_STEP, end, 0.0);
        assertEquals(0, startPlanes);
        assertEquals(0, startMountains);
        assertEquals(0, middlePlanes);
        assertEquals(0, middleMountains);
    }

    /**
     * Counts the steps of a key held where a value broke a rule: the far scale over the near one, or a text that is
     * not its value with two decimals.
     *
     * @param steps The number of steps.
     * @return The number of steps that broke a rule.
     */
    private int broken(int steps)
    {
        int bad = 0;
        for (int i = 0; i < steps; i++)
        {
            run(1);
            final FloorValues values = example.getValues();
            final boolean text = text(FloorValues.TOP_LABEL, values.getTop()).equals(values.getTopText().toString())
                                 && text(FloorValues.BOTTOM_LABEL, values.getBottom())
                                                                                      .equals(values.getBottomText()
                                                                                                    .toString());
            bad += values.getTop() <= values.getBottom() && text ? 0 : 1;
        }
        return bad;
    }

    /**
     * Holds {@code A} from the start values until the limit: at every step the far scale is at most the near scale and
     * the texts are the values with two decimals.
     */
    @Test
    void testNearScaleLessFromStart()
    {
        input.press(Key.A);

        assertEquals(0, broken(SECOND));
        assertEquals(0, broken(SECOND));
        assertEquals(0, broken(SECOND));
        assertEquals(FloorValues.MIN_SCALE, example.getValues().getBottom(), TOLERANCE);
        assertEquals(FloorValues.MIN_SCALE, example.getValues().getTop(), TOLERANCE);
        assertEquals("SCALE BOTTOM 0.50", example.getValues().getBottomText().toString());
    }

    /**
     * Raises the far scale to the near one, then holds {@code A}: the far scale follows the near scale down at every
     * step and its text is rewritten each time.
     */
    @Test
    void testFarScaleFollowsNearScaleDown()
    {
        input.press(Key.W);
        run(2 * SECOND);
        input.release(Key.W);
        assertEquals(FloorValues.START_BOTTOM, example.getValues().getTop(), TOLERANCE);
        assertEquals("SCALE TOP 2.00", example.getValues().getTopText().toString());

        input.press(Key.A);
        assertEquals(0, broken(SECOND / 2));
        assertEquals(1.5, example.getValues().getTop(), TOLERANCE);
        assertEquals("SCALE TOP 1.50", example.getValues().getTopText().toString());
        assertEquals(0, broken(SECOND));
        assertEquals(FloorValues.MIN_SCALE, example.getValues().getTop(), TOLERANCE);
        assertEquals("SCALE TOP 0.50", example.getValues().getTopText().toString());
    }

    /**
     * Values that are not multiples of a quarter, one step of 1/64 s at a time with {@code W}, {@code S} and
     * {@code X} held: the text is the value with two decimals, rounded half up on the hundredths, with the leading
     * zero of the hundredths under ten.
     */
    @Test
    void testTextsOfOtherValues()
    {
        input.press(Key.W);
        input.press(Key.S);
        input.press(Key.X);
        int bad = 0;
        for (int n = 1; n <= SECOND; n++)
        {
            run(1);
            final FloorValues values = example.getValues();
            final double add = (double) n / SECOND;
            bad += text(FloorValues.TOP_LABEL, FloorValues.START_TOP + add).equals(values.getTopText().toString())
                   && text(FloorValues.BOTTOM_LABEL, FloorValues.START_BOTTOM + add)
                                                                                    .equals(values.getBottomText()
                                                                                                  .toString())
                   && text(FloorValues.NEAR_LABEL, FloorValues.START_NEAR + add).equals(values.getNearText()
                                                                                              .toString()) ? 0 : 1;
            if (n == 1)
            {
                assertEquals("NEAR FACTOR 1.02", values.getNearText().toString());
            }
            if (n == 3)
            {
                assertEquals("SCALE BOTTOM 2.05", values.getBottomText().toString());
                assertEquals("NEAR FACTOR 1.05", values.getNearText().toString());
            }
            if (n == 8)
            {
                assertEquals("SCALE TOP 0.63", values.getTopText().toString());
                assertEquals("NEAR FACTOR 1.13", values.getNearText().toString());
            }
        }

        assertEquals(0, bad);
    }

    /**
     * The axis of two keys: {@code 0} with both or none held, {@code -1} with the first only, {@code 1} with the
     * second only.
     */
    @Test
    void testAxis()
    {
        input.advance();
        assertEquals(0.0, FloorKeys.axis(input, FloorKeys.LEFT, FloorKeys.RIGHT), 0.0);

        input.press(Key.LEFT);
        input.press(Key.RIGHT);
        input.advance();
        assertEquals(0.0, FloorKeys.axis(input, FloorKeys.LEFT, FloorKeys.RIGHT), 0.0);

        input.release(Key.RIGHT);
        input.advance();
        assertEquals(-1.0, FloorKeys.axis(input, FloorKeys.LEFT, FloorKeys.RIGHT), 0.0);

        input.release(Key.LEFT);
        input.press(Key.RIGHT);
        input.advance();
        assertEquals(1.0, FloorKeys.axis(input, FloorKeys.LEFT, FloorKeys.RIGHT), 0.0);
        assertEquals(-1.0, FloorKeys.axis(input, FloorKeys.RIGHT, FloorKeys.LEFT), 0.0);

        input.release(Key.RIGHT);
        input.advance();
        assertEquals(0.0, FloorKeys.axis(input, FloorKeys.LEFT, FloorKeys.RIGHT), 0.0);
    }

    /**
     * Returns the start of the near row of a plane of a frame.
     *
     * @param frame The frame.
     * @param ceiling {@code true} for the ceiling, whose near row is its first line.
     * @return The start, in 1/4096 of a texel.
     */
    private long nearStart(List<RecordedCommand> frame, boolean ceiling)
    {
        return ceiling ? frame.get(0).getLineTable().getStart(0) : floorEntry(frame).getLineTable().getStart(ROWS - 1);
    }

    /**
     * Scrolls by itself for a minute, then holds a key for a number of steps and counts the steps where the near row
     * of the floor or of the ceiling moved, between two frames at alpha 1, by more than a few times what the near row
     * of the floor moves in a step without a key (the shorter way round the image). The clouds drift by a quarter of
     * that motion besides.
     *
     * @param key The key held.
     * @return The number of moves too far, {@code -1} if the motion without a key is nil.
     */
    private int jumps(int key)
    {
        run(MINUTE, STEP_60);
        long floor = nearStart(present(), false);
        run(1, STEP_60);
        List<RecordedCommand> frame = present();
        final long rest = distance(nearStart(frame, false), floor);
        floor = nearStart(frame, false);
        long ceiling = nearStart(frame, true);
        int bad = rest > 0L ? 0 : -1;
        input.press(key);
        for (int i = 0; i < HELD; i++)
        {
            run(1, STEP_60);
            frame = present();
            bad += distance(nearStart(frame, false), floor) > LIMIT * rest ? 1 : 0;
            bad += distance(nearStart(frame, true), ceiling) > LIMIT * rest ? 1 : 0;
            floor = nearStart(frame, false);
            ceiling = nearStart(frame, true);
        }
        return bad;
    }

    /**
     * Counts the rows of both planes that are not, in the first frame after a step (alpha 0), where they were in the
     * last frame before it (alpha 1), within one position: both frames are drawn at the same scroll, so a plane kept
     * at the scroll at the start of the step shows the same rows, whatever the step changed.
     *
     * @param steps The number of steps played, the keys as they are.
     * @return The number of rows that moved.
     */
    private int movedAtStepStart(int steps)
    {
        int moved = 0;
        for (int i = 0; i < steps; i++)
        {
            final List<RecordedCommand> before = present(1.0);
            final long[] ceiling = allStarts(before.get(0));
            final long[] floor = allStarts(floorEntry(before));
            run(1, STEP_60);
            final List<RecordedCommand> after = present(0.0);
            moved += notMoved(ceiling, allStarts(after.get(0)), 0L);
            moved += notMoved(floor, allStarts(floorEntry(after)), 0L);
        }
        return moved;
    }

    /**
     * Holds a key that changes the near scale or the near factor after a minute of scroll: no step moves the near row
     * of the floor by more than four times its motion without a key, and the floor at the end differs on its rows from
     * a fresh model given the values and the plain scroll, as a floor given the plain setters would not.
     *
     * @param key The key held.
     */
    private void checkPhaseKept(int key)
    {
        assertEquals(0, jumps(key));
        assertNotEquals(0, plainDiffering(present(), false));
    }

    /**
     * The speed of the near edge changed at each step, up then down, after a minute of scroll with the right arrow
     * held: the first frame after each step shows every row of both planes where the last frame before it did, the
     * clouds held still. The planes are kept at the scroll at the start of the step, where the two frames meet; kept
     * at its end, the rows are tens of positions away.
     */
    @Test
    void testKeptAtStepStart()
    {
        still();
        input.press(Key.RIGHT);
        run(MINUTE, STEP_60);
        final int plain = movedAtStepStart(HELD);
        input.press(Key.X);
        final int faster = movedAtStepStart(HELD);
        input.release(Key.X);
        input.press(Key.Z);
        final int slower = movedAtStepStart(HELD);

        assertEquals(0, plain);
        assertEquals(0, faster);
        assertEquals(0, slower);
        assertEquals(1.0, example.getValues().getNear(), TOLERANCE);
    }

    /**
     * The phase is kept when the speed of the near edge goes up: no step of {@code X} moves the near row by more than
     * four times its motion without a key, after a minute of scroll.
     */
    @Test
    void testPhaseKeptNearMore()
    {
        checkPhaseKept(Key.X);
    }

    /**
     * The phase is kept when the speed of the near edge goes down.
     */
    @Test
    void testPhaseKeptNearLess()
    {
        checkPhaseKept(Key.Z);
    }

    /**
     * The phase is kept when the near scale goes up.
     */
    @Test
    void testPhaseKeptBottomMore()
    {
        checkPhaseKept(Key.S);
    }

    /**
     * The phase is kept when the near scale goes down.
     */
    @Test
    void testPhaseKeptBottomLess()
    {
        checkPhaseKept(Key.A);
    }

    /**
     * The far scale does not enter the phase: after a minute of scroll, holding {@code W} then {@code Q} leaves both
     * planes equal to a fresh model given the values and the plain scroll, on every row.
     */
    @Test
    void testFarScaleKeepsPlanes()
    {
        still();
        run(MINUTE, STEP_60);
        input.press(Key.W);
        run(2 * HELD, STEP_60);
        input.release(Key.W);
        input.press(Key.Q);
        run(HELD, STEP_60);

        checkPlain(present(), 1.0, FloorValues.START_BOTTOM, FloorValues.START_NEAR);
        assertTrue(example.getValues().getTop() > FloorValues.MIN_SCALE - TOLERANCE);
    }

    /**
     * A step that is not finite and positive is refused, with the scroll, the steps, the values and the tables of the
     * frame unchanged, while keys are held; the scene still renders.
     */
    @Test
    void testStepRefused()
    {
        input.press(Key.W);
        input.press(Key.X);
        input.press(Key.RIGHT);
        run(SECOND / 2);
        final double scroll = example.getScroll();
        final List<RecordedCommand> shown = present();
        final long[] before = starts(shown.get(0));
        final long[] floorBefore = starts(floorEntry(shown));
        input.advance();

        assertThrows(IllegalArgumentException.class, () -> example.update(input, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> example.update(input, 0.0));
        assertThrows(IllegalArgumentException.class, () -> example.update(input, -STEP));
        assertThrows(IllegalArgumentException.class, () -> example.update(input, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> example.update(input, Double.NEGATIVE_INFINITY));

        assertEquals(scroll, example.getScroll(), 0.0);
        assertEquals(SECOND / 2, example.getSteps());
        assertEquals(FloorValues.START_TOP + 0.5, example.getValues().getTop(), TOLERANCE);
        assertEquals(FloorValues.START_NEAR + 0.5, example.getValues().getNear(), TOLERANCE);
        assertEquals(FloorValues.START_BOTTOM, example.getValues().getBottom(), TOLERANCE);
        final List<RecordedCommand> frame = present();
        assertEquals(0, notMoved(before, starts(frame.get(0)), 0L));
        assertEquals(0, notMoved(floorBefore, starts(floorEntry(frame)), 0L));
        assertTrue(frame.size() > glyphs());
    }

    /**
     * Renders and presents a frame on the AWT renderer, and reads it.
     *
     * @param awt The renderer.
     * @param pixels The pixels of the logical frame, written.
     */
    private void frame(AwtRenderBackend awt, int[] pixels)
    {
        commands.clear();
        example.render(commands, 1.0);
        awt.present(commands);
        awt.capture(FrameSource.LOGICAL, pixels);
    }

    /**
     * Counts the pixels of a row of the floor that do not show the texel the walk of the table gives.
     *
     * @param pixels The pixels of the frame.
     * @param row The row of the floor.
     * @return The number of pixels that differ.
     */
    private int wrong(int[] pixels, int row)
    {
        final long start = example.getFloor().getRowStart(row);
        final long step = example.getFloor().getRowStep(row);
        int different = 0;
        for (int x = 0; x < WIDTH; x++)
        {
            final int expected = (int) Math.floorMod((start + x * step) / LineTable.ONE, (long) TEXELS);
            if (column(pixels[(PerspectiveFloorExample.FLOOR_TOP + row) * WIDTH + x]) != expected)
            {
                different++;
            }
        }
        return different;
    }

    /**
     * Walks the scene a few hundred steps with a key held, or by itself, and counts the steps where a row of the floor
     * jumps: the start of the near row, of the middle row and of the far row moves by the scroll delta over the scale
     * of the near edge (all rows share one phase), and the frame shows the texels of the walk.
     *
     * @param key The key held, {@code 0} for none.
     * @return The number of steps with a jump or with a wrong pixel.
     */
    private int walk(int key)
    {
        final AwtRenderBackend awt = awt();
        final FloorFont awtFont = FloorFont.load(awt.getTextureStore());
        final PerspectiveFloorExample scene = new PerspectiveFloorExample(FloorArt.createCache(awt.getTextureStore()),
                                                                             awtFont.font());
        example.close();
        example = scene;
        if (key != 0)
        {
            input.press(key);
        }
        final int[] pixels = new int[WIDTH * HEIGHT];
        final int[] starts = new int[SAMPLES.length];
        int bad = 0;
        frame(awt, pixels);
        for (int i = 0; i < SAMPLES.length; i++)
        {
            starts[i] = example.getFloor().getRowStart(SAMPLES[i]);
        }
        for (int step = 0; step < WALK; step++)
        {
            final double before = example.getScroll();
            run(1);
            frame(awt, pixels);
            final double texels = (example.getScroll() - before) * example.getValues().getNear()
                                  / example.getValues().getBottom() * LineTable.ONE;
            for (int i = 0; i < SAMPLES.length; i++)
            {
                final int start = example.getFloor().getRowStart(SAMPLES[i]);
                final boolean jump = distance(start - starts[i], Math.round(texels)) > 1L;
                bad += jump || wrong(pixels, SAMPLES[i]) > 0 ? 1 : 0;
                starts[i] = start;
            }
        }
        scene.close();
        awtFont.release();
        return bad;
    }

    /**
     * No jump through frames of the AWT renderer, forward: while the scene scrolls to the right by itself and while
     * the right arrow is held, the pattern of the near row, of the middle row and of the far row moves by the scroll
     * delta times its speed, and each pixel shows the texel of the walk.
     */
    @Test
    void testNoJumpForward()
    {
        assertEquals(0, walk(0));
        assertEquals(0, walk(Key.RIGHT));
        assertTrue(example.getScroll() >= 2.0 * WALK);
    }

    /**
     * No jump through frames of the AWT renderer, backward: the left arrow held, the scroll goes down below zero.
     */
    @Test
    void testNoJumpBackward()
    {
        assertEquals(0, walk(Key.LEFT));
        assertTrue(example.getScroll() < -2.0 * WALK + 1.0);
    }

    /**
     * After the loop distance, {@code W * scaleBottom / nearFactor} pixels, the frame is identical to the first one:
     * the scene scrolls by itself one pixel per step, and the clouds are held still.
     */
    @Test
    void testLoopDistance()
    {
        final AwtRenderBackend awt = awt();
        final FloorFont awtFont = FloorFont.load(awt.getTextureStore());
        final PerspectiveFloorExample scene = new PerspectiveFloorExample(FloorArt.createCache(awt.getTextureStore()),
                                                                             awtFont.font());
        example.close();
        example = scene;
        example.getCeiling().setDrift(0.0);
        final int loop = (int) (TEXELS * FloorValues.START_BOTTOM / FloorValues.START_NEAR);
        final int[] first = new int[WIDTH * HEIGHT];
        final int[] half = new int[WIDTH * HEIGHT];
        final int[] last = new int[WIDTH * HEIGHT];
        frame(awt, first);
        run(loop / 2);
        frame(awt, half);
        run(loop / 2);
        frame(awt, last);

        assertEquals(loop, (int) example.getScroll());
        assertFalse(Arrays.equals(first, half));
        assertTrue(Arrays.equals(first, last));
        scene.close();
        awtFont.release();
    }

    /**
     * Steps and frames with a key held allocate nothing: the values changing, the scroll to the right then to the
     * left (each arrow held in turn), the clouds drifting.
     */
    @Test
    void testFramesNoAllocation()
    {
        final int[] keys =
        {
            Key.W, Key.Q, Key.X, Key.Z, Key.S, Key.A
        };
        final int[] arrows =
        {
            Key.RIGHT, Key.LEFT
        };
        final Runnable round = () ->
        {
            for (int i = 0; i < keys.length * SECOND; i++)
            {
                if (i % SECOND == 0)
                {
                    input.release(keys[Math.floorMod(i / SECOND - 1, keys.length)]);
                    input.press(keys[i / SECOND]);
                    input.release(arrows[(i / SECOND + 1) % arrows.length]);
                    input.press(arrows[i / SECOND % arrows.length]);
                }
                run(1);
                commands.clear();
                example.render(commands, 0.5);
                sink += commands.size();
            }
            input.release(keys[keys.length - 1]);
            input.release(Key.RIGHT);
            input.release(Key.LEFT);
        };
        round.run();
        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(sink > 0L);
    }
}
