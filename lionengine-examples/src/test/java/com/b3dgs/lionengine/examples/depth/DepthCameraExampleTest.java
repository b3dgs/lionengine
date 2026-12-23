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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link DepthCameraExample}: the scene with depth and the 2D plane of the hero line up while the camera follows,
 * shakes and zooms (REQ-DOC-001, REQ-DEPTH-001, ADR-0481).
 */
final class DepthCameraExampleTest
{
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Tolerance of a position on screen, in pixels. */
    private static final double TOLERANCE = 1.0E-9;
    /** Tolerance of a value written as a {@code float}. */
    private static final float FLOAT_TOLERANCE = 1.0E-3F;
    /** Presentation factor of the frames. */
    private static final double ALPHA = 0.25;

    /** The example. */
    private DepthCameraExample example;
    /** The commands. */
    private CommandBuffer commands;

    /**
     * Creates the test.
     */
    DepthCameraExampleTest()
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
        example = new DepthCameraExample(new ImageCache(new Resources(memory), new RecordingBackend()));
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
     * Runs steps, then draws a frame and checks that the foot of the first pillar, on the plane of the hero, is where
     * the 2D camera sees it, and that the hero is the last command.
     *
     * @param steps The steps.
     */
    private void run(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            example.update(STEP);
        }
        commands.clear();
        example.render(commands, ALPHA);

        final Projection projection = example.getProjection();
        final CameraView view = new CameraView();
        view.sample(example.getCamera(), ALPHA);
        final double pillar = -DepthSceneExample.HALF_WIDTH;
        assertEquals(view.toScreenX(pillar), projection.toScreenX(pillar, DepthCameraExample.PLAY_Z), TOLERANCE);
        assertEquals(view.toScreenY(0.0), projection.toScreenY(0.0, DepthCameraExample.PLAY_Z), TOLERANCE);
        assertEquals(view.getScale() / projection.getPixelsPerUnit(),
                     projection.getScale(DepthCameraExample.PLAY_Z),
                     TOLERANCE);

        final int hero = commands.size() - 1;
        final RenderCommand command = new RenderCommand();
        commands.readEntry(hero, command);
        assertEquals(DepthCameraExample.HERO_COLOR, command.getTint());
        assertEquals((float) view.toScreenY(0.0), command.getY(), FLOAT_TOLERANCE);
        commands.readEntry(hero, command);
        assertEquals((float) projection.getScale(DepthCameraExample.PLAY_Z),
                     command.getScaleY(),
                     FLOAT_TOLERANCE);
    }

    /**
     * The camera follows the hero: the first pillar, at its authored size, moves with the 2D plane.
     */
    @Test
    void testFollow()
    {
        run(1);
        final double start = example.getProjection().getCameraX();
        run(30);

        assertEquals(DepthCameraExample.CAMERA_Y, example.getProjection().getCameraY(), TOLERANCE);
        assertEquals(start + 30 * STEP * DepthCameraExample.SPEED, example.getProjection().getCameraX(), TOLERANCE);
        assertEquals(1.0, example.getProjection().getScale(DepthCameraExample.PLAY_Z), TOLERANCE);
    }

    /**
     * While the camera shakes and zooms, the two planes still line up, moved by the shake and larger by the zoom.
     */
    @Test
    void testShakeAndZoom()
    {
        run(1);
        example.land();
        example.aim();

        run(5);

        assertTrue(example.getCamera().getShake().isRunning());
        assertTrue(example.getCamera().getZoom().isRunning());
        assertNotEquals(DepthCameraExample.CAMERA_Y, example.getProjection().getCameraY());
        assertTrue(example.getProjection().getScale(DepthCameraExample.PLAY_Z) > 1.0);

        run(60);

        assertEquals(DepthCameraExample.CAMERA_Y, example.getProjection().getCameraY(), TOLERANCE);
        assertEquals(DepthCameraExample.AIM_ZOOM,
                     example.getProjection().getScale(DepthCameraExample.PLAY_Z),
                     TOLERANCE);
    }
}
