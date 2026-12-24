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
package com.b3dgs.lionengine.examples.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link PrecipitationExample}: the rain keeps its density in a view that moves and grows, leans in the gust and
 * splashes on the ground; the snow fills the frame at each depth (REQ-DOC-001, REQ-PART-009, REQ-PART-010).
 */
final class PrecipitationExampleTest
{
    /** Width of the frame, in pixels. */
    private static final int WIDTH = 320;
    /** Height of the frame, in pixels. */
    private static final int HEIGHT = 180;
    /** Width of the view at a zoom of 1, in meters. */
    private static final double VIEW = 20.0;
    /** Key of the image of the drop. */
    private static final ResourceKey STREAK = new ResourceKey("sprites/drop.png");
    /** Depth of the near flakes, in meters. */
    private static final double NEAR = 20.0;
    /** Depth of the far flakes, in meters. */
    private static final double FAR = 40.0;
    /** Most degrees the speed a drop is born with turns it by. */
    private static final double LEAN = 8.0;

    /** The backend: texture store and recorder. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The entry read. */
    private final RenderCommand command = new RenderCommand();
    /** Frames read. */
    private int frames;

    /**
     * Creates the test.
     */
    PrecipitationExampleTest()
    {
        super();
    }

    /**
     * Counts the entries of a layer whose place is in the frame, between two scales.
     *
     * @param commands The commands.
     * @param layer The layer.
     * @param lowest The lowest scale.
     * @param highest The highest scale.
     * @return The count.
     */
    private int count(CommandBuffer commands, int layer, double lowest, double highest)
    {
        int count = 0;
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            final boolean inFrame = command.getX() >= 0.0F && command.getX() < WIDTH && command.getY() >= 0.0F
                                    && command.getY() < HEIGHT;
            final boolean sized = command.getScaleX() >= lowest && command.getScaleX() <= highest;
            count += inFrame && sized && command.getLayer() == layer ? 1 : 0;
        }
        return count;
    }

    /**
     * The first frame and the last, whose view is twice as wide, hold the density by area over the ground; the drops
     * point down, then lean to the right.
     *
     * @param commands The commands of the frame.
     */
    private void checkRain(CommandBuffer commands)
    {
        frames++;
        if (frames == 1 || frames == PrecipitationExample.STEPS)
        {
            final double zoom = frames == 1 ? 1.0 : 0.5;
            final double width = VIEW / zoom;
            // The ground is on the center line of the frame.
            final double expected = PrecipitationExample.RAIN_DENSITY * width * width * HEIGHT / WIDTH / 2.0;
            final int drops = count(commands, PrecipitationExample.FALL_LAYER, 0.0, 100.0);
            assertEquals(expected, drops, 4.5 * Math.sqrt(expected));
            commands.readEntry(0, command);
            assertEquals(frames == 1 ? -90.0 : -70.0, command.getRotation(), LEAN);
        }
    }

    /**
     * The rain, its splashes and its drops that landed.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRain() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(STREAK))
        {
            output.write(PngWriter.rgba(8, 1, new int[8]).write());
        }
        final SheetGroup group = new SheetGroup(new ImageCache(new Resources(memory), backend));
        final SpriteSheet streak = group.add(new ResourceKey("sheets/drop"), STREAK, new SheetGrid(8, 1), 0.0, 0.0);
        final int[] splashes = new int[1];

        final int landed = PrecipitationExample.runRain(new Camera(WIDTH, HEIGHT, VIEW), streak, backend, commands ->
        {
            checkRain(commands);
            splashes[0] += count(commands, PrecipitationExample.SPLASH_LAYER, 0.0, 100.0);
        });

        assertEquals(PrecipitationExample.STEPS, frames);
        assertTrue(landed > 1000, () -> "Landed: " + landed);
        assertTrue(splashes[0] > 0);
    }

    /**
     * The snow: the flakes of the two depths fill the frame at the same density by square meter, four times as many far
     * ones, of half the size.
     */
    @Test
    void testSnow()
    {
        final Projection projection = new Projection(WIDTH, HEIGHT, VIEW);
        final double[] sums = new double[2];
        PrecipitationExample.runSnow(projection, NEAR, FAR, backend, commands ->
        {
            // A flake is a pixel 1.28 times larger at the near depth, the reference one, where a meter is 16 pixels.
            sums[0] += count(commands, 0, 1.2, 1.4);
            sums[1] += count(commands, 0, 0.6, 0.7);
        });

        final double expected = PrecipitationExample.SNOW_DENSITY * VIEW * VIEW * HEIGHT / WIDTH;
        assertEquals(expected, sums[0] / PrecipitationExample.STEPS, expected * 0.2);
        assertEquals(4.0 * expected, sums[1] / PrecipitationExample.STEPS, 4.0 * expected * 0.1);
        assertFalse(backend.isAlive(1));
        assertFalse(backend.isAlive(2));
    }
}
