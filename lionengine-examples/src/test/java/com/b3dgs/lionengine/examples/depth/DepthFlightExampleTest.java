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

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.scenery.DepthLayer;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link DepthFlightExample}: the stars attached at the creation and kept in the field, the asteroids
 * created, drawn larger as they come and gone with their lifetime, the order far to near, the player moved by the
 * keys with the camera, the same frames at each run and no allocation per frame (REQ-DEPTH-004, REQ-DOC-001,
 * ADR-0250, ADR-0254).
 */
final class DepthFlightExampleTest
{
    /** The step of the loop, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps in a second. */
    private static final int SECOND = 60;
    /** Number of asteroids flying at once: one every half second during the six seconds of a flight. */
    private static final int ASTEROIDS = 12;
    /** Tolerance of a value moved by steps. */
    private static final double TOLERANCE = 1.0e-9;
    /** Bytes a round of frames may allocate: the noise of the measure. */
    private static final long ALLOCATION_TOLERANCE = 512L;

    /** The backend that records the textures. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The input state. */
    private final InputState input = new InputState(DepthKeys.createBindings());
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(DepthFlightExample.WIDTH, DepthFlightExample.HEIGHT, 256);
    /** The image cache. */
    private ImageCache cache;
    /** The asteroid image, for its texture. */
    private Image asteroid;
    /** The example. */
    private DepthFlightExample example;
    /** Number checked, so that the frames are used. */
    private long sink;

    /**
     * Creates the test.
     */
    DepthFlightExampleTest()
    {
        super();
    }

    /**
     * Creates the example over the packaged images.
     */
    @BeforeEach
    void prepare()
    {
        cache = DepthArt.createCache(backend);
        asteroid = cache.load(DepthArt.ASTEROID);
        example = new DepthFlightExample(cache);
    }

    /**
     * Releases the example and the image.
     */
    @AfterEach
    void release()
    {
        example.close();
        asteroid.release();
    }

