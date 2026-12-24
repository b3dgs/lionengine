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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the raster palettes of the scenery layers: the raster of a {@link ParallaxLayer} on every copy and every
 * band of both its renderings, its refusals, its removal and its releases, the layers of a {@link Background}, which
 * keep it with a new definition, the raster of the sprites of a {@link DepthLayer}, and no allocation
 * (REQ-RASTER-010, ADR-0505).
 */
final class LayerRasterTest
{
    /** Key of the image of the layers: 100 by 40 pixels. */
    private static final ResourceKey HILLS = new ResourceKey("bg/hills.png");
    /** Key of an image of another size: 16 by 32 pixels. */
    private static final ResourceKey PILLAR = new ResourceKey("bg/pillar.png");
    /** Width of the frame. */
    private static final int WIDTH = 320;
    /** Height of the frame. */
    private static final int HEIGHT = 180;
    /** The source color of the images. */
    private static final int GREEN = 0xFF408040;
    /** Frames of a round of the allocation measure. */
    private static final int FRAMES = 200;
    /** Bytes tolerated for the measurement itself. */
    private static final long TOLERANCE = 1024L;
    /** A background of one layer named hills. */
    private static final String FILE = "{\"format\": \"lionengine.background\", \"version\": 1, \"parallax\": ["
                                       + "{\"name\": \"hills\", \"image\": \"bg/hills.png\","
                                       + " \"factor\": {\"x\": 0.5}}]}";

