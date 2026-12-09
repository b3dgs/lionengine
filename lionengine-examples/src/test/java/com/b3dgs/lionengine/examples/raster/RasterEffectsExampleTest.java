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
package com.b3dgs.lionengine.examples.raster;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.graphics.RasterPaletteLoader;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.StageKind;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordedStage;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link RasterEffectsExample}: the entries and the stage of its frame on the recording backend, the rows its
 * line programs give each line of the frame, the pixels of its frame drawn by the AWT renderer (the bands of the sky,
 * the water, the hero cut by the water line, the heads-up display left as drawn), and the absence of allocation
 * (REQ-RASTER-001 to REQ-RASTER-004, REQ-DOC-001, ADR-0245, ADR-0249).
 */
final class RasterEffectsExampleTest
{
    /** Width of the frame. */
    private static final int WIDTH = RasterEffectsExample.WIDTH;
    /** Height of the frame. */
    private static final int HEIGHT = RasterEffectsExample.HEIGHT;
    /** Mask of the red, green and blue of a pixel. */
    private static final int RGB = 0xFFFFFF;
    /** Color of the sky of the band of the world lines 60 to 79, as the palette image holds it. */
    private static final int SKY_BAND = 0x3C5CAC;
    /** Color of the water of its first band, as the palette image holds it. */
    private static final int WATER_BAND = 0x2878B8;
    /** Color of the shirt of the hero in his art. */
    private static final int SHIRT = 0xD03838;
    /** Source color of the shirt in the palette of the hero. */
    private static final int SHIRT_COLOR = 3;
    /** Row of the image of the hero whose pixels are the first under water in the frame looked for. */
    private static final int SHIRT_ROW = 11;
    /** Steps of one loop of the tide. */
    private static final int TIDE_LOOP = 240;
    /** Amplitude of the tide in lines. */
    private static final int TIDE_RANGE = 6;
    /** Height of the highest point of the hop of the hero, in lines. */
    private static final int HOP_HEIGHT = 20;
    /** Steps observed for the ripples of the water. */
    private static final int RIPPLE_STEPS = 100;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Creates the test.
     */
    RasterEffectsExampleTest()
    {
        super();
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

    /**
     * Creates the scene with an image cache of its own, as a game that shows nothing else.
     *
     * @param resources The resources of the example.
     * @param textures The texture store of the renderer.
     * @return The scene.
     */
    private static RasterEffectsExample scene(Resources resources, TextureStore textures)
    {
        return new RasterEffectsExample(resources, new ImageCache(resources, textures), textures);
    }

    /**
     * Renders and presents the frame of the current step, and reads it.
     *
     * @param scene The scene.
     * @param backend The renderer.
     * @param commands The command buffer.
     * @return The pixels of the logical frame.
     */
    private static int[] frame(RasterEffectsExample scene, AwtRenderBackend backend, CommandBuffer commands)
    {
        commands.clear();
        scene.render(commands);
        backend.present(commands);
        final int[] frame = new int[WIDTH * HEIGHT];
        backend.capture(FrameSource.LOGICAL, frame);
        return frame;
    }

    /**
     * The frame holds the chunks of the tiles with their raster, the hero with a raster of his own, a line scroll
     * after the layer of the hero and, above it, the heads-up display without raster; closing the scene releases
     * every texture, index map and line palette.
     */
    @Test
    void testFrame()
    {
        final RecordingBackend backend = new RecordingBackend();
        final RasterEffectsExample scene = scene(RasterArt.createResources(), backend);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 16);

        scene.render(commands);
        backend.present(commands);

        final List<RecordedCommand> frame = backend.getLastFrame();
        final int tilesPalette = scene.getTiles().getPalette().getHandle();
        final int heroPalette = scene.getHero().getPalette().getHandle();
        final RecordedCommand hud = frame.get(frame.size() - 1);
        final RecordedCommand hero = frame.get(frame.size() - 2);
        assertTrue(frame.size() > 3, "Entries: " + frame.size());
        for (int i = 0; i < frame.size() - 2; i++)
        {
            final RecordedCommand chunk = frame.get(i);
            assertEquals(RasterTiles.LAYER, chunk.getLayer());
            assertEquals(tilesPalette, chunk.getLinePalette());
            assertNotEquals(CommandBuffer.NO_RASTER, chunk.getIndexMap());
            assertEquals(scene.getTiles().getPalette().getColorCount(),
                         backend.getIndexMap(chunk.getIndexMap()).colors());
        }
        assertEquals(RasterHero.LAYER, hero.getLayer());
        assertEquals(heroPalette, hero.getLinePalette());
        assertNotEquals(tilesPalette, heroPalette);
        assertEquals(RasterHero.WIDTH, backend.getIndexMap(hero.getIndexMap()).width());
        assertEquals((float) RasterEffectsExample.HERO_X, hero.getX());
        assertEquals(RasterEffectsExample.HUD_LAYER, hud.getLayer());
        assertEquals(CommandBuffer.NO_RASTER, hud.getIndexMap());
        assertEquals(CommandBuffer.NO_RASTER, hud.getLinePalette());
        final List<RecordedStage> stages = backend.getStages(0);
        assertEquals(1, stages.size());
        assertEquals(StageKind.LINE_SCROLL, stages.get(0).kind());
        assertEquals(RasterHero.LAYER, stages.get(0).layer());
        assertEquals(HEIGHT, stages.get(0).lineTable().getLineCount());

        scene.close();

        assertNull(backend.getLinePalette(tilesPalette));
        assertNull(backend.getLinePalette(heroPalette));
        assertNull(backend.getIndexMap(hero.getIndexMap()));
        assertNull(backend.getIndexMap(frame.get(0).getIndexMap()));
        assertFalse(backend.isAlive(hero.getTexture()));
        assertFalse(backend.isAlive(hud.getTexture()));
        assertFalse(backend.isAlive(frame.get(0).getTexture()));
    }

