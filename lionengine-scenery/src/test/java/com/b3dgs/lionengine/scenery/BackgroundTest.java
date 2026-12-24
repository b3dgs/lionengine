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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link Background}: the layers of a definition draw what layers given the same values in code draw, the
 * absent members are the defaults of the layers, a new definition of the same layers applies at the next render with
 * the planes kept in place and the drift kept, the width and the vanishing point left out give the defaults back, a
 * definition of other layers is refused and changes nothing, the layers by name, the close, the images released after
 * a failed load, the arguments and no allocation (REQ-SPRITE-012, REQ-FLOOR-001, REQ-EDIT-002, ADR-0355).
 */
final class BackgroundTest
{
    /** Key of the files. */
    private static final ResourceKey KEY = new ResourceKey("bg/valley.json");
    /** Key of the sky image: 64 by 32 pixels. */
    private static final ResourceKey SKY_IMAGE = new ResourceKey("bg/sky.png");
    /** Key of the hills image: 48 by 16 pixels. */
    private static final ResourceKey HILLS_IMAGE = new ResourceKey("bg/hills.png");
    /** Key of the clouds image: 128 by 8 pixels. */
    private static final ResourceKey CLOUDS_IMAGE = new ResourceKey("bg/clouds.png");
    /** Key of the plain image: 96 by 24 pixels. */
    private static final ResourceKey PLAIN_IMAGE = new ResourceKey("bg/plain.png");
    /** Width of the frame. */
    private static final int WIDTH = 640;
    /** Height of the frame. */
    private static final int HEIGHT = 360;
    /** Height of the hills image. */
    private static final int HILLS_HEIGHT = 16;
    /** Rows of the plain image. */
    private static final int PLAIN_ROWS = 24;
    /** Width of the plain image, in texels. */
    private static final int PLAIN_TEXELS = 96;
    /** Capacity of the commands: more than the frame needs. */
    private static final int CAPACITY = 512;
    /** Allocation tolerated by the measure, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Rounds of the allocation measure. */
    private static final int ITERATIONS = 200;
    /** Scroll of the last render before a new definition. */
    private static final double LAST_SCROLL = 500.0;
    /** Sky layer of the first definition. */
    private static final String SKY = """
                                      {"name": "sky", "image": "bg/sky.png", "factor": {"x": 0.25, "y": 0.5},
                                       "x": 3, "y": 4, "drift": {"x": 8, "y": -2}, "repeat": {"x": true, "y": true},
                                       "layer": -2}""";
    /** Hills layer, which follows the plain. */
    private static final String HILLS = """
                                        {"name": "hills", "image": "bg/hills.png", "follow": "plain",
                                         "factor": {"y": 0}, "y": -6, "anchor": "HORIZON", "align": "BOTTOM",
                                         "layer": 1}""";
    /** Clouds plane of the first definition. */
    private static final String CLOUDS = """
                                         {"name": "clouds", "image": "bg/clouds.png", "orientation": "CEILING",
                                          "factor": {"near": 0.5, "y": 0}, "scale": {"far": 0.5, "near": 2},
                                          "drift": 16, "vanishing": 200, "width": 320}""";
    /** Plain plane of the first definition. */
    private static final String PLAIN = """
                                        {"name": "plain", "image": "bg/plain.png", "factor": {"near": 1, "y": 0.25},
                                         "scale": {"far": 0.5, "near": 3}, "x": 2, "y": 10, "anchor": "HORIZON",
                                         "layer": 2}""";
    /** Sky layer of the second definition: another factor and another drift. */
    private static final String SKY_TUNED = """
                                            {"name": "sky", "image": "bg/sky.png", "factor": {"x": 0.5, "y": 0.5},
                                             "x": 3, "y": 4, "drift": {"x": 16, "y": 0},
                                             "repeat": {"x": true, "y": true}, "layer": -2}""";
    /** Clouds plane of the second definition: another drift, no vanishing point and no width. */
    private static final String CLOUDS_TUNED = """
                                               {"name": "clouds", "image": "bg/clouds.png", "orientation": "CEILING",
                                                "factor": {"near": 0.5, "y": 0}, "scale": {"far": 0.5, "near": 2},
                                                "drift": 4}""";
    /** Plain plane of the second definition: another near factor and another near scale. */
    private static final String PLAIN_TUNED = """
                                              {"name": "plain", "image": "bg/plain.png",
                                               "factor": {"near": 0.75, "y": 0.25}, "scale": {"far": 0.5, "near": 2},
                                               "x": 2, "y": 10, "anchor": "HORIZON", "layer": 2}""";

