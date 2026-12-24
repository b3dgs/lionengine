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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.scenery.Theme;
import com.b3dgs.lionengine.scenery.ThemeCycle;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link ThemeCycleExample} on the files packaged with the examples: the sky and the tints of each hour, the sun,
 * the moon and the stars, a whole turn without a jump of the sky, the light under the clouds, and no allocation
 * (REQ-RASTER-009, REQ-RASTER-011, REQ-DOC-001, ADR-0503, ADR-0511).
 */
final class ThemeCycleExampleTest
{
    /** Duration of a step of the tests, in seconds: the turn is played faster. */
    private static final double STEP = 0.25;
    /** Largest change of a component of the sky between two steps. */
    private static final int LARGEST_CHANGE = 8;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The backend. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The resources of the class path. */
    private final Resources resources = RasterArt.createResources();
    /** The image cache. */
    private final ImageCache cache = new ImageCache(resources, backend);
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(ThemeCycleExample.WIDTH, ThemeCycleExample.HEIGHT, 256);
    /** The example. */
    private final ThemeCycleExample example = new ThemeCycleExample(resources, cache, backend);

    /**
     * Creates the test.
     */
    ThemeCycleExampleTest()
    {
        super();
    }

    /**
     * Closes the example.
     */
    @AfterEach
    void release()
    {
        example.close();
    }

    /**
     * Draws a frame.
     *
     * @param layer A layer.
     * @return The entries of the layer, in presentation order.
     */
    private List<RecordedCommand> present(int layer)
    {
        commands.clear();
        example.render(commands, 0.0);
        backend.present(commands);
        return backend.getLastFrame().stream().filter(entry -> entry.getLayer() == layer).toList();
    }

    /**
     * Each hour has its sky, and its tint on the clouds, the hills, the ground and the hero.
     *
     * @param phase The phase.
     * @param sky The color of the top of the sky.
     * @param clouds The tint of the clouds.
     * @param hills The tint of the hills.
     * @param ground The color of the ground.
     * @param hero The tint of the hero.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, ff2c3468, fff3b9b3, ffa393b9, ff584c50, ffdecbd0",
        "1, ff2858b0, ffffffff, ffffffff, ff587840, ffffffff",
        "2, ff30204c, fff28d62, ffb37980, ff503830, ffdeac95",
        "3, ff040818, ff283860, ff455789, ff141c2c, ff7086b8"
    })
    void testHours(int phase, String sky, String clouds, String hills, String ground, String hero)
    {
        final ThemeCycle cycle = example.getCycle();
        cycle.setCycleTime(cycle.getStart(phase));

        assertEquals(sky, tint(present(Theme.SKY_LAYER), 0));
        assertEquals(clouds, tint(present(0), 0));
        assertEquals(hills, tint(present(2), 0));
        final List<RecordedCommand> front = present(ThemeCycleExample.GROUND_LAYER);
        assertEquals(ground, tint(front, 0));
        assertEquals(hero, tint(front, 1));
    }

    /**
     * Returns the tint of an entry.
     *
     * @param entries The entries.
     * @param index The index.
     * @return The tint, in hexadecimal.
     */
    private static String tint(List<RecordedCommand> entries, int index)
    {
        return Integer.toHexString(entries.get(index).getTint());
    }

    /**
     * The sun is alone in the sky from the dawn to the night, high at the middle of its path; the stars come with the
     * night and the moon then rises.
     */
    @Test
    void testLights()
    {
        final ThemeCycle cycle = example.getCycle();
        assertEquals(ThemeCycleExample.PERIOD, cycle.getPeriod());
        cycle.setCycleTime(cycle.getStart(ThemeCycleExample.NIGHT) / 2.0);
        final List<RecordedCommand> noon = present(ThemeCycleExample.LIGHTS_LAYER);
        final int sun = noon.get(0).getTint();
        assertTrue(noon.stream().allMatch(entry -> entry.getTint() == sun && entry.getY() < 60.0F));

        cycle.setCycleTime(cycle.getStart(ThemeCycleExample.NIGHT));
        final List<RecordedCommand> night = present(ThemeCycleExample.LIGHTS_LAYER);
        assertEquals("ffffffff", tint(night, 0));
        assertTrue(night.stream().noneMatch(entry -> entry.getTint() == sun));
        assertTrue(night.size() > 24);
    }

    /**
     * Over a whole turn, wrap included, the top of the sky never jumps and the background is the same images.
     */
    @Test
    void testTurn()
    {
        int last = present(Theme.SKY_LAYER).get(0).getTint();
        final Set<Integer> textures = new HashSet<>();
        for (double time = 0.0; time < ThemeCycleExample.PERIOD + 10.0; time += STEP)
        {
            example.update(STEP);
            final int tint = present(Theme.SKY_LAYER).get(0).getTint();
            for (int shift = 0; shift <= 16; shift += 8)
            {
                final int change = (tint >>> shift & 0xFF) - (last >>> shift & 0xFF);
                assertTrue(Math.abs(change) <= LARGEST_CHANGE, () -> "Change of the sky: " + change);
            }
            last = tint;
            textures.add(present(1).get(0).getTexture());
        }
        assertEquals(10.0, example.getCycle().getCycleTime(), 1.0e-6);
        assertEquals(1, textures.size());
    }

    /**
     * The clouds dim everything of the day, the sun included, and the hour comes back when they leave.
     */
    @Test
    void testClouds()
    {
        final ThemeCycle cycle = example.getCycle();
        cycle.setCycleTime(cycle.getStart(ThemeCycleExample.DAY));
        final int sun = present(ThemeCycleExample.LIGHTS_LAYER).get(0).getTint();

        example.setClouds(1.0);

        assertEquals("ff102346", tint(present(Theme.SKY_LAYER), 0));
        assertEquals("ff666666", tint(present(2), 0));
        final List<RecordedCommand> front = present(ThemeCycleExample.GROUND_LAYER);
        assertEquals("ff23301a", tint(front, 0));
        assertEquals("ff666666", tint(front, 1));
        assertEquals("ff665d40", tint(present(ThemeCycleExample.LIGHTS_LAYER), 0));
        example.setClouds(0.5);
        assertEquals("ffb3b3b3", tint(present(2), 0));

        example.setClouds(0.0);
        assertEquals("ff2858b0", tint(present(Theme.SKY_LAYER), 0));
        assertEquals(sun, present(ThemeCycleExample.LIGHTS_LAYER).get(0).getTint());
    }

    /**
     * A turn of the hours, under clouds that change, allocates nothing.
     */
    @Test
    void testAllocatesNothing()
    {
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (double time = 0.0; time < ThemeCycleExample.PERIOD; time += STEP)
            {
                example.update(STEP);
                example.setClouds(time / ThemeCycleExample.PERIOD);
                commands.clear();
                example.render(commands, time);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * The close releases every image, once.
     */
    @Test
    void testClose()
    {
        final int texture = present(1).get(0).getTexture();

        example.close();
        example.close();

        assertTrue(example.getCycle().isClosed());
        assertFalse(backend.isAlive(texture));
        assertEquals(0, cache.size());
    }
}