    /**
     * At every step the sky takes one row per band of twenty world lines, whatever the camera line, the water its
     * rows from its surface, the hero his row under the water line only, and only the lines under the water line are
     * shifted; the colors of the line palettes in the texture store are those of these rows.
     */
    @Test
    void testPrograms()
    {
        final RecordingBackend backend = new RecordingBackend();
        final Resources resources = RasterArt.createResources();
        final RasterEffectsExample scene = scene(resources, backend);
        final RasterPalette tiles = RasterPaletteLoader.load(resources, RasterArt.TILES_PALETTE);
        final RasterPalette hero = RasterPaletteLoader.load(resources, RasterArt.HERO_PALETTE);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 16);
        final int[] tileColors = backend.getLineColors(scene.getTiles().getPalette().getHandle());
        final int[] heroColors = backend.getLineColors(scene.getHero().getPalette().getHandle());
        int shifted = 0;
        for (int step = 0; step < 700; step++)
        {
            commands.clear();
            scene.render(commands);
            final int water = scene.getWaterLine();
            final int camera = scene.getCameraLine();
            for (int line = 0; line < HEIGHT; line += 7)
            {
                final int sky = Math.min((camera + line) / RasterTiles.SKY_BAND + 1, RasterTiles.SKY_BANDS);
                final int deep = Math.min((line - water) / RasterTiles.WATER_BAND, RasterTiles.WATER_BANDS - 1);
                final int row = line < water ? sky : RasterTiles.SKY_BANDS + 1 + deep;
                final int under = line < water ? 0 : RasterHero.UNDER_WATER;
                assertEquals(row, scene.getTiles().getRow(line));
                assertEquals(tiles.getColor(row, 0), tileColors[line * tiles.getColorCount()]);
                assertEquals(under, scene.getHero().getPalette().getRow(line));
                assertEquals(hero.getColor(under, SHIRT_COLOR), heroColors[line * hero.getColorCount() + SHIRT_COLOR]);
                assertTrue(line >= water || scene.getShift(line) == 0);
                shifted += scene.getShift(line) == 0 ? 0 : 1;
            }
            scene.update();
        }