    /** The render backend: texture store and recorder of the frames. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The files. */
    private final FakeResourceProvider provider = new FakeResourceProvider(false);
    /** The image cache. */
    private final ImageCache cache = new ImageCache(new Resources(provider), backend);
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 64);
    /** The projection. */
    private final Projection projection = new Projection(WIDTH, HEIGHT, 20.0);
    /** The palette. */
    private RasterPalette palette;
    /** The line palette. */
    private LinePalette lines;
    /** The image of the layer. */
    private Image image;
    /** The index map of the image. */
    private IndexMap map;
    /** The layer. */
    private ParallaxLayer layer;

    /**
     * Creates the test.
     */
    LayerRasterTest()
    {
        super();
    }

    /**
     * Returns an image of the source color.
     *
     * @param width The width.
     * @param height The height.
     * @return The file.
     */
    private static byte[] filled(int width, int height)
    {
        final int[] pixels = new int[width * height];
        Arrays.fill(pixels, GREEN);
        return PngWriter.rgba(width, height, pixels).write();
    }

    /**
     * Creates a palette with one replacement row.
     *
     * @param sources The source colors.
     * @return The palette.
     */
    private static RasterPalette palette(int... sources)
    {
        final int[] pixels = new int[sources.length * 2];
        Arrays.fill(pixels, 0xFF102030);
        System.arraycopy(sources, 0, pixels, 0, sources.length);
        final PixelBuffer buffer = new PixelBuffer(sources.length, 2);
        buffer.setPixels(pixels);
        return RasterPalette.of(buffer);
    }

    /**
     * Creates a layer, the index map of its image and a line palette.
     */
    @BeforeEach
    void prepare()
    {
        provider.put(HILLS, filled(100, 40));
        provider.put(PILLAR, filled(16, 32));
        palette = palette(GREEN);
        lines = new LinePalette(backend, palette, HEIGHT);
        image = cache.load(HILLS);
        layer = new ParallaxLayer(image);
        map = cache.bakeIndexMap(layer.getImage(), palette);
    }

    /**
     * Presents the commands and clears them.
     *
     * @return The entries.
     */
    private List<RecordedCommand> present()
    {
        backend.present(commands);
        commands.clear();
        return List.copyOf(backend.getLastFrame());
    }

    /**
     * Checks the raster of every entry of a frame.
     *
     * @param frame The entries.
     * @param count The number of entries expected.
     * @param indexMap The index map expected.
     * @param linePalette The line palette expected.
     */
    private static void assertRaster(List<RecordedCommand> frame, int count, int indexMap, int linePalette)
    {
        assertEquals(count, frame.size());
        for (final RecordedCommand entry : frame)
        {
            assertEquals(indexMap, entry.getIndexMap());
            assertEquals(linePalette, entry.getLinePalette());
        }
    }

    /**
     * No raster by default; once set, every copy of every band takes it, by the scroll and by the projection, with the
     * tint; once removed, none does.
     */
    @Test
    void testParallax()
    {
        assertSame(image, layer.getImage());
        assertNull(layer.getIndexMap());
        assertNull(layer.getLinePalette());
        layer.render(commands, 0.0, 0.0, WIDTH, HEIGHT);
        assertRaster(present(), 4, CommandBuffer.NO_RASTER, CommandBuffer.NO_RASTER);

        layer.setRaster(map, lines);
        layer.setTint(0xFF8090A0);
        layer.setBands(new int[]
        {
            10
        }, new double[]
        {
            0.5
        });
        assertSame(map, layer.getIndexMap());
        assertSame(lines, layer.getLinePalette());
        layer.render(commands, 0.0, 0.0, WIDTH, HEIGHT);
        final List<RecordedCommand> bands = present();
        assertRaster(bands, 8, map.getHandle(), lines.getHandle());
        assertEquals(0xFF8090A0, bands.get(0).getTint());
        layer.render(commands, projection, 200.0);
        assertRaster(present(), 4, map.getHandle(), lines.getHandle());

        layer.setRaster(null, null);
        assertNull(layer.getIndexMap());
        assertNull(layer.getLinePalette());
        layer.render(commands, projection, 200.0);
        assertRaster(present(), 4, CommandBuffer.NO_RASTER, CommandBuffer.NO_RASTER);
    }

    /**
     * One of the two alone, the index map of another image and a line palette of other colors are refused and change
     * nothing.
     */
    @Test
    void testRefused()
    {
        final Image pillar = cache.load(PILLAR);
        final IndexMap other = cache.bakeIndexMap(pillar, palette);
        final LinePalette two = new LinePalette(backend, palette(GREEN, 0xFF000000), HEIGHT);
        layer.setRaster(map, lines);

        assertThrows(IllegalArgumentException.class, () -> layer.setRaster(map, null));
        assertThrows(IllegalArgumentException.class, () -> layer.setRaster(null, lines));
        assertThrows(IllegalArgumentException.class, () -> layer.setRaster(other, lines));
        assertThrows(IllegalArgumentException.class, () -> layer.setRaster(map, two));

        assertSame(map, layer.getIndexMap());
        assertSame(lines, layer.getLinePalette());
    }

    /**
     * A layer whose index map is released or whose line palette is closed is refused and draws nothing.
     */
    @Test
    void testReleased()
    {
        final IndexMap second = cache.bakeIndexMap(image, palette);
        layer.setRaster(map, lines);
        map.release();

        assertThrows(IllegalStateException.class, () -> layer.render(commands, 0.0, 0.0, WIDTH, HEIGHT));
        assertThrows(IllegalStateException.class, () -> layer.setRaster(map, lines));
        assertEquals(0, commands.size());

        layer.setRaster(second, lines);
        lines.close();

        assertThrows(IllegalStateException.class, () -> layer.render(commands, projection, 200.0));
        assertEquals(0, commands.size());
    }

    /**
     * A layer of a background is recolored by its name, and a new definition keeps its raster.
     */
    @Test
    void testBackground()
    {
        final ResourceKey key = new ResourceKey("bg/stage.json");
        provider.put(key, FILE.getBytes(StandardCharsets.UTF_8));
        final BackgroundDefinition definition = new BackgroundLoader(new Resources(provider)).load(key);
        try (Background background = new Background(definition, cache))
        {
            final ParallaxLayer hills = background.getParallax("hills");
            final IndexMap shared = cache.bakeIndexMap(hills.getImage(), palette);
            hills.setRaster(shared, lines);

            background.render(commands, 10.0, 0.0, WIDTH, HEIGHT);
            assertRaster(present(), 4, map.getHandle(), lines.getHandle());

            background.setDefinition(definition);
            background.render(commands, 10.0, 0.0, WIDTH, HEIGHT);
            assertRaster(present(), 4, map.getHandle(), lines.getHandle());
        }
    }

    /**
     * A depth layer writes the raster of each sprite, with its scale, the tint of the object and the depth cue, and
     * none for a sprite without one.
     */
    @Test
    void testDepthLayer()
    {
        final Image pillar = cache.load(PILLAR);
        final IndexMap slots = cache.bakeIndexMap(pillar, palette);
        final Sprite recolored = new Sprite(pillar);
        recolored.setRaster(slots, lines);
        final DepthLayer scene = new DepthLayer(projection, 2);
        final int near = scene.add(recolored, -2.0, 0.0, 10.0);
        scene.add(new Sprite(pillar), 2.0, 0.0, 40.0);
        scene.setTint(near, 0xFF8090A0);
        scene.setDepthCue(5.0, 50.0, 0xFF202020, 1.0);
        projection.setCamera(0.0, 1.5, 0.0);

        scene.render(commands);
        final List<RecordedCommand> frame = present();

        assertEquals(2, frame.size());
        assertEquals(CommandBuffer.NO_RASTER, frame.get(0).getIndexMap());
        assertEquals(CommandBuffer.NO_RASTER, frame.get(0).getLinePalette());
        assertEquals(slots.getHandle(), frame.get(1).getIndexMap());
        assertEquals(lines.getHandle(), frame.get(1).getLinePalette());
        assertEquals(2.0F, frame.get(1).getScaleX());
        assertNotEquals(CommandBuffer.NO_TINT, frame.get(1).getTint());

        slots.release();
        assertThrows(IllegalStateException.class, () -> scene.render(commands));
    }

    /**
     * A frame whose line palette changes, with a parallax layer drawn both ways and sprites in depth that take it, and
     * the raster set again, allocates nothing.
     */
    @Test
    void testNoAllocation()
    {
        final Image pillar = cache.load(PILLAR);
        final Sprite sprite = new Sprite(pillar);
        sprite.setRaster(cache.bakeIndexMap(pillar, palette), lines);
        final DepthLayer scene = new DepthLayer(projection, 8);
        for (int i = 0; i < 8; i++)
        {
            scene.add(sprite, i - 4.0, 0.0, 10.0 + i);
        }
        final LineProgram program = new LineProgram(HEIGHT);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                program.clear();
                program.split(i % HEIGHT, 1);
                lines.resolve(program);
                commands.clear();
                layer.setRaster(null, null);
                layer.setRaster(map, lines);
                layer.render(commands, i, 0.0, WIDTH, HEIGHT);
                layer.render(commands, projection, 200.0);
                scene.render(commands);
            }
        }, TOLERANCE);

        assertTrue(allocated < TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(commands.size() > 8);
    }
}
