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
package com.b3dgs.lionengine.examples.depth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link DepthSceneExample} (REQ-DOC-001, REQ-DEPTH-002, REQ-DEPTH-003).
 *
 * <p>
 * The pillar image is 16 by 48 pixels with its pivot at its center {@code (8, 24)}, the mountains 160 by 60 pixels.
 * The commands of a frame are the copies of the mountains, then the pillars from the farthest to the nearest, so the
 * first pillar of the scene, at {@code (-3, 0, 20)}, is the last command while it is drawn. The camera is 1.5 m above
 * the floor, the height of the middle of a pillar: the pivot of every pillar is drawn on the horizon, {@code y = 90}.
 * </p>
 */
final class DepthSceneExampleTest
{
    /** Tolerance of a value written as a {@code float}. */
    private static final float TOLERANCE = 1.0E-3F;
    /** Height of the camera, in meters. */
    private static final double CAMERA_Y = 1.5;
    /** Vertical position of the horizon, in pixels. */
    private static final float HORIZON = 90.0F;

    /** The example. */
    private DepthSceneExample example;
    /** The commands. */
    private CommandBuffer commands;

    /**
     * Creates the test.
     */
    DepthSceneExampleTest()
    {
        super();
    }

    /**
     * Writes a blank image.
     *
     * @param memory The provider.
     * @param key The key.
     * @param width The width.
     * @param height The height.
     * @throws IOException If the image cannot be written.
     */
    private static void write(MemoryProvider memory, ResourceKey key, int width, int height) throws IOException
    {
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(PngWriter.rgba(width, height, new int[width * height]).write());
        }
    }

    /**
     * Creates the example over its two images.
     *
     * @throws IOException If an image cannot be written.
     */
    @BeforeEach
    void prepare() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        write(memory, DepthSceneExample.PILLAR, 16, 48);
        write(memory, DepthSceneExample.MOUNTAINS, 160, 60);
        example = new DepthSceneExample(new ImageCache(new Resources(memory), new RecordingBackend()));
        commands = new CommandBuffer(DepthSceneExample.WIDTH, DepthSceneExample.HEIGHT, 16);
    }

    /**
     * Releases the images.
     */
    @AfterEach
    void release()
    {
        example.close();
    }

    /**
     * Draws a frame into cleared commands.
     *
     * @param cameraX The horizontal position of the camera.
     * @param cameraZ The depth of the camera.
     * @return The number of commands.
     */
    private int render(double cameraX, double cameraZ)
    {
        commands.clear();
        example.render(commands, cameraX, CAMERA_Y, cameraZ);
        return commands.size();
    }

    /**
     * From the origin: two copies of the mountains at {@code 0} and {@code 160}, their top at
     * {@code floor(30 + 1.5 * 0.8) = 31}, on the background layer; then the eight pillars on the scene layer, each
     * larger than the one before. The farthest, at {@code (3, 0, 62)}, has the scale {@code 20 / 62} and is at
     * {@code 160 + 3 * 16 * 20 / 62 = 175.484}; the first pillar has its authored size at
     * {@code 160 - 3 * 16 = 112}, its foot 24 pixels under its pivot at {@code 114}.
     */
    @Test
    void testFromTheOrigin()
    {
        assertEquals(2 + DepthSceneExample.PILLARS, render(0.0, 0.0));
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0.0F, command.getX());
        assertEquals(31.0F, command.getY());
        commands.readEntry(1, command);
        assertEquals(160.0F, command.getX());
        assertEquals(DepthSceneExample.BACKGROUND_LAYER, command.getLayer());

        commands.readEntry(2, command);
        assertEquals(175.484F, command.getX(), TOLERANCE);
        assertEquals(20.0F / 62.0F, command.getScaleX(), TOLERANCE);
        final RenderCommand other = new RenderCommand();
        for (int i = 2; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            assertEquals(DepthSceneExample.SCENE_LAYER, command.getLayer());
            assertEquals(HORIZON, command.getY(), TOLERANCE);
            commands.readEntry(i - 1, other);
            assertTrue(command.getScaleX() > other.getScaleX() || i == 2);
        }
        commands.readEntry(9, command);
        assertEquals(112.0F, command.getX(), TOLERANCE);
        assertEquals(1.0F, command.getScaleX(), TOLERANCE);
        assertEquals(1.0F, command.getScaleY(), TOLERANCE);
        assertEquals(114.0F, command.getY() + 24.0F * command.getScaleY(), TOLERANCE);
    }

    /**
     * With the camera 10 m forward, the first pillar is at half the reference depth: twice as large, at
     * {@code 160 - 3 * 2 * 16 = 64}, its foot at {@code 90 + 48 = 138}; the mountains, kept at their distance, did not
     * move.
     */
    @Test
    void testForward()
    {
        assertEquals(2 + DepthSceneExample.PILLARS, render(0.0, 10.0));
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0.0F, command.getX());
        assertEquals(31.0F, command.getY());
        commands.readEntry(9, command);
        assertEquals(64.0F, command.getX(), TOLERANCE);
        assertEquals(2.0F, command.getScaleX(), TOLERANCE);
        assertEquals(138.0F, command.getY() + 24.0F * command.getScaleY(), TOLERANCE);
    }

    /**
     * With the camera 5 m to the right, the first pillar moved by {@code 5 * 16 = 80} pixels, to {@code 32}, and the
     * mountains by {@code 5 * 0.8 = 4} pixels: a third copy covers the right of the frame.
     */
    @Test
    void testSideways()
    {
        assertEquals(3 + DepthSceneExample.PILLARS, render(5.0, 0.0));
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(-4.0F, command.getX());
        commands.readEntry(1, command);
        assertEquals(156.0F, command.getX());
        commands.readEntry(2, command);
        assertEquals(316.0F, command.getX());
        commands.readEntry(10, command);
        assertEquals(32.0F, command.getX(), TOLERANCE);
        assertEquals(1.0F, command.getScaleX(), TOLERANCE);
    }

    /**
     * With the camera half a meter before the first pillar, nearer than the near limit of 1.25 m, that pillar is not
     * drawn: seven remain, the nearest being the second pillar, at {@code (3, 0, 26)}, 6.5 m away.
     */
    @Test
    void testPastThePillar()
    {
        assertEquals(2 + DepthSceneExample.PILLARS - 1, render(0.0, 19.5));
        assertEquals(DepthSceneExample.PILLARS - 1, example.getScene().getDrawn());
        assertEquals(DepthSceneExample.PILLARS, example.getScene().size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(8, command);
        assertEquals(20.0F / 6.5F, command.getScaleX(), TOLERANCE);
        assertEquals(160.0F + 3.0F * 16.0F * 20.0F / 6.5F, command.getX(), TOLERANCE);
        assertEquals(19.5, example.getProjection().getCameraZ());
    }
}