    /**
     * Builds a file.
     *
     * @param horizon The horizon.
     * @param parallax The parallax layers, separated by commas.
     * @param perspective The planes, separated by commas.
     * @return The file text.
     */
    private static String file(int horizon, String parallax, String perspective)
    {
        return "{\"format\": \"lionengine.background\", \"version\": 1, \"horizon\": "
               + horizon
               + ", \"parallax\": ["
               + parallax
               + "], \"perspective\": ["
               + perspective
               + "]}";
    }

    /**
     * Returns the entries of the commands as text: texture, source, position, layer and line table.
     *
     * @param commands The commands.
     * @return The description.
     */
    private static String describe(CommandBuffer commands)
    {
        final StringBuilder text = new StringBuilder();
        final RenderCommand command = new RenderCommand();
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, command);
            text.append(command.getTexture())
                .append(' ')
                .append(command.getSourceX())
                .append(' ')
                .append(command.getSourceY())
                .append(' ')
                .append(command.getSourceWidth())
                .append(' ')
                .append(command.getSourceHeight())
                .append(" at ")
                .append(command.getX())
                .append(' ')
                .append(command.getY())
                .append(" layer ")
                .append(command.getLayer());
            final LineTable table = command.getLineTable();
            if (table != null)
            {
                text.append(" lines ").append(command.getLineWidth()).append(' ').append(command.getLineWrap());
                for (int line = 0; line < table.getLineCount(); line++)
                {
                    text.append(' ')
                        .append(table.getSourceRow(line))
                        .append(':')
                        .append(table.getStart(line))
                        .append(':')
                        .append(table.getStep(line));
                }
            }
            text.append('\n');
        }
        return text.toString();
    }

    /** Provider of the files and the images. */
    private FakeResourceProvider provider;
    /** Resources. */
    private Resources resources;
    /** Image cache. */
    private ImageCache cache;
    /** Commands of the background. */
    private CommandBuffer commands;
    /** Commands of the layers built in code. */
    private CommandBuffer expected;
    /** The background of the test, closed after it. */
    private Background background;
    /** Images of the layers built in code, {@code null} until loaded. */
    private Image[] twinImages;
    /** Sky built in code. */
    private ParallaxLayer twinSky;
    /** Hills built in code. */
    private ParallaxLayer twinHills;
    /** Clouds built in code. */
    private PerspectiveLayer twinClouds;
    /** Plain built in code. */
    private PerspectiveLayer twinPlain;

    /**
     * Creates the test.
     */
    BackgroundTest()
    {
        super();
    }

    /**
     * Stores the images and creates the cache and the commands.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(SKY_IMAGE, PngWriter.rgba(64, 32, new int[64 * 32]).write());
        provider.put(HILLS_IMAGE, PngWriter.rgba(48, HILLS_HEIGHT, new int[48 * HILLS_HEIGHT]).write());
        provider.put(CLOUDS_IMAGE, PngWriter.rgba(128, 8, new int[128 * 8]).write());
        provider.put(PLAIN_IMAGE,
                     PngWriter.rgba(PLAIN_TEXELS, PLAIN_ROWS, new int[PLAIN_TEXELS * PLAIN_ROWS]).write());
        resources = new Resources(provider);
        cache = new ImageCache(resources, new RecordingBackend());
        commands = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
        expected = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
    }

    /**
     * Closes the background and releases the images of the layers built in code.
     */
    @AfterEach
    void release()
    {
        if (background != null)
        {
            background.close();
        }
        if (twinImages != null)
        {
            for (final Image image : twinImages)
            {
                image.release();
            }
        }
    }

    /**
     * Loads a definition from its text.
     *
     * @param text The file text.
     * @return The definition.
     */
    private BackgroundDefinition define(String text)
    {
        provider.put(KEY, text.getBytes(StandardCharsets.UTF_8));
        return new BackgroundLoader(resources).load(KEY);
    }

    /**
     * Returns the first definition: sky and hills, clouds and plain.
     *
     * @return The definition.
     */
    private BackgroundDefinition first()
    {
        return define(file(100, SKY + ", " + HILLS, CLOUDS + ", " + PLAIN));
    }

    /**
     * Returns the second definition of the same layers, with other values.
     *
     * @return The definition.
     */
    private BackgroundDefinition second()
    {
        return define(file(120, SKY_TUNED + ", " + HILLS, CLOUDS_TUNED + ", " + PLAIN_TUNED));
    }

    /**
     * Loads the images and creates the layers built in code, with their defaults.
     */
    private void createTwin()
    {
        twinImages = new Image[]
        {
            cache.load(SKY_IMAGE), cache.load(HILLS_IMAGE), cache.load(CLOUDS_IMAGE), cache.load(PLAIN_IMAGE)
        };
        twinSky = new ParallaxLayer(twinImages[0]);
        twinHills = new ParallaxLayer(twinImages[1]);
        twinClouds = new PerspectiveLayer(twinImages[2]);
        twinPlain = new PerspectiveLayer(twinImages[3]);
    }

    /**
     * Gives the layers built in code the values of the first definition.
     *
     * @param scrollX The scroll at which the planes keep their place.
     */
    private void twinFirst(double scrollX)
    {
        twinSky.setFactor(0.25, 0.5);
        twinSky.setOffset(3.0, 4.0);
        twinSky.setDrift(8.0, -2.0);
        twinSky.setRepeat(true, true);
        twinSky.setLayer(-2);
        twinHills.setFactor(1.0 * 0.5 / 3.0, 0.0);
        twinHills.setOffset(0.0, -6.0 + 100.0 - HILLS_HEIGHT);
        twinHills.setLayer(1);
        twinClouds.setOrientation(PerspectiveLayer.Orientation.CEILING);
        twinClouds.setScale(0.5, 2.0, scrollX);
        twinClouds.setFactor(0.5, 0.0, scrollX);
        twinClouds.setDrift(16.0);
        twinClouds.setWidth(320);
        twinClouds.setVanishingX(200.0);
        twinPlain.setScale(0.5, 3.0, scrollX);
        twinPlain.setFactor(1.0, 0.25, scrollX);
        twinPlain.setOffset(2.0, 10.0 + 100.0);
        twinPlain.setLayer(2);
    }

    /**
     * Gives the layers built in code the values of the second definition, the width and the vanishing point of the
     * clouds being the defaults for the frame of the test.
     *
     * @param scrollX The scroll at which the planes keep their place.
     */
    private void twinSecond(double scrollX)
    {
        twinSky.setFactor(0.5, 0.5);
        twinSky.setDrift(16.0, 0.0);
        twinHills.setFactor(0.75 * 0.5 / 2.0, 0.0);
        twinHills.setOffset(0.0, -6.0 + 120.0 - HILLS_HEIGHT);
        twinClouds.setScale(0.5, 2.0, scrollX);
        twinClouds.setFactor(0.5, 0.0, scrollX);
        twinClouds.setDrift(4.0);
        twinClouds.setWidth(WIDTH);
        twinClouds.setVanishingX(WIDTH * 0.5);
        twinPlain.setScale(0.5, 2.0, scrollX);
        twinPlain.setFactor(0.75, 0.25, scrollX);
        twinPlain.setOffset(2.0, 10.0 + 120.0);
    }

    /**
     * Advances the layers built in code and the background.
     *
     * @param seconds The elapsed time.
     */
    private void advance(double seconds)
    {
        background.update(seconds);
        twinSky.update(seconds);
        twinHills.update(seconds);
        twinClouds.update(seconds);
        twinPlain.update(seconds);
    }

    /**
     * Renders the background and the layers built in code at a scroll, and checks that they draw the same.
     *
     * @param scrollX The horizontal scroll.
     * @param scrollY The vertical scroll.
     */
    private void assertSameRender(double scrollX, double scrollY)
    {
        commands.clear();
        background.render(commands, scrollX, scrollY, WIDTH, HEIGHT);
        final String actual = describe(commands);
        expected.clear();
        twinSky.render(expected, scrollX, scrollY, WIDTH, HEIGHT);
        twinHills.render(expected, scrollX, scrollY, WIDTH, HEIGHT);
        twinClouds.render(expected, scrollX, scrollY, WIDTH, HEIGHT);
        twinPlain.render(expected, scrollX, scrollY, WIDTH, HEIGHT);
        assertEquals(describe(expected), actual, "Scroll " + scrollX + ", " + scrollY);
    }

    /**
     * Renders the background at a scroll and returns its commands as text.
     *
     * @param scrollX The horizontal scroll.
     * @return The description.
     */
    private String render(double scrollX)
    {
        commands.clear();
        background.render(commands, scrollX, 0.0, WIDTH, HEIGHT);
        return describe(commands);
    }

    /**
     * Returns the position of the plain image under the vanishing point on each row of the last render, the center
     * of the frame.
     *
     * @return The positions, in texels, in {@code [0, 96)}.
     */
    private double[] underVanishingPoint()
    {
        final PerspectiveLayer plain = background.getPerspective("plain");
        final double[] positions = new double[PLAIN_ROWS];
        for (int row = 0; row < PLAIN_ROWS; row++)
        {
            final double first = plain.getRowStart(row) / (double) LineTable.ONE;
            final double position = first + (WIDTH * 0.5 - 0.5) / plain.getRowScale(row);
            positions[row] = position - PLAIN_TEXELS * Math.floor(position / PLAIN_TEXELS);
        }
        return positions;
    }

    /**
     * The layers of a definition draw, in the order of the file and through scrolls and drifts, what layers given the
     * same values with their setters draw: factors, offsets from the horizon, the bottom alignment, the factor of the
     * far edge of the plane followed, drifts, repetitions, orientation, scales, width, vanishing point and layers.
     */
    @Test
    void testSameAsCode()
    {
        background = new Background(first(), cache);
        createTwin();
        twinFirst(0.0);

        assertSameRender(0.0, 0.0);
        advance(0.75);
        assertSameRender(123.5, 40.0);
        advance(1.5);
        assertSameRender(4000.0, -12.25);
        assertEquals(4, cache.size());
    }

    /**
     * A layer whose members are all absent draws what a layer with the defaults of its class draws.
     */
    @Test
    void testDefaults()
    {
        background = new Background(define(file(0,
                                                "{\"name\": \"sky\", \"image\": \"bg/sky.png\"}",
                                                "{\"name\": \"plain\", \"image\": \"bg/plain.png\"}")),
                                    cache);
        createTwin();

        commands.clear();
        background.render(commands, 77.25, 9.0, WIDTH, HEIGHT);
        expected.clear();
        twinSky.render(expected, 77.25, 9.0, WIDTH, HEIGHT);
        twinPlain.render(expected, 77.25, 9.0, WIDTH, HEIGHT);

        assertEquals(describe(expected), describe(commands));
        assertEquals(0, background.getDefinition().getHorizon());
    }

    /**
     * A new definition of the same layers gives the commands of the next render: the planes keep their place at the
     * scroll of the last render, the parallax layers go to the place of their new factors, the hills follow the far
     * edge of the plain with its new values, the drift accumulated and the tint of a layer are kept and the new speeds
     * apply from the next advance, and the clouds take back the width of the frame and its center.
     */
    @Test
    void testNewDefinition()
    {
        background = new Background(first(), cache);
        createTwin();
        twinFirst(0.0);
        assertSameRender(LAST_SCROLL, 0.0);
        final String before = render(LAST_SCROLL);
        final double[] kept = underVanishingPoint();
        advance(0.5);
        final BackgroundDefinition second = second();

        background.getParallax("sky").setTint(0xFF8090A0);
        background.setDefinition(second);
        assertEquals(0xFF8090A0, background.getParallax("sky").getTint());
        background.getParallax("sky").setTint(CommandBuffer.NO_TINT);
        twinSecond(LAST_SCROLL);

        assertSame(second, background.getDefinition());
        assertSameRender(LAST_SCROLL, 0.0);
        final double[] after = underVanishingPoint();
        for (int row = 0; row < PLAIN_ROWS; row++)
        {
            final double moved = Math.abs(after[row] - kept[row]);
            assertTrue(Math.min(moved, PLAIN_TEXELS - moved) < 2.0 / LineTable.ONE, "Row " + row + ": " + moved);
        }
        assertNotEquals(before, render(LAST_SCROLL));
        advance(0.25);
        assertSameRender(900.0, 3.0);
        advance(2.0);
        assertSameRender(-250.5, 0.0);
    }

    /**
     * A definition of other layers, other names, other images or another order is refused and changes nothing.
     */
    @Test
    void testRefused()
    {
        final BackgroundDefinition first = first();
        background = new Background(first, cache);
        final String before = render(250.0);
        final BackgroundDefinition[] refused =
        {
            define(file(100, SKY, CLOUDS + ", " + PLAIN)),
            define(file(100, SKY + ", " + HILLS, PLAIN)),
            define(file(100, SKY.replace("\"sky\"", "\"stars\"") + ", " + HILLS, CLOUDS + ", " + PLAIN)),
            define(file(100, SKY.replace("bg/sky.png", "bg/stars.png") + ", " + HILLS, CLOUDS + ", " + PLAIN)),
            define(file(100, SKY + ", " + HILLS, PLAIN + ", " + CLOUDS))
        };

        for (final BackgroundDefinition definition : refused)
        {
            assertThrows(IllegalArgumentException.class, () -> background.checkDefinition(definition));
            assertThrows(IllegalArgumentException.class, () -> background.setDefinition(definition));
        }
        assertThrows(IllegalArgumentException.class, () -> background.setDefinition(null));
        assertThrows(IllegalArgumentException.class, () -> background.checkDefinition(null));

        assertSame(first, background.getDefinition());
        assertEquals(before, render(250.0));
        background.checkDefinition(second());
        assertEquals(before, render(250.0));
    }

    /**
     * The layers are found by their names; a name of the other list or no layer is refused.
     */
    @Test
    void testByName()
    {
        background = new Background(first(), cache);

        assertSame(background.getParallax("sky"), background.getParallax("sky"));
        assertNotEquals(background.getParallax("sky"), background.getParallax("hills"));
        assertSame(background.getPerspective("plain"), background.getPerspective("plain"));
        assertNotEquals(background.getPerspective("plain"), background.getPerspective("clouds"));
        assertThrows(IllegalArgumentException.class, () -> background.getParallax("plain"));
        assertThrows(IllegalArgumentException.class, () -> background.getPerspective("sky"));
        assertThrows(IllegalArgumentException.class, () -> background.getParallax(null));
        assertThrows(IllegalArgumentException.class, () -> background.getPerspective("none"));

        render(0.0);
        assertEquals(0.5 + 2.5 * 0.5 / PLAIN_ROWS, background.getPerspective("plain").getRowScale(0), 1.0e-12);
    }

    /**
     * The close releases the images, once; every method but the close then throws.
     */
    @Test
    void testClose()
    {
        final BackgroundDefinition first = first();
        background = new Background(first, cache);
        assertEquals(4, cache.size());
        assertFalse(background.isClosed());

        background.close();
        background.close();

        assertTrue(background.isClosed());
        assertEquals(0, cache.size());
        assertEquals(0L, cache.getUsedBytes());
        assertThrows(IllegalStateException.class, () -> background.update(0.0));
        assertThrows(IllegalStateException.class, () -> background.render(commands, 0.0, 0.0, WIDTH, HEIGHT));
        assertThrows(IllegalStateException.class, () -> background.checkDefinition(first));
        assertThrows(IllegalStateException.class, () -> background.setDefinition(first));
        assertThrows(IllegalStateException.class, () -> background.getDefinition());
        assertThrows(IllegalStateException.class, () -> background.getParallax("sky"));
        assertThrows(IllegalStateException.class, () -> background.getPerspective("plain"));
        assertEquals(0, commands.size());
    }

    /**
     * A missing image fails the creation and releases the images loaded before it.
     */
    @Test
    void testMissingImage()
    {
        final String clouds = CLOUDS.replace("bg/clouds.png", "bg/none.png");
        final BackgroundDefinition definition = define(file(0, SKY + ", " + HILLS, clouds + ", " + PLAIN));

        assertThrows(ResourceException.class, () -> new Background(definition, cache));

        assertEquals(0, cache.size());
        assertEquals(0L, cache.getUsedBytes());
    }

    /**
     * The arguments are checked, and a refused render adds nothing.
     */
    @Test
    void testArguments()
    {
        final BackgroundDefinition first = first();
        assertThrows(IllegalArgumentException.class, () -> new Background(null, cache));
        assertThrows(IllegalArgumentException.class, () -> new Background(first, null));
        assertEquals(0, cache.size());
        background = new Background(first, cache);

        assertThrows(IllegalArgumentException.class, () -> background.render(null, 0.0, 0.0, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> background.render(commands, Double.NaN, 0.0, WIDTH, 1));
        assertThrows(IllegalArgumentException.class,
                     () -> background.render(commands, 0.0, Double.POSITIVE_INFINITY, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> background.render(commands, 0.0, 0.0, 0, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> background.render(commands, 0.0, 0.0, WIDTH, 0));
        assertThrows(IllegalArgumentException.class, () -> background.update(-0.5));
        assertThrows(IllegalArgumentException.class, () -> background.update(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> background.update(Double.POSITIVE_INFINITY));
        assertEquals(0, commands.size());
    }

    /**
     * Advancing, rendering and giving a new definition allocate nothing once the commands fit the frame.
     */
    @Test
    void testNoAllocation()
    {
        final BackgroundDefinition first = first();
        final BackgroundDefinition second = second();
        background = new Background(first, cache);
        render(0.0);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ITERATIONS; i++)
            {
                commands.clear();
                background.setDefinition(i % 2 == 0 ? second : first);
                background.update(0.016);
                background.render(commands, i * 1.5, i * 0.5, WIDTH, HEIGHT);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, "Allocated " + allocated + " bytes");
        assertTrue(commands.size() > 0);
    }
}
