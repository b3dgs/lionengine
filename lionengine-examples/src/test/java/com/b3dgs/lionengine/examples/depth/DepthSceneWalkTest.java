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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link DepthSceneWalk}, {@link DepthKeys} and {@link DepthArt}: the camera of the scene moved by the keys
 * on its three axes and drawn between two steps, over the packaged images (REQ-DEPTH-002, REQ-DOC-001, ADR-0250,
 * ADR-0254).
 */
final class DepthSceneWalkTest
{
    /** The step of the loop, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps in a second. */
    private static final int SECOND = 60;
    /** Tolerance of a value moved by steps. */
    private static final double TOLERANCE = 1.0e-9;

    /** The backend that records the textures. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The input state. */
    private final InputState input = new InputState(DepthKeys.createBindings());
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(DepthSceneExample.WIDTH, DepthSceneExample.HEIGHT, 32);
    /** The image cache. */
    private ImageCache cache;
    /** The walk. */
    private DepthSceneWalk walk;

    /**
     * Creates the test.
     */
    DepthSceneWalkTest()
    {
        super();
    }

    /**
     * Creates the walk over the packaged images.
     */
    @BeforeEach
    void prepare()
    {
        cache = DepthArt.createCache(backend);
        walk = new DepthSceneWalk(cache);
    }

    /**
     * Releases the walk.
     */
    @AfterEach
    void release()
    {
        walk.close();
    }

    /**
     * Runs steps with the keys as they are.
     *
     * @param steps The number of steps.
     */
    private void run(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            input.advance();
            walk.update(input, STEP);
        }
    }

    /**
     * Draws a frame into cleared commands.
     *
     * @param alpha The interpolation factor.
     * @return The number of commands.
     */
    private int render(double alpha)
    {
        commands.clear();
        walk.render(commands, alpha);
        return commands.size();
    }

    /**
     * The packaged images have the sizes the scenes count on: the pillar 16 by 48, the mountains 160 by 60, the door
     * 48 by 64, the asteroid 32 by 32 and the star 8 by 8.
     */
    @Test
    void testImages()
    {
        final Image pillar = cache.load(DepthArt.PILLAR);
        final Image mountains = cache.load(DepthArt.MOUNTAINS);
        final Image door = cache.load(DepthArt.DOOR);
        final Image asteroid = cache.load(DepthArt.ASTEROID);
        final Image star = cache.load(DepthArt.STAR);

        assertEquals(16, pillar.getWidth());
        assertEquals(48, pillar.getHeight());
        assertEquals(160, mountains.getWidth());
        assertEquals(60, mountains.getHeight());
        assertEquals(48, door.getWidth());
        assertEquals(64, door.getHeight());
        assertEquals(32, asteroid.getWidth());
        assertEquals(32, asteroid.getHeight());
        assertEquals(8, star.getWidth());
        assertEquals(8, star.getHeight());

        pillar.release();
        mountains.release();
        door.release();
        asteroid.release();
        star.release();
    }

    /**
     * At the start the camera is on the axis, 1.5 m above the floor: the scene of the example from the origin, the
     * two copies of the mountains and the eight pillars, the first at its authored size at {@code 160 - 48}.
     */
    @Test
    void testStart()
    {
        assertEquals(0.0, walk.getX());
        assertEquals(DepthSceneWalk.START_HEIGHT, walk.getY());
        assertEquals(0.0, walk.getZ());
        assertEquals(2 + DepthSceneExample.PILLARS, render(1.0));
        final RenderCommand command = new RenderCommand();
        commands.readEntry(9, command);
        assertEquals(112.0F, command.getX());
        assertEquals(1.0F, command.getScaleX());
        assertEquals(1.5, walk.getScene().getProjection().getCameraY());
    }

    /**
     * Each pair of keys moves the camera on its axis at 6 m per second, and a frame is drawn between the start and
     * the end of the last step. After walking 10 m forward the first pillar is twice as large.
     */
    @Test
    void testKeys()
    {
        input.press(Key.UP);
        run(SECOND);

        assertEquals(6.0, walk.getZ(), TOLERANCE);

        render(0.5);

        assertEquals(6.0 - 3.0 * STEP, walk.getScene().getProjection().getCameraZ(), TOLERANCE);

        run(2 * SECOND / 3);
        input.release(Key.UP);
        render(1.0);

        assertEquals(10.0, walk.getZ(), TOLERANCE);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(9, command);
        assertEquals(2.0F, command.getScaleX(), 1.0e-5F);

        input.press(Key.S);
        input.press(Key.D);
        input.press(Key.PAGE_UP);
        run(SECOND / 2);
        input.release(Key.S);
        input.release(Key.D);
        input.release(Key.PAGE_UP);

        assertEquals(7.0, walk.getZ(), TOLERANCE);
        assertEquals(3.0, walk.getX(), TOLERANCE);
        assertEquals(4.5, walk.getY(), TOLERANCE);

        input.press(Key.A);
        input.press(Key.Q);
        run(SECOND);
        render(1.0);

        assertEquals(-3.0, walk.getX(), TOLERANCE);
        assertEquals(-1.5, walk.getY(), TOLERANCE);
        assertEquals(-3.0, walk.getScene().getProjection().getCameraX(), TOLERANCE);
        assertEquals(-1.5, walk.getScene().getProjection().getCameraY(), TOLERANCE);
    }

    /**
     * Two opposite keys held together cancel each other, and no key gives no direction.
     */
    @Test
    void testAxis()
    {
        input.advance();

        assertEquals(0.0, DepthKeys.axis(input, DepthKeys.LEFT, DepthKeys.RIGHT));

        input.press(Key.LEFT);
        input.advance();

        assertEquals(-1.0, DepthKeys.axis(input, DepthKeys.LEFT, DepthKeys.RIGHT));

        input.press(Key.RIGHT);
        input.advance();

        assertEquals(0.0, DepthKeys.axis(input, DepthKeys.LEFT, DepthKeys.RIGHT));

        input.release(Key.LEFT);
        input.advance();

        assertEquals(1.0, DepthKeys.axis(input, DepthKeys.LEFT, DepthKeys.RIGHT));
        assertFalse(input.isDown(DepthKeys.FORWARD));
        assertTrue(input.isDown(DepthKeys.RIGHT));
    }
}