    /**
     * Runs steps with the keys as they are.
     *
     * @param flight The example to run.
     * @param steps The number of steps.
     */
    private void run(DepthFlightExample flight, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            input.advance();
            flight.update(input, STEP);
        }
    }

    /**
     * Draws a frame into cleared commands.
     *
     * @param flight The example to draw.
     * @param alpha The interpolation factor.
     * @return The number of commands.
     */
    private int render(DepthFlightExample flight, double alpha)
    {
        commands.clear();
        flight.render(commands, alpha);
        return commands.size();
    }

    /**
     * Counts the asteroid commands of the last frame.
     *
     * @return The number of commands drawn with the asteroid image.
     */
    private int countAsteroids()
    {
        int count = 0;
        final RenderCommand command = new RenderCommand();
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            if (command.getTexture() == asteroid.getTexture())
            {
                count++;
            }
        }
        return count;
    }

    /**
     * At the creation the stars are attached and alive: the first frame draws those inside the frame, each at the
     * scale of its depth, the farthest first.
     */
    @Test
    void testStars()
    {
        final int drawn = render(example, 1.0);

        assertEquals(DepthFlightExample.STARS, example.getObjects().size());
        assertEquals(DepthFlightExample.STARS, example.getScene().size());
        assertEquals(drawn, example.getScene().getDrawn());
        assertTrue(drawn > DepthFlightExample.STARS / 4, () -> "Stars drawn: " + drawn);
        assertEquals(0, countAsteroids());
        final RenderCommand command = new RenderCommand();
        final RenderCommand otherCommand = new RenderCommand();
        for (int i = 1; i < drawn; i++)
        {
            commands.readEntry(i, command);
            commands.readEntry(i - 1, otherCommand);
            assertTrue(command.getScaleX() >= otherCommand.getScaleX(), "A nearer star is drawn first");
        }
    }

    /**
     * Whatever the time flown, every star stays in the field: no nearer than the depth at which it goes back, less
     * the way of one step, and no farther than its far end.
     */
    @Test
    void testStarsStayInTheField()
    {
        final DepthLayer scene = example.getScene();
        for (int second = 0; second < 20; second++)
        {
            run(example, SECOND);
            render(example, 1.0);
            for (int handle = 0; handle < DepthFlightExample.STARS; handle++)
            {
                assertTrue(scene.getZ(handle) >= DepthFlightExample.END_Z - DepthFlightExample.SPEED * STEP);
                assertTrue(scene.getZ(handle) <= DepthFlightExample.END_Z + DepthFlightExample.RANGE);
            }
        }

        run(example, SECOND / 4);
        render(example, 1.0);

        assertEquals(DepthFlightExample.STARS + ASTEROIDS, example.getObjects().size());
    }

    /**
     * A star that goes back to the far end jumps there: a frame drawn between two steps shows each star no farther
     * from its place at the end of the step than half the way of a step, so that none slides across the field.
     */
    @Test
    void testStarsJumpBack()
    {
        final DepthLayer scene = example.getScene();
        final double[] between = new double[DepthFlightExample.STARS];
        final double[] before = new double[DepthFlightExample.STARS];
        final double half = DepthFlightExample.SPEED * STEP / 2.0;
        int back = 0;
        for (int step = 0; step < 3 * SECOND; step++)
        {
            run(example, 1);
            render(example, 0.5);
            for (int handle = 0; handle < between.length; handle++)
            {
                between[handle] = scene.getZ(handle);
            }
            render(example, 1.0);
            for (int handle = 0; handle < between.length; handle++)
            {
                final double z = scene.getZ(handle);

                assertEquals(z, between[handle], half + TOLERANCE);

                if (z > before[handle] && step > 0)
                {
                    back++;
                }
                before[handle] = z;
            }
        }
        final int gone = back;

        assertTrue(gone > DepthFlightExample.STARS / 4, () -> "Stars gone back: " + gone);
    }

    /**
     * Returns the command of the asteroid drawn first in the last frame.
     *
     * @return The command of the farthest asteroid, {@code -1} if none is drawn.
     */
    private int farthestAsteroid()
    {
        int found = -1;
        final RenderCommand command = new RenderCommand();
        for (int i = commands.size() - 1; i >= 0; i--)
        {
            commands.readEntry(i, command);
            if (command.getTexture() == asteroid.getTexture())
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * An asteroid is created every half second at the far end, attached before it is alive, and drawn from the next
     * frame: small and faded by the depth cue at first, then larger and plain as it comes. After the six seconds of
     * its flight the world removes it, and it leaves the layer by itself: twelve fly at once from then on. The counts
     * are read a quarter of a second after a creation, away from the step that creates or removes one.
     */
    @Test
    void testAsteroids()
    {
        run(example, SECOND / 4);
        render(example, 1.0);

        assertEquals(DepthFlightExample.STARS, example.getObjects().size());
        assertEquals(0, countAsteroids());

        run(example, SECOND / 2);
        render(example, 1.0);

        assertEquals(DepthFlightExample.STARS + 1, example.getObjects().size());
        assertEquals(1, countAsteroids());

        final RenderCommand command = new RenderCommand();
        commands.readEntry(farthestAsteroid(), command);
        final float far = command.getScaleX();

        assertTrue(far < 0.3F, () -> "Scale at the far end: " + far);
        commands.readEntry(farthestAsteroid(), command);
        assertTrue(command.getAlpha() < 0.1F);

        run(example, 3 * SECOND);
        render(example, 1.0);
        float largest = 0.0F;
        float plainest = 0.0F;
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            if (command.getTexture() == asteroid.getTexture())
            {
                largest = Math.max(largest, command.getScaleX());
                plainest = Math.max(plainest, command.getAlpha());
            }
        }

        assertTrue(largest > far * 1.5F);
        assertEquals(1.0F, plainest);
        assertEquals(DepthFlightExample.STARS + 7, example.getObjects().size());

        run(example, 3 * SECOND);
        render(example, 1.0);

        assertEquals(DepthFlightExample.STARS + ASTEROIDS, example.getObjects().size());
        assertEquals(DepthFlightExample.STARS + ASTEROIDS, example.getScene().size());

        run(example, 10 * SECOND);
        render(example, 1.0);

        assertEquals(DepthFlightExample.STARS + ASTEROIDS, example.getObjects().size());
        assertEquals(DepthFlightExample.STARS + ASTEROIDS, example.getScene().size());
    }

    /**
     * The keys move the player at 8 m per second, up to 6 m from the axis, and the camera of the projection follows
     * between two steps: a frame at {@code alpha = 0.5} is drawn from half the way of the last step.
     */
    @Test
    void testPlayer()
    {
        input.press(Key.RIGHT);
        input.press(Key.UP);
        run(example, SECOND / 4);

        assertEquals(2.0, example.getX(), TOLERANCE);
        assertEquals(2.0, example.getY(), TOLERANCE);

        render(example, 0.5);

        assertEquals(2.0 - 4.0 * STEP, example.getProjection().getCameraX(), TOLERANCE);
        assertEquals(2.0 - 4.0 * STEP, example.getProjection().getCameraY(), TOLERANCE);
        assertEquals(0.0, example.getProjection().getCameraZ());

        run(example, SECOND);

        assertEquals(DepthFlightExample.PLAYER_REACH, example.getX());
        assertEquals(DepthFlightExample.PLAYER_REACH, example.getY());

        input.release(Key.RIGHT);
        input.release(Key.UP);
        input.press(Key.A);
        input.press(Key.DOWN);
        run(example, 2 * SECOND);
        render(example, 1.0);

        assertEquals(-DepthFlightExample.PLAYER_REACH, example.getX());
        assertEquals(-DepthFlightExample.PLAYER_REACH, example.getY());
        assertEquals(-DepthFlightExample.PLAYER_REACH, example.getProjection().getCameraX());

        input.press(Key.D);
        run(example, SECOND);

        assertEquals(-DepthFlightExample.PLAYER_REACH, example.getX());
    }

    /**
     * Two flights give the same frames: the same commands at the same places after the same steps.
     */
    @Test
    void testDeterministic()
    {
        final DepthFlightExample other = new DepthFlightExample(cache);
        final CommandBuffer expected = new CommandBuffer(DepthFlightExample.WIDTH, DepthFlightExample.HEIGHT, 256);
        run(example, 7 * SECOND);
        run(other, 7 * SECOND);
        expected.clear();
        other.render(expected, 0.25);
        final int count = render(example, 0.25);
        other.close();

        assertEquals(expected.size(), count);
        final RenderCommand command = new RenderCommand();
        final RenderCommand otherCommand = new RenderCommand();
        for (int i = 0; i < count; i++)
        {
            expected.readEntry(i, command);
            commands.readEntry(i, otherCommand);
            assertEquals(command.getTexture(), otherCommand.getTexture());
            assertEquals(command.getX(), otherCommand.getX());
            assertEquals(command.getY(), otherCommand.getY());
            assertEquals(command.getScaleX(), otherCommand.getScaleX());
            assertEquals(command.getAlpha(), otherCommand.getAlpha());
        }
    }

    /**
     * Frames of the flight, stepped and drawn, allocate nothing, with the asteroids created and removed on the way.
     */
    @Test
    void testFramesNoAllocation()
    {
        final Runnable round = () ->
        {
            for (int i = 0; i < 8 * SECOND; i++)
            {
                run(example, 1);
                sink += render(example, 0.5);
            }
        };
        round.run();
        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(sink > 0L);
    }

    /**
     * Closing takes every object out of the layer and releases the two images.
     */
    @Test
    void testClose()
    {
        final DepthFlightExample other = new DepthFlightExample(cache);
        final Image star = cache.load(DepthArt.STAR);
        final int texture = star.getTexture();
        star.release();
        run(other, SECOND);

        assertTrue(backend.isAlive(texture));

        other.close();

        assertTrue(backend.isAlive(texture));
        assertEquals(0, other.getScene().size());
        assertEquals(0, other.getObjects().size());

        example.close();

        assertFalse(backend.isAlive(texture));

        example = new DepthFlightExample(cache);
    }
}