        assertTrue(shifted > 1000, "Lines shifted: " + shifted);
        scene.close();
    }

    /**
     * The camera travels to the right edge of the map and back, the hero facing his way, mirrored on the way back;
     * the camera line swings, and the water line moves with the tide ({@link #testTide()}).
     */
    @Test
    void testMotion()
    {
        final RecordingBackend backend = new RecordingBackend();
        final RasterEffectsExample scene = scene(RasterArt.createResources(), backend);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 16);
        final int travel = RasterTiles.WIDTH - WIDTH;
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int step = 0; step < 2 * travel; step++)
        {
            assertEquals(step, scene.getStep());
            assertEquals(step <= travel ? step : 2 * travel - step, scene.getCameraX());
            assertEquals(Boolean.valueOf(step > travel), Boolean.valueOf(scene.isHeroLeft()));
            lowest = Math.min(lowest, scene.getCameraLine());
            highest = Math.max(highest, scene.getCameraLine());
            scene.update();
        }
        assertEquals(0, scene.getCameraX());
        assertEquals(40, lowest);
        assertEquals(80, highest);

        for (int step = 0; step < travel + 10; step++)
        {
            scene.update();
        }
        scene.render(commands);
        backend.present(commands);

        final List<RecordedCommand> frame = backend.getLastFrame();
        assertEquals(-1.0F, frame.get(frame.size() - 2).getScaleX());
        assertTrue(scene.getHeroFeet() <= RasterTiles.FLOOR_LINE - scene.getCameraLine());
        scene.close();
    }

    /**
     * Over one loop of the tide, the world line of the water takes its two extremes, the surface of the rest line
     * less and plus the range of the tide, and no other value beyond them.
     */
    @Test
    void testTide()
    {
        final RasterEffectsExample scene = scene(RasterArt.createResources(), new RecordingBackend());
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;

        for (int step = 0; step < TIDE_LOOP; step++)
        {
            final int world = scene.getWaterLine() + scene.getCameraLine();
            lowest = Math.min(lowest, world);
            highest = Math.max(highest, world);
            scene.update();
        }

        assertEquals(RasterEffectsExample.WATER_LINE - TIDE_RANGE, lowest);
        assertEquals(RasterEffectsExample.WATER_LINE + TIDE_RANGE, highest);
        scene.close();
    }

    /**
     * The hero leaves the sea floor, up to the height of his hop, and comes back to it.
     */
    @Test
    void testHop()
    {
        final RasterEffectsExample scene = scene(RasterArt.createResources(), new RecordingBackend());
        int highest = 0;
        boolean back = false;

        for (int step = 0; step < TIDE_LOOP; step++)
        {
            final int world = scene.getHeroFeet() + scene.getCameraLine();
            highest = Math.max(highest, RasterTiles.FLOOR_LINE - world);
            back |= highest == HOP_HEIGHT && world == RasterTiles.FLOOR_LINE;
            scene.update();
        }

        assertEquals(HOP_HEIGHT, highest);
        assertTrue(back, "The hero never came back to the floor");
        scene.close();
    }

    /**
     * The shift of a line under the water travels: it takes at least two different values over a hundred steps, and
     * the line stays under the water.
     */
    @Test
    void testRipples()
    {
        final RasterEffectsExample scene = scene(RasterArt.createResources(), new RecordingBackend());
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 16);
        final int line = HEIGHT - RasterEffectsExample.HUD_HEIGHT - 1;
        final Set<Integer> shifts = new HashSet<>();

        for (int step = 0; step < RIPPLE_STEPS; step++)
        {
            commands.clear();
            scene.render(commands);
            assertTrue(line >= scene.getWaterLine());
            shifts.add(Integer.valueOf(scene.getShift(line)));
            scene.update();
        }

        assertTrue(shifts.size() >= 2, "Shifts: " + shifts);
        scene.close();
    }

    /**
     * After a loop of steps the scene is back at its first frame: the same step, camera, water line and hero.
     */
    @Test
    void testLoop()
    {
        final RasterEffectsExample scene = scene(RasterArt.createResources(), new RecordingBackend());
        final int cameraX = scene.getCameraX();
        final int cameraLine = scene.getCameraLine();
        final int water = scene.getWaterLine();
        final int feet = scene.getHeroFeet();
        final boolean left = scene.isHeroLeft();

        for (int step = 0; step < RasterEffectsExample.LOOP - 1; step++)
        {
            scene.update();
        }
        assertEquals(RasterEffectsExample.LOOP - 1, scene.getStep());
        scene.update();

        assertEquals(0, scene.getStep());
        assertEquals(cameraX, scene.getCameraX());
        assertEquals(cameraLine, scene.getCameraLine());
        assertEquals(water, scene.getWaterLine());
        assertEquals(feet, scene.getHeroFeet());
        assertEquals(left, scene.isHeroLeft());
        scene.close();
    }

    /**
     * Closing the scene leaves the cache of the game empty: no image, no index map and no sheet is kept.
     */
    @Test
    void testCloseEmptiesTheCache()
    {
        final RecordingBackend backend = new RecordingBackend();
        final Resources resources = RasterArt.createResources();
        final ImageCache cache = new ImageCache(resources, backend);
        final RasterEffectsExample scene = new RasterEffectsExample(resources, cache, backend);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 16);
        scene.render(commands);

        assertTrue(cache.size() > 0);
        assertTrue(cache.getUsedBytes() > 0L);
        scene.close();

        assertEquals(0, cache.size());
        assertEquals(0L, cache.getUsedBytes());
    }

    /**
     * Drawn by the AWT renderer, the sky shows the color of the band of its world line and the water the color of its
     * first band; where the water line crosses the shirt of the hero, the pixel above it keeps the color of the art
     * and the pixel under it takes the color of the row of the water, on the same column; the heads-up display shows
     * the pixels of its image, neither recolored nor shifted, though it shares colors with the art and lies on lines
     * the line scroll shifts.
     */
    @Test
    void testAwtPixels()
    {
        final AwtRenderBackend backend = awt();
        final Resources resources = RasterArt.createResources();
        final RasterEffectsExample scene = scene(resources, backend.getTextureStore());
        final RasterPalette hero = RasterPaletteLoader.load(resources, RasterArt.HERO_PALETTE);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 16);

        final int[] first = frame(scene, backend, commands);

        // Step 0: the camera line is 60, so the frame line 5 is the world line 65, in the fourth band of the sky.
        assertEquals(SKY_BAND, first[5 * WIDTH + 8] & RGB);
        assertEquals(WATER_BAND, first[(scene.getWaterLine() + 2) * WIDTH + 8] & RGB);
        final ImageCache cache = new ImageCache(resources, new RecordingBackend());
        final Image hud = cache.load(RasterArt.HUD_IMAGE);
        int shifted = 0;
        for (int y = 0; y < RasterEffectsExample.HUD_HEIGHT; y++)
        {
            final int line = HEIGHT - RasterEffectsExample.HUD_HEIGHT + y;
            shifted += scene.getShift(line) == 0 ? 0 : 1;
            for (int x = 0; x < WIDTH; x++)
            {
                assertEquals(hud.getPixel(x, y) & RGB, first[line * WIDTH + x] & RGB);
            }
        }
        assertTrue(shifted > 0, "No line of the heads-up display is under the line scroll");
        hud.release();

        // The first step where the water line is the line of the row of the shirt, the hero facing right.
        int[] cut = null;
        while (cut == null && scene.getStep() < RasterTiles.WIDTH - WIDTH)
        {
            scene.update();
            if (scene.getWaterLine() == scene.getHeroFeet() - RasterHero.HEIGHT + SHIRT_ROW)
            {
                cut = frame(scene, backend, commands);
            }
        }
        assertNotNull(cut, "The water line never crossed the shirt");
        final int water = scene.getWaterLine();
        assertEquals(SHIRT, cut[(water - 1) * WIDTH + RasterEffectsExample.HERO_X] & RGB);
        assertEquals(hero.getColor(RasterHero.UNDER_WATER, SHIRT_COLOR),
                     cut[water * WIDTH + RasterEffectsExample.HERO_X] & RGB);
        assertNotEquals(SHIRT, hero.getColor(RasterHero.UNDER_WATER, SHIRT_COLOR));
        scene.close();
    }

    /**
     * Once every chunk of the map is baked, the steps and the frames of the scene allocate nothing, measured in
     * steady state: the programs, the line palettes and the line scroll are written again in place, and no sine is
     * computed per frame.
     */
    @Test
    void testAllocatesNothing()
    {
        final RecordingBackend backend = new RecordingBackend();
        final RasterEffectsExample scene = scene(RasterArt.createResources(), backend);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 16);
        final Runnable round = () ->
        {
            for (int step = 0; step < 2 * (RasterTiles.WIDTH - WIDTH); step++)
            {
                scene.update();
                commands.clear();
                scene.render(commands);
            }
        };
        round.run();

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(commands.size() > 3);
        scene.close();
    }
}
